package com.clevercorner.relic.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.domain.model.AdFreePerks
import com.clevercorner.relic.domain.model.CoinEconomy
import com.clevercorner.relic.ui.common.AdGlyph
import com.clevercorner.relic.ui.common.CoinGlyph
import com.clevercorner.relic.ui.common.HeartGlyph
import com.clevercorner.relic.ui.common.LockGlyph
import com.clevercorner.relic.ui.common.MoonGlyph
import com.clevercorner.relic.ui.common.PlotsGlyph
import com.clevercorner.relic.ui.common.ProgressTrack
import com.clevercorner.relic.ui.common.ShovelGlyph
import com.clevercorner.relic.ui.common.StarGlyph
import com.clevercorner.relic.ui.common.SunGlyph
import com.clevercorner.relic.ui.puzzle.LIFE_BUDGET
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The core cards of the About page. Each is a [SettingsSection], so the whole
 * screen is cut from the same gold-ruled, ribboned card as Settings rather
 * than inventing a second card language for one page.
 */

/** One line of "what this is", in the shape [SettingsRow] wants. */
internal class AboutFact(
    val icon: @Composable (Color) -> Unit,
    val accent: Color,
    val title: String,
    val body: String,
)

/** A list of [AboutFact]s as divided Settings rows. Shared by every list card on the page. */
@Composable
internal fun FactRows(facts: List<AboutFact>) {
    facts.forEachIndexed { index, fact ->
        if (index > 0) SettingsDivider()
        SettingsRow(icon = fact.icon, title = fact.title, body = fact.body, accentColor = fact.accent)
    }
}

/** The size of the world, and how much of it this player has dug up. */
@Composable
internal fun CollectionSection(facts: AboutFacts) {
    val colors = RelicTheme.colors
    SettingsSection(stringResource(R.string.about_section_collection)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            StatTile(facts.expeditions, stringResource(R.string.about_stat_expeditions))
            StatTile(facts.plots, stringResource(R.string.about_stat_plots))
            StatTile(facts.worlds.size, stringResource(R.string.about_stat_cultures))
        }
        SettingsDivider()
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.about_dig_progress, facts.restored, facts.plots),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textPrimary,
            )
            ProgressTrack(fraction = facts.restoredFraction)
            Text(
                text = if (facts.recovered == 0) {
                    stringResource(R.string.about_dig_recovered_none)
                } else {
                    pluralStringResource(R.plurals.about_dig_recovered, facts.recovered, facts.recovered)
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
        }
    }
}

@Composable
private fun StatTile(value: Int, label: String) {
    val colors = RelicTheme.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
        )
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
    }
}

/** The rules, in the player's words. Every number is the game's own constant. */
@Composable
internal fun HowADigWorksSection() {
    val colors = RelicTheme.colors
    SettingsSection(stringResource(R.string.about_section_how)) {
        FactRows(
            listOf(
                AboutFact(
                    icon = { PlotsGlyph(it) },
                    accent = colors.action,
                    title = stringResource(R.string.about_how_numbers_title),
                    body = stringResource(R.string.about_how_numbers_body),
                ),
                AboutFact(
                    icon = { ShovelGlyph(it) },
                    accent = colors.accent,
                    title = stringResource(R.string.about_how_mark_title),
                    body = stringResource(R.string.about_how_mark_body),
                ),
                AboutFact(
                    icon = { HeartGlyph(it, lit = true) },
                    accent = colors.mistake,
                    title = stringResource(R.string.about_how_hearts_title),
                    body = stringResource(R.string.about_how_hearts_body, LIFE_BUDGET, CoinEconomy.HeartsRefillCost),
                ),
                AboutFact(
                    icon = { StarGlyph(it) },
                    accent = colors.gold,
                    title = stringResource(R.string.about_how_daily_title),
                    body = stringResource(
                        R.string.about_how_daily_body,
                        CoinEconomy.StreakMilestoneReward,
                        CoinEconomy.StreakMilestoneInterval,
                    ),
                ),
                AboutFact(
                    icon = { CoinGlyph(it) },
                    accent = colors.gold,
                    title = stringResource(R.string.about_how_coins_title),
                    body = stringResource(
                        R.string.about_how_coins_body,
                        CoinEconomy.PlotReward,
                        CoinEconomy.ExpeditionBonus,
                    ),
                ),
            ),
        )
    }
}

/** The honest small print: ads, the ad-free options, saving, pace and comfort. */
@Composable
internal fun GoodToKnowSection() {
    val colors = RelicTheme.colors
    SettingsSection(stringResource(R.string.about_section_good)) {
        FactRows(
            listOf(
                AboutFact(
                    icon = { AdGlyph(it) },
                    accent = colors.action,
                    title = stringResource(R.string.about_good_free_title),
                    body = stringResource(R.string.about_good_free_body),
                ),
                AboutFact(
                    icon = { StarGlyph(it) },
                    accent = colors.gold,
                    title = stringResource(R.string.about_good_adfree_title),
                    body = stringResource(
                        R.string.about_good_adfree_body,
                        AdFreePerks.PassMinutesPerAd,
                        AdFreePerks.HeartsRefillWaitSeconds,
                        AdFreePerks.HintRefillWaitSeconds,
                        AdFreePerks.DailyStipendCoins,
                    ),
                ),
                AboutFact(
                    icon = { LockGlyph(it) },
                    accent = colors.accent,
                    title = stringResource(R.string.about_good_saved_title),
                    body = stringResource(R.string.about_good_saved_body),
                ),
                AboutFact(
                    icon = { MoonGlyph(it) },
                    accent = colors.gold,
                    title = stringResource(R.string.about_good_pace_title),
                    body = stringResource(R.string.about_good_pace_body),
                ),
                AboutFact(
                    icon = { SunGlyph(it) },
                    accent = colors.action,
                    title = stringResource(R.string.about_good_comfort_title),
                    body = stringResource(R.string.about_good_comfort_body),
                ),
            ),
        )
    }
}
