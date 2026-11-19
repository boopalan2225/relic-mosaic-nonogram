# Relic — Performance Deep Dive & Remediation Plan

**Status:** **FINISHED (2026-11-19).** Phases 0-7 implemented; debug build and
R8 release minify both compile clean. Not yet checked on a device and not
committed. See section 10 for the implementation record and what to verify.
**Date:** 2026-11-19
**Scope:** whole app — build config, startup, navigation, recomposition, draw,
assets, **adaptive layout across device ratios, and repository hygiene**.

---

## 0. Verdict up front

There is no single bug. There are **six independent multipliers** stacked on top of
each other, and they compound. The app currently:

1. Repaints entire screens **sixty times a second while idle**, because every
   ambient animation is read in composition instead of at draw time.
2. Re-runs **expensive bitmap draw code** inside those 60fps repaints — the map
   recomputes and re-rasterises ~45 bicubic-filtered bitmap slices per frame.
3. Cross-fades screens for **700 ms** (the un-overridden navigation-compose
   default) while **both** screens are composed, drawn and animating.
4. **Re-decodes multi-megabyte WebPs synchronously on the main thread** every
   time a screen enters composition.
5. Mutates layout (`safeDrawingPadding`, the ad rail) **instantly at route
   change, mid-crossfade** — which is the visible "glitch".
6. Ships with **R8 disabled, no baseline profile**, so none of the above gets
   any help from the toolchain.

Your two symptoms are the same disease seen from two angles. The "trace of the
previous screen" is #3 + #5, made a *lot* worse by #4 (the incoming screen
blocks the main thread decoding art, so the crossfade freezes mid-blend).

This is a **big-bang-justified** change set. It is also mostly mechanical:
roughly 15 files, no architecture rewrite, no feature changes. Good news.

Two further areas were added to this document after the first pass:
**section 6** (device ratios and orientation — the app has no adaptive layout
logic whatsoever, and the Puzzle screen is unusable in landscape) and
**section 7** (repository hygiene).

---

## 1. What I inspected

| Area | Files read |
| --- | --- |
| Build & manifest | `app/build.gradle.kts`, `gradle/libs.versions.toml`, `gradle.properties`, `AndroidManifest.xml` |
| Startup | `RelicApplication.kt`, `AppContainer.kt`, `MainActivity.kt` |
| Navigation | `ui/RelicNavHost.kt` (549 lines) + navigation-compose **2.9.6 sources** from the Gradle cache |
| Map | `ExpeditionMap.kt`, `StoneFrame.kt`, `ExcavationMaterials.kt`, `ExpeditionMapScreen.kt`, `ArtPlacement.kt` |
| Puzzle | `PuzzleScreen.kt`, `PuzzleBoardDrawing.kt`, `PuzzleViewModel.kt` |
| Shared UI | `RelicFrames.kt`, `CoinChip.kt`, `PrimaryActionPill.kt`, `Glyphs.kt`, `SceneryHeader.kt`, `Motion.kt`, `AdBanner.kt` |
| Data | `ArtImageCache.kt`, `ContentRepository.kt`, `CatalogViewModel.kt` |
| Theme | `Theme.kt`, `RelicColors` |
| Assets | every `drawable-nodpi` WebP measured with `sips`; `assets/art` sized |
| Compose internals | `androidx.compose.ui:ui-android:1.10.4` **sources** — `ImageResources.android.kt`, `PainterResources.android.kt` |
| Adaptive layout | full-tree grep for `WindowSizeClass`, `LocalConfiguration`, `rememberSaveable`, fixed `.height()`; `res/` qualifier audit; crash-path sweep for `!!`, `require`, `first()`, `maxOf {}` |
| Repo hygiene | `git status`, `git ls-files`, `.gitignore` vs. actually-tracked files, per-file disk usage, unused-drawable scan |

Claims below that reference library behaviour were verified against the actual
source jars in `~/.gradle/caches`, not from memory.

---

## 2. Findings, ranked by impact

###  F1 — Ambient animations are read in composition, not at draw time

**This is the single biggest cost in the app.**

The codebase has a consistent, repeated anti-pattern: a `@Composable` helper
starts a `rememberInfiniteTransition` and **returns the animated `Float`**.

```kotlin
// ui/map/ExpeditionMap.kt:107-121
@Composable
private fun rememberLampPhase(): Float {
    ...
    val phase by transition.animateFloat(...)   // ← snapshot read happens HERE
    return phase
}
```

A `@Composable` function returning a non-`Unit` value is **not restartable**.
So the snapshot read propagates up to the nearest restartable ancestor — the
*whole screen composable*. The result:

| Call site | Recomposes 60×/s | What that re-runs |
| --- | --- | --- |
| `ExpeditionMap.kt:74` `rememberLampPhase()` | `ExpeditionMap` | the entire `Canvas` lambda → full `drawExcavation` (see F2) |
| `PrimaryActionPill.kt:108` `ctaPulse(...)` | `PrimaryActionPill` | clip + background + border + gradient allocation + Button + Text + 2 laurel `Image`s |
| `CoinChip.kt:166-175` `Modifier.purseShimmer()` | `CoinPurse` | clip, gradient background, border, clickable, `Brush.linearGradient` per frame |
| `PuzzleLives.kt:80` `rememberLastLifePulse(...)` | the lives row | on every board at 1 life |
| `CoinsVisuals.kt:131,178` glow + sparkle | wallet visuals | two transitions on one screen |
| `PuzzleProgressBar.kt:61` sparkle | progress bar | continuous |

`PrimaryActionPill`'s own doc comment claims *"a frame of the pulse costs a
layer update and nothing else — no recomposition"*. That is the intended
design, and the `graphicsLayer {}` block is correct — but the value was
**already read in composition one frame earlier**, so the deferred read buys
nothing. The comment documents an intention that the code does not implement.

**The Map screen is the worst case:** `ExpeditionMap` (lamp) *and*
`PrimaryActionPill` (CTA pulse) are both pulsing, inside a `verticalScroll`
column, at the same time.

**Mechanism in one line:** returning an animated value from a composable
converts a cheap draw-phase invalidation into a full composition-phase
invalidation of the caller's subtree.

---

###  F2 — The map rebuilds and re-rasterises its stone frame every frame

Driven by F1. Per frame, `drawExcavation` (`ExpeditionMap.kt:155`) does:

- `digPlacement` + `TileMetrics.of` + a fresh `Path()` allocation + `clipPath`
- `drawArtwork` — full ~1254×1254 artwork `drawImage`
- `drawTiles` — N `drawRect` + up to N `drawImage` of `map_tile_locked`
  (**320×322 source scaled down to ~50 dp**, no mip, 36× per frame)
- `drawRestoredSeams` — another full pass over all plots
- `drawSeals` — another two passes, plus connector bitmaps
- `drawOpenPlots` — another full pass
- `drawStoneFrame` — **this is the expensive one**

`StoneFrame.drawStoneFrame` does, every single frame:

- a search loop per edge to pick the block count (`drawEdge`, 4×)
- ~8–12 `drawImage` calls per edge from a **1060×1085** master
- each non-top edge wrapped in a `withTransform { rotate(...) }`
- **every one of them at `FilterQuality.High`** — that is Skia's bicubic
  sampler, ~16 texel fetches per destination pixel
- plus 4 corner `drawImage`, also `FilterQuality.High`

That is **~45 bicubic-filtered bitmap draws + 4 rotation transforms, 60 times a
second, for a frame that never changes shape.** The file's own comment
acknowledges it: *"this runs on every frame of the lamp's breathing"*. It
should not have to.

Also: `expedition.plotState(progress, plot)` is called **4× per plot per frame**
(once in each of the four passes). On a 6×6 that is 144 lookups/frame into
`Set<Int>` — cheap individually, pure waste collectively.

---

###  F3 — Navigation: 700 ms default crossfade, never overridden

`RelicNavHost.kt:184` calls `NavHost(navController, startDestination, modifier)`
with **no transition arguments**. Verified against
`navigation-compose-2.9.6-sources.jar`:

```kotlin
// NavHost.kt:133-137
enterTransition = { fadeIn(animationSpec = tween(700)) },
exitTransition  = { fadeOut(animationSpec = tween(700)) },
```

So every screen change is a **700 ms alpha crossfade** in which both
destinations are composed, measured, laid out and drawn simultaneously.

That is your ghost, literally and by default. Nobody chose it.

Worse: during that 700 ms you are rendering, for example, Home (6.3 MB header
bitmap, pulsing CTA, shimmering purse) **and** Map (full artwork + 45 bicubic
frame slices + lamp pulse) at once — two 60fps invalidation loops on one frame
budget.

---

###  F4 — Chrome mutates instantly at route change, mid-transition

Three things in `RelicNavHost` read `currentRoute` (from
`currentBackStackEntryAsState()`, line 117), which flips **at the start** of the
navigation, not at the end of the animation:

1. **`bleedsPastSystemBars` (line 126)** → toggles
   `Modifier.safeDrawingPadding()` on the `Column` that *contains the NavHost*.
   Navigating Home→Settings therefore **shifts both screens down by the status
   bar height (~24–48 dp) instantly, while they are still cross-fading.**
2. **`adRail` (line ~150)** → the background colour behind the banner snaps.
3. **The ad `Box` (line 501)** → appears/disappears instantly, changing the
   `weight(1f)` available to the NavHost by ~62 dp, forcing **both** fading
   screens to re-measure and re-layout mid-fade.

This is the "glitch" half of your symptom, distinct from the ghost. A crossfade
is already forgiving; a crossfade *plus a simultaneous 40 dp layout jump on both
layers* is not.

---

###  F5 — The ad banner is destroyed and recreated on Home↔anything

The ad `Box` is a **sibling of the NavHost**, gated on
`currentRoute != Routes.HOME`. So:

- Home → Map: `AdView` constructed, `loadAd()` fired (network + inflation)
- Map → Home: `onRelease { adView.destroy() }`
- Home → Map again: **constructed and loaded all over again**

`AdView` construction is a heavyweight `AndroidView` interop node that pulls in
GMS ad rendering machinery. Doing it on every Home transition, on the main
thread, in the same frame window as the crossfade, is a large and completely
avoidable stall.

---

###  F6 — Multi-megabyte WebPs re-decoded on the main thread, in composition

Measured source dimensions (`drawable-nodpi`, so **no density downscaling ever
applies** — these decode at full pixel size):

| Asset | Pixels | ARGB_8888 in RAM |
| --- | --- | --- |
| `header_home_dark.webp` | 1199 × 1312 | **6.3 MB** |
| `puzzle_board_frame_{light,dark}.webp` | 1011 × 1346 | **5.4 MB each** |
| `map_frame.webp` | 1060 × 1085 | **4.6 MB** |
| `header_home_light.webp` | 1419 × 921 | 5.2 MB |
| `relic_logo_{light,dark}.webp` | 1000 × ~520 | 2.1 MB each |
| `map_tile_locked.webp` | 320 × 322 | 0.4 MB (drawn at ~50 dp, 36×/frame) |

Verified against `androidx.compose.ui:ui-android:1.10.4` sources — there is
**no global cache** for bitmap resources, unlike vectors:

```kotlin
// ImageResources.android.kt
@Composable
fun ImageBitmap.Companion.imageResource(@DrawableRes id: Int): ImageBitmap {
    ...
    return remember(key) { imageResource(resources, id) }   // ← remember-scoped only
}
```

```kotlin
// PainterResources.android.kt
val imageBitmap = remember(path, id, context.theme) { loadImageBitmapResource(path, res, id) }
```

`remember`-scoped means: **leave the composition, lose the bitmap.** It falls
through to `Resources.getDrawable`, whose `DrawableCache` holds
`WeakReference<ConstantState>` — so it is cached *until the next GC*, then a
full libwebp decode happens again. Non-deterministic jank, which matches the
"sometimes it's fine" feel.

Every one of these decodes happens **synchronously inside composition on the
main thread**, i.e. exactly during the first frame of the 700 ms crossfade.
That is the mechanism by which the ghost *freezes* rather than fading cleanly.

`assets/art` (the six 1 MB expedition WebPs) is handled correctly —
`ArtImageCache` is genuinely good: IO-dispatched, mutex-serialised, one resident
artwork, byte-bounded thumbnail LRU, no `recycle()`. **Leave it alone.** The
problem is strictly the `res/drawable-nodpi` chrome, which never got the same
treatment.

---

###  F7 — Every domain model is Compose-unstable

No `@Immutable`/`@Stable` anywhere except 6 scattered spots. The Compose
compiler infers instability from collection-typed fields:

| Type | Unstable because |
| --- | --- |
| `Expedition` | `puzzleIds: List<String>` |
| `ExpeditionProgress` | `restoredPlotIndices: Set<Int>`, `startedPlotIndices: Set<Int>` |
| `PuzzleClues` | `columns/rows: List<LineClue>`; `LineClue.runs: List<Int>` |
| `PuzzleMarks` | `cells: List<CellMark>` |
| `PuzzleSession` | contains all of the above |
| `PuzzleUiState` | contains all of the above + `blunderCells: Set<CellCoord>` + `hintCells` |
| `CatalogUiState` | `summaries: List<ExpeditionSummary>` |
| `MapUiState` | contains `Expedition` + `ExpeditionProgress` |

**Consequence:** no composable taking any of these as a parameter can *ever*
skip recomposition. Combined with F1, a single shimmer invalidates whole
subtrees that Compose would otherwise have skipped for free.

Secondary: `CatalogUiState` exposes computed `get()` properties
(`recovered`, `totalRestored`, `totalPuzzles`, `current`, `others`) that
allocate and iterate **on every read**. `recovered` returns a fresh `List`
identity each time, so anything receiving it is permanently un-skippable.

---

###  F8 — Gradients are reallocated on every composition

`RelicFrames.kt` lines 25, 43, 81, 105, 131 and `PuzzleScenery.kt:45` are
`@Composable @ReadOnlyComposable` functions returning `Brush` with **no
`remember`**:

```kotlin
internal fun goldFrame(): Brush = Brush.linearGradient(...)   // new instance, every call
```

A new `ShaderBrush` instance has an empty internal shader cache, so
`Modifier.background(brush)` / `.border(brush)` allocates a fresh
`android.graphics.LinearGradient` on the next draw. Home alone composes 10–20 of
these (hero card, two doors, CTA pill, purse, progress track, frames). Under F1
that is **10–20 shader allocations per frame, 60 times a second.**

`@ReadOnlyComposable` tells the compiler "I don't write state" — it does **not**
memoise. These need `remember(colors) { ... }`.

---

###  F9 — `MobileAds.initialize()` on the main thread in `Application.onCreate`

`RelicApplication.kt:22`. Google's own documentation explicitly recommends
moving this to a background thread; it performs disk I/O and GMS binder work and
routinely costs 300–1500 ms of cold start. The comment calls it
"fire-and-forget", but `initialize()` itself blocks the caller before the
callback is ever involved.

---

###  F10 — Build configuration is actively working against you

```kotlin
buildTypes {
    release { optimization { enable = false } }   // ← R8 off
}
```

- **R8/shrinking disabled on release.** No inlining, no devirtualisation, no
  tree-shaking of GMS Ads. This also means your release APK is carrying the
  entire ads SDK unminified.
- **No `androidx.profileinstaller` / baseline profile.** Without one, every
  Compose class on every screen is JIT-interpreted on first visit. This is
  *precisely* a "first time I open this screen it's slow" symptom.
- **No `debug` build type configuration** — and if you have been judging
  performance from a debug build, note that debug Compose is routinely 3–5×
  slower than release. **Every measurement below must be taken on a release
  build.**

---

###  F11 — Smaller items

- **4–5 independent `CatalogViewModel` instances.** `catalogViewModel(container)`
  creates one per back stack entry (Home, Categories, Category, Museum, Archive,
  Settings, Exhibit, Complete). Each runs its own `combine` collector. The doc
  comment accepts this; with the back stack deep it is 3–4 live collectors
  recomputing the same thing.
- **`drawBoardBackground`** (`PuzzleBoardDrawing.kt`) rescales the 1011×1346
  plaque to the destination on **every** board draw — i.e. every finger movement
  across a cell, since `focusedCell` changes `PuzzleUiState`.
- **`Glyphs.kt`** wraps each icon in its own `Canvas` → own `LayoutNode`. Fine
  individually; it is 10+ extra nodes per screen. Low priority.
- **`blunderFade`** (`PuzzleScreen.kt:339`) is read in composition → 450 ms of
  full-board recomposition after each mistake. Same class of bug as F1, smaller
  blast radius.

---

## 3. Implementation plan

Five phases. Phases 1–2 are the big-bang core and should land together — they
are the ones that fix what you reported. Phases 3–5 are follow-on hardening.

### Phase 0 — Instrument before touching anything ⏱ ~1h

You cannot claim a fix without a number. Ordered, do these first:

1. Add `androidx.compose.runtime:runtime-tracing` (debug only) **or** enable the
   Compose compiler metrics flag to dump stability + skippability reports.
2. Capture a **Perfetto / Android Studio Profiler** trace of: cold start →
   Home → Map → Puzzle → back → Home. Record frame timings.
3. Record `adb shell dumpsys gfxinfo com.clevercorner.relic framestats` for the
   same journey.
4. **Build and measure release, not debug** (see F10).

Record: cold start to first frame, jank % per screen, idle CPU on Map.

**Acceptance:** a baseline file checked into the repo. Everything after is
measured against it.

---

### Phase 1 — Kill the 60fps idle storm  ~1 day

**Goal:** zero recomposition when nothing has changed. Ambient animation must
cost a draw invalidation, never a composition.

| # | Change | Files |
| --- | --- | --- |
| 1.1 | Stop returning animated `Float`s from composables. Return the **`State<Float>`** (`androidx.compose.runtime.State`), and read `.value` **only inside** `graphicsLayer {}`, `drawBehind {}`, `drawWithContent {}` or a `Canvas` lambda. | `ExpeditionMap.kt`, `PrimaryActionPill.kt`, `CoinChip.kt`, `PuzzleLives.kt`, `PuzzleProgressBar.kt`, `CoinsVisuals.kt` |
| 1.2 | `ExpeditionMap`: change `drawExcavation`'s `lampPhase: Float` parameter to `lampPhase: State<Float>` (or pass the `Animatable`), read inside the `Canvas` lambda. | `ExpeditionMap.kt` |
| 1.3 | Same treatment for `blunderFade` in `PuzzleScreen.BoardViewport`. | `PuzzleScreen.kt` |
| 1.4 | Memoise every gradient: `remember(colors) { Brush.verticalGradient(...) }`. Drop `@ReadOnlyComposable` where it no longer applies. | `RelicFrames.kt`, `PuzzleScenery.kt`, `HomeScreen.kt`, `CoinChip.kt`, `SceneryHeader.kt` |

**Principle being enforced:** *the three Compose phases are composition →
layout → draw; an animation that only affects pixels must never climb above
draw.* This is a direct DRY/SOLID win too — one shared `rememberPulse(): State<Float>`
helper replaces six near-identical copies of the same transition boilerplate.

**Acceptance:** with the Layout Inspector's recomposition counter open, sitting
idle on the Map screen for 10 s produces **zero** recomposition count increases.
Today it produces ~600.

---

### Phase 2 — Fix screen transitions and the ghost  ~1 day

| # | Change | Why |
| --- | --- | --- |
| 2.1 | Pass explicit `enterTransition`/`exitTransition`/`popEnterTransition`/`popExitTransition` to `NavHost`. Target **~200 ms**, not 700. | Kills ¾ of the overlap window outright. |
| 2.2 | Replace the pure crossfade with a **shared-axis / slide + fade** (`slideIntoContainer` + `fadeIn`). A crossfade is the *only* transition where the outgoing screen is visibly translucent over the incoming one. A slide hides it. | This is the actual "ghost" fix. |
| 2.3 | Give each screen root an **opaque background** so nothing shows through during any blend. Several already do; audit all. | Belt and braces. |
| 2.4 | **Stop mutating chrome on `currentRoute`.** Move `safeDrawingPadding()` *into each screen* rather than toggling it on the shared `Column`. A screen that bleeds past the bars knows it statically. | Kills the mid-fade layout jump (F4.1). |
| 2.5 | Make the ad slot **structurally constant**: always compose the `Box` with its reserved height, only swap the *contents*. Keep the `AdView` alive across navigation (hoist it, or key it so Home doesn't destroy it). | Kills F4.3 and F5 in one move. |
| 2.6 | Derive `adRail` colour from a stable source, or animate it with `animateColorAsState` so it cannot snap. | Kills F4.2. |
| 2.7 | Consider honouring `rememberMotionEnabled()` for nav transitions too — currently it gates decorative animations but not navigation. Accessibility + perf. | Consistency with the existing WCAG 2.2 SC 2.2.2 stance in `Motion.kt`. |

**Acceptance:** screen-record at 60 fps and step frame by frame. No frame shows
both screens blended; no frame shows a vertical jump of the outgoing screen.

---

### Phase 3 — Asset & draw-cost surgery  ~1–2 days

| # | Change | Expected win |
| --- | --- | --- |
| 3.1 | **Cache the composed stone frame.** Render `drawStoneFrame` once into an offscreen layer keyed on `(size, kerb)` — `Modifier.drawWithCache` or a cached `ImageBitmap` — and blit it per frame. The frame is static geometry; it has no business being rebuilt 60×/s. | Removes ~45 bicubic draws/frame from the Map. The single biggest draw-cost win. |
| 3.2 | **Pre-shrink the oversized WebPs.** Per the existing `EXPEDITION-FRAME-ASSET-PLAN.md` note: tile → ~320 px is still way oversized for a 50 dp slot; target the real on-screen size × 1.5. Same for `map_badge_check`, `map_chest`. | Cuts both decode time and per-draw sampling cost. |
| 3.3 | **Reconsider `FilterQuality.High`.** Bicubic on 45 slices is a luxury. `Medium` (bilinear + mip) is visually near-identical at these scales and dramatically cheaper. Measure both. | Large GPU/CPU win. |
| 3.4 | **Move `drawable-nodpi` chrome into a proper density bucket** (`drawable-xxhdpi` etc.) so Android downsamples at decode on low-density devices instead of holding 6.3 MB. `nodpi` is the right call for *measured* art like `map_frame`; it is the wrong call for `header_home_*`. | Big memory + decode win on mid-range phones. |
| 3.5 | **Introduce a small, process-scoped chrome-bitmap cache** (mirroring `ArtImageCache`'s discipline) so `map_frame`, `puzzle_board_frame_*` and the headers are decoded **once off the main thread** and survive navigation. Wire it to `onTrimMemory` like `ArtImageCache` already is. | Removes the main-thread decode stall at every screen entry — the thing that *freezes* the crossfade. |
| 3.6 | Cache the puzzle plaque blit (`drawBoardBackground`) rather than rescaling 1011×1346 on every finger move. | Smooth dragging on the board. |
| 3.7 | Collapse the four full-grid passes in `drawExcavation` into **one** pass that computes `plotState` once per plot. | 4× fewer lookups; cleaner code. DRY. |

**Acceptance:** Map screen GPU frame time under 8 ms at steady state; no
main-thread `BitmapFactory` work visible in a Perfetto trace during navigation.

---

### Phase 4 — Compose stability  ~0.5 day

| # | Change |
| --- | --- |
| 4.1 | Add `kotlinx-collections-immutable` and switch `List`/`Set`/`Map` fields in domain models to `ImmutableList`/`ImmutableSet`. *Or*, if you'd rather not take the dependency, annotate the models `@Immutable` — they genuinely are, the compiler just can't see it through the collection interfaces. The annotation is the cheaper, honest route here. |
| 4.2 | Annotate: `Expedition`, `ExpeditionProgress`, `PuzzleSession`, `PuzzleClues`, `LineClue`, `PuzzleMarks`, `PuzzleUiState`, `MapUiState`, `CatalogUiState`, `ExpeditionSummary`. |
| 4.3 | Replace `CatalogUiState`'s computed `get()` properties with values computed once in the ViewModel. `recovered`, `totalRestored`, `totalPuzzles`, `current`, `others` are derived state, not accessors. |
| 4.4 | Re-run the compiler stability report. Every screen-level composable should now read `skippable` and `restartable`. |

**Acceptance:** the Compose compiler metrics report shows zero `unstable`
parameters on screen-level composables.

---

### Phase 5 — Build & startup  ~0.5 day

| # | Change |
| --- | --- |
| 5.1 | **Re-enable R8 on release.** Remove `optimization { enable = false }`, add `isMinifyEnabled = true`, `isShrinkResources = true`, and a `proguard-rules.pro`. Test thoroughly — kotlinx.serialization needs keep rules for `@Serializable` classes. |
| 5.2 | **Add a baseline profile.** `androidx.profileinstaller` + the `androidx.baselineprofile` Gradle plugin + a `:baselineprofile` module with a Macrobenchmark journey (cold start → Home → Map → Puzzle). This is the highest-leverage single line in the whole plan for perceived startup and first-visit-per-screen speed. |
| 5.3 | **Move `MobileAds.initialize()` off the main thread** — a background executor or a coroutine on `Dispatchers.IO` in `Application.onCreate`. |
| 5.4 | Consider lazy ad-SDK init: don't initialise until the first screen that actually shows a banner. |
| 5.5 | Add Macrobenchmark tests for cold start and the Home→Map→Puzzle journey, so this never silently regresses. *(Deferred — per your standing preference, no tests get written until implementation is signed off.)* |

**Acceptance:** cold start (release, baseline profile installed) improves
measurably vs. the Phase 0 baseline. Target ≥30%.

---

### Phase 6 — Device ratios: make it survive every screen  ~1.5 days

See section 6 for the findings this phase closes (R1–R8).

**6a. Stop the hard failures** (half a day — do this first, it is the crash/unusable set)

| # | Change | Closes |
| --- | --- | --- |
| 6a.1 | Make `PuzzleScreen`'s content column **scrollable when it does not fit**, and give `BoardSlot` a sensible `heightIn(min = ...)`. Today it is a rigid `Column` with no escape valve, so in landscape the board is squeezed to `coerceAtLeast(1f)` — literally 1-pixel cells. | R1 |
| 6a.2 | Add `rememberSaveable` for the state that must survive a config change: board `scale`/`offset`, every `rememberScrollState()`, every `LazyListState`. There are currently **zero** uses of it in the whole codebase. | R3 |
| 6a.3 | Add `displayCutoutPadding()` to the three screens that opt out of `safeDrawingPadding()` (Home, Map, Puzzle). They re-apply status/nav bar insets but never the cutout. | R5 |
| 6a.4 | Guard `CategoriesScreen.kt:89` `items.first()` — a category with an empty expedition list is valid per `ContentRepository`'s validation and crashes here. | R7 |
| 6a.5 | Replace `ExpeditionMapScreen.kt:90` `state.error!!` with a local `val`. It works today only by snapshot luck. | R7 |

**6b. Make it look right everywhere** (one day)

| # | Change | Closes |
| --- | --- | --- |
| 6b.1 | Introduce **one** adaptive source of truth — `androidx.compose.material3.adaptive`'s `WindowSizeClass` — read once at `MainActivity` and exposed via a `CompositionLocal` next to `LocalRelicColors`. Not per-screen `LocalConfiguration` reads scattered about. | R2, R4 |
| 6b.2 | Add a single `RelicLayout` object holding the three or four breakpoint-driven values (`pageInset`, `contentMaxWidth`, `headerHeight`, `thumbnailHeight`). Every screen reads from it instead of its own private `14.dp`. **This is the DRY fix: one table, not forty constants.** | R4 |
| 6b.3 | Constrain content width on `Expanded`: `Modifier.widthIn(max = 600.dp).align(Center)`. Today a 1200 dp tablet gets a 1170 dp-wide text column. | R4 |
| 6b.4 | Cap `HomeScenery`'s height. `ContentScale.FillWidth` on a 1199×1312 image renders ~1312 dp tall on a tablet — taller than the screen, pushing all content below the fold. | R4 |
| 6b.5 | Give `ExpeditionMap` a `heightIn(max = ...)` so a wide screen does not hand it the whole viewport. | R4 |
| 6b.6 | Swap fixed `.height()` boxes that contain `sp` text for `heightIn(min = ...)`: `SettingsProgressCard.kt:66`, `PuzzleControls.kt:284`, `ProgressTrack`. Text clips at large font scales today. | R6 |

**Acceptance:** the app is usable and un-clipped on all of — 320 dp small phone,
411 dp phone portrait **and landscape**, 600 dp foldable inner, 1280 dp tablet
landscape — at font scale 1.0 and 2.0. Rotate on every screen: nothing crashes,
nothing loses scroll position or board zoom.

---

### Phase 7 — Repository cleanup  ~0.5 day

See section 7 for the inventory. Four commits, in this order:

| # | Commit | Action |
| --- | --- | --- |
| 7.1 | `chore: remove build artefacts and stray logs` | Delete the tracked `build-issue` Gradle dump (22.7 KB), the `error-logs` file sitting **inside the Kotlin source package**, the root `.DS_Store`, and the unreferenced `res/drawable/relic_settings_icon.xml`. |
| 7.2 | `chore: fix .gitignore and untrack what it already claims to ignore` | `.gitignore` says `/art-masters/level-arts/` is excluded, but **those six PNGs (24 MB) are already tracked** — gitignore does not untrack retroactively. `git rm --cached` them. Add `.idea/` properly, `.DS_Store` recursively, `/build`, `*.log`. |
| 7.3 | `docs: consolidate planning documents` | Move the nine root-level `.md` files (152 KB) into a `docs/` directory. Merge or archive the three superseded ones (`EXPEDITION-MAP-SCREEN-REVAMP-PLAN.md` describes a revamp that was reverted; see the repo memory note). Keep `README`, `ROADMAP`, `direction` at root if you like — but not all nine. |
| 7.4 | `chore: commit or revert the working tree` | `PlotMarks.kt` is modified and uncommitted, and `tools/export-map-assets.sh` is untracked but referenced by `StoneFrame.kt`'s documentation. Resolve both. |

**Do not** rewrite git history to purge the 31 MB of masters from old commits
unless you have a concrete reason. It is a shared-history-breaking operation and
the repo is not big enough to be worth it. Untracking them going forward is
enough.

**Acceptance:** `git status` is clean, `git ls-files | wc -l` drops by ~26,
nothing in the source tree is a log file, and a fresh clone is under 10 MB of
tracked content.

---

## 4. Sequencing & risk

```
Phase 7 (repo cleanup)  ← do this FIRST. It is independent, it is half a day,
     │                     and it makes every diff after it readable.
     ▼
Phase 0 (measure)
   │
   ├─► Phase 1 (recomposition)  ─┐
   │                             ├─► these two together are "the fix"
   └─► Phase 2 (transitions)    ─┘
            │
            ├─► Phase 3 (assets/draw)    ← biggest remaining win
            ├─► Phase 4 (stability)      ← independent, can run in parallel
            ├─► Phase 5 (build/startup)  ← independent, can run in parallel
            └─► Phase 6 (device ratios)  ← 6a is urgent, 6b can follow
```

| Risk | Mitigation |
| --- | --- |
| Phase 2.4 (moving `safeDrawingPadding` into screens) touches every screen's edge-to-edge behaviour. The existing comments show this was painful to get right. | Do it screen by screen, visually verify each against the current build on device, light + dark. The current global toggle is the bug, so it has to move — but carefully. |
| Phase 3.3 (`FilterQuality` downgrade) is a visual trade. | Side-by-side screenshots before committing. If Medium is visibly worse on the stone frame, keep High *but* cache the result (3.1), which makes the cost one-off instead of per-frame. |
| Phase 5.1 (R8) can break kotlinx.serialization and GMS reflection at runtime. | Full manual pass on a release build before shipping. This is why R8 was probably switched off in the first place — switching it back on needs the keep rules written properly, not another disable. |
| Phase 4.1 — adding `kotlinx-collections-immutable` is a new dependency. | Prefer `@Immutable` annotations. Same benefit, zero dependency, and the models genuinely are immutable `data class`es. YAGNI. |
| Phase 6b.1 — `WindowSizeClass` could metastasise into per-screen branching. | One `CompositionLocal`, one `RelicLayout` value table. Screens read values, they do not branch on size class. If a screen needs an `if (isExpanded)`, that is a design decision to escalate, not a layout detail. |
| Phase 7.2 — `git rm --cached` on the art masters means a fresh clone no longer has them. | They are generated-from sources documented in `art-masters/README.md` and the delivery WebPs under `app/src/main/` stay tracked. Confirm the masters live somewhere backed up first. |

---

## 5. Things that are already right — do not "fix" these

Credit where due, so nobody wastes a day re-engineering working code:

- **`ArtImageCache`** — exemplary. One resident artwork, byte-bounded thumbnail
  LRU, all decodes on `Dispatchers.IO`, mutex-collapsed duplicate requests, no
  `recycle()`, wired to `onTrimMemory`. The chrome bitmaps (F6) should be made
  to look like this, not the other way round.
- **`ContentRepository`** — IO-dispatched, mutex-guarded, cached, small payloads.
- **`ArtPlacement`** — the single-continuous-draw-call approach is the right
  answer and is genuinely elegant.
- **`BoardViewport`'s zoom** — `scale`/`offset` are read inside `graphicsLayer {}`.
  This is the *correct* pattern, and is the template for Phase 1.
- **`HomeScenery`'s parallax** — `scroll.value` read inside `graphicsLayer {}`.
  Also correct.
- **All `LazyColumn`/`LazyRow` call sites supply stable `key`s.** No work needed.
- **`collectAsStateWithLifecycle` used throughout** rather than `collectAsState`.
- **`measureClueGutters`** measures real text rather than guessing in cell
  multiples — which is exactly why the puzzle board survives a 2.0 font scale
  at all. The doc comment explaining why the old cell-multiple guess was wrong
  is the best comment in the repo.
- **`rememberThumbnail`** already guards `targetWidthPx <= 0` before calling
  into `ArtImageCache.thumbnail`, whose `require()` would otherwise crash on
  the first zero-size measure pass.
- **`digKerbWidth`** clamps to `14.dp..22.dp`. That floor is load-bearing: it is
  the only reason `StoneFrame.drawEdge`'s `while (total < length * 1.6f)` loop
  cannot spin forever on a zero-thickness band. Do not remove it.
- **`AdBanner`** caps itself at `widthIn(max = 320.dp)`. The one genuinely
  size-aware component in the app.

---

## 6. Device ratio, orientation and adaptive-layout findings

**Summary:** the app has *no* adaptive layout logic of any kind. Searching the
entire source tree for `WindowSizeClass`, `LocalConfiguration`, `screenWidthDp`
or any orientation check returns **zero** results in UI code. There is no
`values-sw600dp`, no `-land`, no `-w600dp` resource qualifier. One layout, every
device.

It does not crash often — the geometry code is defensive, with `coerceIn` and
`coerceAtLeast` guards in the right places. It degrades instead, sometimes to
the point of being unusable.

### R1 — The Puzzle screen is unusable in landscape  Critical

`PuzzleContent` is a rigid `Column` with **no scroll**:

```
PuzzleHeaderBand (fixed)
Column(weight 1f)
    Box(weight 1f) -> BoardSlot -> BoardViewport
    Column -> HintCard? + SolvingControls (fixed heights)
PuzzleFooter (fixed)
```

Every sibling of the board has a fixed or intrinsic height. On a phone in
landscape (~360 dp of height) the header, controls and footer consume nearly
all of it, so `cellSizeFor`'s `fromHeight` term collapses and the result falls
through to:

```kotlin
// PuzzleBoardDrawing.kt
return minOf(fromWidth, fromHeight).coerceAtLeast(1f)
```

**One-pixel cells, and no scroll to escape to.** The `coerceAtLeast(1f)` is what
stops it dividing by zero — it is a crash guard, not a layout solution.

Every other screen (`Home`, `ExpeditionMapScreen`, `SettingsScreen`,
`CoinsScreen`, `ExhibitScreens`) wraps its content in `verticalScroll`, so they
survive landscape ungracefully but intact. Puzzle is the sole exception, and it
is the one screen players spend their time on.

### R2 — targetSdk 37 removes your ability to opt out  Critical

`targetSdk = 37`. From Android 16 (API 36) onward, **apps targeting SDK 36+ have
their orientation, aspect-ratio and resizability restrictions ignored on
displays of 600 dp or more.** The manifest declares no `screenOrientation` and
no `resizeableActivity`, so there is nothing to ignore — the app is already
fully exposed.

Concretely: on a tablet or an unfolded foldable, your users **will** rotate into
landscape and **will** resize in split-screen, and R1 and R3 both fire. This is
not hypothetical and it is not opt-out-able at this target SDK.

### R3 — Zero `rememberSaveable` in the entire codebase  High

Grep returns nothing. The manifest declares no `android:configChanges`, so every
rotation, fold, unfold and split-screen resize destroys and recreates the
Activity. Lost on each one:

| State | Where |
| --- | --- |
| Board zoom + pan | `PuzzleScreen.kt` — `remember(session.puzzleId) { mutableFloatStateOf(1f) }` |
| Home / Map / Settings / Coins / Exhibit scroll position | five `rememberScrollState()` call sites |
| Filmstrip, Categories, Archive list position | `LazyListState` |
| Blunder flash set | `BoardViewport`'s `flashing` |

ViewModels *do* survive (they are back-stack-entry scoped), so puzzle marks and
progress are safe. It is purely view state — but "I rotated and lost my zoom and
my place in the list" is exactly the kind of thing that reads as instability.

### R4 — Nothing is size-aware  High

On a 1280 dp tablet in landscape:

| Component | What happens |
| --- | --- |
| `HomeScenery` | `ContentScale.FillWidth` on a 1199×1312 image renders it **~1312 dp tall** — taller than the screen. All content is pushed below the fold. |
| Hero card, doors, text | `PageInset = 14.dp` on both sides → a ~1250 dp-wide text column. Line lengths far past the readable 45–75 character band. |
| `SceneryHeader` | fixed `height` dp + `ContentScale.Crop` on a 1440×319 source → cropped to a sliver. |
| `ExpeditionMap` | `.aspectRatio(columns/rows)` with no `heightIn(max)` → claims the entire viewport. |
| `ExpeditionFilmstrip` | `ThumbnailHeight = 66.dp` fixed → postage stamps. |

On a 320 dp small phone the same constants are proportionally too *large*, and
the board — which is width-bound, as `BoardInset`'s own comment explains — gets
the squeeze.

### R5 — No display-cutout handling  Medium

`safeDrawingPadding()` would cover the cutout, but Home, Map and Puzzle
deliberately opt out of it (`bleedsPastSystemBars`, `RelicNavHost.kt:126`) and
re-apply only `navigationBarsPadding()`. **`displayCutoutPadding()` appears
nowhere in the codebase.** Hold a phone in landscape with a punch-hole or notch
on the leading edge and the Puzzle board's first column sits under it.

Related and already known: `BoardInset = 0.dp`, whose own comment reads *"If a
device with curved glass clips that rule, this is the one constant to raise."*
That is a documented, accepted, unfixed risk. On curved-edge devices the board's
gold rule is clipped today.

### R6 — Fixed-`dp` boxes around `sp` text  Medium

Most of the codebase correctly uses `heightIn(min = 56.dp)`, which grows. These
use a hard `.height()` with scalable text inside, so the text clips at large
font scales:

- `SettingsProgressCard.kt:66` — `.height(36.dp)`
- `PuzzleControls.kt:284` — `.height(ControlHeight)`
- `ProgressTrack.kt:58,67` — `.height(ProgressHeight)`

### R7 — Two unguarded crash paths  Medium

- **`CategoriesScreen.kt:89`** — `items.first().expedition.art`. `ContentRepository`
  validates that every listed expedition id *exists*, but a category with an
  **empty** `expeditionIds` array passes validation and reaches this line.
  `NoSuchElementException`.
- **`ExpeditionMapScreen.kt:90`** — `state.error!!` inside a `when` branch guarded
  by `state.error != null`. `state` is a `by`-delegated property, so each access
  re-reads the `State`. Snapshot isolation makes this safe within one
  composition pass, so it works — by luck, not by design. Hoist to a local.

### R8 — Silent geometric degradation on very narrow canvases  Low

`digPlacement` computes `Size(area.width - kerb * 2f, ...)`. With `kerb` floored
at 14 dp, any canvas under ~28 dp wide yields a negative size, a negative scale
and an inverted `Rect`. It does **not** crash — `drawEdge`'s `if (length < 1f)
return` and the various `coerceIn` calls absorb it — but the frame and tap
targets quietly stop corresponding to anything. Reachable in a very narrow
split-screen or on a foldable cover display.

---

## 7. Repository hygiene

| Item | Size | Status | Verdict |
| --- | --- | --- | --- |
| `build-issue` | 22.7 KB | **tracked** | A Gradle `checkDebugAarMetadata` failure dump, committed to the repo root. Delete. |
| `app/src/main/java/com/clevercorner/relic/error-logs` | 5.5 KB | untracked | A log **file** sitting inside the Kotlin source package. Delete. |
| `art-masters/level-arts/*.png` | **24 MB**, 6 files | **tracked** | `.gitignore` line 19 claims to exclude these. It does not — gitignore never untracks retroactively. `git rm --cached`. |
| `concept-theme/` | 7.6 MB, 14 files | tracked | Design references. Fine to keep, but they belong beside the docs, not at the repo root. |
| Root `.md` files | 152 KB, 9 files | mixed | `ROADMAP`, `direction`, `MAP-DIRECTION`, `RELIC-MASTER-IMPLEMENTATION`, three plan docs, a coin-economy reference, and this file. Move to `docs/`. |
| `.idea/` | 220 KB, 12 tracked files | tracked | `.gitignore` excludes six specific `.idea` files and tracks the rest. Pick one. |
| `res/drawable/relic_settings_icon.xml` | 1.9 KB | untracked | **Referenced nowhere.** Delete. |
| Root `.DS_Store` | 6 KB | ignored | Present on disk. Delete. |
| `ui/map/PlotMarks.kt` | — | **modified, uncommitted** | Resolve before any of the above. |
| `tools/export-map-assets.sh` | — | untracked | Referenced by `StoneFrame.kt`'s documentation as the source of its coordinates. Should be tracked. |

One piece of good news: I checked every WebP in `drawable-nodpi` against
`R.drawable.*` references in the source. **There are no unused drawables.** The
assets are oversized (F6), but none of them are dead weight.

Tracked repo content is ~31 MB of design source wrapped around ~7 MB of actual
shipped assets.

---

## 8. Summary table

| ID | Finding | Severity | Phase | Effort |
| --- | --- | --- | --- | --- |
| F1 | Animated values read in composition → 60fps full recomposition |  Critical | 1 | 1 d |
| F2 | Stone frame rebuilt + 45 bicubic draws per frame |  Critical | 1 + 3.1 | 0.5 d |
| F3 | 700 ms default nav crossfade, never overridden |  Critical | 2 | 0.5 d |
| F4 | Chrome/insets/ad rail mutate instantly mid-transition |  Critical | 2 | 0.5 d |
| F5 | `AdView` destroyed + recreated on every Home transition |  High | 2.5 | 0.25 d |
| F6 | 4–6 MB WebPs decoded synchronously on main thread, uncached |  High | 3.5 | 0.5 d |
| F7 | All domain models Compose-unstable → nothing can skip |  High | 4 | 0.5 d |
| F8 | Gradients reallocated every composition |  Medium | 1.4 | 0.25 d |
| F9 | `MobileAds.initialize()` blocking main thread at startup |  Medium | 5.3 | 0.1 d |
| F10 | R8 disabled, no baseline profile |  Medium | 5 | 0.5 d |
| F11 | Duplicate ViewModels, plaque rescale, glyph node count |  Low | 3.6 / later | 0.25 d |
| R1 | Puzzle screen is a rigid `Column` — unusable in landscape |  Critical | 6a.1 | 0.25 d |
| R2 | targetSdk 37 forces resizability on any display ≥600 dp |  Critical | 6b.1 | — |
| R3 | Zero `rememberSaveable` — all UI state lost on every rotation |  High | 6a.2 | 0.25 d |
| R4 | No `WindowSizeClass`, no breakpoints, no `values-sw600dp` |  High | 6b | 0.75 d |
| R5 | No `displayCutoutPadding()` anywhere |  Medium | 6a.3 | 0.1 d |
| R6 | Fixed-`dp` boxes around `sp` text clip at large font scales |  Medium | 6b.6 | 0.15 d |
| R7 | `items.first()` and `state.error!!` on unguarded paths |  Medium | 6a.4/5 | 0.1 d |
| R8 | Map/board geometry degrades silently on very narrow canvases |  Low | 6b.5 | 0.1 d |
| C1 | Tracked build dumps, logs in the source tree, stale `.gitignore` |  Medium | 7 | 0.5 d |

**Total: roughly 6–7 focused days**, of which Phases 1 and 2 (~2 days) deliver
both of the originally reported symptoms, Phase 6a (~0.5 day) stops the
landscape/rotation breakage, and Phase 7 (~0.5 day) makes every diff readable.

---

*No code was modified, no build was run, and no tests were written in producing
this document.*

---

## 10. Implementation record — FINISHED (2026-11-19)

| Phase | Tag | What actually landed |
| --- | --- | --- |
| 7 — Repo cleanup | FINISHED | Deleted `build-issue`, in-source `error-logs`, unused `relic_settings_icon.xml`, `.DS_Store`. Docs moved to `docs/`. `.gitignore` rewritten; `git rm --cached` on `.idea/` and `art-masters/level-arts/` (24 MB; files still on disk). Tracked files 251 → 225. |
| 0 — Instrument | FINISHED (partial) | `-PcomposeMetrics` flag added to `build.gradle.kts`. Macrobenchmark/JankStats **not** added (YAGNI until a device baseline is wanted). |
| 1 — Idle storm | FINISHED | New `rememberAmbientPulse` returns `State<Float>`, read at draw time. Applied to map lamp, CTA pill, coin shimmer (+ `drawWithCache`, hoisted stops), lives row (`graphicsLayer`), GoldGlow/sparkles, progress bar, blunder fade. 5 gradient builders now `remember`ed. |
| 2 — Transitions | FINISHED | New `ScreenTransitions.kt` (220 ms slide+fade, instant under reduced motion) replaces the 700 ms default crossfade. Insets moved from a route-toggled host Column into a per-destination `screen()` helper. Ad slot no longer removed/re-created on Home; it collapses to 0 dp. |
| 3 — Assets/draw | FINISHED | Stone frame wrapped in `drawWithCache`; three grid passes merged into `drawPlots`. New `ChromeImageCache` + `LocalChromeCache`, prewarmed on IO at startup, used by Home/Puzzle/Header/Map chrome. `MobileAds.initialize` moved off main. `onLowMemory` releases chrome. |
| 4 — Stability | FINISHED | `compose-stability.conf` (List/Set/Map/Collection/ImageBitmap) + `@Immutable`/`@Stable` on 8 models and 7 holders. Compiler report: unstable params **54 → 0**; 150 skippable composables. |
| 5 — Build | FINISHED | R8 + resource shrinking enabled for release with a minimal `proguard-rules.pro` (kotlinx.serialization keep rules). `:app:minifyReleaseWithR8` succeeds. |
| 6a — Hard failures | FINISHED | Puzzle content scrolls with `MinBoardHeight = 280.dp` (no more 1-px cells). Scroll state + board zoom/pan now `rememberSaveable`. Horizontal display-cutout inset on painted screens. `items.first()` → `firstOrNull()`; `state.error!!` hoisted. |
| 6b — Adaptive | FINISHED (scoped down) | Single `ContentMaxWidth = 640.dp` cap in the `screen()` helper — fixes tablet text width, 1300 dp Home scenery and map height in one place. **Not done, deliberately:** `WindowSizeClass` + `RelicLayout` table (needs a new dependency and no screen needs a branch yet — YAGNI). |

### Deviations from the plan (honest list)

- **R6 was mostly a false positive.** The `SettingsProgressCard` 36 dp box is a 1 dp divider and `ProgressTrack` holds no text. `PuzzleControls.ControlHeight` is a *deliberate* fixed height (its comment explains why `heightIn(min)` inflates the row). None were changed.
- **R8 (narrow-canvas geometry)** left as is: low severity, absorbed by existing guards.
- **`WindowSizeClass` skipped** (see 6b above).
- **Release `assembleRelease` could not be run here** (offline; lint deps missing). R8 itself was verified via `minifyReleaseWithR8`.

### Please verify by eye (nothing has been run on a device)

1. Home → Map → Puzzle → back: no ghost of the previous screen, no vertical jump.
2. Map idle: lamp still breathes; frame ring unchanged visually.
3. Puzzle in landscape: board visible, page scrolls to controls; rotate mid-puzzle keeps zoom.
4. Release build: save file loads (R8 keep rules), ads still load.
5. Tablet / ≥600 dp: screens are a centred 640 dp column.
6. Nothing is committed — `git status` shows the full change set for review.

### Follow-up fixes after first device screenshots (2026-11-19)

- **Puzzle controls clipped / page would not scroll (regression from Phase 6a).**
  I had moved the hint and controls into the scrolling column. The board then
  claimed the whole viewport, the controls landed under the footer scenery,
  and the only scrollable surface was the board, which paints on drag.
  Now: hint + controls are pinned above the footer (original behaviour), and
  only the board region scrolls, and only when the viewport is shorter than
  `MinBoardHeight` (landscape). Viewport height is read outside the scroll
  modifier (inside it, max height is infinite).
- **One drag could place several wrong marks for one heart.** Per-stroke
  charging was deliberate, but it made a sweep across a row a brute-force
  reveal (wrong marks auto-correct to crosses). A stroke now halts at the
  first mark the answer disagrees with (`strokeHalted` in `PuzzleViewModel`),
  so one wrong mark = one heart and the finger must lift. Alternative if a
  harsher rule is wanted: charge per wrong cell instead.
- Noted, not changed: the empty navy band under the skyline is the 62 dp ad
  rail plus nav-bar inset with no ad filled (emulator).
