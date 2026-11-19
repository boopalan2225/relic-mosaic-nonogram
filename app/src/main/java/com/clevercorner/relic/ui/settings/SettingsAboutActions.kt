package com.clevercorner.relic.ui.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.BuildConfig
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.common.ChevronRightGlyph
import com.clevercorner.relic.ui.common.CodeGlyph
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The two expand-in-place rows in Settings, plus the one external intent.
 *
 * Both rows below exist because the spec's own rule is explicit: "If a
 * destination is not implemented, flag it for the developer rather than
 * silently creating a fake action." Neither How to Play nor Developer
 * Tools had a real destination to wire up, so each gets an honest in-place
 * stand-in instead of a chevron to nowhere.
 */

/**
 * A rules reminder that expands in place rather than opening a screen, and
 * rather than pretending to "replay" a tutorial that does not exist. See
 * `RELIC-MASTER-IMPLEMENTATION.md` section 3 -- the first-launch tutorial
 * itself is still unimplemented, so there is nothing to replay yet.
 */
@Composable
fun HowToPlayRow(icon: @Composable (Color) -> Unit, accentColor: Color = RelicTheme.colors.gold) {
    val colors = RelicTheme.colors
    var expanded by remember { mutableStateOf(false) }

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(role = Role.Button) { expanded = !expanded }
                .semantics(mergeDescendants = true) {}
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconChip(tint = accentColor) { icon(accentColor) }
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.settings_how_to_play),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textPrimary,
                )
                Text(
                    text = stringResource(R.string.settings_how_to_play_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
            ChevronRightGlyph(
                tint = colors.textSecondary,
                modifier = Modifier.rotate(if (expanded) 90f else 0f),
            )
        }
        if (expanded) {
            Text(
                text = stringResource(R.string.settings_how_to_play_detail),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                modifier = Modifier.padding(start = 48.dp, bottom = 12.dp),
            )
        }
    }
}

/**
 * Developer Tools, expanded in place. A destructive whole-catalogue reset
 * behind a confirmation dialog -- see `SaveRepository.resetProgress()` --
 * a coin grant, because testing the unlock till otherwise means restoring
 * twenty patches by hand every install, and a per-expedition progress panel
 * (see [DebugExpeditionList]) for walking any one expedition to any valid
 * state without touching the rest of the catalogue.
 * Gated by [BuildConfig.DEBUG] at the call site in [SettingsScreen]. Tinted
 * with the error colour throughout, not just on the reset label itself --
 * this whole row only exists to get at something destructive.
 */
@Composable
fun DeveloperToolsRow(
    onResetProgress: () -> Unit,
    onGrantCoins: () -> Unit,
    debugExpeditions: List<DebugExpeditionState>,
    onDebugStepProgress: (String, Int) -> Unit,
    onDebugSetComplete: (String) -> Unit,
    onDebugSetPurchased: (String, Boolean) -> Unit,
    onDebugClearExpedition: (String) -> Unit,
) {
    val colors = RelicTheme.colors
    val errorColor = MaterialTheme.colorScheme.error
    var expanded by remember { mutableStateOf(false) }
    var confirming by remember { mutableStateOf(false) }

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(role = Role.Button) { expanded = !expanded }
                .semantics(mergeDescendants = true) {}
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconChip(tint = errorColor) { CodeGlyph(errorColor) }
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.settings_developer_tools),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textPrimary,
                )
                Text(
                    text = stringResource(R.string.settings_developer_tools_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
            ChevronRightGlyph(
                tint = colors.textSecondary,
                modifier = Modifier.rotate(if (expanded) 90f else 0f),
            )
        }
        if (expanded) {
            DeveloperTool(
                title = stringResource(R.string.settings_reset_progress),
                body = stringResource(R.string.settings_reset_progress_body),
                titleColor = errorColor,
                onClick = { confirming = true },
            )
            DeveloperTool(
                title = stringResource(R.string.settings_grant_coins),
                body = stringResource(R.string.settings_grant_coins_body),
                titleColor = colors.textPrimary,
                onClick = onGrantCoins,
            )
            if (debugExpeditions.isNotEmpty()) {
                Column(Modifier.padding(start = 48.dp, end = 4.dp, bottom = 12.dp)) {
                    Text(
                        text = stringResource(R.string.settings_debug_progress_header),
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = stringResource(R.string.settings_debug_progress_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                    DebugExpeditionList(
                        expeditions = debugExpeditions,
                        onStepProgress = onDebugStepProgress,
                        onSetComplete = onDebugSetComplete,
                        onSetPurchased = onDebugSetPurchased,
                        onClearExpedition = onDebugClearExpedition,
                    )
                }
            }
        }
    }

    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(R.string.settings_reset_progress_dialog_title)) },
            text = { Text(stringResource(R.string.settings_reset_progress_dialog_body)) },
            confirmButton = {
                TextButton(onClick = { confirming = false; onResetProgress() }) {
                    Text(
                        text = stringResource(R.string.settings_reset_progress_confirm),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }) {
                    Text(stringResource(R.string.settings_reset_progress_cancel))
                }
            },
        )
    }
}

/**
 * One indented tool under the Developer Tools header.
 *
 * Extracted the moment there was a second one: two hand-rolled copies of
 * the same indented title-and-body row is exactly how the indent on one of
 * them ends up 4dp off a release later.
 */
@Composable
private fun DeveloperTool(
    title: String,
    body: String,
    titleColor: Color,
    onClick: () -> Unit,
) {
    val colors = RelicTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(start = 48.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = titleColor,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
        }
    }
}

/** Play Store if it is installed, the web listing otherwise. Never a dead button. */
fun openPlayStoreListing(context: Context) {
    val packageName = context.packageName
    val storeIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")).apply {
        setPackage("com.android.vending")
    }
    try {
        context.startActivity(storeIntent)
    } catch (_: ActivityNotFoundException) {
        val webIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://play.google.com/store/apps/details?id=$packageName"),
        )
        context.startActivity(webIntent)
    }
}
