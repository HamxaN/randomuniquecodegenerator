package com.hamxanadeem.arcade.core

/** A small, fast, deterministic random number generator (xorshift64*). */
class Rng(seed: Long) {
    private var s: Long = if (seed == 0L) 0x2545F4914F6CDD1DL else seed

    fun nextLong(): Long {
        var x = s
        x = x xor (x ushr 12)
        x = x xor (x shl 25)
        x = x xor (x ushr 27)
        s = x
        return x * 0x2545F4914F6CDD1DL
    }

    fun next(): Double = (nextLong() ushr 11).toDouble() / (1L shl 53).toDouble()

    fun range(a: Double, b: Double) = a + (b - a) * next()

    fun int(n: Int): Int = (next() * n).toInt().coerceIn(0, n - 1)

    fun chance(p: Double) = next() < p
}

/** Something that happened, for sound, haptics and particles. Positions are in world units. */
data class Cue(val kind: Kind, val x: Double = 0.0, val y: Double = 0.0, val label: String = "") {
    enum class Kind { TAP, SCORE, PERFECT, GOOD, MISS, COIN, DIE, WIN, MOVE, BAD }
}

/** What every endless game in the arcade looks like from the app's side. */
interface Endless {
    val score: Int
    val over: Boolean

    /** Things that happened since the app last looked. */
    val cues: MutableList<Cue>

    /** Advances the game by [dt] seconds. */
    fun update(dt: Double)

    /** A tap anywhere on the screen. */
    fun tap()

    /** Brings the player back once (after a rewarded ad). */
    fun revive()

    /** A finger goes down / comes up (for hold-to-act games). Defaults to a tap. */
    fun press() = tap()
    fun release() {}

    /** Left (-1) or right (+1), for lane games. Defaults to a tap. */
    fun steer(dir: Int) = tap()
}
