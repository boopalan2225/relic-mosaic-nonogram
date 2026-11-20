package com.clevercorner.relic.ui.common

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.domain.art.SourceSize
import com.clevercorner.relic.domain.art.UvRect
import com.clevercorner.relic.ui.art.cropArtwork
import com.clevercorner.relic.ui.art.drawArtwork
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * The picture a celebration shows: one square [crop] of one painting.
 *
 * The same three things the board itself draws from, so the celebration can
 * reproduce the board's art exactly and the hand-off is seamless. [image] is
 * null only if the painting failed to decode; the celebration then shows a
 * plain panel rather than skipping the moment.
 */
@Immutable
class CelebrationArt(
    val image: ImageBitmap?,
    val source: SourceSize,
    val crop: UvRect,
)

/** The colours the stage is painted in, so the drawing code takes no theme. */
@Immutable
internal class CelebrationInk(
    val scrim: Color,
    val gold: Color,
    val goldSoft: Color,
    val panel: Color,
)

/** Where each part of the stage has got to, each `0f..1f`. */
internal class CelebrationStage(
    val scrim: Float,
    val frame: Float,
    val shine: Float,
    /** Looping `0f..1f`, or null when decorative motion is off. */
    val sparkle: Float?,
)

/** One twinkling mote. Fixed per index, so every playback looks the same. */
private class Spark(val angle: Float, val reach: Float, val size: Float, val offset: Float, val rate: Int)

private val Sparks = List(SparkCount) { index ->
    val random = Random(SparkSeed + index)
    Spark(
        angle = random.nextFloat() * FullTurn,
        reach = 0.62f + random.nextFloat() * 0.5f,
        size = 1.4f + random.nextFloat() * 2.2f,
        offset = random.nextFloat(),
        rate = 1 + random.nextInt(2),
    )
}

/**
 * Paints the celebration behind its text: the dimmed page, a glow, the art
 * at [rect], and the gold frame, shine and sparkles round it.
 *
 * [rect] is wherever the art is *right now* in the lift from the board to
 * the centre; everything else is positioned from it, so the glow, frame and
 * shadow travel with the picture instead of waiting at the destination.
 */
internal fun DrawScope.drawCelebration(
    art: CelebrationArt,
    rect: Rect,
    corner: Float,
    ink: CelebrationInk,
    stage: CelebrationStage,
) {
    drawRect(ink.scrim.copy(alpha = ScrimAlpha * stage.scrim))
    drawGlow(rect, ink, stage.frame)

    val shape = RoundRect(rect, CornerRadius(corner))
    drawRoundRect(
        color = Color.Black.copy(alpha = ShadowAlpha * stage.scrim),
        topLeft = rect.topLeft + Offset(0f, ShadowDrop.toPx()),
        size = rect.size,
        cornerRadius = CornerRadius(corner),
    )
    clipPath(Path().apply { addRoundRect(shape) }) {
        if (art.image != null) {
            drawArtwork(art.image, cropArtwork(art.source, art.crop, rect))
        } else {
            drawRect(ink.panel, rect.topLeft, rect.size)
        }
        drawShine(rect, stage.shine)
    }
    drawFrame(rect, corner, ink, stage.frame)
    stage.sparkle?.let { drawSparks(rect, ink, it, stage.frame) }
}

private fun DrawScope.drawGlow(rect: Rect, ink: CelebrationInk, strength: Float) {
    if (strength <= 0f) return
    val radius = rect.width * GlowRadius
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(ink.gold.copy(alpha = GlowAlpha * strength), Color.Transparent),
            center = rect.center,
            radius = radius,
        ),
        radius = radius,
        center = rect.center,
    )
}

/** A soft diagonal band of light that crosses the picture once. */
private fun DrawScope.drawShine(rect: Rect, progress: Float) {
    if (progress <= 0f || progress >= 1f) return
    val band = rect.width * ShineWidth
    val left = rect.left - band + (rect.width + band * 2f) * progress
    rotate(ShineTilt, pivot = rect.center) {
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, Color.White.copy(alpha = ShineAlpha), Color.Transparent),
                startX = left,
                endX = left + band,
            ),
            topLeft = Offset(left, rect.top - rect.height),
            size = Size(band, rect.height * 3f),
        )
    }
}

/** A gold rule outside a hairline, with a stud at each corner. */
private fun DrawScope.drawFrame(rect: Rect, corner: Float, ink: CelebrationInk, strength: Float) {
    if (strength <= 0f) return
    val gap = FrameGap.toPx() * strength
    val outer = rect.inflate(gap)
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(ink.goldSoft, ink.gold, ink.goldSoft),
            start = outer.topLeft,
            end = outer.bottomRight,
        ),
        topLeft = outer.topLeft,
        size = outer.size,
        cornerRadius = CornerRadius(corner + gap),
        style = Stroke(GoldRuleWidth.toPx()),
        alpha = strength,
    )
    drawRoundRect(
        color = ink.gold.copy(alpha = HairlineAlpha * strength),
        topLeft = rect.topLeft,
        size = rect.size,
        cornerRadius = CornerRadius(corner),
        style = Stroke(1.dp.toPx()),
    )
    val studs = listOf(outer.topLeft, outer.topRight, outer.bottomLeft, outer.bottomRight)
    for (point in studs) drawCircle(ink.goldSoft, StudRadius.toPx() * strength, point)
}

/** Four-point glints drifting up round the picture, each fading in and out. */
private fun DrawScope.drawSparks(rect: Rect, ink: CelebrationInk, phase: Float, strength: Float) {
    if (strength <= 0f) return
    val side = rect.width
    for (spark in Sparks) {
        val life = (phase * spark.rate + spark.offset) % 1f
        val glow = sin(PI.toFloat() * life).let { it * it } * strength
        if (glow <= 0.02f) continue
        val centre = Offset(
            x = rect.center.x + cos(spark.angle) * spark.reach * side,
            y = rect.center.y + sin(spark.angle) * spark.reach * side - life * RiseFactor * side,
        )
        val arm = spark.size.dp.toPx() * 2.2f
        val color = ink.goldSoft.copy(alpha = glow)
        drawLine(color, centre - Offset(arm, 0f), centre + Offset(arm, 0f), 1.5.dp.toPx(), StrokeCap.Round)
        drawLine(color, centre - Offset(0f, arm), centre + Offset(0f, arm), 1.5.dp.toPx(), StrokeCap.Round)
        drawCircle(color, spark.size.dp.toPx() * 0.6f, centre)
    }
}

private const val FullTurn = (2 * PI).toFloat()
private const val SparkCount = 18
private const val SparkSeed = 4217
private const val RiseFactor = 0.08f
private const val ScrimAlpha = 1f
private const val ShadowAlpha = 0.35f
private const val GlowRadius = 0.95f
private const val GlowAlpha = 0.38f
private const val ShineWidth = 0.28f
private const val ShineTilt = 18f
private const val ShineAlpha = 0.42f
private const val HairlineAlpha = 0.7f
private val ShadowDrop = 8.dp
private val FrameGap = 7.dp
private val GoldRuleWidth = 3.5.dp
private val StudRadius = 3.5.dp
