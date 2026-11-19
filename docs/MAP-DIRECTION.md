# Relic Expedition-Map Screen Direction

Status: approved direction — implemented in a **single shot**, not in phases
Scope: `ui/map/ExpeditionMapScreen.kt` and everything it draws
Reference: the supplied "Mosaic Floors / The Buried Market" mock (light theme)
Sibling document: `direction.md` (Home revamp) — same conventions, same vocabulary

### Rulings from B, folded in

| # | Question | Ruling |
|---|---|---|
| 1 | Dark theme | The mock is light only. Dark is derived here from the app's own palette and the dark band art — there is no second mock to match |
| 2 | Header art | `header_expedition_light/dark.webp` are final for now. They are long; **zoom and crop, overflow is fine**. Re-cut the art later only if the finished screen proves it needs it |
| 3 | Grid semantics | Art reveals on **completion only**. Untouched plots wear a lock and are not tappable; the one open dig is highlighted; part-finished work keeps that highlight and stays covered |
| 4 | Slab / tile art | **No assets.** Grids vary (6x6, 5x6, 4x6, …), so every border, tile and gutter is drawn responsively in code |

---

## Purpose

The map screen today is a stack of generic Material parts: a chrome row of four
circular buttons, a label-plus-`LinearProgressIndicator`, a canvas, a `Button`,
and a reward `Row`. The concept is a **single staged scene**: a zoomed painted
band, a parchment sheet torn over it, one excavation slab, one jewelled CTA, and
a filmstrip of sibling digs.

This is a composition rebuild, not a padding pass. The target reading order is:

1. Painted category band — identity of *where you are digging*.
2. Expedition title block with the plot counter — identity of *what you are digging*.
3. The excavation slab — the only thing that matters.
4. One action: **Continue Digging**.
5. Siblings filmstrip — where to go next.
6. Ad slot (already owned by `RelicNavHost`, see §4.9).

---

## 1. Reference proportions

The mock panel is approximately `869 x 1741 px`. Treat these as normalised
composition targets, never as hardcoded pixels.

| Region | Mock bounds (y) | Fraction of height | Target behaviour |
|---|---:|---:|---|
| Painted header band | `0 – 318` | ~18% | Full-bleed width, fixed aspect, cropped-zoomed |
| Parchment sheet top edge | `≈ 310` | — | Overlaps the band by ~8–12dp |
| Title + plots pill | `330 – 480` | ~9% | Wraps content; pill right-aligned |
| Excavation slab | `500 – 1215` | ~41% | Takes the leftover vertical space |
| Continue Digging CTA | `1265 – 1355` | ~5% | 56dp pill, full content width |
| Sibling filmstrip | `1390 – 1595` | ~12% | Horizontally scrollable, clipped last item |
| Ad slot | `1610 – 1700` | ~5% | 320x50, already global |

Horizontal:

- Screen outer margin: ~3% of width (`14dp` at 412dp). The sheet is wider than
  Home's cards on purpose — it is a sheet of paper, not a card.
- Sheet inner padding: `16dp`; the slab inherits that, nothing else.
- Back-control diameter: ~8.5% of width → reuse `CircleIconButtonSize` (44dp).
- Excavation slab: 6 columns x 6 rows with a visible gutter between covered
  tiles (~1.5% of slab width ≈ `4dp`).

---

## 2. Current structural mismatches

1. **Header is not zoomed.** `SceneryHeader` draws `header_expedition_light`
   (1440x287, 5.02:1) at `ContentScale.FillWidth`, so on a 412dp phone the band
   is 82dp of thin ribbon. The mock's band is ~2.6:1 and ~155dp — the same
   painting, cropped and enlarged.
2. **Four header buttons.** Back, Home, Info and Gear. The mock has exactly one:
   Back.
3. **No category identity.** The mock leads with the *category* ("Mosaic
   Floors" + tagline + emblem). The screen currently leads with the expedition
   title and "Expedition 2 of 3".
4. **Progress is a bar + two labels.** The mock has one green pill: `11 / 36 plots`.
5. **Plot covers are flat abutting rectangles** with a rails-and-nodes overlay.
   The mock has discrete rounded tiles with gutters, locks, check badges and one
   gold selection ring — and **no connecting rails**.
6. **No sheet.** Everything sits straight on the screen gradient; the mock puts
   it on parchment.
7. **Reward card instead of a filmstrip.** `ExpeditionRewardCard` is a teaser the
   mock does not have; the mock navigates sideways instead.
8. **Home's frame language is trapped in `ui/home`.** `goldFrame()`,
   `innerHighlight()`, `heroSurfaceGradient()` and the CTA pill are exactly what
   this screen needs, and are currently `internal` to the Home package.

---

## 3. Header band direction

### 3.1 Source geometry

| Asset | Size | Aspect | Subject placement |
|---|---:|---:|---|
| `header_expedition_light.webp` | `1440 x 287` | 5.02 | Foliage at left; flat teal centre; mosaic arch + face from x≈0.52 to 1.0 |
| `header_expedition_dark.webp` | `1440 x 319` | 4.51 | Same staging, darker ground |

### 3.2 The zoom, and the one way it is allowed to be done

Target band aspect: **2.6:1** (`height = width / 2.6`, clamped to `128dp…172dp`
so a tablet does not get a billboard and a small phone keeps its slab).

Implement with `ContentScale.Crop` **plus a `BiasAlignment`** on the `Image`
itself. The scale and the alignment must happen *inside* the painter.

> **Hard-won rule — do not relitigate this.** `androidx.compose.foundation.Image`
> applies `clipToBounds()` *before* `paint()`. Any `graphicsLayer`/`offset`
> transform placed on the Image sits **outside** the clip: the painting is
> cropped to the band first, and the transform then slides the already-cropped
> rectangle, leaving an empty gap behind it. This cost four rounds on the Home
> header. "Overflow and translate" is impossible; "crop with alignment" is
> correct.

Crop maths at 2.6:1 on the light asset: `2.6 / 5.02 = 51.8%` of the painting's
width stays visible, i.e. a **1.93x** zoom. That is the mock.

Overflow is explicitly acceptable (ruling 2): whatever falls outside the band is
simply not shown. Both files stage the same painting — leaves left, flat ground
centre, arch and face right — so one bias rule serves both, with a small
per-theme nudge because the dark file is 4.51:1 and the light 5.02:1.

Alignment: the subject is right-of-centre, so the visible slice must be biased
right — but not fully, or the arch is pinned to the frame edge and the pink
flowers (x≈0.97) intrude. Start at:

```
horizontalBias = +0.55   // light
horizontalBias = +0.50   // dark  (4.51:1 → 1.73x zoom, slightly wider slice)
verticalBias   =  0f     // full height, always
```

Both constants live next to the `HeaderScene` entry, one per theme, named and
commented. Tune on device, do not scatter magic numbers at the call site.

### 3.3 Chrome on the band
- **Back** only: `CircleIconButton` at top-start, `16dp` from both edges,
  `BackButton`'s existing content description.
- **Home** stays *only* when `onHome != null`, immediately right of Back with a
  `4dp` gap. Map is two levels deep and Back only undoes one of them; the mock's
  empty teal ground at top-left is the one place it costs nothing.
- **Info and Settings are removed from this screen.** The expedition note now
  lives permanently in the title block (§4.2), which is what the dialog existed
  to reveal, and Settings is one Back away. `ExpeditionInfoDialog` is deleted;
  `onSettings` is dropped from `ExpeditionMapScreen`'s signature and from the
  `Routes.MAP` call site. (This removes an existing shortcut — decided, §11.1.)

### 3.4 Category identity block

Overlaid on the band, bottom-start, above the sheet's torn edge:

| Element | Spec |
|---|---|
| Emblem tile | 44dp rounded square (`SquareCorner * 0.6`), `goldFrame()` 2dp rule, `heroSurface` fill, `CategoryGlyph(category)` at 22dp |
| Title | `RelicTheme.type.displayTitle`, `colors.onScenery`, max 1 line, `stringResource(category.labelRes())` |
| Tagline | `RelicTheme.type.body`, `colors.onScenery` at 90%, max 2 lines, `stringResource(category.descriptionRes())` |

Use the **existing** category strings — "Roman Mosaics" / "Roman floors, villa
art and grand patterns." The mock's "Mosaic Floors" is concept copy for the same
slot. Do not hardcode mock text, and do not add a parallel string set.

`textScrim = true` stays mandatory: cream on the bright foliage measures 1.13:1
without it.

---

## 4. Body direction

### 4.1 The parchment sheet

One `Column` on a shaped background, `14dp` outer margin, pulled up `-10dp` so
it overlaps the band. Top corners `28dp`, bottom corners `0dp` (it runs behind
the filmstrip and off the bottom).

- Fill: `heroSurfaceGradient()` — the same material as Home's cards, so the two
  screens are visibly the same app. Do **not** invent a second parchment ramp.
- Top edge: the mock's torn-paper deckle. Without an asset, draw a `Path` with
  4–6 shallow `quadraticBezierTo` lobes across the top, amplitude `6dp`, as a
  custom `Shape`. See §8 for the asset request that replaces it.
- A `1dp` `colors.heroFrameHighlight` at 25% along the torn edge sells the paper
  thickness. Nothing else — no drop shadow, the band behind it is already dark.

### 4.2 Title block

```
Row(top)
  Column(weight 1f)
    expedition.title       → type.cardTitle,  colors.heroOnSurface
    expedition.note        → type.body,       colors.heroOnSurfaceMuted, max 2 lines
  PlotsPill
LaurelSprigGlyph at both outer edges, 20dp, colors.gold, vertically centred on the title
```

**PlotsPill**: `RoundedCornerShape(50)`, `colors.action` at 18% fill, `1dp`
`colors.action` at 45% rule, horizontal padding `14dp`, height `30dp`, label
`stringResource(R.string.map_count_plots, restored, total)` in
`type.progressLabel` / `colors.action`. The string already exists.

`ExpeditionProgressBar` and `R.string.map_restored` / `map_count` usages on this
screen are deleted — the pill is the progress indicator now. Keep the pill's
`clearAndSetSemantics { contentDescription = R.string.cd_progress }` so the
screen reader still announces "11 of 36 plots restored".

"Expedition 2 of 3" (`positionInCategory`) is dropped from the header: the
filmstrip shows position far better than a counter does. `MapUiState.positionInCategory`
becomes dead — remove it rather than leaving it to rot.

### 4.3 Excavation slab — `ExpeditionMap.kt` rework

Keep the whole architecture: **draw the artwork once, then cover what is not
restored.** Only the cover and overlay vocabulary changes.

#### State vocabulary (ruling 3)

The domain already says exactly this and does not change: `plotState()` opens
the starter plot, then exactly **one** plot at a time in reading order among
everything orthogonally reachable. Nothing partial is ever revealed.

| `PlotState` | Tappable | Artwork | Tile treatment |
|---|---|---|---|
| `RESTORED` | no (nothing left to do) | **revealed, permanently** | no cover; teal check badge |
| `AVAILABLE` | yes | hidden | earth tile + gold selection ring + glow — "dig here" |
| `IN_PROGRESS` | yes | hidden (finish it to see it) | same gold ring, plus a small gold pip marking saved work |
| `LOCKED` | **no** | hidden | duller tile + lock glyph |

`selectPlot()` already refuses `LOCKED`, so "not clickable" costs no new code —
but the tile must also be visibly duller than the open one, or players will
keep tapping it.

| Layer | Now | Target |
|---|---|---|
| Slab | artwork bounds + `1.5dp` `gridLineMajor` rim | parchment inset slab: `plotCover` fill, `RoundedCornerShape(18dp)`, `1.5dp` `heroFrame` at 40% rim |
| Covered plot | flat abutting rect | rounded tile, corner `10dp`, inset `2dp` each side (→ `4dp` gutter), fill `plotCover` (available) / `plotCoverLocked` (locked) |
| Locked plot | `drawLockGlyph` at a node | `drawLockGlyph` centred, radius `26%` of the tile's min side, `colors.textSecondary` |
| Restored plot | artwork + node ring + check | artwork + check badge: `colors.action` disc at `20%` of tile, white `drawCheckGlyph` |
| Selected plot | gold disc | gold **ring**: rounded-square `Stroke(3dp)` in `colors.gold` on the tile's outline, plus a `colors.gold` @12% fill wash and a `6dp` outer glow ring at 25% |
| Grid lines over art | `colors.gridLine` (dark) | `colors.onScenery` at 55%, `1dp` — cream hairlines, as the mock draws them |
| Rails between nodes | present | **removed** |

Notes that matter:

- The `0.5f` cover bleed stays for abutting edges, but rounded tiles are inset,
  so inflate *then* inset — order is: `uvToRect` → `inflate(0.5f)` → `deflate(2dp)`.
- `drawExcavation(..., drawNodes = false)` is also Home's hero preview via
  `ExpeditionMapPreview`. Badges/locks/ring belong strictly behind `drawNodes`,
  so Home's card keeps its clean look for free. Do not fork this function.
- Checkmark policy: **every** restored plot gets a badge, as the mock draws
  them. (The mock shows only three because it is a painting; eleven at 20% is
  still legible.) If it reads as busy on device, the fallback — badge only
  restored plots adjacent to an unrestored one — is a one-predicate change.
- **Responsive, grid-agnostic geometry** (ruling 4). Nothing here may assume
  6x6. Corner radius, gutter, lock size, badge size and ring width are all
  derived from the measured tile: `corner = tileMin * 0.16f`,
  `gutter = tileMin * 0.06f`, `lock = tileMin * 0.26f`, clamped to sane dp
  floors so a 10x10 grid does not render lint-sized locks. A 4x6 and a 6x6 must
  both look deliberate with no per-grid constants anywhere.
- Tap target: unchanged. `placement.plotAt(point, grid)` already works and must
  not learn about gutters — a tap in the gutter should still select the nearest
  plot, and hit-testing the un-inset rect is exactly that behaviour for free.

### 4.4 Continue Digging CTA

The mock's pill is the deep-teal jewel, not Home's parchment pill. Both are the
same object, so **extract** rather than copy:

`ui/common/PrimaryActionPill.kt`

```kotlin
@Composable
fun PrimaryActionPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    pulsing: Boolean = true,
    fill: Brush = heroSurfaceGradient(),       // Home keeps today's look
    contentColor: Color = RelicTheme.colors.heroOnSurface,
    laurels: Boolean = true,
)
```

Lifted verbatim from `CurrentExpeditionCard.ContinueButton`, including the focus
rule thickening (`FrameWidth * 2`), the `graphicsLayer` pulse, the laurel
sprigs and the trailing `PlayGlyph`. Home then calls it with defaults and loses
~90 lines; Map calls it with `fill = heroAccentGradient()` and
`contentColor = colors.heroCtaOnColor`.

Contrast gate: `heroAccentGradient()`'s bright stop is held to the top 18% and
`heroCta` is the stop the label is measured against — that is already documented
in `HomeFrame.kt` and is why this is safe. Map gets its own labels,
`R.string.map_start_digging` / `R.string.map_continue_digging`, matching the
mock; Home keeps `home_start_expedition` / `home_continue_expedition` untouched.

`enabled = state.canDig`, height `56dp`, full sheet width.

### 4.5 Sibling filmstrip

A `LazyRow` below the CTA, `12dp` gap, `contentPadding` `start/end = 16dp` so the
last card clips at the edge exactly as the mock shows.

Each item, `116dp` wide:

| State | Treatment |
|---|---|
| Current | `heroSurfaceGradient()` + `goldFrame()` 2dp + `innerHighlight()` inner rule; title in `heroOnSurface`, 2 lines |
| Unlocked sibling | `heroSurface` flat, `1dp` `heroFrame` at 35%; title in `heroOnSurfaceMuted` |
| Locked sibling (`!expedition.isPlayable`) | thumbnail at 45% alpha + a `colors.surface` disc with `drawLockGlyph` centred over it |

Thumbnail: `ArtworkFitted` (never crops — §3 of the product spec) inside a
`96dp x 76dp` rounded `12dp` box, fed by `rememberThumbnail(cache, asset, px)`.
`ArtImageCache` already LRU-caches thumbnails, so six of these cost nothing.

Tap on an unlocked sibling **replaces** the current map rather than stacking
maps; see §5.

### 4.6 Ad slot — nothing to build

`RelicNavHost` already renders one `AdBanner` (a real 320x50 AdMob view, test
unit) pinned under the `NavHost` for every route except Home. The mock's dashed
`320 x 50` box is that banner. **Do not add an `AdBanner` inside the map screen**
— one slot, one owner, §9 of the product spec.

The only possible change is in §5 if Map goes edge-to-edge.

---

## 5. Navigation, state and edge-to-edge

### 5.1 Edge-to-edge (decided: yes)

The mock paints the band behind the status bar. `RelicNavHost` currently gives
that to Home alone via `bleedsPastSystemBars = currentRoute == Routes.HOME`.

Minimal, honest change:

```kotlin
val bleedsPastSystemBars = currentRoute in setOf(Routes.HOME, Routes.MAP)
```

plus `Modifier.navigationBarsPadding()` on the ad `Box` when bleeding (Home has
no ad, so this case does not exist today and *will* break the banner if missed),
and `Modifier.statusBarsPadding()` on the Map's Back control only. Six lines,
and the band finally reaches the top of the glass as the mock paints it.

### 5.2 ViewModel additions

```kotlin
data class SiblingExpedition(
    val id: String,
    val title: String,
    val art: ArtAsset,
    val isPlayable: Boolean,
    val isCurrent: Boolean,
)
```

- `MapUiState` gains `siblings: List<SiblingExpedition>` and **loses**
  `positionInCategory`.
- `Catalog` gains `fun siblingsOf(expeditionId: String): List<Expedition>`,
  implemented next to `positionInCategory` and sharing its group lookup —
  two functions walking `groups` differently is how they drift apart.
- `ExpeditionMapViewModel` exposes `val artwork: ArtImageCache` publicly (it
  already holds it privately; `CatalogViewModel` sets the precedent) so the
  filmstrip can request thumbnails.
- Siblings load with the expedition, before the 6 MiB full-art decode. The
  filmstrip must be visible while the slab is still dusty.

### 5.3 Screen signature

```kotlin
fun ExpeditionMapScreen(
    viewModel: ExpeditionMapViewModel,
    onDig: (PlotCoord) -> Unit,
    onOpenExpedition: (String) -> Unit,   // new: filmstrip
    onBack: () -> Unit,
    onHome: (() -> Unit)?,
    modifier: Modifier = Modifier,
)
```

`onSettings` is gone (§3.3). At the `Routes.MAP` call site:

```kotlin
onOpenExpedition = { id ->
    navController.navigate(Routes.map(id)) {
        popUpTo(Routes.MAP) { inclusive = true }   // sideways, never deeper
        launchSingleTop = true
    }
}
```

Without `popUpTo`, browsing five siblings leaves five maps on the stack and Back
walks the player backwards through their own sightseeing.

---

## 6. Component and file direction

Target: no file over 600 lines; every file one cohesive job.

| File | Action | Est. lines |
|---|---|---|
| `ui/map/ExpeditionMapScreen.kt` | Rewrite as orchestration only: load/error/content, sheet layout, section order | ~200 |
| `ui/map/MapHeaderBand.kt` | **New.** Zoomed band, back/home chrome, category identity block | ~150 |
| `ui/map/ExpeditionTitleBlock.kt` | **New.** Title, note, laurels, plots pill | ~110 |
| `ui/map/ExpeditionFilmstrip.kt` | **New.** `LazyRow` + one item composable | ~160 |
| `ui/map/ExpeditionMap.kt` | Rework cover/overlay vocabulary in place (§4.3); architecture untouched | ~280 |
| `ui/map/ExpeditionMapViewModel.kt` | Siblings in, `positionInCategory` out, cache exposed | +35 |
| `ui/common/RelicFrames.kt` | **Moved** from `ui/home/HomeFrame.kt`, verbatim, imports updated across `ui/home` | ~140 |
| `ui/common/PrimaryActionPill.kt` | **New.** Extracted from `CurrentExpeditionCard.ContinueButton` | ~150 |
| `ui/common/SceneryHeader.kt` | Add `bandAspect` + `focus: BiasAlignment` params; crop path, never transform | +30 |
| `ui/home/CurrentExpeditionCard.kt` | Delete `ContinueButton`/`ctaPulse`/`LaurelSprig`, call the shared pill | −90 |
| `ui/RelicNavHost.kt` | `onOpenExpedition`, drop `onSettings`, optional edge-to-edge (§5.1) | +12 |
| `data/content/ContentRepository.kt` | `Catalog.siblingsOf` | +12 |

Deleted outright: `ExpeditionRewardCard`, `ExpeditionInfoDialog`,
`ExpeditionProgressBar`, and the now-unused `map_reward_title`,
`map_reward_locked`, `map_expedition_position` strings. Dead code that "might
come back" is how a 600-line screen happens.

`HomeFrame.kt` members are `internal`, which is module-wide — Map *could* import
them from `ui.home` and compile. Don't. A map screen reaching into the home
package is a layering lie; move the file.

---

## 7. Typography, colour and accessibility

Tokens only — no raw `Color(0xFF…)` anywhere in this work.

| Slot | Style | Colour |
|---|---|---|
| Category title | `type.displayTitle` | `colors.onScenery` |
| Category tagline | `type.body` | `colors.onScenery` @ 90% |
| Expedition title | `type.cardTitle` | `colors.heroOnSurface` |
| Expedition note | `type.body` | `colors.heroOnSurfaceMuted` |
| Plots pill | `type.progressLabel` | `colors.action` |
| CTA label | `type.actionLabel`, SemiBold | `colors.heroCtaOnColor` |
| Filmstrip label | `type.eyebrow` | per state, §4.5 |

Requirements:

- Every text/background pair ≥ **4.5:1**; the lock and check glyphs are
  meaningful graphics and need ≥ **3:1** against their tile.
- Touch targets ≥ 48dp: Back, CTA, each filmstrip item, each plot tile
  (a 6x6 grid on a 384dp slab gives 64dp tiles — fine; if a future 8x8 lands,
  the tap target is the whole un-inset rect, which keeps it honest).
- The screen scrolls. At a 2.0 font scale the title block and the filmstrip grow;
  the slab keeps `weight(1f)` with a `heightIn(min = 240.dp)` floor and the
  column gets `verticalScroll`. Same compromise Home made, same reason.
- Band, emblem and laurels are `contentDescription = null`. They are decorative;
  the text next to them already says it.
- The plots pill owns the progress announcement (`R.string.cd_progress`); the
  slab keeps its existing per-plot semantics.

---

## 8. Assets — nothing outstanding

Everything needed is already in the repo: `header_expedition_light/dark.webp`
(cropped and zoomed per §3.2), `laurel_sprig_left/right.webp`, the vector
category glyphs in `CategoryGlyphs.kt`, the lock / check / play glyphs in
`Glyphs.kt`, and expedition thumbnails via `ArtImageCache`.

Per rulings 2 and 4, **no new art is requested and none is waited on**:

- The parchment sheet, its torn top edge, the excavation slab, the plot tiles
  and every rule on them are drawn in code, because the grid shape varies per
  expedition and a nine-patch cannot follow a 4x6 as well as a 6x6.
- The band is the existing painting, cropped. If the crop looks soft or badly
  framed once the screen is on a device, that is a later art re-cut, not a
  blocker now.
- The header emblem is `CategoryGlyph` in a gold-framed tile, which is the same
  vocabulary the rest of the app already speaks.

---

## 9. Implementation — one shot

No phases. The whole screen lands in a single pass, in this dependency order,
and the build is green at the end of it rather than at six checkpoints:

1. `ui/home/HomeFrame.kt` → `ui/common/RelicFrames.kt` (verbatim move, package
   change, imports updated across `ui/home`).
2. `ui/common/PrimaryActionPill.kt` extracted from `CurrentExpeditionCard`;
   Home switched over to it with its defaults so Home stays pixel-identical.
3. `ui/common/SceneryHeader.kt` gains `bandAspect` + `focus`.
4. `Catalog.siblingsOf` → `ExpeditionMapViewModel` siblings + exposed cache.
5. `ExpeditionMap.kt` cover/overlay rework, fully grid-agnostic.
6. `MapHeaderBand`, `ExpeditionTitleBlock`, `ExpeditionFilmstrip`, then
   `ExpeditionMapScreen` composing the four.
7. `RelicNavHost` wiring: `onOpenExpedition`, `onSettings` dropped, Map added to
   the edge-to-edge set, ad gets `navigationBarsPadding()`.
8. Strings added/removed; dead composables deleted.
9. `./gradlew assembleDebug --offline` must pass. **No tests are written in this
   pass** — house rule: implementation first, tests when asked.

Each phase compiles and runs. No phase leaves two implementations of the same
thing alive "temporarily".

---

## 10. Acceptance checklist

**Header**
- [ ] Band is ~2.6:1 and the mosaic arch reads at roughly mock size in both themes.
- [ ] No `graphicsLayer` or `offset` transform anywhere near the band image.
- [ ] Back (and conditionally Home) at top-start; no info or gear.
- [ ] Emblem + category name + tagline legible over the foliage with the scrim on.

**Body**
- [ ] Parchment sheet overlaps the band; torn top edge visible.
- [ ] Title, note, laurels and the green `11 / 36 plots` pill on one block.
- [ ] No linear progress bar, no reward card.

**Slab**
- [ ] Covered plots are discrete rounded tiles with visible gutters.
- [ ] Locks on locked tiles, check badges on restored, one gold ring on the selection.
- [ ] Restored artwork is continuous with cream hairlines; no connecting rails.
- [ ] Home's hero preview is unchanged.

**Action and filmstrip**
- [ ] One full-width teal CTA with gold rim, laurels and play glyph.
- [ ] Filmstrip scrolls; current item gold-framed; locked siblings dimmed with a lock.
- [ ] Tapping a sibling replaces the map; Back from it returns to the previous screen, not a chain of maps.

**Global**
- [ ] Exactly one `AdBanner` in the app, still owned by `RelicNavHost`.
- [ ] Every text pair ≥ 4.5:1, every meaningful glyph ≥ 3:1.
- [ ] Usable at 2.0 font scale on a 360x640 viewport via scroll.
- [ ] No file over 600 lines; no leftover dead composables or strings.

---

## 11. Decisions taken on B's behalf

B's reply settled the art and grid questions and handed the rest over. These are
the calls made, and the reasoning, so they can be reversed knowingly:

1. **Settings and Info leave the map screen.** The mock has neither; Settings is
   one Back away and the expedition note now lives permanently in the title
   block, which is all the dialog ever showed.
2. **"Expedition 2 of 3" is dropped.** The filmstrip shows position better than
   a counter does, and the band has no room for both.
3. **Existing category strings are used** ("Roman Mosaics" / "Roman floors,
   villa art and grand patterns."). The mock's "Mosaic Floors" is concept copy
   for the same slot; renaming categories is a content decision, not a layout one.
4. **Map goes edge-to-edge**, with the ad banner given a navigation-bar inset.
5. **CTA reads "Continue Digging" / "Start Digging"** — new strings on the Map
   screen only. Home keeps its own wording.
6. **Dark theme** keeps the mock's structure exactly and swaps only the palette:
   the dark band art, `heroSurfaceGradient()`'s blue-into-teal ramp for the
   sheet, and the same gold rules. The one thing that must not be copied from
   light is the parchment cream — that is a bruise at night, as `HomeFrame`
   already learned.
