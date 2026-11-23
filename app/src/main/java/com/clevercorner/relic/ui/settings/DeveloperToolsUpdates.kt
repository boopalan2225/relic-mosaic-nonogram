package com.clevercorner.relic.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.theme.RelicTheme
import com.clevercorner.relic.ui.update.LocalAppUpdates
import com.clevercorner.relic.update.UpdateState

/**
 * Developer Tools: summon any update state without publishing a release.
 *
 * Play offers an update only to an app it installed, and only while a newer
 * build is live, so on a debug build the real store never has anything to
 * say. These buttons pretend it does, through the same banners, the same
 * buttons and the same coordinator production uses -- see
 * [com.clevercorner.relic.update.MockUpdateEngine].
 *
 * The three states are the whole story. *Available* is where a real update
 * begins: tapping *Update* on its banner plays the download out (four
 * seconds, ending in *Ready*), and *Restart* on the second banner ends it.
 * *Downloading* and *Ready* jump straight into the middle and the end, for
 * looking at one banner without waiting. *Clear* stops pretending.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UpdateMockTools() {
    val colors = RelicTheme.colors
    val ui = LocalAppUpdates.current

    Column(Modifier.padding(start = SettingsRowTextInset, end = 4.dp, bottom = 12.dp)) {
        Text(
            text = stringResource(R.string.settings_debug_update_header),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textPrimary,
        )
        Text(
            text = stringResource(R.string.settings_debug_update_body),
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
        )
        Text(
            text = stringResource(
                if (ui.isMock) R.string.settings_debug_update_status_mock else R.string.settings_debug_update_status,
                stateLabel(ui.state),
            ),
            style = MaterialTheme.typography.labelMedium,
            color = colors.textPrimary,
            modifier = Modifier.padding(top = 8.dp),
        )
        FlowRow {
            DebugActionButton(stringResource(R.string.settings_debug_update_available)) {
                ui.debugShow(UpdateState.Available)
            }
            DebugActionButton(stringResource(R.string.settings_debug_update_downloading)) {
                ui.debugShow(UpdateState.Downloading(MidDownload))
            }
            DebugActionButton(stringResource(R.string.settings_debug_update_ready)) {
                ui.debugShow(UpdateState.Ready)
            }
            DebugActionButton(stringResource(R.string.settings_debug_update_clear)) {
                ui.debugShow(null)
            }
        }
    }
}

@Composable
private fun stateLabel(state: UpdateState): String = when (state) {
    UpdateState.UpToDate -> stringResource(R.string.settings_debug_update_none)
    UpdateState.Available -> stringResource(R.string.settings_debug_update_available)
    is UpdateState.Downloading -> stringResource(R.string.settings_debug_update_downloading)
    UpdateState.Ready -> stringResource(R.string.settings_debug_update_ready)
}

/** Where the *Downloading* button parks the strip: far enough to see it fill, not so far it looks done. */
private const val MidDownload = 0.4f
