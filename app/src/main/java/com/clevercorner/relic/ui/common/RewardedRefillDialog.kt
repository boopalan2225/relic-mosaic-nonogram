package com.clevercorner.relic.ui.common

import androidx.compose.animation.Crossfade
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.BuildConfig
import com.clevercorner.relic.R
import com.clevercorner.relic.analytics.AdPlacement
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * "You're out of X: watch an ad to get it back, or take the free way on."
 *
 * One dialog for every rewarded refill (hearts, hints, and whatever
 * follows), so the ad-state wording, the button order and the
 * earn-exactly-once rule live in one place. What differs between them --
 * tone, emblem, copy -- is passed in; how an ad is offered is not.
 *
 * ### The three situations it handles
 *
 * - **Ads on, ad ready:** the primary button shows it; [onGranted] fires
 *   only from the SDK's verified completion via [RewardedAdController.show].
 * - **Ads on, no ad:** a line says why (offline / no fill / unreachable)
 *   and the primary button becomes "Try again". The free way on stays put.
 * - **Ads off** ([LocalAdsEnabled], i.e. the Settings switch today and an
 *   ad-free purchase tomorrow): no ad wording at all, and the primary
 *   button grants the refill directly. Also what makes the dialog usable
 *   on an emulator whose network blocks ad domains.
 *
 * ### Why it does not flicker
 *
 * The status slot is a fixed minimum height that cross-fades between whole
 * messages, driven by [RewardedAdController.offer] -- which holds a failure
 * until an ad is in hand, so silent background retries change nothing on
 * screen. The primary button keeps one size throughout.
 *
 * @param placement which offer this is, so the funnel can tell hearts from hints.
 * @param onDismiss `null` for a dialog that must be answered (the board is
 *   frozen behind it); otherwise called on tap-outside and Back.
 */
@Composable
fun RewardedRefillDialog(
    placement: AdPlacement,
    title: String,
    body: String,
    tone: DialogTone,
    emblem: @Composable (tint: Color) -> Unit,
    watchLabel: String,
    freeLabel: String,
    readyNote: String,
    secondaryLabel: String,
    onSecondary: () -> Unit,
    onGranted: () -> Unit,
    onDismiss: (() -> Unit)? = null,
    devGrantLabel: String? = null,
) {
    val adsEnabled = LocalAdsEnabled.current
    val controller = LocalRewardedAdController.current
    val offer = controller.offer
    LaunchedEffect(placement) { controller.promptShown(placement) }

    RelicDialog(
        title = title,
        tone = tone,
        emblem = emblem,
        onDismiss = onDismiss,
        body = body,
        content = { if (adsEnabled) AdStatusSlot(offer, readyNote) },
    ) {
        when {
            !adsEnabled -> DialogPrimaryButton(label = freeLabel, onClick = onGranted)
            offer.isFailure -> DialogPrimaryButton(
                label = stringResource(R.string.ad_try_again),
                onClick = controller::retry,
            )
            else -> DialogPrimaryButton(
                label = watchLabel,
                onClick = { controller.show(placement, onGranted) },
                enabled = offer == AdOffer.READY,
            )
        }
        // Debug builds only, and only for dialogs that opt in: the reward
        // with no ad and no restart, so a developer can keep playing a board
        // without sitting through an ad each time the hearts run out.
        if (BuildConfig.DEBUG && devGrantLabel != null) {
            DialogSecondaryButton(label = devGrantLabel, onClick = onGranted)
        }
        DialogSecondaryButton(label = secondaryLabel, onClick = onSecondary)
    }
}

/** The player-facing sentence for an [offer]. One place, so every ad surface says the same thing. */
@Composable
fun adStatusText(offer: AdOffer, readyNote: String? = null): String = when (offer) {
    AdOffer.PREPARING -> stringResource(R.string.ad_status_preparing)
    AdOffer.SHOWING -> stringResource(R.string.ad_status_playing)
    AdOffer.READY -> readyNote.orEmpty()
    AdOffer.OFFLINE -> stringResource(R.string.ad_status_offline)
    AdOffer.NO_FILL -> stringResource(R.string.ad_status_no_fill)
    AdOffer.UNREACHABLE -> stringResource(R.string.ad_status_unreachable)
}

/**
 * One line about the ad, in a slot that never changes height.
 *
 * Sized for two lines of the longest message so nothing below it moves
 * when the text does, and announced politely so a screen reader hears
 * "You're offline" without the focus being yanked.
 */
@Composable
private fun AdStatusSlot(offer: AdOffer, readyNote: String) {
    val colors = RelicTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = StatusSlotHeight)
            .semantics { liveRegion = LiveRegionMode.Polite },
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(targetState = offer, label = "adStatus") { shown ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when {
                    shown == AdOffer.PREPARING || shown == AdOffer.SHOWING -> CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = colors.gold,
                    )
                    shown.isFailure -> WarningGlyph(colors.gold, size = 18.dp)
                    else -> CheckGlyph(colors.gold, size = 16.dp)
                }
                Text(
                    text = adStatusText(shown, readyNote),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.heroOnSurfaceMuted,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
        }
    }
}

private val StatusSlotHeight = 44.dp
