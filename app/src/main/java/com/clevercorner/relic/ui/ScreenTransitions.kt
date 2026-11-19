package com.clevercorner.relic.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.navigation.NavBackStackEntry

/**
 * How one screen becomes the next.
 *
 * ### Why this file exists at all
 *
 * `NavHost` has defaults, and nobody had overridden them. They are:
 *
 * ```kotlin
 * enterTransition = { fadeIn(animationSpec = tween(700)) }
 * exitTransition  = { fadeOut(animationSpec = tween(700)) }
 * ```
 *
 * A **700 millisecond alpha crossfade**, during which both destinations are
 * composed, measured, laid out and drawn at the same time. That is the
 * "trace of the previous screen in the background" -- it was never a bug in
 * any screen, it was the default nobody chose.
 *
 * ### Why a slide and not a shorter fade
 *
 * A crossfade is the one transition where the outgoing screen is *literally
 * translucent over the incoming one*. Shortening it to 200ms would make the
 * ghost brief rather than absent. A slide moves the old screen out of the
 * way instead, so at no point are two screens blended -- and because each
 * screen root paints an opaque background, there is nothing to see through.
 *
 * The axis carries meaning too: forward navigation pushes left, Back pulls
 * right. The crossfade said nothing about direction, so every screen change
 * felt like the same undifferentiated dissolve.
 *
 * ### The duration
 *
 * [DurationMillis] is 220ms, not 700. Long enough to read as motion, short
 * enough that the overlap costs one or two frames of double work rather
 * than forty. Material's own guidance for a full-screen transition on a
 * phone is 195-300ms; 700 was never in that range.
 *
 * ### Reduced motion
 *
 * [RelicNavHost] swaps the whole set for [None] when the system's "remove
 * animations" switch is on. `Motion.kt` already gates every decorative
 * animation in the app on that setting; navigation was the one place still
 * ignoring it, which is both an accessibility gap (WCAG 2.2 SC 2.3.3) and,
 * incidentally, the cheapest possible transition.
 */
internal object ScreenTransitions {

    /** Forward: the new screen arrives from the right. */
    val enter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        slideInHorizontally(spec()) { width -> width / SlideFraction } + fadeIn(spec())
    }

    /** Forward: the old screen steps aside to the left. */
    val exit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        slideOutHorizontally(spec()) { width -> -width / SlideFraction } + fadeOut(spec())
    }

    /** Back: the screen underneath comes forward from the left. */
    val popEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        slideInHorizontally(spec()) { width -> -width / SlideFraction } + fadeIn(spec())
    }

    /** Back: the screen being left exits to the right, the way it came in. */
    val popExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        slideOutHorizontally(spec()) { width -> width / SlideFraction } + fadeOut(spec())
    }

    /**
     * No transition at all, for reduced-motion users.
     *
     * `EnterTransition.None` / `ExitTransition.None` really is nothing --
     * the swap is instant, which is both what the setting asks for and
     * strictly the fastest thing this app can do.
     */
    object None {
        val enter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition =
            { EnterTransition.None }
        val exit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition =
            { ExitTransition.None }
    }

    private fun <T> spec(): FiniteAnimationSpec<T> = tween(DurationMillis)

    /**
     * How far a screen travels, as a fraction of its width (`width / 4`).
     *
     * A quarter rather than the whole width. A full-width slide at this
     * duration reads as a shove, and it also means the incoming screen is
     * off-screen for most of the animation -- which is wasted drawing.
     */
    private const val SlideFraction = 4

    /** See the class note. 700 was the default; it was far too long. */
    private const val DurationMillis = 220
}
