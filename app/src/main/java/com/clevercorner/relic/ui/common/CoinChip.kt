package com.clevercorner.relic.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * Coins, written down: a struck coin and a number.
 *
 * The atom every money-shaped thing in the app is built from -- the purse
 * in a header, the price on a locked card, the reward on a finished plot.
 * One composable so a coin is always the same object at the same weight
 * beside its figure, rather than three Rows that agree today and drift by
 * two dp each the next time one of them is touched.
 *
 * The glyph is marked decorative by folding both parts into a single
 * spoken label: "12 coins" is one fact, and a screen reader announcing an
 * unlabelled image followed by a bare numeral is two-thirds of one.
 */
@Composable
fun CoinAmount(
    amount: Int,
    tint: Color,
    modifier: Modifier = Modifier,
    glyphSize: Dp = 16.dp,
    style: TextStyle = MaterialTheme.typography.labelLarge,
) {
    val spoken = stringResource(R.string.coins_amount, amount)
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoinGlyph(tint, size = glyphSize)
        Text(
            text = amount.toString(),
            style = style,
            fontWeight = FontWeight.Bold,
            color = tint,
        )
    }
}

/**
 * The purse, as a gold-framed chip.
 *
 * Cut from [heroSurfaceGradient] and ruled with [goldFrame], the same
 * material as Home's doors and the Settings pill, so the balance reads as
 * another object on the table rather than a HUD element bolted over the
 * painting.
 *
 * @param onClick optional, and the one thing that makes this a button
 *   rather than a readout: every screen that shows the purse also wants it
 *   to be the door into the wallet (recent activity, the earning methods,
 *   the referral code). Null where it is purely informational -- today,
 *   nowhere; kept for a screen that wants the number without the door.
 */
@Composable
fun CoinPurse(coins: Int, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(percent = 50)

    Row(
        modifier = modifier
            .clip(shape)
            .background(heroSurfaceGradient())
            .border(FrameWidth, goldFrame(), shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        role = Role.Button,
                        onClickLabel = stringResource(R.string.cd_open_wallet),
                        onClick = onClick,
                    )
                } else Modifier,
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // heroOnSurface rather than gold: the chip's own fill is already
        // warm, and gold-on-gold is the one pairing in this palette that
        // cannot be made to clear 4.5:1 in both themes.
        CoinAmount(amount = coins, tint = colors.heroOnSurface)
    }
}
