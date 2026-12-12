package com.clevercorner.relic.ui.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.clevercorner.relic.BuildConfig
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.common.CodeGlyph
import com.clevercorner.relic.ui.common.DialogTone
import com.clevercorner.relic.ui.common.RelicConfirmDialog
import com.clevercorner.relic.ui.common.WarningGlyph
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The debug-only Developer Tools row (expand-in-place), plus the one
 * external intent.
 *
 * Developer Tools had no destination to wire up, and the spec's own rule is
 * explicit: "If a destination is not implemented, flag it for the developer
 * rather than silently creating a fake action." So it gets an honest
 * in-place stand-in instead of a chevron to nowhere.
 */

/**
 * Developer Tools, expanded in place. A destructive whole-catalogue reset
 * behind a confirmation dialog -- see `SaveRepository.resetProgress()` --
 * a coin grant, because testing the unlock till otherwise means restoring
 * twenty patches by hand every install, an ad-free switch to replay the
 * paywall without a store, and a per-expedition progress panel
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
    adFreeOwned: Boolean,
    onToggleAdFree: () -> Unit,
    onShortPass: () -> Unit,
    onPreviewReminder: () -> Unit,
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
        ExpandableRow(
            icon = { tint -> CodeGlyph(tint) },
            title = stringResource(R.string.settings_developer_tools),
            body = stringResource(R.string.settings_developer_tools_body),
            expanded = expanded,
            onToggle = { expanded = !expanded },
            accentColor = errorColor,
        )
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
            DeveloperTool(
                title = stringResource(R.string.settings_debug_ad_free),
                body = stringResource(
                    if (adFreeOwned) R.string.settings_debug_ad_free_on else R.string.settings_debug_ad_free_off,
                ),
                titleColor = colors.textPrimary,
                onClick = onToggleAdFree,
            )
            DeveloperTool(
                title = stringResource(R.string.settings_debug_short_pass),
                body = stringResource(R.string.settings_debug_short_pass_body),
                titleColor = colors.textPrimary,
                onClick = onShortPass,
            )
            DeveloperTool(
                title = stringResource(R.string.settings_debug_preview_reminder),
                body = stringResource(R.string.settings_debug_preview_reminder_body),
                titleColor = colors.textPrimary,
                onClick = onPreviewReminder,
            )
            UpdateMockTools()
            if (debugExpeditions.isNotEmpty()) {
                Column(Modifier.padding(start = SettingsRowTextInset, end = 4.dp, bottom = 12.dp)) {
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
        RelicConfirmDialog(
            title = stringResource(R.string.settings_reset_progress_dialog_title),
            body = stringResource(R.string.settings_reset_progress_dialog_body),
            tone = DialogTone.DANGER,
            emblem = { tint -> WarningGlyph(tint) },
            keepLabel = stringResource(R.string.settings_reset_progress_cancel),
            confirmLabel = stringResource(R.string.settings_reset_progress_confirm),
            onKeep = { confirming = false },
            onConfirm = { confirming = false; onResetProgress() },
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
            .padding(start = SettingsRowTextInset, bottom = 12.dp),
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

/**
 * A Play Store listing -- this app's by default, or another Clever Corner
 * app's by [packageName]. The Play Store app if it is installed, the web
 * listing otherwise. Never a dead button.
 */
fun openPlayStoreListing(context: Context, packageName: String = context.packageName) {
    val storeIntent = Intent(Intent.ACTION_VIEW, "market://details?id=$packageName".toUri()).apply {
        setPackage("com.android.vending")
    }
    try {
        context.startActivity(storeIntent)
    } catch (_: ActivityNotFoundException) {
        val webIntent = Intent(
            Intent.ACTION_VIEW,
            "https://play.google.com/store/apps/details?id=$packageName".toUri(),
        )
        runCatching { context.startActivity(webIntent) }
    }
}
