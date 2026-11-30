package app.simplesolitaire.domain

import app.simplesolitaire.engine.Deal
import app.simplesolitaire.engine.Game
import app.simplesolitaire.engine.Moves
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * What is written after every move (PRD 11). The deal and her moves say where every card is and
 * which are face up, and the moves are the undo history. The deal is saved whole, with its
 * solution, so a game in progress does not depend on the list bundled with a later version.
 */
@Serializable
data class SavedGame(
    /** One line of the deal list: the cards, then the solution. */
    val deal: String,
    /** Her taps so far. */
    val moves: String,
    /** Where the last deals played sit in the bundled list, newest last, so they are not repeated. */
    val recent: List<Int> = emptyList(),
) {
    /** The game, or null when the save is damaged. */
    fun game(): Game? {
        val deal = Deal.parse(deal) ?: return null
        return Game.restore(deal, Moves.parse(moves) ?: return null)
    }

    fun encode(): String = json.encodeToString(serializer(), this)

    companion object {
        /** How many of the last deals New game keeps away from (PRD 5.5). */
        const val REMEMBERED = 50

        private val json = Json { ignoreUnknownKeys = true }

        fun of(game: Game, recent: List<Int>) = SavedGame(game.deal.encode(), Moves.encode(game.moves), recent)

        /** Null for anything that is not a save. */
        fun decode(text: String): SavedGame? = try {
            json.decodeFromString(serializer(), text)
        } catch (_: Exception) {
            null
        }

        /**
         * A deal for New game: any of the [count] bundled, but none of the last [REMEMBERED] played.
         * [pick] chooses a number below its argument.
         */
        fun nextDeal(count: Int, recent: List<Int>, pick: (Int) -> Int): Int {
            val avoid = recent.takeLast(minOf(REMEMBERED, count - 1)).toSet()
            val free = (0 until count).filter { it !in avoid }
            return free[pick(free.size)]
        }

        fun remember(recent: List<Int>, played: Int): List<Int> = (recent + played).takeLast(REMEMBERED)
    }
}
