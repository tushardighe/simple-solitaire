package app.simplesolitaire.engine

import app.simplesolitaire.engine.tools.DealMaker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The bundled deals (PRD 5.5). */
class DealsTest {

    private val deals = DealBook.load()

    @Test
    fun `at least 500 different deals are bundled`() {
        assertEquals(DealMaker.COUNT, deals.size)
        assertTrue(deals.size >= 500)
        assertEquals(deals.size, deals.map { it.cards }.toSet().size)
    }

    /** Also what following Help me from the first move does, so that always wins (PRD 5.6). */
    @Test
    fun `every bundled deal's recorded solution finishes the game`() {
        deals.forEachIndexed { number, deal ->
            var game = Game.start(deal)
            for (move in deal.solution) {
                assertEquals(move, Game.nextOn(deal.solution, game.moves))
                game = assertNotNull("Deal $number: $move does nothing", game.play(move)).let { game.play(move)!! }
            }
            assertTrue("Deal $number is not finished by its solution", game.won)
        }
    }

    @Test
    fun `no solution has a tap to spare`() {
        for (deal in deals) assertTrue(deal.solution.size <= DealMaker.MAX_TAPS)
    }

    /** The list can be made again from the repository: the generator still gives its first deals. */
    @Test
    fun `the list is reproducible`() {
        assertEquals(deals.take(12), DealMaker.first(12))
    }
}
