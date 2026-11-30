package app.simplesolitaire.engine

/**
 * One game: the deal, every tap that changed something, and the board they lead to. Immutable.
 * [moves] is also the undo history, and with the deal it is everything that needs saving.
 */
class Game private constructor(val deal: Deal, val moves: List<Move>, val board: Board) {

    val won: Boolean get() = board.won

    /** The game after [move], or null when the tap does nothing. */
    fun play(move: Move): Game? = board.play(move)?.let { Game(deal, moves + move, it) }

    /** The game before her last move or turn of a card, or null at the start of the deal (PRD 5.7). */
    fun undo(): Game? = if (moves.isEmpty()) null else restore(deal, moves.dropLast(1))

    companion object {
        fun start(deal: Deal) = Game(deal, emptyList(), Board.deal(deal.cards))

        /** Replays [moves] from the start of [deal]. Null when they do not fit it, as in a damaged save. */
        fun restore(deal: Deal, moves: List<Move>): Game? {
            var board = Board.deal(deal.cards)
            for (move in moves) board = board.play(move) ?: return null
            return Game(deal, moves, board)
        }

        /**
         * The next tap of [path] when [moves] are exactly its beginning, else null. Help me uses it
         * to keep suggesting a known solution for as long as she is following it (PRD 5.6).
         */
        fun nextOn(path: List<Move>, moves: List<Move>): Move? =
            if (moves.size < path.size && path.subList(0, moves.size) == moves) path[moves.size] else null
    }
}
