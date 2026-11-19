# Relic — Master Implementation Guide

Version 1.2 · Updated 2026-11-13 · Current implementation direction

> A beautiful ancient world hiding underneath a puzzle.

This is the source of truth for implementation. Older concept docs and HTML are
references, not competing specifications. Recommended defaults and open decisions
are identified below. Previous detail: `docs/archive/RELIC-MASTER-IMPLEMENTATION-v1.1.md`.

## 1. The app

Relic is an offline-first nonogram game. Players solve small logic puzzles to
restore patches of a beautiful artwork, then collect the completed work in a museum.

- One artwork = one expedition; one map plot = one independently solvable puzzle.
- Start with the six available artworks. Add more after measuring app size and quality.
- Four categories: Roman Mosaics, Egyptian Murals, Ancient Vessels, Ships & Harbors.
- Premium illustrated discovery; calm gameplay; no timers, lives or forced restart.
- Artwork quality is non-negotiable. Do not replace it with crude procedural art.
- Brand: Relic. Suggested store name: Relic: Mosaic Nonograms; application ID pending.

## 2. Actual artwork collection

Source directory: `/Users/b0s0mps/Desktop/Screenshots/level-arts/`.
Keep originals untouched; generate delivery assets into a separate output directory.
All six files exist. Dimensions below were inspected without loading the collection.

Map dimensions always mean **columns × rows**. These recommended grids preserve
actual source composition and keep each artwork patch square.

| Expedition / category | Actual source filename | Source pixels | Map | Puzzles |
|---|---|---|---|---:|
| Laurel-Crowned Muse / Roman | `Classical Laurel-Wreathed Mosaic Portrait.png` | 1254×1254 | 6×6 | 36 |
| Dolphins of the Azure Courtyard / Roman | `Roman Mosaic Dolphins Medallion.png` | 1254×1254 | 6×6 | 36 |
| Lotus Offering on the Nile / Egyptian | `Ancient Egyptian Queen Mosaic with Lotus.png` | 1145×1374 | 5×6 | 30 |
| Black-Figure Amphora of the Olive Harvest / Vessels | `Olive Harvest Amphora Mosaic.png` | 1024×1536 | 4×6 | 24 |
| Painted Bowl of the Running Stags / Vessels | `Roman Mosaic Bowl with Leaping Deer.png` | 1254×1254 | 5×5 | 25 |
| Merchant Galley at the Marble Harbor / Ships | `Ancient Merchant Galley Mosaic.png` | 1374×1145 | 6×5 | 30 |

**Default content plan: six artworks → 181 puzzles.** This updates the earlier
163-puzzle proposal to match supplied files: dolphins are square; galley is 6:5.
Map grids are configurable metadata, not a permanent limit or a category rule.
Any alternate crop/grid requires visual approval; never silently crop or distort art.

The supplied collection mockup is the visual target for card quality and hierarchy.
Its baked-in labels/counts are illustrative. Implement native labels and real progress;
never ship that entire screenshot as the collection UI.

## 3. Flow and screens

```text
First launch → short playable tutorial → first expedition
Home → Continue → Map → Available Plot → Puzzle → Full Patch Restored → Map
All plots restored → Expedition Complete → Museum → Next Expedition
Home → Collection / Museum / Field Notes / Settings
```

| Screen | Essential components |
|---|---|
| Home | Illustrated brand header, current expedition preview + progress, one Continue CTA, Museum/Collection/Notes shortcuts, recent discovery |
| Collection | Six artwork cards initially; category, artwork thumbnail, title, actual restored/total count, available/locked state |
| Expedition map | Category header, title, aspect-correct artwork, plot overlays, selected/available/locked/restored states, Continue Digging |
| Puzzle | Title/position, monochrome clues, 10×10 board, fill/X toggle, undo, hint, optional compact field note |
| Plot restored | Brief skippable full-patch reveal, updated count, next plot/map action |
| Expedition complete | Unobscured full artwork, completion count, museum/next expedition actions |
| Museum / notes | Recovered collection, full-art inspection, discovery text, credits |
| Settings | System/Light/Dark, audio/haptics, accessibility, assist options, privacy/support |

On phones use a responsive list/grid; the reference's three-column desktop layout
must not force tiny cards. Portrait and wide artworks remain fully visible on map
and reward screens. Thumbnail cards may letterbox; editorial crops are optional.

Baseline progression: a curated starter plot unlocks orthogonally adjacent plots.
Collection-level locks are configurable; exact unlock rules remain open.
No return to Home is required between puzzles. Back/resume restores the active state.
Optional artifact ceremonies are milestone rewards, not one new illustration per plot.
Daily Dig and extra packs are later scope unless explicitly requested.

## 4. Puzzle logic is separate from the image

- Baseline: each plot uses a 10×10 binary solution; marks are unknown, filled or X.
- Numbers describe filled runs with at least one empty cell between runs.
- Artwork colours are visual reward, not colour clues or difficulty settings.
- No 120×120 logical art grid, runtime stone generation or traced SVG is required.
- Puzzle silhouette need not match the patch; teach this clearly in onboarding.
- Adjacent artwork patches do NOT automatically provide shared logical edge answers.
- Every puzzle must have exactly one solution AND pass allowed human-style deductions.
  Verify these separately; line-solver failure does not prove ambiguity.
- Hints should explain a next deduction. No life loss; allow erase and undo.
- Review prototype solver before reuse: blanks must terminate runs in clue extraction.

Recommended first implementation: mistake assistance on, with incorrect fills not
revealing artwork. Assist-off mode must use provisional marks without accidental
answer confirmation; specify its behaviour before adding it.
Hint allowance/economy and mistake-assist settings remain product decisions.

## 5. Tile splitting and reveal — implementation contract

**Split coordinates, not paintings.** Reuse one artwork per expedition; do not ship
36 separate full images or instantiate every decorative stone as a game object.

For map columns `C`, rows `R`, source size `W×H`, and zero-based plot `(c,r)`:
- Require `W/H = C/R`, allowing documented rounding tolerance only.
- Total plots = `C×R`; square source patch side = `W/C = H/R`.
- Plot UV bounds: `(c/C, r/R)` to `((c+1)/C, (r+1)/R)`.
- For local puzzle cell `(i,j)` on an `N×N` board (`N=10`), cell origin is
  `u=(c+i/N)/C`, `v=(r+j/N)/R`; cell extent is `1/(C×N)` by `1/(R×N)`.
- Use continuous source coordinates and consistent sampling to avoid seams.
  Fractional source pixels are valid; do not round each crop independently.

Reveal states:
1. **Map before solving:** covered plot; available/locked status rendered as UI.
2. **Puzzle in progress:** unknown cells stay calm; correct filled cells expose
   their exact image windows; X cells stay covered and readable.
3. **Puzzle complete:** validate the solution, save completion, then uncover the
   ENTIRE patch, including X/empty solution cells. No permanent holes in the artwork.
4. **Return to map:** restored patch joins neighbours at exact original alignment.
5. **Expedition complete:** all plots uncovered; same artwork becomes a museum exhibit.

Map rendering: draw the image once and mask/cover unrestored plots. Puzzle rendering:
use one plot viewport with a cell reveal mask. Completion removes that plot's cover.
Grid lines and locks are overlays, not baked into imagery. Save before animation;
skipping animation or closing the app must not lose progress or duplicate rewards.

## 6. Art delivery, image size and performance

- Originals currently total approximately 24 MiB; these are masters, not the app budget.
- Export WebP candidates and small collection thumbnails; compare on a physical phone.
- Measured portrait example: 4,409,557-byte PNG → 692,598-byte native-size WebP;
  1024px WebP → 434,176 bytes. This is evidence for one image, not all six.
- Measure final six-image exports before deciding bundle size; keep quality over an
  arbitrary tiny target. Add later collections through optional downloadable packs.
- Ship at least a tutorial and complete playable expedition offline. Whether all six
  are bundled is open until package size is measured.
- No runtime AI, procedural re-creation or PNG-to-SVG tracing for detailed artwork.

**Sharpness gate:** current sources supply about 209–256px per plot. A 320dp board
on a 3× device can display 960 physical pixels across, so enlarged crops can soften.
Inspect real gameplay crops, not just a beautiful full-image map. If insufficient,
obtain genuinely higher-detail masters or accept a bounded zoom; upscaling invents no detail.

- Decode off the main thread. Use thumbnails in lists and a bounded active-art cache.
- Never keep every expedition fully decoded. Dispose of unused large resources.
- RGBA decoded memory: 1024² ≈4 MiB; 2048² ≈16 MiB; 3072² ≈36 MiB before copies.
- If high-resolution sources become necessary, deliver/load crop tiles on demand;
  this is an optimisation, not a requirement to duplicate every patch today.
- Reuse baked lighting/stone texture; animate only lightweight masks and UI.
- Target stable 60fps input/scroll/reveal on an agreed mid-range physical device.

## 7. Themes, readability and supporting resources

Light: cream paper, dark brown text, teal actions, terracotta and restrained gold.
Dark: midnight navy, deep teal, warm cream text and gold accents; quieter scenery.
Follow system by default, with manual overrides. Use semantic tokens everywhere.
**Artwork keeps its true colours in both themes**; no global invert/dim filter.

| Token | Light starting point | Dark starting point |
|---|---|---|
| Background | `#FBF3E4` | `#101B33` |
| Surface | `#FFFDF8` | `#17253F` |
| Main text | `#3B2A16` | `#F4E8CF` |
| Secondary text | `#6E5A3C` | `#9FB2CC` |
| Primary action | `#0E7C7B` | `#17857E` |
| Decorative gold | `#E0A62E` | `#EFC263` |
| Unknown cell | `#FFFCF4` | `#0C1529` |

Starting tokens are not accessibility certification. Validate WCAG 2.2 AA contrast,
48dp controls, 200% font scaling, screen-reader cell/clue labels and reduced motion.
Small grid cells need zoom/precision input with visible clues. Offer solid-fill mode
if colourful image windows interfere with deduction. Never rely on colour alone.

Additional resources: reusable category headers, day/night scenery, paper/frame assets,
one vector icon family, licensed serif/sans fonts, brief discovery notes and optional
soft audio. Keep readable text/buttons/progress native, not inside illustration files.
Each category preserves its material identity; do not recolour one artwork into four categories.

## 8. Data, persistence and architecture

Recommended Android baseline, pending stack confirmation: Kotlin + Compose, custom
Canvas board, Room saves, DataStore settings and background image/download work.
Keep puzzle domain logic independent of UI and future platform choice.

Minimum content manifest:
- Category id, title and ordered expedition ids.
- Expedition id/version, title, category, asset/thumbnail, dimensions, `mapColumns`,
  `mapRows`, starter plot, plot-to-puzzle mapping, note and provenance record.
- Puzzle id/version, dimensions, binary solution, clues, difficulty and hint data.
- Asset path/version, byte size and checksum.

Minimum save data: puzzle marks, hints, completion, selected plot, restored plot ids,
exhibit/reward state and settings. All totals, neighbour bounds and unlocks use `C×R`.
Use stable ids/coordinates; never assume a 36-item list or replace an active solution
under the same version. Persist completion/rewards atomically and migrate saves safely.
Downloaded packs install atomically after integrity/schema checks; preserve progress
when deleting downloaded assets. Installed puzzles and notes work offline.

## 9. Scope, rights and implementation order

Monetisation remains open. Recommended default: no ads while solving; no interstitial
blocking a saved reveal. Browsing banners, if approved, reserve layout space. Optional
rewarded hints grant exactly once after verified completion, with honest failure handling.
No mandatory account/backend. Do not build social, runtime AI or an art editor for v1.

Record artwork origin, tool/creator, applicable commercial terms, edits and credits.
AI-generated does not automatically mean legally cleared or historically authentic.
Present these as modern ancient-inspired illustrations; review historical claims.

Build in this order:
1. **Vertical slice:** Muse 6×6 and Amphora 4×6; Home → Map → Puzzle → full-patch
   reveal → saved/resumed map. Prove both themes, aspect handling and crop sharpness.
2. **Core product:** complete editing, hints, precision input, onboarding, museum,
   notes and settings. Approve the readable puzzle experience before adding content.
3. **Six expeditions:** import manifests/exports and 181 verified puzzles; support all
   five shapes (6×6, 5×6, 4×6, 5×5, 6×5), including last-row/column progression.
4. **Release gate:** measure image quality, package size, memory, offline/restart and
   save integrity on device. Only then decide extra packs and optional monetisation.

Owner workflow: implementation first; do not write/run automated tests until requested.
Compilation and manual device/emulator review are fine. Later validation must cover
puzzle fairness, crop alignment, dynamic map bounds, completion, migrations and recovery.

Done means: comfortably solve fair puzzles in either theme, restore the full artwork,
retain it in the museum and resume offline without lost progress or intrusive interruptions.

## 10. References and open decisions

- `level-arts/`: current six source artworks; names in Section 2.
- Latest supplied collection image: card style and quality reference, not literal counts.
- `ui-idea/` and `concept-theme/`: composition and light/dark references.
- `relic-art-preview/index.html`: actual-image flow and compression study; illustrative
  puzzle masks, not production gameplay or the final collection layout.
- `relic-mosaic.html` and generator scripts: historical concept, with obsolete rules.
- `APP-SPEC.md`: older Deduction game, not this app's specification.

Open: stack/application ID, final unlock policy, assist/hint economy, six-art bundle
size, zoom sharpness, optional artifacts, monetisation and release rights review.
The ratio-matched grids above are implementation defaults; confirm any deliberate
alternative before changing composition. Adding artwork later must be a manifest/content
change, not a renderer rewrite.
