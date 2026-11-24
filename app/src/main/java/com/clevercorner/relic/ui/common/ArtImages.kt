package com.clevercorner.relic.ui.common

import androidx.compose.animation.core.LinearEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Canvas
import com.clevercorner.relic.data.art.ArtImageCache
import com.clevercorner.relic.domain.model.ArtAsset
import com.clevercorner.relic.ui.art.drawArtwork
import com.clevercorner.relic.ui.art.drawExcavation
import com.clevercorner.relic.ui.art.excavationFilter
import com.clevercorner.relic.ui.art.fitArtwork

/**
 * Loads a thumbnail for list and card use.
 *
 * Returns null until decoded. Callers draw a placeholder rather than a
 * spinner — six cards each spinning is visual noise, and the cards have a
 * shape worth showing straight away.
 */
@Composable
fun rememberThumbnail(
    cache: ArtImageCache,
    asset: ArtAsset?,
    targetWidthPx: Int,
): State<ImageBitmap?> = produceState<ImageBitmap?>(null, asset?.id, targetWidthPx) {
    if (asset == null) return@produceState
    if (targetWidthPx <= 0) return@produceState
    value = runCatching { cache.thumbnail(asset, targetWidthPx) }.getOrNull()}

/** Loads the full-resolution artwork. At most one is resident; see [ArtImageCache]. */
@Composable
fun rememberFullArtwork(
    cache: ArtImageCache,
    asset: ArtAsset,
): State<ImageBitmap?> = produceState<ImageBitmap?>(null, asset.id) {
    value = runCatching { cache.fullArtwork(asset) }.getOrNull()
}

/**
 * Draws an artwork fitted inside its box, letterboxed rather than cropped.
 *
 * Section 3 allows thumbnails to letterbox but requires portrait and wide
 * artworks to stay whole. The expeditions range from 2:3 to 6:5, so a
 * centre-crop would quietly behead the Egyptian queen.
 *
 * The letterbox bars are transparent, so they take the colour of whatever
 * the card is made of rather than a fill of their own -- a navy bar beside
 * a portrait on a teal card (or the reverse in light) looked like a
 * rendering fault, not a mat.
 *
 * @param placeholder painted inside the painting's own bounds only: before
 *   the bitmap decodes, and behind it afterwards.
 * @param revealed how much of the artwork has been dug up, 0 (buried under
 *   dust, dark and linen) to 1 (as painted). See `ExcavationReveal`. A
 *   lambda, not a float, so an animation can drive it and be read at draw
 *   time: a float here would recompose the caller's whole screen on every
 *   frame of the unwrapping. The default is fully revealed, which is exactly
 *   the old behaviour, so a call site that has not thought about excavation
 *   never gets a veil it did not ask for.
 */
@Composable
fun ArtworkFitted(
    image: ImageBitmap?,
    asset: ArtAsset,
    placeholder: Color,
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    revealed: () -> Float = FullyRevealed,
) {
val shaped = if (shape != null) modifier.clip(shape) else modifier
    val torch = rememberTorchFlicker(revealed)
    // No background on the box: the bars a portrait or wide painting leaves
    // are *not* part of the picture, so they show whatever the card behind
    // is made of. The placeholder is painted inside the painting's own
    // bounds, below -- which is also where it belongs before the bitmap
    // has decoded, so the card still has a shape to show.
    Canvas(shaped) {
        val placement = fitArtwork(asset.size, Size(size.width, size.height))
        drawRect(placeholder, topLeft = placement.bounds.topLeft, size = placement.bounds.size)
        if (image != null) {
            val progress = revealed()
            clipRect {
                drawArtwork(image, placement, colorFilter = excavationFilter(progress))
                drawExcavation(placement.bounds, progress, torch.value)
            }
        }
    }
}

private val FullyRevealed: () -> Float = { 1f }

/**
 * How wide to decode the art of something the player has not unlocked yet.
 *
 * A locked card used to be blurred with `Modifier.blur`, a live GPU
 * `RenderEffect`. On a mid-range phone (measured on a Galaxy M31s) a few of
 * those on the expedition map kept it re-rendering about 47 frames a second
 * at ~34 ms each, 99% of them janky, against 11 frames with the blur removed.
 * The blur also did nothing below API 31, which is why a veil sits over it.
 *
 * A bitmap this small, scaled up to card size with the canvas's bilinear
 * filter, is already soft. It is the same "you can tell there is a painting
 * and not what it shows" effect, done once at decode time instead of sixty
 * times a second, and it works on every Android version. Being small, it is
 * also a few KB rather than a few hundred.
 */
const val LockedThumbnailWidthPx = 40

/**
 * The lamp's brightness: steady at 1, dipping slightly once per ambient beat.
 *
 * Only an artwork that is still being dug up gets a lamp at all. Without
 * that, every finished card in the Museum would run an animation whose draw
 * does nothing, and an idle screen would keep the GPU awake for it -- which
 * is the thing `rememberAmbientPulse` exists to prevent.
 *
 * The "still excavating?" question is asked once per `revealed` lambda and
 * **outside observation** on purpose. Reading it normally would subscribe
 * this composition to the finale's animation, and the whole point of the
 * lambda is that only the draw phase ever sees those frames. A static card's
 * lambda changes identity when its progress does, so it is re-asked exactly
 * when it should be.
 */
@Composable
private fun rememberTorchFlicker(revealed: () -> Float): State<Float> {
    val excavating = remember(revealed) { Snapshot.withoutReadObservation { revealed() } < 1f }
    return rememberAmbientPulse(
        periodMillis = TorchPeriodMillis,
        label = "torch",
        active = excavating,
        from = 1f,
        to = 0f,
        easing = LinearEasing,
        // The bright end: a torch parked dim reads as a bug, not as stillness.
        rest = 1f,
        burstCycles = 1,
    )
}

private const val TorchPeriodMillis = 900
