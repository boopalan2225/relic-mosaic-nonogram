package com.clevercorner.relic.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import com.clevercorner.relic.R
import com.clevercorner.relic.data.art.rememberChromePainter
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
 * @param height the band's **minimum** height. Computed by the caller, which
 *   is the only scope that knows how wide the screen is and how much of it
 *   this band has been given. A minimum rather than a fixed height because
 *   the caller cannot know how tall its own chrome will be: a two-line title
 *   and a subtitle on a [Nameplate], at a large font size, is taller than
 *   any painted ratio that suits a small phone, and a fixed band simply cut
 *   the plate off. Now the band grows to fit, and [content] is centred in it
 *   -- so when nothing overflows, nothing moves. [content] must therefore
 *   size itself (`fillMaxWidth()`, not `fillMaxSize()`).
 * @param bottomFade the colour the painting dissolves into at its foot, or
 *   null to end it on a hard edge. Opt-in rather than always-on because
 *   this band is shared: a header that meets a plinth of a known colour
 *   wants the dissolve, and one that meets a torn parchment sheet already
 *   has an edge treatment of its own.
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
    bottomFade: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val dark = RelicTheme.isDark

    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = height),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = rememberChromePainter(scene.drawableFor(dark)),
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

        // Drawn after the scrim and before the content: this is the
        // painting ending, not a veil over the chrome standing on it.
        bottomFade?.let { fade ->
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            FadeStart to Color.Transparent,
                            1f to fade,
                        )
                    )
            )
        }

        content()
    }
}

/** How dark the text wash gets at its strongest, left-hand end. */
private const val ScrimAlpha = 0.55f

/**
 * Where [SceneryHeader]'s bottom dissolve begins, as a fraction of the
 * band's height.
 *
 * Late: the painting is the subject and a fade that starts halfway up is
 * a fade over the subject. This one only touches the ground at the foot
 * of the frame, which is the part that has to meet the plinth.
 */
private const val FadeStart = 0.68f

/**
 * How tall a painted band should be for the width it has been given.
 *
 * Shared by every band rather than re-guessed per screen: the clamps are
 * the interesting part and they are a property of *the painting*, not of
 * the screen showing it. Without the ceiling a tablet gets a billboard;
 * without the floor a small phone squeezes the band until the chrome
 * standing on it overlaps whatever is written below.
 *
 * Callers add their own insets. A band that bleeds behind the status bar
 * needs the painted ratio *plus* that strip, and one drawn inside the safe
 * area does not — which is exactly the kind of thing that cannot be
 * decided here.
 */
fun paintedBandHeight(width: Dp, aspect: Float, min: Dp, max: Dp): Dp =
    (width / aspect).coerceIn(min, max)
