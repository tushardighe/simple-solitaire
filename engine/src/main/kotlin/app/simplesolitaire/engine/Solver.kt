package app.simplesolitaire.engine

/**
 * Looks for a way to win from a board, using only her taps and the destinations of PRD 5.4.
 *
 * It is used twice: at build time to choose the deals that are bundled (PRD 5.5), and in the app
 * when Help me is asked for a position its deal's own solution no longer covers (PRD 5.6).
 *
 * The search is depth first and remembers every position it has seen. It leaves out a move only
 * where that provably loses nothing, so [Result.Unwinnable] is a proof, not a guess.
 */
object Solver {

    sealed interface Result {
        /** The taps that win from the board given. */
        data class Solved(val moves: List<Move>) : Result

        /** Every line of play was tried and none wins. */
        data object Unwinnable : Result

        /** The limit ran out first. */
        data object GaveUp : Result
    }

    /** [maxNodes] bounds the positions tried and [maxMillis] the time; whichever comes first. */
    fun solve(board: Board, maxNodes: Int = Int.MAX_VALUE, maxMillis: Long = Long.MAX_VALUE): Result =
        Search(board, maxNodes, maxMillis).run()
}

private const val HOME = 7
private const val TALON = 512
private const val CODE_MASK = 1023

/**
 * The board as plain arrays that are changed and put back in place.
 *
 * The face-down and turned-up piles are held as one list, [talon], in the order the cards come up,
 * with [pointer] cards of it turned. Since she may go through the pile as often as she likes, any
 * card in it can be brought to the top by turning, so "play card i of the pile" is treated as a
 * single step and turned back into taps at the end. Whether a position can be won does not depend
 * on [pointer], which is why it is left out of [hash].
 */
private class Search(board: Board, private val maxNodes: Int, maxMillis: Long) {

    private val col = Array(Board.COLUMNS) { IntArray(Card.COUNT) }
    private val len = IntArray(Board.COLUMNS)
    private val down = IntArray(Board.COLUMNS)
    private val home = IntArray(4)
    private val talon = IntArray(Card.COUNT)
    private var talonSize = 0
    private var pointer = 0
    private var homed = 0

    private val deadline = if (maxMillis == Long.MAX_VALUE) Long.MAX_VALUE else System.nanoTime() + maxMillis * 1_000_000
    private val seen = LongSet()

    // One frame for each step of the line being tried: the candidate steps, and the one taken.
    private var candidates = arrayOfNulls<IntArray>(128)
    private var count = IntArray(128)
    private var next = IntArray(128)
    private var doneCode = IntArray(128)
    private var doneCard = IntArray(128)
    private var doneDest = IntArray(128)
    private var doneRun = IntArray(128)
    private var doneFlip = BooleanArray(128)
    private var donePointer = IntArray(128)
    private var doneTalonSize = IntArray(128)

    init {
        board.columns.forEachIndexed { c, column ->
            column.cards.forEachIndexed { i, card -> col[c][i] = card.id }
            len[c] = column.cards.size
            down[c] = column.down
        }
        for (s in 0 until 4) home[s] = board.homes[s]
        homed = home.sum()
        for (card in board.waste) talon[talonSize++] = card.id
        pointer = talonSize
        for (card in board.stock.asReversed()) talon[talonSize++] = card.id
    }

    fun run(): Solver.Result {
        if (homed == Card.COUNT) return Solver.Result.Solved(emptyList())
        seen.add(hash())
        generate(0)
        var depth = 0
        var nodes = 0
        while (depth >= 0) {
            if (next[depth] == count[depth]) {
                depth--
                if (depth >= 0) undo(depth)
                continue
            }
            apply(candidates[depth]!![next[depth]++] and CODE_MASK, depth)
            if (homed == Card.COUNT) return Solver.Result.Solved(taps(depth))
            if (!seen.add(hash())) {
                undo(depth)
                continue
            }
            nodes++
            if (nodes >= maxNodes || (nodes and 1023 == 0 && System.nanoTime() > deadline)) return Solver.Result.GaveUp
            depth++
            if (depth == count.size) grow()
            generate(depth)
        }
        return Solver.Result.Unwinnable
    }

    /** PRD 5.4 for one card: a column, [HOME], or -1. [from] is its column, or -1 for the pile. */
    private fun dest(card: Int, single: Boolean, from: Int, index: Int): Int {
        val suit = card / 13
        val rank = card % 13
        if (single && home[suit] == rank) return HOME
        var empty = -1
        for (c in 0 until Board.COLUMNS) {
            if (c == from) continue
            if (len[c] == 0) {
                if (empty < 0) empty = c
                continue
            }
            val last = col[c][len[c] - 1]
            if (last % 13 == rank + 1 && ((last / 13) xor suit) and 1 == 1) return c
        }
        return if (rank == 12 && empty >= 0 && (from < 0 || index > 0)) empty else -1
    }

    /**
     * A card that can go home, and that nothing will ever need to sit on: an Ace or a 2, or a card
     * whose two possible passengers (one rank lower, the other fill) are both home already. Sending
     * it home at once can never spoil a win, so it is the only step considered.
     */
    private fun safeHome(card: Int): Boolean {
        val suit = card / 13
        val rank = card % 13
        if (home[suit] != rank) return false
        return rank <= 1 || (home[(suit + 1) and 3] >= rank && home[(suit + 3) and 3] >= rank)
    }

    /** How many turns of the pile it takes to bring card [i] of it to the top. */
    private fun turns(i: Int, pointer: Int, size: Int): Int =
        if (i + 1 >= pointer) i + 1 - pointer else (size - pointer) + 1 + (i + 1)

    /** Fills frame [depth] with the steps to try, the most promising first. */
    private fun generate(depth: Int) {
        val buffer = candidates[depth] ?: IntArray(192).also { candidates[depth] = it }
        next[depth] = 0
        for (c in 0 until Board.COLUMNS) {
            if (len[c] > 0 && safeHome(col[c][len[c] - 1])) {
                buffer[0] = (c shl 6) or (len[c] - 1)
                count[depth] = 1
                return
            }
        }
        for (i in 0 until talonSize) {
            if (safeHome(talon[i])) {
                buffer[0] = TALON + i
                count[depth] = 1
                return
            }
        }

        var n = 0
        for (c in 0 until Board.COLUMNS) {
            for (index in down[c] until len[c]) {
                val to = dest(col[c][index], index == len[c] - 1, c, index)
                if (to < 0) continue
                val band = when {
                    to == HOME -> 1
                    // Uncovers a face-down card.
                    index == down[c] && index > 0 -> 2
                    // Empties a column.
                    index == 0 -> 6
                    // Splits a run: worth trying early only when the card it frees can go home.
                    else -> col[c][index - 1].let { under -> if (home[under / 13] == under % 13) 4 else 7 }
                }
                buffer[n++] = (band shl 16) or (c shl 6) or index
            }
        }
        for (i in 0 until talonSize) {
            val to = dest(talon[i], true, -1, 0)
            if (to < 0) continue
            val band = if (to == HOME) 3 else 5
            buffer[n++] = (band shl 16) or (turns(i, pointer, talonSize) shl 10) or (TALON + i)
        }
        buffer.sort(0, n)
        count[depth] = n
    }

    private fun apply(code: Int, depth: Int) {
        doneCode[depth] = code
        donePointer[depth] = pointer
        doneTalonSize[depth] = talonSize
        doneFlip[depth] = false
        if (code >= TALON) {
            val i = code - TALON
            val card = talon[i]
            val to = dest(card, true, -1, 0)
            System.arraycopy(talon, i + 1, talon, i, talonSize - i - 1)
            talonSize--
            pointer = i
            if (to == HOME) {
                home[card / 13]++
                homed++
            } else {
                col[to][len[to]++] = card
            }
            doneCard[depth] = card
            doneDest[depth] = to
            doneRun[depth] = 1
        } else {
            val c = code shr 6
            val index = code and 63
            val card = col[c][index]
            val run = len[c] - index
            val to = dest(card, run == 1, c, index)
            if (to == HOME) {
                home[card / 13]++
                homed++
            } else {
                System.arraycopy(col[c], index, col[to], len[to], run)
                len[to] += run
            }
            len[c] = index
            if (index > 0 && down[c] == index) {
                down[c]--
                doneFlip[depth] = true
            }
            doneCard[depth] = card
            doneDest[depth] = to
            doneRun[depth] = run
        }
    }

    private fun undo(depth: Int) {
        val code = doneCode[depth]
        val card = doneCard[depth]
        val to = doneDest[depth]
        val run = doneRun[depth]
        if (code >= TALON) {
            val i = code - TALON
            if (to == HOME) {
                home[card / 13]--
                homed--
            } else {
                len[to]--
            }
            System.arraycopy(talon, i, talon, i + 1, talonSize - i)
            talon[i] = card
            talonSize++
        } else {
            val c = code shr 6
            val index = code and 63
            if (doneFlip[depth]) down[c]++
            if (to == HOME) {
                home[card / 13]--
                homed--
                col[c][index] = card
            } else {
                len[to] -= run
                System.arraycopy(col[to], len[to], col[c], index, run)
            }
            len[c] = index + run
        }
        pointer = donePointer[depth]
    }

    /** The line that won, as her taps. */
    private fun taps(lastDepth: Int): List<Move> = buildList {
        for (depth in 0..lastDepth) {
            val code = doneCode[depth]
            if (code >= TALON) {
                repeat(turns(code - TALON, donePointer[depth], doneTalonSize[depth])) { add(Move.Turn) }
                add(Move.Waste)
            } else {
                add(Move.Run(code shr 6, code and 63))
            }
        }
    }

    /**
     * 64 bits standing for the position. The face-down cards never change order, so the face-up
     * cards of each column, the number face down, and the cards left in the pile say everything.
     */
    private fun hash(): Long {
        var h = 0x243F6A8885A308D3L
        for (c in 0 until Board.COLUMNS) {
            h = mix(h, 64 + down[c])
            for (i in down[c] until len[c]) h = mix(h, col[c][i] + 1)
        }
        h = mix(h, 127)
        for (i in 0 until talonSize) h = mix(h, talon[i] + 1)
        return h
    }

    private fun mix(h: Long, value: Int): Long {
        val x = (h xor value.toLong()) * -0x61c8864680b583ebL
        return x xor (x ushr 29)
    }

    private fun grow() {
        val size = count.size * 2
        candidates = candidates.copyOf(size)
        count = count.copyOf(size)
        next = next.copyOf(size)
        doneCode = doneCode.copyOf(size)
        doneCard = doneCard.copyOf(size)
        doneDest = doneDest.copyOf(size)
        doneRun = doneRun.copyOf(size)
        doneFlip = doneFlip.copyOf(size)
        donePointer = donePointer.copyOf(size)
        doneTalonSize = doneTalonSize.copyOf(size)
    }
}

/** A set of longs in one array, with no boxing: the positions already seen. */
private class LongSet {
    private var table = LongArray(1 shl 14)
    private var size = 0

    /** False when [value] was already there. */
    fun add(value: Long): Boolean {
        val key = if (value == 0L) 1L else value
        val mask = table.size - 1
        var i = (key xor (key ushr 32)).toInt() and mask
        while (true) {
            val at = table[i]
            if (at == key) return false
            if (at == 0L) break
            i = (i + 1) and mask
        }
        table[i] = key
        if (++size * 2 > table.size) grow()
        return true
    }

    private fun grow() {
        val old = table
        table = LongArray(old.size * 2)
        val mask = table.size - 1
        for (key in old) {
            if (key == 0L) continue
            var i = (key xor (key ushr 32)).toInt() and mask
            while (table[i] != 0L) i = (i + 1) and mask
            table[i] = key
        }
    }
}
