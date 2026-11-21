package com.clevercorner.relic.ui.art

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import com.clevercorner.relic.domain.art.MapGrid
import com.clevercorner.relic.domain.art.PlotCoord
import com.clevercorner.relic.domain.art.SourceSize
import com.clevercorner.relic.domain.art.UvRect
import com.clevercorner.relic.domain.art.plotUv

/**
 * Where one artwork sits on screen, and the only way it is ever drawn.
 *
 * ## Why this type exists
 *
 * The obvious way to draw a plot is `drawImage(srcOffset, srcSize, dstOffset,
 * dstSize)`. That overload takes `IntOffset`/`IntSize`, which rounds the source
 * rectangle to whole pixels. With `bowl_stags` the patch side is 250.8 source
 * pixels, so plot 0 would round to 251 and plot 1 would start at 250 — and the
 * map would show a hairline of duplicated or missing picture along every seam.
 * Section 5 forbids exactly this: *"fractional source pixels are valid; do not
 * round each crop independently."*
 *
 * So instead: the artwork is drawn **once, whole**, through a continuous float
 * transform, and the caller clips to the region it wants. Neighbouring plots
 * are then not "aligned" so much as incapable of misaligning — they are
 * literally the same draw call seen through different clips.
 *
 * [uvToRect] converts any UV region into its on-screen rectangle using that
 * same transform, so covers, grid lines and touch targets land on the same
 * sub-pixel boundaries as the picture itself.
 */
data class ArtPlacement(
    /** Top-left of the full artwork in the current drawing space. */
    val origin: Offset,
    /** Screen pixels per source pixel. Uniform; artwork is never distorted. */
    val scale: Float,
    /** Declared source size. All geometry is expressed against this. */
    val source: SourceSize,
) {
    val width: Float get() = source.width * scale
    val height: Float get() = source.height * scale

    val bounds: Rect get() = Rect(origin, Size(width, height))

    /** Destination rectangle of a normalised artwork region. */
    fun uvToRect(uv: UvRect): Rect = Rect(
        left = origin.x + uv.left * width,
        top = origin.y + uv.top * height,
        right = origin.x + uv.right * width,
        bottom = origin.y + uv.bottom * height,
    )

    /**
     * Which plot a touch landed on, or `null` if it missed the artwork.
     *
     * The inverse of [uvToRect], and it lives here for that reason: a touch
     * target derived from different arithmetic than the thing it is targeting
     * is a bug that only shows up near edges, on one device, sometimes.
     */
    fun plotAt(point: Offset, grid: MapGrid): PlotCoord? {
        val u = (point.x - origin.x) / width
        val v = (point.y - origin.y) / height
        if (u < 0f || u >= 1f || v < 0f || v >= 1f) return null
        return PlotCoord(
            column = (u * grid.columns).toInt().coerceIn(0, grid.columns - 1),
            row = (v * grid.rows).toInt().coerceIn(0, grid.rows - 1),
        )
    }
}

/**
 * Fits a whole artwork inside [area], centred, preserving aspect ratio.
 *
 * Used by the map and the reward screens. Letterboxing is accepted; cropping is
 * not — section 3 requires portrait and wide artworks to stay fully visible.
 */
fun fitArtwork(source: SourceSize, area: Size): ArtPlacement {
    val scale = minOf(area.width / source.width, area.height / source.height)
    return ArtPlacement(
        origin = Offset(
            x = (area.width - source.width * scale) / 2f,
            y = (area.height - source.height * scale) / 2f,
        ),
        scale = scale,
        source = source,
    )
}

/**
 * Places the artwork so that one plot's patch exactly covers [boardRect].
 *
 * The origin lands far outside the board — that is the point. The board is a
 * window onto the same single, continuous artwork the map draws, which is why
 * a restored patch rejoins its neighbours at exactly the original alignment
 * with no reconciliation step.
 *
 * Patches are square (the aspect gate guarantees it), so one uniform scale
 * suffices and the picture cannot stretch.
 */
fun plotArtwork(
    source: SourceSize,
    grid: MapGrid,
    plot: PlotCoord,
    boardRect: Rect,
): ArtPlacement = cropArtwork(source, grid.plotUv(plot), boardRect)

/**
 * Places the artwork so that the normalised [crop] exactly covers [target].
 *
 * The general form of [plotArtwork]: a plot's patch is just one crop. The
 * Daily Dig uses it for an authored composition, so a detail of a painting
 * sits under its board through the same continuous transform -- adjacent
 * cells show adjacent picture, with nothing per-cell to round or misalign.
 * The crop is expected to be square in source pixels; scale comes from its
 * width, so a non-square crop would overflow rather than stretch.
 */
fun cropArtwork(source: SourceSize, crop: UvRect, target: Rect): ArtPlacement {
    val scale = target.width / (crop.width * source.width)
    return ArtPlacement(
        origin = Offset(
            x = target.left - crop.left * source.width * scale,
            y = target.top - crop.top * source.height * scale,
        ),
        scale = scale,
        source = source,
    )
}

/**
 * Draws the whole artwork at [placement].
 *
 * Callers are expected to have clipped first. Drawing the full image and
 * letting the GPU clip costs no more than drawing a sub-rect would, and it is
 * the only way to keep sampling continuous across tile boundaries.
 *
 * The scale is derived from the decoded bitmap's real dimensions rather than
 * the declared source size, so the picture still lands on the declared
 * geometry even if an asset is ever delivered downsampled.
 *
 * [colorFilter] tints the whole artwork; the excavation uses it to wash out
 * the colour of a find that is still dusty. See [excavationFilter].
 */
fun DrawScope.drawArtwork(
    image: ImageBitmap,
    placement: ArtPlacement,
    alpha: Float = 1f,
    colorFilter: ColorFilter? = null,
) {
    if (alpha <= 0f) return
    withTransform({
        translate(placement.origin.x, placement.origin.y)
        scale(
            scaleX = placement.width / image.width,
            scaleY = placement.height / image.height,
            pivot = Offset.Zero,
        )
    }) {
        drawImage(image = image, topLeft = Offset.Zero, alpha = alpha, colorFilter = colorFilter)
    }
}
