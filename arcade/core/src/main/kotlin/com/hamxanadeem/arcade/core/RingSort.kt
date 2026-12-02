package com.hamxanadeem.arcade.core

/**
 * Ring Sort: stacks of coloured rings on pegs. Tap a peg, then another, to move the
 * top rings across: onto an empty peg or onto the same colour, while there's room.
 * A level is done when every peg is empty or holds one colour, full.
 *
 * Levels come from a seed and are checked with a solver, so every one can be solved;
 * the same solver gives hints.
 */
class RingSort private constructor(val level: Int, val capacity: Int, start: List<List<Int>>) {
    val pegs: List<MutableList<Int>> = start.map { it.toMutableList() }
    private val history = ArrayList<Triple<Int, Int, Int>>()
    var moves = 0
        private set

    val colors: Int get() = pegs.flatten().distinct().size

    companion object {
        const val CAPACITY = 4

        /** Colours for a level: 3 at the start, one more every other level, up to 10. */
        fun colorsFor(level: Int) = minOf(10, 3 + (level - 1) / 2)

        fun create(level: Int, seed: Long = level * 7919L + 13): RingSort {
            val colors = colorsFor(level)
            var s = seed
            while (true) {
                val rng = Rng(s)
                val rings = (0 until colors).flatMap { c -> List(CAPACITY) { c } }.toMutableList()
                // Fisher-Yates.
                for (i in rings.indices.reversed()) {
                    val j = rng.int(i + 1)
                    val t = rings[i]
                    rings[i] = rings[j]
                    rings[j] = t
                }
                val pegs = rings.chunked(CAPACITY) + listOf(emptyList(), emptyList())
                val game = RingSort(level, CAPACITY, pegs)
                if (!game.solved() && Solver.solve(game.snapshot(), CAPACITY) != null) return game
                s += 1_000_003
            }
        }

        fun of(pegs: List<List<Int>>, capacity: Int = CAPACITY) = RingSort(0, capacity, pegs)
    }

    fun snapshot(): List<List<Int>> = pegs.map { it.toList() }

    /** How many rings would move from [from] to [to] (0 = not allowed). */
    fun canMove(from: Int, to: Int): Int = Solver.movable(pegs, from, to, capacity)

    /** Moves the top rings; returns how many moved. */
    fun move(from: Int, to: Int): Int {
        val n = canMove(from, to)
        if (n == 0) return 0
        val before = Solver.key(pegs)
        repeat(n) { pegs[to].add(pegs[from].removeAt(pegs[from].size - 1)) }
        history += Triple(from, to, n)
        moves++
        // Keep following the hint plan if this was its next step; otherwise drop it.
        if (planAt == before && plan.firstOrNull() == (from to to)) {
            plan.removeAt(0)
            planAt = Solver.key(pegs)
        } else {
            plan.clear()
        }
        return n
    }

    private val plan = ArrayList<Pair<Int, Int>>()
    private var planAt = ""

    fun canUndo() = history.isNotEmpty()

    /** Takes back the last move exactly. */
    fun undo(): Boolean {
        if (history.isEmpty()) return false
        val (from, to, n) = history.removeAt(history.size - 1)
        repeat(n) { pegs[from].add(pegs[to].removeAt(pegs[to].size - 1)) }
        moves--
        return true
    }

    fun solved(): Boolean = Solver.solved(pegs, capacity)

    /** The next move of a solution from here, or null if none can be found quickly. */
    fun hint(): Pair<Int, Int>? {
        val k = Solver.key(pegs)
        if (plan.isEmpty() || planAt != k) {
            plan.clear()
            plan += Solver.solve(snapshot(), capacity) ?: return null
            planAt = k
        }
        return plan.firstOrNull()
    }

    /** Stars: 3 for close to the solver's move count, fewer for more moves. */
    fun stars(par: Int): Int = when {
        moves <= par + 2 -> 3
        moves <= par * 1.6 -> 2
        else -> 1
    }
}

/** A depth-first solver with memory of positions already seen. */
object Solver {
    fun movable(pegs: List<List<Int>>, from: Int, to: Int, cap: Int): Int {
        if (from == to) return 0
        val a = pegs[from]
        val b = pegs[to]
        if (a.isEmpty() || b.size >= cap) return 0
        val c = a.last()
        if (b.isNotEmpty() && b.last() != c) return 0
        var run = 0
        for (i in a.indices.reversed()) if (a[i] == c) run++ else break
        // Moving a whole single-colour peg onto an empty one achieves nothing.
        if (b.isEmpty() && run == a.size) return 0
        return minOf(run, cap - b.size)
    }

    fun solved(pegs: List<List<Int>>, cap: Int) = pegs.all { it.isEmpty() || (it.size == cap && it.all { c -> c == it[0] }) }

    fun key(pegs: List<List<Int>>): String = pegs.map { it.joinToString(",") }.sorted().joinToString("|")

    fun solve(start: List<List<Int>>, cap: Int, limit: Int = 150_000): List<Pair<Int, Int>>? {
        val seen = HashSet<String>()
        val path = ArrayList<Pair<Int, Int>>()
        val pegs = start.map { it.toMutableList() }
        var budget = limit
        fun dfs(): Boolean {
            if (solved(pegs, cap)) return true
            if (--budget <= 0) return false
            if (!seen.add(key(pegs))) return false
            // Try moves that complete or build on a stack first.
            val options = ArrayList<Triple<Int, Int, Int>>()
            for (f in pegs.indices) for (t in pegs.indices) {
                val n = movable(pegs, f, t, cap)
                if (n == 0) continue
                val score = (if (pegs[t].isNotEmpty()) 10 else 0) + n
                options += Triple(f, t, score)
            }
            options.sortByDescending { it.third }
            for ((f, t) in options) {
                val n = movable(pegs, f, t, cap)
                repeat(n) { pegs[t].add(pegs[f].removeAt(pegs[f].size - 1)) }
                path += f to t
                if (dfs()) return true
                path.removeAt(path.size - 1)
                repeat(n) { pegs[f].add(pegs[t].removeAt(pegs[t].size - 1)) }
            }
            return false
        }
        return if (dfs()) path.toList() else null
    }
}
