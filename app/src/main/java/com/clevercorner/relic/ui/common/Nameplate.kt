package com.clevercorner.relic.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.ui.theme.RelicColors
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The museum label screwed onto a painted header: a title and, optionally,
 * one line of gold small print.
 *
 * Moved here from the puzzle header when Settings and the Wallet needed the
 * same plate -- it is the same hardware as the Back button and the toolbar,
 * so every painted header now shares it rather than each cutting its own.
 *
 * Cut from [heroSurfaceGradient] and ruled in [goldFrame]. Opaque on
 * purpose: a translucent plate over a busy painting is the half-measure
 * that produced the original "title is not highlighted enough" complaint.
 * (A translucent "glass" fill at 60% was tried and rejected by B.)
 *
 * Ink comes from [RelicColors.heroOnSurface] rather than `onScenery`,
 * because the type does not sit on scenery. That pairing is the one the
 * hero material guarantees contrast against in both themes.
 */
@Composable
fun Nameplate(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(NameplateCorner)

    Column(
        modifier = modifier
            .clip(shape)
            .background(heroSurfaceGradient(), shape)
            .border(NameplateRule, goldFrame(), shape)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = colors.heroOnSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                // Gold, not muted ink: the plate has room for exactly one
                // accent, and it belongs on the one fact worth finding.
                color = colors.gold,
                maxLines = 1,
            )
        }
    }
}

private val NameplateCorner = 14.dp
private val NameplateRule = 1.5.dp
