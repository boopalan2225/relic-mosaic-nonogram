# Daily Dig — Feature Options

> # SUPERSEDED — 2026-11-19
>
> **Do not build from this document.** `DAILY-DIG-V1.md` is the spec.
> This is kept as the record of the nine options considered.
>
> **Still valid and carried forward:** the Monthly Mural concept (§B), the
> art-agnostic `muralForMonth()` constraint (§6), and the device-clock
> honesty note. **Overturned:** calendar-positioned tiles with holes for
> missed days — v1 fills tiles in discovery order so a missed day leaves no
> permanent scar. Preservation Kits, Field Grade medals and the five Dig
> Conditions are all out of v1.

Status: **superseded exploration.** Nothing here is implemented.

Scope: what the Daily Dig *is*, mechanically, and how it stays inside the
museum/excavation fiction the rest of the app has already committed to.

---

## 0. Where we actually are today

Not a placeholder, but not a feature either.

- `domain/model/DailyFeature.kt` → `dailyFeaturedPlot()` picks one
  `AVAILABLE` plot out of the unlocked expeditions by `epochDay % candidates`.
- `CoinEconomy.dailyPuzzleReward(hintsUsed)` pays 8–15 coins on top of the
  normal `PlotReward`.
- `ui/catalog/ArchiveAndDailyDig.kt` → `DailyDigScreen` is a centred column
  with a streak line, one sentence, and a "Go dig" button that navigates to a
  plot the player could already have opened from the map.
- Save fields: `dailyStreakCount`, `dailyStreakLastEpochDay`.

The honest summary: **today's Daily Dig is a coupon, not a destination.** It
adds a number to a thing you were going to do anyway. The screen has nothing
to look at, nothing to collect, and no reason to be a screen rather than a
badge on the Home card. B is right — it's boring, and it's boring by
construction, not by accident.

The code comment in `DailyFeature.kt` defends this choice ("not a second
puzzle engine… a lot of new engine for a very small prize"). That defence was
correct *for a coupon*. It stops being correct the moment the daily is
supposed to be a reason to open the app.

### What a daily has to do to be worth building

1. **Be its own content.** If it sends you somewhere you could already go,
   it isn't a daily.
2. **Expire.** Today's thing must stop being available tomorrow, or there is
   no "daily".
3. **Accumulate into something visible.** One puzzle a day is forgettable.
   Thirty puzzles that assemble into an object you can point at is a habit.
4. **Vary.** A nonogram is a nonogram. If the *content* is the only thing that
   changes day to day, day 9 feels exactly like day 8.
5. **Cost five minutes, not fifty.** It competes with the expedition, it does
   not replace it.
6. **Survive being offline.** No server, no leaderboards, device clock only.

Every option below is scored against those six.

---

## 1. The constraint sheet (what the codebase will and won't give us cheaply)

Good news first — the engine is far more flexible than the 10×10 shipping
content suggests.

| Capability | State | Note |
|---|---|---|
| Non-10×10 boards | **Free** | `PuzzleSolution(size, …)` is generic. `DEFAULT_BOARD_SIZE` is only a default. |
| Non-square maps | **Free** | `MapGrid(columns, rows)` is arbitrary; shipped maps are already 6×6, 5×6, 4×6, 5×5, 6×5. |
| Generating puzzles at other sizes | **Free** | `tools/puzzlegen/generate.py` takes `size: int = BOARD_SIZE` and already labels difficulty. |
| Deterministic per-day selection | **Free** | `todayEpochDay()` exists and is already the single source of game-day. |
| Reveal-artwork-through-solved-plots | **Free** | `TileGeometry` splits *coordinates*, not images. Any artwork + any grid = a reveal surface. |
| Per-plot progress, states, thumbnails | **Free** | `ExpeditionProgress`, `plotState()`, `PlotThumbnail`, `ExpeditionMap`. |
| An alternative unlock rule | **Cheap** | `plotState()` is derived, not stored. A calendar rule is a sibling function, not a rewrite. |
| Lives / hints / mistake correction | **Free** | `PuzzleSession` + `PuzzleViewModel` already own all of it. |
| Server-verified day, leaderboards, co-op | **Impossible** | No backend. Stated plainly in `SaveRepository.claimDailyReward`. |

The one real cost in every option is **art and puzzle banks**, not Kotlin.

---

## 2. The options

Each scored 1–5. "Build" and "Content" are *cost* (5 = expensive).

### Option A — Status quo: featured plot coupon

Keep what's there, maybe prettier.

| Theme | Novelty | Retention | Build | Content | Risk |
|---|---|---|---|---|---|
| 4 | 1 | 1 | 1 | 1 | 1 |

Fails requirements 1, 3 and 4 outright. Listed only so the baseline is on the
page. **Reject** — unless the decision is "not now", in which case the honest
move is to delete the screen and leave the bonus as a badge on the map.

---

### Option B — **The Monthly Mural** *(recommended spine)*

One artwork per calendar month, cut into a calendar-shaped grid. **Day N of
the month is plot N.** Solve today's puzzle, today's tile of the mural is
restored forever. Miss a day and that tile stays buried — the mural ends the
month with holes in it, and the holes are the point.

On the last day of the month the mural is framed, titled
("November 2026 — *Harbour at Dusk*"), and shelved in the Museum in its own
wing. Next month starts a fresh, blank one.

**Why it fits:** the entire game is *restoring a picture one patch at a time*.
This is that mechanic at a different cadence. It is not a bolt-on genre; it's
the game's own thesis, played monthly instead of per-expedition.

**The screen finally has a face:** a 7-column calendar of plots. Past days
restored (showing artwork) or cracked-and-empty (missed). Today glowing.
Future days buried under soil. That single view communicates streak, history,
and prize in one glance — far better than the integer streak counter we have.

**Reuse is enormous.** A monthly mural is an `Expedition` with:
- a `MapGrid(columns = 7, rows = 5)` (35 slots covers any month),
- a calendar unlock rule instead of `neighboursOf` adjacency,
- a `puzzleIds` list sized to the month.

`plotState()`, `ExpeditionProgress`, `TileGeometry`, `PlotThumbnail`,
`ArtworkFitted`, the whole puzzle screen — all unchanged.

**Grace, not punishment.** A missed day can be back-filled by paying coins
("commission a conservator") or watching an ad. That is the coin sink the
economy currently lacks: `CoinEconomy` has exactly one spend
(`unlockCost`) and a purse with nothing else to do.

| Theme | Novelty | Retention | Build | Content | Risk |
|---|---|---|---|---|---|
| 5 | 4 | 5 | 3 | 3 | 2 |

**Content cost:** 12 murals/year + ~31 puzzles/month. The puzzle side is a
generator run. The art side is the real commitment — 12 pieces a year, in the
existing four categories, at an aspect ratio matching 7×5.

**Open question:** blank months beyond the shipped art. Options: cycle the
existing six expedition artworks at a different crop, or ship murals as
downloadable content later. Must be answered before committing.

---

### Option C — **Dig Conditions** *(recommended variety layer)*

Every day's dig is drawn, deterministically from `epochDay`, with one **site
condition** that changes a rule. Same board, different texture.

Candidate conditions, all of them genuine field-archaeology flavour:

| Condition | Rule | Cost |
|---|---|---|
| **Fair weather** | Nothing changes. The baseline, drawn often. | 0 |
| **Fragile mosaic** | 2 hearts instead of 3. | Trivial |
| **Dust storm** | Row clues hidden until that row's column neighbours resolve. | Medium |
| **Torchlight** | Only a radius around the last touch is lit; the rest dims. | Medium, pure UI |
| **Careful brushwork** | Cross mode disabled. Fills only. | Trivial |
| **Permit expires at dusk** | Soft timer; beating it pays a bonus, missing it costs nothing. | Small |
| **Sealed find** | The artwork under the plot isn't previewed until solved. | Trivial |
| **Double shift** | Two small boards (5×5) instead of one 10×10. | Small |

**Why it fits:** these read as field notes, which the Archive screen already
traffics in. "Site conditions: dust storm. Visibility poor." is exactly the
voice `provenance` and `note` already use.

**Why it matters:** this is the cheapest possible answer to "nonogram is
boring". It changes the *verb*, not the content. Two conditions shipped is
already enough to make day 9 differ from day 8; the list can grow forever.

| Theme | Novelty | Retention | Build | Content | Risk |
|---|---|---|---|---|---|
| 5 | 5 | 3 | 2–3 | 1 | 2 |

**Risk:** a condition that feels like a punishment rather than a flavour.
Mitigation — conditions never remove a win, only change how you reach it, and
"fair weather" is weighted heavily so difficulty doesn't feel random.

---

### Option D — Strata: the week digs deeper

Monday is topsoil (5×5, ninety seconds). Each day the pit deepens and the grid
grows, Sunday is bedrock (12×12, the real one). A soil cross-section runs down
the side of the screen; each solved day peels a layer.

**Theme fit is perfect** — stratigraphy is the actual science. The visual (a
layered soil column filling in) is gorgeous and unmistakably this game.

**But:** it conflicts with requirement 5 for anyone who plays on Sunday only,
and it punishes the player who joins on Thursday with a hard board and no
context. Also overlaps heavily with Option B's "accumulate" function without
B's pay-off object.

| Theme | Novelty | Retention | Build | Content | Risk |
|---|---|---|---|---|---|
| 5 | 4 | 3 | 3 | 3 | 4 |

**Verdict:** great *flavouring* for B (make the mural's last week harder, draw
the soil column as the mural's frame), weak as the spine.

---

### Option E — The Restoration Table: a weekly artefact from shards

A broken vessel sits on a restoration table. Seven daily puzzles = seven
shards. Each solve glues one shard on. Sunday night the vessel is whole and
goes into the Museum.

Essentially Option B at a weekly cadence with a 3-D-ish object instead of a
flat mosaic. **"Ancient Vessels" is already a shipped category**, so the
fiction is pre-paid.

| Theme | Novelty | Retention | Build | Content | Risk |
|---|---|---|---|---|---|
| 5 | 4 | 4 | 3 | 5 | 3 |

**Why not the spine:** content cost is brutal — 52 artefacts a year, each
needing a shard-decomposition, versus 12 murals. A week is also too short a
loop to make a missed day feel meaningful. Lovely idea, wrong cadence.

**Keep as:** the *monthly* reward object instead of a flat framed mural, if the
art direction prefers objects to pictures. B and E are the same machine with
different prizes.

---

### Option F — Curator's Commission (narrative wrapper)

Each day a named curator requests something: *"Dr. Amara needs a sample from
the harbour site before the permit lapses."* Completing commissions builds
**reputation**, which unlocks cosmetic frames, museum plaques, and theme
variants rather than coins.

| Theme | Novelty | Retention | Build | Content | Risk |
|---|---|---|---|---|---|
| 5 | 3 | 3 | 2 | 4 | 2 |

Cheap in code, expensive in *writing* — and thin writing is worse than none.
It is a **wrapper**, not a mechanic: it makes B and C feel authored without
changing what the player does. Strong Phase 3 candidate, not a Phase 1 spine.

---

### Option G — Field Grade (garnish)

Grade each daily solve bronze / silver / gold on hearts remaining + hints used
+ (optionally) time. Show the medal on the calendar tile and in the Archive.
Perfect-month and perfect-week banners.

| Theme | Novelty | Retention | Build | Content | Risk |
|---|---|---|---|---|---|
| 4 | 2 | 3 | 1 | 1 | 1 |

Nearly free — the inputs already exist in `PuzzleSession` and
`dailyPuzzleReward` already keys off `hintsUsed`. It gives completionists a
reason to replay a day they scraped through. **Take it whatever else we pick.**

---

### Option H — Sealed Crate / appraisal minigame

Once a week the dig is a sealed crate: no preview of what you're uncovering.
After solving, a one-tap "appraisal" — guess the era or category of the find
for a small bonus.

| Theme | Novelty | Retention | Build | Content | Risk |
|---|---|---|---|---|---|
| 5 | 3 | 2 | 1 | 1 | 1 |

Tiny, charming, adds a second beat of interaction at the moment of reward. Best
expressed as a **Dig Condition** (Option C's "Sealed find") rather than its own
system. DRY: one modifier framework, many modifiers.

---

### Option I — Preservation Kit (streak economy)

A consumable that back-fills exactly one missed day. Bought with coins, earned
rarely, capped at one or two held at a time.

| Theme | Novelty | Retention | Build | Content | Risk |
|---|---|---|---|---|---|
| 4 | 2 | 4 | 2 | 1 | 2 |

Not a feature on its own — it's the **safety valve** any streak system needs.
Without it, one missed day kills the habit permanently and the player never
comes back. With it, a 40-day streak survives a holiday. Also the coin sink
the economy is missing.

---

## 3. Recommendation

**Spine: B (Monthly Mural). Variety: C (Dig Conditions). Safety valve: I.
Garnish: G. Wrapper: F, later. D and E fold into B as presentation choices.**

Why this combination and not any single option:

- **B answers "why come back"** — a visible, incomplete, month-long object
  with your own gaps in it.
- **C answers "why isn't this boring"** — the rules move even when the content
  doesn't. This is the direct fix for B's complaint, and it is the cheapest
  item on the list.
- **I answers "why bother after I miss a day"** — and spends coins, which the
  economy currently cannot do outside one purchase type.
- **G answers "why play well rather than just play"** — for roughly no code.
- Together they need **one** new domain concept (a calendar-unlocked
  expedition) and **one** new rule hook (a condition applied to a session).
  Everything else is reuse. That is the SOLID answer: extend `plotState` and
  `PuzzleSession` behaviour by composition, don't fork the puzzle engine.

What we are explicitly **not** building, and why:

| Not building | Why |
|---|---|
| A second puzzle engine | `PuzzleSession` is already size-agnostic. Forking it would be the single worst decision available. |
| Leaderboards / friends / shared daily seeds verified by a server | No backend. Pretending otherwise is a lie in the UI. |
| A hard timer as the core loop | Hostile to the calm museum tone the whole app has built. Timers appear only as an optional bonus condition. |
| Server-authoritative day | Cannot. Device clock only — see `DailyFeature.kt`'s existing honesty note. |
| Energy / lives gating entry to the daily | Monetisation pattern the app has deliberately avoided so far. |

**Clock-rollback honesty:** a player who changes the device date can reach a
future mural tile. We cannot stop that offline. The mitigation is modest and
honest — tiles only unlock for `epochDay <= todayEpochDay()` as the device
reports it, a restored tile is never un-restored, and the streak counter
refuses to *increase* more than once per recorded day. Document it; don't
pretend to solve it.

---

## 4. Proposed phasing (if the recommendation is accepted)

Each phase ships something playable. No phase leaves a half-feature on screen.

**Phase 1 — The mural exists.**
`DailyMural` domain model (artwork + `MapGrid(7, 5)` + month), calendar unlock
rule, persistence for restored days, Daily Dig screen rebuilt as the calendar.
One month of art, one generated puzzle bank. Reward keeps the existing
`dailyPuzzleReward` numbers.

**Phase 2 — Conditions.**
A `DigCondition` sealed type drawn deterministically from `epochDay`, applied
to the session. Ship three: *fair weather*, *fragile mosaic*, *sealed find*.
Shown on the Daily Dig card as a field note before you commit.

**Phase 3 — Completion and grace.**
Month-end framing, the mural's Museum wing, Preservation Kit as a coin spend,
Field Grade medals on tiles.

**Phase 4 — Voice.**
Curator commissions as flavour text over the top of everything above. Soil-
strata framing for the calendar if the art direction wants Option D's look.

Economy re-balancing is **not** optional at Phase 3: `CoinEconomy`'s own
comment instructs that `unlockCost` arithmetic be re-run whenever a reward
source or spend changes. Preservation Kits change both sides.

---

## 5. Decisions needed before any code

1. **Spine:** Monthly Mural, or one of the alternatives?
2. **Prize shape:** a framed flat mural (B) or a reassembled 3-D-ish artefact
   (E)? Drives art direction, not code.
3. **Grid:** fixed 7×5 calendar (35 slots, some always blank), or a grid sized
   to the actual month length (28–31)? Fixed is simpler and reads as a
   calendar; exact-fit wastes no tiles but reshapes the artwork monthly.
4. **Art supply:** where do twelve murals a year come from? This is the only
   genuinely hard blocker in the whole plan.
5. **Conditions:** how many at launch, and is a timer ever acceptable?
6. **Replay:** can a solved day be replayed for a better Field Grade, or is
   the first attempt final?

---

---

## 6. DECIDED — 2026-11-19

The questions in section 5 were put to B and answered. This section is the
record; where it contradicts anything above, **this section wins.**

| # | Question | Decision |
|---|---|---|
| 1 | Spine | **Option B — Monthly Mural.** |
| 2 | Prize shape | Framed flat mural. Option E is not being built. |
| 3 | Art supply | **Deferred, and the code must not care.** Phase 1 ships one hand-picked month; the mural source is a pluggable interface, never a hard-coded asset list. |
| 4 | Conditions at launch | **Five**, including the two visual ones. |
| 5 | Timer | **No.** "Permit expires at dusk" is cut. Not in Phase 2, not later without a fresh decision. |
| 6 | Replay | **First attempt is final.** A day's Field Grade is written once. |

### What decision 3 actually obliges us to do

"Build it art-agnostic" is the load-bearing constraint of Phase 1, not a
shrug. Concretely:

- The mural for a month is resolved through **one** function —
  `muralForMonth(year, month): DailyMural?` — and nothing else in the app
  may name a mural asset.
- `null` is a first-class answer. A month with no mural must degrade to
  something honest and playable, not a crash or an empty screen. Proposal:
  fall back to the current featured-plot bonus for that month and say so.
- A mural is `ArtAsset` + `MapGrid` + title + month. That is the same shape
  `Expedition` already uses, so a reused crop, a commissioned piece, and a
  procedural tiling are all the same type to every caller.
- Aspect-ratio validation reuses `aspectDeviation` / `ASPECT_TOLERANCE`.
  A mural whose artwork does not match its grid fails loudly at load, like
  every expedition already does.

### What decision 6 obliges us to do

Finality is a persistence decision, so it has to be right the first time:

- A restored mural day stores its grade **once**. Re-entering a solved day
  is a read-only review of the tile, not a new session.
- Which means the Daily Dig calendar needs a *review* affordance distinct
  from *play*, or solved tiles are simply inert. Inert is acceptable for
  Phase 1.
- It also means the mistake/heart rules matter more than they do on the
  map, where a bad run can be walked back by replaying. Phase 2's
  conditions must never make a day *unwinnable* — the Preservation Kit
  covers missed days, not botched ones, and a day you can lose forever
  needs a deliberate answer before conditions ship.

### The five launch conditions

Drawn deterministically from `epochDay`, weighted so *fair weather* is the
most common outcome.

| Condition | Rule | Notes |
|---|---|---|
| **Fair weather** | No change. | Heaviest weight. The baseline must feel like the baseline. |
| **Fragile mosaic** | Two hearts instead of three. | Pure `PuzzleViewModel` config. |
| **Careful brushwork** | Cross mode unavailable. | Removes an aid, never adds a failure state. |
| **Sealed find** | The artwork under the tile is not previewed until solved. | Presentation only. |
| **Dust storm** | Row clues are hidden until the crossing column is satisfied. | Real rule work; `satisfiedColumns` already exists on `PuzzleSession`. |
| **Torchlight** | Board dims outside a radius around the last touch. | Pure draw-layer. No rule change. |

That is six rows for five conditions because *fair weather* is the absence
of one. Count the modifiers, not the outcomes.

### Still open, non-blocking

- **Grid shape:** fixed `MapGrid(7, 5)` with unused trailing tiles, or a
  grid sized to the real month length. Leaning fixed — it reads as a
  calendar at a glance and the artwork never has to be re-cropped monthly.
- **Where the mural lives in the Museum** once framed: a new wing, or a
  category alongside the existing four.
- Economy re-run at Phase 3, per `CoinEconomy`'s own standing instruction.

---

*Written 2026-11-19. Options explored, direction chosen, nothing built. No
file under `app/` was touched to produce this document.*
