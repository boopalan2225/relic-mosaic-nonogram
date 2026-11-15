package com.clevercorner.relic.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.theme.RelicTheme

/** Which painted backdrop a header wears. */
enum class HeaderScene {
    /** Ruins above a valley, by day or by starlight. Home only. */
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
 * How a painting is framed inside its band.
 *
 * Exists because two masters of the same scene are *painted*, not generated
 * from one template: the home banners agree on aspect ratio to within three
 * percent and still place their horizon and arches differently, so giving
 * them matching containers does not give them matching composition.
 *
 * The alternative was re-cropping the source files until they agreed. That
 * loses pixels permanently and hides the decision in a binary; this keeps
 * the masters intact and states the difference in code where it can be read
 * and tuned.
 *
 * [None] is the identity, and it is the default everywhere -- a header that
 * does not ask for a placement renders exactly as it did before this
 * existed.
 *
 * @param scale uniform zoom. Above 1.0 crops the sides; a small, deliberate
 *   side crop is acceptable, eating the arches is not.
 * @param offsetY positive moves the painting **down**.
 * @param origin the fixed point of the zoom. Bottom-centre by default,
 *   matching the band's own anchor: these scenes are built upward from
 *   their ground.
 */
@Immutable
data class ScenePlacement(
    val scale: Float = 1f,
    val offsetX: Dp = 0.dp,
    val offsetY: Dp = 0.dp,
    val origin: TransformOrigin = TransformOrigin(0.5f, 1f),
) {
    val isIdentity: Boolean
        get() = scale == 1f && offsetX == 0.dp && offsetY == 0.dp

    companion object {
        /** No adjustment. What every header gets unless it says otherwise. */
        val None = ScenePlacement()
    }
}

/**
 * A painted header band with content laid over it.
 *
 * Replaces the vertical-gradient stand-in that previously apologised for the
 * missing scenery art in a comment. One composable rather than two copies,
 * because Home and Map want the identical treatment of different paintings.
 *
 * **[ContentScale.FillWidth], never Crop.** Scaling one of these to *cover*
 * a box means eating its left and right edges -- exactly where the painter
 * put the arches and the foliage. Filling the width instead keeps every
 * composition horizontally intact, whatever height the band asks for.
 *
 * Everything is anchored to the band's **bottom**, which is where the
 * ground, the ruins and the horizon live. A painting taller than its band
 * therefore loses sky off the top, which is the one part of these scenes
 * that can be spared.
 *
 * The box sizes itself to whichever is taller, the banner or the content, so
 * a wordmark that overhangs the painting is laid *over* it rather than
 * clipped by it.
 *
 * @param bandAspect force the band to this width:height ratio instead of the
 *   painting's own, so the layout can ask for a shape the art was not cut
 *   to.
 * @param shape corner treatment. Rounded by default; Home passes a rectangle
 *   because its band bleeds to the screen edges.
 * @param fadeTo dissolve the painting's lower edge into this colour. Pass
 *   the page's own fill and the band stops being a picture pasted onto a
 *   page and becomes the top of one continuous scene. See
 *   [com.clevercorner.relic.ui.theme.LightSceneGround].
 * @param textScrim draw a left-to-right darkening wash under [content].
 *   Required wherever text sits on the painting. Both banners are dark in
 *   their text region, which is reassuring until the foliage reaches in: a
 *   cream label measures about 5:1 against the flat ground but **1.13:1**
 *   against the bright yellow leaves at the left edge, far under WCAG's 4.5.
 *   The wash restores the worst case to ~5:1 and is all but invisible
 *   against the flat ground it mostly covers.
 * @param placement reframe the painting inside the band. See
 *   [ScenePlacement]; defaults to no adjustment.
 */
@Composable
fun SceneryHeader(
    scene: HeaderScene,
    modifier: Modifier = Modifier,
    bandAspect: Float? = null,
    shape: Shape = RoundedCornerShape(SceneryCorner),
    fadeTo: Color? = null,
    textScrim: Boolean = false,
    placement: ScenePlacement = ScenePlacement.None,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .then(if (bandAspect != null) Modifier.aspectRatio(bandAspect) else Modifier)
                .align(Alignment.TopCenter)
                .clip(shape),
        ) {
            Image(
                painter = painterResource(scene.drawableFor(RelicTheme.isDark)),
                // Decorative. Every one of these sits behind a real title or
                // the wordmark, and "painting of some ruins" helps nobody.
                contentDescription = null,
                contentScale = ContentScale.FillWidth,
                // Content alignment, not layout alignment: this is what
                // decides that an overflowing painting loses its sky rather
                // than its ground.
                alignment = Alignment.BottomCenter,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    // Applied to the painting alone, never to the band: the
                    // fade, the scrim and the overlaid content all stay put
                    // while only the picture behind them moves.
                    .then(
                        if (placement.isIdentity) {
                            Modifier
                        } else {
                            Modifier.graphicsLayer {
                                scaleX = placement.scale
                                scaleY = placement.scale
                                transformOrigin = placement.origin
                                translationX = placement.offsetX.toPx()
                                translationY = placement.offsetY.toPx()
                            }
                        }
                    ),
            )

            if (fadeTo != null) {
                Box(
                    Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                GroundFadeStart to Color.Transparent,
                                1f to fadeTo,
                            )
                        )
                )
            }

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

/**
 * Where [SceneryHeader]'s ground fade begins, as a fraction of band height.
 *
 * Far enough down to leave the ruins untouched, far enough up that the
 * dissolve is gradual rather than a visible band of its own.
 */
private const val GroundFadeStart = 0.68f
