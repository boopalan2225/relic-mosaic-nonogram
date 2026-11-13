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
import com.clevercorner.relic.domain.puzzle.MarkChange
import com.clevercorner.relic.domain.puzzle.PuzzleMarks
import com.clevercorner.relic.domain.puzzle.PuzzleSession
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
    val error: String? = null,
) {
    val canUndo: Boolean get() = phase == PuzzlePhase.SOLVING && session?.canUndo == true
    val isComplete: Boolean get() = phase == PuzzlePhase.RESTORED
}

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
    }

    private suspend fun load() {
        val expedition = runCatching { content.catalog().expedition(expeditionId) }
            .getOrElse { return fail(it.message) }

        if (plotIndex !in 0 until expedition.plotCount) {
            return fail("Plot $plotIndex is not on this map")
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
        _state.value = _state.value.copy(session = next)

        if (next.isSolved) completePlot(next) else persist(next)
    }

    fun undo() {
        val base = committed ?: return
        if (_state.value.phase != PuzzlePhase.SOLVING) return
        val next = base.undone()
        committed = next
        _state.value = _state.value.copy(session = next)
        persist(next)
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
