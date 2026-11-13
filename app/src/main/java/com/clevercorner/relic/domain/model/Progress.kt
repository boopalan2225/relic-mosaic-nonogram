package com.clevercorner.relic.domain.model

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
 * Baseline progression from section 3: the curated starter plot is open from
 * the beginning, and restoring a plot opens its orthogonal neighbours.
 *
 * Derived, never stored. Storing unlock state would mean a content update that
 * moves a starter plot leaves old saves stranded in an impossible position;
 * recomputing from the restored set cannot do that. It also means the last row
 * and column need no special handling — [MapGrid.neighboursOf] already clamps.
 */
fun Expedition.plotState(progress: ExpeditionProgress, plot: PlotCoord): PlotState {
    val index = grid.indexOf(plot)
    return when {
        index in progress.restoredPlotIndices -> PlotState.RESTORED
        !isReachable(progress, plot) -> PlotState.LOCKED
        index in progress.startedPlotIndices -> PlotState.IN_PROGRESS
        else -> PlotState.AVAILABLE
    }
}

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
