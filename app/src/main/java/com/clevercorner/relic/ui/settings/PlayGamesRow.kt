package com.clevercorner.relic.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.clevercorner.relic.R
import com.clevercorner.relic.data.games.PlayGamesStatus
import com.clevercorner.relic.ui.common.CheckGlyph
import com.clevercorner.relic.ui.common.ChevronRightGlyph
import com.clevercorner.relic.ui.common.LockGlyph
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The Google Play Games account row: connected, or an invitation to sign in.
 *
 * Only the signed-out state is tappable, and it says so the same way every
 * other leaving-Settings row does -- a chevron and the whole row as the
 * button. Connected and checking rows carry no chevron, because there is
 * nothing to press ("do not show a control that looks interactive if it has
 * no action", the same rule as [InactiveRow]).
 */
@Composable
fun PlayGamesRow(status: PlayGamesStatus, onSignIn: () -> Unit) {
    val colors = RelicTheme.colors
    val title = stringResource(R.string.settings_play_games)
    val signedOut = status == PlayGamesStatus.SIGNED_OUT
    val connected = status == PlayGamesStatus.SIGNED_IN

    SettingsRow(
        icon = { tint -> if (connected) CheckGlyph(tint) else LockGlyph(tint) },
        title = title,
        body = stringResource(
            when (status) {
                PlayGamesStatus.SIGNED_IN -> R.string.settings_play_games_connected_body
                PlayGamesStatus.SIGNED_OUT -> R.string.settings_play_games_signed_out_body
                PlayGamesStatus.CHECKING -> R.string.settings_play_games_checking_body
            },
        ),
        modifier = if (signedOut) {
            Modifier.clickable(
                onClickLabel = stringResource(R.string.settings_play_games_sign_in),
                role = Role.Button,
                onClick = onSignIn,
            )
        } else {
            Modifier
        },
        accentColor = if (connected) colors.action else colors.gold,
    ) {
        Text(
            text = stringResource(
                when (status) {
                    PlayGamesStatus.SIGNED_IN -> R.string.settings_play_games_connected
                    PlayGamesStatus.SIGNED_OUT -> R.string.settings_play_games_sign_in
                    PlayGamesStatus.CHECKING -> R.string.settings_play_games_checking
                },
            ),
            style = MaterialTheme.typography.labelLarge,
            color = if (signedOut) colors.gold else colors.textSecondary,
        )
        if (signedOut) ChevronRightGlyph(colors.textSecondary)
    }
}
