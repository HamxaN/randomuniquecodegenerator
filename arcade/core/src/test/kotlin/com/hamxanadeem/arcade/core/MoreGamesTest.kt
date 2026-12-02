package com.hamxanadeem.arcade.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val DT = 1.0 / 60

class GlideTest {
    @Test
    fun `a steady pilot flies a long way, and the cave always leaves room`() {
        for (seed in 1L..5L) {
            val g = Glide(seed)
            var t = 0.0
            while (!g.over && t < 90) {
                // Aim for the middle of the cave a little ahead, allowing for momentum.
                val (low, high) = g.caveAt(g.x + g.speed() * 0.15)
                val aim = (low + high) / 2
                if (g.y + g.vy * 0.12 < aim) g.press() else g.release()
                g.update(DT)
                t += DT
            }
            assertFalse(g.over, "seed $seed crashed at x=${"%.1f".format(g.x)}")
            for (sl in g.slices) assertTrue(sl.high - sl.low >= 0.38 - 1e-9)
        }
    }

    @Test
    fun `doing nothing falls into the floor`() {
        val g = Glide(3)
        var t = 0.0
        while (!g.over && t < 10) {
            g.update(DT)
            t += DT
        }
        assertTrue(g.over)
        g.revive()
        assertFalse(g.over)
    }
}

class LanesTest {
    @Test
    fun `a sharp player dodges every bomb for two minutes`() {
        for (seed in 1L..5L) {
            val g = Lanes(seed)
            var t = 0.0
            while (!g.over && t < 120) {
                // Look at the nearest row coming down and stand in a lane without a bomb, preferring gems.
                val near = g.drops.filter { it.y > Lanes.CATCH_Y - 0.05 }.minOfOrNull { it.y }
                if (near != null) {
                    val row = g.drops.filter { kotlin.math.abs(it.y - near) < 0.02 }
                    val bad = row.filter { it.kind == Lanes.Kind.BOMB }.map { it.lane }.toSet()
                    val good = row.filter { it.kind != Lanes.Kind.BOMB }.map { it.lane }
                    // Never cross a lane whose bomb is about to land; far-off bombs are fine to pass.
                    val landing = g.drops.filter { it.kind == Lanes.Kind.BOMB && it.y < Lanes.CATCH_Y + 0.12 }.map { it.lane }.toSet()
                    fun clear(to: Int) = (minOf(to, g.lane)..maxOf(to, g.lane)).none { it in landing }
                    val want = good.firstOrNull { it !in bad && clear(it) }
                        ?: (0..2).filter { it !in bad && clear(it) }.minByOrNull { kotlin.math.abs(it - g.lane) }
                        ?: g.lane
                    if (want < g.lane) g.steer(-1) else if (want > g.lane) g.steer(1)
                }
                g.update(DT)
                t += DT
            }
            assertFalse(g.over, "seed $seed hit a bomb at ${"%.0f".format(t)} s")
            assertTrue(g.score > 50)
        }
    }

    @Test
    fun `standing still eventually meets a bomb, and lanes stop at the edges`() {
        val g = Lanes(4)
        g.steer(-1)
        g.steer(-1)
        assertEquals(0, g.lane)
        var t = 0.0
        while (!g.over && t < 120) {
            g.update(DT)
            t += DT
        }
        assertTrue(g.over)
    }
}

class MirrorsTest {
    @Test
    fun `every level starts unsolved and can be solved`() {
        for (level in 1..30) {
            val m = Mirrors.create(level)
            assertFalse(m.solved(), "level $level starts solved")
            m.solve()
            assertTrue(m.solved(), "level $level")
        }
        assertEquals(Mirrors.create(9).beam(), Mirrors.create(9).beam(), "levels are the same every time")
    }

    @Test
    fun `following hints solves a level, undo and turning work`() {
        val m = Mirrors.create(6)
        var guard = 0
        while (!m.solved() && guard++ < 50) {
            val h = m.hint()
            assertNotNull(h)
            assertTrue(m.turn(h!!.first, h.second))
        }
        assertTrue(m.solved())
        val moves = m.moves
        assertTrue(m.undo())
        assertEquals(moves - 1, m.moves)
        assertFalse(m.turn(-1, 0))
    }

    @Test
    fun `mirrors bounce the beam the right way`() {
        // Moving right: "/" sends it up, "\" sends it down (rows grow downward).
        assertEquals(0 to -1, Mirrors.bounce(Mirrors.SLASH, 1, 0))
        assertEquals(0 to 1, Mirrors.bounce(Mirrors.BACKSLASH, 1, 0))
        assertEquals(-1 to 0, Mirrors.bounce(Mirrors.SLASH, 0, 1))
    }
}

class EchoTest {
    private fun play(e: Echo, rounds: Int) {
        var t = 0.0
        while (!e.over && e.score < rounds && t < 600) {
            if (e.phase == Echo.Phase.INPUT) e.pressPad(e.sequence[e.progress])
            e.update(DT)
            t += DT
        }
    }

    @Test
    fun `a perfect memory keeps going and sequences grow`() {
        val e = Echo(5)
        play(e, 15)
        assertEquals(15, e.score)
        assertEquals(18, e.sequence.size)
        assertFalse(e.over)
    }

    @Test
    fun `a wrong pad ends the run, and revive replays it`() {
        val e = Echo(6)
        var t = 0.0
        while (e.phase != Echo.Phase.INPUT && t < 10) {
            e.update(DT)
            t += DT
        }
        e.pressPad((e.sequence[0] + 1) % e.pads)
        assertTrue(e.over)
        e.revive()
        assertFalse(e.over)
        play(e, 2)
        assertEquals(2, e.score)
    }
}
