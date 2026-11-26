package com.clevercorner.relic.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.clevercorner.relic.ui.theme.RelicTheme
import kotlinx.coroutines.launch

/**
 * The finish line of a dig, for expedition plots and Daily Digs alike.
 *
 * The picture the player just uncovered is lifted off the board, carried to
 * the centre of the screen and framed in gold, with a glow, a pass of light
 * and drifting sparkles, and then the words and the way onward arrive one
 * line at a time. The picture is the reward; nothing here grades the player.
 *
 * ### How the hand-off stays seamless
 *
 * The overlay draws the art through the board's own placement maths
 * ([CelebrationArt] carries the same bitmap, source size and crop), starting
 * at [from], the art's exact rectangle on the board. For the first frames it
 * lies precisely over the picture it is about to lift.
 *
 * ### Motion
 *
 * Plays when [animate] is true *and* the system allows motion; otherwise it
 * simply opens in its finished state, which is also what a revisited record
 * wants. A tap anywhere skips to the end. Buttons wake only once the lift is
 * done, so a stray tap during the flourish cannot leave the screen.
 *
 * @param from the art's bounds on the board in root coordinates, or null
 *   when unknown (the art then appears in place instead of travelling).
 * @param rewards gold lines, e.g. coins earned. Shown only when non-empty.
 * @param chips small neutral tags under the note.
 */
@Composable
fun CompletionCelebration(
    art: CelebrationArt,
    from: Rect?,
    kicker: String,
    title: String,
    note: String?,
    rewards: List<String>,
    chips: List<String>,
    primaryLabel: String,
    onPrimary: () -> Unit,
    modifier: Modifier = Modifier,
    secondaryLabel: String? = null,
    onSecondary: () -> Unit = {},
    animate: Boolean = true,
    hapticsEnabled: Boolean = true,
    alwaysShowInterstitial: Boolean = false,
    /**
     * An optional offer shown above the leave buttons, such as
     * [CelebrationBonusAd]. Unlike the buttons it does **not** go through the
     * between-levels ad gate, because it does not leave the screen: it is
     * something the player can take *and then* carry on from here.
     */
    bonus: @Composable (() -> Unit)? = null,
) {
    val colors = RelicTheme.colors
    val motion = rememberMotionEnabled()
    val playing = animate && motion
    val progress = remember { Animatable(if (playing) 0f else 1f) }
    val sparkle = rememberAmbientPulse(SparklePeriodMs, "celebrationSparkle", repeatMode = RepeatMode.Restart)
    val ink = remember(colors) { CelebrationInk(colors.background, colors.gold, colors.goldSoft, colors.surface) }
    val feedback = LocalFeedback.current
    // Leaving the finish screen is the one natural break in the game, and
    // the only place the between-levels ad is ever offered. Both buttons
    // leave, so both go through it.
    val interstitials = LocalInterstitialAds.current
    val scope = rememberCoroutineScope()
    var origin by remember { mutableStateOf(Offset.Zero) }
    var slot by remember { mutableStateOf<Rect?>(null) }
    val awake by remember { derivedStateOf { progress.value >= ButtonsFrom } }

    // Waits for the art's slot to be measured, so the lift has a destination.
    LaunchedEffect(slot != null) {
        if (slot == null || !playing) return@LaunchedEffect
        feedback.thump(haptics = hapticsEnabled)
        progress.animateTo(1f, tween(CelebrationMs, easing = LinearEasing))
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.positionInRoot() }
            // The board underneath must not take the player's taps, and a
            // tap is also the way to skip the flourish.
            .pointerInput(Unit) {
                detectTapGestures { if (progress.value < 1f) scope.launch { progress.snapTo(1f) } }
            },
    ) {
        val side = minOf(maxWidth * ArtWidthFraction, maxHeight * ArtHeightFraction)

        Canvas(Modifier.fillMaxSize()) {
            val target = slot?.translate(-origin) ?: return@Canvas
            val start = from?.translate(-origin) ?: target
            val p = progress.value
            val lift = stageOf(p, LiftFrom, LiftTo, LiftEasing)
            drawCelebration(
                art = art,
                rect = lerp(start, target, lift),
                corner = lerp(0f, ArtCorner.toPx(), lift),
                ink = ink,
                stage = CelebrationStage(
                    scrim = stageOf(p, 0f, ScrimTo),
                    frame = stageOf(p, FrameFrom, FrameTo),
                    shine = stageOf(p, ShineFrom, ShineTo),
                    sparkle = if (motion) sparkle.value else null,
                ),
            )
        }

        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier.staged(progress, KickerFrom),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WreathGlyph(colors.gold)
                Text(
                    text = kicker.uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    color = colors.gold,
                )
            }
            Spacer(Modifier.height(24.dp))
            // Only a hole in the layout: the art itself is drawn on the canvas.
            Box(Modifier.size(side).onGloballyPositioned { slot = it.boundsInRoot() })
            Spacer(Modifier.height(28.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.staged(progress, TitleFrom).semantics { liveRegion = LiveRegionMode.Polite },
            )
            if (note != null) {
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp).staged(progress, NoteFrom),
                )
            }
            Column(
                modifier = Modifier.padding(top = 12.dp).staged(progress, RewardFrom),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                rewards.forEach { line ->
                    Text(
                        text = line,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.gold,
                        textAlign = TextAlign.Center,
                    )
                }
                if (chips.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { chips.forEach { Chip(it) } }
                }
            }

            Spacer(Modifier.height(24.dp))
            Column(
                modifier = Modifier.staged(progress, ButtonsFrom),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (bonus != null) {
                    bonus()
                    Spacer(Modifier.height(8.dp))
                }
                PrimaryActionPill(
                    label = primaryLabel,
                    onClick = { interstitials.showIfDue(alwaysShowInterstitial, onPrimary) },
                    modifier = Modifier.fillMaxWidth().widthIn(max = ButtonMaxWidth),
                    enabled = awake,
                    pulsing = false,
                    laurels = false,
                    fill = PillFill.ACTION,
                )
                if (secondaryLabel != null) {
                    TextButton(
                        onClick = { interstitials.showIfDue(alwaysShowInterstitial, onSecondary) },
                        enabled = awake,
                    ) {
                        Text(secondaryLabel, color = colors.gold, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun Chip(text: String) {
    val colors = RelicTheme.colors
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = colors.gold,
        modifier = Modifier
            .clip(CircleShape)
            .background(colors.gold.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** Fades and rises a line in over [StageSpan] from [start]; read at layer time, not composition. */
private fun Modifier.staged(progress: Animatable<Float, *>, start: Float): Modifier = graphicsLayer {
    val shown = stageOf(progress.value, start, start + StageSpan)
    alpha = shown
    translationY = (1f - shown) * RiseDistance.toPx()
}

private fun stageOf(progress: Float, start: Float, end: Float, easing: Easing = LinearEasing): Float =
    easing.transform(((progress - start) / (end - start)).coerceIn(0f, 1f))

// Timeline, as fractions of CelebrationMs. Overlaps are the point: the lift,
// the frame and the light run into one another rather than taking turns.
private const val CelebrationMs = 2300
private const val SparklePeriodMs = 3600
private const val ScrimTo = 0.15f
private const val LiftFrom = 0.06f
private const val LiftTo = 0.5f
private const val FrameFrom = 0.4f
private const val FrameTo = 0.62f
private const val ShineFrom = 0.58f
private const val ShineTo = 0.82f
private const val KickerFrom = 0.48f
private const val TitleFrom = 0.56f
private const val NoteFrom = 0.62f
private const val RewardFrom = 0.68f
private const val ButtonsFrom = 0.76f
private const val StageSpan = 0.2f
private const val ArtWidthFraction = 0.86f
private const val ArtHeightFraction = 0.40f

/** Eases out with a small overshoot, so the art settles into place instead of stopping. */
private val LiftEasing = CubicBezierEasing(0.2f, 0.9f, 0.25f, 1.06f)
private val ArtCorner = 16.dp
private val RiseDistance = 14.dp
private val ButtonMaxWidth = 360.dp
