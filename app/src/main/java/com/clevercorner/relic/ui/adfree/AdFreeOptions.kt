package com.clevercorner.relic.ui.adfree

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clevercorner.relic.R
import com.clevercorner.relic.analytics.AdPlacement
import com.clevercorner.relic.domain.model.AdFreePerks
import com.clevercorner.relic.domain.model.AdPack
import com.clevercorner.relic.ui.common.AdOffer
import com.clevercorner.relic.ui.common.AdStatusSlot
import com.clevercorner.relic.ui.common.CheckGlyph
import com.clevercorner.relic.ui.common.DialogPrimaryButton
import com.clevercorner.relic.ui.common.DialogSecondaryButton
import com.clevercorner.relic.ui.common.LocalRewardedAdController
import com.clevercorner.relic.ui.common.StatusSlotHeight
import com.clevercorner.relic.ui.theme.RelicTheme

/*
 * The two roads to ad-free, drawn as the two halves of one choice.
 *
 * They used to be a primary button with a row of chips tucked underneath, so
 * the second road read as an add-on to the first rather than an alternative
 * to it -- and the perks sat above both, as though watching ads earned them
 * too (it does not: quick refills and the daily coins are for owners only).
 *
 * Now each road is a card with the same skeleton -- a name, a tag saying what
 * it costs, then the thing to tap -- with "or" between them. The purchase is
 * the filled card because it is the one we would like picked; the other is
 * outlined, not hidden.
 */

/** The permanent road: one purchase, and everything that comes with it. */
@Composable
internal fun ForeverCard(upsell: AdFreeUpsell) {
    val purchasing = upsell.phase == UpsellPhase.PURCHASING
    val price = upsell.priceLabel
    OptionCard(
        title = stringResource(R.string.adfree_forever_title),
        tag = stringResource(R.string.adfree_forever_tag),
        emphasised = true,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
        DialogPrimaryButton(
            label = when {
                purchasing -> stringResource(R.string.adfree_buying)
                // No price rather than a guessed one: see PurchaseGateway.priceLabel.
                price == null -> stringResource(R.string.adfree_buy_unpriced)
                else -> stringResource(R.string.adfree_buy, price)
            },
            onClick = upsell::buy,
            enabled = !purchasing,
        )
        if (upsell.phase == UpsellPhase.UNAVAILABLE) StatusLine(stringResource(R.string.adfree_unavailable))
    }
}

/** The earned road: watch ads, bank minutes. */
@Composable
internal fun PassCard(upsell: AdFreeUpsell) {
    val controller = LocalRewardedAdController.current
    val offer = controller.offer
    val inProgress = upsell.pack
    val tappable = upsell.phase != UpsellPhase.PURCHASING && offer == AdOffer.READY
    val minutesBanked = passMinutesLeft(upsell.passSecondsLeft)

    OptionCard(
        title = stringResource(R.string.adfree_pass_title),
        tag = stringResource(R.string.adfree_pass_tag),
        emphasised = false,
    ) {
        Text(
            text = stringResource(R.string.adfree_pass_body),
            style = MaterialTheme.typography.bodyMedium,
            color = RelicTheme.colors.heroOnSurfaceMuted,
        )
        if (!upsell.canEarn) {
            StatusLine(stringResource(R.string.adfree_pass_full))
            return@OptionCard
        }
        when {
            offer.isFailure -> DialogSecondaryButton(
                label = stringResource(R.string.ad_try_again),
                onClick = controller::retry,
                color = RelicTheme.colors.gold,
            )
            inProgress != null -> DialogSecondaryButton(
                label = stringResource(R.string.adfree_pack_next, upsell.packAdsWatched + 1, inProgress.ads),
                onClick = { controller.show(AdPlacement.AD_FREE_PASS, upsell::onAdWatched) },
                color = RelicTheme.colors.gold,
                enabled = tappable,
            )
            else -> PackRow(
                upsell = upsell,
                enabled = tappable,
                onChoose = { chosen ->
                    upsell.startPack(chosen)
                    controller.show(AdPlacement.AD_FREE_PASS, upsell::onAdWatched)
                },
            )
        }
        // One slot, fixed height, so a message appearing never moves what is below it.
        AdStatusSlot(
            offer = offer,
            readyNote = when {
                inProgress != null -> stringResource(
                    R.string.adfree_ad_ready_progress,
                    upsell.packAdsWatched + 1,
                    inProgress.ads,
                    inProgress.bonusMinutes,
                )
                upsell.passSecondsLeft > 0 -> stringResource(R.string.adfree_ad_ready_banked, minutesBanked)
                else -> stringResource(R.string.adfree_ad_ready)
            },
        )
    }
}

/** The "or" between the two cards: two gold hairlines and one small word. */
@Composable
internal fun OrDivider() {
    val colors = RelicTheme.colors
    val rule = colors.gold.copy(alpha = 0.4f)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f), color = rule)
        Text(
            text = stringResource(R.string.adfree_or),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp,
            color = colors.heroOnSurfaceMuted,
        )
        HorizontalDivider(modifier = Modifier.weight(1f), color = rule)
    }
}

/**
 * The shared skeleton: a name, a tag for what it costs, then [content].
 *
 * @param emphasised the road we would like taken: tinted and ruled more
 *   heavily. The other is outlined at a lower contrast, never dimmed to
 *   look disabled.
 */
@Composable
private fun OptionCard(
    title: String,
    tag: String,
    emphasised: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (emphasised) colors.gold.copy(alpha = 0.12f) else colors.gold.copy(alpha = 0f))
            .border(
                BorderStroke(if (emphasised) 1.5.dp else 1.dp, colors.gold.copy(alpha = if (emphasised) 1f else 0.45f)),
                shape,
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.heroOnSurface,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            CostTag(tag)
        }
        content()
    }
}

@Composable
private fun CostTag(text: String) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(50)
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = colors.heroOnSurfaceMuted,
        modifier = Modifier
            .border(BorderStroke(1.dp, colors.gold.copy(alpha = 0.6f)), shape)
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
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
        modifier = Modifier.fillMaxWidth(),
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
