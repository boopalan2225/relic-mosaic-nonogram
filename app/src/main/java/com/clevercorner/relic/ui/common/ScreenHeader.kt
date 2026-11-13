package com.clevercorner.relic.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * Title bar with an optional back action.
 *
 * Not Material's TopAppBar: Relic wants a two-line editorial header on its own
 * paper background, and bending the app bar into that shape costs more than
 * writing the twenty lines.
 */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
) {
    val colors = RelicTheme.colors

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 20.dp, top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (onBack != null) {
            val backLabel = stringResource(R.string.cd_back)
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .semantics { contentDescription = backLabel },
            ) {
                BackChevron()
            }
        } else {
            Spacer(Modifier.size(12.dp))
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary,
                )
            }
        }
    }
}

/**
 * A back chevron, drawn rather than imported.
 *
 * Relic needs exactly one icon so far. Pulling in the Material icon library
 * for a two-line polyline would be a strange trade, and this inherits the
 * theme's text colour for free.
 */
@Composable
private fun BackChevron() {
    val tint = RelicTheme.colors.textPrimary
    Canvas(Modifier.size(24.dp)) {
        val stroke = size.minDimension * 0.09f
        val backX = size.width * 0.62f
        val tipX = size.width * 0.34f
        val midY = size.height / 2f
        val reach = size.height * 0.2f
        drawLine(
            color = tint,
            start = Offset(backX, midY - reach),
            end = Offset(tipX, midY),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(tipX, midY),
            end = Offset(backX, midY + reach),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}
