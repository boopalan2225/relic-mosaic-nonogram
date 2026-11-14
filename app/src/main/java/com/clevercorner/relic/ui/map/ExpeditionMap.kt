package com.clevercorner.relic.ui.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.clevercorner.relic.domain.art.MapGrid
import com.clevercorner.relic.domain.art.PlotCoord
import com.clevercorner.relic.domain.art.plotUv
import com.clevercorner.relic.domain.model.Expedition
import com.clevercorner.relic.domain.model.ExpeditionProgress
import com.clevercorner.relic.domain.model.PlotState
import com.clevercorner.relic.domain.model.plotState
import com.clevercorner.relic.ui.art.ArtPlacement
import com.clevercorner.relic.ui.art.drawArtwork
import com.clevercorner.relic.ui.art.fitArtwork
import com.clevercorner.relic.ui.common.drawCheckGlyph
import com.clevercorner.relic.ui.common.drawLockGlyph
import com.clevercorner.relic.ui.theme.RelicColors
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The excavation map: one artwork, with the unrestored plots still buried.
 *
 * The drawing order is the whole trick, and it comes straight from section 5:
 * **draw the image once, then cover what has not been restored.** Not "draw 36
 * tiles, some of them pictures". One continuous image means restored
 * neighbours cannot fail to line up, because there is nothing to line up — it
 * is the same draw call seen through different holes.
 *
 * Grid lines, locks and highlights are overlays painted on top. Nothing is ever
 * baked into the artwork.
 */
@Composable
fun ExpeditionMap(
    expedition: Expedition,
    progress: ExpeditionProgress,
    artwork: ImageBitmap?,
    onPlotTap: (PlotCoord) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RelicTheme.colors

    Box(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(expedition.id) {
                    detectTapGestures { point ->
                        val placement = fitArtwork(expedition.art.size, size.toSize())
                        placement.plotAt(point, expedition.grid)?.let(onPlotTap)
                    }
                }
        ) {
            drawExcavation(expedition, progress, artwork, colors, drawNodes = true)
        }
    }
}

/**
 * A non-interactive, nodeless rendering of the same excavation -- the exact
 * artwork-plus-covers picture [ExpeditionMap] draws, without the tap target,
 * the connecting-line overlay or the selection ring.
 *
 * Built for Home's hero card, which wants to show the player's *real*
 * progress rather than a decorative stand-in. Deliberately reuses
 * [drawPlotCovers] rather than a second implementation of "which plots are
 * covered" -- and it works correctly against a cheap thumbnail bitmap, not
 * just the full-resolution artwork, because every measurement here is in
 * normalised UV space. A 200px thumbnail and a 1254px original produce the
 * same picture, just at different output sizes.
 */
@Composable
fun ExpeditionMapPreview(
    expedition: Expedition,
    progress: ExpeditionProgress,
    artwork: ImageBitmap?,
    modifier: Modifier = Modifier,
) {
    val colors = RelicTheme.colors

    Canvas(modifier = modifier) {
        drawExcavation(expedition, progress, artwork, colors, drawNodes = false)
    }
}

/** Corner rounding of the excavation panel, matching the concept's matted slab. */
private val PanelCorner = 14.dp

/**
 * The whole excavation picture, in the one order it is allowed to happen:
 * artwork, then covers, then edges, then (optionally) nodes -- all inside a
 * single rounded clip, with the panel rim stroked on top.
 *
 * Both [ExpeditionMap] and [ExpeditionMapPreview] call this. They used to
 * carry their own copies of the artwork-and-covers block, which is precisely
 * the kind of duplication that lets a map and its own thumbnail drift into
 * disagreeing about what the player has dug.
 *
 * The clip is a rounded *path*, not a rect, because rounding only the border
 * stroke would leave the corner plots' square covers poking out past it.
 */
private fun DrawScope.drawExcavation(
    expedition: Expedition,
    progress: ExpeditionProgress,
    artwork: ImageBitmap?,
    colors: RelicColors,
    drawNodes: Boolean,
) {
    val placement = fitArtwork(expedition.art.size, size)
    val panel = Path().apply {
        addRoundRect(RoundRect(placement.bounds, CornerRadius(PanelCorner.toPx())))
    }

    clipPath(panel) {
        if (artwork == null) {
            // Still decoding. Draw the ground, not a spinner on top of a
            // blank rectangle -- the map should feel like it is already
            // there and merely dusty.
            drawRect(
                color = colors.plotCover,
                topLeft = placement.origin,
                size = Size(placement.width, placement.height),
            )
        } else {
            drawArtwork(artwork, placement)
        }

        drawPlotCovers(expedition, progress, placement, colors)
        drawPlotEdges(expedition.grid, placement, colors)
        if (drawNodes) drawPlotNodes(expedition, progress, placement, colors)
    }

    drawPath(panel, colors.gridLineMajor, style = Stroke(width = 1.5.dp.toPx()))
}

/**
 * Covers every plot that is not restored.
 *
 * Covers come from [ArtPlacement.uvToRect], the same function that positions
 * the picture, so a cover sits exactly on its patch at any screen size. Edges
 * are overlapped by half a pixel: adjacent float rectangles that merely touch
 * can leave a visible hairline of artwork between them after rasterisation.
 */
private fun DrawScope.drawPlotCovers(
    expedition: Expedition,
    progress: ExpeditionProgress,
    placement: ArtPlacement,
    colors: RelicColors,
) {
    val bleed = 0.5f

    for (plot in expedition.grid.allPlots()) {
        val state = expedition.plotState(progress, plot)
        if (state == PlotState.RESTORED) continue

        val rect = placement.uvToRect(expedition.grid.plotUv(plot)).inflate(bleed)
        val cover = when (state) {
            PlotState.LOCKED -> colors.plotCoverLocked
            else -> colors.plotCover
        }
        drawRect(color = cover, topLeft = rect.topLeft, size = rect.size)
    }
}

/**
 * The node-and-path overlay: a small state glyph at every plot's center, with
 * thin connecting lines between orthogonal neighbours.
 *
 * This is the concept's level-select look -- checkmarks, locks, and a path
 * threading between them -- layered on top of the cover/reveal mechanic
 * rather than replacing it. The covers still decide what the player can see
 * of the artwork; the nodes only decide what they see of their *progress*.
 */
private fun DrawScope.drawPlotNodes(
    expedition: Expedition,
    progress: ExpeditionProgress,
    placement: ArtPlacement,
    colors: RelicColors,
) {
    val grid = expedition.grid
    val centerOf = { plot: PlotCoord -> placement.uvToRect(grid.plotUv(plot)).center }
    val sampleRect = placement.uvToRect(grid.plotUv(PlotCoord(0, 0)))
    val nodeRadius = sampleRect.minDimension * 0.22f
    val lineStroke = 3.dp.toPx()

    // Pale rails, not dark hairlines. In the concept the path between plots
    // reads as a cord laid *over* the dig, so it has to be lighter than both
    // the buried ground and the mosaic it crosses -- a dark line simply
    // disappeared into the artwork wherever a plot had been restored.
    val rail = colors.surface.copy(alpha = 0.75f)

    for (row in 0 until grid.rows) {
        for (column in 0 until grid.columns) {
            val plot = PlotCoord(column, row)
            val center = centerOf(plot)
            val right = PlotCoord(column + 1, row)
            val down = PlotCoord(column, row + 1)
            if (column + 1 < grid.columns) {
                drawLine(rail, center, centerOf(right), lineStroke)
            }
            if (row + 1 < grid.rows) {
                drawLine(rail, center, centerOf(down), lineStroke)
            }
        }
    }

    for (plot in grid.allPlots()) {
        val center = centerOf(plot)
        when (expedition.plotState(progress, plot)) {
            PlotState.RESTORED -> {
                // Teal rather than gold: the app's one "done, positive" hue
                // everywhere else (the dig button, every progress bar), so a
                // finished plot reads the same way a finished expedition does.
                drawCircle(colors.surface, nodeRadius, center)
                drawCircle(colors.action, nodeRadius, center, style = Stroke(width = nodeRadius * 0.22f))
                drawCheckGlyph(center, nodeRadius, colors.action)
            }
            PlotState.LOCKED -> {
                // A pale disc with a dark lock, per the concept -- the same
                // cream as the rails, so the locked board reads as one
                // connected run of stations rather than as dark holes.
                drawCircle(colors.surface, nodeRadius, center)
                drawLockGlyph(center, nodeRadius, colors.textSecondary)
            }
            PlotState.AVAILABLE, PlotState.IN_PROGRESS -> {
                // The one open dig. A soft halo first so it carries at a
                // glance across a board of near-identical pale discs, then
                // the gold disc, then a pale pip to echo the lock bodies it
                // is sitting among.
                drawCircle(colors.gold.copy(alpha = 0.28f), nodeRadius * 1.6f, center)
                drawCircle(colors.gold, nodeRadius, center)
                drawCircle(colors.surface, nodeRadius * 0.34f, center)
            }
        }
    }
}

/** Hairlines between plots, so the map reads as a grid of digs. The panel's
 *  own rim is drawn by [drawExcavation], which owns the rounded outline. */
private fun DrawScope.drawPlotEdges(
    grid: MapGrid,
    placement: ArtPlacement,
    colors: RelicColors,
) {
    val bounds = placement.bounds
    val stroke = 1.dp.toPx()

    for (column in 1 until grid.columns) {
        val x = bounds.left + bounds.width * column / grid.columns
        drawLine(
            color = colors.gridLine,
            start = Offset(x, bounds.top),
            end = Offset(x, bounds.bottom),
            strokeWidth = stroke,
        )
    }
    for (row in 1 until grid.rows) {
        val y = bounds.top + bounds.height * row / grid.rows
        drawLine(
            color = colors.gridLine,
            start = Offset(bounds.left, y),
            end = Offset(bounds.right, y),
            strokeWidth = stroke,
        )
    }
}
