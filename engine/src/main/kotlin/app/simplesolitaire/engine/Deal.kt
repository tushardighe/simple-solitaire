package app.simplesolitaire.engine

/**
 * A shuffled pack, in the order [Board.deal] lays it out, with the taps that win it. Every deal the
 * app offers comes from the bundled list, so every game can be won (PRD 5.5).
 */
data class Deal(val cards: List<Card>, val solution: List<Move>) {

    /** One line of the deal list: the 52 card codes run together, a space, then the solution. */
    fun encode(): String = cards.joinToString("") { it.code } + " " + Moves.encode(solution)

    companion object {
        fun parse(line: String): Deal? {
            val parts = line.trim().split(' ')
            if (parts.size != 2 || parts[0].length != Card.COUNT * 2) return null
            val cards = parts[0].chunked(2).map { Card.parse(it) ?: return null }
            if (cards.toSet().size != Card.COUNT) return null
            return Deal(cards, Moves.parse(parts[1]) ?: return null)
        }

        /**
         * The pack shuffled by [seed]. The generator is written out here rather than taken from a
         * library so that the same seed gives the same deal on every machine, for good.
         */
        fun shuffled(seed: Long): List<Card> {
            var state = seed
            fun next(): Long {
                // SplitMix64.
                state += -0x61c8864680b583ebL
                var z = state
                z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
                z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
                return z xor (z ushr 31)
            }
            val cards = IntArray(Card.COUNT) { it }
            for (i in Card.COUNT - 1 downTo 1) {
                val j = java.lang.Long.remainderUnsigned(next(), (i + 1).toLong()).toInt()
                val t = cards[i]
                cards[i] = cards[j]
                cards[j] = t
            }
            return cards.map(::Card)
        }
    }
}

/** Taps as text: `T` turns a card, `W` is the turned-up pile, and `3c` is column 4's third card. */
object Moves {

    fun encode(moves: List<Move>): String = buildString {
        for (move in moves) {
            when (move) {
                Move.Turn -> append('T')
                Move.Waste -> append('W')
                is Move.Run -> append('0' + move.column).append('a' + move.index)
            }
        }
    }

    fun parse(text: String): List<Move>? {
        val moves = ArrayList<Move>()
        var i = 0
        while (i < text.length) {
            when (val c = text[i++]) {
                'T' -> moves += Move.Turn
                'W' -> moves += Move.Waste
                in '0'..'6' -> {
                    val index = text.getOrNull(i++)?.minus('a') ?: return null
                    if (index !in 0 until Card.COUNT) return null
                    moves += Move.Run(c - '0', index)
                }
                else -> return null
            }
        }
        return moves
    }
}

/** The bundled list of winnable deals, written by the `generateDeals` task. */
object DealBook {

    /** Reads the list packed with the app. Blocking; takes a moment, so call it off the main thread. */
    fun load(): List<Deal> {
        val stream = DealBook::class.java.getResourceAsStream("deals.txt") ?: return emptyList()
        return parse(stream.use { it.readBytes().decodeToString() })
    }

    fun parse(text: String): List<Deal> = text.lineSequence().filter { it.isNotBlank() }.mapNotNull(Deal::parse).toList()
}
