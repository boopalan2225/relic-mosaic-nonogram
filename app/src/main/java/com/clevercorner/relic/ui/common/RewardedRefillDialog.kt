package com.clevercorner.relic.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.BuildConfig
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * "You're out of X: watch an ad to get it back, or take the free way on."
 *
 * One dialog for every rewarded refill (lives, hints, and whatever follows),
 * so the ad-state wording, the button order and the earn-exactly-once rule
 * live in one place. [onEarned] is wired straight to the SDK's verified
 * completion callback via [RewardedAdController.show] and to nothing else.
 *
 * The ad button is disabled until an ad is actually ready, and the dialog
 * says why: "Fetching an ad..." while loading, "No ad to show right now"
 * after a failure (which [rememberRewardedAdController] retries on its own).
 *
 * @param onDismiss `null` for a dialog that must be answered (the board is
 *   frozen behind it); otherwise called on tap-outside and Back.
 */
@Composable
fun RewardedRefillDialog(
    title: String,
    body: String,
    watchLabel: String,
    secondaryLabel: String,
    onSecondary: () -> Unit,
    onEarned: () -> Unit,
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null,
    icon: @Composable () -> Unit,
) {
    val colors = RelicTheme.colors
    val controller = rememberRewardedAdController()

    AlertDialog(
        onDismissRequest = onDismiss ?: {},
        containerColor = colors.surface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        icon = icon,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                val status = when (controller.state) {
                    RewardedAdState.UNAVAILABLE -> R.string.coins_ad_unavailable
                    RewardedAdState.IDLE, RewardedAdState.LOADING -> R.string.coins_ad_loading
                    else -> null
                }
                if (status != null) {
                    Text(
                        text = stringResource(status),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (BuildConfig.DEBUG && controller.state != RewardedAdState.READY) {
                    controller.lastError?.let { error ->
                        Text(
                            text = error,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mistake,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    // Developer tool: ads cannot load on every network (a
                    // DNS filter blocks the ad domains), and the refill flows
                    // still need testing. Compiled out of release builds.
                    TextButton(onClick = onEarned, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.dev_skip_ad), color = colors.mistake)
                    }
                }
            }
        },
        confirmButton = {
            val adState = controller.state
            // Always answers a tap: ready -> show, failed -> try again now.
            // It used to be disabled until an ad was ready, which on a
            // blocked network meant a button that never did anything.
            TextButton(
                onClick = {
                    when (adState) {
                        RewardedAdState.READY -> controller.show(onEarned)
                        RewardedAdState.UNAVAILABLE -> controller.retry()
                        else -> Unit
                    }
                },
                enabled = adState == RewardedAdState.READY || adState == RewardedAdState.UNAVAILABLE,
            ) {
                Text(
                    text = if (adState == RewardedAdState.UNAVAILABLE) {
                        stringResource(R.string.ad_try_again)
                    } else {
                        watchLabel
                    },
                    color = colors.gold,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onSecondary) {
                Text(text = secondaryLabel, color = colors.textSecondary)
            }
        },
        modifier = modifier.padding(horizontal = 8.dp),
    )
}
