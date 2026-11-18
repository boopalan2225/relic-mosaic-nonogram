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
import com.clevercorner.relic.ui.common.AdGlyph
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
 * Settings, redesigned against `ui-idea/Relic_Settings_UI_AI_Agent_Spec.md`,
 * then given a second colour pass once that first version shipped looking
 * flatter than the rest of the app.
 *
 * The screen itself lives here; its row vocabulary, theme picker, progress
 * card and About/Debug widgets are split into sibling files in this same
 * package (`SettingsRows.kt`, `SettingsThemePicker.kt`,
 * `SettingsProgressCard.kt`, `SettingsAboutActions.kt`) purely to keep any
 * one file under a readable size -- there is no package boundary between
 * them, and none is meant to be reused outside Settings.
 *
 * ### Why this screen got more colour, and where it went
 *
 * The first pass read the spec's "do not make every icon gold" as "every
 * icon chip should be the same neutral grey," which left the whole screen
 * one shade of plain. That line is better read as "do not wash the screen
 * in one colour" -- so this pass gives each *section* one identity colour,
 * drawn from the three accent tokens [RelicTheme] already defines
 * (`action` teal, `gold`, and `accent` -- Terracotta, previously declared
 * but never actually used anywhere in the app):
 *
 * - **Appearance** -- gold, matching the selected theme chip it already had.
 * - **Accessibility** -- `accent` (Terracotta). Its first real use anywhere.
 * - **Sound & Touch** -- `action` (teal), the same colour its switches
 *   already turned on with.
 * - **Ads** -- gold, reused from Appearance rather than a fourth token: a
 *   single toggle doesn't earn a colour of its own, and gold already reads
 *   as "a plain preference switch" from the theme chips above it.
 * - **Progress** and **About** stay uncoloured at the section level: their
 *   rows already carry their own colour individually (Progress's two stat
 *   numbers; About's Rate/How to Play/About Relic rows), and giving the
 *   *card* a fourth identity on top of that would be noise, not signal.
 * - **Debug** -- the error colour throughout, because the whole section
 *   exists to reach one destructive action.
 *
 * Each colour shows up in exactly three places: a small dot by the section
 * label, a tint on the card's own hairline border, and a wash behind the
 * row's icon (see [IconChip]). The card fill itself stays flat `surface` in
 * every section -- a tinted background behind a page of body text is where
 * "fancy" tips into "illegible," so that part of the original restraint
 * stayed exactly where it was.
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
 * ### Two honest flags, not two fake actions
 *
 * `How to Play` has no tutorial to replay -- there isn't one in the
 * codebase (`RELIC-MASTER-IMPLEMENTATION.md` section 3 lists it as future
 * work). It expands in place with a rules reminder instead of a fake
 * "replay" button. `Privacy Policy` and `Terms of Service` have no hosted
 * URL yet, so they stay inactive rows with a "Coming soon" label and no
 * accent colour of their own -- muted is the cue that these two are not yet
 * fully alive, same as it was before this colour pass.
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
    adsEnabled: Boolean,
    onAdsEnabledChange: (Boolean) -> Unit,
    coins: Int,
    onOpenCoins: () -> Unit,
    progress: SettingsProgress,
    onAbout: () -> Unit,
    onResetProgress: () -> Unit,
    /** Debug-only: tops the purse up so the unlock till can be tested. */
    onGrantCoins: () -> Unit,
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
            WalletHeroCard(coins = coins, onClick = onOpenCoins)

            SettingsSection(stringResource(R.string.settings_theme), accent = colors.gold) {
                ThemeChipRow(themeMode, onThemeModeChange)
            }

            SettingsSection(stringResource(R.string.settings_accessibility), accent = colors.accent) {
                ToggleRow(
                    icon = { tint -> OverlapSquaresGlyph(tint) },
                    title = stringResource(R.string.settings_solid_fill),
                    body = stringResource(R.string.settings_solid_fill_body),
                    checked = solidFillMode,
                    onCheckedChange = onSolidFillModeChange,
                    accentColor = colors.accent,
                )
            }

            SettingsSection(stringResource(R.string.settings_sound_touch), accent = colors.action) {
                ToggleRow(
                    icon = { tint -> SpeakerGlyph(tint) },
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
                    icon = { tint -> HapticGlyph(tint) },
                    title = stringResource(R.string.settings_haptics),
                    body = stringResource(R.string.settings_haptics_body),
                    checked = hapticsEnabled,
                    onCheckedChange = { enabled ->
                        onHapticsEnabledChange(enabled)
                        if (enabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                )
            }

            SettingsSection(stringResource(R.string.settings_ads), accent = colors.gold) {
                ToggleRow(
                    icon = { tint -> AdGlyph(tint) },
                    title = stringResource(R.string.settings_show_ads),
                    body = stringResource(R.string.settings_show_ads_body),
                    checked = adsEnabled,
                    onCheckedChange = onAdsEnabledChange,
                    accentColor = colors.gold,
                )
            }

            SettingsSection(stringResource(R.string.settings_progress)) {
                ProgressSummary(progress)
            }

            SettingsSection(stringResource(R.string.settings_about)) {
                NavRow(
                    icon = { tint -> StarGlyph(tint) },
                    title = stringResource(R.string.settings_rate),
                    body = stringResource(R.string.settings_rate_body),
                    onClick = { openPlayStoreListing(context) },
                    accentColor = colors.gold,
                )
                SettingsDivider()
                HowToPlayRow(icon = { tint -> PlayGlyph(tint) })
                SettingsDivider()
                InactiveRow(
                    icon = { tint -> LockGlyph(tint) },
                    title = stringResource(R.string.about_privacy_policy),
                    body = stringResource(R.string.about_privacy_policy_body),
                )
                SettingsDivider()
                InactiveRow(
                    icon = { tint -> LockGlyph(tint) },
                    title = stringResource(R.string.about_terms_of_service),
                    body = stringResource(R.string.about_terms_of_service_body),
                )
                SettingsDivider()
                NavRow(
                    icon = { tint -> InfoGlyph(tint) },
                    title = stringResource(R.string.settings_about_relic),
                    body = stringResource(R.string.settings_about_relic_body),
                    onClick = onAbout,
                    accentColor = colors.accent,
                )
            }

            if (BuildConfig.DEBUG) {
                SettingsSection(
                    stringResource(R.string.settings_debug_section),
                    accent = MaterialTheme.colorScheme.error,
                ) {
                    DeveloperToolsRow(
                    onResetProgress = onResetProgress,
                    onGrantCoins = onGrantCoins,
                )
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
