package com.clevercorner.relic.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.common.CategoryGlyph
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The "what is in here" half of the About page: a story from the museum
 * wall, and the worlds the collection is made of.
 */

/**
 * A true fact about an artwork the player has already recovered, set like
 * the label beside a museum case: a gold rule, the fact, then what it is
 * about. Teases instead until the first artwork is back.
 */
@Composable
internal fun MuseumSection(fact: MuseumFact?) {
    val colors = RelicTheme.colors
    SettingsSection(stringResource(R.string.about_section_museum)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp)
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .width(3.dp)
                    .background(colors.gold, RoundedCornerShape(2.dp)),
            )
            if (fact == null) {
                Text(
                    text = stringResource(R.string.about_museum_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.weight(1f),
                )
            } else {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.museum_lore).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                    )
                    Text(
                        text = fact.lore,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = fact.title,
                        style = MaterialTheme.typography.labelMedium,
                        fontStyle = FontStyle.Italic,
                        color = colors.textSecondary,
                    )
                }
            }
        }
    }
}

/**
 * Each culture with its own line from the catalogue and how much of it has
 * been dug. The artwork note opens the card: these are modern pictures in
 * an ancient style, not copies of anything in a museum.
 */
@Composable
internal fun WorldsSection(worlds: List<WorldStat>) {
    val colors = RelicTheme.colors
    SettingsSection(stringResource(R.string.about_section_worlds)) {
        Column(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 4.dp)) {
            Text(
                text = stringResource(R.string.settings_about_body),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        }
        SettingsDivider()
        worlds.forEachIndexed { index, world ->
            if (index > 0) SettingsDivider()
            SettingsRow(
                icon = { CategoryGlyph(world.category, tint = it) },
                title = world.category.title,
                body = world.category.description,
                accentColor = colors.accent,
                footer = {
                    Text(
                        text = pluralStringResource(
                            R.plurals.about_world_stats,
                            world.expeditions,
                            world.expeditions,
                            world.restored,
                            world.plots,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                },
            )
        }
    }
}
