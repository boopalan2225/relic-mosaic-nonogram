package com.clevercorner.relic.ui.map

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.domain.art.SourceSize
import com.clevercorner.relic.ui.art.ArtPlacement
import com.clevercorner.relic.ui.art.fitArtwork

/**
 * The wall around the dig, and where the dig sits inside it.
 *
 * Split out of `ExcavationMaterials` because it answers a different
 * question. That file is about what one *plot* is made of; this one is
 * about the edge of the whole excavation -- the geometry everything else on
 * the slab is measured from, including the tap targets.
 */

/**
 * How wide the kerb around the dig is, in pixels.
 *
 * A fraction of the *canvas*, not of a tile, and the distinction is worth
 * keeping: the kerb is the lip of the trench, so it is the same course of
 * stone whether the grid inside it is 4x6 or 6x6. Scaling it off tile size
 * would give a coarse grid a thicker wall, which is not a thing anyone who
 * has dug a hole would recognise.
 *
 * A [Density] extension rather than a `DrawScope` one so the tap handler can
 * ask the same question the painter does -- see [digPlacement].
 */
internal fun Density.digKerbWidth(area: Size): Float =
    (area.minDimension * KerbFraction).coerceIn(10.dp.toPx(), 22.dp.toPx())

/**
 * Where the artwork sits inside a dig walled by a kerb of [kerb] pixels.
 *
 * Exists so that exactly one piece of arithmetic answers "where is the
 * dig". The painter and the tap handler used to call `fitArtwork` separately
 * with the same arguments, which was fine right up until one of them got an
 * inset and the other did not -- at which point every tap lands on the plot
 * next door and nothing on screen says why.
 *
 * `fitArtwork` centres within the area it is handed; pushing the origin back
 * out by the same inset leaves the picture centred in the full canvas with
 * the wall's thickness to spare on every side.
 */
internal fun digPlacement(source: SourceSize, area: Size, kerb: Float): ArtPlacement =
    fitArtwork(source, Size(area.width - kerb * 2f, area.height - kerb * 2f))
        .let { it.copy(origin = it.origin + Offset(kerb, kerb)) }

/**
 * The kerb: a course of weathered blocks set around the lip of the trench,
 * with the dig sunk inside it.
 *
 * This is what turns the slab from a widget into a place. A rounded
 * rectangle of tiles floating on parchment has no edge and therefore no
 * depth -- it is a control. The same tiles held inside a wall of cut stone
 * that casts a shadow down onto them are at the bottom of something.
 *
 * Four passes: the band, its joints, the shadow the wall throws into the
 * hole, and the line that keeps the whole object off the parchment behind
 * it. The joint pass is clipped to the band, so the mortar cannot wander
 * into the dig or past the rounded corners.
 *
 * It is deliberately *not* a border stroke on the slab path. A stroke is
 * one colour on both of its edges; a kerb is lit on top and shaded where it
 * drops away, and that difference is the entire illusion.
 */
internal fun DrawScope.drawDigKerb(
    dig: Rect,
    width: Float,
    innerCorner: Float,
    materials: DigMaterials,
) {
    val outerCorner = CornerRadius(innerCorner + width)
    val outer = dig.inflate(width)
    val band = Path().apply {
        op(
            path1 = Path().apply { addRoundRect(RoundRect(outer, outerCorner)) },
            path2 = Path().apply { addRoundRect(RoundRect(dig, CornerRadius(innerCorner))) },
            operation = PathOperation.Difference,
        )
    }

    drawPath(
        path = band,
        brush = Brush.linearGradient(
            listOf(materials.kerbCrown, materials.kerbFoot),
            start = outer.topLeft,
            end = outer.bottomRight,
        ),
    )

    val stone = width * KerbStoneRatio
    val thickness = (width * KerbJointRatio).coerceAtLeast(1f)
    clipPath(band) {
        // Four runs, one helper. The `across` vector always points from the
        // outer edge toward the dig, so every joint is drawn in the same
        // direction and none of them has to know which side it is on.
        drawKerbJoints(outer.topLeft, outer.topRight, Offset(0f, width), stone, 0, materials, thickness)
        drawKerbJoints(outer.bottomLeft, outer.bottomRight, Offset(0f, -width), stone, 1, materials, thickness)
        drawKerbJoints(outer.topLeft, outer.bottomLeft, Offset(width, 0f), stone, 2, materials, thickness)
        drawKerbJoints(outer.topRight, outer.bottomRight, Offset(-width, 0f), stone, 3, materials, thickness)
    }

    // One stroke doing two jobs, which is why it is centred on the dig's
    // own edge: the half that falls inside is the shadow the wall throws
    // onto the excavation, and the half that falls outside is the kerb's
    // inner face turning away from the light.
    drawRoundRect(
        color = materials.soilDeep.copy(alpha = KerbLipAlpha),
        topLeft = dig.topLeft,
        size = dig.size,
        cornerRadius = CornerRadius(innerCorner),
        style = Stroke(width * KerbLipRatio),
    )

    drawPath(
        path = Path().apply { addRoundRect(RoundRect(outer, outerCorner)) },
        color = materials.soilDeep.copy(alpha = KerbRimAlpha),
        style = Stroke(thickness * KerbRimScale),
    )
}

/**
 * The mortar joints along one run of kerb.
 *
 * Spacing is jittered off [hashNoise] rather than divided evenly, for the
 * reason the blocks are: an even division is a ruler, and nobody lays a
 * ruler's worth of identical stones. [seed] separates the four runs so the
 * corners do not come out symmetrical.
 */
private fun DrawScope.drawKerbJoints(
    start: Offset,
    end: Offset,
    across: Offset,
    stone: Float,
    seed: Int,
    materials: DigMaterials,
    thickness: Float,
) {
    val run = (end - start).getDistance()
    if (run <= 0f || stone <= 0f) return
    val step = Offset((end.x - start.x) / run, (end.y - start.y) / run)
    val mortar = materials.kerbMortar.copy(alpha = KerbMortarAlpha)

    var travelled = stone * KerbJointJitterFloor
    var index = 0
    while (travelled < run) {
        val at = start + step * travelled
        drawLine(mortar, at, at + across, thickness)
        travelled += stone * (KerbJointJitterFloor + hashNoise(seed, index, KerbSalt) * KerbJointJitter)
        index++
    }
}

/** Share of the canvas's shorter side the wall takes, clamped at both ends. */
private const val KerbFraction = 0.045f

private const val KerbMortarAlpha = 0.38f

/** Nominal block length along the run, as a multiple of the band's width. */
private const val KerbStoneRatio = 1.5f
private const val KerbJointRatio = 0.07f
private const val KerbJointJitterFloor = 0.7f
private const val KerbJointJitter = 0.7f
private const val KerbLipAlpha = 0.5f
private const val KerbLipRatio = 0.3f
private const val KerbRimAlpha = 0.55f

/** The outside line is heavier than a mortar joint: it is the silhouette. */
private const val KerbRimScale = 1.8f

/** Distinct and arbitrary; only its difference from the other salts matters. */
private const val KerbSalt = 509
