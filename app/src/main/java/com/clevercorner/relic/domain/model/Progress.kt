package com.clevercorner.relic.domain.model

import androidx.compose.runtime.Immutable
import com.clevercorner.relic.domain.art.PlotCoord

/** What the map shows for a plot. Exactly one of these applies at a time. */
enum class PlotState {
    /** Restored. The artwork underneath is uncovered for good. */
    RESTORED,

    /** Reachable now. */
    AVAILABLE,

    /** Started but unfinished — the player has marks saved here. */
    IN_PROGRESS,

    /** Not reachable yet. */
    LOCKED,
}

/**
 * Saved progress for one expedition.
 *
 * Plot indices rather than coordinates, because [com.clevercorner.relic.domain.art.MapGrid.indexOf]
 * is the stable storage form and a map's shape is metadata that could, in
 * principle, be re-authored. Indices survive that; raw coordinates in a save
 * file quietly would not.
 */
@Immutable
data class ExpeditionProgress(
    val expeditionId: String,
    val restoredPlotIndices: Set<Int> = emptySet(),
    val startedPlotIndices: Set<Int> = emptySet(),
    val selectedPlotIndex: Int? = null,
) {
    val restoredCount: Int get() = restoredPlotIndices.size

    val isStarted: Boolean get() = restoredPlotIndices.isNotEmpty() || startedPlotIndices.isNotEmpty()

    fun isComplete(plotCount: Int): Boolean = restoredPlotIndices.size >= plotCount

    fun completionFraction(plotCount: Int): Float =
        if (plotCount == 0) 0f else restoredPlotIndices.size.toFloat() / plotCount
}

/**
 * Linear progression: the curated starter plot is open from the beginning,
 * restoring a plot can open its orthogonal neighbours, but only ever **one**
 * plot is open to dig at a time -- the earliest in reading order among
 * everything currently reachable. Everything else reachable-but-not-yet-its-
 * turn stays locked until it is.
 *
 * This replaced an earlier "every reachable neighbour opens at once" rule,
 * which could leave three or four plots simultaneously diggable. The concept
 * art always shows exactly one open dig, so the rule changed to match it
 * rather than faking a single highlight over what was really a wider choice.
 *
 * Still derived, never stored, for the same reason as before: a content
 * update that moves a starter plot cannot strand an old save in an
 * impossible position if nothing about unlocking is persisted. The last row
 * and column need no special handling here either — [MapGrid.neighboursOf]
 * already clamps.
 */
fun Expedition.plotState(progress: ExpeditionProgress, plot: PlotCoord): PlotState {
    val index = grid.indexOf(plot)
    return when {
        index in progress.restoredPlotIndices -> PlotState.RESTORED
        plot != nextPlot(progress) -> PlotState.LOCKED
        index in progress.startedPlotIndices -> PlotState.IN_PROGRESS
        else -> PlotState.AVAILABLE
    }
}

/**
 * The single plot open for digging right now, or `null` once every plot is
 * restored.
 *
 * Reachable means what it always meant -- the starter plot, or any orthogonal
 * neighbour of a restored plot. Among everything currently reachable and not
 * yet restored, this picks the one earliest in [MapGrid.indexOf] order (top
 * row first, then left to right), so the same saved progress always names
 * the same plot.
 */
private fun Expedition.nextPlot(progress: ExpeditionProgress): PlotCoord? =
    grid.allPlots()
        .filter { grid.indexOf(it) !in progress.restoredPlotIndices }
        .filter { isReachable(progress, it) }
        .minByOrNull { grid.indexOf(it) }

private fun Expedition.isReachable(progress: ExpeditionProgress, plot: PlotCoord): Boolean {
    if (plot == starterPlot) return true
    return grid.neighboursOf(plot).any { grid.indexOf(it) in progress.restoredPlotIndices }
}

/**
 * The plot to drop the player on when they press Continue.
 *
 * Prefers resuming unfinished work, then the nearest available plot in
 * reading order. Returns `null` only when the expedition is finished.
 */
fun Expedition.suggestedNextPlot(progress: ExpeditionProgress): PlotCoord? {
    progress.selectedPlotIndex
        ?.takeIf { it !in progress.restoredPlotIndices && it < grid.plotCount }
        ?.let { return grid.plotAt(it) }

    val plots = grid.allPlots()
    return plots.firstOrNull { plotState(progress, it) == PlotState.IN_PROGRESS }
        ?: plots.firstOrNull { plotState(progress, it) == PlotState.AVAILABLE }
}
