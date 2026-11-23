package com.clevercorner.relic.ui.settings

import androidx.compose.runtime.Immutable
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.common.ProgressTrack
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * One expedition's state for the Developer Tools progress list.
 *
 * A plain data holder, the same pattern as [SettingsProgress]: Settings
 * renders whatever its caller already computed from
 * [com.clevercorner.relic.ui.catalog.CatalogUiState] rather than importing
 * the catalogue's own domain types directly.
 */
@Immutable
data class DebugExpeditionState(
    val expeditionId: String,
    val title: String,
    val restored: Int,
    val total: Int,
    val isUnlocked: Boolean,
    val isComplete: Boolean,
)

/**
 * The per-expedition debug panel inside Developer Tools: one row per
 * installed expedition, each a live readout of exactly what
 * [com.clevercorner.relic.domain.model.unlockedExpeditionIds] would compute
 * for it, plus the controls to walk it to any other *valid* state.
 *
 * "Valid" is the operative word here. There is no hidden override flag --
 * every button below moves the same save fields the real game moves (see
 * `SaveRepository.debugSetRestoredPlotCount`, `debugSetPurchased` and
 * `debugClearExpedition`), so a row never shows a state the rest of the app
 * would disagree with.
 */
@Composable
fun DebugExpeditionList(
    expeditions: List<DebugExpeditionState>,
    onStepProgress: (String, Int) -> Unit,
    onSetComplete: (String) -> Unit,
    onSetPurchased: (String, Boolean) -> Unit,
    onClearExpedition: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        expeditions.forEach { expedition ->
            DebugExpeditionRow(
                state = expedition,
                onStepProgress = onStepProgress,
                onSetComplete = onSetComplete,
                onSetPurchased = onSetPurchased,
                onClearExpedition = onClearExpedition,
            )
        }
    }
}

@Composable
private fun DebugExpeditionRow(
    state: DebugExpeditionState,
    onStepProgress: (String, Int) -> Unit,
    onSetComplete: (String) -> Unit,
    onSetPurchased: (String, Boolean) -> Unit,
    onClearExpedition: (String) -> Unit,
) {
    val colors = RelicTheme.colors
    val errorColor = MaterialTheme.colorScheme.error

    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = state.title,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            DebugStatusBadges(state, errorColor)
        }
        Text(
            text = stringResource(R.string.settings_debug_plots_restored, state.restored, state.total),
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
        )
        ProgressTrack(
            fraction = if (state.total == 0) 0f else state.restored.toFloat() / state.total,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            DebugActionButton(stringResource(R.string.settings_debug_minus_plot)) {
                onStepProgress(state.expeditionId, -1)
            }
            DebugActionButton(stringResource(R.string.settings_debug_plus_plot)) {
                onStepProgress(state.expeditionId, 1)
            }
            DebugActionButton(stringResource(R.string.settings_debug_complete_button)) {
                onSetComplete(state.expeditionId)
            }
            DebugActionButton(
                text = stringResource(R.string.settings_debug_unlock_button),
                color = colors.action,
            ) {
                onSetPurchased(state.expeditionId, true)
            }
            // "Lock" clears this expedition's whole save entry rather than
            // only flipping the purchased flag -- see
            // `SaveRepository.debugClearExpedition`. Unsetting the flag
            // alone would not lock an expedition the player has already
            // touched or whose predecessor is complete, and a lock button
            // that sometimes silently does nothing is worse than none.
            DebugActionButton(
                text = stringResource(R.string.settings_debug_lock_button),
                color = errorColor,
            ) {
                onClearExpedition(state.expeditionId)
            }
        }
    }
}

@Composable
private fun DebugStatusBadges(state: DebugExpeditionState, errorColor: Color) {
    val colors = RelicTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        DebugBadge(
            text = if (state.isUnlocked) {
                stringResource(R.string.settings_debug_status_unlocked)
            } else {
                stringResource(R.string.settings_debug_status_locked)
            },
            color = if (state.isUnlocked) colors.action else errorColor,
        )
        if (state.isComplete) {
            DebugBadge(text = stringResource(R.string.settings_debug_status_complete), color = colors.gold)
        }
    }
}

@Composable
private fun DebugBadge(text: String, color: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

@Composable
internal fun DebugActionButton(text: String, color: Color = RelicTheme.colors.textPrimary, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Text(text = text, style = MaterialTheme.typography.labelMedium, color = color)
    }
}
