package com.clevercorner.relic.ui.map

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clevercorner.relic.R
import com.clevercorner.relic.domain.art.PlotCoord
import com.clevercorner.relic.domain.model.Expedition
import com.clevercorner.relic.ui.common.ChevronRightGlyph
import com.clevercorner.relic.ui.common.CircleIconButton
import com.clevercorner.relic.ui.common.GearGlyph
import com.clevercorner.relic.ui.common.HeaderScene
import com.clevercorner.relic.ui.common.BackButton
import com.clevercorner.relic.ui.common.HomeButton
import com.clevercorner.relic.ui.common.InfoGlyph
import com.clevercorner.relic.ui.common.LaurelSprigGlyph
import com.clevercorner.relic.ui.common.PlotThumbnail
import com.clevercorner.relic.ui.common.SceneryHeader
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * Map screen: header, the excavation itself, and one clear action.
 *
 * The artwork gets the vertical space that is left over rather than a fixed
 * aspect box, because the six expeditions are square, 5:6, 2:3, 1:1 and 6:5.
 * Section 3 requires portrait and wide artworks to stay fully visible, so the
 * canvas fits rather than crops.
 *
 * The header is now the same wordmark-and-gear chrome as Home, matching the
 * current concept art, rather than a back-chevron-and-title bar. There is
 * deliberately no on-screen back button -- Android's own back gesture already
 * pops this screen off the nav stack. What the corner carries instead is
 * [HomeButton], because Map sits two levels deep and "back" only ever gets
 * you one of those levels. The gear lives on the *right*, with info: the
 * top-left corner is where every other screen puts its leading navigation
 * control, and putting a destructive-feeling settings jump there instead was
 * a muscle-memory trap.
 */
@Composable
fun ExpeditionMapScreen(
    viewModel: ExpeditionMapViewModel,
    onDig: (PlotCoord) -> Unit,
    onBack: () -> Unit,
    onHome: (() -> Unit)?,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = RelicTheme.colors

    Box(
        modifier = modifier
            .fillMaxSize()
            // Same gradient placeholder as Home, for the same reason: it
            // stands in for the concept's painted scenery border, which does
            // not exist as an asset. Reusing Home's exact gradient here
            // rather than inventing a second placeholder keeps the two
            // screens' "missing art" compromise consistent with itself.
            .background(
                Brush.verticalGradient(
                    0f to colors.sky,
                    0.22f to colors.background,
                    1f to colors.plotCover.copy(alpha = 0.3f),
                )
            ),
    ) {
        when {
            state.error != null -> MapMessage(state.error!!)
            state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            else -> MapContent(state, viewModel::selectPlot, onDig, onBack, onHome, onSettings)
        }
    }
}

@Composable
private fun MapContent(
    state: MapUiState,
    onPlotTap: (PlotCoord) -> Unit,
    onDig: (PlotCoord) -> Unit,
    onBack: () -> Unit,
    onHome: (() -> Unit)?,
    onSettings: () -> Unit,
) {
    val expedition = state.expedition ?: return
    val progress = state.progress ?: return
    val colors = RelicTheme.colors
    var showInfo by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        MapHeader(
            title = expedition.title,
            position = state.positionInCategory,
            onBack = onBack,
            onHome = onHome,
            onSettings = onSettings,
            onInfo = { showInfo = true },
        )

        ExpeditionProgressBar(
            restored = state.restoredCount,
            total = state.plotCount,
        )

        ExpeditionMap(
            expedition = expedition,
            progress = progress,
            artwork = state.artwork,
            onPlotTap = onPlotTap,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        )

        val buttonLabel = stringResource(
            if (state.restoredCount == 0) R.string.home_start_expedition
            else R.string.home_continue_expedition
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LaurelSprigGlyph(colors.gold, mirrored = true, size = 16.dp)
            Button(
                onClick = { state.selectedPlot?.let(onDig) },
                enabled = state.canDig,
                modifier = Modifier
                    .weight(1f)
                    // Section 7: 48dp minimum for controls.
                    .heightIn(min = 48.dp),
                // A full pill with a gold rim, as the concept draws it. The
                // rim is dropped when the button is disabled rather than
                // greyed alongside it -- gold means "this is the way on"
                // everywhere else in the app, and a dead control should not
                // be wearing it.
                shape = RoundedCornerShape(percent = 50),
                border = if (state.canDig) BorderStroke(2.dp, colors.gold) else null,
                colors = ButtonDefaults.buttonColors(containerColor = colors.action),
            ) {
                Text(buttonLabel, fontWeight = FontWeight.Bold)
                ChevronRightGlyph(androidx.compose.ui.graphics.Color.White, size = 16.dp)
            }
            LaurelSprigGlyph(colors.gold, size = 16.dp)
        }

        if (!state.isExpeditionComplete) {
            ExpeditionRewardCard(
                artwork = state.artwork,
                expedition = expedition,
            )
        }

        if (showInfo) {
            ExpeditionInfoDialog(expedition, onDismiss = { showInfo = false })
        }
    }
}

/**
 * Chrome row, then the painted expedition banner with the title on it.
 *
 * The wordmark is deliberately gone from here. Map used to repeat Home's
 * full wordmark header, which made the two screens hard to tell apart at a
 * glance; now that a distinct painting exists for an expedition in progress,
 * *that* is Map's identity and the logo can stay on the front door where it
 * belongs.
 *
 * The title sits in the left of the painting because that is the empty
 * ground the painter left for it, and in cream in both themes because that
 * region is dark teal in the light banner and dark navy in the dark one --
 * a theme-coloured label would be invisible in one of the two.
 */
@Composable
private fun MapHeader(
    title: String,
    position: Pair<Int, Int>?,
    onBack: () -> Unit,
    onHome: (() -> Unit)?,
    onSettings: () -> Unit,
    onInfo: () -> Unit,
) {
    val colors = RelicTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                BackButton(onBack)
                if (onHome != null) HomeButton(onHome)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                CircleIconButton(
                    onClick = onInfo,
                    contentDescription = stringResource(R.string.cd_info),
                ) {
                    InfoGlyph(colors.textPrimary)
                }
                CircleIconButton(
                    onClick = onSettings,
                    contentDescription = stringResource(R.string.cd_settings),
                ) {
                    GearGlyph(colors.textPrimary)
                }
            }
        }

        SceneryHeader(HeaderScene.EXPEDITION, textScrim = true) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth(0.52f)
                    .padding(start = 16.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.onScenery,
                    maxLines = 2,
                )
                if (position != null) {
                    Text(
                        text = stringResource(
                            R.string.map_expedition_position, position.first, position.second
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onScenery,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** The expedition's field note and provenance, one tap away rather than cluttering the map. */
@Composable
private fun ExpeditionInfoDialog(expedition: Expedition, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.ok)) } },
        title = { Text(expedition.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(expedition.note, style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = "${stringResource(R.string.museum_provenance)}: ${expedition.provenance}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
    )
}

/**
 * Teaser for the museum piece this expedition becomes once finished.
 *
 * Uses a crop of the starter plot from the artwork already resident in
 * memory, rather than sourcing a dedicated reward illustration that does not
 * exist yet. Section 3 treats artifact ceremonies as a milestone reward, not
 * a requirement for every plot -- this card is the honest, cheap version of
 * that promise until a real reward asset pipeline exists.
 */
@Composable
private fun ExpeditionRewardCard(
    artwork: ImageBitmap?,
    expedition: Expedition,
) {
    val colors = RelicTheme.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlotThumbnail(
            artwork = artwork,
            source = expedition.art.size,
            grid = expedition.grid,
            plot = expedition.starterPlot,
            placeholder = colors.plotCover,
            modifier = Modifier.size(44.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.map_reward_title),
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary,
            )
            Text(
                text = stringResource(R.string.map_reward_locked, expedition.plotCount),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
        }
    }
}

@Composable
private fun ExpeditionProgressBar(restored: Int, total: Int) {
    val colors = RelicTheme.colors
    val fraction = if (total == 0) 0f else restored.toFloat() / total

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.map_restored),
                style = MaterialTheme.typography.labelLarge,
                color = colors.textSecondary,
            )
            Text(
                text = stringResource(R.string.map_count, restored, total),
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary,
            )
        }
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                // The numbers above already say this, and a screen reader
                // announcing a percentage straight after "12 / 36" is noise.
                .clearAndSetSemantics {
                    contentDescription = "$restored of $total plots restored"
                },
            color = colors.action,
            trackColor = colors.gridLine,
        )
    }
}

@Composable
private fun MapMessage(message: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = RelicTheme.colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(32.dp),
        )
    }
}
