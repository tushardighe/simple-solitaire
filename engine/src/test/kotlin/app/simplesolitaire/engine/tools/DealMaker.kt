package app.simplesolitaire.engine.tools

import app.simplesolitaire.engine.Board
import app.simplesolitaire.engine.Deal
import app.simplesolitaire.engine.Solver

/**
 * How the bundled deals are chosen (PRD 5.5). Seeds are tried in order from 1; a seed is kept when
 * the solver wins its shuffle within [MAX_NODES] positions and in no more than [MAX_TAPS] taps.
 * Both limits are counts, not times, so the list is the same on every machine.
 */
object DealMaker {
    const val COUNT = 600
    const val MAX_NODES = 200_000

    /** Leaves out wins that need a great deal of going round the pile, which make dull Help me games. */
    const val MAX_TAPS = 260

    /** The deal for [seed] with its solution, or null when it is not kept. */
    fun make(seed: Long): Deal? {
        val cards = Deal.shuffled(seed)
        val result = Solver.solve(Board.deal(cards), maxNodes = MAX_NODES)
        return (result as? Solver.Result.Solved)?.takeIf { it.moves.size <= MAX_TAPS }?.let { Deal(cards, it.moves) }
    }

    /** The first [count] deals kept, in seed order. */
    fun first(count: Int): List<Deal> {
        val deals = ArrayList<Deal>()
        var seed = 1L
        while (deals.size < count) {
            val batch = (seed until seed + BATCH).toList()
            seed += BATCH
            // Solved side by side, collected in seed order.
            deals += batch.parallelStream().map { make(it) }.toList().filterNotNull()
        }
        return deals.take(count)
    }

    private const val BATCH = 64L
}
