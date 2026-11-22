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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.adfree.AdFreeTimerPill
import com.clevercorner.relic.ui.common.ComingSoonBanner
import com.clevercorner.relic.ui.common.CoinPurse
import com.clevercorner.relic.ui.common.ExpeditionCard
import com.clevercorner.relic.ui.common.SettingsButton
import com.clevercorner.relic.ui.common.ScreenHeader
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * Museum: every installed artwork, each showing its real progress, a price
 * tag, or a plain "Locked".
 *
 * This is where the coin economy surfaces. A locked expedition is not a
 * dead card: it carries what opening it early costs, and tapping it opens
 * the till (see [ExpeditionUnlockDialog]). The two roads in -- finish the
 * one before it, or pay -- are decided in
 * [com.clevercorner.relic.domain.model.unlockedExpeditionIds], not here;
 * this screen only shows the answer and takes the tap.
 *
 * Previously this screen showed only finished artworks and stayed empty
 * until the first one was done. The brief now wants the full collection
 * visible from day one -- matching [ExpeditionCard]'s ribbon-and-progress
 * style everywhere it appears, including here -- so a player can see the
 * whole scope of the game, not just what they have already earned.
 * Tapping a finished artwork opens [ExhibitGalleryDialog], a carousel over
 * every recovered artwork.
 *
 * "Museum" is reached through one of Home's two doors, and carries the
 * trailing gear every settings-reachable screen does, plus the purse,
 * since this is the one screen where a balance is about to matter.
 */
@Composable
fun MuseumScreen(
    viewModel: CatalogViewModel,
    onOpenMap: (String) -> Unit,
    onOpenCoins: () -> Unit,
    onBack: () -> Unit,
    onHome: (() -> Unit)?,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
    /** Opens the gallery on this artwork straight away, e.g. from "View in museum". */
    initialExhibitId: String? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = RelicTheme.colors
    val unlockPrompt = rememberUnlockPrompt()
    // The gallery is a dialog over the grid, not a page of its own: closing it
    // lands the player back among the cards they came from.
    var galleryStartId by rememberSaveable { mutableStateOf(initialExhibitId) }

    galleryStartId?.let { startId ->
        ExhibitGalleryDialog(
            exhibits = state.recovered,
            startId = startId,
            cache = viewModel.artwork,
            onDismiss = { galleryStartId = null },
        )
    }

    ExpeditionUnlockHost(unlockPrompt, state, viewModel::unlockWithCoins, onEarnMoreCoins = onOpenCoins)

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
                SettingsButton(onSettings)
            },
        )

        // The purse gets its own line rather than a seat in the header's
        // trailing slot, which already holds the gear and would otherwise
        // crowd the title and subtitle on a narrow phone.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.unlock_purse_label),
                style = MaterialTheme.typography.labelLarge,
                color = colors.textSecondary,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Draws nothing unless ad-free time is banked.
                AdFreeTimerPill()
                CoinPurse(state.coins, onClick = onOpenCoins)
            }
        }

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
                    unlocked = summary.isUnlocked,
                    unlockCost = summary.unlockCost,
                    onClick = {
                        when {
                            !summary.isUnlocked -> unlockPrompt.ask(summary.expedition.id)
                            summary.isComplete -> galleryStartId = summary.expedition.id
                            else -> onOpenMap(summary.expedition.id)
                        }
                    },
                )
            }
            // After the last card, spanning both columns. Always shown: the
            // collection is still growing, and the summaries are non-empty
            // here (the empty state returned above).
            item(span = { GridItemSpan(maxLineSpan) }, key = "coming_soon") {
                ComingSoonBanner()
            }
        }
    }
}
