package com.clevercorner.relic.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import com.clevercorner.relic.data.art.ArtImageCache
import com.clevercorner.relic.domain.model.ArtAsset
import com.clevercorner.relic.ui.art.drawArtwork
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
 */
@Composable
fun ArtworkFitted(
    image: ImageBitmap?,
    asset: ArtAsset,
    placeholder: Color,
    modifier: Modifier = Modifier,
    shape: Shape? = null,
) {
    val shaped = if (shape != null) modifier.clip(shape) else modifier
    Box(shaped.background(placeholder)) {
        if (image != null) {
            Canvas(Modifier.fillMaxSize()) {
                val placement = fitArtwork(asset.size, Size(size.width, size.height))
                clipRect { drawArtwork(image, placement) }
            }
        }
    }
}
