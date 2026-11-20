package com.clevercorner.relic.ui.daily

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.clevercorner.relic.AppContainer
import com.clevercorner.relic.data.content.ContentRepository
import com.clevercorner.relic.data.save.SaveRepository
import com.clevercorner.relic.domain.art.CellCoord
import com.clevercorner.relic.domain.model.DailyArtifact
import com.clevercorner.relic.domain.model.DigSeal
import com.clevercorner.relic.domain.model.SealBreak
import com.clevercorner.relic.domain.model.artifactFor
import com.clevercorner.relic.domain.model.todayEpochDay
import com.clevercorner.relic.domain.puzzle.BoardStroke
import com.clevercorner.relic.domain.puzzle.CellMark
import com.clevercorner.relic.domain.puzzle.HintResult
import com.clevercorner.relic.domain.puzzle.PuzzleSession
import com.clevercorner.relic.domain.puzzle.nextHint
import com.clevercorner.relic.ui.puzzle.PaintMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Where the player is in the dig-then-reveal sequence. */
enum class DigPhase {
    LOADING,

    /** The board is live. */
    DIGGING,

    /**
     * Solved. The silhouette is resolving into the artifact.
     *
     * A phase rather than a flag because it draws a genuinely different
     * screen: no clues, no controls, no grid -- just the shape.
     */
    REVEALING,

    /** No assemblage is installed. Honest, and not a crash. */
    UNAVAILABLE,
}

/**
 * How far through the reveal we are.
 *
 * Beats, not a single `isRevealing` boolean, because the sequence *is* the
 * reward (`docs/DAILY-DIG-V1.md` 12.3) and each beat has to be able to take
 * as long as it needs. A boolean would collapse the whole thing into one
 * crossfade, which is precisely the flat note the design is trying to avoid.
 */
enum class RevealBeat {
    /** Crosses and grid rules fading out. */
    SETTLE,

    /** Filled cells merging into one solid silhouette. */
    RESOLVE,

    /** Nothing happens. The player reads the shape. This pause is the feature. */
    HOLD,

    /** The catalogue entry, faded in beneath it. */
    NAME,
}

@Immutable
data class DailyDigUiState(
    val phase: DigPhase = DigPhase.LOADING,
    val site: String = "",
    val artifact: DailyArtifact? = null,
    val session: PuzzleSession? = null,
    val paintMode: PaintMode = PaintMode.FILL,
    val focusedCell: CellCoord? = null,
    /**
     * The only thing at stake. Breaks on the first hint or the first wrong
     * mark, never mends, and costs nothing but the mark itself.
     */
    val seal: DigSeal = DigSeal(),
    val hint: HintResult? = null,
    val blunderCells: Set<CellCoord> = emptySet(),
    val reveal: RevealBeat = RevealBeat.SETTLE,
    /** Bumped whenever a mark lands, for touch and sound feedback. */
    val markTicks: Int = 0,
    val solidFillMode: Boolean = false,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
) {
    val canPlay: Boolean get() = phase == DigPhase.DIGGING

    val progress: Float get() = session?.progress ?: 0f

    val hintCells: List<CellCoord>
        get() = when (val hint = hint) {
            is HintResult.Explained -> hint.deduction.cells
            is HintResult.Contradiction -> listOf(hint.cell)
            else -> emptyList()
        }
}

/**
 * Today's dig.
 *
 * ### Why this is not `PuzzleViewModel`
 *
 * It was tempting, and it would have been wrong. `PuzzleViewModel` is built
 * around an expedition plot: it takes an expedition id and a coordinate,
 * saves board state per plot, awards plot coins, checks the daily featured
 * bonus and relights hearts from a rewarded ad. The Daily Dig has none of
 * those things. Reusing it would have meant threading a nullable expedition
 * through every one of them and growing a second meaning for half its
 * fields -- a class that does two jobs and explains neither.
 *
 * What the two genuinely share is the *board*, and that is shared properly:
 * [PuzzleSession] holds the marks, [BoardStroke] holds what a drag means,
 * and `nextHint` holds the deduction. All three are pure domain and belong
 * to neither screen. The ViewModels are thin and different because the
 * screens are thin and different.
 *
 * ### No hearts, and why the seal has to cover mistakes
 *
 * The Daily Dig is deliberately no-fail (`docs/DAILY-DIG-V1.md`): nothing is
 * taken away, so there are no lives to lose. But wrong marks correct
 * themselves ([PuzzleSession.withMistakesCorrected]), so with no cost at all
 * a player could fill every cell, let the board turn the wrong ones into
 * crosses, and watch the artifact solve itself.
 *
 * Rather than bring hearts back to plug that, the seal covers it: it breaks
 * on a hint *or* a wrong mark. One rule -- "the seal records a flawless
 * dig" -- closes the loophole, and losing it still costs nothing but the
 * mark. See [SealBreak].
 */
class DailyDigViewModel(
    private val content: ContentRepository,
    private val saves: SaveRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(DailyDigUiState())
    val state: StateFlow<DailyDigUiState> = _state.asStateFlow()

    /** Committed marks. The displayed session is this plus [stroke]'s changes. */
    private var committed: PuzzleSession? = null
    private var stroke: BoardStroke? = null

    private var blunderFade: Job? = null
    private var revealJob: Job? = null

    init {
        viewModelScope.launch { load() }
        viewModelScope.launch { mirrorSettings() }
    }

    private suspend fun load() {
        val assemblage = content.dailyAssemblage()
        if (assemblage == null) {
            _state.update { it.copy(phase = DigPhase.UNAVAILABLE) }
            return
        }

        val artifact = assemblage.artifactFor(todayEpochDay())
        val session = PuzzleSession.start(
            puzzleId = artifact.id,
            solution = artifact.solution,
        )
        committed = session
        _state.update {
            it.copy(
                phase = DigPhase.DIGGING,
                site = assemblage.site,
                artifact = artifact,
                session = session,
            )
        }
    }

    /**
     * Mirrors the three save-backed settings the board reads.
     *
     * Read rather than passed in, because the board must answer a touch the
     * same way everywhere in the app and a second copy of "is sound on" is
     * a second copy that can be stale.
     *
     * **Every value is read before anything is written**, and the write goes
     * through [MutableStateFlow.update]. Both halves matter. The first
     * version read `_state.value` as the receiver of `.copy(...)` and
     * suspended inside the arguments -- so the receiver was captured
     * *before* the suspension, and this coroutine happily wrote a
     * pre-load snapshot back over the state [load] had filled in
     * meanwhile. The screen sat on LOADING forever with no error anywhere.
     * `update` also makes the read-modify-write atomic against any future
     * third writer.
     */
    private suspend fun mirrorSettings() {
        val solidFill = saves.solidFillMode.firstOrNull() ?: false
        val sound = saves.soundEnabled.firstOrNull() ?: true
        val haptics = saves.hapticsEnabled.firstOrNull() ?: true
        _state.update {
            it.copy(
                solidFillMode = solidFill,
                soundEnabled = sound,
                hapticsEnabled = haptics,
            )
        }
    }

    fun setPaintMode(mode: PaintMode) {
        _state.value = _state.value.copy(paintMode = mode)
    }

    fun startStroke(cell: CellCoord) {
        val session = committed ?: return
        if (!_state.value.canPlay) return

        val wanted = when (_state.value.paintMode) {
            PaintMode.FILL -> CellMark.FILLED
            PaintMode.CROSS -> CellMark.CROSSED
        }
        // Touching a cell that already holds the wanted mark clears it, so
        // one gesture both paints and erases.
        val target = if (session.marks[cell] == wanted) CellMark.UNKNOWN else wanted

        stroke = BoardStroke.begin(session, cell, target)
        extendStroke(cell)
    }

    fun extendStroke(cell: CellCoord) {
        val session = committed ?: return
        val current = stroke ?: return

        val next = current.extendedTo(session, cell)
        stroke = next

        val focusMoved = _state.value.focusedCell != next.lastPainted
        val marksChanged = next.changes.size != current.changes.size
        if (!focusMoved && !marksChanged) return

        _state.value = _state.value.copy(
            focusedCell = next.lastPainted,
            session = if (marksChanged) session.applying(next.changes) else _state.value.session,
            markTicks = _state.value.markTicks + if (marksChanged) 1 else 0,
        )
    }

    fun endStroke() {
        val base = committed ?: return
        val finished = stroke ?: return
        stroke = null
        if (finished.changes.isEmpty()) return

        val next = base.applying(finished.changes).withMistakesCorrected()
        committed = next

        val blunders = finished.blundersAgainst(base)
        _state.value = _state.value.copy(
            session = next,
            hint = null,
            blunderCells = blunders,
            seal = if (blunders.isEmpty()) {
                _state.value.seal
            } else {
                _state.value.seal.broken(SealBreak.MISTAKE)
            },
        )
        if (blunders.isNotEmpty()) fadeBlunderFlash()

        if (next.isSolved) beginReveal()
    }

    fun tap(cell: CellCoord) {
        startStroke(cell)
        endStroke()
    }

    /**
     * Takes the red off the board a moment after it lands.
     *
     * The cross underneath is the lasting record; the red only says *which*
     * mark broke the seal.
     */
    private fun fadeBlunderFlash() {
        blunderFade?.cancel()
        blunderFade = viewModelScope.launch {
            delay(BLUNDER_FLASH_MS)
            _state.value = _state.value.copy(blunderCells = emptySet())
        }
    }

    /**
     * Asks for a hint, and breaks the seal for it.
     *
     * Unlimited, deliberately. A hint budget would be a second thing to run
     * out of in a feature whose whole promise is that nothing runs out; the
     * seal already prices the help, and it only has to be paid once.
     */
    fun useHint() {
        val session = committed ?: return
        if (!_state.value.canPlay) return

        when (val hint = session.nextHint()) {
            is HintResult.Explained -> {
                val next = session.hinted(hint.deduction.cells, hint.deduction.mark)
                committed = next
                _state.value = _state.value.copy(
                    session = next,
                    hint = hint,
                    seal = _state.value.seal.broken(SealBreak.HINT),
                )
                if (next.isSolved) beginReveal()
            }

            // Pointing at a contradiction is the board telling the player
            // something is wrong, not doing the work for them -- but the
            // help was still asked for, so it is still priced.
            else -> _state.value = _state.value.copy(
                hint = session.nextHint(),
                seal = _state.value.seal.broken(SealBreak.HINT),
            )
        }
    }

    fun dismissHint() {
        _state.value = _state.value.copy(hint = null)
    }

    /**
     * Walks the reveal through its beats.
     *
     * Driven here rather than by the composable so the sequence survives a
     * recomposition and cannot be restarted by one. The screen renders
     * whichever beat it is handed and animates *within* it; it never decides
     * what comes next.
     */
    private fun beginReveal() {
        if (revealJob != null) return
        revealJob = viewModelScope.launch {
            _state.value = _state.value.copy(phase = DigPhase.REVEALING, reveal = RevealBeat.SETTLE)
            delay(SETTLE_MS)
            _state.value = _state.value.copy(reveal = RevealBeat.RESOLVE)
            delay(RESOLVE_MS)
            _state.value = _state.value.copy(reveal = RevealBeat.HOLD)
            delay(HOLD_MS)
            _state.value = _state.value.copy(reveal = RevealBeat.NAME)
        }
    }

    companion object {
        private const val BLUNDER_FLASH_MS = 900L

        // The beats of the reveal. Tuned as a sequence, so they live
        // together: shortening the hold to "tighten it up" is exactly the
        // change that guts the moment, and it should be obvious here that
        // the hold is the longest one on purpose.
        private const val SETTLE_MS = 420L
        private const val RESOLVE_MS = 560L
        private const val HOLD_MS = 900L

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { DailyDigViewModel(container.content, container.saves) }
        }
    }
}
