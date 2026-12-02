package com.hamxanadeem.arcade.core

import kotlin.math.max

/**
 * Echo: pads light up in a sequence. Repeat it. Each round adds one more step and
 * plays a little faster.
 */
class Echo(seed: Long = System.nanoTime(), val pads: Int = 9) : Endless {
    enum class Phase { SHOW, INPUT, PAUSE }

    private val rng = Rng(seed)
    val sequence = ArrayList<Int>()
    var phase = Phase.PAUSE
        private set
    /** The pad lit right now while showing (or the last one you pressed), or -1. */
    var lit = -1
        private set
    var litTime = 0.0
        private set
    private var index = 0
    private var timer = 0.8
    override var score = 0
        private set
    override var over = false
        private set
    override val cues = ArrayList<Cue>()

    init {
        repeat(3) { sequence += rng.int(pads) }
    }

    /** How long each step is lit while showing. */
    fun onTime() = max(0.22, 0.5 - score * 0.015)
    private fun offTime() = onTime() * 0.45

    /** How far the player has got in this round's input. */
    val progress: Int get() = if (phase == Phase.INPUT) index else 0

    override fun update(dt: Double) {
        if (over) return
        litTime += dt
        timer -= dt
        when (phase) {
            Phase.PAUSE -> if (timer <= 0) {
                phase = Phase.SHOW
                index = 0
                light(sequence[0])
                timer = onTime()
            }
            Phase.SHOW -> if (timer <= 0) {
                if (lit >= 0) {
                    lit = -1
                    timer = offTime()
                } else {
                    index++
                    if (index >= sequence.size) {
                        phase = Phase.INPUT
                        index = 0
                    } else {
                        light(sequence[index])
                        timer = onTime()
                    }
                }
            }
            Phase.INPUT -> if (lit >= 0 && litTime > 0.25) lit = -1
        }
    }

    private fun light(p: Int) {
        lit = p
        litTime = 0.0
    }

    override fun tap() {}

    /** The player presses pad [p]. */
    fun pressPad(p: Int) {
        if (over || phase != Phase.INPUT) return
        light(p)
        if (sequence[index] != p) {
            over = true
            cues += Cue(Cue.Kind.DIE)
            return
        }
        index++
        cues += Cue(Cue.Kind.TAP, p.toDouble())
        if (index >= sequence.size) {
            score++
            cues += Cue(Cue.Kind.PERFECT, label = "+1")
            sequence += rng.int(pads)
            phase = Phase.PAUSE
            timer = 0.7
        }
    }

    override fun revive() {
        over = false
        phase = Phase.PAUSE
        timer = 0.9
        lit = -1
    }
}
