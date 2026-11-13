package com.clevercorner.relic.ui.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.clevercorner.relic.ui.common.ScreenHeader
import com.clevercorner.relic.ui.common.labelRes
import com.clevercorner.relic.ui.common.rememberFullArtwork
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * A recovered artwork, shown whole.
 *
 * This is the only screen that exists purely to look at a picture, so it loads
 * the full-resolution asset rather than a thumbnail. The cache keeps at most
 * one, and the map released its copy on the way here.
 */
@Composable
fun ExhibitScreen(
    viewModel: CatalogViewModel,
    expeditionId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = RelicTheme.colors
    val summary = state.summaries.firstOrNull { it.expedition.id == expeditionId }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        ScreenHeader(
            title = summary?.expedition?.title ?: stringResource(R.string.museum_title),
            subtitle = summary?.let { stringResource(it.category.labelRes()) },
            onBack = onBack,
        )

        if (summary == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.museum_empty),
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(32.dp),
                )
            }
            return@Column
        }

        val image by rememberFullArtwork(viewModel.artwork, summary.expedition.art)
        val aspect = summary.expedition.art.size.aspect

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ArtworkFitted(
                image = image,
                asset = summary.expedition.art,
                placeholder = colors.plotCover,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    // Its true shape. The six range from 2:3 to 6:5 and an
                    // exhibit is the last place to letterbox one.
                    .heightIn(min = 120.dp)
                    .aspectRatioSafe(aspect),
            )

            Text(
                text = summary.expedition.note,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textPrimary,
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.museum_provenance).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                )
                Text(
                    text = summary.expedition.provenance,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
        }
    }
}

/**
 * Expedition complete: the artwork, unobscured, and where to go next.
 */
@Composable
fun ExpeditionCompleteScreen(
    viewModel: CatalogViewModel,
    expeditionId: String,
    onMuseum: () -> Unit,
    onNextExpedition: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = RelicTheme.colors
    val summary = state.summaries.firstOrNull { it.expedition.id == expeditionId }
    val next = state.summaries.firstOrNull { !it.isComplete && it.expedition.id != expeditionId }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(R.string.complete_title),
            style = MaterialTheme.typography.headlineSmall,
            color = colors.textPrimary,
        )

        if (summary != null) {
            val image by rememberFullArtwork(viewModel.artwork, summary.expedition.art)
            ArtworkFitted(
                image = image,
                asset = summary.expedition.art,
                placeholder = colors.plotCover,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatioSafe(summary.expedition.art.size.aspect),
            )
            Text(
                text = stringResource(R.string.complete_body, summary.expedition.title),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textPrimary,
            )
            Text(
                text = stringResource(R.string.map_count, summary.restored, summary.total),
                style = MaterialTheme.typography.labelLarge,
                color = colors.textSecondary,
            )
        }

        Button(
            onClick = onMuseum,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.action),
        ) {
            Text(stringResource(R.string.complete_to_museum))
        }

        if (next != null) {
            Button(
                onClick = { onNextExpedition(next.expedition.id) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.surface),
            ) {
                Text(stringResource(R.string.complete_next), color = colors.textPrimary)
            }
        } else {
            Button(
                onClick = onBack,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.surface),
            ) {
                Text(stringResource(R.string.puzzle_back_to_map), color = colors.textPrimary)
            }
        }
    }
}

/**
 * Applies the artwork's true aspect ratio, guarding against a zero or
 * non-finite value reaching the layout system.
 */
private fun Modifier.aspectRatioSafe(ratio: Float): Modifier =
    if (ratio.isFinite() && ratio > 0f) this.aspectRatio(ratio) else this
