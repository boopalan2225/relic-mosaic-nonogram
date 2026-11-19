package com.clevercorner.relic.ui.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import com.clevercorner.relic.domain.art.MapGrid
import com.clevercorner.relic.domain.art.PlotCoord
import com.clevercorner.relic.domain.art.plotUv

/**
 * The ghost of the picture, in the dust lying on top of it.
 *
 * ### The problem this solves
 *
 * Thirty-six covers cut from one colour are thirty-six of the same object,
 * however carefully each one is lit. Per-block tone jitter helped and was
 * never going to be enough, because it varies *lightness* by a few percent
 * and lightness is the one channel the lamp, the bedding and the trench
 * shade are already using.
 *
 * So the covers borrow their colour from what is underneath them. Dust that
 * has lain on a red border for two thousand years is not the same dust that
 * has lain on a blue field. The board becomes a muted, dusty shadow of the
 * mosaic — and clearing a plot resolves that shadow into the real thing,
 * which is the whole fantasy of the screen stated in one gesture.
 *
 * ### Why this does not spoil the picture
 *
 * **Only hue and saturation cross over. Luminance never does.**
 *
 * Shape lives in luminance. An eye, a hand, a letter — every edge you could
 * recognise is a light/dark boundary, and this throws all of it away: each
 * sample is reduced to its *chromatic offset from its own grey*, which is
 * then added to the theme's dust colour. A plot over pale cream stone and a
 * plot over deep navy stone come back the same brightness as each other and
 * as every other cover on the board; they differ only in the direction they
 * lean. At one flat hue per plot across a 6x6 grid there is no shape to
 * read, which is why the project rule — *"an unrestored plot is earth, not
 * a dimmed window"* — survives intact. Nothing is revealed. The earth is
 * simply the colour earth actually goes.
 */
@Immutable
class PlotChroma internal constructor(
    private val columns: Int,
    /** Three signed channel offsets per plot, row-major. Never luminance. */
    private val offsets: FloatArray,
) {
    /**
     * [base] leaning the way this plot's artwork leans.
     *
     * Clamped per channel rather than scaled, because a dust colour already
     * near white or black has nowhere to go in one direction and shifting
     * the other two channels to compensate would move its lightness — the
     * one thing this whole type exists not to do.
     */
    fun tint(base: Color, plot: PlotCoord, strength: Float = DustStrength): Color {
        val i = (plot.row * columns + plot.column) * 3
        if (i + 2 >= offsets.size) return base
        return Color(
            red = (base.red + offsets[i] * strength).coerceIn(0f, 1f),
            green = (base.green + offsets[i + 1] * strength).coerceIn(0f, 1f),
            blue = (base.blue + offsets[i + 2] * strength).coerceIn(0f, 1f),
            alpha = base.alpha,
        )
    }
}

/**
 * [base] leaning this plot's way, or [base] untouched when there is no
 * artwork decoded yet.
 *
 * A nullable-receiver extension so that every call site is one expression
 * rather than an `?:` repeated beside each of the four colours a block is
 * built from. "No chroma yet" is not a special case worth seeing at the
 * places that paint.
 */
internal fun PlotChroma?.dust(base: Color, plot: PlotCoord): Color =
    this?.tint(base, plot) ?: base

/**
 * Reads the artwork once and keeps the result for as long as it is the same
 * artwork.
 *
 * Keyed on the bitmap and the grid, and on nothing else — in particular not
 * on the theme. What is cached here is a property of the *painting*, so a
 * player flipping between light and dark does not re-read a megabyte of
 * pixels to be told the same thing twice.
 */
@Composable
internal fun rememberPlotChroma(artwork: ImageBitmap?, grid: MapGrid): PlotChroma? =
    remember(artwork, grid) { artwork?.let { samplePlotChroma(it, grid) } }

/**
 * Averages a block of pixels at the heart of every plot and keeps only what
 * is left after its own grey is subtracted.
 *
 * Sampled from the middle [SampleShare] of each patch, so a plot never picks
 * up its neighbour's colour across the boundary, and capped at
 * [SampleSideMax] pixels square: averaging four hundred pixels and averaging
 * forty thousand give the same answer to two decimal places, and only one of
 * them allocates.
 *
 * A single central pixel was the obvious cheap version and is wrong — a
 * mosaic is made of hard-edged chips, so one pixel reports whichever tessera
 * it happened to land on rather than the colour of the region.
 */
private fun samplePlotChroma(image: ImageBitmap, grid: MapGrid): PlotChroma {
    val offsets = FloatArray(grid.plotCount * 3)

    for (plot in grid.allPlots()) {
        val uv = grid.plotUv(plot)
        val patchWidth = uv.width * image.width
        val patchHeight = uv.height * image.height

        val sampleWidth = (patchWidth * SampleShare).toInt().coerceIn(1, SampleSideMax)
        val sampleHeight = (patchHeight * SampleShare).toInt().coerceIn(1, SampleSideMax)
        val left = (uv.left * image.width + (patchWidth - sampleWidth) / 2f).toInt()
            .coerceIn(0, image.width - sampleWidth)
        val top = (uv.top * image.height + (patchHeight - sampleHeight) / 2f).toInt()
            .coerceIn(0, image.height - sampleHeight)

        val pixels = image.toPixelMap(left, top, sampleWidth, sampleHeight)
        var red = 0f
        var green = 0f
        var blue = 0f
        for (y in 0 until sampleHeight) {
            for (x in 0 until sampleWidth) {
                val pixel = pixels[x, y]
                red += pixel.red
                green += pixel.green
                blue += pixel.blue
            }
        }

        val count = (sampleWidth * sampleHeight).toFloat()
        red /= count
        green /= count
        blue /= count

        // Rec. 709 luminance, then thrown away. What survives is the part of
        // the colour that is not brightness.
        val grey = 0.2126f * red + 0.7152f * green + 0.0722f * blue
        val index = grid.indexOf(plot) * 3
        offsets[index] = red - grey
        offsets[index + 1] = green - grey
        offsets[index + 2] = blue - grey
    }

    return PlotChroma(grid.columns, offsets)
}

/**
 * How much of the artwork's hue reaches the dust.
 *
 * Tuned on a device, against the two failure modes either side of it. Below
 * about 0.12 the Muse's cool field and her warm border come back the same
 * beige and the whole idea is wasted. At 0.55 -- the first value tried --
 * the board turned into thirty-six saturated colour chips: still no shapes,
 * but no longer anything anyone would call earth, and the grain and bedding
 * that make a cover *stone* were drowned by the hue.
 *
 * 0.22 is the band where you can see that no two covers are the same dirt
 * and still could not tell anyone what is underneath them.
 */
private const val DustStrength = 0.22f

/** Share of a patch's width and height that is sampled, centred. */
private const val SampleShare = 0.6f

/** Ceiling on one sample's side, in source pixels. Accuracy saturates early. */
private const val SampleSideMax = 24
