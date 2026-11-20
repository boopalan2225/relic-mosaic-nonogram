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
enum class ThemeMode {
    SYSTEM, LIGHT, DARK;

    /**
     * Whether this mode paints dark, given what the system is doing.
     *
     * The one place the question is answered: [RelicTheme] asks it to pick a
     * palette, and the app's startup asks it to decide which theme's artwork
     * to decode before the first frame. Two answers could disagree, and the
     * cost of disagreeing is decoding the wrong 10 MiB of art.
     */
    fun resolvesDark(systemDark: Boolean): Boolean = when (this) {
        SYSTEM -> systemDark
        LIGHT -> false
        DARK -> true
    }
}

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
    /** A plain card's icon containers and other chrome with no puzzle/hero meaning. */
    val surfaceVariant: Color,
    /** Hairline borders and dividers on plain settings-style cards. */
    val outline: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val action: Color,
    val gold: Color,
    /** The selected theme chip's fill. Fixed in both themes -- see [GoldSoft]. */
    val goldSoft: Color,
    val accent: Color,

    /** Unexcavated ground on the map and unknown cells on the board. */
    val cellUnknown: Color,
    /** A cell the player has crossed off as empty. */
    val cellCrossed: Color,
    /**
     * Jeopardy: the wash over a mark the answer disagrees with, and the
     * fill of a heart that is still beating.
     *
     * One token for both on purpose -- a heart *is* a mistake not yet
     * made, and the two are read in the same glance when one of them
     * goes out. It was `cellMistake` while the board was the only thing
     * that used it.
     */
    val mistake: Color,
    /** Hairlines between cells. Drawn over the artwork, never baked into it. */
    val gridLine: Color,
    /** Heavier rule every five cells, so the eye can count runs. */
    val gridLineMajor: Color,

    /** Covering over a plot that has not been restored. Opaque: it is earth. */
    val plotCover: Color,
    /** Covering over a plot that is not reachable yet. Duller than [plotCover]. */
    val plotCoverLocked: Color,

    /**
     * The excavation's two materials: the earth a buried plot is set in, and
     * the cut stone capping it. See [DarkDigSoil] for why these are not
     * [plotCover] -- that one is also every artwork's placeholder and so
     * belongs to the surface palette, which in dark is navy.
     */
    val digSoil: Color,
    val digStone: Color,

    /**
     * The seal pressed into a restored plot, and the check cut into it.
     * Does not flip -- see [SealVerdigris]: it is read against the artwork,
     * which is the one thing in the app a theme may not touch.
     */
    val plotSeal: Color,
    val plotSealOn: Color,

    /** The brand wordmark. A logo colour, not a text colour. */
    val wordmark: Color,
    /** Top of the header backdrop gradient, standing in for painted scenery. */
    val sky: Color,

    /**
     * The app's three grounds, top to bottom: the colour a backdrop ends
     * on, the body cards sit on, and the ground a footer silhouette blends
     * into. In dark the first two are the same value on purpose -- see
     * [DarkPageCrown].
     *
     * Shared by Home and the puzzle screen. Named for the page rather than
     * for Home, which was the first screen to need one but is no longer the
     * only one.
     */
    val pageCrown: Color,
    val pageSurface: Color,
    val pageGround: Color,

    /** Cream lettering laid over a painted scenery header. See [OnScenery]. */
    val onScenery: Color,

    /** The single rule drawn around the whole puzzle board. */
    val boardFrame: Color,
    /** Fill of the banner badge on the current-expedition card. */
    val ribbon: Color,
    /** Lettering on [ribbon]. */
    val onRibbon: Color,
    val paintSelected: Color,
    /** Glyph drawn on [paintSelected]. */
    val paintOnSelected: Color,

    /**
     * Home's hero card and its two shortcut doors: one material, used at two
     * sizes. Theme-dependent -- parchment by day, deep teal by night. See
     * [LightHeroSurface] for why this stopped being a fixed palette.
     *
     * [heroSurface] is the flat middle of the ramp, for anything too small
     * for a gradient to be visible in; the three together are the card
     * itself. See [DarkHeroSurfaceHighlight] for why dark opens in blue.
     */
    val heroSurfaceHighlight: Color,
    val heroSurface: Color,
    val heroSurfaceDeep: Color,
    val heroOnSurface: Color,
    val heroOnSurfaceMuted: Color,
    val heroFrame: Color,
    /**
     * The two ends of the frame's gold gradient -- lit edge and shadowed
     * edge. [heroFrame] remains the flat value for hairlines too thin for a
     * gradient to be visible in. See [LightHeroFrameHighlight].
     */
    val heroFrameHighlight: Color,
    val heroFrameDeep: Color,
    /**
     * The CTA pill's ramp. [heroCta] is the middle stop and the one the
     * label is measured against; see [LightHeroCtaHighlight].
     */
    val heroCtaHighlight: Color,
    val heroCta: Color,
    val heroCtaDeep: Color,
    val heroCtaOnColor: Color,
    /** Ground behind a shortcut card's transparent artwork. Never a tint over it. */
    val shortcutArtWash: Color,

    /**
     * The board: a cream sheet of squared paper inside a gold-framed
     * plaque. Its own tokens because it is genuinely its own object --
     * paper in both themes, so none of these four flip.
     *
     * Everything *around* the board -- the header plaque, the toolbar, the
     * hint card -- is cut from the hero material above instead. It used to
     * have a parallel jewel-green palette, which is what made the puzzle
     * screen read as a different app in light theme.
     */
    val boardSheet: Color,
    val boardSheetLine: Color,
    val boardRule: Color,
    val boardCross: Color,
    /**
     * Clue numbers, which sit on the plaque rather than the sheet, and so
     * are the one piece of board ink that flips. See [LightBoardClueInk].
     */
    val boardClueInk: Color,
    val boardClueSpent: Color,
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
    surfaceVariant = LightSurfaceVariant,
    outline = LightOutline,
    textPrimary = LightTextPrimary,
    textSecondary = LightTextSecondary,
    action = LightAction,
    gold = LightGold,
    goldSoft = GoldSoft,
    accent = Terracotta,
    cellUnknown = LightCellUnknown,
    // 0.85, not the 0.55 this started at. The cross is a graphical mark
    // carrying real meaning ("I have ruled this cell out"), so WCAG 2.2
    // wants 3:1 against the cell behind it; 0.55 measured 2.6:1 on cream.
    // 0.85 reaches 4.5:1 and matches the design's firmly-inked X.
    cellCrossed = LightTextSecondary.copy(alpha = 0.85f),
    mistake = MistakeLight,
    gridLine = LightTextSecondary.copy(alpha = 0.25f),
    gridLineMajor = LightTextSecondary.copy(alpha = 0.55f),
    plotCover = LightGroundAvailable,
    plotCoverLocked = LightGroundLocked,
    digSoil = LightDigSoil,
    digStone = LightDigStone,
    plotSeal = SealVerdigris,
    plotSealOn = SealOnVerdigris,
    wordmark = LightWordmark,
    sky = LightSky,
    pageCrown = LightPageCrown,
    pageSurface = LightPageSurface,
    pageGround = LightPageGround,
    onScenery = OnScenery,
    boardFrame = LightBoardFrame,
    ribbon = LightRibbon,
    onRibbon = LightOnRibbon,
    paintSelected = PaintSelected,
    paintOnSelected = PaintOnSelected,
    heroSurfaceHighlight = LightHeroSurfaceHighlight,
    heroSurface = LightHeroSurface,
    heroSurfaceDeep = LightHeroSurfaceDeep,
    heroOnSurface = LightHeroOnSurface,
    heroOnSurfaceMuted = LightHeroOnSurfaceMuted,
    heroFrame = LightHeroFrame,
    heroFrameHighlight = LightHeroFrameHighlight,
    heroFrameDeep = LightHeroFrameDeep,
    heroCtaHighlight = LightHeroCtaHighlight,
    heroCta = LightHeroCta,
    heroCtaDeep = LightHeroCtaDeep,
    heroCtaOnColor = HeroCtaOnColor,
    shortcutArtWash = LightShortcutArtWash,
    boardSheet = LightBoardSheet,
    boardSheetLine = LightBoardSheetLine,
    boardRule = LightBoardRule,
    boardCross = LightBoardCross,
    boardClueInk = LightBoardClueInk,
    boardClueSpent = LightBoardClueSpent,
)

private val DarkRelicColors = RelicColors(
    background = DarkBackground,
    surface = DarkSurface,
    surfaceVariant = DarkSurfaceVariant,
    outline = DarkOutline,
    textPrimary = DarkTextPrimary,
    textSecondary = DarkTextSecondary,
    action = DarkAction,
    gold = DarkGold,
    goldSoft = GoldSoft,
    accent = Terracotta,
    cellUnknown = DarkCellUnknown,
    // Matched to light's 0.85 for the same reason. Measures 6.4:1 here.
    cellCrossed = DarkTextSecondary.copy(alpha = 0.85f),
    mistake = MistakeDark,
    gridLine = DarkTextSecondary.copy(alpha = 0.28f),
    gridLineMajor = DarkTextSecondary.copy(alpha = 0.58f),
    plotCover = DarkGroundAvailable,
    plotCoverLocked = DarkGroundLocked,
    digSoil = DarkDigSoil,
    digStone = DarkDigStone,
    plotSeal = SealVerdigris,
    plotSealOn = SealOnVerdigris,
    wordmark = DarkWordmark,
    sky = DarkSky,
    pageCrown = DarkPageCrown,
    pageSurface = DarkPageSurface,
    pageGround = DarkPageGround,
    onScenery = OnScenery,
    boardFrame = DarkBoardFrame,
    ribbon = DarkRibbon,
    onRibbon = DarkOnRibbon,
    paintSelected = PaintSelected,
    paintOnSelected = PaintOnSelected,
    heroSurfaceHighlight = DarkHeroSurfaceHighlight,
    heroSurface = DarkHeroSurface,
    heroSurfaceDeep = DarkHeroSurfaceDeep,
    heroOnSurface = DarkHeroOnSurface,
    heroOnSurfaceMuted = DarkHeroOnSurfaceMuted,
    heroFrame = DarkHeroFrame,
    heroFrameHighlight = DarkHeroFrameHighlight,
    heroFrameDeep = DarkHeroFrameDeep,
    heroCtaHighlight = DarkHeroCtaHighlight,
    heroCta = DarkHeroCta,
    heroCtaDeep = DarkHeroCtaDeep,
    heroCtaOnColor = HeroCtaOnColor,
    shortcutArtWash = DarkShortcutArtWash,
    boardSheet = DarkBoardSheet,
    boardSheetLine = DarkBoardSheetLine,
    boardRule = DarkBoardRule,
    boardCross = DarkBoardCross,
    boardClueInk = DarkBoardClueInk,
    boardClueSpent = DarkBoardClueSpent,
)

private val LocalRelicColors = staticCompositionLocalOf<RelicColors> {
    error("RelicColors requested outside RelicTheme")
}

/**
 * Whether the *resolved* theme is dark.
 *
 * Not the same question as `isSystemInDarkTheme()`, which ignores the user's
 * explicit Light/Dark choice in settings. Chrome artwork ships as a
 * light/dark pair and has to pick from the theme Relic actually settled on,
 * so the decision is published here rather than recomputed -- and possibly
 * disagreed with -- at each call site.
 */
private val LocalRelicIsDark = staticCompositionLocalOf<Boolean> {
    error("RelicTheme.isDark requested outside RelicTheme")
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
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = textSecondary,
        outline = outline,
        error = mistake,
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
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = textSecondary,
        outline = outline,
        error = mistake,
    )
}

@Composable
fun RelicTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val dark = themeMode.resolvesDark(systemDark = isSystemInDarkTheme())
    val relicColors = if (dark) DarkRelicColors else LightRelicColors

    CompositionLocalProvider(
        LocalRelicColors provides relicColors,
        LocalRelicIsDark provides dark,
    ) {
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

    /**
     * Named type roles for the illustrated screens.
     *
     * A plain constant rather than a `CompositionLocal` like [colors]: type
     * does not vary by theme, and there is no second set to switch between.
     * It is reached through [RelicTheme] purely so call sites have one
     * doorway into the design system instead of two.
     */
    val type: RelicTypography get() = RelicType

    /** True when the resolved theme is dark. See [LocalRelicIsDark]. */
    val isDark: Boolean
        @Composable @ReadOnlyComposable get() = LocalRelicIsDark.current
}
