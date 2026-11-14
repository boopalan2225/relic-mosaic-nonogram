package com.clevercorner.relic.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * Reserves layout space for a banner ad without integrating an ad SDK.
 *
 * Section 9: browsing banners, if approved, reserve layout space, and must
 * never block a saved reveal. Standard 320x50dp slot. No network call, no new
 * dependency — just the space, so wiring in a real ad unit later is a drop-in
 * rather than a layout change.
 *
 * Drawn as a dashed outline, matching the concept and making it obvious at a
 * glance that this is a reserved slot rather than a real, sold placement.
 */
@Composable
fun AdBannerPlaceholder(modifier: Modifier = Modifier) {
    val colors = RelicTheme.colors
    val outline = colors.textSecondary.copy(alpha = 0.5f)
    val shape = RoundedCornerShape(10.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 320.dp)
            .height(50.dp)
            .drawBehind {
                drawRoundRect(
                    color = outline,
                    cornerRadius = CornerRadius(10.dp.toPx()),
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(10.dp.toPx(), 7.dp.toPx())
                        ),
                    ),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.ad_placeholder),
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary,
        )
    }
}
