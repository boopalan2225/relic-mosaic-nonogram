package com.clevercorner.relic.ui.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import com.clevercorner.relic.ui.common.ExpeditionCard
import com.clevercorner.relic.ui.common.ScreenHeader
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * Collection: every installed artwork, with real restored counts.
 *
 * An adaptive grid rather than the reference mockup's fixed three columns.
 * Section 3 is explicit that the desktop layout must not squeeze phone cards
 * into thumbnails, so columns are driven by available width.
 */
@Composable
fun CollectionScreen(
    viewModel: CatalogViewModel,
    onOpenExpedition: (String) -> Unit,
    onBack: () -> Unit,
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
            title = stringResource(R.string.collection_title),
            subtitle = stringResource(
                R.string.collection_overall,
                state.totalRestored,
                state.totalPuzzles,
            ),
            onBack = onBack,
        )

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 180.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(state.summaries, key = { it.expedition.id }) { summary ->
                ExpeditionCard(
                    summary = summary,
                    cache = viewModel.artwork,
                    onClick = { onOpenExpedition(summary.expedition.id) },
                )
            }
        }
    }
}

/**
 * Museum: only what has actually been recovered.
 *
 * Deliberately empty until an expedition is finished. The empty state is the
 * promise — it says what will go here rather than apologising for nothing
 * being here.
 */
@Composable
fun MuseumScreen(
    viewModel: CatalogViewModel,
    onOpenExhibit: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = RelicTheme.colors
    val recovered = state.recovered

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
            onBack = onBack,
        )

        if (recovered.isEmpty()) {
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
            columns = GridCells.Adaptive(minSize = 180.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(recovered, key = { it.expedition.id }) { summary ->
                ExpeditionCard(
                    summary = summary,
                    cache = viewModel.artwork,
                    onClick = { onOpenExhibit(summary.expedition.id) },
                    showProgress = false,
                )
            }
        }
    }
}
