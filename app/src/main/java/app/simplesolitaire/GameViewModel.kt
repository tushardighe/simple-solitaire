package app.simplesolitaire

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.simplesolitaire.domain.FetchError
import app.simplesolitaire.domain.SavedGame
import app.simplesolitaire.domain.SettingLine
import app.simplesolitaire.domain.Settings
import app.simplesolitaire.domain.SheetCache
import app.simplesolitaire.domain.SheetSettings
import app.simplesolitaire.engine.Card
import app.simplesolitaire.engine.Deal
import app.simplesolitaire.engine.DealBook
import app.simplesolitaire.engine.Game
import app.simplesolitaire.engine.Move
import app.simplesolitaire.engine.Solver
import app.simplesolitaire.platform.FetchResult
import app.simplesolitaire.platform.SheetFetcher
import app.simplesolitaire.platform.Sounds
import app.simplesolitaire.platform.Storage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

enum class Screen { Game, Setup }

/** What the headline says: the game's name until there is something to say (PRD 5). */
enum class Headline { Title, CannotMove, TryThisCard, TurnOver, Stuck }

/** The cards that were tapped but cannot move. [serial] makes each nudge a new one. */
data class Nudge(val cards: Set<Int>, val serial: Int)

/** What the Setup screen shows about the sheet. */
data class SetupState(
    val link: String = "",
    val fetching: Boolean = false,
    val fetchedAt: Long = 0,
    val error: FetchError? = null,
    val lines: List<SettingLine> = emptyList(),
)

data class UiState(
    /** Null only for the moment it takes to read the saved game. */
    val game: Game? = null,
    val settings: Settings = Settings(),
    val screen: Screen = Screen.Game,
    /** The "Start a new game?" card is showing. */
    val askNew: Boolean = false,
    val headline: Headline = Headline.Title,
    /** The tap Help me suggests: its card, or the face-down pile, is lit. */
    val hint: Move? = null,
    /** Undo has a thicker border, after "This one is stuck." */
    val undoAlert: Boolean = false,
    val nudge: Nudge? = null,
    val setup: SetupState = SetupState(),
)

class GameViewModel(app: Application) : AndroidViewModel(app) {

    private val storage = Storage(app)
    private val sounds = Sounds()

    // Saves run one at a time, in order, and are not cancelled when the screen goes away.
    private val saver = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    /** The bundled deals, read the first time a new game needs one. */
    private val deals = viewModelScope.async(Dispatchers.IO, CoroutineStart.LAZY) { DealBook.load() }

    /** Where the last deals played sit in the bundled list. */
    private var recent = emptyList<Int>()

    /** A way to win found by Help me after she left the deal's own solution: every tap from the start. */
    private var guide: List<Move>? = null

    private var sheet = SheetCache()
    private var loaded = false
    private var dealing: Job? = null
    private var thinking: Job? = null
    private var finishing: Job? = null
    private var fetch: Job? = null
    private val lastTap = HashMap<String, Long>()
    private var nudges = 0

    init {
        viewModelScope.launch {
            val (cache, text) = withContext(Dispatchers.IO) { storage.readSheet() to storage.readGame() }
            sheet = cache
            publishSheet()
            loaded = true
            val saved = text?.let(SavedGame::decode)
            recent = saved?.recent.orEmpty()
            val game = saved?.game()
            if (game != null) {
                _state.update { it.copy(game = game) }
                finishIfReady()
            } else {
                // The first start, or a damaged save: a fresh game, without a message (PRD 11).
                newGame()
            }
            fetchIfStale()
        }
    }

    // ---- Playing ----

    /** A tap on a card. One that is face down, or at home, is never passed here. */
    fun onCard(card: Card) {
        val game = playable() ?: return
        val move = game.board.tapFor(card) ?: return
        if (!accept("card${card.id}")) return
        click()
        val next = game.play(move)
        if (next != null) {
            show(next)
        } else {
            val cards = game.board.cardsOf(move).map { it.id }.toSet()
            _state.update {
                it.copy(headline = Headline.CannotMove, hint = null, undoAlert = false, nudge = Nudge(cards, ++nudges))
            }
        }
    }

    /** A tap on the face-down pile or, when it is empty, on its place. */
    fun onStock() {
        val game = playable() ?: return
        val next = game.play(Move.Turn) ?: return
        if (!accept("stock")) return
        click()
        show(next)
    }

    fun onUndo() {
        val game = playable() ?: return
        val before = game.undo() ?: return
        if (!accept("undo")) return
        click()
        show(before)
    }

    /**
     * Suggests the next move without making it (PRD 5.6): the next tap of a solution she is still
     * on, else whatever the solver finds in a second, else a plain sensible move.
     */
    fun onHelp() {
        val game = playable() ?: return
        if (!_state.value.settings.helpButton || !accept("help")) return
        click()
        val known = Game.nextOn(game.deal.solution, game.moves) ?: guide?.let { Game.nextOn(it, game.moves) }
        if (known != null) {
            suggest(known)
            return
        }
        thinking = viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                Solver.solve(game.board, maxNodes = SOLVER_NODES, maxMillis = SOLVER_MILLIS)
            }
            if (_state.value.game !== game) return@launch
            when (result) {
                is Solver.Result.Solved -> {
                    guide = game.moves + result.moves
                    suggest(result.moves.first())
                }
                Solver.Result.Unwinnable -> stuck()
                Solver.Result.GaveUp -> game.board.simpleHint()?.let(::suggest) ?: stuck()
            }
        }
    }

    private fun suggest(move: Move) = _state.update {
        it.copy(
            headline = if (move == Move.Turn) Headline.TurnOver else Headline.TryThisCard,
            hint = move,
            undoAlert = false,
            nudge = null,
        )
    }

    private fun stuck() = _state.update {
        it.copy(headline = Headline.Stuck, hint = null, undoAlert = true, nudge = null)
    }

    /** The game, when a tap on the table may change it now. */
    private fun playable(): Game? {
        val state = _state.value
        if (state.screen != Screen.Game || state.askNew) return null
        if (thinking?.isActive == true || finishing?.isActive == true || dealing?.isActive == true) return null
        return state.game?.takeUnless { it.won }
    }

    /** Puts the game after an accepted tap on screen, clearing whatever the last tap said. */
    private fun show(game: Game) {
        _state.update {
            it.copy(game = game, headline = Headline.Title, hint = null, undoAlert = false, nudge = null)
        }
        save(game)
        if (game.won) chime() else finishIfReady()
    }

    /**
     * With every card face up and both piles empty, the rest go home by themselves, one every
     * 120 ms (PRD 5.8). Her taps wait until they are all there.
     */
    private fun finishIfReady() {
        if (finishing?.isActive == true || !readyToFinish()) return
        finishing = viewModelScope.launch {
            while (readyToFinish()) {
                delay(FINISH_STEP_MILLIS)
                val game = _state.value.game ?: break
                val next = game.board.nextHome()?.let(game::play) ?: break
                _state.update { it.copy(game = next, headline = Headline.Title, hint = null, undoAlert = false, nudge = null) }
                save(next)
                if (next.won) chime()
            }
        }
    }

    private fun readyToFinish(): Boolean =
        _state.value.let { it.settings.autoFinish && it.game?.board?.readyToFinish == true }

    // ---- New game ----

    fun onNewGame() {
        val state = _state.value
        val game = state.game ?: return
        if (state.screen != Screen.Game || state.askNew || !accept("new")) return
        click()
        // A finished game has nothing to lose, so it starts at once without asking (PRD 5.9).
        if (game.won) newGame() else _state.update { it.copy(askNew = true) }
    }

    fun onKeepPlaying() {
        if (!_state.value.askNew || !accept("keep")) return
        click()
        dismissNewGame()
    }

    /** Tapping outside the card, or system Back: the same as Keep playing. */
    fun dismissNewGame() = _state.update { it.copy(askNew = false) }

    /** New game on either card. */
    fun onConfirmNewGame() {
        val state = _state.value
        if (!(state.askNew || state.game?.won == true) || !accept("confirm")) return
        click()
        newGame()
    }

    /** Deals one of the bundled winnable deals, not one of the last 50 played (PRD 5.5). */
    private fun newGame() {
        if (dealing?.isActive == true) return
        thinking?.cancel()
        finishing?.cancel()
        dealing = viewModelScope.launch {
            val book: List<Deal> = deals.await()
            if (book.isEmpty()) return@launch
            val index = SavedGame.nextDeal(book.size, recent) { Random.nextInt(it) }
            recent = SavedGame.remember(recent, index)
            guide = null
            val game = Game.start(book[index])
            _state.update {
                it.copy(game = game, askNew = false, headline = Headline.Title, hint = null, undoAlert = false, nudge = null)
            }
            save(game)
        }
    }

    // ---- Small things ----

    /** Debounce: a second tap on the same control within 300 ms is ignored (PRD 5). */
    private fun accept(control: String): Boolean {
        val now = SystemClock.elapsedRealtime()
        val last = lastTap[control]
        if (last != null && now - last < DEBOUNCE_MILLIS) return false
        lastTap[control] = now
        return true
    }

    private fun click() {
        if (_state.value.settings.sounds) sounds.click()
    }

    private fun chime() {
        if (_state.value.settings.sounds) sounds.chime()
    }

    private fun save(game: Game) {
        val played = recent
        saver.launch { storage.writeGame(SavedGame.of(game, played).encode()) }
    }

    // ---- Setup and the settings sheet ----

    fun openSetup() = _state.update { it.copy(screen = Screen.Setup, askNew = false) }

    fun closeSetup() = _state.update { it.copy(screen = Screen.Game) }

    fun onSaveLink(text: String) {
        val link = text.trim()
        fetch?.cancel()
        // With the link removed there is no sheet, so the game returns to the defaults.
        sheet = if (link.isEmpty()) SheetCache() else sheet.copy(link = link, error = null)
        persistSheet()
        publishSheet(fetching = false)
        fetchNow()
    }

    fun onRefresh() = fetchNow()

    /** The app came to the foreground (PRD 8.3). */
    fun onForegrounded() {
        if (loaded) fetchIfStale()
    }

    private fun fetchIfStale() {
        val age = System.currentTimeMillis() - sheet.fetchedAt
        if (age > STALE_MILLIS || age < 0) fetchNow()
    }

    private fun fetchNow() {
        val link = sheet.link
        if (link.isEmpty() || fetch?.isActive == true) return
        val url = SheetSettings.fetchUrl(link)
        if (url == null) {
            sheet = sheet.copy(error = FetchError.BadLink)
            persistSheet()
            publishSheet()
            return
        }
        fetch = viewModelScope.launch {
            publishSheet(fetching = true)
            val result = withContext(Dispatchers.IO) { SheetFetcher.fetch(url) }
            sheet = when (result) {
                is FetchResult.Ok ->
                    // Google answers with the first tab when there is none named Solitaire, so a tab
                    // holding no setting at all is an error, and the last good settings stay.
                    if (SheetSettings.parse(result.text).recognised) {
                        sheet.copy(csv = result.text, fetchedAt = System.currentTimeMillis(), error = null)
                    } else {
                        sheet.copy(error = FetchError.NoSolitaireTab)
                    }
                FetchResult.Unreachable -> sheet.copy(error = FetchError.Unreachable)
                FetchResult.NotASheet -> sheet.copy(error = FetchError.NotShared)
            }
            persistSheet()
            publishSheet(fetching = false)
        }
    }

    private fun persistSheet() {
        val cache = sheet
        saver.launch { storage.writeSheet(cache) }
    }

    /** Puts the settings now in force, and what Setup says about them, on screen. */
    private fun publishSheet(fetching: Boolean = _state.value.setup.fetching) {
        val report = SheetSettings.parse(sheet.csv)
        _state.update {
            it.copy(
                settings = report.settings,
                setup = SetupState(sheet.link, fetching, sheet.fetchedAt, sheet.error, report.lines),
                // Help me's suggestion goes when its button does.
                hint = if (report.settings.helpButton) it.hint else null,
            )
        }
        // auto_finish takes effect immediately (PRD 8.2).
        finishIfReady()
    }

    override fun onCleared() {
        sounds.release()
    }

    private companion object {
        const val DEBOUNCE_MILLIS = 300L
        const val FINISH_STEP_MILLIS = 120L
        const val STALE_MILLIS = 15 * 60 * 1000L

        /** Help me's solver stops after a second (PRD 5.6); the node limit only bounds its memory. */
        const val SOLVER_MILLIS = 1000L
        const val SOLVER_NODES = 1_500_000
    }
}
