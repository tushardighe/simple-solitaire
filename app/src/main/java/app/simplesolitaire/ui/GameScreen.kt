package app.simplesolitaire.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.simplesolitaire.GameViewModel
import app.simplesolitaire.Headline
import app.simplesolitaire.R
import app.simplesolitaire.UiState
import kotlinx.coroutines.delay

/** Her one screen (PRD 5). Sizes are mockup pixels through [LocalScale]. */
@Composable
@Suppress("ModifierParameter") // [insets] goes on the layout only; the cards cover the whole screen.
fun GameScreen(state: UiState, vm: GameViewModel, insets: Modifier = Modifier) {
    val s = LocalScale.current
    val game = state.game
    Box(Modifier.fillMaxSize()) {
        Column(insets.fillMaxSize().padding(s.dp(40)), verticalArrangement = Arrangement.spacedBy(s.dp(18))) {
            Header(state, vm, Modifier.fillMaxWidth().height(s.dp(84)))
            TableView(
                board = game?.board,
                hint = state.hint,
                nudge = state.nudge,
                onCard = vm::onCard,
                onStock = vm::onStock,
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
        }

        OverCard(visible = state.askNew, onOutside = vm::dismissNewGame) { NewGameCard(vm) }

        // "Well done!" waits for the last card to reach its home pile.
        val won = game?.won == true
        var showWon by remember { mutableStateOf(false) }
        LaunchedEffect(won) {
            if (won) delay(450)
            showWon = won
        }
        OverCard(visible = won && showWon, onOutside = {}) { WinCard(vm) }
    }
}

/**
 * Row 1 of PRD 5.1: the headline and flower over columns 1 to 4, the buttons over columns 5 to 7.
 * The weights are those widths in mockup pixels: 4 columns and 3 gaps, 3 columns and 2 gaps.
 */
@Composable
private fun Header(state: UiState, vm: GameViewModel, modifier: Modifier) {
    val s = LocalScale.current
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(s.dp(14))) {
        Row(Modifier.weight(4 * 156f + 3 * 14f).fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
            val space = Modifier.weight(1f).fillMaxHeight().padding(end = s.dp(12))
            val message = when (state.headline) {
                Headline.Title -> null
                Headline.CannotMove -> R.string.cannot_move
                Headline.TryThisCard -> R.string.try_this_card
                Headline.TurnOver -> R.string.turn_over
                Headline.Stuck -> R.string.stuck
            }
            if (message == null) {
                FitText(stringResource(R.string.title), s.text(52, color = LocalAccent.current, lineHeight = 1.12f), space, align = Alignment.CenterStart)
            } else {
                FitText(stringResource(message), s.text(28, lineHeight = 1.12f), space, maxLines = 2, align = Alignment.CenterStart)
            }
            HoldFlower(s.dp(76), onHeld = vm::openSetup)
        }
        Row(Modifier.weight(3 * 156f + 2 * 14f).fillMaxHeight(), horizontalArrangement = Arrangement.spacedBy(s.dp(12))) {
            val fill = Modifier.weight(1f).fillMaxHeight()
            // A thicker border points at Undo when the game is stuck (PRD 5.6); no colour involved.
            ActionButton(stringResource(R.string.undo), vm::onUndo, fill, border = s.dp(if (state.undoAlert) 7 else 4))
            if (state.settings.helpButton) ActionButton(stringResource(R.string.help_me), vm::onHelp, fill)
            ActionButton(
                stringResource(R.string.new_game),
                vm::onNewGame,
                fill,
                fill = LocalAccent.current,
                textColor = Palette.White,
                border = 0.dp,
            )
        }
    }
}

/** A centred white card over the dimmed screen (PRD 9), fading in and out over 150 ms. */
@Composable
private fun OverCard(visible: Boolean, onOutside: () -> Unit, content: @Composable () -> Unit) {
    val s = LocalScale.current
    AnimatedVisibility(visible, enter = fadeIn(tween(150)), exit = fadeOut(tween(150))) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Palette.Scrim)
                .pointerInput(onOutside) { detectTapGestures { onOutside() } },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .width(s.dp(640))
                    .clip(RoundedCornerShape(s.dp(40)))
                    .background(Palette.White)
                    // Taps on the card itself are not taps outside it.
                    .pointerInput(Unit) { detectTapGestures { } }
                    .padding(s.dp(48)),
            ) { content() }
        }
    }
}

@Composable
private fun NewGameCard(vm: GameViewModel) {
    val s = LocalScale.current
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(s.dp(20)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(
            stringResource(R.string.new_game_question),
            style = s.text(50, lineHeight = 1.1f).copy(textAlign = TextAlign.Center),
        )
        BasicText(
            stringResource(R.string.new_game_warning),
            style = s.text(30, weight = 700, color = Palette.SecondaryText).copy(textAlign = TextAlign.Center),
        )
        Row(
            Modifier.fillMaxWidth().padding(top = s.dp(12)).height(s.dp(110)),
            horizontalArrangement = Arrangement.spacedBy(s.dp(16)),
        ) {
            val fill = Modifier.weight(1f).fillMaxHeight()
            ActionButton(stringResource(R.string.keep_playing), vm::onKeepPlaying, fill, fontPx = 34, radiusPx = 30)
            ActionButton(
                stringResource(R.string.new_game),
                vm::onConfirmNewGame,
                fill,
                fill = LocalAccent.current,
                textColor = Palette.White,
                border = 0.dp,
                fontPx = 34,
                radiusPx = 30,
            )
        }
    }
}

@Composable
private fun WinCard(vm: GameViewModel) {
    val s = LocalScale.current
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(s.dp(18)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Flower(s.dp(140))
        BasicText(
            stringResource(R.string.well_done),
            style = s.text(60, color = LocalAccent.current, lineHeight = 1.1f).copy(textAlign = TextAlign.Center),
        )
        BasicText(
            stringResource(R.string.finished),
            style = s.text(30, weight = 700, color = Palette.SecondaryText).copy(textAlign = TextAlign.Center),
        )
        ActionButton(
            stringResource(R.string.new_game),
            vm::onConfirmNewGame,
            Modifier.padding(top = s.dp(12)).size(s.dp(330), s.dp(110)),
            fill = LocalAccent.current,
            textColor = Palette.White,
            border = 0.dp,
            fontPx = 36,
            radiusPx = 28,
        )
    }
}
