package com.clevercorner.relic.ui.daily

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.data.art.ArtImageCache
import com.clevercorner.relic.domain.art.UvRect
import com.clevercorner.relic.domain.daily.ChallengeKind
import com.clevercorner.relic.domain.model.ArtAsset
import com.clevercorner.relic.ui.art.cropArtwork
import com.clevercorner.relic.ui.art.drawArtwork
import com.clevercorner.relic.ui.common.rememberThumbnail
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * A framed preview of a composition crop: the existing lightweight
 * thumbnail, cut to the same window the board uses (section 20), so the
 * player knows what they are uncovering without decoding the full painting.
 */
@Composable
internal fun CompositionThumbnail(
    cache: ArtImageCache,
    art: ArtAsset,
    crop: UvRect,
    subject: String,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(6.dp)
    // Decode wide enough that the crop, not the whole painting, fills the box.
    val widthPx = with(LocalDensity.current) { (size.toPx() / crop.width).toInt() }
    val thumbnail by rememberThumbnail(cache, art, widthPx)

    Canvas(
        modifier
            .size(size)
            .clip(shape)
            .border(1.dp, RelicTheme.colors.gold, shape)
            .semantics { contentDescription = subject },
    ) {
        val image = thumbnail ?: return@Canvas
        val target = Rect(0f, 0f, this.size.width, this.size.height)
        clipRect { drawArtwork(image, cropArtwork(art.size, crop, target)) }
    }
}

@Composable
internal fun ChallengeKind.label(): String = stringResource(
    when (this) {
        ChallengeKind.RESTORATION -> R.string.daily_kind_restoration
        ChallengeKind.SEALED_DISCOVERY -> R.string.daily_kind_sealed
        ChallengeKind.LOST_RECORDS -> R.string.daily_kind_lost
    }
)
