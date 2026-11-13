package com.clevercorner.relic.ui.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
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
    selectedPlot: PlotCoord?,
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
            val placement = fitArtwork(expedition.art.size, size)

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
                clipRect(
                    left = placement.bounds.left,
                    top = placement.bounds.top,
                    right = placement.bounds.right,
                    bottom = placement.bounds.bottom,
                ) {
                    drawArtwork(artwork, placement)
                }
            }

            drawPlotCovers(expedition, progress, placement, colors)
            drawPlotEdges(expedition.grid, placement, colors)
            selectedPlot?.let { drawSelection(expedition.grid, it, placement, colors) }
        }
    }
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

        // Distinct shapes, not just shades. Section 7 forbids relying on
        // colour alone, and "which of these squares can I actually dig" is the
        // one question the map has to answer at a glance.
        when (state) {
            PlotState.IN_PROGRESS -> drawStartedMark(rect, colors)
            PlotState.AVAILABLE -> drawAvailableMark(rect, colors)
            else -> Unit
        }
    }
}

/** A ring: this plot is started but unfinished. */
private fun DrawScope.drawStartedMark(rect: Rect, colors: RelicColors) {
    val radius = rect.minDimension * 0.15f
    drawCircle(
        color = colors.gold,
        radius = radius,
        center = rect.center,
        style = Stroke(width = radius * 0.40f),
    )
}

/** A solid dot: this plot is ready to dig. */
private fun DrawScope.drawAvailableMark(rect: Rect, colors: RelicColors) {
    drawCircle(
        color = colors.gold,
        radius = rect.minDimension * 0.09f,
        center = rect.center,
    )
}

/** Hairlines between plots, so the map reads as a grid of digs. */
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

    drawRect(
        color = colors.gridLineMajor,
        topLeft = bounds.topLeft,
        size = bounds.size,
        style = Stroke(width = stroke * 1.5f),
    )
}

/** Outlines the plot the player is about to dig. */
private fun DrawScope.drawSelection(
    grid: MapGrid,
    plot: PlotCoord,
    placement: ArtPlacement,
    colors: RelicColors,
) {
    val rect = placement.uvToRect(grid.plotUv(plot))
    val stroke = 3.dp.toPx()
    drawRoundRect(
        color = colors.plotHighlight,
        topLeft = rect.topLeft,
        size = rect.size,
        cornerRadius = CornerRadius(stroke),
        style = Stroke(width = stroke),
    )
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.18f),
        topLeft = rect.topLeft,
        size = rect.size,
        cornerRadius = CornerRadius(stroke),
        style = Stroke(width = stroke * 0.4f),
    )
}
