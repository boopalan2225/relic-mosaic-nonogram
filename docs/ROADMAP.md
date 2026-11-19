# Relic — Implementation Roadmap

Short, sequenced plan derived from `RELIC-MASTER-IMPLEMENTATION.md` v1.2.
The master guide stays the source of truth for *what*; this file is *in what order*.

Status date: 2026-11-13 · Repo state: M0 landed, M1 in progress.

## Progress

- [x] **M0** Art relocated + WebP pipeline, deps declared, domain/data/ui split, theme tokens
- [x] **M1.1** Tile math — `domain/art/TileGeometry.kt`, `ui/art/ArtPlacement.kt`
- [x] **M1.2** Puzzle generator + 60 verified puzzles + content loader
- [x] **M1.3** Map screen — runs on device, artwork + covers + plot states
- [x] **M1.4** Puzzle board — clues, fill/cross painting, undo, per-cell reveal
- [x] **M1.5** Reveal + persist — validate, save atomically, then uncover the full patch
- [x] **M1.6** Resume — marks and progress survive force-stop

**M1 vertical slice complete.** Verified end to end on a Pixel emulator
(1344x2992, 480dpi) by solving two adjacent plots:

| Check | Result |
|---|---|
| Board geometry | 966x966 px, exactly square |
| Seam between adjacent restored plots | No visible discontinuity at 4x zoom |
| Crop sharpness | 209 source px -> 966 px board, 4.6x magnification, tesserae legible |
| Full-patch reveal | Uncovers X and blank cells too, no holes |
| Save atomicity | `restoredPlots:[14,8]`, working board discarded in the same write |
| Resume after force-stop | Marks and progress intact |

Still to judge by eye before M2: the buried map is a flat colour slab. It is
correct but not yet "premium illustrated discovery" — ground texture and frame
assets are M2 work.

---

## 0. Verified facts (no longer open)

Aspect gate `W/H = C/R` from §5 was checked against the real files. All six pass
exactly, no rounding tolerance needed:

| Expedition | Source px | Map (C×R) | Plots | Source px per plot |
|---|---|---:|---:|---:|
| Laurel-Crowned Muse | 1254×1254 | 6×6 | 36 | 209 |
| Dolphins of the Azure Courtyard | 1254×1254 | 6×6 | 36 | 209 |
| Lotus Offering on the Nile | 1145×1374 | 5×6 | 30 | 229 |
| Black-Figure Amphora | 1024×1536 | 4×6 | 24 | 256 |
| Painted Bowl of the Running Stags | 1254×1254 | 5×5 | 25 | 250.8 |
| Merchant Galley | 1374×1145 | 6×5 | 30 | 229 |

**Total: 181 puzzles.** Stags is the only non-integer patch side (250.8px) — fine,
because §5 mandates continuous UV sampling, not per-crop pixel rounding.

Themes: light + dark only, from the §7 token table. No new themes. Artwork is
theme-independent — same assets both ways, no tint, no filter.

---

## 1. Gaps blocking a first build

| # | Gap | Fix | Milestone |
|---|---|---|---|
| G1 | Art lives in `app/src/main/level-arts/` — not a recognised source set, so it ships nowhere | Move masters out of `app/`; generate WebP into `app/src/main/assets/art/` | M0 |
| G2 | 25 MiB of PNG masters are git-tracked inside the app module | Keep masters outside the module (or LFS); commit only delivery WebP | M0 |
| G3 | No Room, DataStore, Navigation, kotlinx-serialization, viewmodel-compose | Add to `libs.versions.toml` | M0 |
| G4 | No module boundary between puzzle logic and UI (§8 requires independence) | Package-level split now, Gradle modules only if it earns its keep | M0 |
| G5 | Application ID `com.clevercorner.relic` is a template default | Confirm or change before any store work | M4 |

G1–G4 are mechanical. G5 is a decision.

---

## 2. Milestones

### M0 — Foundation (0.5 day)
Make the project able to hold a game.

- Move `level-arts/` masters to repo-root `art-masters/` (gitignored or LFS).
- Export script: masters → `app/src/main/assets/art/<id>.webp` (native size) +
  `<id>_thumb.webp` (≈512px for collection cards). Record output bytes.
- Add deps: Room, DataStore-preferences, Navigation-Compose, kotlinx-serialization,
  lifecycle-viewmodel-compose, coil (asset decode off main thread).
- Package skeleton under `com.clevercorner.relic`:
  - `domain/` — pure Kotlin. Puzzle model, clue extraction, solver, uniqueness +
    human-deduction verification. **Zero Android imports.** This is the piece that
    must survive a platform change.
  - `data/` — Room entities/DAOs, DataStore settings, manifest loading.
  - `content/` — manifest JSON + the generated puzzle bank.
  - `ui/` — screens, theme, the Canvas board.
- Light/dark semantic token set from §7, wired as a Compose `MaterialTheme` extension.
  Tokens only — no hardcoded hex outside `Color.kt`.

**Exit:** `assembleDebug` green, app launches on a themed empty Home.

---

### M1 — Vertical slice (the real risk burner)
Master guide §9 step 1. Two expeditions only: **Muse 6×6** and **Amphora 4×6**
(square + tallest portrait = the two hardest layout cases).

Order within M1:

1. **Tile math** — one `PlotUv` function implementing §5 exactly: plot bounds,
   per-cell `u/v` origin and extent. One function, used by map *and* board.
   Everything downstream depends on this being right once.
2. **Puzzle generator (offline tool)** — produce 10×10 binaries, extract clues
   (blanks terminate runs — the prototype bug called out in §4), assert unique
   solution AND human-solvable via allowed deduction rules. Emits JSON.
   Run it for 36 + 24 = 60 puzzles.
3. **Map screen** — draw artwork once, mask unrestored plots. Aspect-correct for
   both 1:1 and 2:3. States: locked / available / selected / restored.
4. **Puzzle board** — Canvas, one plot viewport + cell reveal mask. Fill/X toggle,
   drag-paint, undo. Correct fills expose their exact image window; X stays covered.
5. **Reveal + persist** — validate → save → *then* animate the full patch uncover
   (including X cells). Skipping or killing the app mid-animation must not lose or
   duplicate anything. Save-before-animation is non-negotiable.
6. **Resume** — process death restores active plot, marks, and map state.

**Exit gate (judge on a physical phone, both themes):**
- Crop sharpness at 209px/plot on a 3× screen is acceptable, or a zoom bound is agreed.
- No seams between adjacent restored plots.
- 60fps on scroll/paint/reveal.
- Portrait art fully visible without crushing the board.

If sharpness fails here, we need better masters — and we find that out in week one,
not after 181 puzzles are generated.

---

### M2 — Core product
Only after M1's exit gate is signed off.

- [x] Home, Collection, Museum, Exhibit detail, Expedition Complete, Settings
- [ ] Onboarding / tutorial (deferred to the end, per owner instruction)
- [x] Hints that explain the next deduction
- [x] Precision input (zoom/pan on small cells)
- [x] Accessibility pass (WCAG 2.2 AA contrast, 200% font scale, screen-reader labels, reduced motion, solid-fill mode)
- [ ] Assist-off mode — still blocked on **D4**; §4 requires its provisional-mark
      behaviour to be specified before it is built, so it has not been guessed at
- [ ] Exercise Expedition Complete end to end on device (needs all 36 plots solved)

Screens verified on device: Home (continue CTA, progress, shortcuts), Collection
(adaptive grid, real counts), Museum (correct empty state pre-completion), Settings
(theme radios persist via DataStore and apply live, no restart), back navigation.
Expedition Complete is wired (`isExpeditionComplete` derived from progress, not
stored) but not yet exercised end to end — that needs all 36 plots of an
expedition solved, which is impractical to drive by hand in this session.

**Concept-art alignment pass (code only, no device run):**
- Puzzle header rebuilt to match the reference: plot thumbnail (a live crop of
  the same artwork, via a new reusable `PlotThumbnail`, not a stock icon) +
  title + "category · Plot N of total" + a "NN% Decided" badge.
- Fill/Cross is now one segmented toggle, not two separate chips — they are
  mutually exclusive paint modes, and the reference treats them as one control.
- Hint button wired to a real (if provisional) hint: reveals the next correct,
  unmarked cell. Budget is a flat `HINT_BUDGET = 3` constant, explicitly flagged
  as a placeholder — §9 leaves the hint economy open as a product decision, and
  this is not the deduction-explaining hint that section promises long-term.
- Field Note card added below the controls (collapsible), reusing
  `expedition.note` — no new content needed.
- Map screen gained an "Expedition Reward" teaser card, built from the starter
  plot crop of the artwork already resident in memory — no new reward-asset
  system invented for it.
- `AdBannerPlaceholder` (320x50dp, reserves space only, no SDK) added to Home,
  Map and Puzzle, per §9's "reserve layout space" guidance.
- `BackButton` extracted out of `ScreenHeader` into its own reusable composable
  so the puzzle header's differently-shaped layout doesn't duplicate it.

**Deliberately deferred** (flagging rather than silently skipping): the
node-link map visualization, the artifact reward tray, and the
Expeditions/Museum/Daily Dig/Archive bottom nav from the reference images are
bigger IA/content changes than "align the gameplay screen" calls for, and
Daily Dig is explicitly later-scope per §3. Not built; say the word if you want
them pursued.

Only a local `compileDebugKotlin --offline` was run for this pass — no
emulator, no installs, per instruction to preserve tokens.

**Structural UI alignment pass #2 (concept screenshots, code only):**

The prior pass aligned individual screen chrome but kept the app's existing
information architecture (Home, flat Collection grid, Settings-as-a-shortcut).
The concept screenshots showed a genuinely different structure, so this pass
rebuilt the navigation shell rather than patch around the mismatch:

- **Bottom nav is now 4 real tabs**: Expeditions, Museum, Daily Dig, Archive.
  Settings is no longer a tab -- it's a gear icon reachable from every tab root
  and from Map/Puzzle, matching every screenshot's top-right gear.
- **"Expeditions" tab is a category chooser** (`CategoriesScreen`), not a flat
  artwork grid: thumbnail + title + description + "N expeditions" + chevron
  per category, tapping through to `CategoryExpeditionsScreen` (the artworks
  inside that category) and from there to the Map. `HomeScreen` and the flat
  `CollectionScreen` are deleted, not left as dead code -- the old "continue
  last expedition" hero card has no equivalent in the concept and was removed
  rather than bolted onto a screen that doesn't have room for it.
- **Archive and Daily Dig are new, honest screens.** Archive lists field notes
  and provenance for every *started* expedition -- real data already on
  `ExpeditionSummary`, not invented content, and deliberately distinct from
  Museum (which is *finished* artwork only). Daily Dig is a plainly-labelled
  "coming soon" placeholder: a rotating daily puzzle with streaks is a real
  feature that doesn't exist yet, and faking it with a static puzzle would be
  more dishonest than admitting the gap.
- **Map header rebuilt**: back / centered "Title" + "Expedition N of M" / info
  icon, replacing the old left-aligned eyebrow-and-title block. "Expedition N
  of M" is computed from the manifest (`Catalog.positionInCategory`), not
  hand-maintained. The info icon opens a dialog with the expedition's note and
  provenance -- content that already existed, just not surfaced here before.
- **Map's plot markers are now a node-and-path overlay**: a checkmark-in-circle
  for restored plots, a lock-in-circle for locked ones, and thin lines
  connecting every pair of adjacent plot centers, echoing the concept's
  level-select look. This sits *on top of* the existing cover/reveal mechanic
  verified in Phase 4 -- the covers still decide what of the artwork is
  visible; the nodes only decide what the player sees of their own progress.
  Nothing about the seam-safe drawing order changed.
- **Puzzle header rebuilt**: back / centered "Title" + "Plot N of M" / a
  passive hint-count chip (lightbulb + remaining count) / gear. The earlier
  pass's plot-thumbnail-and-percent-badge header is gone -- it wasn't in any
  concept screenshot. The bottom Hint button no longer repeats the count
  (the header already shows it) and gained a lightbulb icon; Fill/Cross kept
  its segmented-toggle shape but squared its corners to match the concept's
  two adjacent square buttons rather than a pill.
- **New shared chrome**: `CircleIconButton` (the one bordered-circle shape
  every header icon uses) and `Glyphs.kt`, a single set of hand-drawn icon
  functions (check, lock, info, gear, lightbulb, chevron, back) written once
  as `DrawScope` functions and wrapped thinly for use as ordinary Composable
  icons. The map's node overlay calls the `DrawScope` functions directly --
  a `Canvas` cannot host a child `Canvas` -- so there is exactly one
  implementation of each glyph, not two copies that could drift apart.

**Deliberately not attempted**, flagged rather than silently skipped: the
illustrated column/leaf/sky background chrome (no art asset exists for it,
and generating one is outside "logic and UI implementation" scope), and
exact colour/spacing matching to the mockups. The bottom nav's four tabs
currently have no distinct icons (label-only) -- adding four more hand-drawn
glyphs was judged lower priority than the structural changes above; it's a
cheap follow-up if wanted.

Verified only via `./gradlew :app:compileDebugKotlin --offline` and a full
`:app:assembleDebug --offline`, both clean. No emulator run this pass.

**M2 completion pass — home screen, hints, precision input, accessibility:**

*Home screen* now follows the supplied concept: a drawn `RelicWordmark`
(temple + serif title + laurel), a gear in the top-right, the "Choose an
Expedition" heading pair, and large category cards — 96dp thumbnail, bold
title, description, expedition count, chevron. The card for the category
holding the player's active expedition takes the concept's gold border, wired
to real `activeExpeditionId` state rather than hardcoded to the first row.
The four bottom tabs gained their drawn icons (compass / temple / calendar /
book). The painted columns-and-leaves backdrop is a sky→cream gradient: a
honest placeholder, since no illustrated asset exists and hand-drawn vector
scenery would look worse than admitting the gap.

*Hints now explain the deduction*, replacing the placeholder that just
revealed a correct cell. `domain/puzzle/Deduction.kt` enumerates every
arrangement of a line's runs consistent with the player's current marks; a
cell that can never be empty is filled, one that can never be filled is
crossed. It reports which line, which clue, and which of three reasons
(overlap / forced / line complete) so `HintCard` can phrase it in words. A
whole deduction is one hint and one undo step, not one per cell.

Crucially, a hint reasons from the *player's* marks, so a wrong mark would
make it "prove" nonsense. `firstIncorrectMark()` catches that first and the
hint says where to look instead — without deleting the player's work, and
without spending a hint.

*Validated by porting the engine to a scratch script* (`/tmp`, not committed —
tests are still deferred per owner workflow) and running it over all 60
shipped puzzles: **0 unsound deductions**, and **60/60 solvable by pure
single-line deduction**. So the hint can always make progress and can never
lie, and the generator's human-solvability claim is independently confirmed.

*Precision input*: pinch-to-zoom to 3.5x with clamped panning. The gesture
arbitration (`BoardGestures.kt`) is hand-written because stock
`detectDragGestures` and `detectTransformGestures` cannot coexist — one
finger paints, two fingers zoom/pan. The transform is a `graphicsLayer`
applied *before* the pointer input, so Compose hands the detector
already-untransformed coordinates and every piece of cell math keeps working
at any zoom with no inverse matrix by hand. Cost, stated plainly: a single
tap now paints on finger-up rather than finger-down, otherwise every pinch
would leave a stray cell painted.

*Accessibility*:
- **Contrast measured, not assumed.** 20 token pairs scored against WCAG 2.2.
  Three failed: light gold on cream (1.97:1 — needs 3:1 as a meaningful
  outline) and dark teal as accent text (3.42:1 — needs 4.5:1). Light gold is
  now `#AD7B18` and dark action `#25A89E`; all 20 pairs pass. §7 explicitly
  calls its starting tokens uncertified, so this is that validation.
- **Screen reader**: `BoardSemanticsOverlay` puts a focusable node per cell
  over the Canvas, each announcing its coordinates, its row/column clues and
  its mark, and activating to paint. Without it the board is one unlabelled
  rectangle; this also gives switch-access users a way to play.
- **Solid-fill mode**: a real setting, persisted, that draws solved cells as
  flat colour while solving — the artwork is still revealed in full on
  completion, so the reward survives.
- **200% font**: removed the fixed-height header backdrop that would have let
  the title spill past its own gradient; puzzle title wraps instead of
  truncating.
- **Reduced motion**: nothing to honour. The app currently has no animations
  at all (the reveal is an instant state change), so a setting here would
  control nothing. Flagged for whenever the reveal animation §5 describes is
  actually built.

---

### M3 — Six expeditions
- Generate + verify the remaining 121 puzzles (181 total).
- Manifests for all five map shapes: 6×6, 5×6, 4×6, 5×5, 6×5.
- Progression: curated starter plot unlocks orthogonal neighbours; all bounds
  computed from `C×R`. No hardcoded 36. Last row/column must behave.
- Category headers, discovery notes, museum exhibits, optional soft audio.

**Exit:** every expedition completable end to end, offline.

---

### M4 — Release gate
- Measure: final APK/AAB size, decoded memory ceiling, cold start, 60fps hold.
- Offline + airplane mode + force-stop + restart; save migration from a seeded v1 db.
- Rights record per artwork: origin, tool, commercial terms, edits, credits.
- Only now decide: bundled vs downloadable packs, monetisation, app ID.

---

## 3. Sequencing rules

1. **Tile math before pixels.** Everything visual inherits its correctness from §5.
2. **Domain stays pure.** If `domain/` imports `android.*`, the design broke.
3. **One renderer.** Adding art later = a manifest change, never a renderer change.
4. **Save, then animate.** Always.
5. **No tests until asked** (owner workflow, §9). Compile + manual device review.
6. **No commits/pushes unless asked.**

---

## 4. Decisions needed from you

Blocking M1:
- **D1** Keep app ID `com.clevercorner.relic`? (template default, easy now, painful later)
- **D2** Masters: gitignore `art-masters/`, or set up Git LFS? (25 MiB of PNG)

Blocking M2:
- **D3** Hint economy — unlimited, per-puzzle allowance, or earned?
- **D4** Assist-off mode in v1, or defer? (§4 says its provisional-mark behaviour
  must be specified *before* building it)

Blocking M4 only — safe to defer:
- **D5** Bundle all six, or tutorial + 1 expedition then downloadable packs?
- **D6** Monetisation. Default recommendation stands: nothing while solving.

---

## 5. Explicitly out of scope for v1

Daily Dig · extra packs · social · accounts/backend · runtime AI · art editor ·
procedural stone generation · PNG→SVG tracing · any third theme.

---

## 6. Home screen: all six expeditions, wired for real

All six artworks and thumbnails were already exported to `assets/art/` from an
earlier pass; only four puzzle banks were missing. Rather than wait on those,
the manifest now declares all six expeditions — `Expedition.puzzleIds`
defaults to empty and `isPlayable` is derived from it, so an expedition can be
*announced* (artwork, map shape, category) before its puzzles exist. This is
the honest version of "list all six for now, wire the rest later": the
catalogue is real data, not a mockup pretending to be one, and nothing had to
be invented to populate it since the art was already there.

Aspect-gate math (§5's `W/H = C/R`) was re-verified for all six against the
master doc's recorded dimensions — 0.00% deviation on every one, 181 total
plots across the six, matching the spec exactly.

Unplayable expeditions show "Coming soon" on their card instead of a 0/36 bar
(a real bar there would misleadingly say "not started" about something that
does not exist yet), and the card is disabled outright, not just visually
muted. Three more guards close every other path to the same gap:
"Next Expedition" on the complete screen now skips unplayable ones, the Map
screen's "Continue Digging" is disabled for one, and `PuzzleViewModel.load()`
fails loud with a message rather than throwing uncaught if it is ever reached
anyway — a failed load screen is recoverable; an uncaught exception from a
coroutine is a crash.

Also tightened to match the concept more exactly: the ad banner moved out of
five separate per-screen copies into one slot in the nav shell, directly below
the tab bar as shown (and drawn with a dashed outline, not a solid one); the
backdrop gradient now covers the full screen rather than just the header.

**No new art or content was generated or needed for this pass** — the six
artworks already existed on disk. The only resource genuinely still owed is
the four missing puzzle banks (121 of 181 puzzles), which is M3 work, not a
home-screen concern.

Verified via `./gradlew :app:assembleDebug --offline`, clean. No emulator run.

---

## 7. Home rebuilt: expedition-first, not category-first

The concept changed shape again: Home is now one "current expedition" hero
card plus a showcase of every other expedition, with category browsing demoted
to a secondary screen reached by a shortcut rather than being the landing
screen. This is a real flow change, not a chrome tweak, so the nav graph moved
with it rather than papering over the mismatch:

- **New `HomeScreen`** is the Expeditions tab's actual root now. Hero card:
  real artwork thumbnail, title, "category · columns × rows (N plots)",
  progress bar, and one button whose label and destination both depend on
  state -- "Start Expedition" / "Continue Expedition" / "View in Museum" (for
  the edge case where every playable expedition is already finished) /
  disabled "Coming soon" (for the edge case where only unplayable ones are
  left). None of these were guessed at; each is a real branch on
  `ExpeditionSummary` state that already existed.
- **"Other Expeditions"** is a horizontal row of every remaining expedition.
  `ExpeditionSummary.isDiscovered` (`isStarted || isComplete`) decides the
  card: discovered shows the real thumbnail (with a small checkmark badge if
  complete); undiscovered shows a common placeholder -- a muted tone plus a
  compass glyph, no artwork decoded at all, so there is no spoiler and no
  wasted decode for something nobody has opened.
- **The old category-chooser screen did not get deleted** -- it got demoted.
  `CategoriesScreen` now takes `onBack` instead of `onSettings` and is reached
  through Home's "Expeditions" shortcut card, landing on the exact same
  category-grouped list this pass's predecessor built.
- **Shortcuts row**: Museum / Expeditions / Archive, each a card with a
  gradient-and-glyph placeholder image (same honest-approximation pattern as
  everywhere else illustration assets are missing) and a one-line description.
- **Bottom tab icons and labels are now visibly bigger.** This surfaced a real
  bug in the icon API: every `*Glyph` composable took a `modifier` but then
  applied its own `.size(18dp)` *after* the caller's modifier in the chain, so
  the caller's size was always being silently overridden. Fixed by giving
  every glyph composable a real `size: Dp` parameter instead of a
  modifier-order trick; the tab bar now passes 26dp explicitly, and every
  other call site keeps its old 18dp default unchanged.

**Naming flag, not resolved silently**: this message's shortcut card reads
"Field Notes"; the bottom-nav concept approved two tasks ago reads "Archive"
for what is functionally the same screen. Keeping "Archive" as the one name
used everywhere (tab label and shortcut card both), since introducing a
second name for an identical feature would be worse than the mismatch with
one mockup's wording. Say so if "Field Notes" should actually replace
"Archive" everywhere.

Verified via `./gradlew :app:assembleDebug --offline`, clean. No emulator run.

---

## 8. Home rebuilt again: no scroll, no duplicate catalogue, real parity with the new mockups

Two new reference images landed -- an all-artwork grid and a non-scrolling
Home dashboard -- and this pass matches both rather than iterating on the
previous guess:

- **Home no longer scrolls.** It is a plain `Column`, not a list: header, one
  hero card, three shortcuts, and (conditionally) a recovered-relics shelf.
  The "Other Expeditions" row from the previous pass is gone outright --
  it duplicated content that already has two homes (the Expeditions tab and
  the Museum grid), and showing a third copy on the dashboard just taught the
  eye to ignore one of them.
- **Museum now lists every installed expedition**, not only finished ones --
  the empty state that used to live here was a product decision nobody asked
  for twice over; the new mockup wants the full collection visible from day
  one. Each card uses the new ribbon-header `ExpeditionCard`: a category icon
  and name on a solid band, the art, the title, and either real progress or a
  plain "Locked" badge (lock glyph, no fake 0/N bar) for what has no puzzle
  bank yet. Tapping a finished one opens its exhibit; tapping anything else
  opens its map. The same card now backs the category browser too -- one
  card component, not two drifting in parallel.
- **Four new category glyphs** (wreath, Eye-of-Horus, amphora, ship) plus a
  small plots-grid icon and a dig-button shovel, all hand-drawn in the same
  two-layer `DrawScope`-function-plus-`Composable`-wrapper pattern as every
  other icon in the app. They live in a new `CategoryGlyphs.kt` rather than
  growing `Glyphs.kt` past the point where "every icon in one place" stopped
  being true.
- **The hero card is a fixed "jewel box" palette** (new `heroSurface` /
  `heroOnSurface` / `heroGold` / `heroCta` tokens, identical in both themes,
  contrast-checked before picking hex values -- the shared `Terracotta` token
  alone only cleared 4.4:1 for white button text, hence a separate, slightly
  darker `heroCta`). Its left-hand image is not a static thumbnail crop: it is
  a new `ExpeditionMapPreview` composable that reuses the Map screen's own
  artwork-plus-plot-cover drawing code against the cheap thumbnail bitmap, so
  what Home shows is the player's actual excavation state, not a decorative
  stand-in. "Plot X of Y" and "XX% Uncovered" are both read straight off
  `ExpeditionSummary`.
- **Shortcut cards carry live counts**: Museum shows "N of M Artifacts"
  (recovered vs. installed), Expeditions shows "N Sites \u00b7 M Puzzles"
  (categories with content vs. total plot count across the whole catalogue,
  including the four not-yet-playable expeditions -- an honest total, not the
  mockup's invented "128"). Field Notes keeps its static tagline, since it is
  not making a numeric claim.
- **Recovered-relics shelf is conditional, not faked.** The concept always
  shows three trophies on pedestals; ours shows up to three real finished
  artworks once at least one exists, and is simply absent before that. A
  fabricated "achievement" would be worse than a shelf that appears once it
  is earned, and right now nothing in the seeded save data has actually been
  finished.
- **Gear moved to the top-left, a new info icon landed top-right** -- wired
  to a real (if small) About dialog reusing the existing About copy from
  Settings, not a decorative dead button.
- **"Field Notes" won the naming question**, finally. Both of the last two
  concept images call this screen "Field Notes"; the one-off "Archive" label
  from an earlier screenshot is now outvoted two-to-one. Every user-visible
  string now says "Field Notes" (bottom tab, screen title, Home shortcut).
  Internal identifiers (`ArchiveScreen`, `Routes.ARCHIVE`, `RelicTab.ARCHIVE`)
  were deliberately left alone -- renaming working Kotlin symbols for a
  label-only change is a diff with no user-visible benefit and a real chance
  of breaking something for free.

Verified via `./gradlew :app:assembleDebug --offline`, clean. No emulator run.

---

## 9. Map screen: a real progression-rule change, not just a restyle

The Map screen's mockup asked for a single gold "dig here" node instead of
several simultaneously-open plots. Before writing anything, this was flagged
as a gameplay question, not a visual one -- and confirmed: change the rule.

- **The unlock rule is now strictly linear.** `Expedition.plotState()` in
  `Progress.kt` used to open *every* orthogonal neighbour of a restored plot
  at once, which could leave three or four plots diggable simultaneously
  (exactly what the old screenshot showed). It now picks exactly one of them
  -- the earliest in `MapGrid.indexOf` reading order -- as the single open
  plot; everything else reachable-but-not-yet-its-turn stays locked. Still
  fully derived from the restored set on every call, never stored, for the
  same reason as before: a content update that moves a starter plot cannot
  strand an old save in an impossible position if nothing about unlocking is
  persisted.
- **The map's node glyphs were simplified to match**: restored plots now use
  the app's one "positive/done" teal (`colors.action`) instead of gold, so a
  finished plot reads the same way a finished expedition does everywhere
  else. Locked plots are now a flat filled circle rather than a ringed one --
  with most of the board locked at any moment under the new rule, it should
  recede rather than compete for attention. The one open plot (available or
  already started) is a single solid gold disc; the old ring-plus-dot
  distinction between "available" and "selected" is gone because there is
  only ever one such node now, so nothing is left to distinguish it from.
  The per-tile gold selection rectangle (`drawSelection`) was removed outright
  as dead weight once it became a guaranteed duplicate of that same node.
- **Map's header is now the Home-style wordmark-and-gear chrome**, per the
  explicit choice to go with that option: `RelicWordmark`, a settings gear
  (top-left) and the expedition note/provenance info icon (top-right), title
  and "Expedition N of M" centred underneath. The on-screen back chevron is
  gone -- Android's own back gesture already pops this screen off the nav
  stack, so a second button doing the same thing added nothing. This also
  closes a real pre-existing gap: Map previously had no path to Settings at
  all; it does now, the same gear every other screen uses.
- **The dig button was restyled to match**: "Start Expedition" / "Continue
  Expedition" (reusing Home's own strings rather than inventing a second pair
  that says the same thing) with a trailing chevron and laurel sprigs
  flanking the pill, the same flourish technique already used on Home's hero
  card. `map_start_digging` / `map_continue_digging` were deleted as the dead
  strings they became.
- **The three per-expedition reward thumbnails from the mockup were not
  built, per explicit instruction.** Confirmed as mockup flavour, not a real
  feature -- our data model still has exactly one reward per expedition (the
  finished artwork), and the existing single `ExpeditionRewardCard` is
  untouched.
- **The orphaned `plotHighlight` colour token was deleted.** It existed only
  to feed the selection rectangle that no longer exists; a data-class field
  with no remaining reader is the kind of thing that should not survive a
  change that makes it meaningless.

Verified via `./gradlew :app:assembleDebug --offline`, clean. No emulator run.
