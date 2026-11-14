package com.clevercorner.relic.ui.puzzle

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
import com.clevercorner.relic.domain.puzzle.CellMark
import com.clevercorner.relic.domain.puzzle.HintResult
import com.clevercorner.relic.domain.puzzle.MarkChange
import com.clevercorner.relic.domain.puzzle.PuzzleMarks
import com.clevercorner.relic.domain.puzzle.PuzzleSession
import com.clevercorner.relic.domain.puzzle.nextHint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Which mark a touch lays down. */
enum class PaintMode { FILL, CROSS }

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

data class PuzzleUiState(
    val phase: PuzzlePhase = PuzzlePhase.LOADING,
    val expedition: Expedition? = null,
    val plot: PlotCoord? = null,
    val session: PuzzleSession? = null,
    val artwork: ImageBitmap? = null,
    val paintMode: PaintMode = PaintMode.FILL,
    /**
     * The cell the player last touched, for the board's crosshair.
     *
     * "Where you are", not "what you just painted" -- it follows the finger
     * across cells a stroke leaves unchanged, and it outlives the stroke so
     * the row stays sighted while you look up at the clue.
     */
    val focusedCell: CellCoord? = null,
    /** The last hint asked for, kept on screen until dismissed or superseded. */
    val hint: HintResult? = null,
    /** Accessibility setting, mirrored from the save so drawing can read it. */
    val solidFillMode: Boolean = false,
    val error: String? = null,
) {
    val canUndo: Boolean get() = phase == PuzzlePhase.SOLVING && session?.canUndo == true
    val isComplete: Boolean get() = phase == PuzzlePhase.RESTORED

    /** Cells the current hint is pointing at, for the board to highlight. */
    val hintCells: List<CellCoord>
        get() = when (val hint = hint) {
            is HintResult.Explained -> hint.deduction.cells
            is HintResult.Contradiction -> listOf(hint.cell)
            else -> emptyList()
        }

    /**
     * Hints left on this puzzle.
     *
     * [HINT_BUDGET] is a fixed stock, not a designed economy -- section 9
     * leaves hint allowance explicitly open as a product decision. This is
     * enough to make the control in the UI mean something until that
     * decision is made.
     */
    val hintsRemaining: Int
        get() = (HINT_BUDGET - (session?.hintsUsed ?: 0)).coerceAtLeast(0)
}

/** See [PuzzleUiState.hintsRemaining]. */
private const val HINT_BUDGET = 3

/**
 * Drives one puzzle.
 *
 * Strokes are accumulated and committed as a unit, so dragging across twelve
 * cells costs one undo rather than twelve. The committed session is the only
 * thing ever saved; the in-flight stroke is display state.
 */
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

    init {
        viewModelScope.launch { load() }
        // Collected rather than read once: toggling solid-fill in settings
        // must change the board the player is looking at, not the next one.
        viewModelScope.launch {
            saves.solidFillMode.collect { enabled ->
                _state.value = _state.value.copy(solidFillMode = enabled)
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
        )
        committed = session

        _state.value = PuzzleUiState(
            phase = PuzzlePhase.SOLVING,
            expedition = expedition,
            plot = plot,
            session = session,
        )

        val image = runCatching { artworkCache.fullArtwork(expedition.art) }.getOrNull()
        _state.value = _state.value.copy(artwork = image)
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
        if (_state.value.phase != PuzzlePhase.SOLVING) return

        val wanted = when (_state.value.paintMode) {
            PaintMode.FILL -> CellMark.FILLED
            PaintMode.CROSS -> CellMark.CROSSED
        }
        // Touching a cell that already holds the wanted mark clears it, so one
        // gesture both paints and erases.
        val target = if (session.marks[cell] == wanted) CellMark.UNKNOWN else wanted

        strokeTarget = target
        strokeChanges = mutableListOf()
        extendStroke(cell)
    }

    fun extendStroke(cell: CellCoord) {
        val session = committed ?: return
        val target = strokeTarget ?: return

        // Before the no-op guards below, deliberately: dragging across a cell
        // that already holds the target mark still moves the crosshair.
        if (_state.value.focusedCell != cell) {
            _state.value = _state.value.copy(focusedCell = cell)
        }

        if (strokeChanges.any { it.cell == cell }) return

        val from = session.marks.with(strokeChanges)[cell]
        if (from == target) return

        strokeChanges.add(MarkChange(cell, from, target))
        _state.value = _state.value.copy(session = session.applying(strokeChanges))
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
        if (changes.isEmpty()) return

        val next = base.applying(changes)
        committed = next
        // The player moved, so the previous hint is about a board that no
        // longer exists.
        _state.value = _state.value.copy(session = next, hint = null)

        if (next.isSolved) completePlot(next) else persist(next)
    }

    fun undo() {
        val base = committed ?: return
        if (_state.value.phase != PuzzlePhase.SOLVING) return
        val next = base.undone()
        committed = next
        _state.value = _state.value.copy(session = next, hint = null)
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
        if (_state.value.phase != PuzzlePhase.SOLVING) return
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
            saves.completePlot(
                expeditionId = expedition.id,
                plotIndex = expedition.grid.indexOf(plot),
                puzzleId = session.puzzleId,
            )
            _state.value = _state.value.copy(phase = PuzzlePhase.RESTORED)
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
