package com.clevercorner.relic.ui.settings

import android.content.Context
import android.media.AudioManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.BuildConfig
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.common.InfoGlyph
import com.clevercorner.relic.ui.common.LockGlyph
import com.clevercorner.relic.ui.common.OverlapSquaresGlyph
import com.clevercorner.relic.ui.common.PlayGlyph
import com.clevercorner.relic.ui.common.HapticGlyph
import com.clevercorner.relic.ui.common.ScreenHeader
import com.clevercorner.relic.ui.common.SpeakerGlyph
import com.clevercorner.relic.ui.common.StarGlyph
import com.clevercorner.relic.ui.theme.RelicTheme
import com.clevercorner.relic.ui.theme.ThemeMode

/**
 * The excavation-wide counts Settings shows under Progress.
 *
 * A plain data holder rather than a ViewModel dependency: Settings stays a
 * dumb renderer of whatever its caller already computed (see
 * [com.clevercorner.relic.ui.catalog.CatalogUiState], which Home and Museum
 * already read these same numbers from).
 */
data class SettingsProgress(
    val expeditionsCompleted: Int,
    val totalExpeditions: Int,
    val plotsRestored: Int,
    val totalPlots: Int,
    val currentExpeditionTitle: String?,
)

/**
 * Settings, redesigned against `ui-idea/Relic_Settings_UI_AI_Agent_Spec.md`.
 *
 * The screen itself lives here; its row vocabulary, theme picker, progress
 * card and About/Debug widgets are split into sibling files in this same
 * package (`SettingsRows.kt`, `SettingsThemePicker.kt`,
 * `SettingsProgressCard.kt`, `SettingsAboutActions.kt`) purely to keep any
 * one file under a readable size -- there is no package boundary between
 * them, and none is meant to be reused outside Settings.
 *
 * ### "Modern museum app, not an ancient museum replica"
 *
 * That line from the spec is the whole brief. Cards are plain: `surface`
 * fill, a hairline `outline` border (new token -- see [RelicTheme]'s
 * `RelicColors`), 18dp corners. No gold frame, no double rule, no laurel
 * sprig. Icon containers are a neutral `surfaceVariant` tint, not a colour
 * borrowed from whatever the row happens to be about -- the spec says it
 * outright: "do not make every icon gold." Gold and teal are spent on
 * exactly three things: the selected theme chip, an active switch, and the
 * two Progress numbers.
 *
 * ### Three theme options, not the spec's two
 *
 * The spec document says Relic has exactly Light and Dark. It doesn't --
 * `ThemeMode` has carried System since the very first settings screen, and
 * System is the shipped default (`GameSaveDto.themeMode = "SYSTEM"`). This
 * implementation keeps System, Light and Dark as three equal chips rather
 * than silently dropping a real, already-persisted user choice to match a
 * design doc that predates it.
 *
 * ### Everything else maps onto what already existed
 *
 * Sound/Haptics/Solid-fill are the same preferences as before, now with a
 * neutral icon chip per spec section 3.3/3.4. Progress is the same
 * `CatalogUiState` aggregate, laid out as the spec's label-over-value plus
 * two stat columns, each with the icon the spec's own table suggests
 * (`CompassGlyph` for Expeditions, `PlotsGlyph` for Plots restored -- both
 * already existed, so this adds no new assets for the section the spec is
 * strictest about keeping plain). About is the same five rows as last
 * round -- the spec lists four (Rate / How to Play / Privacy Policy /
 * About); Terms of Service is kept alongside Privacy Policy because it is
 * already a real, shipped part of this screen and the spec's own rule is
 * "keep existing destinations."
 *
 * ### Two honest flags, not two fake actions
 *
 * `How to Play` has no tutorial to replay -- there isn't one in the
 * codebase (`RELIC-MASTER-IMPLEMENTATION.md` section 3 lists it as future
 * work). It expands in place with a rules reminder instead of a fake
 * "replay" button. `Privacy Policy` and `Terms of Service` have no hosted
 * URL yet, so they stay inactive rows with a "Coming soon" label rather
 * than a chevron that goes nowhere. Both are exactly the spec's own rule:
 * "If a destination is not implemented, flag it... do not silently create
 * a fake action."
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
    onHome: (() -> Unit)? = null,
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
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            SettingsSection(stringResource(R.string.settings_theme)) {
                ThemeChipRow(themeMode, onThemeModeChange)
            }

            SettingsSection(stringResource(R.string.settings_accessibility)) {
                ToggleRow(
                    icon = { OverlapSquaresGlyph(colors.textSecondary) },
                    title = stringResource(R.string.settings_solid_fill),
                    body = stringResource(R.string.settings_solid_fill_body),
                    checked = solidFillMode,
                    onCheckedChange = onSolidFillModeChange,
                )
            }

            SettingsSection(stringResource(R.string.settings_sound_touch)) {
                ToggleRow(
                    icon = { SpeakerGlyph(colors.textSecondary) },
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
                    icon = { HapticGlyph(colors.textSecondary) },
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
                    icon = { StarGlyph(colors.textSecondary) },
                    title = stringResource(R.string.settings_rate),
                    body = stringResource(R.string.settings_rate_body),
                    onClick = { openPlayStoreListing(context) },
                )
                SettingsDivider()
                HowToPlayRow(icon = { PlayGlyph(colors.textSecondary) })
                SettingsDivider()
                InactiveRow(
                    icon = { LockGlyph(colors.textSecondary) },
                    title = stringResource(R.string.about_privacy_policy),
                    body = stringResource(R.string.about_privacy_policy_body),
                )
                SettingsDivider()
                InactiveRow(
                    icon = { LockGlyph(colors.textSecondary) },
                    title = stringResource(R.string.about_terms_of_service),
                    body = stringResource(R.string.about_terms_of_service_body),
                )
                SettingsDivider()
                NavRow(
                    icon = { InfoGlyph(colors.textSecondary) },
                    title = stringResource(R.string.settings_about_relic),
                    body = stringResource(R.string.settings_about_relic_body),
                    onClick = onAbout,
                )
            }

            if (BuildConfig.DEBUG) {
                SettingsSection(stringResource(R.string.settings_debug_section)) {
                    DeveloperToolsRow(onResetProgress = onResetProgress)
                }
            }

            Text(
                text = stringResource(R.string.settings_footer),
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 12.dp),
            )
        }
    }
}
