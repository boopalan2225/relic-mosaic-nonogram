package com.clevercorner.relic.ui.adfree

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.common.GoldPill
import com.clevercorner.relic.ui.theme.RelicTheme

/** Reported with the paywall-shown event, so the funnel can tell the pill from Settings and the dialogs. */
private const val TimerPillOrigin = "timer_pill"

/**
 * "Ad-free time left", as a small gold pill with the sand clock in it.
 *
 * A reminder, placed wherever the purse is: while time is banked, a player
 * should be able to *see* it draining, because that is what nudges them to
 * spend it playing rather than leaving the app open on a table. Tapping it
 * opens the options, which is also where they can add more.
 *
 * Draws nothing at all when there is no time banked or the player owns the
 * purchase, so call sites just drop it in and never ask whether it applies --
 * and a screen with no banked time is exactly as it was before this existed.
 */
@Composable
fun AdFreeTimerPill(modifier: Modifier = Modifier) {
    val upsell = LocalAdFreeUpsell.current ?: return
    val seconds = upsell.passSecondsLeft
    if (upsell.owned || seconds <= 0) return

    val time = passTimeText(seconds)
    val description = stringResource(R.string.adfree_timer_description, time)
    GoldPill(
        modifier = modifier.semantics { contentDescription = description },
        onClick = { upsell.open(TimerPillOrigin) },
        onClickLabel = stringResource(R.string.cd_open_adfree),
    ) {
        SandTimer(secondsLeft = seconds, width = 11.dp)
        Spacer(Modifier.width(7.dp))
        Text(
            text = time,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            // Not gold: the pill's own fill is warm, and gold on gold cannot
            // clear 4.5:1 in both themes -- the same call the purse makes.
            color = RelicTheme.colors.heroOnSurface,
        )
    }
}

/** Time left in few characters: "42m", or "1h 05m" once it passes an hour. */
@Composable
fun passTimeText(seconds: Int): String {
    val minutes = passMinutesLeft(seconds)
    return if (minutes < 60) {
        stringResource(R.string.adfree_time_minutes, minutes)
    } else {
        stringResource(R.string.adfree_time_hours, minutes / 60, minutes % 60)
    }
}
