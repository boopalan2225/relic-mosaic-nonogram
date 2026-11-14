package com.clevercorner.relic.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Raw palette. Section 7 of the master guide.
 *
 * Nothing outside this file should name a colour. Screens use the semantic
 * tokens in `RelicColors`, so "the dark theme's locked-plot cover" is one
 * decision in one place rather than a hex code sprinkled across six screens.
 *
 * Two themes, light and dark. No third theme, and no Material You dynamic
 * colour — the palette is deliberately part of the art direction, and letting
 * the launcher wallpaper repaint a Roman mosaic app would be absurd.
 */

// Light — cream paper, dark brown ink, teal actions.
val LightBackground = Color(0xFFFBF3E4)
val LightSurface = Color(0xFFFFFDF8)
val LightTextPrimary = Color(0xFF3B2A16)
val LightTextSecondary = Color(0xFF6E5A3C)
val LightAction = Color(0xFF0E7C7B)

// Darker than §7's starting #E0A62E, which measured 1.97:1 on cream — well
// under the 3:1 WCAG 2.2 AA needs for a meaningful outline or icon, and gold
// carries real meaning here (hint rings, the active category, map nodes).
// §7 says the starting tokens are a starting point to be validated, not a
// certification, so this is the validation.
val LightGold = Color(0xFFAD7B18)
val LightCellUnknown = Color(0xFFFFFCF4)

// Dark — midnight navy, deep teal, warm cream text.
val DarkBackground = Color(0xFF101B33)
val DarkSurface = Color(0xFF17253F)
val DarkTextPrimary = Color(0xFFF4E8CF)
val DarkTextSecondary = Color(0xFF9FB2CC)

// Brightened from §7's #17857E, which reached only 3.42:1 against the dark
// card — fine as a button fill, failing as the accent *text* the collection
// cards use it for, and failing again for the dark label sitting on the
// button. One brighter teal fixes both directions.
val DarkAction = Color(0xFF25A89E)
val DarkGold = Color(0xFFEFC263)
val DarkCellUnknown = Color(0xFF0C1529)

// Shared accents. Terracotta reads on both grounds, so it is not duplicated.
val Terracotta = Color(0xFFBF5B3C)
val MistakeLight = Color(0xFFB3402B)
val MistakeDark = Color(0xFFE2765C)

// Buried ground. Deliberately **opaque**.
//
// These started life as translucent tints and the first build on a device
// showed exactly why that was wrong: a high-contrast mosaic reads straight
// through even 90% coverage, so the whole artwork was visible before a single
// puzzle was solved. An unrestored plot is earth, not a dimmed window.
val LightGroundAvailable = Color(0xFFC9B391)
val LightGroundLocked = Color(0xFFA38A68)
val DarkGroundAvailable = Color(0xFF27395B)
val DarkGroundLocked = Color(0xFF1A2743)

// Brand chrome. The wordmark is a deeper brown than body text so it reads as a
// logo rather than a heading; the sky is the top of the header gradient that
// stands in for the concept's painted backdrop.
val LightWordmark = Color(0xFF7A4A1E)
val DarkWordmark = Color(0xFFF0C987)
val LightSky = Color(0xFFCFE6F2)
val DarkSky = Color(0xFF17253F)

// Board frame. The design draws a single warm rule around the whole grid, and
// "warm" resolves differently per ground: dark ink on cream paper, gold on
// midnight. Not reusing gridLineMajor -- that is a *rule between cells* and
// is deliberately muted, where this has to hold the board together.
val LightBoardFrame = Color(0xFF3B2A16)
val DarkBoardFrame = Color(0xFFC9A227)

// Crosshair: the row and column of the cell under the finger. Tinted from the
// action teal so the board's one "you are here" cue belongs to the same
// family as every other affirmative signal. Two strengths: a wash across the
// cells, and a stronger chip behind the clue numbers those cells answer to.
val LightCrosshair = Color(0x1F0E7C7B)
val LightCrosshairClue = Color(0x4D0E7C7B)
val DarkCrosshair = Color(0x2E25A89E)
val DarkCrosshairClue = Color(0x6625A89E)

// The banner badge straddling the top of the current-expedition card. Unlike
// the hero palette this one does flip per theme: a deep brown ribbon reads as
// stamped leather on parchment, but turns to mud on a midnight card, where
// gold is the equivalent gesture. Measured 6.1:1 and 6.8:1.
val LightRibbon = Color(0xFF7A4A1E)
val LightOnRibbon = Color(0xFFF4E8CF)
val DarkRibbon = Color(0xFFC9A227)
val DarkOnRibbon = Color(0xFF101B33)

// The selected half of the fill/cross toggle. Fixed in both themes, like the
// hero card: the design draws a warm cream chip with a dark glyph on it in
// light *and* dark, because the chip is meant to read as a physical key that
// has been pressed rather than as themed chrome. Measured 10.4:1.
val PaintSelected = Color(0xFFF4E4C4)
val PaintOnSelected = Color(0xFF3B2A16)

// Home's "current expedition" hero card is a deliberately fixed jewel-box
// palette, the same in both themes -- it is meant to read as a lit display
// case, not as more app chrome that should recolour with the system theme.
// Contrast-checked: cream/gold/muted text all clear 4.5:1 on the teal
// surface, and the CTA's white label clears 4.5:1 on its terracotta fill
// (the shared `Terracotta` token alone only reaches 4.4:1, hence a separate,
// slightly darker value here rather than reusing it).
val HeroSurface = Color(0xFF0F3D3B)
val HeroOnSurface = Color(0xFFF4E8CF)
val HeroOnSurfaceMuted = Color(0xFF9FB2CC)
val HeroGold = Color(0xFFEFC263)
val HeroCta = Color(0xFFA34728)
val HeroCtaOnColor = Color(0xFFFFFFFF)
