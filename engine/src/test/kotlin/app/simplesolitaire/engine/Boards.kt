package app.simplesolitaire.engine

/** Card codes separated by spaces: `"KS QH"`. */
fun cards(codes: String): List<Card> =
    codes.split(' ').filter { it.isNotBlank() }.map { requireNotNull(Card.parse(it)) { "Not a card: $it" } }

fun card(code: String): Card = cards(code).single()

/**
 * A board written out for a test. Piles have their top card last. A column is written
 * `"face down | face up"`, or just the face-up cards. [homes] is the count on the Spades, Hearts,
 * Clubs and Diamonds piles.
 */
fun board(
    stock: String = "",
    waste: String = "",
    homes: List<Int> = listOf(0, 0, 0, 0),
    vararg columns: String,
): Board {
    val parsed = columns.map { text ->
        val down = if ('|' in text) cards(text.substringBefore('|')) else emptyList()
        Column(down + cards(text.substringAfter('|')), down.size)
    }
    return Board(cards(stock), cards(waste), homes, parsed + List(Board.COLUMNS - parsed.size) { Column(emptyList(), 0) })
}

fun Board.column(index: Int): String = columns[index].let { column ->
    val (down, up) = column.cards.withIndex().partition { it.index < column.down }
    val text = { part: List<IndexedValue<Card>> -> part.joinToString(" ") { it.value.code } }
    if (down.isEmpty()) text(up) else text(down) + " | " + text(up)
}
