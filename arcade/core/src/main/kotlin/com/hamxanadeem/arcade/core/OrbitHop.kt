package com.hamxanadeem.arcade.core

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * Orbit Hop: your comet circles a planet. Tap to let go; it flies off along the
 * tangent. Catch the next planet's orbit to score. Miss, and you drift into space.
 *
 * The world is 1 unit wide; y grows upward.
 */
class OrbitHop(seed: Long = System.nanoTime()) : Endless {
    class Planet(var x: Double, val y: Double, val radius: Double, val dir: Int, val drift: Double, val hue: Int) {
        val orbit: Double get() = radius + 0.065
        private val baseX = x
        fun move(t: Double) {
            if (drift > 0) x = (baseX + sin(t * 1.3) * drift).coerceIn(0.12, 0.88)
        }
    }

    private val rng = Rng(seed)
    val planets = ArrayList<Planet>()
    var current = 0
        private set
    var angle = -Math.PI / 2
        private set
    var flying = false
        private set
    var bx = 0.0
        private set
    var by = 0.0
        private set
    private var vx = 0.0
    private var vy = 0.0
    private var flightTime = 0.0
    var cameraY = 0.0
        private set
    var time = 0.0
        private set
    /** Consecutive catches close to the orbit line. */
    var streak = 0
        private set
    override var score = 0
        private set
    override var over = false
        private set
    override val cues = ArrayList<Cue>()

    companion object {
        const val LAUNCH_SPEED = 1.7
        const val MAX_FLIGHT = 1.5
    }

    init {
        planets += Planet(0.5, 0.35, 0.07, 1, 0.0, 0)
        repeat(6) { addPlanet() }
        place()
    }

    private fun addPlanet() {
        val last = planets.last()
        val n = planets.size
        val gap = rng.range(0.42, 0.55) + min(0.12, n * 0.004)
        val x = rng.range(0.22, 0.78)
        val r = rng.range(0.045, 0.075) - min(0.015, n * 0.0006)
        // Later planets sometimes drift sideways.
        val drift = if (n > 8 && rng.chance(0.4)) rng.range(0.05, 0.14) else 0.0
        planets += Planet(x, last.y + gap, r, if (rng.chance(0.5)) 1 else -1, drift, n % 6)
    }

    /** Angular speed of the comet around the current planet (radians per second). */
    fun spin(): Double = min(5.0, 2.4 + 0.07 * score) * planets[current].dir

    private fun place() {
        val p = planets[current]
        bx = p.x + cos(angle) * p.orbit
        by = p.y + sin(angle) * p.orbit
    }

    override fun update(dt: Double) {
        if (over) return
        time += dt
        for (i in current until min(planets.size, current + 4)) planets[i].move(time)
        if (!flying) {
            angle += spin() * dt
            place()
        } else {
            bx += vx * dt
            by += vy * dt
            flightTime += dt
            for (j in current + 1 until min(planets.size, current + 3)) {
                val p = planets[j]
                val d = hypot(bx - p.x, by - p.y)
                if (d <= p.orbit + 0.012) catch(j, d)
            }
            if (flying && (flightTime > MAX_FLIGHT || bx < -0.08 || bx > 1.08 || by < cameraY - 0.1)) {
                over = true
                cues += Cue(Cue.Kind.DIE, bx, by)
            }
        }
        val target = planets[current].y - 0.35
        cameraY += (target - cameraY) * min(1.0, dt * 4)
    }

    private fun catch(j: Int, d: Double) {
        val p = planets[j]
        val skipped = j - current
        current = j
        flying = false
        angle = atan2(by - p.y, bx - p.x)
        place()
        val perfect = kotlin.math.abs(d - p.orbit) < 0.03
        streak = if (perfect) streak + 1 else 0
        val gain = skipped + if (perfect && streak >= 3) 1 else 0
        score += gain
        cues += Cue(if (perfect) Cue.Kind.PERFECT else Cue.Kind.SCORE, bx, by, "+$gain")
        while (planets.size < current + 6) addPlanet()
    }

    override fun tap() {
        if (over || flying) return
        // Tangent direction of travel.
        val s = if (spin() >= 0) 1 else -1
        vx = -sin(angle) * s * LAUNCH_SPEED
        vy = cos(angle) * s * LAUNCH_SPEED
        flying = true
        flightTime = 0.0
        cues += Cue(Cue.Kind.TAP, bx, by)
    }

    /** Would letting go right now catch the next planet? (Used by the tests and the demo.) */
    fun wouldCatch(): Boolean {
        if (flying) return false
        val s = if (spin() >= 0) 1 else -1
        val dx = -sin(angle) * s
        val dy = cos(angle) * s
        val p = planets[current + 1]
        // Closest approach of the launch ray to the next planet's centre.
        val tx = p.x - bx
        val ty = p.y - by
        val along = tx * dx + ty * dy
        if (along <= 0 || along / LAUNCH_SPEED > MAX_FLIGHT) return false
        val perp = kotlin.math.abs(tx * dy - ty * dx)
        return perp < p.orbit * 0.6
    }

    override fun revive() {
        over = false
        flying = false
        angle = -Math.PI / 2
        place()
    }
}
