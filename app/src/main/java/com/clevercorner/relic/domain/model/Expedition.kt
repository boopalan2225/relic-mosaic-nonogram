package com.clevercorner.relic.domain.model

import androidx.compose.runtime.Immutable
import com.clevercorner.relic.domain.art.ASPECT_TOLERANCE
import com.clevercorner.relic.domain.art.MapGrid
import com.clevercorner.relic.domain.art.PlotCoord
import com.clevercorner.relic.domain.art.SourceSize
import com.clevercorner.relic.domain.art.aspectDeviation

/**
 * A shelf in the Museum, exactly as the manifest describes it.
 *
 * Deliberately *data*, not an enum: a new category is a content change, so the
 * app must be able to meet one it has never heard of. Name, description and
 * badge all travel in the manifest; nothing here needs editing when a shelf is
 * added. (The trade-off is that they are not translated -- the manifest is
 * one language, same as the expedition titles and notes beside them.)
 *
 * [glyph] is a *key*, not a drawing: the domain stays free of UI, and the UI
 * falls back to a default badge for a key it does not recognise.
 */
@Immutable
data class ArtCategory(
    val id: String,
    val title: String,
    val description: String,
    val glyph: String,
)

/**
 * One artwork as shipped: a native-resolution image plus a list thumbnail.
 *
 * [size] is the *source* size and is the basis of every geometry calculation,
 * so it must describe the real file. The asset pipeline writes both this and
 * the files; see `tools/export-art.sh`.
 */
data class ArtAsset(
    val id: String,
    val path: String,
    val thumbnailPath: String,
    val size: SourceSize,
)

/**
 * One artwork = one expedition = one independently solvable map of plots.
 *
 * The invariants are checked at construction rather than trusted, because a
 * bad manifest otherwise surfaces as a subtly misaligned picture several
 * screens later, which is a miserable thing to debug.
 */
@Immutable
data class Expedition(
    val id: String,
    val version: Int,
    val title: String,
    val category: ArtCategory,
    val art: ArtAsset,
    val grid: MapGrid,
    val starterPlot: PlotCoord,
    /** Puzzle ids indexed by [MapGrid.indexOf]. One per plot, no exceptions. */
    val puzzleIds: List<String>,
    val note: String,
    /** One short true fact about the artwork. Fills the exhibit page, so never blank. */
    val lore: String,
) {
    init {
        require(puzzleIds.isEmpty() || puzzleIds.size == grid.plotCount) {
            "Expedition '$id' has ${puzzleIds.size} puzzles for ${grid.plotCount} plots"
        }
        require(puzzleIds.toSet().size == puzzleIds.size) {
            "Expedition '$id' reuses a puzzle id across plots"
        }
        require(starterPlot in grid) {
            "Expedition '$id' starter plot $starterPlot is off the map"
        }
        val deviation = grid.aspectDeviation(art.size)
        require(deviation <= ASPECT_TOLERANCE) {
            "Expedition '$id': artwork ${art.size.width}x${art.size.height} does not match a " +
                "${grid.columns}x${grid.rows} map (off by ${"%.2f".format(deviation * 100)}%). " +
                "Patches would not be square. Fix the grid or approve a new crop — never both silently."
        }
    }

    val plotCount: Int get() = grid.plotCount

    /**
     * Whether this expedition's puzzles are actually installed.
     *
     * An expedition may be *announced* in the manifest with its artwork and
     * map shape but no puzzle bank yet — that is how the catalogue shows the
     * full six while M3 is still generating the other four. The empty case is
     * allowed deliberately; a *partial* bank is still rejected above, because
     * that is a broken manifest rather than an unfinished one.
     */
    val isPlayable: Boolean get() = puzzleIds.isNotEmpty()

    fun puzzleIdAt(plot: PlotCoord): String {
        check(isPlayable) { "Expedition '$id' has no puzzles installed yet" }
        return puzzleIds[grid.indexOf(plot)]
    }
}

/** A category and the expeditions inside it, in presentation order. */
data class CategoryGroup(
    val category: ArtCategory,
    val expeditions: List<Expedition>,
)
