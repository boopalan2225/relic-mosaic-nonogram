package com.clevercorner.relic.ui.adfree

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.BuildConfig
import com.clevercorner.relic.R
import com.clevercorner.relic.analytics.AdPlacement
import com.clevercorner.relic.domain.model.AdFreePerks
import com.clevercorner.relic.domain.model.AdPack
import com.clevercorner.relic.ui.common.AdOffer
import com.clevercorner.relic.ui.common.AdStatusSlot
import com.clevercorner.relic.ui.common.CheckGlyph
import com.clevercorner.relic.ui.common.DialogPrimaryButton
import com.clevercorner.relic.ui.common.DialogSecondaryButton
import com.clevercorner.relic.ui.common.DialogTone
import com.clevercorner.relic.ui.common.LocalRewardedAdController
import com.clevercorner.relic.ui.common.RelicDialog
import com.clevercorner.relic.ui.common.StarGlyph
import com.clevercorner.relic.ui.common.StatusSlotHeight
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The ad-free offer: what it is, what it costs, and two honest roads to it.
 *
 * The permanent purchase is the loud button. Under it, quieter, is the same
 * thing by the minute for the price of ads: three packs -- one ad, two ads,
 * three ads -- banking 10, 25 or 45 minutes with no banner and no videos
 * between levels. Deliberately *not* priced in coins: coins are earned by
 * playing, so they could buy ad-free time without ever showing us an ad.
 *
 * Honest about being small -- one price, no subscription -- and it lists
 * exactly what changes, including the *wait* that replaces an ad, so nobody
 * pays expecting instant free refills and feels short-changed. "Keep ads" is
 * the quiet way out, not a guilt trip: the free game is the product, this is
 * the bonus.
 *
 * Cannot be dismissed while a purchase is in flight, because a closed dialog
 * with a payment sheet still open would be a lie.
 */
@Composable
fun AdFreePaywallDialog(upsell: AdFreeUpsell) {
    val colors = RelicTheme.colors
    val controller = LocalRewardedAdController.current
    val offer = controller.offer
    val purchasing = upsell.phase == UpsellPhase.PURCHASING
    val minutesBanked = passMinutesLeft(upsell.passSecondsLeft)
    val hasPass = upsell.passSecondsLeft > 0
    val inProgress = upsell.pack
    // Something can still be earned if the smallest pack fits, or one is half-watched.
    val canEarn = inProgress != null || upsell.canTake(AdFreePerks.Packs.first())
    LaunchedEffect(Unit) { controller.promptShown(AdPlacement.AD_FREE_PASS) }

    RelicDialog(
        title = stringResource(if (upsell.timeIsUp) R.string.adfree_title_time_up else R.string.adfree_title),
        tone = DialogTone.GOLD,
        emblem = { tint -> StarGlyph(tint, size = 30.dp) },
        onDismiss = if (purchasing) null else upsell::dismiss,
        body = stringResource(if (upsell.timeIsUp) R.string.adfree_body_time_up else R.string.adfree_body),
        content = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Perk(stringResource(R.string.adfree_perk_no_ads))
                Perk(
                    stringResource(
                        R.string.adfree_perk_quick_refills,
                        AdFreePerks.HeartsRefillWaitSeconds,
                        AdFreePerks.HintRefillWaitSeconds,
                    ),
                )
                Perk(stringResource(R.string.adfree_perk_stipend, AdFreePerks.DailyStipendCoins))
            }
            // One slot, fixed height, so a message appearing never moves the
            // buttons. A purchase problem outranks the ad's own status.
            when {
                upsell.phase == UpsellPhase.UNAVAILABLE -> StatusLine(stringResource(R.string.adfree_unavailable))
                !canEarn -> StatusLine(stringResource(R.string.adfree_pass_full))
                else -> AdStatusSlot(
                    offer = offer,
                    readyNote = when {
                        inProgress != null -> stringResource(
                            R.string.adfree_ad_ready_progress,
                            upsell.packAdsWatched + 1,
                            inProgress.ads,
                            inProgress.bonusMinutes,
                        )
                        hasPass -> stringResource(R.string.adfree_ad_ready_banked, minutesBanked)
                        else -> stringResource(R.string.adfree_ad_ready)
                    },
                )
            }
        },
    ) {
        DialogPrimaryButton(
            label = if (purchasing) {
                stringResource(R.string.adfree_buying)
            } else {
                stringResource(R.string.adfree_buy, upsell.priceLabel)
            },
            onClick = upsell::buy,
            enabled = !purchasing,
        )
        when {
            !canEarn -> Unit
            offer.isFailure -> DialogSecondaryButton(
                label = stringResource(R.string.ad_try_again),
                onClick = controller::retry,
                color = colors.gold,
            )
            inProgress != null -> DialogSecondaryButton(
                label = stringResource(R.string.adfree_pack_next, upsell.packAdsWatched + 1, inProgress.ads),
                onClick = { controller.show(AdPlacement.AD_FREE_PASS, upsell::onAdWatched) },
                color = colors.gold,
                enabled = !purchasing && offer == AdOffer.READY,
            )
            else -> PackRow(
                upsell = upsell,
                enabled = !purchasing && offer == AdOffer.READY,
                onChoose = { chosen ->
                    upsell.startPack(chosen)
                    controller.show(AdPlacement.AD_FREE_PASS, upsell::onAdWatched)
                },
            )
        }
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
                enabled = canEarn,
            )
        }
        DialogSecondaryButton(
            label = stringResource(if (hasPass) R.string.adfree_done else R.string.adfree_keep_ads),
            onClick = upsell::dismiss,
        )
    }
}

/**
 * The three packs, side by side: how many ads, and what they are worth.
 * One tap commits to the pack and starts its first ad. A pack that would not
 * fit under the cap is greyed rather than hidden, so the choices never
 * rearrange themselves.
 */
@Composable
private fun PackRow(upsell: AdFreeUpsell, enabled: Boolean, onChoose: (AdPack) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AdFreePerks.Packs.forEach { pack ->
            PackChip(
                pack = pack,
                enabled = enabled && upsell.canTake(pack),
                onClick = { onChoose(pack) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PackChip(pack: AdPack, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(14.dp)
    val ads = pluralStringResource(R.plurals.adfree_pack_ads, pack.ads, pack.ads)
    val minutes = stringResource(R.string.adfree_pack_minutes, pack.minutes)
    val description = stringResource(R.string.adfree_pack_description, ads, pack.minutes)
    Column(
        modifier = modifier
            .heightIn(min = 56.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(shape)
            .border(BorderStroke(1.dp, colors.gold), shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = ads,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = colors.heroOnSurface,
        )
        Text(
            text = minutes,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = colors.gold,
        )
    }
}

/** A plain one-line message in the ad status slot's place, same height so nothing below it moves. */
@Composable
private fun StatusLine(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = StatusSlotHeight)
            .semantics { liveRegion = LiveRegionMode.Polite },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = RelicTheme.colors.heroOnSurfaceMuted,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Perk(text: String) {
    val colors = RelicTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        CheckGlyph(colors.gold, size = 18.dp)
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.heroOnSurface,
            modifier = Modifier.weight(1f),
        )
    }
}
