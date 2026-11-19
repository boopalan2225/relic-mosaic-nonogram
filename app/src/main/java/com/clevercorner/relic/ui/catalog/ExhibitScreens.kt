package com.clevercorner.relic.ui.catalog

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.saveable.rememberSaveable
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
    onHome: (() -> Unit)?,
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
            onBack = onBack, onHome = onHome,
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
                .verticalScroll(rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) })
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
 *
 * **The one screen with no back control, and it is not an oversight.**
 * Back from here is the Map, and the Map navigates straight to this screen
 * again the moment it sees a completed expedition -- so a back arrow would
 * be a button whose only effect is to redraw the screen you are already
 * on. The ways out are the three buttons in the body: Museum, the next
 * expedition, or Home.
 */
@Composable
fun ExpeditionCompleteScreen(
    viewModel: CatalogViewModel,
    expeditionId: String,
    onMuseum: () -> Unit,
    onNextExpedition: (String) -> Unit,
    onHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = RelicTheme.colors
    val summary = state.summaries.firstOrNull { it.expedition.id == expeditionId }
    // Never suggest an expedition the player cannot actually walk into:
    // not one whose puzzles are not installed (§3: the catalogue may
    // announce more than is generated), and not one still behind the
    // unlock gate either -- "Next Expedition" taking you to a locked map
    // would be the app picking your pocket's argument for you. The cards
    // that open those are already gated the same way; this is the second
    // gate, for the path that skips the card entirely.
    val next = state.summaries.firstOrNull {
        it.expedition.isPlayable && it.isUnlocked && !it.isComplete &&
            it.expedition.id != expeditionId
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) })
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
            // Deliberately Home, not "back". Back from here is the Map, and
            // the Map re-navigates to this very screen the moment it sees a
            // completed expedition -- popping would have bounced the player
            // straight into a loop with no way out but the gesture.
            Button(
                onClick = onHome,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.surface),
            ) {
                Text(stringResource(R.string.complete_to_home), color = colors.textPrimary)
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
