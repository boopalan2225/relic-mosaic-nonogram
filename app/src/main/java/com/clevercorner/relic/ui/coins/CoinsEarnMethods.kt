package com.clevercorner.relic.ui.coins

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.data.save.AdRewardResult
import com.clevercorner.relic.data.save.ReferralResult
import com.clevercorner.relic.ui.common.PillFill
import com.clevercorner.relic.ui.common.PrimaryActionPill
import com.clevercorner.relic.ui.common.RewardedAdState
import com.clevercorner.relic.ui.common.rememberRewardedAdController
import com.clevercorner.relic.ui.theme.RelicTheme
import com.clevercorner.relic.domain.model.CoinEconomy
import kotlinx.coroutines.delay

/** How long a transient result line ("+12 coins", "That's your own code") stays up before clearing itself. */
private const val MessageDismissMillis = 4000L

/** Shared frame for every card in the earning-methods list: the same object, different content. */
@Composable
private fun EarnMethodCard(content: @Composable ColumnScope.() -> Unit) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.outline, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

@Composable
private fun CardTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = RelicTheme.colors.textPrimary,
    )
}

/**
 * The rewarded-ad card: load quietly, show on request, pay only on the
 * SDK's own confirmation. See [com.clevercorner.relic.ui.common.RewardedAdController]
 * for what "confirmation" means here and why this never pays on a tap.
 */
@Composable
internal fun RewardedAdCard(
    remainingToday: Int,
    message: AdRewardResult?,
    onEarned: () -> Unit,
    onMessageShown: () -> Unit,
) {
    val controller = rememberRewardedAdController()
    val colors = RelicTheme.colors

    LaunchedEffect(message) {
        if (message == null) return@LaunchedEffect
        delay(MessageDismissMillis)
        onMessageShown()
    }

    EarnMethodCard {
        CardTitle(stringResource(R.string.coins_ad_title))
        Text(
            text = stringResource(R.string.coins_ad_body, CoinEconomy.RewardedAdReward),
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
        )

        val exhausted = remainingToday <= 0
        Text(
            text = if (exhausted) {
                stringResource(R.string.coins_ad_exhausted)
            } else {
                stringResource(R.string.coins_ad_remaining, remainingToday, CoinEconomy.RewardedAdDailyCap)
            },
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary,
        )

        when {
            message is AdRewardResult.Granted -> Text(
                text = stringResource(R.string.coins_earned, message.amount),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = colors.gold,
            )
            message is AdRewardResult.DailyCapReached -> Text(
                text = stringResource(R.string.coins_ad_exhausted),
                style = MaterialTheme.typography.labelLarge,
                color = colors.textSecondary,
            )
            controller.state == RewardedAdState.LOADING -> Text(
                text = stringResource(R.string.coins_ad_loading),
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
            )
            controller.state == RewardedAdState.UNAVAILABLE -> Text(
                text = stringResource(R.string.coins_ad_unavailable),
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
            )
        }

        PrimaryActionPill(
            label = stringResource(R.string.coins_ad_watch),
            onClick = { controller.show(onEarned = onEarned) },
            enabled = !exhausted && controller.state == RewardedAdState.READY,
            pulsing = false,
            laurels = false,
            fill = PillFill.ACTION,
        )
    }
}

/**
 * Today's featured dig: a bonus riding the existing puzzle flow, not a
 * second one. See [com.clevercorner.relic.domain.model.dailyFeaturedPlot].
 */
@Composable
internal fun DailyFeatureCard(
    feature: DailyFeature?,
    claimedToday: Boolean,
    streakCount: Int,
    onGoDig: (expeditionId: String, plotIndex: Int) -> Unit,
) {
    val colors = RelicTheme.colors

    EarnMethodCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CardTitle(stringResource(R.string.coins_daily_title))
            if (streakCount > 0) {
                Text(
                    text = stringResource(R.string.coins_daily_streak, streakCount),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.gold,
                )
            }
        }

        Text(
            text = when {
                feature == null -> stringResource(R.string.coins_daily_body_none)
                claimedToday -> stringResource(R.string.coins_daily_body_claimed)
                else -> stringResource(R.string.coins_daily_body_available, feature.expeditionTitle)
            },
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
        )

        if (feature != null && !claimedToday) {
            PrimaryActionPill(
                label = stringResource(R.string.coins_daily_go_dig),
                onClick = { onGoDig(feature.expeditionId, feature.plotIndex) },
                pulsing = false,
                laurels = false,
                fill = PillFill.ACTION,
            )
        }
    }
}

/**
 * Invite a friend, honestly: a locally generated code, a share sheet, and
 * a redeem field that can only check what one offline device is actually
 * in a position to check. See [com.clevercorner.relic.data.save.SaveRepository.redeemReferralCode].
 */
@Composable
internal fun ReferralCard(
    code: String,
    redeemed: Boolean,
    message: ReferralResult?,
    onRedeem: (String) -> Unit,
    onMessageShown: () -> Unit,
) {
    val colors = RelicTheme.colors
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }

    LaunchedEffect(message) {
        if (message == null) return@LaunchedEffect
        delay(MessageDismissMillis)
        onMessageShown()
    }

    EarnMethodCard {
        CardTitle(stringResource(R.string.coins_referral_title))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = stringResource(R.string.coins_referral_your_code),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                )
                Text(
                    text = code.ifBlank { "\u2026" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                )
            }
            PrimaryActionPill(
                label = stringResource(R.string.coins_referral_share),
                onClick = {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, context.getString(R.string.coins_share_text, code))
                    }
                    context.startActivity(Intent.createChooser(send, null))
                },
                enabled = code.isNotBlank(),
                pulsing = false,
                laurels = false,
            )
        }

        if (redeemed) {
            Text(
                text = stringResource(R.string.coins_referral_redeemed),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
        } else {
            Text(
                text = stringResource(R.string.coins_referral_redeem_label),
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
            )
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text(stringResource(R.string.coins_referral_redeem_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.action,
                    unfocusedBorderColor = colors.outline,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary,
                ),
            )
            PrimaryActionPill(
                label = stringResource(R.string.coins_referral_redeem_action),
                onClick = { onRedeem(input); input = "" },
                enabled = input.isNotBlank(),
                pulsing = false,
                laurels = false,
            )
        }

        when (message) {
            ReferralResult.SUCCESS -> FeedbackLine(stringResource(R.string.coins_referral_success, CoinEconomy.ReferralReward), colors.gold)
            ReferralResult.SELF_REFERRAL -> FeedbackLine(stringResource(R.string.coins_referral_self), colors.textSecondary)
            ReferralResult.ALREADY_REDEEMED -> FeedbackLine(stringResource(R.string.coins_referral_already), colors.textSecondary)
            ReferralResult.INVALID_CODE -> FeedbackLine(stringResource(R.string.coins_referral_invalid), colors.textSecondary)
            null -> Unit
        }

        Text(
            text = stringResource(R.string.coins_referral_honesty_note),
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
        )
    }
}

@Composable
private fun FeedbackLine(text: String, color: androidx.compose.ui.graphics.Color) {
    Text(text = text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = color)
}
