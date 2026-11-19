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

// Neutral chrome for plain settings-style cards, icon containers and
// hairline dividers -- UI with no puzzle or hero-card meaning at all.
// `gridLine` is the board's hairline and says so in its own doc comment;
// borrowing it for a generic settings divider would be the same layering
// mistake the hero card already learned from. Added for the Settings
// redesign (see the Settings UI spec in ui-idea/).
val LightSurfaceVariant = Color(0xFFF1E8D8)
val LightOutline = Color(0xFFD9CCB8)
val DarkSurfaceVariant = Color(0xFF1E2D4B)
val DarkOutline = Color(0xFF344761)

// The selected theme chip's fill. Fixed in both themes, like
// [PaintSelected]: a selected segment is a pressed physical key, not themed
// chrome, so ink text on it reuses [PaintOnSelected] rather than a new
// "on-gold-soft" token -- same chip material, same rule, one less token.
val GoldSoft = Color(0xFFE8BD70)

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

// The excavation's two materials: the earth a plot is buried in, and the cut
// stone capping it.
//
// These are **not** the ground tokens above, and the split is the whole reason
// the map stopped looking like thirty-six buttons. `plotCover` doubles as the
// placeholder behind every artwork in the app, so it has to belong to the
// surface palette -- which in dark means navy. A trench lit by a lamp is not
// navy. Earth is warm and nearly black at night; limestone stays pale and warm
// in both themes, because a quarried block does not change colour when the sun
// goes down, it only gets less of it.
//
// Keep the pair far apart in lightness. Crown, foot, groove shadow and carved
// lock are all lerps between these two or toward black, so a narrow gap here
// flattens the entire slab at once.
val LightDigSoil = Color(0xFF83663F)
val LightDigStone = Color(0xFFE8D5AF)
val DarkDigSoil = Color(0xFF2B2419)
val DarkDigStone = Color(0xFF8C7B5E)

// The seal pressed into a restored plot, and the lettering on it.
//
// Fixed in both themes for the same reason as [GoldSoft], but a stronger
// one: this disc sits on *artwork*. A mosaic does not change colour when the
// app's theme does, so neither may the thing that has to stay legible on top
// of it.
//
// Green rather than the action teal, which is what it used to be. Half the
// catalogue is Mediterranean blue-green tesserae, and a teal seal landing on
// teal tiles is a seal nobody can see. Oxidised bronze is the one saturated
// colour antiquity genuinely owns that the rest of this palette does not
// already use. White measures 5.2:1 on it.
val SealVerdigris = Color(0xFF2E7A4F)
val SealOnVerdigris = Color(0xFFFFFFFF)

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
// Three jobs, three values, blended into one gradient by `homeGround()`.
//
// 1. Scenery edge: the **measured** last row of each backdrop, averaged
//    across its full width. Neither picture is cropped any more -- each is
//    drawn at its own full height -- so the file's last row genuinely is
//    the colour the page has to pick up.
//
// 2. Body: what the cards actually sit on.
//
//    In dark these first two are **the same value, deliberately**. That
//    master ends in a flat navy wash because it was painted as a
//    whole-screen backdrop, so the page simply carries on in it: there is
//    no transition to disguise, and painting and page are one surface from
//    the status bar down to the pathway's blend. It also gives the hero
//    card slightly *more* separation than the teal it replaces (1.29:1
//    against #0D4248, versus 1.23:1), so seamlessness cost nothing.
//
//    In light they differ, because that master ends in painted ground
//    rather than a flat fill. #EAB794 is a sunlit horizon, and carrying it
//    down the whole page is exactly what made light mode read as peach
//    instead of parchment; it blends into parchment instead.
//
// 3. Footer: what the pathway's transparent upper edge blends into.
//
// Nothing prints text directly on any of them; every card carries its own
// surface. Re-measure if either backdrop is repainted.
// These were named for Home because Home was the only screen painting a
// ground. The puzzle screen now stands on the same three, so they are named
// for what they are -- the app's page, crown to foot -- rather than for the
// first screen that happened to need one. A second set tuned separately is
// how the puzzle screen ended up looking like a different app.
val LightPageCrown = Color(0xFFEAB794)
val DarkPageCrown = Color(0xFF0F2C46)
val LightPageSurface = Color(0xFFF6E8CF)
val DarkPageSurface = Color(0xFF0F2C46)
val LightPageGround = Color(0xFFE3C49C)
val DarkPageGround = Color(0xFF0A2E38)

// Board frame. The design draws a single warm rule around the whole grid, and
// "warm" resolves differently per ground: dark ink on cream paper, gold on
// midnight. Not reusing gridLineMajor -- that is a *rule between cells* and
// is deliberately muted, where this has to hold the board together.
val LightBoardFrame = Color(0xFF3B2A16)
val DarkBoardFrame = Color(0xFFC9A227)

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
// numbers assume the card sits on `pageSurface`.

// Light: parchment, brown ink, warm gold rule, copper ribbon, teal action.
//
// The surface is a three-stop ramp for the same reason the frame is: a flat
// fill makes a card look printed on, and these are meant to be objects. It
// stays *warm* end to end -- the dark theme's blue crown below would be a
// bruise on parchment.
val LightHeroSurfaceHighlight = Color(0xFFFEF3DE)
val LightHeroSurface = Color(0xFFFBF0DA)
val LightHeroSurfaceDeep = Color(0xFFF7E9CE)
val LightHeroOnSurface = Color(0xFF3B2A16) // 12.2:1
val LightHeroOnSurfaceMuted = Color(0xFF7A5C38) // 5.4:1
val LightHeroFrame = Color(0xFFAD7B18) // 3.3:1 on the card, 3.1:1 on the body

// Dark: the card picks the page up and puts it down again.
//
// It was a flat deep teal, and against the repainted navy backdrop that
// read as a green panel pasted onto a blue screen -- the cards and the CTA
// were the only things on Home not in the scenery's colour family.
//
// So the ramp now *starts* in the header's blue and resolves into the teal
// the brand runs on, which is the same move the shortcut doors already
// make behind their artwork and the reason those were the one part of the
// screen that already sat right.
//
// Monotonically darkening, which is not decoration: a mid-stop brighter
// than its neighbours paints a visible band across the middle of the card.
val DarkHeroSurfaceHighlight = Color(0xFF15405A) // blue crown, cream 9.0:1
val DarkHeroSurface = Color(0xFF10404A) // cream 9.3:1, gold 6.8:1
val DarkHeroSurfaceDeep = Color(0xFF07323A) // teal foot, cream 11.3:1
val DarkHeroOnSurface = Color(0xFFF4E8CF) // 9.3:1
val DarkHeroOnSurfaceMuted = Color(0xFFA8C3C0) // 6.0:1, cooler than the title
val DarkHeroFrame = Color(0xFFEFC263) // 6.8:1 on the card, 8.2:1 on the body

// The frame is a *gradient*, as the concept paints it: light catching the
// top-left of a gold rule and falling away to bronze at the bottom-right.
// A flat gold rule is the one thing that most makes these cards look like
// software rather than an object.
//
// The light pair is cramped and that is not an accident. A parchment card on
// a parchment page measures 1.07:1, so the frame is the *only* thing
// carrying the card's boundary and every part of it owes 3:1. The obvious
// bright highlight (#D4A03A) manages 2.09:1 and is therefore unavailable;
// #B5821E is 3.01:1 and is as bright as this theme can legally go. The
// gradient is real, it just runs mid-gold to bronze rather than
// highlight-to-gold.
//
// Dark has no such problem -- a gold rule on a teal panel has room to
// spare -- so its highlight is allowed to actually look like a highlight.
val LightHeroFrameHighlight = Color(0xFFB5821E) // 3.0:1 on the card
val LightHeroFrameDeep = Color(0xFF7E5410) // 5.9:1
val DarkHeroFrameHighlight = Color(0xFFF7DD9A) // 8.3:1
val DarkHeroFrameDeep = Color(0xFFC08F2C) // 3.8:1

// The CTA pill, as a three-stop ramp: a lit rim along the top edge falling
// into deep water at the base, which is how the concept paints it.
//
// **The label only ever sits on the middle stop or below**, so that is the
// one that owes 4.5:1; the bright rim occupies the top ~18% and carries no
// text. Checked against `HeroCtaOnColor`, the cream the button actually
// prints -- the previous flat light value was annotated "4.9:1", which was
// measured against pure *white* and flattered it by most of a point. Its
// real figure was 4.13:1, under AA, so the light ramp is darker than a
// straight port of it would have been.
//
// Dark is pulled toward blue to match the card it sits on. It is
// deliberately *lower* contrast against that card than its own label is
// against it: the button's double gold outline carries the boundary, which
// is what the outline is for, and the fill only has to carry its label.
val LightHeroCtaHighlight = Color(0xFF12807A)
val LightHeroCta = Color(0xFF096661) // cream label 5.6:1
val LightHeroCtaDeep = Color(0xFF02514A) // 7.6:1
val DarkHeroCtaHighlight = Color(0xFF1C8690)
val DarkHeroCta = Color(0xFF0E626D) // cream label 5.8:1
val DarkHeroCtaDeep = Color(0xFF054653) // 8.6:1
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
val DarkShortcutArtWash = Color(0xFF082239)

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


// ---------------------------------------------------------------------------
// The board.
//
// The puzzle screen used to be a jewel-green table in *both* themes -- its
// own palette, deliberately outside the app's. It read exactly the way that
// description sounds: light theme wearing a dark theme's weight, chrome in
// colours nothing else on the screen shared. That identity is gone. The
// screen now stands on the app's own page grounds and its chrome is cut
// from the same hero material as every other card in Relic.
//
// What survives is the board *itself*, which really is its own object: a
// cream sheet of squared paper laid inside a gold-framed plaque. The sheet
// is cream in both themes because it is paper in both themes, so its grid
// lines, rules and crosses do not flip.
// ---------------------------------------------------------------------------
val LightBoardSheet = Color(0xFFFBF4E4)
val LightBoardSheetLine = Color(0xFFD5C9B1)
val LightBoardRule = Color(0xFF4F4030)
val LightBoardCross = Color(0xFF6B5B45)

val DarkBoardSheet = Color(0xFFEFE6D2)
val DarkBoardSheetLine = Color(0xFFCCC0A7)
val DarkBoardRule = Color(0xFF473A2B)
val DarkBoardCross = Color(0xFF5B4D3A)

/**
 * Clue numbers, which sit on the **plaque**, not on the sheet.
 *
 * This is the one piece of board ink that flips, and it has to: there are
 * now two plaque masters, parchment for light and deep teal for dark, so a
 * single dark-brown clue colour would be invisible on half of them. It was
 * previously borrowing the sheet's rule colour, which was correct only
 * while one parchment plaque served both themes.
 *
 * Spent clues -- lines the player has finished -- fade rather than vanish:
 * the numbers next door still have to be countable against them.
 * Measured 9.8:1 and 8.6:1 against their own plaques.
 */
val LightBoardClueInk = Color(0xFF4A3819)
val LightBoardClueSpent = Color(0xFF9B8B6E)
val DarkBoardClueInk = Color(0xFFF2E6CC)
val DarkBoardClueSpent = Color(0xFF8FB0B8)
