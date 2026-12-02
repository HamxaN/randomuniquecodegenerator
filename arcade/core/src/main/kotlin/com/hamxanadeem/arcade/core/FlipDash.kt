package com.hamxanadeem.arcade.core

import kotlin.math.min
import kotlin.math.sqrt

/**
 * Flip Dash: you run through a corridor. Tap to flip gravity and fall to the
 * ceiling (or back to the floor). Dodge the spikes, grab the orbs.
 *
 * The corridor is 1 unit tall (y = 0 floor, 1 ceiling); x is distance travelled.
 */
class FlipDash(seed: Long = System.nanoTime()) : Endless {
    enum class Side { FLOOR, CEILING }

    data class Spike(val x: Double, val w: Double, val h: Double, val side: Side)
    class Orb(val x: Double, val y: Double) {
        var taken = false
    }

    companion object {
        const val SIZE = 0.09
        const val GRAVITY = 9.0
        const val PLAYER_X = 0.0
        /** Seconds to fall from one side to the other. */
        val FLIP_TIME = sqrt(2 * (1 - SIZE) / GRAVITY)
    }

    private val rng = Rng(seed)
    val spikes = ArrayList<Spike>()
    val orbs = ArrayList<Orb>()
    /** Distance run; the player's x. */
    var x = 0.0
        private set
    /** The player's bottom edge (0..1-SIZE). */
    var y = 0.0
        private set
    var vy = 0.0
        private set
    var gravityUp = false
        private set
    var grounded = true
        private set
    var time = 0.0
        private set
    private var coins = 0
    private var lastEnd = 1.6
    private var lastSide = Side.CEILING
    override val score: Int get() = (x * 10).toInt() + coins * 25
    override var over = false
        private set
    override val cues = ArrayList<Cue>()

    init {
        repeat(8) { addSpike() }
    }

    fun speed(): Double = min(2.3, 1.0 + 0.014 * time)

    private fun addSpike() {
        // Room to flip: the fall time at the speed we'll be going, plus a margin.
        val v = min(2.3, 1.0 + 0.014 * (lastEnd / 1.2))
        val minGap = v * (FLIP_TIME + 0.18) + SIZE
        val gap = minGap + rng.range(0.0, 0.9)
        val w = rng.range(0.12, 0.3)
        val h = rng.range(0.18, 0.36)
        // Switch sides more often than not, so you have to keep flipping.
        val side = if (rng.chance(0.65)) (if (lastSide == Side.FLOOR) Side.CEILING else Side.FLOOR) else lastSide
        val sx = lastEnd + gap
        spikes += Spike(sx, w, h, side)
        // An orb in the gap, on the side you'll want to be.
        if (rng.chance(0.45)) {
            val oy = if (side == Side.FLOOR) 0.82 else 0.18
            orbs += Orb(sx + w / 2, oy)
        }
        lastEnd = sx + w
        lastSide = side
    }

    override fun update(dt: Double) {
        if (over) return
        time += dt
        x += speed() * dt
        // Gravity toward the current side.
        val g = if (gravityUp) GRAVITY else -GRAVITY
        vy += g * dt
        y += vy * dt
        grounded = false
        if (y <= 0) {
            y = 0.0
            vy = 0.0
            grounded = !gravityUp
        } else if (y >= 1 - SIZE) {
            y = 1 - SIZE
            vy = 0.0
            grounded = gravityUp
        }
        // Collisions: the spike's box, shrunk a little so near misses feel fair.
        for (s in spikes) {
            if (s.x > x + SIZE) break
            if (s.x + s.w < x) continue
            val bottom = if (s.side == Side.FLOOR) 0.0 else 1 - s.h
            val top = bottom + s.h
            val inset = 0.025
            if (x + SIZE - inset > s.x && x + inset < s.x + s.w && y + SIZE - inset > bottom && y + inset < top - if (s.side == Side.FLOOR) 0.04 else 0.0) {
                over = true
                cues += Cue(Cue.Kind.DIE, x, y)
                return
            }
        }
        for (o in orbs) {
            if (o.taken || o.x > x + 0.3) continue
            if (kotlin.math.abs(o.x - (x + SIZE / 2)) < 0.08 && kotlin.math.abs(o.y - (y + SIZE / 2)) < 0.12) {
                o.taken = true
                coins++
                cues += Cue(Cue.Kind.COIN, o.x, o.y, "+25")
            }
        }
        spikes.removeAll { it.x + it.w < x - 1.5 }
        orbs.removeAll { it.x < x - 1.5 }
        while (lastEnd < x + 6) addSpike()
    }

    override fun tap() {
        if (over || !grounded) return
        gravityUp = !gravityUp
        grounded = false
        cues += Cue(Cue.Kind.TAP, x, y)
    }

    /** The next spike ahead of the player that could hit them. */
    fun nextSpike(): Spike? = spikes.firstOrNull { it.x + it.w > x }

    override fun revive() {
        over = false
        // Clear the spike that got you and the next few metres.
        spikes.removeAll { it.x < x + 1.2 && it.x + it.w > x - 0.2 }
        y = if (gravityUp) 1 - SIZE else 0.0
        vy = 0.0
        grounded = true
    }
}
