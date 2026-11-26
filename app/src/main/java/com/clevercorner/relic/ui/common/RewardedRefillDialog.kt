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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
import com.clevercorner.relic.domain.model.AdFreePerks
import com.clevercorner.relic.domain.model.CoinEconomy
import com.clevercorner.relic.domain.model.CoinSource
import com.clevercorner.relic.ui.adfree.LocalAdFreeUpsell
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * "You're out of X: watch an ad to get it back -- or pay coins, or wait."
 *
 * One dialog for every refill (hearts, hints, and whatever follows), so the
 * ad-state wording, the button order and the earn-exactly-once rule live in
 * one place. What differs between them -- tone, emblem, copy, price -- is
 * passed in; how a refill is offered is not.
 *
 * ### The situations it handles
 *
 * **Ads on** (anyone who has not bought ad-free -- including someone whose
 * banners are off for a while from watching ads for time):
 * - *Ad ready:* the primary button shows it; [onGranted] fires only from the
 *   SDK's verified completion via [RewardedAdController.show]. Nothing else
 *   is offered beside it. A coin refill next to a working ad would swap our
 *   most valuable impression for coins with no other use.
 * - *No ad:* a line says why (offline / no fill / unreachable) and the primary
 *   button becomes "Try again". **Coins are not offered.** A coin refill
 *   here would be a bypass anyone could trigger by switching on airplane
 *   mode, so the way out is the quiet "Go ad-free" link below, or trying
 *   again.
 *
 * **Owner** (paid for ad-free): no ad wording at all. A short, visible wait
 * ([adFreeWaitSeconds]) stands in for the ad, then the primary button grants
 * the refill. The wait is the fair half of the deal -- see [AdFreePerks] --
 * and, unlike an ad, it works offline. "Skip the wait" pays coins to have it
 * at once, so coins are never *required*: with an empty purse the wait is
 * still a way on. This is the only place coins buy a refill.
 *
 * Someone who has not bought ad-free also gets a quiet "Go ad-free" link:
 * this is the moment ads are most in the way, so it is the moment the offer
 * makes the most sense. It is never the loud button.
 *
 * ### Why it does not flicker
 *
 * The status slot is a fixed minimum height that cross-fades between whole
 * messages, driven by [RewardedAdController.offer] -- which holds a failure
 * until an ad is in hand, so silent background retries change nothing on
 * screen. The primary button keeps one size throughout.
 *
 * @param placement which offer this is, so the funnel can tell hearts from hints.
 * @param adFreeWaitSeconds how long an ad-free player waits instead of watching.
 * @param skipWaitCost what an owner pays in coins to skip the wait, and
 *   [coinSource] how the ledger files it.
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
    adFreeWaitSeconds: Int,
    skipWaitCost: Int,
    coinSource: CoinSource,
    onDismiss: (() -> Unit)? = null,
    devGrantLabel: String? = null,
) {
    val controller = LocalRewardedAdController.current
    val upsell = LocalAdFreeUpsell.current
    val wallet = LocalWallet.current
    val offer = controller.offer
    // Both a paying owner and a player with active ad-free pass time get the
    // short wait (or coin skip). Pass holders may also choose to watch an ad
    // immediately instead of waiting; paying owners never see ads.
    val owned = upsell?.owned == true
    val passActive = !owned && (upsell?.passSecondsLeft ?: 0) > 0
    val adFree = owned || passActive
    val waitLeft = if (adFree) rememberRefillCountdown(adFreeWaitSeconds) else 0
    val currentOnGranted by rememberUpdatedState(onGranted)
    var awaitingUpgradeRefill by remember { mutableStateOf(false) }
    val paywallOpen = upsell?.isOpen == true
    LaunchedEffect(awaitingUpgradeRefill, paywallOpen, adFree) {
        if (awaitingUpgradeRefill && !paywallOpen) {
            awaitingUpgradeRefill = false
            if (adFree) currentOnGranted()
        }
    }
    LaunchedEffect(placement) { controller.promptShown(placement) }

    RelicDialog(
        title = title,
        tone = tone,
        emblem = emblem,
        onDismiss = onDismiss,
        body = body,
        content = {
            if (adFree) {
                RefillWaitSlot(secondsLeft = waitLeft, totalSeconds = adFreeWaitSeconds)
            } else {
                AdStatusSlot(offer, readyNote)
            }
        },
    ) {
        when {
            adFree -> DialogPrimaryButton(
                label = freeLabel,
                onClick = onGranted,
                enabled = waitLeft == 0,
            )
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
        // Skip the wait: owners only. Someone on ads is never offered coins
        // for a refill. The button goes once the wait is over -- there is
        // nothing left to skip -- but its space stays, so the dialog does not
        // jump under a thumb that is about to tap "Get".
        if (adFree && wallet != null) {
            Box(
                modifier = Modifier.heightIn(min = CoinRowHeight),
                contentAlignment = Alignment.Center,
            ) {
                if (waitLeft > 0) SkipWaitOption(wallet, skipWaitCost, coinSource, onGranted)
            }
        }
        // Pass holders can skip the wait by watching an ad immediately; paying
        // owners never see ads (supports offline play).
        if (passActive && waitLeft > 0 && offer == AdOffer.READY) {
            DialogSecondaryButton(
                label = watchLabel,
                onClick = { controller.show(placement, onGranted) },
            )
        }
        // Debug builds only, and only for dialogs that opt in: the reward
        // with no ad and no restart, so a developer can keep playing a board
        // without sitting through an ad each time the hearts run out.
        if (BuildConfig.DEBUG && devGrantLabel != null) {
            DialogSecondaryButton(label = devGrantLabel, onClick = onGranted)
        }
        DialogSecondaryButton(label = secondaryLabel, onClick = onSecondary)
        if (!adFree && upsell != null) {
            DialogSecondaryButton(
                label = stringResource(R.string.adfree_link),
                onClick = {
                    awaitingUpgradeRefill = true
                    upsell.open(placement.reportingName)
                },
                color = RelicTheme.colors.gold,
            )
        }
    }
}

/** Matches [DialogSecondaryButton]'s touch-target height, so a vacated slot is exactly that tall. */
private val CoinRowHeight = 48.dp

/**
 * "Skip the wait - 20 coins", for an ad-free owner. Disabled, and saying what
 * is missing, when the purse is short -- a greyed button that does not say why
 * is a dead end.
 */
@Composable
private fun SkipWaitOption(
    wallet: Wallet,
    cost: Int,
    source: CoinSource,
    onPaid: () -> Unit,
) {
    val affordable = wallet.canAfford(cost)
    DialogSecondaryButton(
        label = if (affordable) {
            stringResource(R.string.refill_skip_wait, cost)
        } else {
            stringResource(R.string.refill_coins_short, cost, wallet.coins)
        },
        onClick = { wallet.spend(cost, source, onPaid) },
        color = RelicTheme.colors.gold,
        enabled = affordable,
    )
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
internal fun AdStatusSlot(offer: AdOffer, readyNote: String) {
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

/** Height of the one-line status area, shared by the ad status and the ad-free wait so swapping them moves nothing. */
internal val StatusSlotHeight = 44.dp
