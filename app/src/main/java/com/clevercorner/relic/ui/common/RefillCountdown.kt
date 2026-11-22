package com.clevercorner.relic.ui.common

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.theme.RelicTheme
import kotlinx.coroutines.delay
import kotlin.math.ceil

/**
 * Whole seconds left of a [totalSeconds] wait that started when this was
 * first composed. Reaches `0` and stays there.
 *
 * The deadline is saved, so rotating the phone mid-wait does not hand out a
 * fresh countdown -- nor take the rest of it away. It is on the monotonic
 * clock (wall-clock edits cannot skip it), and clamped to [totalSeconds] so
 * a deadline restored after a reboot, when that clock restarted from zero,
 * can never trap someone behind a very long wait.
 */
@Composable
fun rememberRefillCountdown(totalSeconds: Int): Int {
    val deadline = rememberSaveable { SystemClock.elapsedRealtime() + totalSeconds * 1000L }
    var left by remember { mutableIntStateOf(secondsLeft(deadline, totalSeconds)) }
    LaunchedEffect(deadline) {
        while (left > 0) {
            delay(TickMillis)
            left = secondsLeft(deadline, totalSeconds)
        }
    }
    return left
}

private fun secondsLeft(deadline: Long, cap: Int): Int =
    ceil((deadline - SystemClock.elapsedRealtime()) / 1000.0).toInt().coerceIn(0, cap)

/**
 * "Preparing your refill... 12s", in the same fixed-height slot the ad
 * status uses, so swapping an ad for a wait moves nothing on screen.
 *
 * Only the *finished* state is announced to a screen reader. Announcing
 * every tick would be a spoken countdown nobody asked for.
 */
@Composable
fun RefillWaitSlot(secondsLeft: Int, totalSeconds: Int) {
    val colors = RelicTheme.colors
    val waiting = secondsLeft > 0
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = StatusSlotHeight)
            .semantics { if (!waiting) liveRegion = LiveRegionMode.Polite },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (waiting) {
                CircularProgressIndicator(
                    progress = { 1f - secondsLeft / totalSeconds.toFloat() },
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = colors.gold,
                )
            } else {
                CheckGlyph(colors.gold, size = 16.dp)
            }
            Text(
                text = if (waiting) {
                    stringResource(R.string.refill_wait_running, secondsLeft)
                } else {
                    stringResource(R.string.refill_wait_done)
                },
                style = MaterialTheme.typography.labelLarge,
                color = colors.heroOnSurfaceMuted,
            )
        }
    }
}

private const val TickMillis = 250L
