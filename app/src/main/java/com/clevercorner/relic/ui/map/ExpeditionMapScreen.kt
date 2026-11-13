package com.clevercorner.relic.ui.map

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clevercorner.relic.domain.art.PlotCoord
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * Map screen: header, the excavation itself, and one clear action.
 *
 * The artwork gets the vertical space that is left over rather than a fixed
 * aspect box, because the six expeditions are square, 5:6, 2:3, 1:1 and 6:5.
 * Section 3 requires portrait and wide artworks to stay fully visible, so the
 * canvas fits rather than crops.
 */
@Composable
fun ExpeditionMapScreen(
    viewModel: ExpeditionMapViewModel,
    onDig: (PlotCoord) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = RelicTheme.colors

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        when {
            state.error != null -> MapMessage(state.error!!)
            state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            else -> MapContent(state, viewModel::selectPlot, onDig)
        }
    }
}

@Composable
private fun MapContent(
    state: MapUiState,
    onPlotTap: (PlotCoord) -> Unit,
    onDig: (PlotCoord) -> Unit,
) {
    val expedition = state.expedition ?: return
    val progress = state.progress ?: return
    val colors = RelicTheme.colors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = expedition.category.id.replace('_', ' ').uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
            )
            Text(
                text = expedition.title,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary,
            )
        }

        ExpeditionProgressBar(
            restored = state.restoredCount,
            total = state.plotCount,
        )

        ExpeditionMap(
            expedition = expedition,
            progress = progress,
            artwork = state.artwork,
            selectedPlot = state.selectedPlot,
            onPlotTap = onPlotTap,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        )

        Button(
            onClick = { state.selectedPlot?.let(onDig) },
            enabled = state.canDig,
            modifier = Modifier
                .fillMaxWidth()
                // Section 7: 48dp minimum for controls.
                .heightIn(min = 48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.action),
        ) {
            Text(if (state.restoredCount == 0) "Start Digging" else "Continue Digging")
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
                text = "Restored",
                style = MaterialTheme.typography.labelLarge,
                color = colors.textSecondary,
            )
            Text(
                text = "$restored of $total",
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
                // announcing a percentage straight after "12 of 36" is noise.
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
