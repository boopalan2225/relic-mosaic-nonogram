package com.clevercorner.relic.ui.map

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The stone ring around the dig, built from one painted image for any grid.
 *
 * ### The problem
 *
 * The frame is a hand-painted ring of sandstone blocks with leaves in the
 * corners. Expeditions ship as 6x6, 5x6, 4x6, 5x5 and 6x5, so the opening
 * runs from 0.67 to 1.2 in aspect. Stretching the image to fit squashes the
 * blocks; a classic 9-slice does not work either, because its edge "slices"
 * are individual stones of uneven width and its corners carry leaves and
 * filler stones that poke into the opening.
 *
 * ### The answer: corners are fixed, edges are rebuilt from stones
 *
 * 1. **Four corner crops**, never stretched. Each is cut along a mortar joint
 *    so no stone is ever sliced, and is large enough to hold its leaves and
 *    filler stones. They are drawn at the frame's scale and nothing else.
 * 2. **A pool of straight blocks** harvested from all four sides of the
 *    master. The band has the same cross-section on every side, so a block
 *    can be turned in quarter turns onto any edge and the lighting still
 *    agrees. Every edge can therefore draw from the whole pool.
 * 3. **Each edge is a run of pool blocks**, chosen as the count whose summed
 *    length is closest to the edge, then scaled together by one factor so the
 *    run lands exactly on the corners. Measured against the five shipped
 *    shapes at map widths from 270dp to 460dp, no block is ever scaled more
 *    than about 10%, and the corners never collide.
 *
 * The run is a fixed walk through the pool (a stride coprime with the pool
 * size, so no block follows itself) with a different starting point per
 * side. No randomness and no state: the same frame draws the same stones on
 * every frame, device and recomposition.
 *
 * ### The numbers
 *
 * Every coordinate below is in the pixel space of `map_frame.webp` as cut by
 * `tools/export-map-assets.sh` (its 1060x1085 crop). They were measured with
 * `tools/measure-map-frame.py` and are only true for that master -- replace
 * the art and re-measure, or the cuts land mid-stone.
 */
internal fun DrawScope.drawStoneFrame(frame: ImageBitmap, outer: Rect, thickness: Float) {
    val scale = thickness / BandDesign

    // Edges first and corners over them: each edge run is drawn a pixel long
    // at both ends, and the corner covers the overlap, so rounding can never
    // leave a hairline between a run and the corner it meets.
    val topLeft = Corners.topLeft.scaled(scale)
    val topRight = Corners.topRight.scaled(scale)
    val bottomLeft = Corners.bottomLeft.scaled(scale)
    val bottomRight = Corners.bottomRight.scaled(scale)

    drawEdge(frame, Side.Top, outer.left + topLeft.width, outer.right - topRight.width, outer.top, thickness, scale)
    drawEdge(frame, Side.Bottom, outer.left + bottomLeft.width, outer.right - bottomRight.width, outer.bottom - thickness, thickness, scale)
    drawEdge(frame, Side.Left, outer.top + topLeft.height, outer.bottom - bottomLeft.height, outer.left, thickness, scale)
    drawEdge(frame, Side.Right, outer.top + topRight.height, outer.bottom - bottomRight.height, outer.right - thickness, thickness, scale)

    drawCorner(frame, Corners.topLeft, outer.left, outer.top, topLeft)
    drawCorner(frame, Corners.topRight, outer.right - topRight.width, outer.top, topRight)
    drawCorner(frame, Corners.bottomLeft, outer.left, outer.bottom - bottomLeft.height, bottomLeft)
    drawCorner(frame, Corners.bottomRight, outer.right - bottomRight.width, outer.bottom - bottomRight.height, bottomRight)
}

private fun DrawScope.drawCorner(frame: ImageBitmap, source: IntRect, x: Float, y: Float, size: CornerSize) {
    drawImage(
        image = frame,
        srcOffset = source.topLeft,
        srcSize = source.size,
        dstOffset = IntOffset(x.roundToInt(), y.roundToInt()),
        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
        filterQuality = FilterQuality.High,
    )
}

/**
 * One edge: the stones from [start] to [end] along it, [cross] being the
 * coordinate of its outer face across the band.
 *
 * Two passes and no allocation, because this runs on every frame of the
 * lamp's breathing: the first finds how many pool blocks fit best, the
 * second draws them. Positions are rounded *cumulatively* -- each block ends
 * where the running total says, not where its own width rounds to -- so
 * rounding error cannot add up along a long edge.
 */
private fun DrawScope.drawEdge(
    frame: ImageBitmap,
    side: Side,
    start: Float,
    end: Float,
    cross: Float,
    thickness: Float,
    scale: Float,
) {
    val length = end - start
    if (length < 1f) return

    var total = 0f
    var count = 0
    var bestCount = 1
    var bestTotal = 0f
    var bestError = Float.MAX_VALUE
    while (total < length * OverfillLimit) {
        total += blockAt(side, count).length * scale
        count++
        val error = abs(total / length - 1f)
        if (error < bestError) {
            bestError = error
            bestCount = count
            bestTotal = total
        }
    }

    val fit = length / bestTotal
    val across = cross.roundToInt()
    val band = thickness.roundToInt()
    var cursor = start
    var from = start.roundToInt()
    for (index in 0 until bestCount) {
        val block = blockAt(side, index)
        cursor += block.length * scale * fit
        val to = if (index == bestCount - 1) end.roundToInt() else cursor.roundToInt()
        drawBlock(frame, block, side, from - 1, to + 1, across, band)
        from = to
    }
}

/**
 * [block] turned onto [side] and filling `[from, to)` along it.
 *
 * The turn is done by rotating the canvas about the destination's centre and
 * drawing the block *unturned* at swapped width and height -- quarter turns
 * are exact, so there is no resampling, just a transform.
 */
private fun DrawScope.drawBlock(
    frame: ImageBitmap,
    block: Block,
    side: Side,
    from: Int,
    to: Int,
    cross: Int,
    thickness: Int,
) {
    val destination = if (side.horizontal) IntRect(from, cross, to, cross + thickness)
    else IntRect(cross, from, cross + thickness, to)
    val source = block.source

    // Counter-clockwise quarter turns from where the block was cut to where
    // it is going. `Side` is declared in that order for exactly this sum.
    val turns = (side.ordinal - block.side.ordinal + SideCount) % SideCount
    if (turns == 0) {
        drawImage(
            image = frame,
            srcOffset = source.topLeft,
            srcSize = source.size,
            dstOffset = destination.topLeft,
            dstSize = destination.size,
            filterQuality = FilterQuality.High,
        )
        return
    }

    val centre = destination.center
    val odd = turns % 2 == 1
    val width = if (odd) destination.height else destination.width
    val height = if (odd) destination.width else destination.height
    withTransform({ rotate(-QuarterTurn * turns, Offset(centre.x.toFloat(), centre.y.toFloat())) }) {
        drawImage(
            image = frame,
            srcOffset = source.topLeft,
            srcSize = source.size,
            dstOffset = IntOffset(centre.x - width / 2, centre.y - height / 2),
            dstSize = IntSize(width, height),
            filterQuality = FilterQuality.High,
        )
    }
}

/**
 * The four sides, in counter-clockwise order from the top. The order is
 * load-bearing: [drawBlock] turns a block by the difference of two ordinals.
 */
private enum class Side(val horizontal: Boolean) {
    Top(true),
    Left(false),
    Bottom(true),
    Right(false),
}

/**
 * One stone harvested from a side of the master, between two mortar joints.
 * [lo] and [hi] are joint positions along that side; [length] is how long it
 * is *along the edge*, which is the same on whichever side it ends up.
 */
private class Block(val side: Side, val lo: Int, val hi: Int) {
    val length: Int get() = hi - lo

    /** The band's rows or columns only -- no leaves, no filler stones. */
    val source: IntRect = when (side) {
        Side.Top -> IntRect(lo, 0, hi, TopBand)
        Side.Bottom -> IntRect(lo, MasterHeight - BottomBand, hi, MasterHeight)
        Side.Left -> IntRect(0, lo, LeftBand, hi)
        Side.Right -> IntRect(MasterWidth - RightBand, lo, MasterWidth, hi)
    }
}

private class CornerSize(val width: Float, val height: Float)

private fun IntRect.scaled(scale: Float) = CornerSize(width * scale, height * scale)

/**
 * The corner crops, cut on joints and sized to hold the leaves (which reach
 * at most 257px in from an outer corner) and the little filler stones.
 */
private object Corners {
    val topLeft = IntRect(0, 0, 461, 325)
    val topRight = IntRect(622, 0, 1060, 375)
    val bottomLeft = IntRect(0, 663, 454, 1085)
    val bottomRight = IntRect(632, 756, 1060, 1085)
}

/**
 * Every straight block with nothing but plain band in its columns -- checked
 * per column by `tools/measure-map-frame.py`, not by eye. Three from the top,
 * three from the bottom, three from the left, two from the right.
 */
private val Pool = listOf(
    Block(Side.Top, 279, 461),
    Block(Side.Top, 461, 622),
    Block(Side.Top, 622, 786),
    Block(Side.Bottom, 305, 454),
    Block(Side.Bottom, 454, 632),
    Block(Side.Bottom, 632, 810),
    Block(Side.Left, 179, 325),
    Block(Side.Left, 325, 471),
    Block(Side.Left, 471, 663),
    Block(Side.Right, 375, 554),
    Block(Side.Right, 554, 756),
)

/**
 * The block at step [step] of [side]'s walk through the pool.
 *
 * The stride is coprime with the pool's size (eleven is prime, so any stride
 * is), which makes the walk visit every block before repeating and never put
 * a block next to itself. Each side starts somewhere else, so opposite edges
 * do not mirror.
 */
private fun blockAt(side: Side, step: Int): Block =
    Pool[(WalkStart[side.ordinal] + step * WalkStride) % Pool.size]

private val WalkStart = intArrayOf(0, 4, 8, 2)
private const val WalkStride = 3

/** The master's size, and each side's band thickness, in master pixels. */
private const val MasterWidth = 1060
private const val MasterHeight = 1085
private const val TopBand = 100
private const val BottomBand = 99
private const val LeftBand = 95
private const val RightBand = 97

/** The band's design thickness the drawn scale is measured against. */
private const val BandDesign = 98f

/** How far past an edge's length the count search keeps looking. */
private const val OverfillLimit = 1.6f

private const val QuarterTurn = 90f
private const val SideCount = 4
