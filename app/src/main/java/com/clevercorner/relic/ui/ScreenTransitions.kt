package com.clevercorner.relic.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.navigation.NavBackStackEntry

/**
 * How one screen becomes the next: an **opaque** slide with parallax.
 *
 * ```
 * Forward  new screen slides in over the old one from the right edge, full width
 *          old screen drifts a quarter-width left underneath it
 * Back     top screen slides off to the right, full width
 *          the screen underneath drifts back in from a quarter-width left
 * ```
 *
 * ### The one rule: no alpha, ever
 *
 * There is deliberately no `fadeIn` / `fadeOut` anywhere in this file. Do not
 * add one "for smoothness".
 *
 * A fade is applied as a layer alpha over the *whole* destination, so an
 * opaque screen inside a fading layer is a translucent screen. Any fade on
 * either side of a transition therefore composites two screens on top of
 * each other -- the "previous screen visible in the background" that this
 * file exists to prevent. The previous version slid each screen by only a
 * quarter of the width *and* faded both, so the two overlapped across three
 * quarters of the display for the whole animation: a shorter crossfade, not
 * a removed one.
 *
 * This version cannot blend. navigation-compose draws the incoming entry
 * above the outgoing one on forward navigation, and below it on pop. In both
 * directions the screen on top is fully opaque (see the background in
 * `RelicNavHost`'s `screen()`), so whatever it overlaps is simply covered.
 * The quarter-width drift underneath is what makes it read as depth rather
 * than as one flat page replacing another.
 *
 * ### The duration
 *
 * 280ms with Material's standard easing. A full-width move needs slightly
 * longer than the old 220ms to read as motion rather than as a jump, and it
 * stays inside Material's 250-300ms guidance for a full-screen phone
 * transition. Per frame it costs no more than the old version did.
 *
 * ### Reduced motion
 *
 * [RelicNavHost] swaps the whole set for [None] when the system's "remove
 * animations" switch is on (WCAG 2.2 SC 2.3.3). An instant swap is also the
 * cheapest transition there is.
 */
internal object ScreenTransitions {

    /** Forward: the new screen slides in over the old one, full width. */
    val enter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        slideInHorizontally(spec()) { width -> width }
    }

    /** Forward: the old screen drifts left underneath. It is covered, so no alpha. */
    val exit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        slideOutHorizontally(spec()) { width -> -width / ParallaxFraction }
    }

    /** Back: the screen underneath drifts back from the left. */
    val popEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        slideInHorizontally(spec()) { width -> -width / ParallaxFraction }
    }

    /** Back: the top screen slides away the way it came in, revealing the one beneath. */
    val popExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        slideOutHorizontally(spec()) { width -> width }
    }

    /** No transition at all, for reduced-motion users. The swap is instant. */
    object None {
        val enter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition =
            { EnterTransition.None }
        val exit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition =
            { ExitTransition.None }
    }

    private fun <T> spec(): FiniteAnimationSpec<T> =
        tween(DurationMillis, easing = FastOutSlowInEasing)

    /** The covered screen travels a quarter of its width: enough for depth, little enough to stay calm. */
    private const val ParallaxFraction = 4

    /** See the class note. */
    private const val DurationMillis = 280
}
