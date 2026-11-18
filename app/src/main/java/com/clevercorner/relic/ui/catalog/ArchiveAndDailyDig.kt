package com.clevercorner.relic.ui.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.coins.CoinsViewModel
import com.clevercorner.relic.ui.common.ArtworkFitted
import com.clevercorner.relic.ui.common.BackButton
import com.clevercorner.relic.ui.common.PillFill
import com.clevercorner.relic.ui.common.PrimaryActionPill
import com.clevercorner.relic.ui.common.SettingsButton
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

/**
 * The real daily mechanic, not a placeholder: today's featured plot, which
 * pays a bonus on top of its ordinary reward -- see
 * [com.clevercorner.relic.domain.model.dailyFeaturedPlot]. Reuses
 * [com.clevercorner.relic.ui.coins.CoinsViewModel] rather than loading the
 * catalogue a second time; that ViewModel already computes exactly this
 * for the wallet's own daily card, and two screens disagreeing about which
 * plot is featured today would be a bug neither of them could see.
 */
@Composable
fun DailyDigScreen(
    viewModel: CoinsViewModel,
    onOpenFeaturedPlot: (expeditionId: String, plotIndex: Int) -> Unit,
    onOpenWallet: () -> Unit,
    onBack: () -> Unit,
    onHome: (() -> Unit)?,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RelicTheme.colors
    val state by viewModel.state.collectAsStateWithLifecycle()
    val feature = state.dailyFeature

    Column(modifier.fillMaxSize().background(colors.background)) {
        TabHeader(
            title = stringResource(R.string.daily_dig_title),
            onBack = onBack,
            onHome = onHome,
            onSettings = onSettings,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxSize()
                .padding(horizontal = 32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (state.streakCount > 0) {
                Text(
                    text = stringResource(R.string.coins_daily_streak, state.streakCount),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.gold,
                )
                Spacer(Modifier.size(12.dp))
            }
            Text(
                text = when {
                    feature == null -> stringResource(R.string.coins_daily_body_none)
                    state.claimedToday -> stringResource(R.string.coins_daily_body_claimed)
                    else -> stringResource(R.string.coins_daily_body_available, feature.expeditionTitle)
                },
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.size(20.dp))
            if (feature != null && !state.claimedToday) {
                PrimaryActionPill(
                    label = stringResource(R.string.coins_daily_go_dig),
                    onClick = { onOpenFeaturedPlot(feature.expeditionId, feature.plotIndex) },
                    fill = PillFill.ACTION,
                )
                Spacer(Modifier.size(12.dp))
            }
            TextButton(onClick = onOpenWallet) {
                Text(stringResource(R.string.coins_title), color = colors.action)
            }
        }
    }
}

/**
 * Shared header for the screens behind Home's two doors.
 *
 * They used to be tab roots with nowhere to go but sideways. With the tab bar
 * gone they are drill-downs, reachable only by Back -- the compass "Home"
 * chrome that used to sit beside it is gone app-wide, so Back is the single
 * drawn navigation control here.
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
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
        SettingsButton(onSettings)
    }
}
