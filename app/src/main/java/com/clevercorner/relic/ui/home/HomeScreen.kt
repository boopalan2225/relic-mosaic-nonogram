package com.clevercorner.relic.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clevercorner.relic.R
import com.clevercorner.relic.data.art.ArtImageCache
import com.clevercorner.relic.ui.catalog.CatalogViewModel
import com.clevercorner.relic.ui.catalog.ExpeditionSummary
import com.clevercorner.relic.ui.common.ArtworkFitted
import com.clevercorner.relic.ui.common.BookGlyph
import com.clevercorner.relic.ui.common.CircleIconButton
import com.clevercorner.relic.ui.common.CompassGlyph
import com.clevercorner.relic.ui.common.GearGlyph
import com.clevercorner.relic.ui.common.HeaderScene
import com.clevercorner.relic.ui.common.InfoGlyph
import com.clevercorner.relic.ui.common.RelicWordmark
import com.clevercorner.relic.ui.common.SceneryHeader
import com.clevercorner.relic.ui.common.TempleGlyph
import com.clevercorner.relic.ui.common.rememberThumbnail
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * Home: the current expedition's hero card, three shortcuts, and -- once
 * something is actually finished -- a shelf of what was recovered.
 *
 * Deliberately a single non-scrolling `Column`, not a list: this is a
 * dashboard, not a feed. It also deliberately does *not* repeat the catalogue
 * -- an "Other Expeditions" browsing row lived here briefly and was removed,
 * because that content already has a home behind the "Expeditions" shortcut
 * and the bottom tab, and showing it twice taught the eye to ignore one copy.
 */
@Composable
fun HomeScreen(
    viewModel: CatalogViewModel,
    onOpenExpedition: (String) -> Unit,
    onViewInMuseum: (String) -> Unit,
    onBrowseCategories: () -> Unit,
    onMuseum: () -> Unit,
    onArchive: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = RelicTheme.colors
    var showAbout by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            // Stands in for the concept's painted columns-and-leaves scenery.
            // The page ground behind and below the painted header band.
            // It is no longer standing in for missing scenery -- the band
            // itself is real art now -- it just carries the gradient on
            // down past it so the painting does not end on a hard edge.
            .background(
                Brush.verticalGradient(
                    0f to colors.sky,
                    0.22f to colors.background,
                    1f to colors.plotCover.copy(alpha = 0.3f),
                )
            )
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        HomeHeader(onSettings = onSettings, onAbout = { showAbout = true })

        when {
            state.isLoading -> Box(Modifier.weight(1f).fillMaxSize(), Alignment.Center) {
                CircularProgressIndicator()
            }

            state.current == null -> Box(Modifier.weight(1f).fillMaxSize(), Alignment.Center) {
                Text(
                    text = stringResource(R.string.home_empty),
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }

            else -> {
                CurrentExpeditionCard(
                    summary = state.current!!,
                    cache = viewModel.artwork,
                    onContinue = onOpenExpedition,
                    onViewInMuseum = onViewInMuseum,
                )

                HomeShortcutsRow(
                    museumLabel = stringResource(
                        R.string.home_museum_artifacts, state.recovered.size, state.summaries.size
                    ),
                    expeditionsLabel = stringResource(
                        R.string.home_expeditions_summary, state.byCategory.size, state.totalPuzzles
                    ),
                    onMuseum = onMuseum,
                    onExpeditions = onBrowseCategories,
                    onArchive = onArchive,
                )

                if (state.recovered.isNotEmpty()) {
                    RecoveredShelf(
                        recovered = state.recovered.takeLast(3),
                        cache = viewModel.artwork,
                        onOpen = onViewInMuseum,
                    )
                }

                Spacer(Modifier.height(4.dp))
            }
        }
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            confirmButton = {
                TextButton(onClick = { showAbout = false }) { Text(stringResource(R.string.hint_dismiss)) }
            },
            title = { Text(stringResource(R.string.home_about_title)) },
            text = { Text(stringResource(R.string.settings_about_body)) },
        )
    }
}

@Composable
private fun HomeHeader(onSettings: () -> Unit, onAbout: () -> Unit) {
    val colors = RelicTheme.colors

    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Chrome sits *above* the painting rather than on it. These are
        // cream circles with thin borders; floated over sunlit sky in one
        // theme and a bright foliage corner in the other, their contrast
        // would depend on which pixel of a painting they happened to land
        // on. Nothing below here overlaps the art.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            CircleIconButton(
                onClick = onSettings,
                contentDescription = stringResource(R.string.cd_settings),
            ) {
                GearGlyph(colors.textPrimary)
            }

            CircleIconButton(
                onClick = onAbout,
                contentDescription = stringResource(R.string.home_about_title),
            ) {
                InfoGlyph(colors.textPrimary)
            }
        }

        // The wordmark is taller than the band, so it overhangs the ruins
        // rather than being boxed inside them -- which is how the concept
        // art stages it.
        SceneryHeader(HeaderScene.HOME) {
            RelicWordmark(Modifier.align(Alignment.Center))
        }
    }
}

/** Museum / Expeditions / Field Notes, each with a live count pulled from real state. */
@Composable
private fun HomeShortcutsRow(
    museumLabel: String,
    expeditionsLabel: String,
    onMuseum: () -> Unit,
    onExpeditions: () -> Unit,
    onArchive: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        HomeShortcutCard(
            title = stringResource(R.string.nav_museum),
            description = museumLabel,
            onClick = onMuseum,
            modifier = Modifier.weight(1f),
        ) { tint -> TempleGlyph(tint, size = 32.dp) }

        HomeShortcutCard(
            title = stringResource(R.string.nav_expeditions),
            description = expeditionsLabel,
            onClick = onExpeditions,
            modifier = Modifier.weight(1f),
        ) { tint -> CompassGlyph(tint, size = 32.dp) }

        HomeShortcutCard(
            title = stringResource(R.string.nav_archive),
            description = stringResource(R.string.home_field_notes_tagline),
            onClick = onArchive,
            modifier = Modifier.weight(1f),
        ) { tint -> BookGlyph(tint, size = 32.dp) }
    }
}

@Composable
private fun HomeShortcutCard(
    title: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable (Color) -> Unit,
) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.surface)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.4f)
                .background(
                    Brush.verticalGradient(listOf(colors.sky, colors.plotCover.copy(alpha = 0.5f)))
                ),
            contentAlignment = Alignment.Center,
        ) {
            icon(colors.wordmark)
        }
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                maxLines = 1,
            )
        }
    }
}

/**
 * Up to three finished artworks, lit like a display case.
 *
 * Only ever shown once [recovered] is non-empty -- the concept's shelf always
 * has three pieces on it, but ours would need three fabricated trophies to
 * match that when nothing is actually finished yet, and a fabricated
 * "achievement" is worse than a shelf that appears once it is earned.
 */
@Composable
private fun RecoveredShelf(
    recovered: List<ExpeditionSummary>,
    cache: ArtImageCache,
    onOpen: (String) -> Unit,
) {
    val colors = RelicTheme.colors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.heroSurface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = stringResource(R.string.home_recovered_shelf),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = colors.heroOnSurface,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            recovered.forEach { summary ->
                RecoveredShelfItem(
                    summary = summary,
                    cache = cache,
                    onClick = { onOpen(summary.expedition.id) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun RecoveredShelfItem(
    summary: ExpeditionSummary,
    cache: ArtImageCache,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RelicTheme.colors
    val density = LocalDensity.current
    val targetPx = with(density) { 72.dp.roundToPx() }
    val image by rememberThumbnail(cache, summary.expedition.art, targetPx)

    Column(
        modifier = modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.3f)
                    .background(
                        Brush.radialGradient(listOf(colors.heroGold.copy(alpha = 0.3f), Color.Transparent))
                    )
            )
            ArtworkFitted(
                image = image,
                asset = summary.expedition.art,
                placeholder = colors.plotCover,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(0.72f).aspectRatio(1f),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth(0.6f)
                .height(5.dp)
                .background(colors.heroOnSurfaceMuted.copy(alpha = 0.4f), RoundedCornerShape(2.dp)),
        )
        Text(
            text = summary.expedition.title,
            style = MaterialTheme.typography.labelSmall,
            color = colors.heroOnSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}
