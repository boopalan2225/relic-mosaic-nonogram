package com.clevercorner.relic.ui.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clevercorner.relic.R
import com.clevercorner.relic.data.art.ArtImageCache
import com.clevercorner.relic.domain.model.ArtAsset
import com.clevercorner.relic.domain.model.ArtCategory
import com.clevercorner.relic.ui.common.ArtworkFitted
import com.clevercorner.relic.ui.common.ChevronRightGlyph
import com.clevercorner.relic.ui.common.rememberThumbnail
import com.clevercorner.relic.ui.common.ScreenHeader
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * "Browse by Category": the expedition catalogue grouped the traditional way,
 * reached from Home's "Expeditions" shortcut rather than being the landing
 * screen itself. Home is expedition-first (current + a showcase row); this is
 * the category-first alternative for someone who wants to pick deliberately.
 */
@Composable
fun CategoriesScreen(
    viewModel: CatalogViewModel,
    onOpenCategory: (ArtCategory) -> Unit,
    onBack: () -> Unit,
    onHome: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = RelicTheme.colors
    val activeCategory = state.current?.category

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        ScreenHeader(
            title = stringResource(R.string.categories_title),
            subtitle = stringResource(R.string.categories_subtitle),
            onBack = onBack, onHome = onHome,
        )

        if (state.isLoading) {
            Box(Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.byCategory, key = { it.first.id }) { (category, items) ->
                    CategoryRow(
                        category = category,
                        count = items.size,
                        // `firstOrNull`, not `first`. An empty category is
                        // not a content bug -- `ContentRepository` checks
                        // that every id a category *lists* resolves, but a
                        // category listing nothing at all passes validation
                        // and arrived here as a `NoSuchElementException`.
                        // A row with no cover art is a far better outcome
                        // than a crash on the browse screen.
                        thumbnail = items.firstOrNull()?.expedition?.art,
                        // The cover is that expedition's art, so it is dug up
                        // exactly as far as that expedition is.
                        thumbnailProgress = items.firstOrNull()?.fraction ?: 1f,
                        cache = viewModel.artwork,
                        isActive = category.id == activeCategory?.id,
                        onClick = { onOpenCategory(category) },
                    )
                }
            }
        }
    }
}

/**
 * One category: thumbnail, name, description and how many expeditions are in
 * it. [isActive] marks the category holding the player's current expedition,
 * which is the gold-bordered card in the concept art.
 */
@Composable
private fun CategoryRow(
    category: ArtCategory,
    count: Int,
    /** Null for a category that lists no expeditions. See the call site. */
    thumbnail: ArtAsset?,
    thumbnailProgress: Float,
    cache: ArtImageCache,
    isActive: Boolean,
    onClick: () -> Unit,
) {
    val colors = RelicTheme.colors
    val density = LocalDensity.current
    val targetPx = with(density) { 96.dp.roundToPx() }
    val image by rememberThumbnail(cache, thumbnail, targetPx)
    val shape = RoundedCornerShape(18.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(
                width = if (isActive) 2.dp else 1.dp,
                color = if (isActive) colors.gold else colors.gridLine,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (thumbnail != null) {
            ArtworkFitted(
                image = image,
                asset = thumbnail,
                placeholder = colors.plotCover,
                revealed = { thumbnailProgress },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(96.dp),
            )
        } else {
            // An empty category still gets its 96dp block, so the row's
            // height and the text's left edge line up with every other row.
            Box(
                Modifier
                    .size(96.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.plotCover)
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = category.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
            )
            Text(
                text = category.description,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
            Text(
                text = pluralStringResource(R.plurals.category_expedition_count, count, count),
                style = MaterialTheme.typography.labelLarge,
                color = colors.textSecondary,
            )
        }
        ChevronRightGlyph(colors.textSecondary, Modifier.size(26.dp))
    }
}
