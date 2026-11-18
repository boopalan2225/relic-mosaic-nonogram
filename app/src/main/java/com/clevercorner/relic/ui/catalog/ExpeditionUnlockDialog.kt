package com.clevercorner.relic.ui.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.common.CoinAmount
import com.clevercorner.relic.ui.common.FrameInset
import com.clevercorner.relic.ui.common.FrameWidth
import com.clevercorner.relic.ui.common.InnerRuleWidth
import com.clevercorner.relic.ui.common.LaurelSprigGlyph
import com.clevercorner.relic.ui.common.PrimaryActionPill
import com.clevercorner.relic.ui.common.goldFrame
import com.clevercorner.relic.ui.common.heroSurfaceGradient
import com.clevercorner.relic.ui.common.innerHighlight
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The till: where coins become an expedition.
 *
 * Shown when a player taps a locked-but-purchasable card. Deliberately a
 * framed object cut from [heroSurfaceGradient] rather than a Material
 * `AlertDialog` -- every other surface in Relic that asks for a decision
 * is a gold-ruled panel, and a stock dialog would be the only place in the
 * app that looks like the operating system instead of the game.
 *
 * **It always names the free road first.** The coin path exists so an
 * impatient player is not stuck, not so a patient one feels cheated;
 * leading with "finish X and this opens for nothing" keeps the purchase an
 * option rather than a toll. For the same reason there is no hard sell
 * when the purse is short -- just the gap, a straight path to the wallet
 * screen for closing it honestly, and nowhere pretending to sell coins
 * directly, because there is nothing in this app that does.
 *
 * @param blockedBy the expedition whose completion would open this one for
 *   free, if the catalogue has one to name.
 * @param onEarnMoreCoins where "short by N coins" sends the player. Only
 *   shown when the purse cannot cover [summary]'s price.
 */
@Composable
fun ExpeditionUnlockDialog(
    summary: ExpeditionSummary,
    coins: Int,
    blockedBy: ExpeditionSummary?,
    onDismiss: () -> Unit,
    onUnlock: () -> Unit,
    onEarnMoreCoins: () -> Unit,
) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(22.dp)
    val affordable = summary.isAffordable(coins)

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(heroSurfaceGradient())
                .border(FrameWidth, goldFrame(), shape)
                .padding(FrameInset)
                .border(InnerRuleWidth, innerHighlight(), shape)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LaurelSprigGlyph(colors.heroOnSurfaceMuted)
                Text(
                    text = stringResource(R.string.unlock_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.heroOnSurface,
                    textAlign = TextAlign.Center,
                )
                LaurelSprigGlyph(colors.heroOnSurfaceMuted, mirrored = true)
            }

            Text(
                text = summary.expedition.title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.heroOnSurface,
                textAlign = TextAlign.Center,
            )

            Text(
                text = blockedBy
                    ?.let { stringResource(R.string.unlock_free_path, it.expedition.title) }
                    ?: stringResource(R.string.unlock_free_path_unknown),
                style = MaterialTheme.typography.bodySmall,
                color = colors.heroOnSurfaceMuted,
                textAlign = TextAlign.Center,
            )

            LedgerRow(
                label = stringResource(R.string.unlock_price_label),
                amount = summary.unlockCost,
            )
            LedgerRow(
                label = stringResource(R.string.unlock_purse_label),
                amount = coins,
            )

            PrimaryActionPill(
                label = stringResource(R.string.unlock_confirm, summary.unlockCost),
                onClick = onUnlock,
                enabled = affordable,
                // A pill that cannot be pressed should not beckon, and one
                // that spends the player's savings should not hurry them.
                pulsing = false,
                laurels = false,
                modifier = Modifier.fillMaxWidth(),
            )

            if (!affordable) {
                Text(
                    text = stringResource(
                        R.string.unlock_short_by,
                        summary.unlockCost - coins,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.heroOnSurfaceMuted,
                    textAlign = TextAlign.Center,
                )
                TextButton(onClick = onEarnMoreCoins) {
                    Text(
                        text = stringResource(R.string.unlock_earn_more),
                        color = colors.heroOnSurface,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.unlock_dismiss),
                    color = colors.heroOnSurfaceMuted,
                )
            }
        }
    }
}

/** One line of the little ledger: what it costs, what you have. */
@Composable
private fun LedgerRow(label: String, amount: Int) {
    val colors = RelicTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = colors.heroOnSurfaceMuted,
        )
        CoinAmount(amount = amount, tint = colors.heroOnSurface)
    }
}

/**
 * Which card, if any, is waiting on a purchase decision.
 *
 * Holds an **id** rather than the summary itself, so the dialog keeps
 * redrawing against live state: buy something and the purse behind the
 * dialog is already the new number, rather than a snapshot taken at the
 * moment of the tap.
 */
@Stable
class UnlockPrompt {
    var pendingId: String? by mutableStateOf(null)
        private set

    fun ask(expeditionId: String) {
        pendingId = expeditionId
    }

    fun dismiss() {
        pendingId = null
    }
}

@Composable
fun rememberUnlockPrompt(): UnlockPrompt = remember { UnlockPrompt() }

/**
 * Renders the till for whatever [prompt] is holding, and nothing at all
 * when it holds nothing.
 *
 * Every screen that shows [com.clevercorner.relic.ui.common.ExpeditionCard]s
 * needs exactly this, and "exactly this" is three lines of plumbing nobody
 * should write twice -- the Museum and the category browser differ in how
 * they lay cards out, not in what happens when one is tapped.
 */
@Composable
fun ExpeditionUnlockHost(
    prompt: UnlockPrompt,
    state: CatalogUiState,
    onUnlock: (ExpeditionSummary) -> Unit,
    onEarnMoreCoins: () -> Unit,
) {
    val pending = prompt.pendingId ?: return
    val summary = state.summaries.firstOrNull { it.expedition.id == pending } ?: return

    ExpeditionUnlockDialog(
        summary = summary,
        coins = state.coins,
        blockedBy = state.predecessorOf(summary.expedition.id),
        onDismiss = prompt::dismiss,
        onUnlock = {
            onUnlock(summary)
            prompt.dismiss()
        },
        onEarnMoreCoins = {
            prompt.dismiss()
            onEarnMoreCoins()
        },
    )
}
