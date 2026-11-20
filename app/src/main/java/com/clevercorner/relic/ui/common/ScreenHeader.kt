package com.clevercorner.relic.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * Title bar with a back action and optional trailing chrome.
 *
 * Not Material's TopAppBar: Relic wants a two-line editorial header on its own
 * paper background, and bending the app bar into that shape costs more than
 * writing the twenty lines.
 *
 * The title and subtitle are always centred -- the house rule for every
 * header in the app, painted ones included. Placement is
 * [CenteredHeaderRow]'s job, which keeps the title on the screen's true
 * centre whatever [leading] or [trailing] chrome is present and however
 * wide it is. Callers do not get an alignment switch: a header that can be
 * left-aligned on some screens is how they ended up different on each.
 *
 * [onBack] goes up one level. The optional [onHome] is accepted purely so
 * callers that pass it through from a shared screen signature keep
 * compiling; this header no longer draws a Home control for it -- the
 * compass chrome has been removed app-wide, see [BackButton].
 */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    onHome: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    val colors = RelicTheme.colors

    CenteredHeaderRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = HeaderInset, vertical = 8.dp),
        leading = { if (onBack != null) BackButton(onBack) },
        trailing = trailing,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * Side inset of every plain header. Shared so Archive, Daily Dig and the
 * rest cannot drift apart on where the Back button sits.
 */
val HeaderInset = 12.dp
