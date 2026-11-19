package com.clevercorner.relic.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.coins.CoinSparkles
import com.clevercorner.relic.ui.coins.GoldGlow
import com.clevercorner.relic.ui.coins.WalletCard
import com.clevercorner.relic.ui.coins.WalletIconBadge
import com.clevercorner.relic.ui.common.ChevronRightGlyph
import com.clevercorner.relic.ui.common.CoinAmount
import com.clevercorner.relic.ui.common.CoinGlyph
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * Settings' one coin-shaped thing: a single, fancy door into the full
 * wallet, not a second, smaller copy of it.
 *
 * The brief asked for this screen's coin mechanism to be "simplified" --
 * read as: Settings should not grow a balance, a ledger and three earning
 * methods of its own next to the real ones on [com.clevercorner.relic.ui.coins.CoinsScreen].
 * One card, the current balance, a tap through. Everything else about
 * coins lives in exactly one place, which is also the only way the two
 * screens cannot quietly disagree about what the balance is.
 *
 * Cut from [WalletCard] -- the same gold-framed material the wallet itself
 * and Home's hero card are built from -- rather than another plain
 * [SettingsSection] row, because this is the one row on this screen that
 * leads somewhere genuinely rich, and it should look like a door rather
 * than a line item.
 */
@Composable
fun WalletHeroCard(coins: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = RelicTheme.colors

    WalletCard(
        modifier = modifier.clickable(
            role = Role.Button,
            onClickLabel = stringResource(R.string.cd_open_wallet),
            onClick = onClick,
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                GoldGlow(size = 54.dp)
                CoinSparkles(size = 54.dp)
                WalletIconBadge(size = 44.dp) { tint -> CoinGlyph(tint, size = 20.dp) }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.coins_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.heroOnSurface,
                )
                Text(
                    text = stringResource(R.string.settings_wallet_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.heroOnSurfaceMuted,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                CoinAmount(amount = coins, tint = colors.heroOnSurface)
                ChevronRightGlyph(colors.heroOnSurfaceMuted)
            }
        }
    }
}
