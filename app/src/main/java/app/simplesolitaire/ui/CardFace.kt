package app.simplesolitaire.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import app.simplesolitaire.engine.Suit

/**
 * How cards are drawn (PRD 5.2). Sizes are mockup pixels times `unit`, the size of one of them.
 *
 * The two colours of suit are told apart by the whole card, so that it reads by brightness alone:
 * spades and clubs are dark cards with white marks, hearts and diamonds are white cards with red
 * marks. A column of alternating colours is a column of dark and light stripes.
 */
object CardFace {

    /** The suit shapes, on a 24-unit square. */
    private val shapes: Map<Suit, Path> by lazy {
        mapOf(
            Suit.Spades to "M12 2C7 8 3 11 3 15a4.5 4.5 0 0 0 8 2.8V22h2v-4.2A4.5 4.5 0 0 0 21 15c0-4-4-7-9-13z",
            Suit.Hearts to "M12 21C5 15 2 11.5 2 8a5 5 0 0 1 10-1.5A5 5 0 0 1 22 8c0 3.5-3 7-10 13z",
            Suit.Clubs to "M12 2a4.6 4.6 0 0 0-3.4 7.7A4.6 4.6 0 1 0 11 16.6V22h2v-5.4a4.6 4.6 0 1 0 2.4-6.9A4.6 4.6 0 0 0 12 2z",
            Suit.Diamonds to "M12 2l8 10-8 10-8-10z",
        ).mapValues { PathParser().parsePathString(it.value).toPath() }
    }

    const val RANK_PX = 50f

    /** Spades and clubs are the dark cards. */
    private fun dark(suit: Suit): Boolean = !suit.hollow

    /**
     * The colour of the rank and the suit shape: red on a white card, white on a dark card. A
     * [suggested] card is yellow whatever its suit, so a dark suit's marks are ink on it.
     */
    fun marksOf(suit: Suit, suggested: Boolean): Color = when {
        !dark(suit) -> Palette.RedSuit
        suggested -> Palette.Ink
        else -> Palette.White
    }

    /**
     * The size of the corner rank for a card of which [stripPx] mockup pixels show. It is 50 down
     * to a strip of 44, the least PRD 5.2 normally allows; in a column squeezed further than that
     * the rank shrinks so that it is still whole.
     */
    fun rankPx(stripPx: Float): Float = minOf(RANK_PX, (stripPx - 6f) / 0.72f).coerceAtLeast(10f)

    /** A face-up card. [suggested] is Help me's card: yellow with a thicker border (PRD 5.6). */
    fun DrawScope.drawFront(suit: Suit, rank: TextLayoutResult, rankPx: Float, strip: Float, suggested: Boolean, unit: Float) {
        val fill = when {
            suggested -> Palette.Strong
            dark(suit) -> Palette.Ink
            else -> Palette.White
        }
        plate(fill, border = (if (suggested) 8 else 4) * unit, unit)
        val shrink = rankPx / RANK_PX
        if (fill == Palette.Ink) {
            // A white line just inside the edge, so that dark cards lying side by side or on
            // one another stay separate cards. It moves out with a shrunk rank, to stay clear of it.
            val inset = (4 + 3 * shrink) * unit
            drawRoundRect(
                color = Palette.White,
                topLeft = Offset(inset, inset),
                size = Size(size.width - 2 * inset, size.height - 2 * inset),
                cornerRadius = CornerRadius(16 * unit - inset),
                style = Stroke(2 * unit),
            )
        }
        val marks = marksOf(suit, suggested)

        // The strip along the top is what stays visible under the next card: the rank, with the
        // suit beside it, centred in whatever of the card shows.
        val centre = minOf(34.75f * unit, 4 * unit + (strip - 4 * unit) / 2)
        val left = 14 * unit
        drawText(rank, topLeft = Offset(left, centre - rank.size.height / 2f))
        val small = 40 * unit * shrink
        suit(suit, marks, Offset(left + rank.size.width + 6 * unit * shrink, centre - small / 2), small, stroke = 2.6f)

        val large = 84 * unit
        suit(suit, marks, Offset((size.width - large) / 2, size.height - 16 * unit - large), large, stroke = 2.2f)
    }

    /**
     * A face-down card: dark pink with a pale inner frame. [suggested] is Help me pointing at the
     * face-down pile: yellow, a thicker border and an ink frame, so it reads without colour too.
     */
    fun DrawScope.drawBack(suggested: Boolean, unit: Float) {
        plate(if (suggested) Palette.Strong else Palette.CardBack, border = (if (suggested) 8 else 4) * unit, unit)
        val inset = (if (suggested) 18 else 14) * unit
        drawRoundRect(
            color = if (suggested) Palette.Ink else Palette.CardBackFrame,
            topLeft = Offset(inset, inset),
            size = Size(size.width - 2 * inset, size.height - 2 * inset),
            cornerRadius = CornerRadius(4 * unit),
            style = Stroke(4 * unit),
        )
    }

    /** An empty place: a dashed outline. */
    fun DrawScope.drawEmptyPlace(topLeft: Offset, size: Size, unit: Float) {
        val line = 4 * unit
        drawRoundRect(
            color = Palette.SoftLine,
            topLeft = topLeft + Offset(line / 2, line / 2),
            size = Size(size.width - line, size.height - line),
            cornerRadius = CornerRadius(14 * unit),
            style = Stroke(line, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14 * unit, 10 * unit))),
        )
    }

    /** The card's body: [fill] inside an ink border. */
    fun DrawScope.plate(fill: Color, border: Float, unit: Float) {
        val radius = 16 * unit
        drawRoundRect(Palette.Ink, cornerRadius = CornerRadius(radius))
        drawRoundRect(
            color = fill,
            topLeft = Offset(border, border),
            size = Size(size.width - 2 * border, size.height - 2 * border),
            cornerRadius = CornerRadius(maxOf(radius - border, 2 * unit)),
        )
    }

    /** The mockup draws each shape in a 26-unit box, the 24-unit square with one unit all round. */
    private fun DrawScope.suit(suit: Suit, colour: Color, topLeft: Offset, side: Float, stroke: Float) {
        val path = shapes.getValue(suit)
        val k = side / 26f
        withTransform({
            translate(topLeft.x + k, topLeft.y + k)
            scale(k, k, pivot = Offset.Zero)
        }) {
            drawPath(path, colour)
            drawPath(path, colour, style = Stroke(stroke, join = StrokeJoin.Round))
        }
    }
}
