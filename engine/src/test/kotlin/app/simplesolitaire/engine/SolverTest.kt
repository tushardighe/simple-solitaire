package app.simplesolitaire.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SolverTest {

    private fun replay(start: Board, moves: List<Move>): Board =
        moves.fold(start) { board, move -> requireNotNull(board.play(move)) { "The solver suggested a tap that does nothing: $move" } }

    @Test
    fun `a won board needs no taps`() {
        assertEquals(Solver.Result.Solved(emptyList()), Solver.solve(board(homes = listOf(13, 13, 13, 13))))
    }

    @Test
    fun `a solution wins when replayed through the rules`() {
        var solved = 0
        for (seed in 1L..40L) {
            val start = Board.deal(Deal.shuffled(seed))
            val result = Solver.solve(start, maxNodes = 50_000)
            if (result is Solver.Result.Solved) {
                assertTrue(replay(start, result.moves).won)
                solved++
            }
        }
        assertTrue("Only $solved of 40 shuffles solved", solved >= 10)
    }

    /** Help me, once she has left the deal's own solution (PRD 5.6, step 2). */
    @Test
    fun `it solves from the middle of a game whatever is on the turned-up pile`() {
        val deal = DealBook.load()[3]
        var game = Game.start(deal)
        // Leave the path by turning cards, at several points along the way.
        for (prefix in listOf(0, 10, 35, 80)) {
            while (game.moves.size < prefix) game = game.play(deal.solution[game.moves.size])!!
            var strayed = game
            repeat(5) { strayed = strayed.play(Move.Turn) ?: strayed }
            val result = Solver.solve(strayed.board, maxNodes = 500_000)
            assertTrue("No solution after $prefix taps: $result", result is Solver.Result.Solved)
            assertTrue(replay(strayed.board, (result as Solver.Result.Solved).moves).won)
        }
    }

    /**
     * The 2 of Spades lies on the face-down Ace it needs, and every other card is home or in the
     * pile, so there is never a 3 for it to move to (PRD 13, test 6).
     */
    @Test
    fun `a position that cannot be won is proved so`() {
        val stuck = board(
            stock = "KS QS JS TS 9S 8S 7S 6S 5S 4S 3S",
            homes = listOf(0, 13, 13, 13),
            columns = arrayOf("AS | 2S"),
        )
        assertEquals(Solver.Result.Unwinnable, Solver.solve(stuck, maxMillis = 1000))
    }

    @Test
    fun `the same position is won once the Ace is on top`() {
        val fine = board(
            stock = "KS QS JS TS 9S 8S 7S 6S 5S 4S 3S",
            homes = listOf(0, 13, 13, 13),
            columns = arrayOf("2S | AS"),
        )
        val result = Solver.solve(fine) as Solver.Result.Solved
        assertTrue(replay(fine, result.moves).won)
    }

    @Test
    fun `it gives up when the limit runs out`() {
        val start = Board.deal(Deal.shuffled(1))
        assertEquals(Solver.Result.GaveUp, Solver.solve(start, maxNodes = 3))
    }

    @Test
    fun `a time limit is kept`() {
        // A shuffle the solver cannot settle quickly.
        val hard = (1L..200L).map { Board.deal(Deal.shuffled(it)) }
            .first { Solver.solve(it, maxNodes = 20_000) == Solver.Result.GaveUp }
        val started = System.nanoTime()
        Solver.solve(hard, maxMillis = 200)
        val millis = (System.nanoTime() - started) / 1_000_000
        assertTrue("Took $millis ms", millis < 1500)
    }
}
