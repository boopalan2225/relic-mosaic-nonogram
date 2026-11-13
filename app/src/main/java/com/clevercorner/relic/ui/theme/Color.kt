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
val LightGold = Color(0xFFE0A62E)
val LightCellUnknown = Color(0xFFFFFCF4)

// Dark — midnight navy, deep teal, warm cream text.
val DarkBackground = Color(0xFF101B33)
val DarkSurface = Color(0xFF17253F)
val DarkTextPrimary = Color(0xFFF4E8CF)
val DarkTextSecondary = Color(0xFF9FB2CC)
val DarkAction = Color(0xFF17857E)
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
