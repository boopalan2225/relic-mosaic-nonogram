package com.clevercorner.relic.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.ui.theme.RelicColors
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
internal fun goldFrame(): Brush {
    val colors = RelicTheme.colors
    return remember(colors) {
        Brush.linearGradient(
        0f to colors.heroFrameHighlight,
        0.5f to colors.heroFrame,
        1f to colors.heroFrameDeep,
    )
    }
}

/**
 * The faint inner rule that sits just inside [goldFrame].
 *
 * What makes a frame read as tooled rather than merely outlined: a bright
 * edge, a hair of shadow, then the content. Low alpha on purpose -- it is
 * a highlight, not a second border.
 */
@Composable
internal fun innerHighlight(): Brush {
    val colors = RelicTheme.colors
    return remember(colors) {
        Brush.linearGradient(
        0f to colors.heroFrameHighlight.copy(alpha = InnerRuleAlpha),
        1f to colors.heroFrameDeep.copy(alpha = InnerRuleAlpha * 0.6f),
    )
    }
}

/**
 * The material every framed object on Home is cut from: the hero card, the
 * two doors and the settings pill.
 *
 * A flat fill is what made these read as panels rather than objects, and in
 * dark mode it also made them read as the *wrong* object -- a green card on
 * a blue screen, the only thing on Home outside the scenery's colour
 * family. The dark ramp therefore opens in the header's blue and resolves
 * into the brand's teal, which is the move the shortcut doors already made
 * behind their artwork and the reason those were the one part of the screen
 * that already sat right.
 *
 * Light stays warm end to end. The same gesture in parchment is a bruise.
 *
 * Vertical rather than diagonal, unlike [goldFrame]: this is the fall of
 * light across a broad surface, not a highlight running along a rule.
 *
 * The CTA pill is cut from this too, so the button and the doors are
 * visibly the same object at different sizes. It still finds its edge
 * despite sitting *on* this gradient rather than on the page: the pill
 * runs its own full ramp over its own height, so its crown lands 1.16:1
 * against the card beneath it -- near enough the 1.3:1 the doors get
 * against the page -- and the gold rule carries the rest at 7.6:1.
 *
 * @param enabled when false the whole ramp recedes toward the surface
 *   behind it. A locked expedition should look unavailable, not undrawn,
 *   so the gold rule and the label stay put while only the fill retreats.
 */
@Composable
internal fun heroSurfaceGradient(enabled: Boolean = true): Brush {
    val colors = RelicTheme.colors
    return remember(colors, enabled) {
        val alpha = if (enabled) 1f else DisabledFillAlpha
        Brush.verticalGradient(
            0f to colors.heroSurfaceHighlight.copy(alpha = alpha),
            0.45f to colors.heroSurface.copy(alpha = alpha),
            1f to colors.heroSurfaceDeep.copy(alpha = alpha),
        )
    }
}

/**
 * The action teal, as a lit rim falling into deep water.
 *
 * Named for the job rather than the component: the CTA *button* is cut
 * from [heroSurfaceGradient] so that it matches the doors, which leaves
 * this ramp carrying the progress bar's fill -- the one place on Home that
 * still wants a colour shouting "this is the affirmative thing".
 *
 * The bright stop is held to the top 18%, which matters wherever this ends
 * up under text: the label of anything using it must sit at or below
 * [RelicColors.heroCta], the stop carrying the 4.5:1 guarantee.
 */
@Composable
internal fun heroAccentGradient(): Brush {
    val colors = RelicTheme.colors
    return remember(colors) {
        Brush.verticalGradient(
        0f to colors.heroCtaHighlight,
        0.18f to colors.heroCta,
        1f to colors.heroCtaDeep,
    )
    }
}

/**
 * The gold rule family, as a vertical fill instead of [goldFrame]'s diagonal
 * rule.
 *
 * Exists for one job: [com.clevercorner.relic.ui.common.ProgressTrack]'s
 * fill, wherever it sits on top of [heroSurfaceGradient] rather than a flat
 * page background. [heroAccentGradient] (the CTA teal) is the right fill on
 * parchment or a flat surface, where it is the one note of colour in the
 * room -- but on the hero card itself the two gradients share almost the
 * same dark-teal luminance range in dark mode (`DarkHeroCta` 0x0E626D on
 * `DarkHeroSurface` 0x10404A measures under 1.3:1), so a teal bar on a teal
 * card reads as no bar at all. Gold already carries the hero card's own
 * frame and ribbon at 6.8:1+ in both themes, so it is the fill that
 * actually shows up where the CTA gradient disappears.
 */
@Composable
internal fun heroFrameGradient(): Brush {
    val colors = RelicTheme.colors
    return remember(colors) {
        Brush.verticalGradient(
        0f to colors.heroFrameHighlight,
        0.18f to colors.heroFrame,
        1f to colors.heroFrameDeep,
    )
    }
}

/** How far a fill recedes when its action is unavailable. */
private const val DisabledFillAlpha = 0.35f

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
