package com.clevercorner.relic.ui.map

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.domain.art.PlotCoord
import com.clevercorner.relic.ui.art.ArtPlacement
import com.clevercorner.relic.ui.theme.RelicColors

/**
 * What the excavation is made of.
 *
 * [ExpeditionMap] decides *which* plot gets which treatment; this file decides
 * what earth and cut stone actually look like when light falls on them. The
 * split is not tidiness -- the map's job is a state machine over `PlotState`,
 * and it was carrying a paint recipe inline for every branch of it.
 *
 * ### The one idea here: no two blocks are the same block
 *
 * A grid of thirty-six identical rounded rectangles reads as thirty-six
 * buttons no matter how nicely each one is shaded, because the eye reads
 * *repetition* before it reads material. Every block therefore pulls its own
 * tone, its own speckle pattern and (sometimes) its own broken corner out of
 * [plotNoise] -- a hash of the plot's coordinates, so the same block looks the
 * same on every frame, every recomposition and every device, with no state
 * stored anywhere and no `Random` to reseed.
 */

/**
 * Every measurement on the slab, derived once from the actual tile size.
 *
 * The point of this type is that no drawing function may invent a dp value of
 * its own: a 4x6 grid has tiles half as wide again as a 6x6's, and a fixed
 * 10dp corner that looks right on one looks like a bevel on the other.
 * Fractions scale; constants do not. The clamps exist so that a very dense
 * future grid still gets a visible bevel and a tappable seal rather than lint.
 */
internal class TileMetrics(
    val gutter: Float,
    val corner: Float,
    val hairline: Float,
    val bevel: Float,
    /** How far a block's contact shadow falls. Light is upper-left, so down-right. */
    val drop: Float,
    val badge: Float,
    val ring: Float,
    val pip: Float,
    val grain: Float,
    val slabCorner: Float,
    val slabRim: Float,
) {
    companion object {
        fun of(scope: DrawScope, placement: ArtPlacement, columns: Int, rows: Int): TileMetrics {
            val tile = minOf(placement.width / columns, placement.height / rows)
            fun dp(value: Float) = with(scope) { value.dp.toPx() }
            return TileMetrics(
                // Tight. This was 0.055 and it was the single thing making
                // the slab read as thirty-six buttons on a dark tray: a
                // gutter wide enough to see *through* is a gap between
                // objects, and the eye counts objects. At 0.034 the covers
                // read as one fitted sheet of stone laid over the picture,
                // which is what is actually being lifted off plot by plot.
                gutter = (tile * 0.034f).coerceIn(dp(1f), dp(4f)),
                // Squarer than a UI tile. Masonry is cut, not moulded: past
                // about 12% the blocks stop being stone and start being
                // buttons with a stone texture on them. Tightened with the
                // gutter -- a fat radius on a narrow gutter leaves four
                // little soil diamonds at every junction.
                corner = (tile * 0.08f).coerceIn(dp(2.5f), dp(8f)),
                hairline = dp(1f),
                bevel = (tile * 0.022f).coerceIn(dp(1f), dp(2.5f)),
                drop = (tile * 0.035f).coerceIn(dp(1f), dp(4f)),
                // A seal in the corner of a restored patch, not a stamp
                // across the middle of it. At the old 20% of a tile, twelve
                // of these stood on the Muse's face -- a checkbox covering
                // the picture it is congratulating you for uncovering.
                badge = (tile * 0.125f).coerceAtLeast(dp(6f)),
                ring = (tile * 0.055f).coerceIn(dp(2.5f), dp(5f)),
                pip = (tile * 0.06f).coerceAtLeast(dp(2f)),
                grain = (tile * 0.018f).coerceAtLeast(dp(0.6f)),
                slabCorner = dp(18f),
                slabRim = dp(1.5f),
            )
        }
    }
}

/**
 * The palette of the trench: two materials and the tones light makes of them.
 *
 * Built once per draw from [RelicColors.digSoil] and [RelicColors.digStone] so
 * that a theme owns the *materials* and this file owns the *lighting*. Shadows
 * are mixed toward black rather than toward a palette colour -- a shadow is an
 * absence of light, and every theme's earth has to darken in the same
 * direction.
 */
internal class DigMaterials(
    val soil: Color,
    val soilDeep: Color,
    val soilDust: Color,
    val stone: Color,
    val stoneCrown: Color,
    val stoneFoot: Color,
    val kerbCrown: Color,
    val kerbFoot: Color,
    val kerbMortar: Color,
    val edgeLight: Color,
    val edgeDark: Color,
    val contactShadow: Color,
) {
    /**
     * One block's tone, shifted off the quarry average by [bias] in -1..1.
     *
     * The shift is tiny on purpose: at 6% you read it as "cut from different
     * stone", at 20% you read it as a bug in the grid.
     */
    fun vary(color: Color, bias: Float): Color =
        if (bias >= 0f) lerp(color, edgeLight, bias * ToneJitter)
        else lerp(color, edgeDark, -bias * ToneJitter)

    companion object {
        fun of(colors: RelicColors): DigMaterials {
            val soil = colors.digSoil
            val stone = colors.digStone
            // The kerb is the same quarry as the blocks, weathered paler:
            // it has been standing in the open while they lay buried. Two
            // lerps rather than two tokens, because a theme that could set
            // them independently is a theme that can put a cold kerb round
            // a warm dig.
            val kerb = lerp(stone, Color.White, KerbWeathering)
            return DigMaterials(
                soil = soil,
                soilDeep = lerp(soil, Color.Black, SoilShade),
                soilDust = lerp(soil, stone, SoilDustLift),
                stone = stone,
                stoneCrown = lerp(stone, Color.White, StoneCrownLift),
                stoneFoot = lerp(stone, soil, StoneFootFall),
                kerbCrown = lerp(kerb, Color.White, KerbCrownLift),
                kerbFoot = lerp(kerb, soil, KerbFootFall),
                kerbMortar = lerp(soil, Color.Black, KerbMortarShade),
                edgeLight = lerp(stone, Color.White, EdgeLightLift),
                edgeDark = lerp(soil, Color.Black, EdgeDarkShade),
                contactShadow = Color.Black.copy(alpha = ContactShadowAlpha),
            )
        }
    }
}

/**
 * A stable pseudo-random value in `0..1` for one plot and one purpose.
 *
 * [salt] separates the purposes: tone, speckle positions, chip corner. Without
 * it every feature of a block would be driven by the same number and the whole
 * grid would correlate -- pale blocks all chipped in the same corner, which
 * looks far more artificial than no variation at all.
 */
internal fun plotNoise(plot: PlotCoord, salt: Int): Float =
    hashNoise(plot.column, plot.row, salt)

/**
 * The hash behind [plotNoise], for features that are not indexed by a plot --
 * the kerb's joints, which are indexed by which side they are on and how far
 * along it they fall. Same arithmetic, same guarantees, one implementation.
 */
internal fun hashNoise(a: Int, b: Int, salt: Int): Float {
    var h = a * 73856093 xor b * 19349663 xor salt * 83492791
    h = h xor (h ushr 15)
    h *= -0x7ee3623b
    h = h xor (h ushr 13)
    h *= -0x61c88647
    h = h xor (h ushr 16)
    return (h ushr 8).toFloat() / (1 shl 24).toFloat()
}

/** [plotNoise] remapped to -1..1, for anything that varies around an average. */
internal fun plotBias(plot: PlotCoord, salt: Int): Float = plotNoise(plot, salt) * 2f - 1f

/**
 * How deep in the earth one particular block is bedded.
 *
 * The last thing giving the slab away as a grid of widgets is that every
 * block is inset by exactly the same amount, so the gutters form an
 * unbroken lattice the eye locks onto instantly. Masonry set by hand does
 * not do that. Jittering the inset -- not the plot rectangle, which the tap
 * target shares -- breaks the lattice while leaving the geometry, the
 * alignment and the hit testing untouched.
 */
internal fun TileMetrics.beddingFor(plot: PlotCoord): Float =
    gutter * (1f + plotBias(plot, BeddingSalt) * BeddingJitter)

/**
 * The earth a block is set in: an opaque, edge-to-edge patch of soil.
 *
 * Opaque and edge-to-edge matters more than it sounds. Blocks are inset to
 * leave a gutter, so without this pass the gutter would be a window onto the
 * artwork -- a few pixels of the very picture the player is here to uncover,
 * leaked around every single plot.
 *
 * The ramp runs the way light does: the earth is shadowed where it rises
 * behind a block and plain where it runs out in front of one.
 */
internal fun DrawScope.drawSoilPatch(
    patch: Rect,
    materials: DigMaterials,
    plot: PlotCoord,
    chroma: PlotChroma?,
) {
    val soil = chroma.dust(materials.soil, plot)
    val soilDeep = chroma.dust(materials.soilDeep, plot)
    drawRect(
        brush = Brush.verticalGradient(
            listOf(soilDeep, soil),
            startY = patch.top,
            endY = patch.bottom,
        ),
        topLeft = patch.topLeft,
        size = patch.size,
    )
    // Loose spoil: a few grains of lighter dirt kicked across the gutter.
    // Drawn on the soil rather than the stone so the two materials do not
    // share a texture and quietly become one material.
    val spoil = chroma.dust(materials.soilDust, plot)
    for (i in 0 until SoilDustCount) {
        val at = speckle(patch, plot, salt = DustSalt + i * 2, inset = 0f)
        drawCircle(
            color = spoil.copy(alpha = SoilDustAlpha),
            radius = patch.minDimension * SoilDustScale * (0.5f + plotNoise(plot, DustSalt + 40 + i)),
            center = at,
        )
    }
}

/**
 * One cut block of limestone, sunk into the earth and lit from the upper left.
 *
 * Four passes, in the order a real object presents itself: the shadow it casts
 * before you see the object, the body, the edge where the body catches light,
 * and finally the wear that proves it has been in the ground for two thousand
 * years.
 *
 * The edge is a single stroke with a *diagonal gradient* rather than two arcs:
 * one draw call gives a lit top-left and a shadowed bottom-right, which is the
 * entire definition of a bevel and costs nothing to keep consistent with the
 * body's own ramp.
 *
 * [lift] raises the whole block toward the light -- used for the one plot that
 * is open for digging, which is loosened and half out of its socket.
 */
internal fun DrawScope.drawStoneBlock(
    block: Rect,
    corner: CornerRadius,
    materials: DigMaterials,
    metrics: TileMetrics,
    plot: PlotCoord,
    chroma: PlotChroma?,
    lift: Float = 0f,
) {
    drawRoundRect(
        color = materials.contactShadow,
        topLeft = block.topLeft + Offset(metrics.drop, metrics.drop * ShadowFallRatio),
        size = block.size,
        cornerRadius = corner,
    )

    val bias = plotBias(plot, TonesSalt)
    // Tone jitter first, then the dust's hue, then the lift. Order matters
    // only in that the hue has to land on the varied colour rather than the
    // quarry average, or every block in a row would lean the same way.
    val crown = lerp(
        chroma.dust(materials.vary(materials.stoneCrown, bias), plot),
        materials.edgeLight,
        lift,
    )
    val foot = lerp(
        chroma.dust(materials.vary(materials.stoneFoot, bias), plot),
        materials.stone,
        lift,
    )
    drawRoundRect(
        brush = Brush.linearGradient(
            listOf(crown, foot),
            start = block.topLeft,
            end = block.bottomRight,
        ),
        topLeft = block.topLeft,
        size = block.size,
        cornerRadius = corner,
    )

    drawRoundRect(
        brush = Brush.linearGradient(
            listOf(materials.edgeLight, materials.edgeDark),
            start = block.topLeft,
            end = block.bottomRight,
        ),
        topLeft = block.topLeft,
        size = block.size,
        cornerRadius = corner,
        style = Stroke(metrics.bevel),
    )

    clipPath(Path().apply { addRoundRect(RoundRect(block, corner)) }) {
        drawWear(block, materials, metrics, plot)
    }
}

/**
 * The mosaic's courses, scored faintly into the dust lying over them.
 *
 * ### Why the covers needed this
 *
 * A cover with nothing on it is a rounded rectangle, and thirty-five of them
 * are a form. The padlocks used to fill that silence, badly -- an icon
 * repeated thirty-five times is not texture, it is a sentence shouted
 * thirty-five times. What a buried plot actually wants to say is *there is a
 * mosaic under here*, and the way to say it is to let the thing underneath
 * push its own shape up through the dirt.
 *
 * ### Why it is measured from the patch and not the block
 *
 * The lattice has to run **continuously across the whole dig**, or it is
 * thirty-five separate little grids and we are back where we started. Every
 * line is therefore placed from [patch] -- the plot's true, ungapped share
 * of the artwork, which tiles the slab exactly -- and merely *clipped* to
 * [block], which is inset by a jittered bedding and would knock each cover's
 * lattice out of step with its neighbours by a pixel or two.
 *
 * Two lines per course, a hair apart: dark, then light below-right of it.
 * That is what a groove looks like under a lamp in the upper left, and it is
 * the whole difference between scored mortar and a drawn grid.
 */
internal fun DrawScope.drawTesserae(
    patch: Rect,
    block: Rect,
    corner: CornerRadius,
    materials: DigMaterials,
    metrics: TileMetrics,
) {
    val stepX = patch.width / ChipsPerPatch
    val stepY = patch.height / ChipsPerPatch
    // Below about three hairlines a course is two touching lines and the
    // cover turns into grey mush. A very dense future grid gets plain dust
    // rather than a smear.
    if (minOf(stepX, stepY) < metrics.hairline * ChipLegibleRatio) return

    val groove = materials.edgeDark.copy(alpha = TesseraGrooveAlpha)
    val lip = materials.edgeLight.copy(alpha = TesseraLipAlpha)
    val relief = metrics.hairline

    clipPath(Path().apply { addRoundRect(RoundRect(block, corner)) }) {
        for (course in 1 until ChipsPerPatch) {
            val x = patch.left + stepX * course
            drawLine(groove, Offset(x, block.top), Offset(x, block.bottom), relief)
            drawLine(lip, Offset(x + relief, block.top), Offset(x + relief, block.bottom), relief)

            val y = patch.top + stepY * course
            drawLine(groove, Offset(block.left, y), Offset(block.right, y), relief)
            drawLine(lip, Offset(block.left, y + relief), Offset(block.right, y + relief), relief)
        }
    }
}

/**
 * Pits, quartz flecks and the occasional broken corner.
 *
 * Clipped by the caller, because the chip is deliberately drawn *past* the
 * block's outline -- a corner knocked off a stone is a straight cut across a
 * round one, and letting the clip make that cut is one triangle instead of a
 * bespoke path per corner.
 */
private fun DrawScope.drawWear(
    block: Rect,
    materials: DigMaterials,
    metrics: TileMetrics,
    plot: PlotCoord,
) {
    for (i in 0 until GrainCount) {
        val tone = plotNoise(plot, GrainToneSalt + i)
        drawCircle(
            // Half the flecks are pits and half are bright grains in the cut
            // face. One or the other alone reads as dirt on the screen.
            color = if (tone > 0.5f) materials.edgeLight.copy(alpha = GrainLightAlpha)
            else materials.edgeDark.copy(alpha = GrainDarkAlpha),
            radius = metrics.grain * (0.45f + tone),
            center = speckle(block, plot, salt = GrainSalt + i * 2, inset = GrainInset),
        )
    }

    if (plotNoise(plot, ChipSalt) > ChipChance) return
    val side = block.minDimension * ChipScale * (0.6f + plotNoise(plot, ChipSalt + 1))
    val corner = (plotNoise(plot, ChipSalt + 2) * 4f).toInt().coerceIn(0, 3)
    val at = when (corner) {
        0 -> block.topLeft
        1 -> block.topRight
        2 -> block.bottomRight
        else -> block.bottomLeft
    }
    val toward = Offset(
        x = if (corner == 0 || corner == 3) side else -side,
        y = if (corner == 0 || corner == 1) side else -side,
    )
    drawPath(
        path = Path().apply {
            moveTo(at.x + toward.x, at.y)
            lineTo(at.x, at.y + toward.y)
            lineTo(at.x - toward.x * ChipOverdraw, at.y - toward.y * ChipOverdraw)
            close()
        },
        color = materials.soilDeep.copy(alpha = ChipAlpha),
    )
}

/** A deterministic point inside [rect], kept [inset] away from its edges.
 *
 * Consumes two salts -- [salt] and `salt + 1` -- so callers must step by two,
 * or one speckle's y becomes the next one's x and the scatter lines up on a
 * diagonal.
 */
private fun speckle(rect: Rect, plot: PlotCoord, salt: Int, inset: Float): Offset {
    val span = 1f - inset * 2f
    return Offset(
        x = rect.left + rect.width * (inset + plotNoise(plot, salt) * span),
        y = rect.top + rect.height * (inset + plotNoise(plot, salt + 1) * span),
    )
}

/** How far a block's tone may wander from the quarry average, either way. */
private const val ToneJitter = 0.11f

/** How much deeper or shallower than average a block may be bedded. */
private const val BeddingJitter = 0.3f

private const val SoilShade = 0.45f
private const val SoilDustLift = 0.30f
private const val StoneCrownLift = 0.16f
// Was 0.34. The foot lerps toward *soil*, which in dark is nearly black, so
// a third of the way there took every block's lower half out of the stone
// range entirely and the slab came out the colour of wet earth rather than
// of buried masonry.
private const val StoneFootFall = 0.26f
private const val EdgeLightLift = 0.30f
private const val EdgeDarkShade = 0.35f
// Lighter than it was (0.34). The gutters are a third of their old width,
// so every block's shadow now falls on its neighbour rather than on open
// soil, and at the old weight the grid came out in a net of grey.
private const val ContactShadowAlpha = 0.24f

// The kerb's materials. Weathering is how much paler than the buried blocks
// it has gone; the rest is the same crown/foot lighting the blocks get, but
// over a wider range, because the light theme's parchment sheet is very
// nearly the colour of weathered limestone. A gently shaded band simply
// vanished into it; the thing that makes the kerb an object there is the
// drop from crown to foot and the line around the outside, not the fill.
// What is *done* with them lives in `DigKerb`.
private const val KerbWeathering = 0.20f
private const val KerbCrownLift = 0.26f
private const val KerbFootFall = 0.44f
private const val KerbMortarShade = 0.25f

/** The shadow falls slightly more down than across: the lamp is high. */
private const val ShadowFallRatio = 1.25f

/** Courses of buried mosaic scored across one plot. Stylised, not literal:
 * the real tesserae are forty to a patch and would rasterise to a grey wash. */
private const val ChipsPerPatch = 7
private const val ChipLegibleRatio = 3f
private const val TesseraGrooveAlpha = 0.13f
private const val TesseraLipAlpha = 0.09f

private const val GrainCount = 5
private const val GrainInset = 0.18f
private const val GrainLightAlpha = 0.30f
private const val GrainDarkAlpha = 0.26f

private const val SoilDustCount = 3
private const val SoilDustScale = 0.035f
private const val SoilDustAlpha = 0.5f

/** Roughly one block in six has lost a corner. More than that reads as damage. */
private const val ChipChance = 0.17f
private const val ChipScale = 0.11f
private const val ChipAlpha = 0.4f

/** Pushes the chip's third point outside the block, so the clip makes the cut. */
private const val ChipOverdraw = 0.5f


// Salts. Distinct and arbitrary; only their difference matters.
private const val TonesSalt = 3
private const val GrainSalt = 17
private const val GrainToneSalt = 101
private const val DustSalt = 211
private const val ChipSalt = 307
private const val BeddingSalt = 401
