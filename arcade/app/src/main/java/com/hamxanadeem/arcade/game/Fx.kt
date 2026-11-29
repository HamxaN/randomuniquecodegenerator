package com.hamxanadeem.arcade.game

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** The four games and their neon palettes. */
enum class GameKind(val title: String, val tagline: String, val a: Int, val b: Int, val bgTop: Int, val bgBottom: Int) {
    ORBIT("Orbit Hop", "Tap to let go. Catch the next orbit.", 0xFF7C4DFF.toInt(), 0xFF18FFFF.toInt(), 0xFF120B2E.toInt(), 0xFF05030F.toInt()),
    FLIP("Flip Dash", "Tap to flip gravity. Dodge the spikes.", 0xFFFF4081.toInt(), 0xFFFFAB40.toInt(), 0xFF2A0A1E.toInt(), 0xFF0C0410.toInt()),
    SORT("Ring Sort", "Sort the rings. Calm, endless puzzles.", 0xFF1DE9B6.toInt(), 0xFF64FFDA.toInt(), 0xFF052523.toInt(), 0xFF02100F.toInt()),
    PULSE("Pulse", "Tap on the beat. Never touch red.", 0xFFFF6EC7.toInt(), 0xFFFFEA00.toInt(), 0xFF240722.toInt(), 0xFF0A0310.toInt()),
}

/** Bright colours for rings, planets and pickups. */
val PALETTE = intArrayOf(
    0xFFFF5252.toInt(), 0xFF448AFF.toInt(), 0xFFFFD740.toInt(), 0xFF69F0AE.toInt(), 0xFFE040FB.toInt(),
    0xFFFF9100.toInt(), 0xFF18FFFF.toInt(), 0xFFF5F5F5.toInt(), 0xFF8D6E63.toInt(), 0xFFB2FF59.toInt(),
)

fun withAlpha(color: Int, a: Float): Int = (color and 0x00FFFFFF) or (((a.coerceIn(0f, 1f) * ((color ushr 24) and 0xFF)).toInt()) shl 24)

/** Particles and floating text, in screen pixels. */
class Particles {
    private class P(var x: Float, var y: Float, var vx: Float, var vy: Float, var life: Float, val max: Float, val color: Int, val size: Float)
    private class T(val x: Float, var y: Float, var life: Float, val text: String, val color: Int, val size: Float)

    private val ps = ArrayList<P>()
    private val ts = ArrayList<T>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }

    fun burst(x: Float, y: Float, color: Int, n: Int = 16, speed: Float = 500f, size: Float = 8f) {
        repeat(n) {
            val a = Random.nextFloat() * 6.283f
            val s = speed * (0.3f + Random.nextFloat() * 0.7f)
            ps += P(x, y, cos(a) * s, sin(a) * s, 0f, 0.4f + Random.nextFloat() * 0.4f, color, size * (0.5f + Random.nextFloat()))
        }
        if (ps.size > 600) ps.subList(0, ps.size - 600).clear()
    }

    fun label(x: Float, y: Float, s: String, color: Int, size: Float) {
        ts += T(x, y, 0f, s, color, size)
    }

    fun update(dt: Float) {
        val it = ps.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.life += dt
            if (p.life >= p.max) {
                it.remove()
                continue
            }
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vx *= 1 - 2.5f * dt
            p.vy *= 1 - 2.5f * dt
        }
        val i2 = ts.iterator()
        while (i2.hasNext()) {
            val t = i2.next()
            t.life += dt
            t.y -= 80f * dt
            if (t.life > 0.9f) i2.remove()
        }
    }

    fun draw(c: Canvas) {
        for (p in ps) {
            val k = 1 - p.life / p.max
            paint.color = withAlpha(p.color, k)
            c.drawCircle(p.x, p.y, p.size * k + 1, paint)
        }
        for (t in ts) {
            val k = 1 - t.life / 0.9f
            text.color = withAlpha(t.color, k)
            text.textSize = t.size * (1 + 0.25f * (1 - k))
            c.drawText(t.text, t.x, t.y, text)
        }
    }

    fun clear() {
        ps.clear()
        ts.clear()
    }
}

/** Background gradient plus a soft glow, cached per size. */
class Backdrop(private val kind: GameKind) {
    private var w = 0
    private var h = 0
    private val paint = Paint()
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private var bg: Shader? = null

    fun draw(c: Canvas, width: Int, height: Int, glowAt: Float = 0.35f, glowStrength: Float = 0.28f) {
        if (width != w || height != h || bg == null) {
            w = width
            h = height
            bg = LinearGradient(0f, 0f, 0f, h.toFloat(), kind.bgTop, kind.bgBottom, Shader.TileMode.CLAMP)
        }
        paint.shader = bg
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        val r = maxOf(w, h) * 0.6f
        glow.shader = RadialGradient(w / 2f, h * glowAt, r, withAlpha(kind.a, glowStrength), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawCircle(w / 2f, h * glowAt, r, glow)
    }
}
