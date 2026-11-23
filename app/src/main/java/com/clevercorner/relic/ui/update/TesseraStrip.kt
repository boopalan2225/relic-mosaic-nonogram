package com.clevercorner.relic.ui.update

import androidx.compose.animation.core.RepeatMode
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.ui.common.rememberAmbientPulse
import kotlin.math.abs

/**
 * A row of mosaic tiles that shows an update's journey.
 *
 * The game is about uncovering a picture one square at a time, so an update
 * is shown the same way: tiles lie dull while it is on offer, fill with gold
 * as it downloads, and are all gold once it has arrived. No generic
 * progress bar -- the strip *is* the progress, in the app's own material.
 *
 * A glint runs along it from time to time. It rides the app's shared
 * ambient beat in single bursts and rests in between, so an idle banner costs
 * almost no frames, and it stands still entirely when the system asks for
 * reduced motion.
 *
 * Decorative: the banner's text says everything the strip does, so a screen
 * reader skips it.
 *
 * @param lit how much of the strip is gold, 0..1.
 */
@Composable
internal fun TesseraStrip(
    lit: Float,
    litColor: Color,
    unlitColor: Color,
    glintColor: Color,
    modifier: Modifier = Modifier,
) {
    // From and to lie beyond the strip, and the burst rests at `from`, so
    // between beats the glint is parked out of sight rather than on a tile.
    val glint by rememberAmbientPulse(
        periodMillis = GlintMillis,
        label = "updateGlint",
        from = -GlintWidth,
        to = 1f + GlintWidth,
        repeatMode = RepeatMode.Restart,
        burstCycles = 1,
    )

    Canvas(modifier.fillMaxWidth().height(TileHeight).clearAndSetSemantics { }) {
        val gap = TileGap.toPx()
        val tile = (size.width - gap * (TileCount - 1)) / TileCount
        val tileSize = Size(tile, size.height)
        val corner = CornerRadius(TileCorner.toPx())

        repeat(TileCount) { index ->
            val topLeft = Offset(index * (tile + gap), 0f)
            drawRoundRect(unlitColor, topLeft, tileSize, corner)

            // Each tile fills in turn: tile n is full once `lit` has passed n,
            // and part-way while `lit` is between n and n + 1.
            val filled = (lit * TileCount - index).coerceIn(0f, 1f)
            if (filled > 0f) drawRoundRect(litColor.copy(alpha = filled), topLeft, tileSize, corner)

            val centre = (index + 0.5f) / TileCount
            val nearness = (1f - abs(centre - glint) / GlintWidth).coerceIn(0f, 1f)
            if (nearness > 0f) {
                drawRoundRect(glintColor.copy(alpha = nearness * GlintAlpha), topLeft, tileSize, corner)
            }
        }
    }
}

private const val TileCount = 14
private const val GlintMillis = 1_500

/** How wide the glint is, as a share of the strip. */
private const val GlintWidth = 0.22f
private const val GlintAlpha = 0.6f

private val TileHeight = 10.dp
private val TileGap = 4.dp
private val TileCorner = 3.dp
