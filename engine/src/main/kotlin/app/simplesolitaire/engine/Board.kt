package app.simplesolitaire.engine

/** One of the seven columns. The first [down] cards are face down; the rest are face up. */
data class Column(val cards: List<Card>, val down: Int) {
    fun isFaceUp(index: Int): Boolean = index >= down && index < cards.size
}

/**
 * One tap of hers (PRD 5.4). She never chooses where a card goes, so a tap says only what was
 * tapped; [Board.destination] decides the rest.
 */
sealed interface Move {
    /** The face-down pile: turns one card, or turns the turned-up pile back over when it is empty. */
    data object Turn : Move

    /** The card on top of the turned-up pile. */
    data object Waste : Move

    /** The face-up card at [index] of [column], with every card lying on it. */
    data class Run(val column: Int, val index: Int) : Move
}

/** Where a tapped card goes. */
sealed interface Place {
    data object Home : Place

    data class Col(val column: Int) : Place
}

/**
 * Every pile at one moment. Immutable: [play] returns a new board.
 *
 * [stock] is the face-down pile and [waste] the turned-up pile, each with its top card last.
 * [homes] counts the cards on each suit's home pile, in the order of [Suit]; a home pile always
 * holds the Ace up to that rank.
 */
data class Board(
    val stock: List<Card>,
    val waste: List<Card>,
    val homes: List<Int>,
    val columns: List<Column>,
) {
    val won: Boolean get() = homes.all { it == 13 }

    /** Every card is face up and both piles are empty: the rest can go home by themselves (PRD 5.8). */
    val readyToFinish: Boolean
        get() = !won && stock.isEmpty() && waste.isEmpty() && columns.all { it.down == 0 }

    /** The card showing on a suit's home pile, or null while it is empty. */
    fun homeTop(suit: Suit): Card? = homes[suit.ordinal].let { if (it == 0) null else Card.of(it, suit) }

    /** The tap that [card] answers to: null for a face-down card, a card at home or a covered card of the turned-up pile. */
    fun tapFor(card: Card): Move? {
        if (waste.lastOrNull() == card) return Move.Waste
        columns.forEachIndexed { c, column ->
            val index = column.cards.indexOf(card)
            if (index >= 0) return if (column.isFaceUp(index)) Move.Run(c, index) else null
        }
        return null
    }

    /** The cards [move] would pick up, the tapped card first. Empty for a turn or a tap on nothing. */
    fun cardsOf(move: Move): List<Card> = when (move) {
        Move.Turn -> emptyList()
        Move.Waste -> listOfNotNull(waste.lastOrNull())
        is Move.Run -> columns.getOrNull(move.column)
            ?.takeIf { it.isFaceUp(move.index) }
            ?.let { it.cards.subList(move.index, it.cards.size) }
            .orEmpty()
    }

    /**
     * Where a tapped card goes: the first of these that is legal (PRD 5.4).
     * 1. Its home pile, for a single card.
     * 2. A column whose last card it can sit on, the leftmost of several.
     * 3. An empty column, for a King that is not already the first card of its column.
     * Null when it cannot move.
     */
    fun destination(move: Move): Place? {
        val run = cardsOf(move)
        val card = run.firstOrNull() ?: return null
        val from = (move as? Move.Run)?.column ?: -1

        if (run.size == 1 && homes[card.suit.ordinal] == card.rank - 1) return Place.Home
        columns.forEachIndexed { c, column ->
            val last = column.cards.lastOrNull()
            if (c != from && last != null && last.rank == card.rank + 1 && last.hollow != card.hollow) return Place.Col(c)
        }
        if (card.rank == 13 && (move !is Move.Run || move.index > 0)) {
            val empty = columns.indexOfFirst { it.cards.isEmpty() }
            if (empty >= 0) return Place.Col(empty)
        }
        return null
    }

    /** The board after [move], or null when the tap does nothing. */
    fun play(move: Move): Board? {
        if (move == Move.Turn) {
            return when {
                stock.isNotEmpty() -> copy(stock = stock.dropLast(1), waste = waste + stock.last())
                // Turned back over, so the card that was turned first is on top again.
                waste.isNotEmpty() -> copy(stock = waste.reversed(), waste = emptyList())
                else -> null
            }
        }
        val place = destination(move) ?: return null
        val run = cardsOf(move)
        val newColumns = columns.toMutableList()
        var newWaste = waste
        if (move is Move.Run) {
            val column = columns[move.column]
            // A face-down card that is uncovered turns face up by itself.
            newColumns[move.column] = Column(column.cards.subList(0, move.index), minOf(column.down, maxOf(move.index - 1, 0)))
        } else {
            newWaste = waste.dropLast(1)
        }
        var newHomes = homes
        when (place) {
            Place.Home -> newHomes = homes.toMutableList().also { it[run[0].suit.ordinal]++ }
            is Place.Col -> newColumns[place.column] = newColumns[place.column].let { it.copy(cards = it.cards + run) }
        }
        return Board(stock, newWaste, newHomes, newColumns)
    }

    /** Every tap that would change something, the turn of a card last. */
    fun legalMoves(): List<Move> = buildList {
        if (destination(Move.Waste) != null) add(Move.Waste)
        columns.forEachIndexed { c, column ->
            for (index in column.down until column.cards.size) {
                Move.Run(c, index).let { if (destination(it) != null) add(it) }
            }
        }
        if (stock.isNotEmpty() || waste.isNotEmpty()) add(Move.Turn)
    }

    /** The next card to send home when finishing by itself: the lowest one that can go. */
    fun nextHome(): Move? = homeMoves().minByOrNull { cardsOf(it).first().rank }

    /**
     * A suggestion made without looking ahead, for when the solver runs out of time (PRD 5.6):
     * a card that can go home, else a move that uncovers a face-down card, else turn a card, else
     * anything that moves. Null when nothing moves at all.
     */
    fun simpleHint(): Move? {
        nextHome()?.let { return it }
        columns.forEachIndexed { c, column ->
            if (column.down > 0) Move.Run(c, column.down).let { if (destination(it) != null) return it }
        }
        return legalMoves().let { moves -> moves.lastOrNull().takeIf { it == Move.Turn } ?: moves.firstOrNull() }
    }

    private fun homeMoves(): List<Move> = buildList {
        if (destination(Move.Waste) == Place.Home) add(Move.Waste)
        columns.forEachIndexed { c, column ->
            if (column.cards.isNotEmpty()) Move.Run(c, column.cards.lastIndex).let { if (destination(it) == Place.Home) add(it) }
        }
    }

    companion object {
        const val COLUMNS = 7

        /**
         * Lays out a shuffled pack (PRD 5.3): column 1 takes the first card, column 2 the next two
         * and so on, the last card of each face up. The remaining 24 are the face-down pile, to be
         * turned in the order they come.
         */
        fun deal(cards: List<Card>): Board {
            require(cards.size == Card.COUNT && cards.toSet().size == Card.COUNT) { "A deal is 52 different cards" }
            var at = 0
            val columns = List(COLUMNS) { c ->
                Column(cards.subList(at, at + c + 1).toList(), down = c).also { at += c + 1 }
            }
            return Board(stock = cards.subList(at, cards.size).reversed(), waste = emptyList(), homes = List(4) { 0 }, columns = columns)
        }
    }
}
