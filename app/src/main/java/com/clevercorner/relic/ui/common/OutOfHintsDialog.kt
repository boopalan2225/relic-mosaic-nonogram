package com.clevercorner.relic.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.analytics.AdPlacement
import com.clevercorner.relic.domain.model.AdFreePerks
import com.clevercorner.relic.domain.model.CoinEconomy
import com.clevercorner.relic.domain.model.CoinSource

/**
 * Hint pressed with none left: an ad earns one more, or carry on unaided.
 *
 * Shared by the plots and the Daily Dig, which used to differ -- the Daily
 * Dig explained itself and the plots just left a greyed-out button. Gold
 * rather than red: running out of hints is an offer, not a failure, and
 * unlike hearts it never blocks the board, so it is also dismissible.
 */
@Composable
fun OutOfHintsDialog(onGranted: () -> Unit, onDismiss: () -> Unit) {
    RewardedRefillDialog(
        placement = AdPlacement.HINT_REFILL,
        title = stringResource(R.string.hints_out_title),
        body = stringResource(R.string.hints_out_body),
        tone = DialogTone.GOLD,
        emblem = { tint -> LampGlyph(tint, size = 30.dp) },
        watchLabel = stringResource(R.string.hints_out_watch),
        freeLabel = stringResource(R.string.hints_out_free),
        readyNote = stringResource(R.string.hints_out_note),
        secondaryLabel = stringResource(R.string.hints_out_dismiss),
        onSecondary = onDismiss,
        onGranted = onGranted,
        adFreeWaitSeconds = AdFreePerks.HintRefillWaitSeconds,
        skipWaitCost = CoinEconomy.HintSkipWaitCost,
        coinSource = CoinSource.HINT_REFILL,
        onDismiss = onDismiss,
    )
}
