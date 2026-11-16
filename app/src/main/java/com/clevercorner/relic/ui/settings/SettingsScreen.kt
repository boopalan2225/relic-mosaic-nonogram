package com.clevercorner.relic.ui.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.BuildConfig
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.common.BookGlyph
import com.clevercorner.relic.ui.common.ChevronRightGlyph
import com.clevercorner.relic.ui.common.GearGlyph
import com.clevercorner.relic.ui.common.InfoGlyph
import com.clevercorner.relic.ui.common.LightbulbGlyph
import com.clevercorner.relic.ui.common.LockGlyph
import com.clevercorner.relic.ui.common.ScreenHeader
import com.clevercorner.relic.ui.common.WreathGlyph
import com.clevercorner.relic.ui.theme.RelicTheme
import com.clevercorner.relic.ui.theme.ThemeMode

/**
 * The excavation-wide counts Settings shows under Progress.
 *
 * A plain data holder rather than a ViewModel dependency: Settings stays a
 * dumb renderer of whatever its caller already computed (see
 * [com.clevercorner.relic.ui.catalog.CatalogUiState], which Home and Museum
 * already read these same numbers from), and stays trivially previewable.
 */
data class SettingsProgress(
    val expeditionsCompleted: Int,
    val totalExpeditions: Int,
    val plotsRestored: Int,
    val totalPlots: Int,
    val currentExpeditionTitle: String?,
)

/**
 * Settings.
 *
 * ### Every section is a card, every card has a gold rule
 *
 * This was a bare list of text on the page background. The gold-bordered
 * surface card is not a new idea introduced for this screen -- it is
 * [com.clevercorner.relic.ui.puzzle.HintCard]'s exact treatment, reused
 * rather than reinvented, so Settings finally looks like it belongs to the
 * same excavation as the rest of the app instead of a stock preferences list.
 *
 * ### The Switch bug this fixed
 *
 * `Switch`'s *unchecked* track/thumb/border read from the Material color
 * roles `outline` and `surfaceContainerHighest`. [RelicTheme]'s
 * `toMaterialScheme()` only ever set eleven roles -- primary, background,
 * surface and friends -- so those two fell back to Compose's baseline
 * Material palette: a cool purple-grey that has nothing to do with Relic's
 * cream-and-teal or navy-and-gold themes, and differs enough between light
 * and dark to read as "the colours don't match" rather than "the palette is
 * warm". [ToggleRow] now hands `Switch` explicit [RelicColors]-derived
 * colours for every state, so there is no role left for Material to guess.
 *
 * ### Sound and haptics still demonstrate themselves
 *
 * Turning a toggle on plays `AudioManager.FX_KEY_CLICK` or fires a haptic
 * tick right there -- system-provided feedback, no shipped audio asset
 * required. See `SETTINGS-PLAN.md` for wiring these into actual board taps.
 *
 * ### About, flattened to match the reference pattern
 *
 * Rate / How to Play / Privacy Policy / Terms / About are five flat rows in
 * one card, not a row that opens a screen that opens more rows. Rate and
 * the two legal placeholders never leave this screen in a way that creates
 * a new destination; only About pushes to the one dedicated screen left,
 * for exactly the stuff that doesn't fit a single row (name, tagline,
 * version, credits).
 *
 * ### Developer Tools
 *
 * Gated on [BuildConfig.DEBUG] so a release build never ships a card whose
 * entire purpose is destructive to a player's save.
 */
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    solidFillMode: Boolean,
    onSolidFillModeChange: (Boolean) -> Unit,
    soundEnabled: Boolean,
    onSoundEnabledChange: (Boolean) -> Unit,
    hapticsEnabled: Boolean,
    onHapticsEnabledChange: (Boolean) -> Unit,
    progress: SettingsProgress,
    onAbout: () -> Unit,
    onResetProgress: () -> Unit,
    onBack: () -> Unit,
    onHome: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = RelicTheme.colors
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        ScreenHeader(title = stringResource(R.string.settings_title), onBack = onBack, onHome = onHome)

        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            SettingsSection(stringResource(R.string.settings_theme)) {
                Column(Modifier.selectableGroup()) {
                    ThemeMode.entries.forEachIndexed { index, mode ->
                        if (index > 0) SettingsDivider()
                        ThemeRow(
                            mode = mode,
                            selected = themeMode == mode,
                            onSelect = { onThemeModeChange(mode) },
                        )
                    }
                }
            }

            SettingsSection(stringResource(R.string.settings_accessibility)) {
                ToggleRow(
                    title = stringResource(R.string.settings_solid_fill),
                    body = stringResource(R.string.settings_solid_fill_body),
                    checked = solidFillMode,
                    onCheckedChange = onSolidFillModeChange,
                )
            }

            SettingsSection(stringResource(R.string.settings_sound_touch)) {
                ToggleRow(
                    title = stringResource(R.string.settings_sound_effects),
                    body = stringResource(R.string.settings_sound_effects_body),
                    checked = soundEnabled,
                    onCheckedChange = { enabled ->
                        onSoundEnabledChange(enabled)
                        if (enabled) audioManager?.playSoundEffect(AudioManager.FX_KEY_CLICK)
                    },
                )
                SettingsDivider()
                ToggleRow(
                    title = stringResource(R.string.settings_haptics),
                    body = stringResource(R.string.settings_haptics_body),
                    checked = hapticsEnabled,
                    onCheckedChange = { enabled ->
                        onHapticsEnabledChange(enabled)
                        if (enabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                )
            }

            SettingsSection(stringResource(R.string.settings_progress)) {
                ProgressSummary(progress)
            }

            SettingsSection(stringResource(R.string.settings_about)) {
                NavRow(
                    icon = { IconChip(colors.gold) { WreathGlyph(colors.gold) } },
                    title = stringResource(R.string.settings_rate),
                    body = stringResource(R.string.settings_rate_body),
                    onClick = { openPlayStoreListing(context) },
                )
                SettingsDivider()
                HowToPlayRow(icon = { IconChip(colors.action) { LightbulbGlyph(colors.action) } })
                SettingsDivider()
                InactiveRow(
                    icon = { IconChip(colors.textSecondary) { LockGlyph(colors.textSecondary) } },
                    title = stringResource(R.string.about_privacy_policy),
                )
                SettingsDivider()
                InactiveRow(
                    icon = { IconChip(colors.textSecondary) { BookGlyph(colors.textSecondary) } },
                    title = stringResource(R.string.about_terms_of_service),
                )
                SettingsDivider()
                NavRow(
                    icon = { IconChip(colors.action) { InfoGlyph(colors.action) } },
                    title = stringResource(R.string.settings_about),
                    body = null,
                    onClick = onAbout,
                )
            }

            if (BuildConfig.DEBUG) {
                SettingsSection(stringResource(R.string.settings_developer_tools)) {
                    DeveloperToolsCard(onResetProgress = onResetProgress)
                }
            }
        }
    }
}

/** A section label plus the gold-bordered card every settings group lives in. */
@Composable
private fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    val colors = RelicTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
        )
        val shape = RoundedCornerShape(12.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface, shape)
                .border(1.dp, colors.gold, shape)
                .padding(horizontal = 16.dp),
            content = content,
        )
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(color = RelicTheme.colors.gridLine)
}

/**
 * One title/body/switch row. Backs Solid-fill mode, Sound effects and
 * Haptics alike, and is the one place [Switch] colours are specified --
 * see the Switch bug note on [SettingsScreen].
 */
@Composable
private fun ToggleRow(title: String, body: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val colors = RelicTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = checked, onValueChange = onCheckedChange, role = Role.Switch),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary)
            Text(body, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.surface,
                checkedTrackColor = colors.action,
                checkedBorderColor = colors.action,
                uncheckedThumbColor = colors.textSecondary,
                uncheckedTrackColor = colors.surface,
                uncheckedBorderColor = colors.textSecondary,
            ),
        )
    }
}

/** A tinted rounded square behind a glyph -- the one bit of "icon avatar" flair the reference uses well. */
@Composable
private fun IconChip(tint: Color, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(tint.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
        content = { content() },
    )
}

/** One icon/title/body/chevron row that leaves Settings -- to another screen or another app. */
@Composable
private fun NavRow(icon: @Composable () -> Unit, title: String, body: String?, onClick: () -> Unit) {
    val colors = RelicTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClickLabel = title, role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        icon()
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary)
            if (body != null) {
                Text(body, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            }
        }
        ChevronRightGlyph(colors.textSecondary)
    }
}

/**
 * A row with no interaction at all -- not a disabled button, since there is
 * nothing a disabled button would eventually re-enable to. "Coming soon" is
 * the only cue a sighted user gets, so this skips `clickable` entirely
 * rather than relying on `enabled = false`, which a screen reader might
 * still announce as a button.
 */
@Composable
private fun InactiveRow(icon: @Composable () -> Unit, title: String) {
    val colors = RelicTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        icon()
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textSecondary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = stringResource(R.string.about_coming_soon),
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
        )
    }
}

/**
 * The overall dig, at a glance: how many expeditions are finished and how
 * many plots across all of them are restored, plus a reminder of whatever
 * is currently open. Same counts Home and Museum already show per-expedition
 * -- gathered here rather than recomputed, since [SettingsProgress] is
 * handed in already summed. Numbers borrow [RelicColors.action] and
 * [RelicColors.gold] rather than a flat text colour, the same way the
 * reference screenshot colours its stat numbers -- but from Relic's own
 * palette, not a copied blue/green/amber.
 */
@Composable
private fun ProgressSummary(progress: SettingsProgress) {
    val colors = RelicTheme.colors
    Column(
        modifier = Modifier.padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = progress.currentExpeditionTitle
                ?.let { stringResource(R.string.settings_progress_current, it) }
                ?: stringResource(R.string.settings_progress_none),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            StatColumn(
                value = "${progress.expeditionsCompleted} / ${progress.totalExpeditions}",
                label = stringResource(R.string.settings_progress_expeditions),
                valueColor = colors.action,
            )
            StatColumn(
                value = "${progress.plotsRestored} / ${progress.totalPlots}",
                label = stringResource(R.string.settings_progress_plots),
                valueColor = colors.gold,
            )
        }
    }
}

@Composable
private fun RowScope.StatColumn(value: String, label: String, valueColor: Color) {
    val colors = RelicTheme.colors
    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = valueColor)
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
    }
}

/**
 * A rules reminder that expands in place rather than opening a screen for
 * four sentences. There is no replayable first-launch tutorial to point at
 * yet (see `RELIC-MASTER-IMPLEMENTATION.md` section 3); this is the interim
 * answer to "wait, how do the clues work again?".
 */
@Composable
private fun HowToPlayRow(icon: @Composable () -> Unit) {
    val colors = RelicTheme.colors
    var expanded by remember { mutableStateOf(false) }

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(role = Role.Button) { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            icon()
            Text(
                text = stringResource(R.string.settings_how_to_play),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            ChevronRightGlyph(
                tint = colors.textSecondary,
                modifier = Modifier.rotate(if (expanded) 90f else 0f),
            )
        }
        if (expanded) {
            Text(
                text = stringResource(R.string.settings_how_to_play_body),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                modifier = Modifier.padding(bottom = 12.dp),
            )
        }
    }
}

/**
 * Developer Tools, expanded in place like How to Play. The only tool today
 * is a destructive reset behind a confirmation dialog -- see
 * `SaveRepository.resetProgress()`. More tools append here as they're
 * needed; this is not a panel designed ahead of what it holds.
 */
@Composable
private fun DeveloperToolsCard(onResetProgress: () -> Unit) {
    val colors = RelicTheme.colors
    var expanded by remember { mutableStateOf(false) }
    var confirming by remember { mutableStateOf(false) }

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(role = Role.Button) { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconChip(colors.textSecondary) { GearGlyph(colors.textSecondary) }
            Text(
                text = if (expanded) {
                    stringResource(R.string.settings_developer_tools)
                } else {
                    stringResource(R.string.settings_developer_tools_body)
                },
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            ChevronRightGlyph(
                tint = colors.textSecondary,
                modifier = Modifier.rotate(if (expanded) 90f else 0f),
            )
        }
        if (expanded) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button) { confirming = true }
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_reset_progress),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Text(
                        text = stringResource(R.string.settings_reset_progress_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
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

/** Play Store if it is installed, the web listing otherwise. Never a dead button. */
private fun openPlayStoreListing(context: Context) {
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

@Composable
private fun ThemeRow(mode: ThemeMode, selected: Boolean, onSelect: () -> Unit) {
    val colors = RelicTheme.colors
    val label = stringResource(
        when (mode) {
            ThemeMode.SYSTEM -> R.string.settings_theme_system
            ThemeMode.LIGHT -> R.string.settings_theme_light
            ThemeMode.DARK -> R.string.settings_theme_dark
        }
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(
                selected = selected,
                onClick = onSelect,
                role = Role.RadioButton,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(
                selectedColor = colors.action,
                unselectedColor = colors.textSecondary,
            ),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textPrimary,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}
