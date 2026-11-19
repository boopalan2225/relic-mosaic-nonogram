package com.clevercorner.relic.ui.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.data.art.rememberChromeImage
import com.clevercorner.relic.ui.art.ArtPlacement
import com.clevercorner.relic.ui.theme.RelicColors

/**
 * What the excavation is made of: its measurements, its grout, its pictures.
 *
 * [ExpeditionMap] decides *which* plot gets which treatment; this file holds
 * the numbers and images those treatments are made from. The covers
 * themselves are painted art now -- a stone tile per locked plot, a seal per
 * restored one, a frame around the lot -- so there is no procedural material
 * left to describe here, only the ground the art is set in.
 */

/**
 * Every measurement on the slab, derived once from the actual tile size.
 *
 * The point of this type is that no drawing function may invent a dp value
 * of its own: a 4x6 grid has tiles half as wide again as a 6x6's, and a
 * fixed 10dp corner that looks right on one looks like a bevel on the other.
 * Fractions scale; constants do not. The clamps exist so that a very dense
 * future grid still gets a visible gap and a legible seal rather than lint.
 */
internal class TileMetrics(
    /** The grout between two tiles. */
    val gutter: Float,
    /** The tile art's own corner radius, for anything that must match its outline. */
    val corner: Float,
    val hairline: Float,
    val badge: Float,
    val ring: Float,
    val pip: Float,
    val slabCorner: Float,
) {
    companion object {
        fun of(scope: DrawScope, placement: ArtPlacement, columns: Int, rows: Int, kerb: Float): TileMetrics {
            val tile = minOf(placement.width / columns, placement.height / rows)
            fun dp(value: Float) = with(scope) { value.dp.toPx() }
            return TileMetrics(
                gutter = (tile * 0.04f).coerceIn(dp(2f), dp(5f)),
                corner = (tile * 0.1f).coerceIn(dp(3f), dp(9f)),
                hairline = dp(1f),
                // A seal in the corner of a restored patch, not a stamp across
                // the middle of it: the patch is the reward, and a seal big
                // enough to read lands on whatever the artwork put there.
                badge = (tile * 0.125f).coerceAtLeast(dp(6f)),
                ring = (tile * 0.055f).coerceIn(dp(2.5f), dp(5f)),
                pip = (tile * 0.06f).coerceAtLeast(dp(2f)),
                // Follows the frame's own opening, whose corner is a fixed
                // share of its band: art clipped rounder than that would
                // leave gaps behind the frame, squarer would poke through it.
                slabCorner = kerb * SlabCornerOfKerb,
            )
        }
    }
}

/**
 * The ground the tiles are set in: an opaque, edge-to-edge patch under each
 * one.
 *
 * Opaque matters. Tiles are inset to leave a gutter, so without a backing the
 * gutter is a window onto the artwork -- a few pixels of the very picture
 * the player is here to uncover, leaked around every tile.
 *
 * It is the one value that flips with the theme: pale mortar on the light
 * sheet is a bright line between warm tiles, but pale mortar on the dark
 * theme's teal sheet would be the loudest thing on the screen.
 */
internal fun groutColor(colors: RelicColors, dark: Boolean): Color =
    if (dark) lerp(colors.digSoil, Color.Black, DarkGroutShade)
    else lerp(colors.digStone, Color.White, LightGroutLift)

/**
 * The pictures the excavation is drawn with, loaded together so that a
 * drawing function takes one parameter rather than four and a missing one is
 * not a thing that can happen.
 */
@Immutable
internal class MapArt(
    val frame: ImageBitmap,
    val tile: ImageBitmap,
    val badge: ImageBitmap,
    val connector: ImageBitmap,
)

/** Decoded once per resource by `imageResource`; this only gathers them. */
@Composable
internal fun rememberMapArt(): MapArt = MapArt(
    frame = rememberChromeImage(R.drawable.map_frame),
    tile = rememberChromeImage(R.drawable.map_tile_locked),
    badge = rememberChromeImage(R.drawable.map_badge_check),
    connector = rememberChromeImage(R.drawable.map_connector),
)

private const val SlabCornerOfKerb = 0.6f
private const val LightGroutLift = 0.62f
private const val DarkGroutShade = 0.22f
