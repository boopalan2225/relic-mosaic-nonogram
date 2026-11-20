package com.clevercorner.relic.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.common.CheckGlyph
import com.clevercorner.relic.ui.common.ChevronRightGlyph
import com.clevercorner.relic.ui.common.FrameInset
import com.clevercorner.relic.ui.common.FrameWidth
import com.clevercorner.relic.ui.common.InnerRuleWidth
import com.clevercorner.relic.ui.common.RelicRibbon
import com.clevercorner.relic.ui.common.RibbonHeight
import com.clevercorner.relic.ui.common.goldFrame
import com.clevercorner.relic.ui.common.innerHighlight
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The plain-card row vocabulary every Settings section is built from.
 *
 * Reused rather than redrawn: `ui-idea/Relic_Settings_UI_AI_Agent_Spec.md`
 * asks for one consistent row height, icon size and divider treatment
 * across every section, and the only way that stays true after the tenth
 * row is to have exactly one implementation of each row shape.
 */

/**
 * One settings group: a gold-ruled card with its name on a ribbon
 * straddling the top edge -- Home's "CURRENT EXPEDITION" device, so this
 * screen is made of the same objects as the one the player arrives from.
 *
 * The frame is the shared two-rule "tooled edge" ([goldFrame] outside,
 * [innerHighlight] a sliver within). The fill stays flat
 * `surface` rather than Home's teal gradient: every row's text
 * colour in this package is calibrated against that flat fill, and a
 * gradient behind a page of body copy is where "fancy" tips into
 * "illegible".
 *
 * [frameTint] replaces the gold rule with a flat one. It exists for exactly
 * one caller -- Debug -- whose error-red is not decoration but the
 * universal "this is destructive" signal.
 */
@Composable
fun SettingsSection(title: String, frameTint: Color? = null, content: @Composable ColumnScope.() -> Unit) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(SectionCorner)
    val frame = Modifier
        .fillMaxWidth()
        // The ribbon overhangs the card, so the card is pushed down by half
        // of it and the surrounding Box draws outside those bounds.
        .padding(top = RibbonHeight / 2)
        .background(colors.surface, shape)
        .let { base ->
            if (frameTint == null) {
                base
                    .border(FrameWidth, goldFrame(), shape)
                    .padding(FrameInset)
                    .border(InnerRuleWidth, innerHighlight(), shape)
            } else {
                base
                    .border(FrameWidth, frameTint.copy(alpha = if (RelicTheme.isDark) 0.55f else 0.5f), shape)
                    .padding(FrameInset)
                    .border(InnerRuleWidth, frameTint.copy(alpha = if (RelicTheme.isDark) 0.4f else 0.3f), shape)
            }
        }

    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = frame.padding(horizontal = 16.dp)) {
            // Clears the half of the ribbon that lies inside the card.
            Spacer(Modifier.height(RibbonHeight / 2))
            content()
        }
        RelicRibbon(title)
    }
}

private val SectionCorner = 24.dp

@Composable
fun SettingsDivider() {
    HorizontalDivider(color = RelicTheme.colors.outline)
}

/**
 * One icon/title/body/switch row. The only place [Switch] colours are
 * specified.
 *
 * [accentColor] drives three things at once: the icon's own tint, the
 * [IconChip] wash behind it, and the track colour once the switch is on --
 * one value, so a row's colour never lands out of sync with its own toggle.
 * A tiny check rides the thumb when on, in that same colour, which is the
 * one bit of `thumbContent` M3's [Switch] already supports natively; it's
 * free polish, not a custom-drawn switch.
 *
 * Defaults to `gold` -- every toggle on this screen shares that one
 * identity colour now (see [SettingsScreen]'s "One colour, not four" note),
 * so a caller only needs to override this for a row that genuinely wants
 * to stand apart, which today is none of them.
 */
@Composable
fun ToggleRow(
    icon: @Composable (Color) -> Unit,
    title: String,
    body: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    accentColor: Color = RelicTheme.colors.gold,
) {
    val colors = RelicTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = checked, onValueChange = onCheckedChange, role = Role.Switch)
            .semantics(mergeDescendants = true) {}
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconChip(tint = accentColor) { icon(accentColor) }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary)
            Text(body, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            thumbContent = if (checked) {
                { CheckGlyph(tint = accentColor, size = 12.dp) }
            } else {
                null
            },
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.surface,
                checkedTrackColor = accentColor,
                checkedBorderColor = accentColor,
                uncheckedThumbColor = colors.textSecondary,
                uncheckedTrackColor = colors.surfaceVariant,
                uncheckedBorderColor = colors.outline,
            ),
        )
    }
}

/**
 * A tonal square behind a glyph, tinted with [tint] at low alpha.
 *
 * The spec's rule was "do not make every icon gold" -- read as "do not wash
 * the whole screen in one colour," not "every icon must be the same neutral
 * grey." Each row now carries one of three already-existing accent tokens
 * (`action`, `gold`, `accent`) rather than a colour invented for this
 * screen, so Settings gets variety without a new palette to maintain.
 */
@Composable
fun IconChip(tint: Color = RelicTheme.colors.textSecondary, content: @Composable () -> Unit) {
    val wash = tint.copy(alpha = if (RelicTheme.isDark) 0.22f else 0.15f)
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(wash),
        contentAlignment = Alignment.Center,
        content = { content() },
    )
}

/** One icon/title/body/chevron row that leaves Settings -- to another screen or another app. */
@Composable
fun NavRow(
    icon: @Composable (Color) -> Unit,
    title: String,
    body: String,
    onClick: () -> Unit,
    accentColor: Color = RelicTheme.colors.textSecondary,
) {
    val colors = RelicTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClickLabel = title, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconChip(tint = accentColor) { icon(accentColor) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary)
            Text(body, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        }
        ChevronRightGlyph(colors.textSecondary)
    }
}

/**
 * A row with no interaction at all -- not a disabled button, since there is
 * nothing a disabled button would eventually re-enable to. "Coming soon" is
 * the only cue a sighted user gets, and there is deliberately no chevron:
 * per the spec, "do not show a control that looks interactive if it has no
 * action." Deliberately not given an [accentColor] like its siblings --
 * staying neutral is itself the signal that these two rows are not yet
 * fully alive.
 */
@Composable
fun InactiveRow(icon: @Composable (Color) -> Unit, title: String, body: String) {
    val colors = RelicTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .semantics(mergeDescendants = true) {}
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconChip { icon(colors.textSecondary) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary)
            Text(body, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        }
        Text(
            text = stringResource(R.string.about_coming_soon),
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
        )
    }
}
