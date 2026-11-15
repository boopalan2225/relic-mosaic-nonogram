package com.clevercorner.relic.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The gold rule shared by every framed object on Home: the hero card, the
 * expedition artwork inside it, the CTA pill and the two shortcut doors.
 *
 * It is a **gradient**, as the concept paints it -- light catching the
 * top-left of a metal rule and falling away to bronze at the bottom-right.
 * A flat gold outline is the single thing that most makes these cards look
 * like software instead of an object, and five call sites each building
 * their own `linearGradient` is how the lighting ends up coming from five
 * different directions.
 *
 * Diagonal rather than vertical, so the light has a *source*. The same
 * direction for every frame on the screen, so they all agree where it is.
 */
@Composable
@ReadOnlyComposable
internal fun goldFrame(): Brush {
    val colors = RelicTheme.colors
    return Brush.linearGradient(
        0f to colors.heroFrameHighlight,
        0.5f to colors.heroFrame,
        1f to colors.heroFrameDeep,
    )
}

/**
 * The faint inner rule that sits just inside [goldFrame].
 *
 * What makes a frame read as tooled rather than merely outlined: a bright
 * edge, a hair of shadow, then the content. Low alpha on purpose -- it is
 * a highlight, not a second border.
 */
@Composable
@ReadOnlyComposable
internal fun innerHighlight(): Brush {
    val colors = RelicTheme.colors
    return Brush.linearGradient(
        0f to colors.heroFrameHighlight.copy(alpha = InnerRuleAlpha),
        1f to colors.heroFrameDeep.copy(alpha = InnerRuleAlpha * 0.6f),
    )
}

/**
 * Corner radius shared by the three framed squares -- the expedition
 * artwork and the two doors.
 *
 * Generous, and more so than it first was: the concept's cards are soft
 * objects, and at 14-18dp they were reading as mildly rounded rectangles
 * rather than the pebble-smooth tiles the art shows. One constant so the
 * artwork and the doors cannot drift apart.
 */
internal val SquareCorner = 26.dp

/** Radius of the hero card itself. Larger object, proportionally softer. */
internal val HeroCardCorner = 30.dp

/** Weight of the outer gold rule. */
internal val FrameWidth = 2.dp

/** Weight of the inner highlight, and how far inside the outer rule it sits. */
internal val InnerRuleWidth = 1.dp
internal val FrameInset = 5.dp

/** Opacity of the inner highlight at its brightest end. */
internal const val InnerRuleAlpha = 0.45f
