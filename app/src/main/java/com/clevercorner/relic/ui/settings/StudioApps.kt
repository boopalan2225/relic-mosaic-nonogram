package com.clevercorner.relic.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import com.clevercorner.relic.R
import com.clevercorner.relic.data.studio.StudioApp
import com.clevercorner.relic.ui.common.ChevronRightGlyph
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * "Our other creations": the studio's other apps, one row each.
 *
 * Which apps, and in what order, is decided in `data/studio` -- this file
 * only draws what it is handed, and hands the tapped package back through
 * [onOpen]. Absent entirely when [apps] is empty: an empty card with a
 * heading is a promise of something that is not there.
 */
@Composable
internal fun StudioAppsSection(apps: List<StudioApp>, onOpen: (packageName: String) -> Unit) {
    if (apps.isEmpty()) return
    SettingsSection(stringResource(R.string.studio_apps_title)) {
        apps.forEachIndexed { index, app ->
            if (index > 0) SettingsDivider()
            StudioAppRow(app, onClick = { onOpen(app.packageName) })
        }
    }
}

@Composable
private fun StudioAppRow(app: StudioApp, onClick: () -> Unit) {
    val colors = RelicTheme.colors
    val opens = stringResource(R.string.studio_apps_open_description, app.name)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = opens, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "${app.name}. $opens" }
            .heightIn(min = 56.dp)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        StudioAppIcon(app)
        Column(modifier = Modifier.weight(1f).padding(vertical = 2.dp)) {
            Text(app.name, style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary)
            Text(app.pitch, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        }
        ChevronRightGlyph(colors.textSecondary)
    }
}

/**
 * The app's icon: bundled if there is one, fetched if there is a link, the
 * app's initial if neither (or while the fetch is still out, or if it
 * fails). Decorative throughout: the name beside it says what it says.
 *
 * The bundled art is cropped just inside its own tile, so the generous
 * radius trims the last sliver of the source's backdrop.
 */
@Composable
private fun StudioAppIcon(app: StudioApp) {
    val frame = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp))
    val iconRes = app.iconRes
    val iconUrl = app.iconUrl
    when {
        iconRes != null -> Image(
            painter = painterResource(iconRes),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = frame,
        )
        iconUrl != null -> SubcomposeAsyncImage(
            model = iconUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = frame,
            loading = { InitialTile(app.name, frame) },
            error = { InitialTile(app.name, frame) },
        )
        else -> InitialTile(app.name, frame)
    }
}

@Composable
private fun InitialTile(name: String, modifier: Modifier) {
    val colors = RelicTheme.colors
    Box(
        modifier = modifier.background(colors.gold.copy(alpha = if (RelicTheme.isDark) 0.22f else 0.15f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name.firstOrNull()?.uppercase().orEmpty(),
            style = MaterialTheme.typography.titleLarge,
            color = colors.gold,
        )
    }
}
