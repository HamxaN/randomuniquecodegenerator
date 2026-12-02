package com.hamxanadeem.arcade.core

/**
 * Laser Mirrors: a laser enters the grid. Tap mirrors to turn them ( / or \ ) and
 * bend the beam onto the target. Levels are built from a hidden solution path, so
 * every one can be solved; extra mirrors and walls make it a puzzle.
 *
 * Grid coordinates: column c to the right, row r downward.
 */
class Mirrors private constructor(
    val level: Int,
    val cols: Int,
    val rows: Int,
    val sourceRow: Int,
    val target: Pair<Int, Int>,
    private val cells: Array<IntArray>,
    private val solution: Map<Pair<Int, Int>, Int>,
) {
    companion object {
        const val EMPTY = 0
        const val SLASH = 1     // "/"
        const val BACKSLASH = 2 // "\"
        const val WALL = 3

        fun create(level: Int, seed: Long = level * 104729L + 7): Mirrors {
            var s = seed
            while (true) {
                build(level, Rng(s))?.let { return it }
                s += 7_777_777
            }
        }

        /** Reflects a direction off a mirror. */
        fun bounce(m: Int, dx: Int, dy: Int): Pair<Int, Int> = when (m) {
            SLASH -> -dy to -dx
            BACKSLASH -> dy to dx
            else -> dx to dy
        }

        private fun build(level: Int, rng: Rng): Mirrors? {
            val cols = minOf(8, 5 + level / 3)
            val rows = minOf(11, 7 + level / 3)
            val turns = minOf(9, 2 + (level + 1) / 2)
            val cells = Array(rows) { IntArray(cols) }
            val sourceRow = rng.int(rows)
            val used = HashSet<Pair<Int, Int>>()
            val solution = HashMap<Pair<Int, Int>, Int>()
            var c = 0
            var r = sourceRow
            var dx = 1
            var dy = 0
            used += c to r
            var turnsLeft = turns
            var guard = 0
            while (turnsLeft > 0 && guard++ < 200) {
                // Walk straight 1-3 cells, then turn at a fresh cell.
                val run = 1 + rng.int(3)
                var ok = true
                repeat(run) {
                    val nc = c + dx
                    val nr = r + dy
                    if (nc !in 0 until cols || nr !in 0 until rows || (nc to nr) in used) {
                        ok = false
                        return@repeat
                    }
                    c = nc
                    r = nr
                    used += c to r
                }
                if (!ok) return null
                val (ndx, ndy) = if (rng.chance(0.5)) -dy to dx else dy to -dx
                val m = if (bounce(SLASH, dx, dy) == (ndx to ndy)) SLASH else BACKSLASH
                if ((c to r) in solution || c == 0 && r == sourceRow) return null
                cells[r][c] = m
                solution[c to r] = m
                dx = ndx
                dy = ndy
                turnsLeft--
            }
            // Target a step or two further on.
            repeat(1 + rng.int(2)) {
                val nc = c + dx
                val nr = r + dy
                if (nc !in 0 until cols || nr !in 0 until rows || (nc to nr) in used) return null
                c = nc
                r = nr
                used += c to r
            }
            val target = c to r
            // Decoy mirrors and walls off the path.
            val free = (0 until cols).flatMap { cc -> (0 until rows).map { rr -> cc to rr } }.filter { it !in used }
            val decoys = minOf(free.size / 3, 1 + level / 2)
            val walls = minOf(free.size / 4, level / 3)
            val pick = free.shuffledWith(rng)
            pick.take(decoys).forEach { (cc, rr) -> cells[rr][cc] = if (rng.chance(0.5)) SLASH else BACKSLASH }
            pick.drop(decoys).take(walls).forEach { (cc, rr) -> cells[rr][cc] = WALL }
            // Scramble: turn some solution mirrors the wrong way.
            val keys = solution.keys.toList()
            for (k in keys) if (rng.chance(0.65)) cells[k.second][k.first] = flip(solution.getValue(k))
            val game = Mirrors(level, cols, rows, sourceRow, target, cells, solution)
            if (game.solved()) {
                val k = keys[rng.int(keys.size)]
                cells[k.second][k.first] = flip(solution.getValue(k))
            }
            return if (game.solved()) null else game
        }

        private fun flip(m: Int) = if (m == SLASH) BACKSLASH else SLASH

        private fun <T> List<T>.shuffledWith(rng: Rng): List<T> {
            val a = toMutableList()
            for (i in a.indices.reversed()) {
                val j = rng.int(i + 1)
                val t = a[i]
                a[i] = a[j]
                a[j] = t
            }
            return a
        }
    }

    private val history = ArrayList<Pair<Int, Int>>()
    var moves = 0
        private set

    fun at(c: Int, r: Int): Int = cells[r][c]

    /** Turns the mirror at (c, r). Returns false if there's no mirror there. */
    fun turn(c: Int, r: Int): Boolean {
        val m = cells.getOrNull(r)?.getOrNull(c) ?: return false
        if (m != SLASH && m != BACKSLASH) return false
        cells[r][c] = flip(m)
        history += c to r
        moves++
        return true
    }

    fun undo(): Boolean {
        val (c, r) = history.removeLastOrNull() ?: return false
        cells[r][c] = flip(cells[r][c])
        moves--
        return true
    }

    /** The beam's path as cell centres, starting just left of the grid. Ends where it stops. */
    fun beam(): List<Pair<Double, Double>> {
        val pts = ArrayList<Pair<Double, Double>>()
        pts += -0.5 to sourceRow + 0.5
        var c = 0
        var r = sourceRow
        var dx = 1
        var dy = 0
        var steps = 0
        while (c in 0 until cols && r in 0 until rows && steps++ < cols * rows * 4) {
            val m = cells[r][c]
            if (m == WALL) {
                pts += c + 0.5 - dx * 0.5 to r + 0.5 - dy * 0.5
                return pts
            }
            if ((c to r) == target) {
                pts += c + 0.5 to r + 0.5
                return pts
            }
            if (m == SLASH || m == BACKSLASH) {
                pts += c + 0.5 to r + 0.5
                val (ndx, ndy) = bounce(m, dx, dy)
                dx = ndx
                dy = ndy
            }
            c += dx
            r += dy
        }
        pts += c + 0.5 - dx * 0.5 to r + 0.5 - dy * 0.5
        return pts
    }

    fun solved(): Boolean = beam().last() == (target.first + 0.5 to target.second + 0.5)

    /** A mirror that's turned the wrong way (for hints), or null. */
    fun hint(): Pair<Int, Int>? = solution.entries.firstOrNull { (k, v) -> cells[k.second][k.first] != v }?.key

    /** Puts every solution mirror right (for tests). */
    fun solve() {
        for ((k, v) in solution) cells[k.second][k.first] = v
    }
}
