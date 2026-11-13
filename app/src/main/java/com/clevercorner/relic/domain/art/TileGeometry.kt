package com.clevercorner.relic.domain.art

/**
 * Tile geometry — the single implementation of the splitting contract in
 * section 5 of the master guide.
 *
 * The rule that governs this whole file: **split coordinates, not paintings.**
 * There is exactly one image per expedition. A "plot" and a "cell" are regions
 * of that one image, expressed as normalised UV in `0f..1f`. Nothing here ever
 * crops, copies or rounds pixels, because every rounding decision made
 * independently is a seam waiting to appear on the map.
 *
 * Deliberately free of Android imports. The map screen, the puzzle board and
 * the offline content tooling all call into here, so if this is right, they
 * agree by construction rather than by coincidence.
 */

/** A plot's position on an expedition map. Zero-based, column-major naming. */
data class PlotCoord(val column: Int, val row: Int)

/** A cell's position inside one puzzle board. Zero-based. */
data class CellCoord(val x: Int, val y: Int)

/**
 * Normalised region of an artwork. `0f,0f` is top-left, `1f,1f` bottom-right.
 *
 * Resolution-independent on purpose: swapping a 1254px master for a 2508px one
 * must not touch a single coordinate.
 */
data class UvRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

/**
 * The plot grid of one expedition, in **columns × rows**.
 *
 * Every total, bound and neighbour lookup in the app derives from this. Nothing
 * may assume 36 plots, a square map, or any other shape: the six shipped
 * expeditions are 6×6, 6×6, 5×6, 4×6, 5×5 and 6×5.
 */
data class MapGrid(val columns: Int, val rows: Int) {

    init {
        require(columns > 0 && rows > 0) { "Map grid must be positive, got ${columns}x$rows" }
    }

    val plotCount: Int get() = columns * rows

    operator fun contains(plot: PlotCoord): Boolean =
        plot.column in 0 until columns && plot.row in 0 until rows

    /**
     * Orthogonally adjacent, in-bounds plots. This is what the baseline
     * progression unlocks, and it is computed rather than authored so the last
     * row and column cannot be forgotten.
     */
    fun neighboursOf(plot: PlotCoord): List<PlotCoord> {
        require(plot in this) { "$plot is outside a ${columns}x$rows map" }
        return ORTHOGONAL
            .map { (dx, dy) -> PlotCoord(plot.column + dx, plot.row + dy) }
            .filter { it in this }
    }

    /** Stable storage index. Row-major; changing this invalidates saves. */
    fun indexOf(plot: PlotCoord): Int {
        require(plot in this) { "$plot is outside a ${columns}x$rows map" }
        return plot.row * columns + plot.column
    }

    fun plotAt(index: Int): PlotCoord {
        require(index in 0 until plotCount) { "Plot index $index outside 0..<$plotCount" }
        return PlotCoord(column = index % columns, row = index / columns)
    }

    /** All plots, row-major. */
    fun allPlots(): List<PlotCoord> = (0 until plotCount).map(::plotAt)

    private companion object {
        val ORTHOGONAL = listOf(0 to -1, -1 to 0, 1 to 0, 0 to 1)
    }
}

/**
 * The region of the artwork belonging to one plot.
 *
 * `(c/C, r/R)` to `((c+1)/C, (r+1)/R)`, straight from the spec. Both edges are
 * derived from the same division, so plot `c` and plot `c+1` share an exactly
 * equal boundary value and cannot overlap or leave a gap.
 */
fun MapGrid.plotUv(plot: PlotCoord): UvRect {
    require(plot in this) { "$plot is outside a ${columns}x$rows map" }
    return UvRect(
        left = plot.column.toFloat() / columns,
        top = plot.row.toFloat() / rows,
        right = (plot.column + 1).toFloat() / columns,
        bottom = (plot.row + 1).toFloat() / rows,
    )
}

/**
 * The region of the artwork behind one puzzle cell, for an `N x N` board.
 *
 * Origin `u = (c + i/N)/C`, `v = (r + j/N)/R`; extent `1/(C*N)` by `1/(R*N)`.
 *
 * Note this is computed from the map grid directly, *not* by subdividing the
 * result of [plotUv]. Same answer mathematically, but one less place for
 * accumulated float error to creep in.
 */
fun MapGrid.cellUv(plot: PlotCoord, cell: CellCoord, boardSize: Int): UvRect {
    require(plot in this) { "$plot is outside a ${columns}x$rows map" }
    require(boardSize > 0) { "Board size must be positive, got $boardSize" }
    require(cell.x in 0 until boardSize && cell.y in 0 until boardSize) {
        "$cell is outside a ${boardSize}x$boardSize board"
    }
    val left = (plot.column + cell.x.toFloat() / boardSize) / columns
    val top = (plot.row + cell.y.toFloat() / boardSize) / rows
    return UvRect(
        left = left,
        top = top,
        right = left + 1f / (columns * boardSize),
        bottom = top + 1f / (rows * boardSize),
    )
}

/** Pixel dimensions of an artwork master or delivery asset. */
data class SourceSize(val width: Int, val height: Int) {
    init {
        require(width > 0 && height > 0) { "Source size must be positive, got ${width}x$height" }
    }

    val aspect: Float get() = width.toFloat() / height
}

/**
 * How far an artwork's aspect ratio strays from its map's aspect ratio, as a
 * fraction (`0f` is exact).
 *
 * The spec requires `W/H = C/R` so that every patch is square. All six shipped
 * artworks currently pass exactly. A non-zero value here means patches would be
 * rectangular and the artwork would have to be cropped or distorted to fit —
 * which needs a human looking at it, never a silent fix.
 */
fun MapGrid.aspectDeviation(source: SourceSize): Float {
    val mapAspect = columns.toFloat() / rows
    return kotlin.math.abs(source.aspect / mapAspect - 1f)
}

/**
 * Side length of one square patch, in source pixels.
 *
 * Fractional results are expected and fine — `bowl_stags` is 1254px across a
 * 5-column map, giving 250.8. The renderer samples continuously, so this is
 * never rounded into a crop. It is, however, exactly the number the sharpness
 * gate in section 6 cares about.
 */
fun MapGrid.patchSidePx(source: SourceSize): Float = source.width.toFloat() / columns

/** Side length of one puzzle cell's image window, in source pixels. */
fun MapGrid.cellSidePx(source: SourceSize, boardSize: Int): Float =
    patchSidePx(source) / boardSize

/** Largest aspect mismatch we accept without a human approving the composition. */
const val ASPECT_TOLERANCE = 0.005f
