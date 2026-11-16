package com.clevercorner.relic.ui.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clevercorner.relic.domain.model.ArtCategory
import com.clevercorner.relic.ui.common.ExpeditionCard
import com.clevercorner.relic.ui.common.ScreenHeader
import com.clevercorner.relic.ui.common.labelRes
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The expeditions inside one category -- the screen a category row drills
 * into. "Mosaic Floor", "Expedition 1 of 3" and so on are artworks shown
 * here, not categories.
 *
 * Reuses the same [ExpeditionCard] the old flat Collection grid used. The
 * content and card are proven; only the entry point changed.
 */
@Composable
fun CategoryExpeditionsScreen(
    viewModel: CatalogViewModel,
    category: ArtCategory,
    onOpenExpedition: (String) -> Unit,
    onBack: () -> Unit,
    onHome: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = RelicTheme.colors
    val items = state.byCategory.firstOrNull { it.first == category }?.second.orEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        ScreenHeader(
            title = stringResource(category.labelRes()),
            onBack = onBack, onHome = onHome,
        )

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 180.dp),
            contentPadding = PaddingValues(20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(items, key = { it.expedition.id }) { summary ->
                ExpeditionCard(
                    summary = summary,
                    cache = viewModel.artwork,
                    onClick = { onOpenExpedition(summary.expedition.id) },
                )
            }
        }
    }
}
