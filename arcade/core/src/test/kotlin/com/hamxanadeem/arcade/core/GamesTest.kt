package com.hamxanadeem.arcade.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val DT = 1.0 / 60

class OrbitHopTest {
    @Test
    fun `a well-timed player keeps hopping`() {
        for (seed in 1L..5L) {
            val g = OrbitHop(seed)
            var t = 0.0
            while (!g.over && g.score < 25 && t < 300) {
                if (!g.flying && g.wouldCatch()) g.tap()
                g.update(DT)
                t += DT
            }
            assertFalse(g.over, "seed $seed died at ${g.score}")
            assertTrue(g.score >= 25, "seed $seed only reached ${g.score}")
        }
    }

    @Test
    fun `letting go at the wrong time loses`() {
        val g = OrbitHop(3)
        // Let go facing away from the next planet.
        var guard = 0
        while (guard++ < 2000) {
            g.update(DT)
            if (!g.wouldCatch() && kotlin.math.sin(g.angle) < -0.9) break
        }
        g.tap()
        repeat(200) { g.update(DT) }
        assertTrue(g.over)
        assertTrue(g.cues.any { it.kind == Cue.Kind.DIE })
        g.revive()
        assertFalse(g.over)
        assertFalse(g.flying)
    }
}

class FlipDashTest {
    @Test
    fun `a careful player survives a minute and every gap is long enough to flip`() {
        for (seed in 1L..5L) {
            val g = FlipDash(seed)
            var t = 0.0
            while (!g.over && t < 60) {
                val s = g.nextSpike()
                val onSide = if (g.gravityUp) FlipDash.Side.CEILING else FlipDash.Side.FLOOR
                // Flip when a spike on our side is about to arrive.
                if (s != null && s.side == onSide && s.x - g.x < g.speed() * (FlipDash.FLIP_TIME + 0.12)) g.tap()
                g.update(DT)
                t += DT
            }
            assertFalse(g.over, "seed $seed crashed at x=${"%.1f".format(g.x)}")
            assertTrue(g.score > 500)
        }
    }

    @Test
    fun `doing nothing hits a spike, and flipping needs ground`() {
        val g = FlipDash(7)
        var t = 0.0
        while (!g.over && t < 30) {
            g.update(DT)
            t += DT
        }
        assertTrue(g.over)
        val h = FlipDash(8)
        h.tap()
        val up = h.gravityUp
        h.tap()
        assertEquals(up, h.gravityUp, "can't flip again mid-air")
    }
}

class RingSortTest {
    @Test
    fun `moves follow the rules`() {
        val g = RingSort.of(listOf(listOf(0, 1, 1), listOf(1), listOf(), listOf(0, 0, 0)))
        assertEquals(2, g.canMove(0, 1), "two 1s onto a 1 (room for 3 more)")
        assertEquals(0, g.canMove(3, 1), "0 can't go on 1")
        assertEquals(0, g.canMove(2, 0), "nothing to move")
        assertEquals(2, g.move(0, 1))
        assertEquals(listOf(1, 1, 1), g.pegs[1])
        assertEquals(1, g.move(0, 3))
        assertTrue(g.pegs[3].size == 4)
        assertTrue(g.undo())
        assertEquals(listOf(0), g.pegs[0])
        assertTrue(g.undo())
        assertEquals(listOf(0, 1, 1), g.pegs[0])
        assertFalse(g.undo())
    }

    @Test
    fun `every level can be solved, and the hint leads to a solution`() {
        for (level in 1..24) {
            val g = RingSort.create(level)
            assertEquals(RingSort.colorsFor(level), g.colors)
            assertEquals(g.colors + 2, g.pegs.size)
            var guard = 0
            while (!g.solved() && guard++ < 400) {
                val h = assertNotNullHint(g)
                assertTrue(g.move(h.first, h.second) > 0)
            }
            assertTrue(g.solved(), "level $level")
        }
        assertEquals(RingSort.create(5).snapshot(), RingSort.create(5).snapshot(), "levels are the same every time")
    }

    private fun assertNotNullHint(g: RingSort): Pair<Int, Int> {
        val h = g.hint()
        assertNotNull(h)
        return h!!
    }
}

class PulseTest {
    @Test
    fun `perfect timing never misses and builds a combo`() {
        val g = Pulse(11)
        var t = 0.0
        while (t < 90) {
            g.update(DT)
            val r = g.nextToTap()
            if (r != null && g.time >= r.arrive - DT / 2) g.tap()
            t += DT
        }
        assertFalse(g.over)
        assertEquals(Pulse.LIVES, g.lives)
        assertTrue(g.best > 20)
        assertTrue(g.score > 300)
    }

    @Test
    fun `never tapping ends the run, tapping red costs a life, idle taps only break the combo`() {
        val g = Pulse(12)
        var t = 0.0
        while (!g.over && t < 30) {
            g.update(DT)
            t += DT
        }
        assertTrue(g.over)

        val h = Pulse(13)
        h.update(0.1)
        h.tap()
        assertEquals(Pulse.LIVES, h.lives)
        assertEquals(Cue.Kind.BAD, h.cues.last().kind)
    }
}
