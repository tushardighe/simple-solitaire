package app.simplesolitaire.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Undo (PRD 5.7), following a solution (5.6) and the text forms used for saving. */
class GameTest {

    private val deal = DealBook.load().first()

    /** Plays the deal's solution, checking after each tap that Undo gives back the board before it. */
    @Test
    fun `undo reverses every kind of move`() {
        val kinds = HashSet<String>()
        var game = Game.start(deal)
        for (move in deal.solution) {
            val before = game.board
            val place = before.destination(move)
            val after = game.play(move)!!
            kinds += when {
                move == Move.Turn && before.stock.isEmpty() -> "turn the pile back over"
                move == Move.Turn -> "turn a card"
                move == Move.Waste && place == Place.Home -> "pile to home"
                move == Move.Waste -> "pile to column"
                place == Place.Home -> "column to home"
                (move as Move.Run).index == before.columns[move.column].down && move.index > 0 -> "column to column, uncovering a card"
                else -> "column to column"
            }
            assertEquals(before, after.undo()!!.board)
            assertEquals(game.moves, after.undo()!!.moves)
            game = after
        }
        assertTrue(game.won)
        // The first deal happens to need no turning back of the pile; that has its own test below.
        assertEquals(
            setOf("turn a card", "pile to home", "pile to column", "column to home", "column to column, uncovering a card"),
            kinds - "column to column" - "turn the pile back over",
        )
    }

    @Test
    fun `undo steps back through turning the pile over`() {
        val start = Game.start(deal)
        var game = start
        repeat(24) { game = game.play(Move.Turn)!! }
        val allTurned = game.board
        game = game.play(Move.Turn)!!
        assertTrue(game.board.waste.isEmpty())
        assertEquals(24, game.board.stock.size)
        game = game.undo()!!
        assertEquals(allTurned, game.board)
        game = game.undo()!!
        assertEquals(1, game.board.stock.size)
        assertEquals(23, game.board.waste.size)
    }

    @Test
    fun `undo goes all the way back to the start of the deal and no further`() {
        var game = Game.start(deal)
        val boards = ArrayList<Board>()
        for (move in deal.solution.take(40)) {
            boards += game.board
            game = game.play(move)!!
        }
        for (expected in boards.asReversed()) {
            game = game.undo()!!
            assertEquals(expected, game.board)
        }
        assertTrue(game.moves.isEmpty())
        assertNull(game.undo())
    }

    @Test
    fun `a tap that does nothing is not a move`() {
        val game = Game.start(deal)
        assertNull(game.play(Move.Waste))
        assertNull(game.play(Move.Run(6, 0)))
    }

    @Test
    fun `the next tap of a solution is offered only while she is on it`() {
        val path = deal.solution
        var game = Game.start(deal)
        assertSame(path[0], Game.nextOn(path, game.moves))
        // Follow it to a point where there is some other tap to make.
        while (game.board.legalMoves().all { it == path[game.moves.size] }) game = game.play(path[game.moves.size])!!
        val next = path[game.moves.size]
        assertEquals(next, Game.nextOn(path, game.moves))

        // Any other tap leaves the path; Undo returns to it.
        val strayed = game.play(game.board.legalMoves().first { it != next })!!
        assertNull(Game.nextOn(path, strayed.moves))
        assertEquals(next, Game.nextOn(path, strayed.undo()!!.moves))

        assertNull(Game.nextOn(path, path))
    }

    @Test
    fun `a game is restored from its deal and moves`() {
        val moves = deal.solution.take(30)
        var game = Game.start(deal)
        for (move in moves) game = game.play(move)!!
        val restored = Game.restore(Deal.parse(deal.encode())!!, Moves.parse(Moves.encode(moves))!!)!!
        assertEquals(game.board, restored.board)
        assertEquals(game.moves, restored.moves)
    }

    @Test
    fun `moves that do not fit the deal are refused`() {
        assertNull(Game.restore(deal, listOf(Move.Waste)))
        assertNull(Game.restore(deal, listOf(Move.Run(0, 3))))
    }

    @Test
    fun `taps and deals survive being written as text`() {
        val moves = listOf(Move.Turn, Move.Waste, Move.Run(0, 0), Move.Run(6, 18), Move.Turn)
        assertEquals("TW0a6sT", Moves.encode(moves))
        assertEquals(moves, Moves.parse("TW0a6sT"))
        assertEquals(deal, Deal.parse(deal.encode()))
    }

    @Test
    fun `damaged text is refused`() {
        assertNull(Moves.parse("TX"))
        assertNull(Moves.parse("3"))
        assertNull(Moves.parse("7a"))
        assertNull(Moves.parse("3A"))
        assertNull(Deal.parse(""))
        assertNull(Deal.parse("ASKS T"))
        val line = deal.encode()
        // The same card twice.
        assertNull(Deal.parse(line.substring(0, 2) + line))
        assertNull(Deal.parse(line.substring(0, 2) + line.substring(0, 2) + line.substring(4)))
        assertNotNull(Deal.parse(line))
    }
}
