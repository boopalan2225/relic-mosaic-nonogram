package com.clevercorner.relic.ui.common

import android.os.SystemClock
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import kotlinx.coroutines.delay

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
 * Whether ambient motion may run *right now*, on top of the user's system
 * setting ([rememberMotionEnabled]).
 *
 * `RelicNavHost` provides `false` to both screens for as long as a screen
 * transition is in flight. Every frame of an ambient loop re-composites the
 * whole window on the GPU, so a glint on the outgoing screen and a pulse on
 * the incoming one were competing with the slide itself for the same
 * frames. Parking them for the 280ms of the slide gives the transition the
 * GPU to itself, and nobody can see a shimmer mid-slide anyway.
 */
val LocalAmbientMotionAllowed: ProvidableCompositionLocal<Boolean> = compositionLocalOf { true }

/**
 * An endlessly repeating 0..1-ish phase, as a [State] the caller reads **at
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
 * ### Bursts on a shared beat: why most callers pass [burstCycles]
 *
 * Reading at draw time keeps the *main thread* cheap -- about a millisecond
 * a frame. It does nothing for the GPU: any invalidation re-composites the
 * whole window, scenery and all, so a never-ending glint on a 60px chip kept
 * the app rendering sixty full frames a second while the player did nothing.
 *
 * With [burstCycles] the animation plays that many cycles on every
 * [AmbientBeatMillis] boundary, parks at [rest], and *waits* -- suspended on
 * the dispatcher, not the frame clock, so the wait requests no frames at all.
 *
 * The beat is shared on purpose. Two decorations resting on their own clocks
 * drift apart until one or the other is almost always mid-burst, and the
 * window renders nearly as often as if neither rested at all (measured: the
 * wallet's glow plus its three sparkles still drew 59 frames a second). On a
 * common beat they move *together* and are still together, so an idle screen
 * costs its longest burst per beat -- whatever it shows.
 *
 * @param active false parks the phase at [rest] and starts no animation at
 *   all, so a disabled control is not quietly driving an invisible
 *   animation. Combined with [rememberMotionEnabled], which gates all
 *   decorative motion for WCAG 2.2 SC 2.2.2, and [LocalAmbientMotionAllowed].
 * @param rest the value to hold when the animation is not running. Not
 *   always the midpoint or zero -- the map's dig lamp rests at its *bright*
 *   end, because a lamp that is off reads as a bug rather than as stillness.
 *   A burst starts by snapping to [from] and ends by snapping to [rest], so
 *   keep the two equal, or [rest] invisible, to avoid a visible jump.
 * @param burstCycles how many times each beat plays [from] to [to] (and back,
 *   for [RepeatMode.Reverse]). Zero loops continuously instead -- only for
 *   motion that is short-lived anyway, like a celebration.
 * @param initialDelayMillis how long after the beat (or, looping, after the
 *   start) to wait before moving, for staggering animations that share it.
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
    burstCycles: Int = 0,
    initialDelayMillis: Int = 0,
): State<Float> {
    // Read unconditionally, before the early exit: short-circuiting a plain
    // settings read behind `active` would make it appear and vanish from
    // the composition depending on a control's state, which is a lot of
    // subtlety to buy nothing.
    val motionEnabled = rememberMotionEnabled()
    val allowedNow = LocalAmbientMotionAllowed.current
    if (!active || !motionEnabled || !allowedNow) return remember(rest) { StaticFloat(rest) }

    val stroke = tween<Float>(periodMillis, easing = easing)
    if (burstCycles <= 0) {
        val transition = rememberInfiniteTransition(label = label)
        return transition.animateFloat(
            initialValue = from,
            targetValue = to,
            animationSpec = infiniteRepeatable(
                animation = stroke,
                repeatMode = repeatMode,
                initialStartOffset = StartOffset(initialDelayMillis),
            ),
            label = "$label-phase",
        )
    }

    val phase = remember { Animatable(rest) }
    LaunchedEffect(phase, stroke, from, to, repeatMode, rest, burstCycles, initialDelayMillis) {
        while (true) {
            // Suspended on the dispatcher, not the frame clock: zero frames.
            delay(millisUntilNextAmbientBeat() + initialDelayMillis)
            repeat(burstCycles) {
                phase.snapTo(from)
                phase.animateTo(to, stroke)
                if (repeatMode == RepeatMode.Reverse) phase.animateTo(from, stroke)
            }
            phase.snapTo(rest)
        }
    }
    return phase.asState()
}

/**
 * How often every bursting decoration in the app moves, together.
 *
 * The one knob for the app's idle rhythm. An idle screen renders for its
 * longest burst out of every beat -- about 2.4s in 10s, or a quarter of the
 * frames of a screen that never rests. Shorter feels livelier and costs
 * proportionally more; keep every burst comfortably shorter than this.
 */
const val AmbientBeatMillis = 10_000L

/** Time to the next app-wide ambient beat, from the monotonic clock every caller shares. */
private fun millisUntilNextAmbientBeat(): Long =
    AmbientBeatMillis - SystemClock.uptimeMillis() % AmbientBeatMillis

/**
 * A [State] that never changes.
 *
 * Reading it registers no snapshot dependency, so a parked animation costs
 * nothing at all -- not even the invalidation a `mutableStateOf` holding a
 * constant would still be capable of.
 */
@Immutable
private class StaticFloat(override val value: Float) : State<Float>
