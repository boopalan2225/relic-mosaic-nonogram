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
 * Title bar with a back action and an optional Home action.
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
 * [onBack] goes up one level; [onHome] leaves the whole drill. See
 * [BackButton] for why both exist and when each is drawn.
 */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    onHome: (() -> Unit)? = null,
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
        // Back first, then Home: nearest destination nearest the edge, and
        // the order never changes, so the control under the thumb does not
        // depend on which screen you happen to be on.
        if (onBack != null) {
            BackButton(onBack)
        } else {
            Spacer(Modifier.size(CircleIconButtonSize))
        }

        if (onHome != null) {
            HomeButton(onHome)
        }

        Column(
            modifier = Modifier.weight(1f),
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
