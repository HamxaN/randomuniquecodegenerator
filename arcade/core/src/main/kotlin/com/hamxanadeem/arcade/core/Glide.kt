package com.hamxanadeem.arcade.core

import kotlin.math.max
import kotlin.math.min

/**
 * Glow Glide: hold to rise, let go to fall. Fly through a cave whose walls wind
 * up and down and slowly close in. Grab sparks for a bonus.
 *
 * The cave is 1 unit tall; x is distance flown. The glider sits at the left of the screen.
 */
class Glide(seed: Long = System.nanoTime()) : Endless {
    /** One slice of cave: the free space between [low] and [high] at distance [x]. */
    data class Slice(val x: Double, val low: Double, val high: Double)
    class Spark(val x: Double, val y: Double) {
        var taken = false
    }

    companion object {
        const val STEP = 0.05
        const val RADIUS = 0.035
        const val LIFT = 4.2
        const val GRAVITY = 3.2
        const val MAX_V = 1.6
    }

    private val rng = Rng(seed)
    val slices = ArrayList<Slice>()
    val sparks = ArrayList<Spark>()
    var x = 0.0
        private set
    var y = 0.5
        private set
    var vy = 0.0
        private set
    var holding = false
        private set
    var time = 0.0
        private set
    private var bonus = 0
    private var center = 0.5
    private var drift = 0.0
    override val score: Int get() = (x * 10).toInt() + bonus * 20
    override var over = false
        private set
    override val cues = ArrayList<Cue>()

    init {
        var sx = -0.5
        while (sx < 4.0) {
            slices += Slice(sx, 0.08, 0.92)
            sx += STEP
        }
        while (slices.last().x < 8) addSlice()
    }

    fun speed() = min(1.9, 0.75 + 0.012 * time)

    /** Gap height closes from 0.62 to 0.38 over the run. */
    private fun gapAt(x: Double) = max(0.38, 0.62 - x * 0.0045)

    private fun addSlice() {
        val nx = slices.last().x + STEP
        val gap = gapAt(nx)
        // The centre line wanders with limited slope, so it can always be followed.
        drift = (drift + rng.range(-0.01, 0.01)).coerceIn(-0.018, 0.018)
        center = (center + drift).coerceIn(gap / 2 + 0.04, 1 - gap / 2 - 0.04)
        if (center <= gap / 2 + 0.041 || center >= 1 - gap / 2 - 0.041) drift = -drift
        slices += Slice(nx, center - gap / 2, center + gap / 2)
        if (rng.chance(0.05)) sparks += Spark(nx, center + rng.range(-gap * 0.25, gap * 0.25))
    }

    /** The cave at distance [at] (interpolated). */
    fun caveAt(at: Double): Pair<Double, Double> {
        val i = slices.indexOfFirst { it.x >= at }.let { if (it <= 0) 1 else it }
        val a = slices[i - 1]
        val b = slices[i]
        val k = ((at - a.x) / (b.x - a.x)).coerceIn(0.0, 1.0)
        return (a.low + (b.low - a.low) * k) to (a.high + (b.high - a.high) * k)
    }

    override fun update(dt: Double) {
        if (over) return
        time += dt
        x += speed() * dt
        vy += (if (holding) LIFT else -GRAVITY) * dt
        vy = vy.coerceIn(-MAX_V, MAX_V)
        y += vy * dt
        val (low, high) = caveAt(x)
        if (y - RADIUS < low || y + RADIUS > high) {
            over = true
            cues += Cue(Cue.Kind.DIE, x, y)
            return
        }
        for (s in sparks) {
            if (!s.taken && kotlin.math.abs(s.x - x) < 0.06 && kotlin.math.abs(s.y - y) < 0.07) {
                s.taken = true
                bonus++
                cues += Cue(Cue.Kind.COIN, s.x, s.y, "+20")
            }
        }
        slices.removeAll { it.x < x - 1.0 }
        sparks.removeAll { it.x < x - 1.0 }
        while (slices.last().x < x + 4) addSlice()
    }

    override fun tap() = press()

    override fun press() {
        if (!over) holding = true
    }

    override fun release() {
        holding = false
    }

    override fun revive() {
        over = false
        val (low, high) = caveAt(x)
        y = (low + high) / 2
        vy = 0.0
        holding = false
    }
}
