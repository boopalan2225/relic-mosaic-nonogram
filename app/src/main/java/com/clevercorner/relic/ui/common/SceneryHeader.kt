package com.clevercorner.relic.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.theme.RelicTheme

/** Which painted backdrop a header wears. */
enum class HeaderScene {
    /** Sunlit (or moonlit) ruins overlooking the bay. Home only. */
    HOME,

    /** The half-excavated muse, with room on the left for a title. */
    EXPEDITION,
    ;

    internal fun drawableFor(dark: Boolean): Int = when (this) {
        HOME -> if (dark) R.drawable.header_home_dark else R.drawable.header_home_light
        EXPEDITION ->
            if (dark) R.drawable.header_expedition_dark else R.drawable.header_expedition_light
    }
}

/**
 * A painted header band with content laid over it.
 *
 * Replaces the vertical-gradient stand-in that previously apologised for the
 * missing scenery art in a comment. One composable rather than two copies,
 * because Home and Map want the identical treatment of different paintings.
 *
 * **[ContentScale.FillWidth], never Crop.** These banners are roughly 4.7:1.
 * Cropping one to a shorter box scales it to *cover*, which on an image that
 * wide means eating the left and right thirds -- exactly where the painter
 * put the foliage and the mosaic. Filling the width and letting the height
 * follow the intrinsic ratio keeps every composition intact, and costs only
 * that the light and dark banners differ in height by a percent or two
 * (they are painted separately, not generated from one template).
 *
 * The box sizes itself to whichever is taller, the banner or the content, so
 * a wordmark that overhangs the painting is laid *over* it rather than
 * clipped by it.
 *
 * @param textScrim draw a left-to-right darkening wash under [content].
 *   Required wherever text sits on the painting. Both banners are dark in
 *   their text region, which is reassuring until the foliage reaches in: a
 *   cream label measures about 5:1 against the flat ground but **1.13:1**
 *   against the bright yellow leaves at the left edge, far under WCAG's 4.5.
 *   The wash restores the worst case to ~5:1 and is all but invisible
 *   against the flat ground it mostly covers.
 */
@Composable
fun SceneryHeader(
    scene: HeaderScene,
    modifier: Modifier = Modifier,
    textScrim: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(SceneryCorner)

    Box(modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .clip(shape),
        ) {
            Image(
                painter = painterResource(scene.drawableFor(RelicTheme.isDark)),
                // Decorative. Every one of these sits behind a real title or
                // the wordmark, and "painting of some ruins" helps nobody.
                contentDescription = null,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier.fillMaxWidth(),
            )
            if (textScrim) {
                Box(
                    Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                0f to Color.Black.copy(alpha = 0.55f),
                                0.6f to Color.Transparent,
                            )
                        )
                )
            }
        }

        content()
    }
}

/** Corner rounding shared by every painted band, so light and dark agree. */
private val SceneryCorner = 16.dp
