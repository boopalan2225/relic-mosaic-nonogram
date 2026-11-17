package com.clevercorner.relic.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The diameter of every circular header control.
 *
 * Public because layouts that *omit* one still have to reserve its width --
 * [ScreenHeader] does exactly that on screens with no leading action. When
 * this was a bare `44.dp` here and a guessed `12.dp` spacer there, the title
 * jumped 32dp sideways between screens. One constant, no drift.
 */
val CircleIconButtonSize = 44.dp

/**
 * A circular, bordered tap target — the one chrome shape every icon button in
 * the concept art uses: home, settings, info.
 *
 * One container, many glyphs. "Every header icon is 44dp" is one declaration
 * here instead of six repeated inline styles. [background]/[borderWidth]/
 * [borderBrush] default to the plain neutral chrome (flat surface, hairline
 * border) that most icon buttons still want; [BackButton] and
 * [SettingsButton] override them to the gold-ring/hero-gradient "emblem"
 * material instead, the same fill [CategoryGlyph]'s tile uses.
 */
@Composable
fun CircleIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    background: Brush = SolidColor(RelicTheme.colors.surface),
    borderWidth: Dp = 1.dp,
    borderBrush: Brush = SolidColor(RelicTheme.colors.gridLineMajor),
    content: @Composable () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = modifier
            .size(CircleIconButtonSize)
            .background(background, CircleShape)
            .border(borderWidth, borderBrush, CircleShape)
            .semantics { this.contentDescription = contentDescription },
    ) {
        content()
    }
}
