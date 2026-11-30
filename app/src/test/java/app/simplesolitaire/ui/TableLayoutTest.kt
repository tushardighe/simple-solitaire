package app.simplesolitaire.ui

import app.simplesolitaire.engine.Board
import app.simplesolitaire.engine.Card
import app.simplesolitaire.engine.Column
import app.simplesolitaire.engine.Deal
import app.simplesolitaire.engine.Suit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** PRD 5.1 and 5.2, on the mockup's own 1260 x 890 artboard: rows 2 and 3 are 1180 x 708. */
class TableLayoutTest {

    private val layout = TableLayout(width = 1180f, height = 708f, unit = 1f)

    private fun bottom(down: Int, up: Int): Float {
        val (downStep, upStep) = layout.steps(down, up)
        return down * downStep + (up - 1) * upStep + layout.cardHeight
    }

    @Test
    fun `the mockup sizes come out`() {
        assertEquals(156.57f, layout.cardWidth, 0.01f)
        assertEquals(206f, layout.cardHeight)
        assertEquals(484f, layout.room)
    }

    @Test
    fun `a column with room shows 24 of each face-down card and 66 of each face-up card`() {
        assertEquals(24f to 66f, layout.steps(down = 6, up = 1))
        assertEquals(24f to 66f, layout.steps(down = 0, up = 5))
        assertEquals(24f to 66f, layout.steps(down = 2, up = 4))
    }

    @Test
    fun `a longer column closes up its face-up cards but not below 44 while anything else can give`() {
        val (down, up) = layout.steps(down = 2, up = 6)
        assertEquals(24f, down)
        assertEquals(46f, up, 0.01f)
        val (squeezedDown, squeezedUp) = layout.steps(down = 6, up = 5)
        assertEquals(44f, squeezedUp)
        assertTrue(squeezedDown < 24f && squeezedDown >= 10f)
    }

    /** PRD 13, test 9. */
    @Test
    fun `a column of 13 face-up cards fits on screen`() {
        assertTrue(bottom(down = 0, up = 13) <= layout.room + 0.01f)
    }

    @Test
    fun `every possible column fits on screen`() {
        for (down in 0..6) for (up in 1..13) {
            assertTrue("$down face down, $up face up", bottom(down, up) <= layout.room + 0.01f)
        }
    }

    @Test
    fun `a fresh deal is placed as the mockup shows`() {
        val board = Board.deal(Deal.shuffled(1))
        val placed = layout.place(board)
        // Two of the face-down pile, and the 28 cards of the columns.
        assertEquals(30, placed.size)
        val stock = placed.filter { it.y == 0f }
        assertEquals(board.stock.takeLast(2), stock.map { it.card })
        assertTrue(stock.all { it.x == 0f && !it.faceUp })
        board.columns.forEachIndexed { c, column ->
            val cards = placed.filter { it.card in column.cards }
            assertEquals(column.cards, cards.map { it.card })
            assertTrue(cards.all { it.x == layout.x(c) })
            assertEquals(List(c + 1) { 224f + it * 24f }, cards.map { it.y })
            assertEquals(List(c) { false } + true, cards.map { it.faceUp })
        }
    }

    @Test
    fun `home piles sit over columns 4 to 7 and show their top card`() {
        val board = Board(emptyList(), emptyList(), listOf(3, 0, 1, 13), List(7) { Column(emptyList(), 0) })
        val placed = layout.place(board)
        assertEquals(listOf(Card.of(2, Suit.Spades), Card.of(3, Suit.Spades)), placed.filter { it.x == layout.x(3) }.map { it.card })
        assertTrue(placed.none { it.x == layout.x(4) })
        assertEquals(listOf(Card.of(1, Suit.Clubs)), placed.filter { it.x == layout.x(5) }.map { it.card })
        assertEquals(Card.of(13, Suit.Diamonds), placed.last { it.x == layout.x(6) }.card)
        assertTrue(placed.all { it.faceUp && it.y == 0f })
    }

    @Test
    fun `the corner rank is full size down to a strip of 44 and shrinks below it`() {
        assertEquals(50f, CardFace.rankPx(206f))
        assertEquals(50f, CardFace.rankPx(66f))
        assertEquals(50f, CardFace.rankPx(44f))
        assertTrue(CardFace.rankPx(30f) < 40f)
        assertTrue(CardFace.rankPx(23f) >= 20f)
    }
}
