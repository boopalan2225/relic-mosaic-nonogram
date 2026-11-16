package com.clevercorner.relic.ui.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import com.clevercorner.relic.ui.common.CircleIconButton
import com.clevercorner.relic.ui.common.ExpeditionCard
import com.clevercorner.relic.ui.common.GearGlyph
import com.clevercorner.relic.ui.common.ScreenHeader
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * Museum: every installed artwork, each showing its real progress or a plain
 * "Locked" state for what is not installed yet.
 *
 * Previously this screen showed only finished artworks and stayed empty
 * until the first one was done. The brief now wants the full collection
 * visible from day one -- matching [ExpeditionCard]'s ribbon-and-progress
 * style everywhere it appears, including here -- so a player can see the
 * whole scope of the game, not just what they have already earned.
 * "Museum" is reached through one of Home's two doors, so it gets the same
 * Home control every other drill-down has, plus the trailing gear.
 */
@Composable
fun MuseumScreen(
    viewModel: CatalogViewModel,
    onOpenExhibit: (String) -> Unit,
    onOpenMap: (String) -> Unit,
    onBack: () -> Unit,
    onHome: (() -> Unit)?,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = RelicTheme.colors

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        ScreenHeader(
            title = stringResource(R.string.museum_title),
            subtitle = stringResource(
                R.string.collection_overall,
                state.totalRestored,
                state.totalPuzzles,
            ),
            onBack = onBack, onHome = onHome,
            trailing = {
                CircleIconButton(onSettings, stringResource(R.string.cd_settings)) {
                    GearGlyph(colors.textPrimary)
                }
            },
        )

        if (state.summaries.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.museum_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 40.dp),
                )
            }
            return@Column
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(state.summaries, key = { it.expedition.id }) { summary ->
                ExpeditionCard(
                    summary = summary,
                    cache = viewModel.artwork,
                    onClick = {
                        if (summary.isComplete) onOpenExhibit(summary.expedition.id) else onOpenMap(summary.expedition.id)
                    },
                )
            }
        }
    }
}
