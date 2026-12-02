package com.hamxanadeem.arcade.game

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.hamxanadeem.arcade.core.Cue
import com.hamxanadeem.arcade.core.Endless
import com.hamxanadeem.arcade.core.FlipDash
import com.hamxanadeem.arcade.core.OrbitHop
import com.hamxanadeem.arcade.core.Pulse
import com.hamxanadeem.arcade.core.RingSort
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * One game on screen: its rules, how it draws, and how it reacts to touch. With
 * [demo] on, a built-in player drives it (the live previews on the home screen).
 */
abstract class Session(val kind: GameKind, val demo: Boolean) {
    val fx = Particles()
    /** Called (on the game thread) for each sound/haptic moment. */
    var onCue: ((Cue) -> Unit)? = null
    protected val backdrop = Backdrop(kind)
    protected val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    protected val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    protected val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    protected val rect = RectF()

    abstract val score: Int
    abstract val over: Boolean
    abstract fun update(dt: Double)
    abstract fun draw(c: Canvas, w: Int, h: Int, now: Long)
    abstract fun touch(x: Float, y: Float, w: Int, h: Int)
    /** The finger comes up (hold-to-act games). */
    open fun release() {}
    open fun revive() {}

    protected fun emit(cues: MutableList<Cue>, place: (Cue) -> Unit) {
        if (cues.isEmpty()) return
        for (c in cues.toList()) {
            place(c)
            if (!demo) onCue?.invoke(c)
        }
        cues.clear()
    }

    protected fun drawScore(c: Canvas, w: Int, h: Int, value: String, sub: String? = null) {
        text.color = Color.WHITE
        text.textSize = if (demo) w * 0.11f else w * 0.16f
        c.drawText(value, w / 2f, if (demo) h * 0.16f else h * 0.14f, text)
        if (sub != null && !demo) {
            text.textSize = w * 0.04f
            text.color = 0xB3FFFFFF.toInt()
            c.drawText(sub, w / 2f, h * 0.14f + w * 0.07f, text)
        }
    }

    companion object {
        fun create(kind: GameKind, demo: Boolean, level: Int = 1): Session = when (kind) {
            GameKind.ORBIT -> OrbitSession(demo)
            GameKind.FLIP -> FlipSession(demo)
            GameKind.PULSE -> PulseSession(demo)
            GameKind.SORT -> SortSession(demo, level)
            GameKind.GLIDE -> GlideSession(demo)
            GameKind.LANES -> LanesSession(demo)
            GameKind.MIRROR -> MirrorSession(demo, level)
            GameKind.ECHO -> EchoSession(demo)
        }
    }
}

/** Level-based puzzles: the play screen shows undo, restart and hint for these. */
interface Puzzle {
    val level: Int
    val moves: Int
    val justSolved: Boolean
    fun ackSolved()
    fun load(level: Int)
    fun restart()
    fun undo(): Boolean
    /** Shows a hint; false if none could be found. */
    fun showHint(): Boolean
}

/** Shared bits for the three endless games. */
abstract class EndlessSession<G : Endless>(kind: GameKind, demo: Boolean, var game: G) : Session(kind, demo) {
    override val score: Int get() = game.score
    override val over: Boolean get() = game.over
    override fun revive() = game.revive()
}

// ---- Orbit Hop -------------------------------------------------------------------------

class OrbitSession(demo: Boolean) : EndlessSession<OrbitHop>(GameKind.ORBIT, demo, OrbitHop()) {
    private val stars = FloatArray(240).also { a -> for (i in a.indices) a[i] = Random.nextFloat() }
    private val trail = ArrayDeque<Pair<Double, Double>>()
    private val dash = DashPathEffect(floatArrayOf(10f, 14f), 0f)
    private var k = 1f
    private var h = 1
    private var waitDemo = 0.0

    private fun sx(x: Double) = (x * k).toFloat()
    private fun sy(y: Double) = (h - (y - game.cameraY) * k).toFloat()

    override fun update(dt: Double) {
        if (demo) {
            waitDemo -= dt
            if (game.over) game = OrbitHop()
            if (!game.flying && game.wouldCatch() && waitDemo <= 0) {
                game.tap()
                waitDemo = 0.2
            }
        }
        game.update(dt)
        trail.addLast(game.bx to game.by)
        while (trail.size > 22) trail.removeFirst()
        emit(game.cues) { cue ->
            when (cue.kind) {
                Cue.Kind.SCORE, Cue.Kind.PERFECT -> {
                    fx.burst(sx(cue.x), sy(cue.y), kind.b, if (demo) 8 else 18, k * 0.9f, k * 0.012f)
                    fx.label(sx(cue.x), sy(cue.y) - k * 0.08f, if (cue.kind == Cue.Kind.PERFECT) "PERFECT ${cue.label}" else cue.label, Color.WHITE, k * 0.06f)
                }
                Cue.Kind.DIE -> fx.burst(sx(cue.x), sy(cue.y), 0xFFFF5252.toInt(), 30, k * 1.2f, k * 0.015f)
                else -> Unit
            }
        }
        fx.update(dt.toFloat())
    }

    override fun draw(c: Canvas, w: Int, h: Int, now: Long) {
        k = w.toFloat()
        this.h = h
        backdrop.draw(c, w, h, 0.3f, 0.22f)
        // Parallax stars.
        fill.color = 0x99FFFFFF.toInt()
        val par = (game.cameraY * 0.25 * k).toFloat()
        for (i in 0 until stars.size / 3) {
            val x = stars[i * 3] * w
            val y = ((stars[i * 3 + 1] * h * 1.5f + par) % (h * 1.5f)) - h * 0.25f
            c.drawCircle(x, y, 1f + stars[i * 3 + 2] * k * 0.004f, fill)
        }
        for (i in max(0, game.current - 1) until min(game.planets.size, game.current + 4)) {
            val p = game.planets[i]
            val x = sx(p.x)
            val y = sy(p.y)
            if (y < -k * 0.3f || y > h + k * 0.3f) continue
            val col = PALETTE[p.hue]
            // Orbit line.
            line.pathEffect = dash
            line.strokeWidth = k * 0.006f
            line.color = withAlpha(Color.WHITE, if (i == game.current) 0.45f else 0.2f)
            c.drawCircle(x, y, (p.orbit * k).toFloat(), line)
            line.pathEffect = null
            // Glow and body.
            fill.shader = RadialGradient(x, y, (p.radius * k * 2.6).toFloat(), withAlpha(col, 0.45f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            c.drawCircle(x, y, (p.radius * k * 2.6).toFloat(), fill)
            fill.shader = RadialGradient(x - (p.radius * k * 0.35).toFloat(), y - (p.radius * k * 0.35).toFloat(), (p.radius * k * 1.3).toFloat(),
                Color.WHITE, col, Shader.TileMode.CLAMP)
            c.drawCircle(x, y, (p.radius * k).toFloat(), fill)
            fill.shader = null
        }
        // Comet trail and head.
        var i = 0
        for ((tx, ty) in trail) {
            val a = i / trail.size.toFloat()
            fill.color = withAlpha(kind.b, a * 0.6f)
            c.drawCircle(sx(tx), sy(ty), k * 0.018f * a, fill)
            i++
        }
        if (!game.over) {
            val x = sx(game.bx)
            val y = sy(game.by)
            fill.shader = RadialGradient(x, y, k * 0.05f, withAlpha(kind.b, 0.8f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            c.drawCircle(x, y, k * 0.05f, fill)
            fill.shader = null
            fill.color = Color.WHITE
            c.drawCircle(x, y, k * 0.016f, fill)
        }
        fx.draw(c)
        drawScore(c, w, h, game.score.toString(), if (game.score == 0 && !game.flying) "Tap to let go" else null)
    }

    override fun touch(x: Float, y: Float, w: Int, h: Int) = game.tap()
}

// ---- Flip Dash -------------------------------------------------------------------------

class FlipSession(demo: Boolean) : EndlessSession<FlipDash>(GameKind.FLIP, demo, FlipDash()) {
    private val trail = ArrayDeque<Pair<Double, Double>>()
    private val path = Path()
    private var k = 1f
    private var top = 0f
    private var left = 0f
    private var spin = 0f

    private fun sx(x: Double) = left + ((x - game.x) * k).toFloat()
    private fun sy(y: Double) = top + ((1 - y) * k).toFloat()

    override fun update(dt: Double) {
        if (demo) {
            if (game.over) game = FlipDash()
            val s = game.nextSpike()
            val side = if (game.gravityUp) FlipDash.Side.CEILING else FlipDash.Side.FLOOR
            if (s != null && s.side == side && s.x - game.x < game.speed() * (FlipDash.FLIP_TIME + 0.12)) game.tap()
        }
        val wasUp = game.gravityUp
        game.update(dt)
        if (!game.grounded) spin += (if (wasUp) -1 else 1) * 7f * dt.toFloat() else spin = 0f
        trail.addLast(game.x to game.y)
        while (trail.size > 14) trail.removeFirst()
        emit(game.cues) { cue ->
            when (cue.kind) {
                Cue.Kind.COIN -> {
                    fx.burst(sx(cue.x), sy(cue.y), 0xFFFFD740.toInt(), if (demo) 6 else 14, k * 1.2f, k * 0.02f)
                    fx.label(sx(cue.x), sy(cue.y) - k * 0.1f, cue.label, 0xFFFFD740.toInt(), k * 0.12f)
                }
                Cue.Kind.DIE -> fx.burst(sx(cue.x + FlipDash.SIZE / 2), sy(cue.y + FlipDash.SIZE / 2), kind.a, 34, k * 2f, k * 0.03f)
                else -> Unit
            }
        }
        fx.update(dt.toFloat())
    }

    override fun draw(c: Canvas, w: Int, h: Int, now: Long) {
        backdrop.draw(c, w, h, 0.5f, 0.2f)
        k = min(h * 0.42f, w * 0.9f)
        top = (h - k) / 2f
        left = w * 0.2f
        // Moving grid.
        line.strokeWidth = 1.5f
        line.color = withAlpha(kind.a, 0.18f)
        var gx = -((game.x * k) % (k * 0.25f)).toFloat()
        while (gx < w) {
            c.drawLine(gx, top, gx, top + k, line)
            gx += k * 0.25f
        }
        // Floor and ceiling.
        for (y in listOf(top, top + k)) {
            line.strokeWidth = k * 0.03f
            line.color = withAlpha(kind.a, 0.35f)
            c.drawLine(0f, y, w.toFloat(), y, line)
            line.strokeWidth = k * 0.008f
            line.color = kind.b
            c.drawLine(0f, y, w.toFloat(), y, line)
        }
        // Spikes: rows of triangles pointing inward.
        fill.color = kind.a
        for (s in game.spikes) {
            val x0 = sx(s.x)
            val x1 = sx(s.x + s.w)
            if (x1 < 0 || x0 > w) continue
            val n = max(1, (s.w / 0.07).toInt())
            val tw = (x1 - x0) / n
            val floor = s.side == FlipDash.Side.FLOOR
            val base = if (floor) top + k else top
            val tip = if (floor) base - (s.h * k).toFloat() else base + (s.h * k).toFloat()
            path.reset()
            for (j in 0 until n) {
                path.moveTo(x0 + j * tw, base)
                path.lineTo(x0 + j * tw + tw / 2, tip)
                path.lineTo(x0 + (j + 1) * tw, base)
                path.close()
            }
            c.drawPath(path, fill)
        }
        // Orbs.
        for (o in game.orbs) {
            if (o.taken) continue
            val x = sx(o.x)
            val y = sy(o.y)
            if (x < -k * 0.1f || x > w + k * 0.1f) continue
            val r = k * (0.035f + 0.006f * sin(now / 120f))
            fill.shader = RadialGradient(x, y, r * 3, 0x88FFD740.toInt(), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            c.drawCircle(x, y, r * 3, fill)
            fill.shader = null
            fill.color = 0xFFFFE57F.toInt()
            c.drawCircle(x, y, r, fill)
        }
        fill.color = kind.a
        // Trail and player.
        var i = 0
        val size = (FlipDash.SIZE * k).toFloat()
        for ((tx, ty) in trail) {
            val a = i / trail.size.toFloat()
            fill.color = withAlpha(kind.b, a * 0.35f)
            val px = sx(tx)
            rect.set(px, sy(ty + FlipDash.SIZE), px + size, sy(ty))
            c.drawRoundRect(rect, size * 0.25f, size * 0.25f, fill)
            i++
        }
        if (!game.over) {
            val px = sx(game.x)
            val py = sy(game.y + FlipDash.SIZE)
            c.save()
            c.rotate(Math.toDegrees(spin.toDouble()).toFloat(), px + size / 2, py + size / 2)
            fill.color = Color.WHITE
            rect.set(px, py, px + size, py + size)
            c.drawRoundRect(rect, size * 0.25f, size * 0.25f, fill)
            fill.color = kind.a
            rect.inset(size * 0.22f, size * 0.22f)
            c.drawRoundRect(rect, size * 0.15f, size * 0.15f, fill)
            c.restore()
        }
        fx.draw(c)
        drawScore(c, w, h, game.score.toString(), if (game.x < 1.2) "Tap to flip gravity" else null)
    }

    override fun touch(x: Float, y: Float, w: Int, h: Int) = game.tap()
}

// ---- Pulse -----------------------------------------------------------------------------

class PulseSession(demo: Boolean) : EndlessSession<Pulse>(GameKind.PULSE, demo, Pulse()) {
    private var flash = 0f
    private var cx = 0f
    private var cy = 0f
    private var r = 1f
    private var lastLabel = ""
    private var labelTime = 0f

    override fun update(dt: Double) {
        if (demo) {
            if (game.over || game.time > 45) game = Pulse()
            val n = game.nextToTap()
            if (n != null && game.time >= n.arrive - 0.01) game.tap()
        }
        game.update(dt)
        flash = max(0f, flash - dt.toFloat() * 3f)
        labelTime += dt.toFloat()
        emit(game.cues) { cue ->
            when (cue.kind) {
                Cue.Kind.PERFECT -> {
                    flash = 1f
                    fx.burst(cx, cy - r, kind.b, if (demo) 8 else 20, r * 2f, r * 0.03f)
                    fx.burst(cx, cy + r, kind.a, if (demo) 8 else 20, r * 2f, r * 0.03f)
                    lastLabel = "PERFECT"
                    labelTime = 0f
                }
                Cue.Kind.GOOD -> {
                    flash = 0.5f
                    lastLabel = "GOOD"
                    labelTime = 0f
                }
                Cue.Kind.MISS -> {
                    lastLabel = "MISS"
                    labelTime = 0f
                    fx.burst(cx, cy, 0xFFFF5252.toInt(), 16, r * 2f, r * 0.03f)
                }
                else -> Unit
            }
        }
        fx.update(dt.toFloat())
    }

    override fun draw(c: Canvas, w: Int, h: Int, now: Long) {
        backdrop.draw(c, w, h, 0.5f, 0.18f + flash * 0.3f)
        cx = w / 2f
        cy = h * 0.54f
        r = min(w, h) * 0.33f
        // Target circle with a glow.
        fill.shader = RadialGradient(cx, cy, r * 1.25f, Color.TRANSPARENT, withAlpha(kind.a, 0.15f + flash * 0.3f), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r * 1.25f, fill)
        fill.shader = null
        line.strokeWidth = r * 0.07f
        line.color = withAlpha(kind.a, 0.35f)
        c.drawCircle(cx, cy, r, line)
        line.strokeWidth = r * 0.025f
        line.color = Color.WHITE
        c.drawCircle(cx, cy, r, line)
        // Rings.
        for (ring in game.rings) {
            val rr = ring.radius(game.time).toFloat() * r
            if (rr <= 0f || rr > r * 1.6f) continue
            val col = when (ring.kind) {
                Pulse.Kind.DANGER -> 0xFFFF1744.toInt()
                Pulse.Kind.GOLD -> 0xFFFFD740.toInt()
                Pulse.Kind.NORMAL -> kind.b
            }
            val a = if (ring.judged) max(0f, 1 - ((game.time - ring.arrive).toFloat() * 3f)) else min(1f, rr / (r * 0.3f))
            line.color = withAlpha(if (ring.result == Cue.Kind.PERFECT) Color.WHITE else col, a)
            line.strokeWidth = r * if (ring.kind == Pulse.Kind.DANGER) 0.06f else 0.045f
            c.drawCircle(cx, cy, rr, line)
        }
        // Centre: combo.
        text.color = Color.WHITE
        text.textSize = r * 0.42f
        c.drawText(if (game.combo > 1) "×${game.combo}" else "", cx, cy + r * 0.15f, text)
        if (labelTime < 0.6f && lastLabel.isNotEmpty()) {
            text.textSize = r * 0.2f
            text.color = withAlpha(if (lastLabel == "MISS") 0xFFFF5252.toInt() else kind.b, 1 - labelTime / 0.6f)
            c.drawText(lastLabel, cx, cy - r * 1.25f - labelTime * r * 0.2f, text)
        }
        // Lives.
        if (!demo) {
            text.textSize = w * 0.06f
            text.color = 0xFFFF5C8A.toInt()
            c.drawText("♥".repeat(max(0, game.lives)) + "♡".repeat(max(0, Pulse.LIVES - game.lives)), cx, h * 0.92f, text)
        }
        fx.draw(c)
        drawScore(c, w, h, game.score.toString(), if (game.time < 3) "Tap when a ring meets the circle" else null)
    }

    override fun touch(x: Float, y: Float, w: Int, h: Int) = game.tap()
}

// ---- Ring Sort -------------------------------------------------------------------------

class SortSession(demo: Boolean, level: Int) : Session(GameKind.SORT, demo), Puzzle {
    var game: RingSort = RingSort.create(level)
        private set
    var selected = -1
        private set
    /** Pegs to pulse for a hint. */
    var hint: Pair<Int, Int>? = null
    private val pegRects = ArrayList<RectF>()
    private var ringH = 1f
    private var demoWait = 0.6
    private var bounce = 0f
    private var bouncePeg = -1
    override var justSolved = false
        private set

    override val score: Int get() = game.level
    override val over: Boolean get() = false
    override val level: Int get() = game.level
    override val moves: Int get() = game.moves

    override fun load(level: Int) {
        game = RingSort.create(level)
        selected = -1
        hint = null
        justSolved = false
    }

    override fun restart() = load(game.level)

    override fun undo(): Boolean {
        val ok = game.undo()
        selected = -1
        hint = null
        return ok
    }

    override fun showHint(): Boolean {
        hint = game.hint()
        selected = -1
        return hint != null
    }

    override fun update(dt: Double) {
        bounce = max(0f, bounce - dt.toFloat() * 4f)
        if (demo) {
            demoWait -= dt
            if (demoWait <= 0) {
                demoWait = 0.55
                if (game.solved()) load(1 + Random.nextInt(8)) else game.hint()?.let { (f, t) -> moveTo(f, t) }
            }
        }
        fx.update(dt.toFloat())
    }

    private fun moveTo(from: Int, to: Int): Boolean {
        val n = game.move(from, to)
        if (n == 0) return false
        bounce = 1f
        bouncePeg = to
        hint = null
        if (!demo) onCue?.invoke(Cue(Cue.Kind.MOVE))
        if (game.solved()) {
            justSolved = true
            if (!demo) onCue?.invoke(Cue(Cue.Kind.WIN))
            for (r in pegRects) fx.burst(r.centerX(), r.top, PALETTE[Random.nextInt(PALETTE.size)], 10, ringH * 8, ringH * 0.2f)
        } else if (game.pegs[to].size == game.capacity && game.pegs[to].all { it == game.pegs[to][0] }) {
            val r = pegRects.getOrNull(to)
            if (r != null) fx.burst(r.centerX(), r.top, PALETTE[game.pegs[to][0]], 14, ringH * 7, ringH * 0.18f)
            if (!demo) onCue?.invoke(Cue(Cue.Kind.PERFECT))
        }
        return true
    }

    private fun layout(w: Int, h: Int) {
        pegRects.clear()
        val n = game.pegs.size
        val rows = if (n <= 6) 1 else 2
        val perRow = (n + rows - 1) / rows
        val pw = w / (perRow + 0.6f)
        ringH = min(pw * 0.34f, h * 0.55f / rows / (game.capacity + 1.6f))
        val pegH = ringH * (game.capacity + 1.2f)
        val totalH = rows * pegH + (rows - 1) * ringH * 2.4f
        var y0 = (h - totalH) / 2f + h * 0.05f
        var i = 0
        for (row in 0 until rows) {
            val count = min(perRow, n - i)
            val x0 = (w - count * pw) / 2f
            for (j in 0 until count) {
                pegRects += RectF(x0 + j * pw + pw * 0.12f, y0, x0 + (j + 1) * pw - pw * 0.12f, y0 + pegH)
                i++
            }
            y0 += pegH + ringH * 2.4f
        }
    }

    override fun draw(c: Canvas, w: Int, h: Int, now: Long) {
        backdrop.draw(c, w, h, 0.45f, 0.18f)
        layout(w, h)
        val pulse = 0.5f + 0.5f * sin(now / 140f)
        game.pegs.forEachIndexed { i, rings ->
            val r = pegRects[i]
            val isHint = hint?.let { it.first == i || it.second == i } == true
            // Base and pole.
            fill.color = when {
                i == selected -> withAlpha(kind.a, 0.32f)
                isHint -> withAlpha(0xFFFFD740.toInt(), 0.15f + 0.25f * pulse)
                else -> 0x1FFFFFFF
            }
            c.drawRoundRect(r, ringH * 0.4f, ringH * 0.4f, fill)
            fill.color = 0x40FFFFFF
            val pole = ringH * 0.14f
            c.drawRoundRect(r.centerX() - pole, r.top + ringH * 0.5f, r.centerX() + pole, r.bottom - ringH * 0.2f, pole, pole, fill)
            // Rings bottom-up; the selected peg's top run floats above.
            val run = if (i == selected) topRun(rings) else 0
            rings.forEachIndexed { j, color ->
                var y = r.bottom - ringH * 0.25f - (j + 1) * ringH
                if (j >= rings.size - run) y -= ringH * 1.1f
                if (i == bouncePeg && j == rings.size - 1) y -= bounce * ringH * 0.3f
                val inset = r.width() * 0.06f
                rect.set(r.left + inset, y + ringH * 0.08f, r.right - inset, y + ringH * 0.92f)
                fill.color = PALETTE[color]
                c.drawRoundRect(rect, ringH * 0.45f, ringH * 0.45f, fill)
                fill.color = 0x40FFFFFF
                rect.set(rect.left + inset, rect.top + ringH * 0.1f, rect.right - inset, rect.top + ringH * 0.32f)
                c.drawRoundRect(rect, ringH * 0.2f, ringH * 0.2f, fill)
            }
        }
        fx.draw(c)
        drawScore(c, w, h, "Level ${game.level}", if (!demo) "${game.moves} moves" else null)
    }

    private fun topRun(rings: List<Int>): Int {
        if (rings.isEmpty()) return 0
        var n = 0
        for (k in rings.indices.reversed()) if (rings[k] == rings.last()) n++ else break
        return n
    }

    override fun touch(x: Float, y: Float, w: Int, h: Int) {
        if (game.solved()) return
        val i = pegRects.indexOfFirst { r -> x >= r.left - r.width() * 0.1f && x <= r.right + r.width() * 0.1f && y >= r.top - ringH * 2 && y <= r.bottom + ringH }
        if (i < 0) {
            selected = -1
            return
        }
        when {
            selected < 0 -> {
                if (game.pegs[i].isNotEmpty()) {
                    selected = i
                    onCue?.invoke(Cue(Cue.Kind.TAP))
                }
            }
            selected == i -> selected = -1
            moveTo(selected, i) -> selected = -1
            else -> {
                onCue?.invoke(Cue(Cue.Kind.BAD))
                selected = if (game.pegs[i].isNotEmpty()) i else -1
            }
        }
    }

    /** Clears the "solved" flag once the app has shown the win screen. */
    override fun ackSolved() {
        justSolved = false
    }
}
