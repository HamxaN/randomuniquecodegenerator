package com.hamxanadeem.arcade.core

import kotlin.math.abs
import kotlin.math.max

/**
 * Pulse: rings grow from the centre toward a target circle. Tap the moment a ring
 * meets the circle. Perfect timing builds a combo; red rings must be left alone.
 * Three misses and the run is over.
 */
class Pulse(seed: Long = System.nanoTime()) : Endless {
    enum class Kind { NORMAL, GOLD, DANGER }

    class Ring(val spawn: Double, val travel: Double, val kind: Kind) {
        val arrive: Double get() = spawn + travel
        var judged = false
        var result: Cue.Kind? = null

        /** Radius relative to the target circle (1.0 = on it). */
        fun radius(t: Double) = ((t - spawn) / travel).coerceAtLeast(0.0)
    }

    companion object {
        const val PERFECT = 0.06
        const val GOOD = 0.13
        const val WINDOW = 0.30
        const val LIVES = 3
    }

    private val rng = Rng(seed)
    val rings = ArrayList<Ring>()
    var time = 0.0
        private set
    private var nextSpawn = 0.8
    var combo = 0
        private set
    var best = 0
        private set
    var lives = LIVES
        private set
    override var score = 0
        private set
    override val over: Boolean get() = lives <= 0
    override val cues = ArrayList<Cue>()

    fun interval() = max(0.4, 0.95 - 0.011 * time)
    fun travel() = max(0.8, 1.55 - 0.009 * time)
    fun multiplier() = 1 + combo / 8

    private fun spawn(at: Double) {
        val kind = when {
            time > 15 && rng.chance(0.13) -> Kind.DANGER
            rng.chance(0.08) -> Kind.GOLD
            else -> Kind.NORMAL
        }
        rings += Ring(at, travel(), kind)
    }

    override fun update(dt: Double) {
        if (over) return
        time += dt
        while (nextSpawn <= time + travel()) {
            // Rings are scheduled so they *arrive* on the beat.
            val at = nextSpawn
            spawn(at)
            if (time > 8 && rng.chance(0.22)) spawn(at + interval() / 2)
            nextSpawn += interval()
        }
        for (r in rings) {
            if (r.judged || time < r.arrive + GOOD + 0.05) continue
            r.judged = true
            if (r.kind == Kind.DANGER) {
                r.result = Cue.Kind.SCORE
                score += 1
            } else {
                miss(r)
            }
        }
        rings.removeAll { it.judged && time > it.arrive + 0.5 }
    }

    private fun miss(r: Ring?) {
        r?.result = Cue.Kind.MISS
        combo = 0
        lives--
        cues += Cue(Cue.Kind.MISS, label = "MISS")
        if (lives <= 0) cues += Cue(Cue.Kind.DIE)
    }

    override fun tap() {
        if (over) return
        val r = rings.filter { !it.judged }.minByOrNull { abs(it.arrive - time) }
        if (r == null || abs(r.arrive - time) > WINDOW) {
            // Tapping at nothing breaks the combo but costs no life.
            combo = 0
            cues += Cue(Cue.Kind.BAD)
            return
        }
        r.judged = true
        if (r.kind == Kind.DANGER) {
            miss(r)
            return
        }
        val d = abs(r.arrive - time)
        val gold = if (r.kind == Kind.GOLD) 2 else 1
        when {
            d <= PERFECT -> {
                combo++
                score += 3 * multiplier() * gold
                r.result = Cue.Kind.PERFECT
                cues += Cue(Cue.Kind.PERFECT, label = "PERFECT")
            }
            d <= GOOD -> {
                combo++
                score += multiplier() * gold
                r.result = Cue.Kind.GOOD
                cues += Cue(Cue.Kind.GOOD, label = "GOOD")
            }
            else -> miss(r)
        }
        best = max(best, combo)
    }

    /** The next ring the player should act on (for the demo and tests). */
    fun nextToTap(): Ring? = rings.filter { !it.judged && it.kind != Kind.DANGER }.minByOrNull { it.arrive }

    override fun revive() {
        lives = 2
        rings.clear()
        nextSpawn = time + 1.0
    }
}
