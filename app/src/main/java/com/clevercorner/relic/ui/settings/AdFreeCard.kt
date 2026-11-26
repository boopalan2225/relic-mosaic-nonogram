package com.clevercorner.relic.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.adfree.SandTimer
import com.clevercorner.relic.ui.adfree.passTimeText
import com.clevercorner.relic.ui.coins.WalletCard
import com.clevercorner.relic.ui.coins.WalletIconBadge
import com.clevercorner.relic.ui.common.StarGlyph
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The one ad switch, at the top of Settings.
 *
 * It replaces what used to be two controls -- a "Go ad-free" card and a
 * separate "Show ads" switch -- that said different things about the same
 * state and could disagree. One card now owns the whole story, and the switch
 * is simply *"ads are off right now"*: on for an owner who has them off, on
 * for anyone with ad-free time banked, off for everybody else.
 *
 * Titled for what the player wants, not for the thing being turned off:
 * nobody switches ads **on** on purpose, so a row called "Show ads" asks them
 * to do something they never would. Settings is where the whole offer lives;
 * while time is banked, the timer pill (see `AdFreeTimerPill`) reminds a
 * player of it elsewhere.
 *
 * The three states are the same card, so the same place always tells the
 * truth: an owner sees a thank-you and a switch for the rare day they want
 * the banners back; someone with time banked sees the sand clock in the
 * card's icon and the time left in its line; everyone else sees the offer.
 * Turning the switch on without owning the purchase never flips it -- it
 * opens the options, and the switch stays where it was.
 *
 * @param adsEnabled whether the banner and the videos between levels are on.
 * @param passSecondsLeft ad-free seconds banked from watching ads; zero for none.
 * @param onAdFreeChange the player asked for ad-free [on] or off. The caller
 *   decides what that means for an owner (a preference) or anyone else (the paywall).
 */
@Composable
fun AdFreeCard(
    owned: Boolean,
    adsEnabled: Boolean,
    passSecondsLeft: Int,
    onAdFreeChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RelicTheme.colors
    val hasPass = passSecondsLeft > 0 && !owned

    WalletCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            WalletIconBadge(size = 44.dp) { tint ->
                if (hasPass) {
                    SandTimer(secondsLeft = passSecondsLeft, width = 17.dp)
                } else {
                    StarGlyph(tint, size = 22.dp)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.settings_adfree),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.heroOnSurface,
                )
                Text(
                    text = when {
                        owned -> stringResource(R.string.settings_adfree_body_owned)
                        hasPass -> stringResource(R.string.settings_adfree_body_pass, passTimeText(passSecondsLeft))
                        else -> stringResource(R.string.settings_adfree_body)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.heroOnSurfaceMuted,
                )
            }
            SettingsSwitch(
                checked = owned || !adsEnabled,
                onCheckedChange = onAdFreeChange,
                accentColor = colors.gold,
                enabled = !owned,
            )
        }
    }
}
