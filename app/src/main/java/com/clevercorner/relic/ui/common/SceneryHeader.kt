package com.clevercorner.relic.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.theme.RelicTheme

/** Which painted backdrop a header wears. */
enum class HeaderScene {
    /** The half-excavated muse: foliage left, flat ground centre, arch right. */
    EXPEDITION,
    ;

    internal fun drawableFor(dark: Boolean): Int = when (this) {
        EXPEDITION ->
            if (dark) R.drawable.header_expedition_dark else R.drawable.header_expedition_light
    }

    /**
     * Where in the painting the band's window sits, as a `-1f..1f` bias.
     *
     * The expedition band is a 5:1 ribbon being shown through a ~3:1
     * window, so most of it is off-screen and *which* part is a
     * composition decision rather than a default. The subject -- the mosaic
     * arch and the face -- lives from about 52% to 100% of the painting's
     * width, so the window leans hard right. Leaning *all* the way right
     * drags the pink blossoms at 97% into frame; stopping short of it left
     * the face sliced in half by the edge of the glass, which is how this
     * number ended up measured on a device rather than guessed.
     *
     * The dark file is 4.51:1 against the light file's 5.02:1, so at the
     * same band height it already shows a wider slice and needs slightly
     * less of a lean to frame the same subject.
     */
    internal fun focusFor(dark: Boolean): Float = when (this) {
        EXPEDITION -> if (dark) 0.76f else 0.80f
    }
}

/**
 * A painted band of fixed height with content laid over it.
 *
 * The painting is **cropped and zoomed into**, not fitted: it is drawn at
 * `ContentScale.Crop` with a per-scene horizontal bias, so the band shows a
 * tall window onto part of a very wide painting. Overflow is the point.
 *
 * > The crop and the bias both belong to the `Image`, inside its own paint
 * > modifier. They may **not** be reimplemented as a `graphicsLayer` or
 * > `offset` on the outside: `Image` applies `clipToBounds()` *before*
 * > `paint()`, so an outside transform slides an already-cropped rectangle
 * > around and leaves a hole where it came from. This cost four rounds on
 * > the Home header; it is not a matter of taste.
 *
 * @param height the band's height. Computed by the caller, which is the only
 *   scope that knows how wide the screen is and how much of it this band has
 *   been given.
 * @param textScrim draw a left-to-right darkening wash under [content].
 *   Required wherever text sits on the painting. The band is dark in its text
 *   region, which is reassuring until the foliage reaches in: a cream label
 *   measures about 5:1 against the flat ground but **1.13:1** against the
 *   bright yellow leaves at the left edge, far under WCAG's 4.5. The wash
 *   restores the worst case to ~5:1 and is all but invisible against the flat
 *   ground it mostly covers.
 */
@Composable
fun SceneryHeader(
    scene: HeaderScene,
    height: Dp,
    modifier: Modifier = Modifier,
    textScrim: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val dark = RelicTheme.isDark

    Box(
        modifier
            .fillMaxWidth()
            .height(height),
    ) {
        Image(
            painter = painterResource(scene.drawableFor(dark)),
            // Decorative. Every one of these sits behind a real title, and
            // "painting of some ruins" helps nobody.
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = BiasAlignment(
                horizontalBias = scene.focusFor(dark),
                verticalBias = 0f,
            ),
            modifier = Modifier.matchParentSize(),
        )

        if (textScrim) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            0f to Color.Black.copy(alpha = ScrimAlpha),
                            0.78f to Color.Transparent,
                        )
                    )
            )
        }

        content()
    }
}

/** How dark the text wash gets at its strongest, left-hand end. */
private const val ScrimAlpha = 0.55f
