package app.simplesolitaire.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import app.simplesolitaire.Nudge
import app.simplesolitaire.R
import app.simplesolitaire.engine.Board
import app.simplesolitaire.engine.Card
import app.simplesolitaire.engine.Move
import app.simplesolitaire.engine.Suit
import app.simplesolitaire.ui.CardFace.drawBack
import app.simplesolitaire.ui.CardFace.drawEmptyPlace
import app.simplesolitaire.ui.CardFace.drawFront
import app.simplesolitaire.ui.CardFace.plate
import kotlin.math.roundToInt

/** A card takes this long to travel, so she can see where it went (PRD 5.4). */
private const val MOVE_MILLIS = 250

/**
 * The piles and the seven columns (rows 2 and 3 of PRD 5.1). Each card is its own piece that glides
 * to wherever the board says it now belongs.
 *
 * [hint] is the tap Help me suggests, and [nudge] the cards that were tapped but cannot move.
 */
@Composable
fun TableView(
    board: Board?,
    hint: Move?,
    nudge: Nudge?,
    onCard: (Card) -> Unit,
    onStock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalScale.current
    val density = LocalDensity.current
    BoxWithConstraints(modifier) {
        val unit = with(density) { s.dp(1).toPx() }
        val width = constraints.maxWidth.toFloat()
        val height = constraints.maxHeight.toFloat()
        val layout = remember(width, height, unit) { TableLayout(width, height, unit) }
        val cardSize = with(density) { DpSize(layout.cardWidth.toDp(), layout.cardHeight.toDp()) }

        Canvas(Modifier.matchParentSize()) {
            val place = Size(layout.cardWidth, layout.cardHeight)
            for (column in 0 until Board.COLUMNS) {
                if (column != EMPTY_TOP_COLUMN) drawEmptyPlace(Offset(layout.x(column), 0f), place, unit)
                drawEmptyPlace(Offset(layout.x(column), layout.columnsTop), place, unit)
            }
        }
        if (board == null) return@BoxWithConstraints

        if (board.stock.isEmpty()) {
            AgainPlace(
                again = board.waste.isNotEmpty(),
                suggested = hint == Move.Turn,
                onClick = onStock,
                modifier = Modifier.size(cardSize),
            )
        }

        val measurer = rememberTextMeasurer(cacheSize = 64)
        val placed = remember(board, layout) { layout.place(board) }
        val stockTop = board.stock.lastOrNull()
        val hintCard = hint?.let { board.cardsOf(it).firstOrNull() }
        for (p in placed) {
            key(p.card.id) {
                val isStockTop = p.card == stockTop
                CardView(
                    placed = p,
                    unit = unit,
                    size = cardSize,
                    measurer = measurer,
                    suggested = if (isStockTop) hint == Move.Turn else p.card == hintCard,
                    nudge = if (nudge != null && p.card.id in nudge.cards) nudge.serial else 0,
                    onTap = when {
                        isStockTop -> onStock
                        // Face-down cards and cards at home do nothing when tapped.
                        p.faceUp && board.tapFor(p.card) != null -> ({ onCard(p.card) })
                        else -> null
                    },
                )
            }
        }
    }
}

/** Column 3 of the top row has no pile. */
private const val EMPTY_TOP_COLUMN = 2

@Composable
private fun CardView(
    placed: Placed,
    unit: Float,
    size: DpSize,
    measurer: TextMeasurer,
    suggested: Boolean,
    nudge: Int,
    onTap: (() -> Unit)?,
) {
    val s = LocalScale.current
    val card = placed.card
    val target = Offset(placed.x, placed.y)
    val position = remember { Animatable(target, Offset.VectorConverter) }
    LaunchedEffect(target) { position.animateTo(target, tween(MOVE_MILLIS)) }
    // A card on the move is drawn over everything that is lying still.
    val moving = position.isRunning || position.targetValue != target

    // A small sideways nudge, and no colour change, when it cannot move (PRD 5.4).
    val shake = remember { Animatable(0f) }
    LaunchedEffect(nudge) {
        if (nudge != 0) {
            shake.snapTo(0f)
            shake.animateTo(
                0f,
                keyframes {
                    durationMillis = 320
                    1f at 50
                    -1f at 130
                    0.6f at 210
                    -0.3f at 270
                },
            )
        }
    }

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 0.97f else 1f, tween(80), label = "press")

    val label = if (placed.faceUp) {
        stringResource(R.string.card_name, card.label, stringResource(card.suit.nameRes))
    } else {
        stringResource(R.string.face_down_card)
    }
    Box(
        Modifier
            .zIndex(placed.z + if (moving) 1000f else 0f)
            .offset {
                IntOffset((position.value.x + shake.value * 12 * unit).roundToInt(), position.value.y.roundToInt())
            }
            .size(size)
            .graphicsLayer {
                scaleX = press
                scaleY = press
            }
            .then(
                if (onTap != null) Modifier.clickable(interaction, indication = null, role = Role.Button, onClick = onTap) else Modifier,
            )
            .semantics { contentDescription = label }
            .drawWithCache {
                if (placed.faceUp) {
                    val rankPx = CardFace.rankPx(placed.strip / unit).roundToInt().toFloat()
                    val rank = measurer.measure(card.label, s.text(rankPx, color = CardFace.marksOf(card.suit, suggested), lineHeight = 1f))
                    onDrawBehind { drawFront(card.suit, rank, rankPx, placed.strip, suggested, unit) }
                } else {
                    onDrawBehind { drawBack(suggested, unit) }
                }
            },
    )
}

private val Suit.nameRes: Int
    get() = when (this) {
        Suit.Spades -> R.string.suit_spades
        Suit.Hearts -> R.string.suit_hearts
        Suit.Clubs -> R.string.suit_clubs
        Suit.Diamonds -> R.string.suit_diamonds
    }

/**
 * The place of the face-down pile once it is empty. It reads "Again", and a tap starts through the
 * cards again (PRD 5.4). With no cards left to go through it is just an empty place.
 */
@Composable
private fun AgainPlace(again: Boolean, suggested: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val s = LocalScale.current
    val unit = with(LocalDensity.current) { s.dp(1).toPx() }
    if (!again) return
    Pressable(
        onClick,
        modifier.drawBehind { if (suggested) plate(Palette.Strong, border = 8 * unit, unit) },
    ) {
        FitText(
            stringResource(R.string.again),
            s.text(26, color = if (suggested) Palette.Ink else Palette.SecondaryText).copy(textAlign = TextAlign.Center),
            Modifier.matchParentSize().padding(s.dp(14)),
        )
    }
}
