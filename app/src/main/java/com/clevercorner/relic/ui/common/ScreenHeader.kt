package com.clevercorner.relic.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * Title bar with a back action and optional trailing chrome.
 *
 * Not Material's TopAppBar: Relic wants a two-line editorial header on its own
 * paper background, and bending the app bar into that shape costs more than
 * writing the twenty lines.
 *
 * The leading slot always occupies the same width, button or not, so the
 * title starts at the same x on every screen. Both controls are optional
 * and both reserve their space when absent -- when this was "collapse the
 * gap if there is no button", the title jumped sideways between screens.
 *
 * [onBack] goes up one level. The optional [onHome] is accepted purely so
 * callers that pass it through from a shared screen signature keep
 * compiling; this header no longer draws a Home control for it -- the
 * compass chrome has been removed app-wide, see [BackButton].
 *
 * [titleAlignment] defaults to left -- the house style everywhere else --
 * but a screen with a leading [onBack] and a same-width trailing slot (the
 * Museum's gear, say) can centre it instead and have the title land
 * genuinely centred in the row, since the two reserved slots cancel out.
 */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    onHome: (() -> Unit)? = null,
    titleAlignment: Alignment.Horizontal = Alignment.Start,
    trailing: @Composable (() -> Unit)? = null,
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
            BackButton(onBack)
        } else {
            Spacer(Modifier.size(CircleIconButtonSize))
        }

        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = titleAlignment,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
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

        trailing?.invoke()
    }
}
