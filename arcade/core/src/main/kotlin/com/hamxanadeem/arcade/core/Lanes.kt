package com.hamxanadeem.arcade.core

import kotlin.math.min

/**
 * Lane Catch: three lanes, things falling toward you. Tap the left or right side to
 * switch lanes. Catch gems, dodge bombs. It keeps getting faster.
 *
 * Objects fall from y = 1 (top) to y = 0 (your row).
 */
class Lanes(seed: Long = System.nanoTime()) : Endless {
    enum class Kind { GEM, BOMB, STAR }

    class Drop(val lane: Int, var y: Double, val kind: Kind) {
        var done = false
    }

    companion object {
        const val LANES = 3
        const val CATCH_Y = 0.08
    }

    private val rng = Rng(seed)
    val drops = ArrayList<Drop>()
    var lane = 1
        private set
    /** Smoothly animated lane position, for drawing. */
    var laneShown = 1.0
        private set
    var time = 0.0
        private set
    private var nextRow = 0.6
    private var lastSafe = 1
    private var gems = 0
    var combo = 0
        private set
    override var score = 0
        private set
    override var over = false
        private set
    override val cues = ArrayList<Cue>()

    fun speed() = min(1.35, 0.45 + 0.011 * time)
    /** Distance between rows; never so close that a dodge becomes impossible. */
    private fun rowGap() = maxOf(0.48, 0.9 / (1 + time * 0.02))

    private fun spawnRow() {
        // Bombs never block all three lanes, and a row with two bombs leaves the free lane
        // next to the lane you'll need from the row before.
        val bombs = when {
            time < 6 -> if (rng.chance(0.3)) 1 else 0
            rng.chance(0.3) -> 2
            else -> 1
        }
        val lanes = mutableListOf(0, 1, 2)
        val bombLanes = if (bombs == 2) {
            // Keep the free lane next to (or the same as) the last safe one: one tap away at most.
            val free = (lastSafe + rng.int(3) - 1).coerceIn(0, 2)
            lanes.remove(free)
            lanes.toList().also { lanes.clear(); lanes += free }
        } else {
            (0 until bombs).map { lanes.removeAt(rng.int(lanes.size)) }
        }
        lastSafe = if (lastSafe in lanes) lastSafe else lanes.minByOrNull { kotlin.math.abs(it - lastSafe) } ?: lastSafe
        for (l in bombLanes) drops += Drop(l, 1.05, Kind.BOMB)
        if (lanes.isNotEmpty() && rng.chance(0.75)) {
            val l = lanes[rng.int(lanes.size)]
            drops += Drop(l, 1.05, if (rng.chance(0.08)) Kind.STAR else Kind.GEM)
        }
    }

    override fun update(dt: Double) {
        if (over) return
        time += dt
        laneShown += (lane - laneShown) * min(1.0, dt * 18)
        nextRow -= dt
        if (nextRow <= 0) {
            spawnRow()
            nextRow = rowGap() / speed() * 0.9
        }
        for (d in drops) {
            if (d.done) continue
            d.y -= speed() * dt
            if (d.y <= CATCH_Y && d.y > CATCH_Y - 0.08 && d.lane == lane) {
                d.done = true
                when (d.kind) {
                    Kind.BOMB -> {
                        over = true
                        cues += Cue(Cue.Kind.DIE, d.lane.toDouble(), d.y)
                        return
                    }
                    Kind.GEM, Kind.STAR -> {
                        combo++
                        gems++
                        val gain = (if (d.kind == Kind.STAR) 10 else 1) * (1 + combo / 10)
                        score += gain
                        cues += Cue(if (d.kind == Kind.STAR) Cue.Kind.PERFECT else Cue.Kind.COIN, d.lane.toDouble(), d.y, "+$gain")
                    }
                }
            } else if (d.y < -0.1) {
                d.done = true
                if (d.kind != Kind.BOMB) combo = 0
            }
        }
        drops.removeAll { it.done }
    }

    override fun tap() {}

    override fun steer(dir: Int) {
        if (over) return
        val n = (lane + dir).coerceIn(0, LANES - 1)
        if (n != lane) {
            lane = n
            cues += Cue(Cue.Kind.TAP)
        }
    }

    override fun revive() {
        over = false
        drops.removeAll { it.kind == Kind.BOMB && it.y < 0.6 }
    }
}
