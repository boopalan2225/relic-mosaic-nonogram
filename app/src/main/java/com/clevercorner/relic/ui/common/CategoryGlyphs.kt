package com.clevercorner.relic.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.domain.model.ArtCategory

/**
 * Category badges, the plots-grid icon and the dig button's shovel.
 *
 * Same two-layer pattern as [Glyphs.kt]: a `DrawScope` function holding the
 * real geometry, and a thin `@Composable` wrapper for ordinary icon slots. A
 * second file rather than appending to [Glyphs.kt] forever -- that file was
 * already at a size where "every icon in one place" was starting to mean
 * "one 600-line file", which defeats its own purpose.
 */

fun DrawScope.drawWreathGlyph(center: Offset, radius: Float, color: Color) {
    val ringRadius = radius * 0.62f
    val leafLength = radius * 0.46f
    val leafWidth = leafLength * 0.42f
    val leaves = 12
    repeat(leaves) { i ->
        val angle = 360f / leaves * i
        rotate(degrees = angle, pivot = center) {
            val leafCenter = Offset(center.x, center.y - ringRadius)
            drawOval(
                color = color,
                topLeft = Offset(leafCenter.x - leafWidth / 2f, leafCenter.y - leafLength / 2f),
                size = Size(leafWidth, leafLength),
            )
        }
    }
}

fun DrawScope.drawEyeGlyph(center: Offset, radius: Float, color: Color) {
    val width = radius * 1.5f
    val height = radius * 0.7f
    val stroke = radius * 0.16f

    val path = Path().apply {
        moveTo(center.x - width / 2f, center.y)
        quadraticTo(center.x, center.y - height, center.x + width / 2f, center.y)
        quadraticTo(center.x, center.y + height, center.x - width / 2f, center.y)
        close()
    }
    drawPath(path, color = color, style = Stroke(width = stroke))
    drawCircle(color, radius * 0.22f, center)
    // The Wedjat's downward tail, the detail that reads as "Egyptian" rather
    // than "almond".
    drawLine(
        color = color,
        start = Offset(center.x - width * 0.12f, center.y + height * 0.55f),
        end = Offset(center.x - width * 0.28f, center.y + height * 1.3f),
        strokeWidth = stroke,
        cap = StrokeCap.Round,
    )
}

fun DrawScope.drawVesselGlyph(center: Offset, radius: Float, color: Color) {
    val bodyWidth = radius * 1.1f
    val bodyHeight = radius * 1.1f
    val bodyTop = center.y - bodyHeight * 0.1f
    val neckWidth = radius * 0.4f
    val neckHeight = radius * 0.4f
    val stroke = radius * 0.14f

    // Body.
    drawOval(
        color = color,
        topLeft = Offset(center.x - bodyWidth / 2f, bodyTop - bodyHeight / 2f),
        size = Size(bodyWidth, bodyHeight),
        style = Stroke(width = stroke),
    )
    // Neck.
    drawRect(
        color = color,
        topLeft = Offset(center.x - neckWidth / 2f, bodyTop - bodyHeight / 2f - neckHeight),
        size = Size(neckWidth, neckHeight),
        style = Stroke(width = stroke),
    )
    // Two handles.
    val handleRadius = radius * 0.28f
    listOf(-1f, 1f).forEach { side ->
        drawArc(
            color = color,
            startAngle = if (side < 0) 90f else -90f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(
                center.x + side * (bodyWidth / 2f - handleRadius * 0.3f) - handleRadius,
                bodyTop - bodyHeight * 0.15f,
            ),
            size = Size(handleRadius * 2, handleRadius * 1.6f),
            style = Stroke(width = stroke * 0.8f),
        )
    }
}

fun DrawScope.drawShipGlyph(center: Offset, radius: Float, color: Color) {
    val hullWidth = radius * 1.6f
    val hullHeight = radius * 0.45f
    val hullTop = center.y + radius * 0.1f
    val stroke = radius * 0.14f

    // Hull: a simple curved trapezoid.
    val hull = Path().apply {
        moveTo(center.x - hullWidth / 2f, hullTop)
        lineTo(center.x + hullWidth / 2f, hullTop)
        quadraticTo(
            center.x + hullWidth * 0.3f, hullTop + hullHeight,
            center.x, hullTop + hullHeight,
        )
        quadraticTo(
            center.x - hullWidth * 0.3f, hullTop + hullHeight,
            center.x - hullWidth / 2f, hullTop,
        )
        close()
    }
    drawPath(hull, color = color)

    // Mast and sail.
    val mastTop = center.y - radius * 0.9f
    drawLine(color, Offset(center.x, mastTop), Offset(center.x, hullTop), stroke * 0.6f, cap = StrokeCap.Round)
    val sail = Path().apply {
        moveTo(center.x, mastTop + radius * 0.1f)
        lineTo(center.x + radius * 0.55f, hullTop - radius * 0.05f)
        lineTo(center.x, hullTop - radius * 0.05f)
        close()
    }
    drawPath(sail, color = color)
}

/**
 * A stepped temple tower, narrow at the crown and wide at the base: the Indian
 * temples badge. Not [drawTempleGlyph], which is the Museum's colonnade.
 */
fun DrawScope.drawGopuramGlyph(center: Offset, radius: Float, color: Color) {
    val tiers = 4
    val tierHeight = radius * 0.34f
    val gap = radius * 0.08f
    val baseWidth = radius * 1.6f
    val top = center.y - (tiers * tierHeight + (tiers - 1) * gap) / 2f
    repeat(tiers) { tier ->
        val width = baseWidth * (0.35f + 0.65f * tier / (tiers - 1))
        drawRoundRect(
            color = color,
            topLeft = Offset(center.x - width / 2f, top + tier * (tierHeight + gap)),
            size = Size(width, tierHeight),
            cornerRadius = CornerRadius(tierHeight * 0.25f),
        )
    }
}

/**
 * Maps a category's glyph key to its badge.
 *
 * The key comes from the manifest, so this is the one place a new badge is
 * registered. An unknown or missing key draws the wreath rather than nothing
 * or a crash: a shelf with a stock badge is content that works, a shelf that
 * takes the app down is a bug.
 */
fun DrawScope.drawCategoryGlyph(category: ArtCategory, center: Offset, radius: Float, color: Color) {
    when (category.glyph) {
        "eye" -> drawEyeGlyph(center, radius, color)
        "vessel" -> drawVesselGlyph(center, radius, color)
        "ship" -> drawShipGlyph(center, radius, color)
        "moon" -> drawMoonGlyph(center, radius, color)
        "gopuram" -> drawGopuramGlyph(center, radius, color)
        else -> drawWreathGlyph(center, radius, color)
    }
}

/** A small 2x2 grid, for "N plots" readouts. */
fun DrawScope.drawPlotsGlyph(center: Offset, radius: Float, color: Color) {
    val side = radius * 1.3f
    val stroke = radius * 0.14f
    val topLeft = Offset(center.x - side / 2f, center.y - side / 2f)
    drawRoundRect(
        color = color,
        topLeft = topLeft,
        size = Size(side, side),
        cornerRadius = CornerRadius(radius * 0.16f),
        style = Stroke(width = stroke),
    )
    drawLine(color, Offset(center.x, topLeft.y), Offset(center.x, topLeft.y + side), stroke * 0.8f)
    drawLine(color, Offset(topLeft.x, center.y), Offset(topLeft.x + side, center.y), stroke * 0.8f)
}

/** The dig button's shovel: a handle and a blade, nothing fussier. */
fun DrawScope.drawShovelGlyph(center: Offset, radius: Float, color: Color) {
    val stroke = radius * 0.22f
    val handleStart = Offset(center.x - radius * 0.55f, center.y - radius * 0.7f)
    val handleEnd = Offset(center.x + radius * 0.25f, center.y + radius * 0.25f)
    drawLine(color, handleStart, handleEnd, stroke, cap = StrokeCap.Round)

    rotate(degrees = 45f, pivot = handleEnd) {
        drawRoundRect(
            color = color,
            topLeft = Offset(handleEnd.x - radius * 0.3f, handleEnd.y),
            size = Size(radius * 0.6f, radius * 0.55f),
            cornerRadius = CornerRadius(radius * 0.18f),
        )
    }
}

private val ICON_SIZE = 18.dp

@Composable
fun WreathGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawWreathGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}

@Composable
fun EyeGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawEyeGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}

@Composable
fun VesselGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawVesselGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}

@Composable
fun ShipGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawShipGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}

@Composable
fun CategoryGlyph(category: ArtCategory, tint: Color, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawCategoryGlyph(category, Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}

@Composable
fun PlotsGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawPlotsGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}

@Composable
fun ShovelGlyph(tint: Color, modifier: Modifier = Modifier, size: Dp = ICON_SIZE) {
    Canvas(modifier.size(size)) {
        drawShovelGlyph(Offset(this.size.width / 2f, this.size.height / 2f), this.size.minDimension / 2f, tint)
    }
}
