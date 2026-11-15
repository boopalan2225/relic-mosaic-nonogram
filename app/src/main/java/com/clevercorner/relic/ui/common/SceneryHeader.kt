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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.theme.RelicTheme

/** Which painted backdrop a header wears. */
enum class HeaderScene {
    /** The half-excavated muse, with room on the left for a title. */
    EXPEDITION,
    ;

    internal fun drawableFor(dark: Boolean): Int = when (this) {
        EXPEDITION ->
            if (dark) R.drawable.header_expedition_dark else R.drawable.header_expedition_light
    }
}

/**
 * A painted header band with content laid over it.
 *
 * **The painting is never cropped.** It is drawn at the screen's full width
 * and whatever height its own ratio asks for, and the band is exactly that
 * tall. Anything else means deciding which part of someone's painting to
 * throw away, and this component is not in a position to decide that.
 *
 * Home used to pass a fixed `bandAspect` here and let the picture overflow,
 * with a transform to choose the visible slice. That could never have
 * worked: `Image` applies `clipToBounds()` *before* its paint modifier, so
 * the painting is cropped to the band first and any `graphicsLayer` on the
 * outside then slides the already-cropped result around, leaving a gap
 * where it came from. Home now composes its scenery directly and this
 * component is the simpler thing it always should have been.
 *
 * @param shape corner treatment.
 * @param textScrim draw a left-to-right darkening wash under [content].
 *   Required wherever text sits on the painting. The banner is dark in its
 *   text region, which is reassuring until the foliage reaches in: a cream
 *   label measures about 5:1 against the flat ground but **1.13:1** against
 *   the bright yellow leaves at the left edge, far under WCAG's 4.5. The
 *   wash restores the worst case to ~5:1 and is all but invisible against
 *   the flat ground it mostly covers.
 */
@Composable
fun SceneryHeader(
    scene: HeaderScene,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(SceneryCorner),
    textScrim: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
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
                // Full width, natural height. The band takes its size from
                // the painting rather than the other way round.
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
