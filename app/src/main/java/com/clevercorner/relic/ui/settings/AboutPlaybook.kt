package com.clevercorner.relic.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.common.EyeGlyph
import com.clevercorner.relic.ui.common.LockGlyph
import com.clevercorner.relic.ui.common.OverlapSquaresGlyph
import com.clevercorner.relic.ui.common.PlotsGlyph
import com.clevercorner.relic.ui.common.ShovelGlyph
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The "how do I get better at this" half of the About page: a few
 * solving habits, and the five kinds of day the Daily Dig can deal.
 */

/** A numbered note's marker, drawn in the row's icon slot so the row layout is shared. */
private fun numeral(number: Int): @Composable (Color) -> Unit = { tint ->
    Text(
        text = number.toString(),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = tint,
    )
}

/** Four habits, each one the same logic the in-game hints teach. */
@Composable
internal fun FieldNotesSection() {
    val colors = RelicTheme.colors
    SettingsSection(stringResource(R.string.about_section_notes)) {
        FactRows(
            listOf(
                AboutFact(
                    icon = numeral(1),
                    accent = colors.action,
                    title = stringResource(R.string.about_note_big_title),
                    body = stringResource(R.string.about_note_big_body),
                ),
                AboutFact(
                    icon = numeral(2),
                    accent = colors.accent,
                    title = stringResource(R.string.about_note_cross_title),
                    body = stringResource(R.string.about_note_cross_body),
                ),
                AboutFact(
                    icon = numeral(3),
                    accent = colors.gold,
                    title = stringResource(R.string.about_note_finish_title),
                    body = stringResource(R.string.about_note_finish_body),
                ),
                AboutFact(
                    icon = numeral(4),
                    accent = colors.mistake,
                    title = stringResource(R.string.about_note_hint_title),
                    body = stringResource(R.string.about_note_hint_body),
                ),
            ),
        )
    }
}

/** The five days a Daily Dig can be. Titles are the ones the game itself shows. */
@Composable
internal fun DailyTwistsSection() {
    val colors = RelicTheme.colors
    SettingsSection(stringResource(R.string.about_section_daily)) {
        Column(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 4.dp)) {
            Text(
                text = stringResource(R.string.about_daily_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        }
        SettingsDivider()
        FactRows(
            listOf(
                AboutFact(
                    icon = { ShovelGlyph(it) },
                    accent = colors.accent,
                    title = stringResource(R.string.daily_kind_restoration),
                    body = stringResource(R.string.about_daily_restoration),
                ),
                AboutFact(
                    icon = { LockGlyph(it) },
                    accent = colors.gold,
                    title = stringResource(R.string.daily_kind_sealed),
                    body = stringResource(R.string.about_daily_sealed),
                ),
                AboutFact(
                    icon = { EyeGlyph(it) },
                    accent = colors.action,
                    title = stringResource(R.string.daily_kind_lost),
                    body = stringResource(R.string.about_daily_lost),
                ),
                AboutFact(
                    icon = { OverlapSquaresGlyph(it) },
                    accent = colors.accent,
                    title = stringResource(R.string.daily_kind_mirror),
                    body = stringResource(R.string.about_daily_mirror),
                ),
                AboutFact(
                    icon = { PlotsGlyph(it) },
                    accent = colors.mistake,
                    title = stringResource(R.string.daily_kind_corrupted),
                    body = stringResource(R.string.about_daily_corrupted),
                ),
            ),
        )
    }
}
