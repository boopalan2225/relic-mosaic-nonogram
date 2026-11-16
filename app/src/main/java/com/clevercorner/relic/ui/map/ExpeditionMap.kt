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
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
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
import com.clevercorner.relic.ui.art.fitArtwork
import com.clevercorner.relic.ui.common.drawCheckGlyph
import com.clevercorner.relic.ui.common.drawLockGlyph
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
 * A plot reveals its patch **only when its puzzle is finished**. Work in
 * progress stays buried and wears the open-dig highlight instead; there is no
 * partial reveal anywhere in this screen.
 *
 * Nothing here knows how big the grid is. Every radius, gutter and glyph is a
 * fraction of the measured tile, because expeditions ship as 6x6, 5x6, 4x6 and
 * whatever the next pack brings.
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
            drawExcavation(expedition, progress, artwork, colors, drawMarks = true)
        }
    }
}

/**
 * A non-interactive, markless rendering of the same excavation -- the exact
 * artwork-plus-covers picture [ExpeditionMap] draws, without the tap target,
 * the locks, the badges or the open-dig ring.
 *
 * Built for Home's hero card, which wants to show the player's *real*
 * progress rather than a decorative stand-in. Deliberately reuses
 * [drawExcavation] rather than a second implementation of "which plots are
 * covered" -- and it works correctly against a cheap thumbnail bitmap, not
 * just the full-resolution artwork, because every measurement here is in
 * normalised UV space.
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
        drawExcavation(expedition, progress, artwork, colors, drawMarks = false)
    }
}

/**
 * The whole excavation picture, in the one order it is allowed to happen:
 * artwork, then the opaque earth field, then the tiles cut into it, then the
 * seams over what has been revealed, then the marks.
 *
 * The clip is a rounded *path*, not a rect, because rounding only the border
 * stroke would leave the corner plots' covers poking out past it.
 */
private fun DrawScope.drawExcavation(
    expedition: Expedition,
    progress: ExpeditionProgress,
    artwork: ImageBitmap?,
    colors: RelicColors,
    drawMarks: Boolean,
) {
    val placement = fitArtwork(expedition.art.size, size)
    val metrics = TileMetrics.of(this, placement, expedition)
    val slab = Path().apply {
        addRoundRect(RoundRect(placement.bounds, CornerRadius(metrics.slabCorner)))
    }

    clipPath(slab) {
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

        drawPlotCovers(expedition, progress, placement, metrics, colors, drawMarks)
        drawRestoredSeams(expedition, progress, placement, colors)
    }

    drawPath(slab, colors.heroFrame.copy(alpha = SlabRimAlpha), style = Stroke(metrics.slabRim))
}

/**
 * Covers every plot that is not restored, as a tile sunk into mortar.
 *
 * Two passes per plot on purpose. The first lays an **opaque, edge-to-edge**
 * patch of the darker locked ground; the second insets a lighter rounded tile
 * inside it. Without the first pass the gutter between tiles would be a
 * window onto the artwork -- a few pixels of the very picture the player is
 * here to uncover, leaked around every single tile.
 *
 * Edges are overlapped by half a pixel: adjacent float rectangles that merely
 * touch can leave a visible hairline after rasterisation.
 */
private fun DrawScope.drawPlotCovers(
    expedition: Expedition,
    progress: ExpeditionProgress,
    placement: ArtPlacement,
    metrics: TileMetrics,
    colors: RelicColors,
    drawMarks: Boolean,
) {
    val mortar = colors.plotCoverLocked
    // Lifted toward the sheet's own parchment rather than left as raw
    // ground: tiles cut from the plain cover colour and set in a cover
    // colour one shade darker read as a slab of mud with grooves in it.
    // The concept's buried plots are pale cut stone sunk into dark earth,
    // which needs the two tones pulled *apart*, not nudged.
    val tile = lerp(colors.plotCover, colors.heroSurfaceHighlight, TileLift)

    for (plot in expedition.grid.allPlots()) {
        val state = expedition.plotState(progress, plot)
        if (state == PlotState.RESTORED) continue

        val patch = placement.uvToRect(expedition.grid.plotUv(plot)).inflate(0.5f)
        drawRect(color = mortar, topLeft = patch.topLeft, size = patch.size)

        val tileRect = patch.deflate(metrics.gutter)
        val corner = CornerRadius(metrics.corner)
        drawRoundRect(
            // One tone for every buried plot. Only ever one of them is open
            // at a time and that one wears a gold rim, so a second, duller
            // shade for "locked" would be a distinction carrying no
            // information at all.
            color = tile,
            topLeft = tileRect.topLeft,
            size = tileRect.size,
            cornerRadius = corner,
        )
        // A hair of shadow along the tile's own edge, so it reads as a cut
        // stone set into the earth rather than a flat swatch.
        drawRoundRect(
            color = mortar.copy(alpha = TileEdgeAlpha),
            topLeft = tileRect.topLeft,
            size = tileRect.size,
            cornerRadius = corner,
            style = Stroke(metrics.hairline),
        )

        if (!drawMarks) continue
        when (state) {
            PlotState.LOCKED -> drawLockGlyph(tileRect.center, metrics.lock, colors.textSecondary)
            PlotState.AVAILABLE -> drawOpenDig(tileRect, corner, metrics, colors, started = false)
            PlotState.IN_PROGRESS -> drawOpenDig(tileRect, corner, metrics, colors, started = true)
            PlotState.RESTORED -> Unit // unreachable: skipped above
        }
    }

    if (!drawMarks) return
    for (plot in expedition.grid.allPlots()) {
        if (expedition.plotState(progress, plot) != PlotState.RESTORED) continue
        drawRestoredBadge(
            center = placement.uvToRect(expedition.grid.plotUv(plot)).center,
            metrics = metrics,
            colors = colors,
        )
    }
}

/**
 * The one open dig: a gold rim with a halo, over a faint gold wash.
 *
 * The halo is what carries it across a board of near-identical tiles at a
 * glance; the rim is what survives when the halo is lost to a bright
 * artwork behind it. [started] adds a single pip marking saved work, which
 * is the only difference a part-finished puzzle is allowed to make here --
 * the patch itself stays buried until the puzzle is actually solved.
 */
private fun DrawScope.drawOpenDig(
    tile: Rect,
    corner: CornerRadius,
    metrics: TileMetrics,
    colors: RelicColors,
    started: Boolean,
) {
    drawRoundRect(
        color = colors.gold.copy(alpha = OpenDigWashAlpha),
        topLeft = tile.topLeft,
        size = tile.size,
        cornerRadius = corner,
    )
    val halo = tile.inflate(metrics.ring)
    drawRoundRect(
        color = colors.gold.copy(alpha = OpenDigHaloAlpha),
        topLeft = halo.topLeft,
        size = halo.size,
        cornerRadius = CornerRadius(corner.x + metrics.ring),
        style = Stroke(metrics.ring * 2f),
    )
    drawRoundRect(
        color = colors.gold,
        topLeft = tile.topLeft,
        size = tile.size,
        cornerRadius = corner,
        style = Stroke(metrics.ring),
    )
    if (started) {
        drawCircle(colors.gold, metrics.pip, tile.center)
    }
}

/**
 * The teal check on a finished plot.
 *
 * [RelicColors.heroCta] and [RelicColors.heroCtaOnColor] rather than the
 * plain action teal and white: that pair is the one in the palette carrying
 * a measured 4.5:1 in *both* themes, and a badge sitting on an arbitrary
 * patch of mosaic has no other guarantee to lean on. The cream ring does the
 * same job for the disc against the artwork.
 */
private fun DrawScope.drawRestoredBadge(
    center: Offset,
    metrics: TileMetrics,
    colors: RelicColors,
) {
    drawCircle(colors.onScenery, metrics.badge * BadgeRingScale, center)
    drawCircle(colors.heroCta, metrics.badge, center)
    drawCheckGlyph(center, metrics.badge * BadgeCheckScale, colors.heroCtaOnColor)
}

/**
 * Cream seams around every revealed patch.
 *
 * Drawn per restored plot rather than as a grid across the whole slab: the
 * buried half already has mortar gutters doing this job, and a hairline
 * across a locked tile would just be a scratch on it.
 */
private fun DrawScope.drawRestoredSeams(
    expedition: Expedition,
    progress: ExpeditionProgress,
    placement: ArtPlacement,
    colors: RelicColors,
) {
    val stroke = 1.dp.toPx()
    for (plot in expedition.grid.allPlots()) {
        if (expedition.plotState(progress, plot) != PlotState.RESTORED) continue
        val patch = placement.uvToRect(expedition.grid.plotUv(plot))
        drawRect(
            color = colors.onScenery.copy(alpha = SeamAlpha),
            topLeft = patch.topLeft,
            size = patch.size,
            style = Stroke(stroke),
        )
    }
}

/**
 * Every measurement on the slab, derived once from the actual tile size.
 *
 * The point of this type is that no drawing function below may invent a dp
 * value of its own: a 4x6 grid has tiles half as wide again as a 6x6's, and
 * a fixed 10dp corner that looks right on one looks like a bevel on the
 * other. Fractions scale; constants do not. The clamps exist so that a very
 * dense future grid still gets a tappable, visible lock rather than lint.
 */
private class TileMetrics(
    val gutter: Float,
    val corner: Float,
    val hairline: Float,
    val lock: Float,
    val badge: Float,
    val ring: Float,
    val pip: Float,
    val slabCorner: Float,
    val slabRim: Float,
) {
    companion object {
        fun of(scope: DrawScope, placement: ArtPlacement, expedition: Expedition): TileMetrics {
            val grid = expedition.grid
            val tile = minOf(
                placement.width / grid.columns,
                placement.height / grid.rows,
            )
            fun dp(value: Float) = with(scope) { value.dp.toPx() }
            return TileMetrics(
                gutter = (tile * 0.055f).coerceIn(dp(1.5f), dp(6f)),
                corner = (tile * 0.16f).coerceIn(dp(4f), dp(14f)),
                hairline = dp(1f),
                lock = (tile * 0.26f).coerceAtLeast(dp(7f)),
                badge = (tile * 0.20f).coerceAtLeast(dp(8f)),
                ring = (tile * 0.045f).coerceIn(dp(2f), dp(4f)),
                pip = (tile * 0.06f).coerceAtLeast(dp(2f)),
                slabCorner = dp(18f),
                slabRim = dp(1.5f),
            )
        }
    }
}

/** How far a buried tile is lifted out of the ground tone toward parchment. */
private const val TileLift = 0.5f

private const val TileEdgeAlpha = 0.55f
private const val SeamAlpha = 0.55f
private const val SlabRimAlpha = 0.45f
private const val OpenDigWashAlpha = 0.16f
private const val OpenDigHaloAlpha = 0.26f

/** The cream ring around a badge, and the check inside it, as badge multiples. */
private const val BadgeRingScale = 1.16f
private const val BadgeCheckScale = 0.92f
