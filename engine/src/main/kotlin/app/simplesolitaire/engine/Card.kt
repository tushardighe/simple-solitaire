package app.simplesolitaire.engine

/**
 * The four suits. Spades and clubs are black, hearts and diamonds red (PRD 5.2); [hollow] marks the
 * red ones, from when they were drawn as outlines. Columns alternate between the two.
 */
enum class Suit(val hollow: Boolean, val letter: Char) {
    Spades(false, 'S'),
    Hearts(true, 'H'),
    Clubs(false, 'C'),
    Diamonds(true, 'D'),
}

/** One of the 52 cards: [id] is `suit * 13 + rank - 1`. */
@JvmInline
value class Card(val id: Int) {
    val suit: Suit get() = Suit.entries[id / 13]

    /** 1 for the Ace up to 13 for the King. */
    val rank: Int get() = id % 13 + 1

    val hollow: Boolean get() = suit.hollow

    /** What is printed on the card: A, 2 to 10, J, Q, K. */
    val label: String get() = LABELS[rank - 1]

    /** Two characters, rank then suit, as used in the deal list: `AS`, `TH` (ten), `KD`. */
    val code: String get() = "${RANK_LETTERS[rank - 1]}${suit.letter}"

    override fun toString(): String = code

    companion object {
        const val COUNT = 52
        private const val RANK_LETTERS = "A23456789TJQK"
        private val LABELS = listOf("A", "2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K")

        fun of(rank: Int, suit: Suit) = Card(suit.ordinal * 13 + rank - 1)

        fun parse(code: String): Card? {
            if (code.length != 2) return null
            val rank = RANK_LETTERS.indexOf(code[0])
            val suit = Suit.entries.firstOrNull { it.letter == code[1] }
            return if (rank < 0 || suit == null) null else of(rank + 1, suit)
        }
    }
}
