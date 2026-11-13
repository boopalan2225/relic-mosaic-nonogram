# Relic — Implementation Roadmap

Short, sequenced plan derived from `RELIC-MASTER-IMPLEMENTATION.md` v1.2.
The master guide stays the source of truth for *what*; this file is *in what order*.

Status date: 2026-11-13 · Repo state: stock Compose template, no game code yet.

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

- Onboarding: short playable tutorial, and it must explicitly teach that the puzzle
  silhouette ≠ the artwork patch (§4) — this is the #1 confusion risk.
- Hints that explain the *next deduction*, not "here's a cell". No life loss.
- Mistake assistance ON by default; incorrect fills reveal nothing.
- Precision input: zoom/pan with clues staying visible, 48dp touch targets.
- Home, Collection, Museum, Field Notes, Settings.
- Accessibility pass: WCAG 2.2 AA contrast on both themes, 200% font scale,
  screen-reader cell/clue labels, reduced motion, solid-fill mode for deduction
  when image windows get busy. Never colour alone.

**Exit:** the puzzle experience is approved as *readable and calm* before we pour
content in. Fixing ergonomics after 181 puzzles exist is strictly more expensive.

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
