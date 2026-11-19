package com.clevercorner.relic.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * A "more is on the way" note for the foot of a collection.
 *
 * Not tappable and not a button: it promises nothing specific, only that the
 * collection is still growing. Dressed like [ExpeditionCard] (gold frame,
 * hero gradient) so it reads as part of the Museum rather than an ad.
 */
@Composable
fun ComingSoonBanner(modifier: Modifier = Modifier) {
    val colors = RelicTheme.colors

    Card(
        modifier = modifier
            .fillMaxWidth()
            // One spoken unit: title then body, not two separate stops.
            .semantics(mergeDescendants = true) {},
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = colors.heroSurface),
        border = BorderStroke(FrameWidth, goldFrame()),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(heroSurfaceGradient())
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompassGlyph(colors.heroOnSurface, size = 32.dp)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.museum_coming_soon_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.heroOnSurface,
                )
                Text(
                    text = stringResource(R.string.museum_coming_soon_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.heroOnSurfaceMuted,
                )
            }
        }
    }
}
