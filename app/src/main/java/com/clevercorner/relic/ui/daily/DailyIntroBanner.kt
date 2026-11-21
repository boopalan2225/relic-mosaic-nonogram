package com.clevercorner.relic.ui.daily

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.domain.daily.ChallengeKind
import com.clevercorner.relic.domain.daily.CorruptionStyle
import com.clevercorner.relic.ui.common.PillFill
import com.clevercorner.relic.ui.common.PrimaryActionPill
import com.clevercorner.relic.ui.common.rememberAmbientPulse
import com.clevercorner.relic.ui.common.rememberMotionEnabled
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * "This is not a plain nonogram": a small card over the board, shown each time
 * a dig opens, before the first square can be touched.
 *
 * Players read a twist board as an ordinary grid and only learn otherwise
 * when the hearts run out. So the card names the day's kind, says its rule in
 * one breath, and plays the rule: the diagram's twist (frame, fold, pencil,
 * worn clue or sediment) pulses while the plain squares stay still. The long
 * version stays one tap away under Help.
 *
 * While it is up the scrim swallows every touch, so no stroke reaches the
 * board. Tapping the scrim or the button starts the dig.
 *
 * @param visible drives both entrance and exit. Passing true on first
 *   composition plays the entrance.
 */
@Composable
internal fun DailyIntroBanner(
    visible: Boolean,
    kind: ChallengeKind,
    corruption: CorruptionStyle?,
    onStart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motion = rememberMotionEnabled()
    val appear = remember { MutableTransitionState(false) }
    appear.targetState = visible

    AnimatedVisibility(
        visibleState = appear,
        modifier = modifier,
        enter = if (motion) fadeIn(tween(ScrimMs)) else EnterTransition.None,
        exit = if (motion) fadeOut(tween(ScrimMs)) else ExitTransition.None,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Scrim)
                .pointerInput(Unit) { detectTapGestures { onStart() } }
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            IntroCard(
                kind = kind,
                corruption = corruption,
                onStart = onStart,
                modifier = Modifier.animateEnterExit(
                    enter = if (motion) slideInVertically(tween(CardMs, easing = FastOutSlowInEasing)) { it / 3 } + fadeIn(tween(CardMs)) else EnterTransition.None,
                    exit = if (motion) slideOutVertically(tween(ScrimMs)) { it / 4 } + fadeOut(tween(ScrimMs)) else ExitTransition.None,
                ),
            )
        }
    }
}

@Composable
private fun IntroCard(kind: ChallengeKind, corruption: CorruptionStyle?, onStart: () -> Unit, modifier: Modifier) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(20.dp)
    val look = kind.presentation()
    // Read at draw time inside the diagram (see rememberAmbientPulse): the pulse never recomposes the card.
    val glow = rememberAmbientPulse(
        periodMillis = PulseMs,
        label = "introSpotlight",
        from = DimSpotlight,
        to = 1f,
        easing = FastOutSlowInEasing,
        rest = 1f,
    )

    Column(
        modifier = modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            // Taps on the card are not "tap the scrim to start".
            .pointerInput(Unit) { detectTapGestures { } }
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.gold.copy(alpha = 0.6f), shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        KindChip(kind)
        Text(
            text = stringResource(R.string.daily_intro_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
            modifier = Modifier.semantics { heading() },
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.clip(RoundedCornerShape(12.dp)).background(colors.surfaceVariant).padding(8.dp)) {
                MiniBoardView(look.diagram, cellSize = BannerCell, spotlight = { glow.value }, modifier = Modifier)
            }
            Text(
                text = stringResource(corruption?.introBody ?: look.introBody),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            PrimaryActionPill(
                label = stringResource(R.string.daily_intro_start),
                onClick = onStart,
                fill = PillFill.ACTION,
                pulsing = false,
                laurels = false,
            )
        }
    }
}

private val Scrim = Color.Black.copy(alpha = 0.55f)
private val BannerCell = 22.dp

/** How far the twist dims between pulses: still legible, plainly moving. */
private const val DimSpotlight = 0.25f
private const val PulseMs = 800
private const val ScrimMs = 200
private const val CardMs = 380
