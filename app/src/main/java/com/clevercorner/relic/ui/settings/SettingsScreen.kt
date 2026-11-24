package com.clevercorner.relic.ui.settings

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.BuildConfig
import com.clevercorner.relic.data.games.PlayGamesStatus
import com.clevercorner.relic.R
import com.clevercorner.relic.data.studio.StudioApp
import com.clevercorner.relic.nudge.RemindersToggle
import com.clevercorner.relic.ui.common.BellGlyph
import com.clevercorner.relic.ui.common.InfoGlyph
import com.clevercorner.relic.ui.common.LocalFeedback
import com.clevercorner.relic.ui.common.LockGlyph
import com.clevercorner.relic.ui.common.OverlapSquaresGlyph
import com.clevercorner.relic.ui.common.PlayGlyph
import com.clevercorner.relic.ui.common.HapticGlyph
import com.clevercorner.relic.ui.common.LaurelFlourish
import com.clevercorner.relic.ui.common.PaintedScreenHeader
import com.clevercorner.relic.ui.common.safeBottomPadding
import com.clevercorner.relic.ui.common.SpeakerGlyph
import com.clevercorner.relic.ui.common.StarGlyph
import com.clevercorner.relic.ui.theme.RelicTheme
import com.clevercorner.relic.ui.update.UpdateBannerSlot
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
 * ### One colour, not four -- and why that changed twice
 *
 * An earlier pass gave each section its own identity colour -- gold for
 * Appearance, `accent` (Terracotta) for Accessibility, `action` (teal) for
 * Sound & Touch, gold again for Ads, error-red for Debug -- on the theory
 * that "do not wash the screen in one colour" meant each *section* should
 * pick a different one. In practice five sections in five hues read as a
 * colour-picker demo, not a settings screen, and it fought the one thing
 * every other screen in this app agrees on: Home's hero card, its two
 * doors and its CTA pill are deliberately *the same material at different
 * sizes* -- see [com.clevercorner.relic.ui.coins.WalletCard]'s own doc for
 * that rule stated outright. A different accent per card was Settings
 * inventing a colour system the rest of the app has never used.
 *
 * So every section below now shares one identity colour: `gold`, the one
 * every framed object on Home is already cut from. **Debug is the one
 * exception**, and deliberately so -- its error-red is not decoration
 * competing for attention, it is the same universal "this is destructive"
 * signal every platform uses, carrying real information a second gold
 * section would not.
 *
 * Each section is a card cut from Home's own parts: a ribbon straddling its
 * top edge (the "CURRENT EXPEDITION" device), a gold two-rule frame (see
 * [goldFrame]/[innerHighlight]) and a wash behind its rows' icons (see
 * [IconChip]). The screen opens on the same painted band the Map and Puzzle
 * wear ([PaintedScreenHeader]) and closes on Home's laurels. The card fill
 * itself stays flat `surface` in every section -- a tinted background behind
 * a page of body text is where "fancy" tips into "illegible."
 *
 * Settings carries no ad banner: the one ad slot lives in `RelicNavHost` and
 * is shown on the map and the puzzle only.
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
 * ### Legal pages live in the app
 *
 * `Privacy Policy` and `Terms of Service` open [LegalScreen] in place, so
 * the text works offline and ships in the same build as the behaviour it
 * describes. `How to Play` opens the animated walkthrough in `ui/tutorial`.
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
    reminders: RemindersToggle,
    adsEnabled: Boolean,
    /** Owns the ad-free purchase: only an owner's switch actually flips a preference. */
    adFreeOwned: Boolean,
    /** Ad-free play seconds banked from watching ads. */
    adFreePassSecondsLeft: Int,
    /** The ad-free switch was turned [on] or off. What that means is decided by the caller. */
    onAdFreeChange: (on: Boolean) -> Unit,
    coins: Int,
    onOpenCoins: () -> Unit,
    playGamesStatus: PlayGamesStatus,
    onPlayGamesSignIn: () -> Unit,
    /** The studio's other apps, already curated. Empty hides the section. */
    studioApps: List<StudioApp>,
    progress: SettingsProgress,
    onAbout: () -> Unit,
    onPrivacy: () -> Unit,
    /** Whether a consent form was shown here, and so must be reopenable. */
    privacyOptionsRequired: Boolean,
    /** Reopens Google's consent form so the player can change their mind. */
    onPrivacyOptions: () -> Unit,
    onTerms: () -> Unit,
    onHowToPlay: () -> Unit,
    onResetProgress: () -> Unit,
    /** Debug-only: tops the purse up so the unlock till can be tested. */
    onGrantCoins: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onHome: (() -> Unit)? = null,
    /** Debug-only: flips the simulated ad-free purchase on and off, to replay the paywall. */
    onDebugToggleAdFree: () -> Unit = {},
    /** Debug-only: leaves a short pass, so the time-up prompt can be seen without waiting. */
    onDebugShortPass: () -> Unit = {},
    /** Debug-only: shows the next reminder from the bank, so the copy can be read on a real shade. */
    onDebugPreviewReminder: () -> Unit = {},
    /** Debug-only: one row per installed expedition, for the progress/lock panel. */
    debugExpeditions: List<DebugExpeditionState> = emptyList(),
    onDebugStepProgress: (String, Int) -> Unit = { _, _ -> },
    onDebugSetComplete: (String) -> Unit = {},
    onDebugSetPurchased: (String, Boolean) -> Unit = { _, _ -> },
    onDebugClearExpedition: (String) -> Unit = {},
) {
    val colors = RelicTheme.colors
    val context = LocalContext.current
    val feedback = LocalFeedback.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        PaintedScreenHeader(
            title = stringResource(R.string.settings_title),
            onBack = onBack,
        )

        Column(
            modifier = Modifier
                .safeBottomPadding()
                .verticalScroll(rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) })
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // First, because it is the one thing here with a deadline of sorts.
            // Emits nothing at all while there is no update.
            UpdateBannerSlot()

            AdFreeCard(
                owned = adFreeOwned,
                adsEnabled = adsEnabled,
                passSecondsLeft = adFreePassSecondsLeft,
                onAdFreeChange = onAdFreeChange,
            )

            WalletHeroCard(coins = coins, onClick = onOpenCoins)

            SettingsSection(stringResource(R.string.settings_account)) {
                PlayGamesRow(status = playGamesStatus, onSignIn = onPlayGamesSignIn)
            }

            SettingsSection(stringResource(R.string.settings_theme)) {
                ThemeChipRow(themeMode, onThemeModeChange)
            }

            SettingsSection(stringResource(R.string.settings_accessibility)) {
                ToggleRow(
                    icon = { tint -> OverlapSquaresGlyph(tint) },
                    title = stringResource(R.string.settings_solid_fill),
                    body = stringResource(R.string.settings_solid_fill_body),
                    checked = solidFillMode,
                    onCheckedChange = onSolidFillModeChange,
                )
            }

            SettingsSection(stringResource(R.string.settings_sound_touch)) {
                ToggleRow(
                    icon = { tint -> SpeakerGlyph(tint) },
                    title = stringResource(R.string.settings_sound_effects),
                    body = stringResource(R.string.settings_sound_effects_body),
                    checked = soundEnabled,
                    onCheckedChange = { enabled ->
                        onSoundEnabledChange(enabled)
                        // Flipping a switch on proves it, by playing the thing it turned on.
                        if (enabled) feedback.tick(sound = true, haptics = false)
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
                        if (enabled) feedback.thump(haptics = true)
                    },
                )
            }

            SettingsSection(stringResource(R.string.settings_notifications)) {
                ToggleRow(
                    icon = { tint -> BellGlyph(tint) },
                    title = stringResource(R.string.settings_reminders),
                    body = stringResource(
                        if (reminders.blockedBySystem) R.string.settings_reminders_blocked_body
                        else R.string.settings_reminders_body,
                    ),
                    checked = reminders.checked,
                    onCheckedChange = reminders.onChange,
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
                NavRow(
                    icon = { tint -> PlayGlyph(tint) },
                    title = stringResource(R.string.settings_how_to_play),
                    body = stringResource(R.string.settings_how_to_play_body),
                    onClick = onHowToPlay,
                    accentColor = colors.gold,
                )
                SettingsDivider()
                NavRow(
                    icon = { tint -> LockGlyph(tint) },
                    title = stringResource(R.string.about_privacy_policy),
                    body = stringResource(R.string.about_privacy_policy_body),
                    onClick = onPrivacy,
                    accentColor = colors.gold,
                )
                // Shown only where a consent form was shown, which is what
                // AdMob policy requires: consent must be as easy to withdraw
                // as it was to give. Outside the EEA and the UK there is
                // nothing to withdraw, so there is no row.
                if (privacyOptionsRequired) {
                    SettingsDivider()
                    NavRow(
                        icon = { tint -> LockGlyph(tint) },
                        title = stringResource(R.string.settings_privacy_choices),
                        body = stringResource(R.string.settings_privacy_choices_body),
                        onClick = onPrivacyOptions,
                        accentColor = colors.gold,
                    )
                }
                SettingsDivider()
                NavRow(
                    icon = { tint -> LockGlyph(tint) },
                    title = stringResource(R.string.about_terms_of_service),
                    body = stringResource(R.string.about_terms_of_service_body),
                    onClick = onTerms,
                    accentColor = colors.gold,
                )
                SettingsDivider()
                NavRow(
                    icon = { tint -> InfoGlyph(tint) },
                    title = stringResource(R.string.settings_about_relic),
                    body = stringResource(R.string.settings_about_relic_body),
                    onClick = onAbout,
                    accentColor = colors.gold,
                )
            }

            StudioAppsSection(studioApps) { openPlayStoreListing(context, it) }

            if (BuildConfig.DEBUG) {
                SettingsSection(
                    stringResource(R.string.settings_debug_section),
                    frameTint = MaterialTheme.colorScheme.error,
                ) {
                    DeveloperToolsRow(
                        onResetProgress = onResetProgress,
                        onGrantCoins = onGrantCoins,
                        adFreeOwned = adFreeOwned,
                        onToggleAdFree = onDebugToggleAdFree,
                        onShortPass = onDebugShortPass,
                        onPreviewReminder = onDebugPreviewReminder,
                        debugExpeditions = debugExpeditions,
                        onDebugStepProgress = onDebugStepProgress,
                        onDebugSetComplete = onDebugSetComplete,
                        onDebugSetPurchased = onDebugSetPurchased,
                        onDebugClearExpedition = onDebugClearExpedition,
                    )
                }
            }

            LaurelFlourish(Modifier.padding(top = 4.dp, bottom = 12.dp)) {
                Text(
                    text = stringResource(R.string.settings_footer),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
