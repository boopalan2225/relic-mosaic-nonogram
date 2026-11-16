package com.clevercorner.relic.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.common.CheckGlyph
import com.clevercorner.relic.ui.common.MoonGlyph
import com.clevercorner.relic.ui.common.SunGlyph
import com.clevercorner.relic.ui.common.SystemThemeGlyph
import com.clevercorner.relic.ui.theme.RelicTheme
import com.clevercorner.relic.ui.theme.ThemeMode

/**
 * Three equal-width theme chips: System, Light, Dark.
 *
 * The spec's own mock only draws two (Light/Dark); System stays because it
 * is a real, already-shipped and already-default choice (see
 * [SettingsScreen]'s doc comment). The chip itself is otherwise exactly the
 * spec's description: a tonal gold fill plus a small check badge for the
 * selected option, a neutral outlined chip for the rest.
 */
@Composable
fun ThemeChipRow(themeMode: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ThemeMode.entries.forEach { mode ->
            ThemeChip(
                mode = mode,
                selected = themeMode == mode,
                onSelect = { onSelect(mode) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ThemeChip(mode: ThemeMode, selected: Boolean, onSelect: () -> Unit, modifier: Modifier = Modifier) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(16.dp)
    // Selected gets a two-stop gold ramp rather than a flat fill -- the one
    // place on this screen a gradient earns its keep, since it is the
    // single control the player looks at to confirm "yes, this one is on."
    val background = if (selected) {
        Brush.verticalGradient(listOf(colors.goldSoft, colors.gold))
    } else {
        Brush.verticalGradient(listOf(colors.surfaceVariant, colors.surfaceVariant))
    }
    val border = if (selected) colors.gold else colors.outline
    val contentColor = if (selected) colors.paintOnSelected else colors.textPrimary
    val label = stringResource(
        when (mode) {
            ThemeMode.SYSTEM -> R.string.settings_theme_system
            ThemeMode.LIGHT -> R.string.settings_theme_light
            ThemeMode.DARK -> R.string.settings_theme_dark
        }
    )

    Box(
        modifier = modifier
            .heightIn(min = 72.dp)
            .clip(shape)
            .background(background, shape)
            .border(1.dp, border, shape)
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton)
            .semantics(mergeDescendants = true) {},
    ) {
        Column(
            modifier = Modifier.align(Alignment.Center).padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            when (mode) {
                ThemeMode.SYSTEM -> SystemThemeGlyph(contentColor)
                ThemeMode.LIGHT -> SunGlyph(contentColor)
                ThemeMode.DARK -> MoonGlyph(contentColor)
            }
            Text(label, style = MaterialTheme.typography.bodyMedium, color = contentColor, maxLines = 1)
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(colors.paintOnSelected),
                contentAlignment = Alignment.Center,
            ) {
                CheckGlyph(tint = colors.goldSoft, size = 10.dp)
            }
        }
    }
}
