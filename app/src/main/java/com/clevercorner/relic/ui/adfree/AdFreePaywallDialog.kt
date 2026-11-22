package com.clevercorner.relic.ui.adfree

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.BuildConfig
import com.clevercorner.relic.R
import com.clevercorner.relic.analytics.AdPlacement
import com.clevercorner.relic.domain.model.AdFreePerks
import com.clevercorner.relic.ui.common.DialogSecondaryButton
import com.clevercorner.relic.ui.common.DialogTone
import com.clevercorner.relic.ui.common.LocalRewardedAdController
import com.clevercorner.relic.ui.common.RelicDialog
import com.clevercorner.relic.ui.common.StarGlyph

/**
 * The ad-free offer: two roads to the same quiet, side by side.
 *
 * - **Forever** -- one purchase, and the perks only an owner gets.
 * - **For a while** -- watch ads, bank minutes (10, 25 or 40 for one, two or
 *   three ads). Deliberately *not* priced in coins: coins are earned by
 *   playing, so they could buy ad-free time without ever showing us an ad.
 *
 * Drawn as two parallel cards with an "or" between them, so neither reads
 * as a footnote to the other; see `AdFreeOptions.kt`. "Keep ads" is the
 * quiet way out, not a guilt trip: the free game is the product, this is
 * the bonus.
 *
 * Cannot be dismissed while a purchase is in flight, because a closed dialog
 * with a payment sheet still open would be a lie.
 */
@Composable
fun AdFreePaywallDialog(upsell: AdFreeUpsell) {
    val controller = LocalRewardedAdController.current
    val purchasing = upsell.phase == UpsellPhase.PURCHASING
    LaunchedEffect(Unit) { controller.promptShown(AdPlacement.AD_FREE_PASS) }

    RelicDialog(
        title = stringResource(if (upsell.timeIsUp) R.string.adfree_title_time_up else R.string.adfree_title),
        tone = DialogTone.GOLD,
        emblem = { tint -> StarGlyph(tint, size = 30.dp) },
        onDismiss = if (purchasing) null else upsell::dismiss,
        // The cards explain themselves; only the "time is up" moment needs a sentence.
        body = if (upsell.timeIsUp) stringResource(R.string.adfree_body_time_up) else null,
        content = {
            ForeverCard(upsell)
            OrDivider()
            PassCard(upsell)
        },
    ) {
        // Debug builds only: counts an ad as watched with no ad, so the packs
        // can be walked through on a network that blocks ad domains. Starts
        // the biggest pack when none is under way, to reach the bonus.
        if (BuildConfig.DEBUG) {
            DialogSecondaryButton(
                label = stringResource(R.string.adfree_dev_skip_ad),
                onClick = {
                    if (upsell.pack == null) upsell.startPack(AdFreePerks.Packs.last())
                    upsell.onAdWatched()
                },
                enabled = upsell.canEarn,
            )
        }
        DialogSecondaryButton(
            label = stringResource(if (upsell.passSecondsLeft > 0) R.string.adfree_done else R.string.adfree_keep_ads),
            onClick = upsell::dismiss,
        )
    }
}
