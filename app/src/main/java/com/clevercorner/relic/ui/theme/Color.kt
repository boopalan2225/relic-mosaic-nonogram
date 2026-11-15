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

// Home's three grounds, top to bottom. These were **one** colour until the
// concept review: a single `sceneGround` was the banner's fade target, the
// whole page fill and the pathway's ground at once, and filling an entire
// screen with a colour sampled from a sunset-lit horizon is what made light
// mode read as peach rather than parchment.
//
// Three jobs, three values, one restrained gradient between them.
//
// 1. Fade: sampled from the *bottom edge* of each home banner master, so the
//    painting still dissolves into its own colour and there is no seam.
//    Measured, not chosen -- re-sample if either banner is repainted.
// 2. Body: what the cards actually sit on. Pale warm parchment by day, deep
//    teal by night, matching the concept.
// 3. Footer: the ground the pathway's transparent upper edge blends into.
//    A touch deeper than the body so the scene settles rather than floats.
//
// Nothing prints text directly on any of them; every card carries its own
// surface.
val LightHomeHeaderFade = Color(0xFFEDB996)
val DarkHomeHeaderFade = Color(0xFF0A2A48)
val LightHomeBody = Color(0xFFF6E8CF)
val DarkHomeBody = Color(0xFF0C2E3A)
val LightHomeFooterGround = Color(0xFFE8D3AE)
val DarkHomeFooterGround = Color(0xFF09222C)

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

// Home's "current expedition" hero card.
//
// This was a **fixed** jewel-box palette -- identical values in both themes,
// on the argument that the card should read as a lit display case rather
// than as chrome. The concept disagrees plainly: light mode draws a sheet of
// parchment with brown ink, dark mode a deep teal panel with cream. So the
// card flips with the theme like everything else, and the fixed-palette idea
// is gone rather than kept as a dead option.
//
// Every pair below is measured (see the ratios in each comment), and the
// numbers assume the card sits on `homeBodySurface`.

// Light: parchment, brown ink, warm gold rule, copper ribbon, teal action.
val LightHeroSurface = Color(0xFFFBF0DA)
val LightHeroOnSurface = Color(0xFF3B2A16) // 12.2:1
val LightHeroOnSurfaceMuted = Color(0xFF7A5C38) // 5.4:1
val LightHeroFrame = Color(0xFFAD7B18) // 3.3:1 on the card, 3.1:1 on the body
val LightHeroCta = Color(0xFF0E7C7B) // cream label 4.9:1

// Dark: deep teal panel -- explicitly *not* the generic navy `surface`,
// which is the note the concept review opened with.
val DarkHeroSurface = Color(0xFF0F3A3C)
val DarkHeroOnSurface = Color(0xFFF4E8CF) // 10.2:1
val DarkHeroOnSurfaceMuted = Color(0xFFA8C3C0) // 6.6:1, cooler than the title
val DarkHeroFrame = Color(0xFFEFC263) // 7.4:1 on the card, 8.6:1 on the body

// Darker than the obvious #11776E, which left cream at 4.45:1 -- a rounding
// error short of AA, and "nearly passes" is a fail. 5.2:1 here.
//
// It is deliberately *lower* contrast against the card than its own label is
// against it (1.95:1, under the 3:1 a meaningful boundary needs). The
// button's double gold outline carries that boundary instead at 7.4:1, which
// is what the outline is for; the fill only has to carry its label.
val DarkHeroCta = Color(0xFF0E6B63)
val HeroCtaOnColor = Color(0xFFF4E8CF)

// The banner badge straddling the top of the hero card. Deep brown reads as
// stamped leather on parchment and turns to mud on a teal panel, where a
// dark teal field with gold lettering is the equivalent gesture.
// Measured 6.1:1 and 8.6:1.
val LightRibbon = Color(0xFF7A4A1E)
val LightOnRibbon = Color(0xFFF4E8CF)
val DarkRibbon = Color(0xFF0B2F31)
val DarkOnRibbon = Color(0xFFEFC263)

// The two shortcut doors. Same surfaces as the hero card -- they are the same
// material, one storey down -- plus a wash behind the transparent artwork so
// a trowel and a temple painted at different scales read as a matched pair.
// The wash is a *ground*, never a tint over the art: §7 keeps artwork true.
val LightShortcutArtWash = Color(0xFFF2E0BF)
val DarkShortcutArtWash = Color(0xFF0A2C2E)

// Cream text over the painted scenery headers, both themes. Previously this
// borrowed `heroOnSurface`, which worked only while the hero palette was
// theme-independent; now that the hero card flips, the map's title would
// have gone brown-on-dark-painting. One token, one job.
//
// Fixed rather than themed on purpose: both banner masters are dark in their
// text region and `SceneryHeader`'s scrim guarantees the worst case (~5:1).
val OnScenery = Color(0xFFF4E8CF)

// The selected half of the fill/cross toggle. Fixed in both themes, like the
// hero card: the design draws a warm cream chip with a dark glyph on it in
// light *and* dark, because the chip is meant to read as a physical key that
// has been pressed rather than as themed chrome. Measured 10.4:1.
val PaintSelected = Color(0xFFF4E4C4)
val PaintOnSelected = Color(0xFF3B2A16)

