package com.clevercorner.relic.ui.map

import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.clevercorner.relic.domain.art.PlotCoord
import com.clevercorner.relic.domain.art.plotUv
import com.clevercorner.relic.domain.model.Expedition
import com.clevercorner.relic.domain.model.ExpeditionProgress
import com.clevercorner.relic.domain.model.PlotState
import com.clevercorner.relic.domain.model.plotState
import com.clevercorner.relic.ui.art.ArtPlacement
import com.clevercorner.relic.ui.art.drawArtwork
import com.clevercorner.relic.ui.common.rememberAmbientPulse
import com.clevercorner.relic.ui.theme.RelicColors
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The excavation: one artwork, with everything unfinished still buried.
 *
 * The drawing order is the whole trick, and it comes straight from section 5:
 * **draw the image once, then cover what has not been restored.** Not "draw 36
 * tiles, some of them pictures". One continuous image means restored
 * neighbours cannot fail to line up, because there is nothing to line up -- it
 * is the same draw call seen through different holes.
 *
 * A plot reveals its patch **only when its puzzle is finished**. The one
 * exception is the open plot, which wears a dimmed *peek* of its own patch
 * under the lamp -- see [drawOpenDig]. Everything else is buried.
 *
 * The covers, the seals, the connectors and the frame are painted art
 * (`tools/export-map-assets.sh`); this file owns the mapping from `PlotState`
 * to which of them goes where, and nothing else. The frame's own logic is in
 * `StoneFrame`, the marks in `PlotMarks`.
 *
 * Nothing here knows how big the grid is. Every gap, radius and seal is a
 * fraction of the measured tile and the frame rebuilds its edges for the
 * space it is given, because expeditions ship as 6x6, 5x6, 4x6, 5x5 and 6x5
 * and whatever the next pack brings.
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
    val dark = RelicTheme.isDark
    val lampPhase = rememberLampPhase()
    val mapArt = rememberMapArt()
    Box(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(expedition.id) {
                    detectTapGestures { point ->
                        val placement = digPlacement(
                            source = expedition.art.size,
                            area = size.toSize(),
                            kerb = digKerbWidth(size.toSize()),
                        )
                        placement.plotAt(point, expedition.grid)?.let(onPlotTap)
                    }
                }
                // The stone ring is static geometry: four fixed corners and
                // a deterministic walk of pool blocks, which depend on the
                // canvas size and nothing else. It used to be rebuilt and
                // re-rasterised -- about forty-five bicubic-sampled slices
                // off a 1060x1085 master, plus four rotations -- on every
                // frame of the lamp's breathing.
                //
                // `drawWithCache` runs the build once per size and keeps
                // the result as a layer. The lamp redraws the dig; the wall
                // around it is simply blitted.
                .drawWithCache {
                    val kerb = digKerbWidth(this.size)
                    val placement = digPlacement(expedition.art.size, this.size, kerb)
                    val outer = placement.bounds.inflate(kerb)
                    onDrawWithContent {
                        drawContent()
                        drawStoneFrame(frame = mapArt.frame, outer = outer, thickness = kerb)
                    }
                }
        ) {
            // `lampPhase.value` is unwrapped *here*, inside the draw lambda.
            // Unwrapping it in the composable body above would make every
            // frame of the lamp's breathing a recomposition of this whole
            // screen instead of a redraw of this one Canvas.
            drawExcavation(
                expedition, progress, artwork, mapArt, colors, dark, lampPhase.value
            )
        }
    }
}

/**
 * The lamp over the open dig, breathing.
 *
 * Exactly one thing on this slab is allowed to move, and it is the one plot
 * the player may touch -- the same rule Home's CTA follows. Thirty-five
 * tiles hold still; the invitation does not.
 *
 * Gated on the system-wide "remove animations" switch, as WCAG 2.2 SC 2.2.2
 * requires of anything that starts by itself and never ends.
 *
 * Returns a [State], not a `Float`, and the value is unwrapped inside the
 * `Canvas` lambda rather than here. See [rememberAmbientPulse] for why that
 * distinction is the difference between a redraw and a full recomposition
 * of this entire screen, sixty times a second.
 */
@Composable
private fun rememberLampPhase(): State<Float> = rememberAmbientPulse(
    periodMillis = LampPeriodMillis,
    label = "dig-lamp",
    // Bright to dim and back: with linear easing the same lamp as dim to
    // bright, but each burst now starts and ends exactly at [LampRest], so
    // the rest between bursts never jumps.
    from = LampRest,
    to = 0f,
    easing = LinearEasing,
    // The bright end, not the mean: a lamp parked dark reads as broken.
    rest = LampRest,
    // Every lamp frame redraws the whole excavation canvas, so it breathes
    // once per ambient beat. See `rememberAmbientPulse`.
    burstCycles = 1,
)

/**
 * The whole excavation picture, in the one order it is allowed to happen:
 * artwork, then the tiles set over it, then the seams, threads and seals on
 * what has been revealed, then the open plot's lamp, and finally the frame
 * around the lip of it.
 *
 * The clip is a rounded *path*, not a rect, because rounding only the frame
 * would leave the corner tiles poking out behind it.
 */
private fun DrawScope.drawExcavation(
    expedition: Expedition,
    progress: ExpeditionProgress,
    artwork: ImageBitmap?,
    art: MapArt,
    colors: RelicColors,
    dark: Boolean,
    lampPhase: Float,
) {
    // The frame is a wall around the dig, not a border on top of it, so the
    // dig has to give up the room first.
    val kerb = digKerbWidth(size)
    val placement = digPlacement(expedition.art.size, size, kerb)

    val metrics = TileMetrics.of(this, placement, expedition.grid.columns, expedition.grid.rows, kerb)
    val grout = groutColor(colors, dark)
    val slab = Path().apply {
        addRoundRect(RoundRect(placement.bounds, CornerRadius(metrics.slabCorner)))
    }

    clipPath(slab) {
        if (artwork == null) {
            // Still decoding. Draw the ground, not a spinner on top of a
            // blank rectangle -- the map should feel like it is already
            // there and merely dusty.
            drawRect(grout, placement.origin, Size(placement.width, placement.height))
        } else {
            drawArtwork(artwork, placement)
        }

        drawPlots(expedition, progress, placement, metrics, grout, art, colors, artwork, lampPhase)
        drawSeals(expedition, progress, placement, metrics, art)
    }

    // The frame is drawn by the caller's `drawWithCache` layer, not here:
    // it does not change between frames and rebuilding it per frame was the
    // most expensive thing on this screen. See [ExpeditionMap].
}

/**
 * Every plot that is not yet restored, in **one** pass.
 *
 * This replaced three separate full-grid walks -- covers, seams, then open
 * plots -- each of which called `plotState` for every plot. On a 6x6 that
 * was 108 state lookups and three loop setups per frame to paint 36 tiles.
 * The passes were split for drawing *order*, so the order is preserved here
 * by collecting the two overlays rather than by re-walking the grid.
 *
 * Edges are overlapped by half a pixel: adjacent float rectangles that
 * merely touch can leave a visible hairline after rasterisation. Order
 * matters: `uvToRect` -> `inflate(0.5)` -> `deflate(gutter)`.
 */
private fun DrawScope.drawPlots(
    expedition: Expedition,
    progress: ExpeditionProgress,
    placement: ArtPlacement,
    metrics: TileMetrics,
    grout: Color,
    art: MapArt,
    colors: RelicColors,
    artwork: ImageBitmap?,
    lampPhase: Float,
) {
    val seamStroke = 1.dp.toPx()
    // The lamps are deferred to a second pass so that no later neighbour's
    // grout can paint over a halo. Everything else can be drawn in place.
    var open: MutableList<Pair<Rect, Boolean>>? = null

    for (plot in expedition.grid.allPlots()) {
        val state = expedition.plotState(progress, plot)
        val patch = placement.uvToRect(expedition.grid.plotUv(plot))

        if (state == PlotState.RESTORED) {
            // White seams around every revealed patch. Drawn per restored
            // plot rather than as a grid across the whole slab: the buried
            // half already has grout doing this job, and a hairline across
            // a tile would just be a scratch on it.
            drawRect(
                color = Color.White.copy(alpha = SeamAlpha),
                topLeft = patch.topLeft,
                size = patch.size,
                style = Stroke(seamStroke),
            )
            continue
        }

        val bled = patch.inflate(0.5f)
        drawRect(grout, bled.topLeft, bled.size)
        when (state) {
            PlotState.LOCKED -> drawBitmap(art.tile, tileRect(bled, metrics))
            PlotState.AVAILABLE, PlotState.IN_PROGRESS -> {
                val list = open ?: mutableListOf<Pair<Rect, Boolean>>().also { open = it }
                list += tileRect(bled, metrics) to (state == PlotState.IN_PROGRESS)
            }
            else -> Unit
        }
    }

    open?.forEach { (block, started) ->
        drawOpenDig(
            block = block,
            metrics = metrics,
            colors = colors,
            lampPhase = lampPhase,
            started = started,
            artwork = artwork,
            placement = placement,
        )
    }
}

/**
 * The rectangle a tile fills inside its plot: the plot less half a gutter on
 * every side, so two tiles are a whole gutter apart.
 *
 * A *fraction* of the plot, never a plot minus a fixed bevel: a subtraction
 * goes negative the moment the gaps tighten, and a tile inset by a negative
 * number is a tile drawn over its neighbours.
 */
private fun tileRect(patch: Rect, metrics: TileMetrics): Rect = patch.deflate(metrics.gutter / 2f)



/**
 * The seals, and the thread joining each to its restored neighbours.
 *
 * A plot is joined to the one on its right and the one below it, never
 * left or up, so each pair is drawn once. Threads first, then seals, so
 * every seal sits on the end of its threads.
 */
private fun DrawScope.drawSeals(
    expedition: Expedition,
    progress: ExpeditionProgress,
    placement: ArtPlacement,
    metrics: TileMetrics,
    art: MapArt,
) {
    val grid = expedition.grid
    fun restored(column: Int, row: Int) =
        column < grid.columns && row < grid.rows &&
            expedition.plotState(progress, PlotCoord(column, row)) == PlotState.RESTORED

    fun centre(plot: PlotCoord) = badgeCentre(placement.uvToRect(grid.plotUv(plot)), metrics)

    for (plot in grid.allPlots()) {
        if (!restored(plot.column, plot.row)) continue
        val here = centre(plot)
        if (restored(plot.column + 1, plot.row)) {
            drawConnector(art.connector, here, centre(PlotCoord(plot.column + 1, plot.row)), metrics.ring)
        }
        if (restored(plot.column, plot.row + 1)) {
            drawConnector(art.connector, here, centre(PlotCoord(plot.column, plot.row + 1)), metrics.ring)
        }
    }
    for (plot in grid.allPlots()) {
        if (!restored(plot.column, plot.row)) continue
        drawRestoredBadge(art.badge, centre(plot), metrics)
    }
}


private const val SeamAlpha = 0.45f

/** Phase the lamp sits at when motion is off: the bright end, not the mean. */
private const val LampRest = 1f
private const val LampPeriodMillis = 1600