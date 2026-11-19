package com.clevercorner.relic.ui.map

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.domain.art.SourceSize
import com.clevercorner.relic.ui.art.ArtPlacement
import com.clevercorner.relic.ui.art.fitArtwork

/**
 * Where the dig sits inside its frame -- the geometry everything on the slab
 * is measured from, including the tap targets. What the frame *looks* like
 * is `StoneFrame`; this file only says how much room it takes.
 */

/**
 * How wide the frame around the dig is, in pixels: its band thickness.
 *
 * A fraction of the *canvas*, not of a tile: the frame is the same course of
 * stone whether the grid inside it is 4x6 or 6x6, and scaling it off tile
 * size would give a coarse grid a thicker wall. About 5% is where the corner
 * leaves reach a little under a tile into the dig; a thicker frame makes
 * them cover whole plots.
 *
 * A [Density] extension rather than a `DrawScope` one so the tap handler can
 * ask the same question the painter does -- see [digPlacement].
 */
internal fun Density.digKerbWidth(area: Size): Float =
    (area.minDimension * KerbFraction).coerceIn(14.dp.toPx(), 22.dp.toPx())

/**
 * Where the artwork sits inside a dig walled by a frame of [kerb] pixels.
 *
 * Exists so that exactly one piece of arithmetic answers "where is the dig".
 * The painter and the tap handler used to call `fitArtwork` separately with
 * the same arguments, which was fine right up until one of them got an inset
 * and the other did not -- at which point every tap lands on the plot next
 * door and nothing on screen says why.
 *
 * `fitArtwork` centres within the area it is handed; pushing the origin back
 * out by the same inset leaves the picture centred in the full canvas with
 * the wall's thickness to spare on every side.
 */
internal fun digPlacement(source: SourceSize, area: Size, kerb: Float): ArtPlacement =
    fitArtwork(source, Size(area.width - kerb * 2f, area.height - kerb * 2f))
        .let { it.copy(origin = it.origin + Offset(kerb, kerb)) }

/** Share of the canvas's shorter side the frame's band takes. */
private const val KerbFraction = 0.05f
