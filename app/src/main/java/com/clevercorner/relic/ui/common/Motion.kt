package com.clevercorner.relic.ui.common

import android.provider.Settings
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode

/**
 * Whether *decorative* motion -- idle bobs, shimmers, anything that starts
 * on its own and never stops -- should play.
 *
 * Section 8 of the direction asks for WCAG 2.2 AA, and AA includes SC 2.2.2
 * (Pause, Stop, Hide): content that moves automatically, runs past five
 * seconds and sits alongside other content needs a way to turn it off. An
 * idle animation runs forever by definition, so it is squarely in scope.
 *
 * Android's answer to that is already installed: "Remove animations" in
 * Accessibility, and the developer-options animation scales, both of which
 * set [Settings.Global.ANIMATOR_DURATION_SCALE] to zero. Honouring it means
 * the user's existing, system-wide "stop moving things" switch works here
 * too, rather than this app inventing a preference of its own that nobody
 * would find. It is also what people with vestibular disorders will already
 * have set.
 *
 * Read once per composition rather than observed: the platform restarts
 * activities when this changes, and a [android.database.ContentObserver]
 * for a setting that moves perhaps twice in a device's life is not worth
 * the lifecycle it would need.
 *
 * Motion is also suppressed in previews, where an animation mid-frame makes
 * a screenshot differ from itself.
 *
 * This gates **decoration only**. Transitions that carry meaning -- a
 * progress bar advancing, a patch being revealed -- communicate something
 * and should keep working; shorten them if needed, but do not silently drop
 * the information they carry.
 */
@Composable
fun rememberMotionEnabled(): Boolean {
    val context = LocalContext.current
    val inspecting = LocalInspectionMode.current
    return remember(context, inspecting) {
        if (inspecting) {
            false
        } else {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) != 0f
        }
    }
}

/**
 * An endlessly looping 0..1-ish phase, as a [State] the caller reads **at
 * draw time**.
 *
 * ### Why this returns `State<Float>` and not `Float`
 *
 * This is the single most important line in this file, so it gets the
 * explanation. Compose runs in three phases -- composition, layout, draw --
 * and a snapshot read only invalidates the phase it happens in. An ambient
 * animation changes nothing but pixels, so it must never be read above
 * draw.
 *
 * Every ambient animation in Relic used to be written as a `@Composable`
 * helper that returned a plain `Float`:
 *
 * ```kotlin
 * val phase by transition.animateFloat(...)   // snapshot read, in composition
 * return phase
 * ```
 *
 * A `@Composable` function returning a non-`Unit` value is **not
 * restartable**, so that read does not stop at the helper -- it propagates
 * to the nearest restartable ancestor, which is the whole screen. The
 * result was six screens recomposing sixty times a second while idle, and
 * the map re-running its entire `Canvas` lambda -- a full artwork blit,
 * every tile, and forty-odd bicubic frame slices -- on every one of those
 * frames.
 *
 * Handing back the `State` instead moves the read to wherever the caller
 * unwraps it. Unwrap it inside `graphicsLayer {}`, `drawBehind {}`,
 * `drawWithContent {}` or a `Canvas` lambda and the cost of a frame is a
 * layer update or a redraw, which is what it should always have been.
 *
 * **Never write `val x by rememberAmbientPulse(...)` in a composable body.**
 * That re-introduces exactly the bug this exists to remove.
 *
 * @param active false parks the phase at [rest] and starts no transition at
 *   all, so a disabled control is not quietly driving an invisible
 *   animation. Combined with [rememberMotionEnabled], which gates all
 *   decorative motion for WCAG 2.2 SC 2.2.2.
 * @param rest the value to hold when the animation is not running. Not
 *   always the midpoint or zero -- the map's dig lamp rests at its *bright*
 *   end, because a lamp that is off reads as a bug rather than as stillness.
 */
@Composable
fun rememberAmbientPulse(
    periodMillis: Int,
    label: String,
    active: Boolean = true,
    from: Float = 0f,
    to: Float = 1f,
    easing: Easing = LinearEasing,
    repeatMode: RepeatMode = RepeatMode.Reverse,
    rest: Float = from,
): State<Float> {
    // Read unconditionally, before the early exit: short-circuiting a plain
    // settings read behind `active` would make it appear and vanish from
    // the composition depending on a control's state, which is a lot of
    // subtlety to buy nothing.
    val motionEnabled = rememberMotionEnabled()
    if (!active || !motionEnabled) return remember(rest) { StaticFloat(rest) }

    val transition = rememberInfiniteTransition(label = label)
    return transition.animateFloat(
        initialValue = from,
        targetValue = to,
        animationSpec = infiniteRepeatable(
            animation = tween(periodMillis, easing = easing),
            repeatMode = repeatMode,
        ),
        label = "$label-phase",
    )
}

/**
 * A [State] that never changes.
 *
 * Reading it registers no snapshot dependency, so a parked animation costs
 * nothing at all -- not even the invalidation a `mutableStateOf` holding a
 * constant would still be capable of.
 */
@Immutable
private class StaticFloat(override val value: Float) : State<Float>
