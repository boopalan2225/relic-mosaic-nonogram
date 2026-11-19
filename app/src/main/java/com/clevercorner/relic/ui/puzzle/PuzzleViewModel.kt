package com.clevercorner.relic.ui.puzzle

import androidx.compose.runtime.Stable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.clevercorner.relic.AppContainer
import com.clevercorner.relic.data.art.ArtImageCache
import com.clevercorner.relic.data.content.ContentRepository
import com.clevercorner.relic.data.save.SaveRepository
import com.clevercorner.relic.domain.art.CellCoord
import com.clevercorner.relic.domain.art.PlotCoord
import com.clevercorner.relic.domain.model.Expedition
import com.clevercorner.relic.domain.model.dailyFeaturedPlot
import com.clevercorner.relic.domain.model.todayEpochDay
import com.clevercorner.relic.domain.model.unlockedExpeditionIds
import com.clevercorner.relic.domain.puzzle.CellMark
import com.clevercorner.relic.domain.puzzle.HintResult
import com.clevercorner.relic.domain.puzzle.MarkChange
import com.clevercorner.relic.domain.puzzle.PuzzleMarks
import com.clevercorner.relic.domain.puzzle.PuzzleSession
import com.clevercorner.relic.domain.puzzle.nextHint
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Which mark a touch lays down. */
enum class PaintMode { FILL, CROSS }

/** The line a drag is confined to once it commits to a direction. */
private enum class StrokeAxis { ROW, COLUMN }

/** Where the player is in the solve-then-reward sequence. */
enum class PuzzlePhase {
    LOADING,
    SOLVING,

    /**
     * Solved and **already saved**. The full-patch reveal is on screen.
     *
     * Saving happens on entry to this phase, never on exit, so skipping the
     * animation or killing the app during it cannot lose the completion.
     */
    RESTORED,

    FAILED_TO_LOAD,
}

@Immutable
data class PuzzleUiState(
    val phase: PuzzlePhase = PuzzlePhase.LOADING,
    val expedition: Expedition? = null,
    val plot: PlotCoord? = null,
    val session: PuzzleSession? = null,
    val artwork: ImageBitmap? = null,
    val paintMode: PaintMode = PaintMode.FILL,
    /**
     * The cell the player last touched, for the board's cursor ring.
     *
     * "Where you are", not "what you just painted" -- it follows the finger
     * across cells a stroke leaves unchanged, and it outlives the stroke so
     * the place stays marked while you look up at the clue.
     */
    val focusedCell: CellCoord? = null,
    /**
     * Hearts still beating. One stops each time a stroke lays down a
     * mark the answer disagrees with; at zero the dig stops until the
     * player restarts the plot or watches an ad to relight them.
     *
     * Session state, not saved state. Leaving the plot and coming back
     * relights the hearts, which is a loophole only in a game that was
     * trying to punish you -- this one is explicitly no-timer, no-fail
     * (section 1), and lives are here for tension, not for a wall.
     */
    val livesRemaining: Int = LIFE_BUDGET,
    /**
     * Hints bought with an ad view, on top of [HINT_BUDGET].
     *
     * Separate from the session's `hintsUsed` because that number is
     * persisted and feeds the daily bonus: an earned hint must not look
     * like an unspent one.
     */
    val hintsGranted: Int = 0,
    /**
     * Cells the last stroke got wrong, for as long as the flash lasts.
     *
     * The marks themselves are already corrected to crosses by the time
     * this is set -- see [PuzzleSession.withMistakesCorrected]. This is
     * the *event*, not the state: it is what lets the board say "here,
     * this is what cost you a heart" and then let it go.
     */
    val blunderCells: Set<CellCoord> = emptySet(),
    /** The last hint asked for, kept on screen until dismissed or superseded. */
    val hint: HintResult? = null,
    /**
     * Marks laid, ever, this session. Only ever compared with its own
     * previous value -- it is the "something happened" signal the touch
     * and sound feedback keys off, not a statistic.
     */
    val markTicks: Int = 0,
    /** Accessibility setting, mirrored from the save so drawing can read it. */
    val solidFillMode: Boolean = false,
    /**
     * Coins paid for the plot just restored, including the expedition
     * bonus if this was the last one.
     *
     * Only meaningful in [PuzzlePhase.RESTORED], and read back from the
     * write that granted it rather than recomputed here -- the save decides
     * what a plot is worth, so the celebration cannot claim a reward the
     * purse did not actually receive.
     */
    val coinsAwarded: Int = 0,
    /**
     * The extra coins from today's featured plot, on top of [coinsAwarded]
     * -- see [com.clevercorner.relic.domain.model.dailyFeaturedPlot]. Zero
     * on every plot except the one day's dig picks out, and zero on that
     * one too if its bonus was already claimed earlier today.
     */
    val dailyBonusAwarded: Int = 0,
    /** The streak after claiming [dailyBonusAwarded], for the celebration line. Null when no bonus was claimed. */
    val dailyStreakAfterClaim: Int? = null,
    /** Feedback settings, mirrored the same way so the board can answer a touch. */
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val error: String? = null,
) {
    val isComplete: Boolean get() = phase == PuzzlePhase.RESTORED

    /**
     * Whether the board accepts marks right now.
     *
     * Being out of hearts is deliberately **not** a [PuzzlePhase]. The
     * phases are the load-solve-restore sequence, each of which draws a
     * different screen; running out is a modal interruption to solving
     * that the player is expected to leave again, and giving it a phase
     * would mean every `when` on phase has to decide what a half-solved
     * board looks like.
     */
    val canPlay: Boolean get() = phase == PuzzlePhase.SOLVING && livesRemaining > 0

    /** The dig has stalled: the dialog is up, the board is frozen behind it. */
    val isOutOfLives: Boolean get() = phase == PuzzlePhase.SOLVING && livesRemaining <= 0

    /**
     * How much of the picture is out of the ground, `0f..1f`.
     *
     * Read straight off the session rather than tracked alongside it: a
     * second counter kept in step by hand is a second counter that will
     * eventually disagree with the board.
     */
    val progress: Float get() = session?.progress ?: 0f

    /** Cells the current hint is pointing at, for the board to highlight. */
    val hintCells: List<CellCoord>
        get() = when (val hint = hint) {
            is HintResult.Explained -> hint.deduction.cells
            is HintResult.Contradiction -> listOf(hint.cell)
            else -> emptyList()
        }

    /**
     * Hints left on this puzzle: the fixed stock, plus anything earned.
     *
     * [HINT_BUDGET] is a stock, not a designed economy -- section 9 leaves
     * hint allowance explicitly open as a product decision. Two rather
     * than three because running out is now a *feature*: an exhausted
     * hint button offers an ad for one more, which never happened when
     * the stock outlasted the average puzzle.
     */
    val hintsRemaining: Int
        get() = (HINT_BUDGET + hintsGranted - (session?.hintsUsed ?: 0)).coerceAtLeast(0)
}

/** See [PuzzleUiState.hintsRemaining]. */
private const val HINT_BUDGET = 2

/** See [PuzzleUiState.livesRemaining]. */
const val LIFE_BUDGET = 3

/**
 * How long a wrong mark stays red.
 *
 * Long enough to be seen and connected to the heart that just went out,
 * short enough that the player is not waiting on it to carry on marking.
 * The board stays live throughout -- this is a flash, not a penalty box.
 */
private const val BLUNDER_FLASH_MS = 850L

/**
 * Drives one puzzle.
 *
 * Strokes are accumulated and committed as a unit, so dragging across twelve
 * cells is one update rather than twelve. The committed session is the only
 * thing ever saved; the in-flight stroke is display state.
 */
/**
 * `@Stable` rather than `@Immutable`: this object holds mutable internals,
 * but the *reference* handed to composables never changes for the life of
 * the screen, and every piece of state it exposes is observable. That is
 * exactly the contract `@Stable` describes, and it is what lets composables
 * taking one as a parameter skip recomposition.
 */
@Stable
class PuzzleViewModel(
    private val expeditionId: String,
    private val plotIndex: Int,
    private val content: ContentRepository,
    private val saves: SaveRepository,
    private val artworkCache: ArtImageCache,
) : ViewModel() {

    private val _state = MutableStateFlow(PuzzleUiState())
    val state: StateFlow<PuzzleUiState> = _state.asStateFlow()

    /** Committed state. The displayed session is this plus [strokeChanges]. */
    private var committed: PuzzleSession? = null
    private var strokeChanges = mutableListOf<MarkChange>()
    private var strokeTarget: CellMark? = null

    /** Where the current stroke began, what was there, and the line it was locked to. */
    private var strokeOrigin: CellCoord? = null
    private var strokeOriginMark: CellMark? = null
    private var strokeAxis: StrokeAxis? = null

    /**
     * Set the moment a stroke lays down a mark the answer disagrees with.
     *
     * A halted stroke accepts no further cells until the finger lifts. This
     * is what keeps "one stroke, one heart" honest: without it, one drag
     * across a row could place four wrong marks, let the board auto-correct
     * them into crosses, and teach the player the whole row for a single
     * life -- a brute-force reveal with a flat fee. Now a wrong mark costs
     * a heart *and* ends the gesture, so it is one mistake for one heart.
     */
    private var strokeHalted = false

    /** The countdown that takes the red off the last blunder. */
    private var blunderFade: Job? = null

    /** Whether this exact plot is today's featured dig, computed once at load. */
    private var isDailyFeature: Boolean = false

    init {
        viewModelScope.launch { load() }
        // Collected rather than read once: toggling solid-fill in settings
        // must change the board the player is looking at, not the next one.
        // Same for the two feedback switches -- see [BoardFeedback].
        viewModelScope.launch {
            saves.solidFillMode.collect { enabled ->
                _state.value = _state.value.copy(solidFillMode = enabled)
            }
        }
        viewModelScope.launch {
            saves.soundEnabled.collect { enabled ->
                _state.value = _state.value.copy(soundEnabled = enabled)
            }
        }
        viewModelScope.launch {
            saves.hapticsEnabled.collect { enabled ->
                _state.value = _state.value.copy(hapticsEnabled = enabled)
            }
        }
    }

    private suspend fun load() {
        val expedition = runCatching { content.catalog().expedition(expeditionId) }
            .getOrElse { return fail(it.message) }

        if (plotIndex !in 0 until expedition.plotCount) {
            return fail("Plot $plotIndex is not on this map")
        }
        // An expedition can be announced in the catalogue before its puzzles
        // are generated (section 3). The Map screen only lets a player reach
        // here for an installed one, but this guards the route directly too
        // -- a failed load is recoverable; an uncaught exception from a
        // coroutine is a crash.
        if (!expedition.isPlayable) {
            return fail("${expedition.title} has no puzzles installed yet")
        }
        val plot = expedition.grid.plotAt(plotIndex)
        val puzzleId = expedition.puzzleIdAt(plot)

        val solution = runCatching { content.solution(expeditionId, puzzleId) }
            .getOrElse { return fail(it.message) }

        val saved = saves.board(expeditionId, puzzleId, solution.size)
        val session = PuzzleSession.start(
            puzzleId = puzzleId,
            solution = solution,
            marks = saved?.marks ?: PuzzleMarks.empty(solution.size),
            hintsUsed = saved?.hintsUsed ?: 0,
            // Saves written before marks were corrected on the spot can
            // still carry wrong ones, in either direction. Left alone a
            // wrong fill would be invisible -- it reveals no artwork, so
            // it draws as bare ground -- and either kind makes the plot
            // unsolvable, because `isSolved` compares the marks to the
            // answer exactly.
        ).withMistakesCorrected()
        committed = session

        _state.value = PuzzleUiState(
            phase = PuzzlePhase.SOLVING,
            expedition = expedition,
            plot = plot,
            session = session,
        )

        val image = runCatching { artworkCache.fullArtwork(expedition.art) }.getOrNull()
        _state.value = _state.value.copy(artwork = image)

        isDailyFeature = isTodaysFeaturedPlot(expedition, plot)
    }

    /**
     * Whether [plot] in [expedition] is the one day's dig picked out.
     *
     * A full catalogue read just to answer one yes/no question looks
     * heavier than it is: the catalogue is parsed once and cached by
     * [ContentRepository], and this runs once per puzzle load, not per
     * frame. The alternative -- threading the answer down from whatever
     * screen linked here -- would mean every entry point into a puzzle
     * (the map, the filmstrip, a future deep link) has to know about the
     * daily economy to pass it along. One cheap read here is cheaper than
     * that coupling.
     */
    private suspend fun isTodaysFeaturedPlot(expedition: Expedition, plot: PlotCoord): Boolean {
        val catalog = runCatching { content.catalog() }.getOrNull() ?: return false
        val progressById = saves.allProgress(catalog.expeditions).firstOrNull() ?: return false
        val purchasedIds = saves.purchasedExpeditionIds.firstOrNull() ?: emptySet()
        val unlocked = unlockedExpeditionIds(catalog.expeditions, progressById, purchasedIds)
        val featured = dailyFeaturedPlot(catalog.expeditions, progressById, unlocked, todayEpochDay())
        return featured?.first?.id == expedition.id && featured.second == plot
    }

    // Note: no artwork release in onCleared. The map this screen returns to
    // wants the same image, and the cache is keyed by id, so holding it across
    // the transition avoids re-decoding 6 MiB for no reason. The map's own
    // ViewModel owns releasing it when the expedition is actually left.

    private fun fail(message: String?) {
        _state.value = PuzzleUiState(
            phase = PuzzlePhase.FAILED_TO_LOAD,
            error = message ?: "Could not load this puzzle",
        )
    }

    fun setPaintMode(mode: PaintMode) {
        _state.value = _state.value.copy(paintMode = mode)
    }

    /**
     * Begins a stroke at [cell] and decides what the whole stroke will lay down.
     *
     * The target is chosen once, from the first cell, and every cell the drag
     * touches gets that same value. Toggling per cell instead would mean
     * dragging back over your own stroke erases it, which is the classic way
     * to make a painting gesture feel broken.
     */
    fun startStroke(cell: CellCoord) {
        val session = committed ?: return
        if (!_state.value.canPlay) return

        val wanted = when (_state.value.paintMode) {
            PaintMode.FILL -> CellMark.FILLED
            PaintMode.CROSS -> CellMark.CROSSED
        }
        // Touching a cell that already holds the wanted mark clears it, so one
        // gesture both paints and erases.
        val target = if (session.marks[cell] == wanted) CellMark.UNKNOWN else wanted

        strokeTarget = target
        strokeOrigin = cell
        strokeOriginMark = session.marks[cell]
        strokeAxis = null
        strokeHalted = false
        strokeChanges = mutableListOf()
        extendStroke(cell)
    }

    /**
     * Extends the stroke to [cell], **locked to one row or one column**.
     *
     * A nonogram is read and played in straight lines, and a finger dragged
     * across glass is not straight. Free painting turned a quick swipe along
     * a row into a staircase of crosses through three other rows -- marks
     * the player never meant to make, on lines they were not even thinking
     * about, all in a single stroke.
     *
     * So the first cell the drag leaves its origin for picks the axis, by
     * whichever delta is larger, and every later cell is **projected** onto
     * that line rather than dropped. Projecting, not ignoring: a swipe that
     * drifts a row downward still paints the row it started on, with no gaps
     * where the finger wandered.
     *
     * ### A drag continues what the first touch started
     *
     * Past the origin, a stroke only writes over cells that look like the
     * one the finger went down on. The origin itself may overwrite
     * anything -- it was aimed at -- but the cells swept up afterwards
     * were not, and crossing off the empty remainder of a row by feel is
     * the single most common gesture in the game. Without this guard that
     * sweep converts any correct fill it clips into a cross, which now
     * costs a heart ([PuzzleSession.disagrees]) and deletes work the
     * player had already earned. One clipped cell, two punishments, for a
     * gesture the board is designed around.
     *
     * It leaks nothing: the test is against the player's own marks, never
     * against the answer. And it leaves erasing intact -- an erase stroke
     * starts on a marked cell, so "cells like the origin" is exactly the
     * run it is there to rub out.
     */
    fun extendStroke(cell: CellCoord) {
        val session = committed ?: return
        val target = strokeTarget ?: return
        val origin = strokeOrigin ?: return
        if (strokeHalted) return

        if (strokeAxis == null && cell != origin) {
            val dx = abs(cell.x - origin.x)
            val dy = abs(cell.y - origin.y)
            strokeAxis = if (dx >= dy) StrokeAxis.ROW else StrokeAxis.COLUMN
        }
        val painted = when (strokeAxis) {
            StrokeAxis.ROW -> CellCoord(cell.x, origin.y)
            StrokeAxis.COLUMN -> CellCoord(origin.x, cell.y)
            null -> cell
        }

        // Before the no-op guards below, deliberately: dragging across a cell
        // that already holds the target mark still moves the cursor.
        if (_state.value.focusedCell != painted) {
            _state.value = _state.value.copy(focusedCell = painted)
        }

        if (strokeChanges.any { it.cell == painted }) return

        val from = session.marks.with(strokeChanges)[painted]
        if (from == target) return
        if (painted != origin && from != strokeOriginMark) return

        strokeChanges.add(MarkChange(painted, from, target))
        // A wrong mark ends the gesture. See [strokeHalted].
        if (session.disagrees(painted, target)) strokeHalted = true
        _state.value = _state.value.copy(
            session = session.applying(strokeChanges),
            markTicks = _state.value.markTicks + 1,
        )
    }

    /**
     * Commits the stroke, then checks for completion.
     *
     * Order matters: validate, persist, and only then let the UI celebrate.
     */
    fun endStroke() {
        val base = committed ?: return
        val changes = strokeChanges.toList()
        strokeChanges = mutableListOf()
        strokeTarget = null
        strokeOrigin = null
        strokeOriginMark = null
        strokeAxis = null
        strokeHalted = false
        if (changes.isEmpty()) return

        val next = base.applying(changes).withMistakesCorrected()
        committed = next
        // Every wrong mark in this stroke, for the flash. The board itself
        // no longer holds them: `withMistakesCorrected` has already turned
        // the bad fills into crosses and cleared the bad crosses, so this
        // is the only record that they happened and it lasts
        // [BLUNDER_FLASH_MS].
        val blunders = changes.blundersAgainst(base)
        // The player moved, so the previous hint is about a board that no
        // longer exists.
        _state.value = _state.value.copy(
            session = next,
            hint = null,
            blunderCells = blunders,
            // Charged per *stroke*, not per cell. A drag that crosses four
            // wrong cells is one misread of one clue, and billing it as
            // four would make a life a tax on using the gesture the
            // board is designed around.
            livesRemaining = _state.value.livesRemaining - if (blunders.isEmpty()) 0 else 1,
        )
        if (blunders.isNotEmpty()) fadeBlunderFlash()

        if (next.isSolved) completePlot(next) else persist(next)
    }

    /**
     * Takes the red off the board a moment after it lands.
     *
     * The cross underneath is the lasting record; the red is only there
     * long enough to say *which* mark cost the heart. Cancelling the
     * previous job matters: two quick blunders would otherwise have the
     * first one's timer wipe the second one's flash early.
     */
    private fun fadeBlunderFlash() {
        blunderFade?.cancel()
        blunderFade = viewModelScope.launch {
            delay(BLUNDER_FLASH_MS)
            _state.value = _state.value.copy(blunderCells = emptySet())
        }
    }

    /** The cells in this stroke that the answer disagrees with. */
    private fun List<MarkChange>.blundersAgainst(session: PuzzleSession): Set<CellCoord> =
        filterTo(mutableSetOf()) { session.disagrees(it.cell, it.to) }
            .mapTo(mutableSetOf()) { it.cell }

    /**
     * Refills every heart, leaving the board exactly as it is.
     *
     * The caller is responsible for having actually earned this -- it is
     * wired to a rewarded ad's verified-completion callback and nothing
     * else. See [com.clevercorner.relic.ui.common.RewardedAdController].
     */
    fun refillLives() {
        _state.value = _state.value.copy(livesRemaining = LIFE_BUDGET, blunderCells = emptySet())
    }

    /** One more hint, earned the same way and with the same caveat. */
    fun grantHint() {
        _state.value = _state.value.copy(hintsGranted = _state.value.hintsGranted + 1)
    }

    /**
     * Clears the plot back to bare ground and refills the hearts.
     *
     * Hints already spent stay spent. The board is the thing being given
     * back, and refunding the hints too would make "restart" the cheapest
     * way to farm them.
     */
    fun restartPlot() {
        val session = committed ?: return
        val next = PuzzleSession.start(
            puzzleId = session.puzzleId,
            solution = session.solution,
            hintsUsed = session.hintsUsed,
        )
        committed = next
        _state.value = _state.value.copy(
            session = next,
            hint = null,
            focusedCell = null,
            blunderCells = emptySet(),
            livesRemaining = LIFE_BUDGET,
        )
        persist(next)
    }

    /**
     * Spends one hint: finds the next deduction the player could have made,
     * applies it, and keeps the reasoning on screen so they can follow it.
     *
     * A hint that merely reveals a cell teaches nothing. This runs the
     * single-line solver in the domain, which only ever finds steps a human
     * could find, so the explanation is honest rather than a rationalisation
     * of an answer looked up in the solution.
     *
     * A contradiction costs nothing: if the board already disagrees with the
     * answer, no further deduction is trustworthy, so the hint points at the
     * bad mark instead and the budget is left alone.
     */
    fun useHint() {
        val session = committed ?: return
        if (!_state.value.canPlay) return
        if (_state.value.hintsRemaining <= 0) return

        when (val hint = session.nextHint()) {
            is HintResult.Contradiction -> {
                _state.value = _state.value.copy(hint = hint)
            }

            is HintResult.Explained -> {
                val next = session.hinted(hint.deduction.cells, hint.deduction.mark)
                committed = next
                _state.value = _state.value.copy(session = next, hint = hint)
                if (next.isSolved) completePlot(next) else persist(next)
            }

            HintResult.Nothing -> {
                _state.value = _state.value.copy(hint = hint)
            }
        }
    }

    /** Clears the hint card without spending or refunding anything. */
    fun dismissHint() {
        _state.value = _state.value.copy(hint = null)
    }

    private fun persist(session: PuzzleSession) {
        viewModelScope.launch {
            saves.saveBoard(expeditionId, session.puzzleId, session.marks, session.hintsUsed)
        }
    }

    /**
     * Records the restored plot, then reveals.
     *
     * The phase only advances once the write has returned. Section 5 asks for
     * exactly this ordering, and it is the difference between "the animation
     * was interrupted" and "the player solved it twice".
     */
    private fun completePlot(session: PuzzleSession) {
        viewModelScope.launch {
            val plot = _state.value.plot ?: return@launch
            val expedition = _state.value.expedition ?: return@launch
            val awarded = saves.completePlot(
                expedition = expedition,
                plotIndex = expedition.grid.indexOf(plot),
                puzzleId = session.puzzleId,
            )
            // A second, independent reward, not folded into the call above:
            // the plot reward is paid for digging, the daily bonus is paid
            // for digging *today's* one spotlighted plot, and the two must
            // stay separable so the ledger -- and the celebration card --
            // can say which was which.
            val dailyClaim = if (isDailyFeature) {
                saves.claimDailyReward(hintsUsed = session.hintsUsed, epochDay = todayEpochDay())
            } else null
            _state.value = _state.value.copy(
                phase = PuzzlePhase.RESTORED,
                coinsAwarded = awarded,
                dailyBonusAwarded = dailyClaim?.total ?: 0,
                dailyStreakAfterClaim = dailyClaim?.newStreakCount,
            )
        }
    }

    companion object {
        fun factory(
            container: AppContainer,
            expeditionId: String,
            plotIndex: Int,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                PuzzleViewModel(
                    expeditionId = expeditionId,
                    plotIndex = plotIndex,
                    content = container.content,
                    saves = container.saves,
                    artworkCache = container.artwork,
                )
            }
        }
    }
}
