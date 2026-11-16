package com.clevercorner.relic.ui.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.common.ArtworkFitted
import com.clevercorner.relic.ui.common.CircleIconButton
import com.clevercorner.relic.ui.common.GearGlyph
import com.clevercorner.relic.ui.common.BackButton
import com.clevercorner.relic.ui.common.HomeButton
import com.clevercorner.relic.ui.common.labelRes
import com.clevercorner.relic.ui.common.rememberThumbnail
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * Field notes and provenance for every expedition the player has touched.
 *
 * Distinct from the Museum on purpose: Museum is the gallery of *finished*
 * artwork, Archive is the *record* -- notes and provenance accumulate the
 * moment an expedition is started, not only once it is complete. Both screens
 * read the same [CatalogViewModel] data; neither invents content the other
 * does not already have.
 */
@Composable
fun ArchiveScreen(
    viewModel: CatalogViewModel,
    onBack: () -> Unit,
    onHome: (() -> Unit)?,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = RelicTheme.colors
    val entries = state.summaries.filter { it.isStarted }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        TabHeader(
            title = stringResource(R.string.archive_title),
            onBack = onBack,
            onHome = onHome,
            onSettings = onSettings,
        )

        if (entries.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.archive_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 40.dp),
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(entries, key = { it.expedition.id }) { summary -> ArchiveEntry(summary, viewModel) }
            }
        }
    }
}

@Composable
private fun ArchiveEntry(summary: ExpeditionSummary, viewModel: CatalogViewModel) {
    val colors = RelicTheme.colors
    val density = androidx.compose.ui.platform.LocalDensity.current
    val targetPx = with(density) { 56.dp.roundToPx() }
    val image by rememberThumbnail(viewModel.artwork, summary.expedition.art, targetPx)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface, RoundedCornerShape(12.dp))
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ArtworkFitted(
            image = image,
            asset = summary.expedition.art,
            placeholder = colors.plotCover,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.size(56.dp),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(summary.expedition.title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
            Text(summary.expedition.note, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            Text(
                text = "${stringResource(R.string.museum_provenance)}: ${summary.expedition.provenance}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
            )
        }
    }
}

/** A daily puzzle is a real feature, not a label. This says so honestly. */
@Composable
fun DailyDigScreen(
    onBack: () -> Unit,
    onHome: (() -> Unit)?,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RelicTheme.colors

    Column(modifier.fillMaxSize().background(colors.background)) {
        TabHeader(
            title = stringResource(R.string.daily_dig_title),
            onBack = onBack,
            onHome = onHome,
            onSettings = onSettings,
        )
        Box(Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.daily_dig_body),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 40.dp),
            )
        }
    }
}

/**
 * Shared header for the screens behind Home's two doors.
 *
 * They used to be tab roots with nowhere to go but sideways. With the tab bar
 * gone they are drill-downs, so each one gets the same Home control every
 * other drill-down has -- the back gesture still works, but it only ever
 * undoes one step.
 */
@Composable
private fun TabHeader(
    title: String,
    onBack: () -> Unit,
    onHome: (() -> Unit)?,
    onSettings: () -> Unit,
) {
    val colors = RelicTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BackButton(onBack)
        if (onHome != null) HomeButton(onHome)
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
        CircleIconButton(onSettings, stringResource(R.string.cd_settings)) {
            GearGlyph(colors.textPrimary)
        }
    }
}
