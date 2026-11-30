package app.simplesolitaire.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** PRD 5.3 (the rules) and 5.4 (where a tapped card goes). */
class RulesTest {

    // ---- The deal ----

    @Test
    fun `a deal is seven columns of one to seven cards with the last face up and 24 face down`() {
        val pack = Deal.shuffled(1)
        val board = Board.deal(pack)
        board.columns.forEachIndexed { c, column ->
            assertEquals(c + 1, column.cards.size)
            assertEquals(c, column.down)
        }
        assertEquals(24, board.stock.size)
        assertTrue(board.waste.isEmpty())
        assertEquals(listOf(0, 0, 0, 0), board.homes)
        assertEquals(pack.toSet(), (board.columns.flatMap { it.cards } + board.stock).toSet())
        // The pile is turned in the order the pack gives.
        assertEquals(pack[28], board.play(Move.Turn)!!.waste.single())
    }

    @Test
    fun `the same seed always gives the same shuffle and different seeds differ`() {
        assertEquals(Deal.shuffled(42), Deal.shuffled(42))
        assertFalse(Deal.shuffled(42) == Deal.shuffled(43))
        assertEquals(52, Deal.shuffled(42).toSet().size)
    }

    // ---- Building in the columns ----

    @Test
    fun `a hollow card goes on a solid card one rank higher and a solid on a hollow`() {
        val hollowOnSolid = board(columns = arrayOf("6H", "7S"))
        assertEquals(Place.Col(1), hollowOnSolid.destination(Move.Run(0, 0)))
        assertEquals("7S 6H", hollowOnSolid.play(Move.Run(0, 0))!!.column(1))

        val solidOnHollow = board(columns = arrayOf("6C", "7D"))
        assertEquals("7D 6C", solidOnHollow.play(Move.Run(0, 0))!!.column(1))
    }

    @Test
    fun `a card does not go on the same fill`() {
        assertNull(board(columns = arrayOf("6H", "7D")).play(Move.Run(0, 0)))
        assertNull(board(columns = arrayOf("6S", "7C")).play(Move.Run(0, 0)))
        assertNull(board(columns = arrayOf("6S", "7S")).play(Move.Run(0, 0)))
    }

    @Test
    fun `a card does not go on the wrong rank`() {
        assertNull(board(columns = arrayOf("6H", "8S")).play(Move.Run(0, 0)))
        assertNull(board(columns = arrayOf("6H", "6S")).play(Move.Run(0, 0)))
        assertNull(board(columns = arrayOf("6H", "5S")).play(Move.Run(0, 0)))
    }

    @Test
    fun `tapping a card in a run moves it with the cards lying on it`() {
        val board = board(columns = arrayOf("3D | 9S 8H 7C 6D", "9C", "8D"))
        // The 7C with the 6D on it goes onto the 8D.
        val after = board.play(Move.Run(0, 3))!!
        assertEquals("3D | 9S 8H", after.column(0))
        assertEquals("8D 7C 6D", after.column(2))
        // The 8H with the 7C and 6D on it goes onto the 9C.
        val moved = board.play(Move.Run(0, 2))!!
        assertEquals("3D | 9S", moved.column(0))
        assertEquals("9C 8H 7C 6D", moved.column(1))
    }

    @Test
    fun `a card with nowhere to go does not move`() {
        val board = board(stock = "2C", waste = "9D", columns = arrayOf("3D | 9S 8H", "4C"))
        assertNull(board.destination(Move.Run(0, 1)))
        assertNull(board.play(Move.Run(0, 1)))
        assertNull(board.play(Move.Run(0, 2)))
        assertNull(board.play(Move.Waste))
    }

    @Test
    fun `an uncovered face-down card turns face up by itself`() {
        val board = board(columns = arrayOf("3D 5C | 9S", "TH"))
        val after = board.play(Move.Run(0, 2))!!
        assertEquals("3D | 5C", after.column(0))
        assertEquals(1, after.columns[0].down)
        assertTrue(after.columns[0].isFaceUp(1))
    }

    @Test
    fun `taking part of a face-up run turns nothing over`() {
        val after = board(columns = arrayOf("3D | 9S 8H", "9C")).play(Move.Run(0, 2))!!
        assertEquals(1, after.columns[0].down)
    }

    // ---- Empty columns ----

    @Test
    fun `only a King goes to an empty column`() {
        val board = board(columns = arrayOf("3D | QH", "2C | KD"))
        assertNull(board.play(Move.Run(0, 1)))
        val after = board.play(Move.Run(1, 1))!!
        assertEquals("KD", after.column(2))
        assertEquals("2C", after.column(1))
    }

    @Test
    fun `a King takes the leftmost empty column and brings its run`() {
        val board = board(columns = arrayOf("", "5S", "", "3D | KH QS JH"))
        val after = board.play(Move.Run(3, 1))!!
        assertEquals("KH QS JH", after.column(0))
        assertEquals("3D", after.column(3))
    }

    @Test
    fun `a King that is already the first card of its column stays`() {
        val board = board(columns = arrayOf("KS QH", ""))
        assertNull(board.destination(Move.Run(0, 0)))
        assertNull(board.play(Move.Run(0, 0)))
    }

    @Test
    fun `a King from the turned-up pile goes to an empty column`() {
        val after = board(waste = "4C KD", columns = arrayOf("5S")).play(Move.Waste)!!
        assertEquals("KD", after.column(1))
        assertEquals(cards("4C"), after.waste)
    }

    // ---- Home piles ----

    @Test
    fun `home piles build from the Ace upward in one suit`() {
        var board = board(columns = arrayOf("AH", "2H", "3H"))
        for (c in 0..2) {
            assertEquals(Place.Home, board.destination(Move.Run(c, 0)))
            board = board.play(Move.Run(c, 0))!!
        }
        assertEquals(listOf(0, 3, 0, 0), board.homes)
        assertEquals(card("3H"), board.homeTop(Suit.Hearts))
        assertNull(board.homeTop(Suit.Spades))
    }

    @Test
    fun `a card does not go home out of order or onto another suit`() {
        // Hearts are home up to the 2: the 4H is too high, and the 3D is the wrong suit.
        val board = board(homes = listOf(0, 2, 0, 0), columns = arrayOf("4H", "3D"))
        assertNull(board.play(Move.Run(0, 0)))
        assertNull(board.play(Move.Run(1, 0)))
        assertNull(board(columns = arrayOf("2S")).play(Move.Run(0, 0)))
    }

    @Test
    fun `the card on the turned-up pile goes home`() {
        val after = board(waste = "9C AS", columns = arrayOf("5H")).play(Move.Waste)!!
        assertEquals(listOf(1, 0, 0, 0), after.homes)
        assertEquals(cards("9C"), after.waste)
    }

    @Test
    fun `only a single card goes home`() {
        // The 3S could go home, but it has a card on it, so the pair moves to a column instead.
        val board = board(homes = listOf(2, 0, 0, 0), columns = arrayOf("9D | 3S 2H", "4D"))
        assertEquals(Place.Col(1), board.destination(Move.Run(0, 1)))
        assertEquals("4D 3S 2H", board.play(Move.Run(0, 1))!!.column(1))
    }

    @Test
    fun `cards never move back from a home pile`() {
        val board = board(homes = listOf(3, 0, 0, 0), columns = arrayOf("4H"))
        assertNull(board.tapFor(card("3S")))
        assertNull(board.tapFor(card("AS")))
    }

    @Test
    fun `the game is won when all 52 cards are home`() {
        val nearly = board(homes = listOf(13, 13, 13, 12), columns = arrayOf("KD"))
        assertFalse(nearly.won)
        assertTrue(nearly.play(Move.Run(0, 0))!!.won)
    }

    // ---- Where a tapped card goes: PRD 5.4 ----

    @Test
    fun `home comes before a column`() {
        val board = board(homes = listOf(0, 4, 0, 0), columns = arrayOf("5H", "6S"))
        assertEquals(Place.Home, board.destination(Move.Run(0, 0)))
        val waste = board(waste = "5H", homes = listOf(0, 4, 0, 0), columns = arrayOf("6S"))
        assertEquals(Place.Home, waste.destination(Move.Waste))
    }

    @Test
    fun `of several columns the leftmost is taken`() {
        val board = board(columns = arrayOf("", "9C | 6C", "7H", "6S", "7D"))
        assertEquals(Place.Col(2), board.destination(Move.Run(3, 0)))
        // From the right-hand side too, and never the column it is already in.
        val other = board(columns = arrayOf("7D 6S", "2C", "7H"))
        assertEquals(Place.Col(2), other.destination(Move.Run(0, 1)))
    }

    @Test
    fun `a column to sit on comes before an empty column`() {
        // Nothing but a King may use the empty column, and a King never has a card to sit on.
        val board = board(columns = arrayOf("", "9C | QD", "KS"))
        assertEquals(Place.Col(2), board.destination(Move.Run(1, 1)))
    }

    @Test
    fun `a King goes home rather than to an empty column`() {
        val board = board(homes = listOf(12, 0, 0, 0), columns = arrayOf("", "9C | KS"))
        assertEquals(Place.Home, board.destination(Move.Run(1, 1)))
    }

    // ---- What can be tapped ----

    @Test
    fun `face-down cards and covered turned-up cards cannot be tapped`() {
        val board = board(stock = "2D", waste = "4C 5C", columns = arrayOf("3D | 9S 8H"))
        assertNull(board.tapFor(card("3D")))
        assertNull(board.tapFor(card("2D")))
        assertNull(board.tapFor(card("4C")))
        assertEquals(Move.Waste, board.tapFor(card("5C")))
        assertEquals(Move.Run(0, 1), board.tapFor(card("9S")))
        assertEquals(Move.Run(0, 2), board.tapFor(card("8H")))
        // Asking for a face-down card or an empty place by position does nothing either.
        assertNull(board.play(Move.Run(0, 0)))
        assertNull(board.play(Move.Run(3, 0)))
        assertNull(board.play(Move.Run(0, 5)))
    }

    // ---- Turning the pile ----

    @Test
    fun `the face-down pile turns one card at a time`() {
        var board = board(stock = "2C 3C 4C")
        board = board.play(Move.Turn)!!
        assertEquals(cards("2C 3C"), board.stock)
        assertEquals(cards("4C"), board.waste)
        board = board.play(Move.Turn)!!
        assertEquals(cards("4C 3C"), board.waste)
    }

    @Test
    fun `when the pile is empty a tap turns the turned-up pile back over in the same order`() {
        val start = board(stock = "2C 3C 4C")
        var board = start
        repeat(3) { board = board.play(Move.Turn)!! }
        assertTrue(board.stock.isEmpty())
        board = board.play(Move.Turn)!!
        assertEquals(start, board)
    }

    @Test
    fun `the pile can be gone through any number of times`() {
        val start = board(stock = "2C 3C 4C", columns = arrayOf("9S"))
        var board = start
        repeat(5) {
            repeat(4) { board = board.play(Move.Turn)!! }
            assertEquals(start, board)
        }
    }

    @Test
    fun `turning does nothing when both piles are empty`() {
        assertNull(board(columns = arrayOf("9S")).play(Move.Turn))
    }

    // ---- Finishing and suggestions ----

    @Test
    fun `the board is ready to finish only when every card is face up and both piles are empty`() {
        assertTrue(board(homes = listOf(11, 13, 13, 13), columns = arrayOf("KS QS")).readyToFinish)
        assertFalse(board(stock = "QS", homes = listOf(11, 13, 13, 13), columns = arrayOf("KS")).readyToFinish)
        assertFalse(board(waste = "QS", homes = listOf(11, 13, 13, 13), columns = arrayOf("KS")).readyToFinish)
        assertFalse(board(homes = listOf(11, 13, 13, 13), columns = arrayOf("KS | QS")).readyToFinish)
        assertFalse(board(homes = listOf(13, 13, 13, 13)).readyToFinish)
    }

    @Test
    fun `finishing by itself sends every card home lowest first`() {
        var board = board(homes = listOf(10, 11, 13, 13), columns = arrayOf("KS QH", "KH QS JS"))
        val order = ArrayList<Card>()
        while (!board.won) {
            val move = board.nextHome()!!
            order += board.cardsOf(move).single()
            board = board.play(move)!!
        }
        assertEquals(cards("JS QH QS KS KH"), order)
    }

    @Test
    fun `the simple hint prefers home then uncovering then turning`() {
        val home = board(stock = "9D", columns = arrayOf("3D | 7S", "8H", "AC"))
        assertEquals(Move.Run(2, 0), home.simpleHint())
        val uncover = board(stock = "9D", columns = arrayOf("3D | 7S", "8H", "5C"))
        assertEquals(Move.Run(0, 1), uncover.simpleHint())
        val turn = board(stock = "9D", columns = arrayOf("3D | 7S", "8S", "7H"))
        assertEquals(Move.Turn, turn.simpleHint())
        val anything = board(columns = arrayOf("7S", "8S", "8H"))
        assertEquals(Move.Run(0, 0), anything.simpleHint())
        assertNull(board(columns = arrayOf("7S", "8S")).simpleHint())
    }

    @Test
    fun `legal moves lists every tap that changes something`() {
        val board = board(stock = "9D", waste = "JC", columns = arrayOf("3D | 7S 6D", "8H", "KC QD"))
        assertEquals(setOf(Move.Waste, Move.Run(0, 1), Move.Turn), board.legalMoves().toSet())
    }
}
