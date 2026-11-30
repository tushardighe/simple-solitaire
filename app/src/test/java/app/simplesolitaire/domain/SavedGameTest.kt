package app.simplesolitaire.domain

import app.simplesolitaire.engine.DealBook
import app.simplesolitaire.engine.Game
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** PRD 11 (saved state) and the choice of deal in 5.5. */
class SavedGameTest {

    private val deals = DealBook.load()

    @Test
    fun `a game comes back exactly as it was left`() {
        val deal = deals[7]
        var game = Game.start(deal)
        for (move in deal.solution.take(45)) game = game.play(move)!!
        val restored = SavedGame.decode(SavedGame.of(game, listOf(3, 7)).encode())!!
        assertEquals(listOf(3, 7), restored.recent)
        val back = restored.game()!!
        assertEquals(game.board, back.board)
        assertEquals(game.moves, back.moves)
        assertEquals(game.deal, back.deal)
        // The undo history came too.
        assertEquals(game.undo()!!.board, back.undo()!!.board)
    }

    @Test
    fun `a damaged save is refused without a crash`() {
        assertNull(SavedGame.decode(""))
        assertNull(SavedGame.decode("not json"))
        assertNull(SavedGame.decode("{\"moves\":\"T\"}"))
        val good = SavedGame.of(Game.start(deals[0]), emptyList())
        assertNull(good.copy(deal = good.deal.drop(2)).game())
        assertNull(good.copy(moves = "W").game())
        assertNull(good.copy(moves = "??").game())
        assertNotNull(good.game())
    }

    @Test
    fun `new game never repeats one of the last 50 deals`() {
        val random = Random(1)
        var recent = emptyList<Int>()
        repeat(2000) {
            val next = SavedGame.nextDeal(deals.size, recent) { random.nextInt(it) }
            assertFalse(next in recent.takeLast(50))
            recent = SavedGame.remember(recent, next)
            assertTrue(recent.size <= 50)
        }
    }

    @Test
    fun `a short list still gives a deal`() {
        assertEquals(0, SavedGame.nextDeal(1, listOf(0, 0)) { 0 })
        assertEquals(1, SavedGame.nextDeal(2, listOf(1, 0)) { 0 })
    }
}
