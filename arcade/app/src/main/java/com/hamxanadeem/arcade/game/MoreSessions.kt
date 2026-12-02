package com.hamxanadeem.arcade.game

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.hamxanadeem.arcade.core.Cue
import com.hamxanadeem.arcade.core.Echo
import com.hamxanadeem.arcade.core.Glide
import com.hamxanadeem.arcade.core.Lanes
import com.hamxanadeem.arcade.core.Mirrors
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

// ---- Glow Glide --------------------------------------------------------------------------

class GlideSession(demo: Boolean) : EndlessSession<Glide>(GameKind.GLIDE, demo, Glide()) {
    private val trail = ArrayDeque<Pair<Double, Double>>()
    private val wall = Path()
    private var k = 1f
    private var top = 0f
    private var left = 0f

    private fun sx(x: Double) = left + ((x - game.x) * k).toFloat()
    private fun sy(y: Double) = top + ((1 - y) * k).toFloat()

    override fun update(dt: Double) {
        if (demo) {
            if (game.over) game = Glide()
            val (low, high) = game.caveAt(game.x + game.speed() * 0.15)
            if (game.y + game.vy * 0.12 < (low + high) / 2) game.press() else game.release()
        }
        game.update(dt)
        trail.addLast(game.x to game.y)
        while (trail.size > 26) trail.removeFirst()
        emit(game.cues) { cue ->
            when (cue.kind) {
                Cue.Kind.COIN -> {
                    fx.burst(sx(cue.x), sy(cue.y), kind.b, if (demo) 6 else 14, k * 1.2f, k * 0.015f)
                    fx.label(sx(cue.x), sy(cue.y) - k * 0.08f, cue.label, kind.b, k * 0.08f)
                }
                Cue.Kind.DIE -> fx.burst(sx(cue.x), sy(cue.y), kind.a, 36, k * 1.8f, k * 0.02f)
                else -> Unit
            }
        }
        fx.update(dt.toFloat())
    }

    override fun draw(c: Canvas, w: Int, h: Int, now: Long) {
        backdrop.draw(c, w, h, 0.5f, 0.2f)
        k = min(h * 0.62f, w * 1.4f)
        top = (h - k) / 2f + h * 0.04f
        left = w * 0.25f
        // Cave walls: filled from the screen edge to the cave line, with a neon rim.
        for (upper in listOf(true, false)) {
            wall.reset()
            val edge = if (upper) 0f else h.toFloat()
            var first = true
            for (s in game.slices) {
                val x = sx(s.x)
                if (x < -k * 0.1f || x > w + k * 0.1f) continue
                val y = sy(if (upper) s.high else s.low)
                if (first) {
                    wall.moveTo(x, edge)
                    first = false
                }
                wall.lineTo(x, y)
            }
            wall.lineTo(w + k * 0.1f, edge)
            wall.close()
            fill.color = 0xFF07222B.toInt()
            c.drawPath(wall, fill)
            line.strokeWidth = k * 0.012f
            line.color = kind.a
            c.drawPath(wall, line)
        }
        for (s in game.sparks) {
            if (s.taken) continue
            val x = sx(s.x)
            val y = sy(s.y)
            if (x < -20 || x > w + 20) continue
            val r = k * (0.022f + 0.005f * sin(now / 110f))
            fill.shader = RadialGradient(x, y, r * 3, withAlpha(kind.b, 0.6f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            c.drawCircle(x, y, r * 3, fill)
            fill.shader = null
            fill.color = kind.b
            c.drawCircle(x, y, r, fill)
        }
        var i = 0
        for ((tx, ty) in trail) {
            val a = i / trail.size.toFloat()
            fill.color = withAlpha(kind.a, a * 0.5f)
            c.drawCircle(sx(tx), sy(ty), (Glide.RADIUS * k).toFloat() * a, fill)
            i++
        }
        if (!game.over) {
            val x = sx(game.x)
            val y = sy(game.y)
            val r = (Glide.RADIUS * k).toFloat()
            fill.shader = RadialGradient(x, y, r * 3.2f, withAlpha(kind.a, if (game.holding) 0.9f else 0.6f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            c.drawCircle(x, y, r * 3.2f, fill)
            fill.shader = null
            fill.color = Color.WHITE
            c.drawCircle(x, y, r, fill)
        }
        fx.draw(c)
        drawScore(c, w, h, game.score.toString(), if (game.x < 1.5) "Hold to rise, let go to fall" else null)
    }

    override fun touch(x: Float, y: Float, w: Int, h: Int) = game.press()
    override fun release() = game.release()
}

// ---- Lane Catch --------------------------------------------------------------------------

class LanesSession(demo: Boolean) : EndlessSession<Lanes>(GameKind.LANES, demo, Lanes()) {
    private val path = Path()
    private var laneW = 1f
    private var x0 = 0f
    private var top = 0f
    private var bottom = 0f

    private fun lx(lane: Double) = x0 + ((lane + 0.5) * laneW).toFloat()
    private fun ly(y: Double) = bottom - ((y / 1.0) * (bottom - top)).toFloat()

    override fun update(dt: Double) {
        if (demo) {
            if (game.over) game = Lanes()
            val near = game.drops.filter { it.y > Lanes.CATCH_Y - 0.05 }.minOfOrNull { it.y }
            if (near != null) {
                val row = game.drops.filter { abs(it.y - near) < 0.02 }
                val bad = row.filter { it.kind == Lanes.Kind.BOMB }.map { it.lane }.toSet()
                val landing = game.drops.filter { it.kind == Lanes.Kind.BOMB && it.y < Lanes.CATCH_Y + 0.12 }.map { it.lane }.toSet()
                fun clear(to: Int) = (min(to, game.lane)..max(to, game.lane)).none { it in landing }
                val good = row.filter { it.kind != Lanes.Kind.BOMB }.map { it.lane }
                val want = good.firstOrNull { it !in bad && clear(it) }
                    ?: (0..2).filter { it !in bad && clear(it) }.minByOrNull { abs(it - game.lane) } ?: game.lane
                if (want < game.lane) game.steer(-1) else if (want > game.lane) game.steer(1)
            }
        }
        game.update(dt)
        emit(game.cues) { cue ->
            when (cue.kind) {
                Cue.Kind.COIN, Cue.Kind.PERFECT -> {
                    val col = if (cue.kind == Cue.Kind.PERFECT) 0xFFFFEA00.toInt() else kind.a
                    fx.burst(lx(cue.x), ly(Lanes.CATCH_Y), col, if (demo) 6 else 14, laneW * 2.5f, laneW * 0.05f)
                    fx.label(lx(cue.x), ly(Lanes.CATCH_Y) - laneW * 0.5f, cue.label, col, laneW * 0.3f)
                }
                Cue.Kind.DIE -> fx.burst(lx(cue.x), ly(Lanes.CATCH_Y), kind.b, 40, laneW * 4f, laneW * 0.07f)
                else -> Unit
            }
        }
        fx.update(dt.toFloat())
    }

    override fun draw(c: Canvas, w: Int, h: Int, now: Long) {
        backdrop.draw(c, w, h, 0.85f, 0.25f)
        laneW = min(w * 0.28f, h * 0.18f)
        x0 = (w - laneW * Lanes.LANES) / 2f
        top = h * 0.2f
        bottom = h * 0.86f
        // Lanes with moving dashes.
        for (l in 0..Lanes.LANES) {
            val x = x0 + l * laneW
            line.strokeWidth = laneW * 0.02f
            line.color = withAlpha(kind.a, 0.35f)
            c.drawLine(x, top - laneW, x, bottom + laneW * 0.6f, line)
        }
        val off = ((game.time * game.speed() * (bottom - top)) % (laneW * 0.8)).toFloat()
        line.color = withAlpha(Color.WHITE, 0.07f)
        line.strokeWidth = laneW * 0.05f
        for (l in 0 until Lanes.LANES) {
            var y = top - laneW + off
            while (y < bottom) {
                c.drawLine(lx(l.toDouble()), y, lx(l.toDouble()), y + laneW * 0.3f, line)
                y += laneW * 0.8f
            }
        }
        // Drops.
        for (d in game.drops) {
            val x = lx(d.lane.toDouble())
            val y = ly(d.y)
            val r = laneW * 0.22f
            when (d.kind) {
                Lanes.Kind.GEM -> {
                    path.reset()
                    path.moveTo(x, y - r)
                    path.lineTo(x + r * 0.8f, y)
                    path.lineTo(x, y + r)
                    path.lineTo(x - r * 0.8f, y)
                    path.close()
                    fill.color = kind.a
                    c.drawPath(path, fill)
                    fill.color = 0x66FFFFFF
                    c.drawCircle(x - r * 0.2f, y - r * 0.3f, r * 0.18f, fill)
                }
                Lanes.Kind.STAR -> {
                    fill.shader = RadialGradient(x, y, r * 2.4f, 0x99FFEA00.toInt(), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    c.drawCircle(x, y, r * 2.4f, fill)
                    fill.shader = null
                    star(c, x, y, r * 1.1f, 0xFFFFEA00.toInt())
                }
                Lanes.Kind.BOMB -> {
                    fill.color = 0xFF1A1A1A.toInt()
                    c.drawCircle(x, y, r * 1.05f, fill)
                    line.color = kind.b
                    line.strokeWidth = r * 0.16f
                    c.drawCircle(x, y, r * 1.05f, line)
                    fill.color = withAlpha(kind.b, 0.6f + 0.4f * sin(now / 70f))
                    c.drawCircle(x + r * 0.6f, y - r * 0.9f, r * 0.25f, fill)
                }
            }
        }
        // Player.
        if (!game.over) {
            val x = lx(game.laneShown)
            val y = ly(Lanes.CATCH_Y)
            fill.shader = RadialGradient(x, y, laneW * 0.6f, withAlpha(kind.a, 0.5f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            c.drawCircle(x, y, laneW * 0.6f, fill)
            fill.shader = null
            fill.color = Color.WHITE
            rect.set(x - laneW * 0.3f, y - laneW * 0.12f, x + laneW * 0.3f, y + laneW * 0.12f)
            c.drawRoundRect(rect, laneW * 0.12f, laneW * 0.12f, fill)
        }
        if (!demo && game.combo >= 5) {
            text.color = kind.a
            text.textSize = laneW * 0.25f
            c.drawText("combo ×${1 + game.combo / 10}", w / 2f, bottom + laneW * 0.75f, text)
        }
        fx.draw(c)
        drawScore(c, w, h, game.score.toString(), if (game.time < 4) "Tap left or right to switch lanes" else null)
    }

    private fun star(c: Canvas, x: Float, y: Float, r: Float, color: Int) {
        path.reset()
        for (i in 0 until 10) {
            val a = Math.PI / 5 * i - Math.PI / 2
            val rr = if (i % 2 == 0) r else r * 0.45f
            val px = x + (kotlin.math.cos(a) * rr).toFloat()
            val py = y + (kotlin.math.sin(a) * rr).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        fill.color = color
        c.drawPath(path, fill)
    }

    override fun touch(x: Float, y: Float, w: Int, h: Int) = game.steer(if (x < w / 2f) -1 else 1)
}

// ---- Laser Mirrors -----------------------------------------------------------------------

class MirrorSession(demo: Boolean, level: Int) : Session(GameKind.MIRROR, demo), Puzzle {
    var game: Mirrors = Mirrors.create(level)
        private set
    private var cell = 1f
    private var ox = 0f
    private var oy = 0f
    private var hintCell: Pair<Int, Int>? = null
    private var demoWait = 0.8
    private var flash = 0f
    private val beamPath = Path()

    override var justSolved = false
        private set
    override val score: Int get() = game.level
    override val over: Boolean get() = false
    override val level: Int get() = game.level
    override val moves: Int get() = game.moves

    override fun ackSolved() {
        justSolved = false
    }

    override fun load(level: Int) {
        game = Mirrors.create(level)
        hintCell = null
        justSolved = false
    }

    override fun restart() = load(game.level)

    override fun undo(): Boolean {
        hintCell = null
        return game.undo()
    }

    override fun showHint(): Boolean {
        hintCell = game.hint()
        return hintCell != null
    }

    override fun update(dt: Double) {
        flash = max(0f, flash - dt.toFloat() * 2f)
        if (demo) {
            demoWait -= dt
            if (demoWait <= 0) {
                demoWait = 0.7
                if (game.solved()) load(1 + Random.nextInt(10)) else game.hint()?.let { turn(it.first, it.second) }
            }
        }
        fx.update(dt.toFloat())
    }

    private fun turn(c: Int, r: Int) {
        if (!game.turn(c, r)) return
        if (hintCell == (c to r)) hintCell = null
        if (!demo) onCue?.invoke(Cue(Cue.Kind.MOVE))
        if (game.solved()) {
            flash = 1f
            justSolved = !demo
            if (!demo) onCue?.invoke(Cue(Cue.Kind.WIN))
            val t = game.target
            fx.burst(ox + (t.first + 0.5f) * cell, oy + (t.second + 0.5f) * cell, kind.b, 30, cell * 6, cell * 0.08f)
        }
    }

    override fun draw(c: Canvas, w: Int, h: Int, now: Long) {
        backdrop.draw(c, w, h, 0.5f, 0.15f + flash * 0.3f)
        cell = min(w * 0.86f / (game.cols + 0.6f), h * 0.66f / game.rows)
        ox = (w - cell * game.cols) / 2f + cell * 0.3f
        oy = (h - cell * game.rows) / 2f + h * 0.03f
        // Tiles.
        for (r in 0 until game.rows) for (col in 0 until game.cols) {
            val x = ox + col * cell
            val y = oy + r * cell
            rect.set(x + cell * 0.04f, y + cell * 0.04f, x + cell * 0.96f, y + cell * 0.96f)
            val m = game.at(col, r)
            fill.color = when {
                m == Mirrors.WALL -> 0xFF3A2430.toInt()
                hintCell == (col to r) -> withAlpha(0xFFFFEA00.toInt(), 0.25f + 0.25f * sin(now / 120f))
                else -> 0x14FFFFFF
            }
            c.drawRoundRect(rect, cell * 0.14f, cell * 0.14f, fill)
            if (m == Mirrors.SLASH || m == Mirrors.BACKSLASH) {
                val i = cell * 0.2f
                line.strokeWidth = cell * 0.12f
                line.color = 0xFFCFD8DC.toInt()
                if (m == Mirrors.SLASH) c.drawLine(x + i, y + cell - i, x + cell - i, y + i, line)
                else c.drawLine(x + i, y + i, x + cell - i, y + cell - i, line)
                line.strokeWidth = cell * 0.04f
                line.color = Color.WHITE
                if (m == Mirrors.SLASH) c.drawLine(x + i, y + cell - i, x + cell - i, y + i, line)
                else c.drawLine(x + i, y + i, x + cell - i, y + cell - i, line)
            }
        }
        // Target.
        val (tc, tr) = game.target
        val tx = ox + (tc + 0.5f) * cell
        val ty = oy + (tr + 0.5f) * cell
        val solved = game.solved()
        fill.shader = RadialGradient(tx, ty, cell * 0.9f, withAlpha(if (solved) kind.b else kind.a, 0.7f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawCircle(tx, ty, cell * 0.9f, fill)
        fill.shader = null
        line.strokeWidth = cell * 0.07f
        line.color = if (solved) kind.b else Color.WHITE
        c.drawCircle(tx, ty, cell * 0.28f, line)
        // Emitter.
        val ey = oy + (game.sourceRow + 0.5f) * cell
        fill.color = kind.a
        rect.set(ox - cell * 0.55f, ey - cell * 0.22f, ox - cell * 0.05f, ey + cell * 0.22f)
        c.drawRoundRect(rect, cell * 0.08f, cell * 0.08f, fill)
        // Beam: a wide glow and a bright core.
        beamPath.reset()
        game.beam().forEachIndexed { i, (bx, by) ->
            val px = ox + (bx * cell).toFloat()
            val py = oy + (by * cell).toFloat()
            if (i == 0) beamPath.moveTo(px, py) else beamPath.lineTo(px, py)
        }
        line.strokeWidth = cell * 0.22f
        line.color = withAlpha(kind.a, 0.35f + 0.1f * sin(now / 90f))
        c.drawPath(beamPath, line)
        line.strokeWidth = cell * 0.06f
        line.color = 0xFFFFE0E6.toInt()
        c.drawPath(beamPath, line)
        fx.draw(c)
        drawScore(c, w, h, "Level ${game.level}", if (!demo) "${game.moves} moves · tap a mirror to turn it" else null)
    }

    override fun touch(x: Float, y: Float, w: Int, h: Int) {
        if (game.solved()) return
        val col = ((x - ox) / cell).toInt()
        val r = ((y - oy) / cell).toInt()
        if (x < ox || y < oy || col >= game.cols || r >= game.rows) return
        turn(col, r)
    }
}

// ---- Echo --------------------------------------------------------------------------------

class EchoSession(demo: Boolean) : EndlessSession<Echo>(GameKind.ECHO, demo, Echo()) {
    private var size = 1f
    private var ox = 0f
    private var oy = 0f
    private var demoWait = 0.0
    private var shake = 0f

    override fun update(dt: Double) {
        if (demo) {
            if (game.over || game.score > 8) game = Echo()
            demoWait -= dt
            if (game.phase == Echo.Phase.INPUT && demoWait <= 0) {
                game.pressPad(game.sequence[game.progress])
                demoWait = 0.35
            }
        }
        game.update(dt)
        shake = max(0f, shake - dt.toFloat() * 3f)
        emit(game.cues) { cue ->
            when (cue.kind) {
                Cue.Kind.PERFECT -> fx.label(ox + size * 1.5f, oy - size * 0.2f, "Round ${game.score}", kind.b, size * 0.3f)
                Cue.Kind.DIE -> shake = 1f
                else -> Unit
            }
        }
        fx.update(dt.toFloat())
    }

    override fun draw(c: Canvas, w: Int, h: Int, now: Long) {
        backdrop.draw(c, w, h, 0.5f, 0.2f)
        size = min(w * 0.86f, h * 0.6f) / 3f
        ox = (w - size * 3) / 2f + sin(now / 20f) * shake * size * 0.08f
        oy = (h - size * 3) / 2f + h * 0.04f
        for (i in 0 until game.pads) {
            val x = ox + (i % 3) * size
            val y = oy + (i / 3) * size
            val col = PALETTE[i]
            val on = game.lit == i
            if (on) {
                fill.shader = RadialGradient(x + size / 2, y + size / 2, size * 0.9f, withAlpha(col, 0.75f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                c.drawCircle(x + size / 2, y + size / 2, size * 0.9f, fill)
                fill.shader = null
            }
            rect.set(x + size * 0.07f, y + size * 0.07f, x + size * 0.93f, y + size * 0.93f)
            fill.color = withAlpha(col, if (on) 1f else 0.22f)
            c.drawRoundRect(rect, size * 0.2f, size * 0.2f, fill)
            line.strokeWidth = size * 0.025f
            line.color = withAlpha(col, 0.7f)
            c.drawRoundRect(rect, size * 0.2f, size * 0.2f, line)
        }
        // Status and progress dots.
        text.color = Color.WHITE
        text.textSize = size * 0.22f
        val status = when (game.phase) {
            Echo.Phase.SHOW -> "Watch…"
            Echo.Phase.INPUT -> "Your turn"
            Echo.Phase.PAUSE -> if (game.score == 0) "Get ready" else "Nice!"
        }
        if (!demo) c.drawText(status, w / 2f, oy + size * 3 + size * 0.45f, text)
        val n = game.sequence.size
        val dot = min(size * 0.08f, w * 0.8f / (n * 3f))
        for (i in 0 until n) {
            fill.color = if (game.phase == Echo.Phase.INPUT && i < game.progress) kind.b else 0x40FFFFFF
            c.drawCircle(w / 2f + (i - (n - 1) / 2f) * dot * 3f, oy - size * 0.25f, dot, fill)
        }
        fx.draw(c)
        drawScore(c, w, h, game.score.toString())
    }

    override fun touch(x: Float, y: Float, w: Int, h: Int) {
        if (x < ox || y < oy || x > ox + size * 3 || y > oy + size * 3) return
        game.pressPad(((y - oy) / size).toInt().coerceIn(0, 2) * 3 + ((x - ox) / size).toInt().coerceIn(0, 2))
    }
}
