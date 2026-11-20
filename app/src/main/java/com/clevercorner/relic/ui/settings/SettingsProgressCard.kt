package com.clevercorner.relic.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.common.CompassGlyph
import com.clevercorner.relic.ui.common.PlotsGlyph
import com.clevercorner.relic.ui.common.ProgressTrack
import com.clevercorner.relic.ui.common.heroFrameGradient
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The overall dig, at a glance. Same counts Home and Museum already show
 * per-expedition -- gathered here rather than recomputed. `CompassGlyph` and
 * `PlotsGlyph` are the spec's own suggested icon concepts (map pin/route
 * marker; grid of squares) and both already existed, so this section --
 * the one the spec is strictest about keeping plain -- adds no new assets.
 */
@Composable
fun ProgressSummary(progress: SettingsProgress) {
    val colors = RelicTheme.colors
    Column(
        modifier = Modifier.padding(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(R.string.settings_progress_current_label),
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
            )
            Text(
                text = progress.currentExpeditionTitle ?: stringResource(R.string.settings_progress_none),
                // Serif, like the same name on Home: a title is an inscription.
                style = RelicTheme.type.cardTitle,
                color = colors.textPrimary,
            )
        }
        SettingsDivider()
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            StatColumn(
                icon = { CompassGlyph(colors.action, size = 18.dp) },
                value = "${progress.expeditionsCompleted} / ${progress.totalExpeditions}",
                label = stringResource(R.string.settings_progress_expeditions),
                valueColor = colors.action,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(36.dp)
                    .background(colors.outline),
            )
            StatColumn(
                icon = { PlotsGlyph(colors.gold, size = 18.dp) },
                value = "${progress.plotsRestored} / ${progress.totalPlots}",
                label = stringResource(R.string.settings_progress_plots),
                valueColor = colors.gold,
                modifier = Modifier.weight(1f),
            )
        }
        // Gold, the same fill as Home's expedition bar: the dig as a whole,
        // drawn the way one expedition of it already is.
        ProgressTrack(
            fraction = progress.plotsRestored.toFloat() / progress.totalPlots.coerceAtLeast(1),
            fillBrush = heroFrameGradient(),
        )
    }
}

@Composable
private fun StatColumn(
    icon: @Composable () -> Unit,
    value: String,
    label: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    val colors = RelicTheme.colors
    val badgeWash = valueColor.copy(alpha = if (RelicTheme.isDark) 0.22f else 0.15f)
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(badgeWash),
                contentAlignment = Alignment.Center,
            ) {
                icon()
            }
            Text(value, style = MaterialTheme.typography.titleLarge, color = valueColor)
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
    }
}
