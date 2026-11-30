package app.simplesolitaire.ui

import app.simplesolitaire.engine.Board
import app.simplesolitaire.engine.Card
import app.simplesolitaire.engine.Suit

/** Where one card is drawn. [strip] is how much of its height shows before the next card covers it. */
data class Placed(
    val card: Card,
    val x: Float,
    val y: Float,
    /** Its place in its pile, counted from the bottom: higher is drawn on top. */
    val z: Int,
    val faceUp: Boolean,
    val strip: Float,
)

/**
 * The geometry of rows 2 and 3 of PRD 5.1, in real pixels: the piles along the top and the seven
 * columns under them. [unit] is the size of one mockup pixel. No Android here, so it is unit tested.
 */
class TableLayout(val width: Float, val height: Float, val unit: Float) {
    val gap = 14 * unit
    val cardWidth = (width - 6 * gap) / Board.COLUMNS
    val cardHeight = 206 * unit
    val columnsTop = cardHeight + 18 * unit

    /** The height the columns may use. */
    val room = height - columnsTop

    fun x(column: Int): Float = column * (cardWidth + gap)

    /**
     * How far each face-down and each face-up card of a column shows (PRD 5.2): 24 and 66. A column
     * too long for the screen is squeezed in this order until it fits: face-up cards down to 44,
     * then face-down cards down to 10, and only then face-up cards below 44, where [CardFace]
     * shrinks the corner rank to match. Fitting on the screen always wins, because a card she
     * cannot see or tap cannot be played.
     */
    fun steps(down: Int, up: Int): Pair<Float, Float> {
        var downStep = 24 * unit
        var upStep = 66 * unit
        val gaps = maxOf(up - 1, 0)
        fun over() = down * downStep + gaps * upStep + cardHeight > room
        if (over() && gaps > 0) upStep = maxOf(44 * unit, (room - cardHeight - down * downStep) / gaps)
        if (over() && down > 0) downStep = maxOf(10 * unit, (room - cardHeight - gaps * upStep) / down)
        if (over() && gaps > 0) upStep = maxOf(8 * unit, (room - cardHeight - down * downStep) / gaps)
        return downStep to upStep
    }

    /**
     * Every card that needs drawing. Columns are drawn whole; of each pile only the top two cards
     * are, the second so that there is something underneath while the top one is moving away.
     */
    fun place(board: Board): List<Placed> = buildList {
        fun pile(cards: List<Card>, column: Int, faceUp: Boolean) {
            for (i in maxOf(cards.size - 2, 0) until cards.size) {
                add(Placed(cards[i], x(column), 0f, i, faceUp, cardHeight))
            }
        }
        pile(board.stock, STOCK_COLUMN, faceUp = false)
        pile(board.waste, WASTE_COLUMN, faceUp = true)
        for (suit in Suit.entries) {
            val count = board.homes[suit.ordinal]
            pile((1..count).map { Card.of(it, suit) }, HOME_COLUMN + suit.ordinal, faceUp = true)
        }
        board.columns.forEachIndexed { c, column ->
            val (downStep, upStep) = steps(column.down, column.cards.size - column.down)
            var y = columnsTop
            column.cards.forEachIndexed { i, card ->
                val faceUp = i >= column.down
                val step = if (faceUp) upStep else downStep
                add(Placed(card, x(c), y, i, faceUp, if (i == column.cards.lastIndex) cardHeight else step))
                y += step
            }
        }
    }

    companion object {
        const val STOCK_COLUMN = 0
        const val WASTE_COLUMN = 1

        /** The four home piles are columns 4 to 7; column 3 of the top row is left empty. */
        const val HOME_COLUMN = 3
    }
}
