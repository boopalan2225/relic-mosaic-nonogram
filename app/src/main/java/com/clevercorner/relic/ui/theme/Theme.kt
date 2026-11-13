package com.clevercorner.relic.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** User-selectable theme. Section 3 settings: System, Light, Dark. That is all. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/**
 * Semantic colour tokens.
 *
 * Material 3's scheme covers chrome; these cover the parts of Relic that
 * Material has no opinion about — buried plots, puzzle cells, excavation
 * states. Named for meaning, never appearance, so the dark theme is a
 * different value for the same idea rather than a parallel set of names.
 *
 * Conspicuously absent: any token that tints artwork. Section 7 is explicit
 * that the picture keeps its true colours in both themes. There is no global
 * invert and no dim filter, so there is no token for one.
 */
@Immutable
data class RelicColors(
    val background: Color,
    val surface: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val action: Color,
    val gold: Color,
    val accent: Color,

    /** Unexcavated ground on the map and unknown cells on the board. */
    val cellUnknown: Color,
    /** A cell the player has crossed off as empty. */
    val cellCrossed: Color,
    /** A filled cell that contradicts the answer, with mistake assistance on. */
    val cellMistake: Color,
    /** Hairlines between cells. Drawn over the artwork, never baked into it. */
    val gridLine: Color,
    /** Heavier rule every five cells, so the eye can count runs. */
    val gridLineMajor: Color,

    /** Covering over a plot that has not been restored. Opaque: it is earth. */
    val plotCover: Color,
    /** Covering over a plot that is not reachable yet. Duller than [plotCover]. */
    val plotCoverLocked: Color,
    /** Outline marking the plot the player is about to dig. */
    val plotHighlight: Color,
) {
    /**
     * Fill for a correct cell when solid-fill mode is on.
     *
     * Section 7 requires an alternative for players who find the image windows
     * interfere with deduction. Deriving it from [action] keeps that mode on
     * the same palette rather than inventing a parallel one.
     */
    val cellFilledSolid: Color get() = action
}

private val LightRelicColors = RelicColors(
    background = LightBackground,
    surface = LightSurface,
    textPrimary = LightTextPrimary,
    textSecondary = LightTextSecondary,
    action = LightAction,
    gold = LightGold,
    accent = Terracotta,
    cellUnknown = LightCellUnknown,
    cellCrossed = LightTextSecondary.copy(alpha = 0.55f),
    cellMistake = MistakeLight,
    gridLine = LightTextSecondary.copy(alpha = 0.25f),
    gridLineMajor = LightTextSecondary.copy(alpha = 0.55f),
    plotCover = LightGroundAvailable,
    plotCoverLocked = LightGroundLocked,
    plotHighlight = LightGold,
)

private val DarkRelicColors = RelicColors(
    background = DarkBackground,
    surface = DarkSurface,
    textPrimary = DarkTextPrimary,
    textSecondary = DarkTextSecondary,
    action = DarkAction,
    gold = DarkGold,
    accent = Terracotta,
    cellUnknown = DarkCellUnknown,
    cellCrossed = DarkTextSecondary.copy(alpha = 0.60f),
    cellMistake = MistakeDark,
    gridLine = DarkTextSecondary.copy(alpha = 0.28f),
    gridLineMajor = DarkTextSecondary.copy(alpha = 0.58f),
    plotCover = DarkGroundAvailable,
    plotCoverLocked = DarkGroundLocked,
    plotHighlight = DarkGold,
)

private val LocalRelicColors = staticCompositionLocalOf<RelicColors> {
    error("RelicColors requested outside RelicTheme")
}

private fun RelicColors.toMaterialScheme(dark: Boolean) = if (dark) {
    darkColorScheme(
        primary = action,
        onPrimary = DarkBackground,
        secondary = gold,
        onSecondary = DarkBackground,
        tertiary = accent,
        background = background,
        onBackground = textPrimary,
        surface = surface,
        onSurface = textPrimary,
        onSurfaceVariant = textSecondary,
        error = cellMistake,
    )
} else {
    lightColorScheme(
        primary = action,
        onPrimary = LightSurface,
        secondary = gold,
        onSecondary = LightTextPrimary,
        tertiary = accent,
        background = background,
        onBackground = textPrimary,
        surface = surface,
        onSurface = textPrimary,
        onSurfaceVariant = textSecondary,
        error = cellMistake,
    )
}

@Composable
fun RelicTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val relicColors = if (dark) DarkRelicColors else LightRelicColors

    CompositionLocalProvider(LocalRelicColors provides relicColors) {
        MaterialTheme(
            colorScheme = relicColors.toMaterialScheme(dark),
            typography = Typography,
            content = content,
        )
    }
}

/** Entry point for every screen: `RelicTheme.colors.plotCover`. */
object RelicTheme {
    val colors: RelicColors
        @Composable @ReadOnlyComposable get() = LocalRelicColors.current
}
