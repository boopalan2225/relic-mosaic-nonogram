# Daily Dig — v1 Specification

Status: **the spec.** Supersedes `DAILY-DIG-OPTIONS.md` and
`DAILY-DIG-DESIGN.md` in full. Those two are kept as the record of how we got
here and what was considered and rejected; **neither is buildable guidance
any more.** If this document and either of those disagree, this one wins.

Nothing is implemented. No file under `app/` has been modified.

---

## 1. The brief

> Daily Dig should be a small, rewarding archaeological experience — not a
> separate game mode. Each day, players enter one featured excavation, solve a
> curated nonogram, and uncover a mystery artifact hidden beneath the site.
> The puzzle is the core, but the experience is made more engaging through a
> simple choice of excavation approach, a satisfying artwork reveal, and a
> persistent monthly mural. Missed days should never punish players or break
> their progress. Offline-friendly, lightweight, asset-efficient, and true to
> Relic's calm, curiosity-driven exploration identity.
> — B, 2026-11-19

Every section below is accountable to that paragraph. Where a feature cannot
point at a clause in it, the feature is out.

## 2. What the previous design got wrong

Worth writing down so it does not grow back.

`DAILY-DIG-DESIGN.md` proposed multi-layer shafts, press-your-luck banking, a
weekly evidence-and-attribution system and a five-strategy picker. Each piece
was defensible alone. Together they were **a second game attached to the
first**, and they shared one fatal property: shipped as a bundle, there would
have been no way to tell which part made players return. A loop you cannot
attribute is a loop you cannot improve.

They also quietly violated the thing the app is actually good at. Relic is
calm. Press-your-luck is not calm. A gamble that can wipe your session is the
opposite of "curiosity-driven exploration" — it is anxiety-driven loss
aversion, which is a perfectly good design goal for a different game.

**YAGNI was the correct call and B made it.** This document builds the
smallest thing that can be judged.

---

## 3. The loop, end to end

One screen-by-screen pass. If this does not read well, nothing else matters.

1. **Home** — the Daily Dig card shows the month's mural so far and
   *"Day 19 · undug"*.
2. **Daily Dig** — the mural, partially restored. Today's site named. One
   choice: **Relaxed Dig** or **Precision Dig**.
3. **The board** — a curated 10×10. You do not know what it depicts. Clues
   only.
4. **The reveal** — the last cell lands and the filled cells resolve into a
   shape: an amphora, a key, a lamp, a fish hook. *That* is the mystery
   artifact. It is named at the moment it becomes legible.
5. **The record** — the artifact enters the **Discovery Journal**. One tile of
   the month's mural restores itself.
6. **Tomorrow** — a different site, a different artifact, one more tile.

Two to five minutes. One decision, one surprise, two permanent records.

---

## 4. The five parts

### 4.1 One featured excavation

One dig per day. Chosen deterministically from `todayEpochDay()`, exactly as
`dailyFeaturedPlot()` already does — that function's determinism argument is
correct and survives unchanged; only what it selects changes.

It is **not** a plot inside an existing expedition. That was the original
sin of today's implementation: sending the player somewhere they could
already go is not a daily. The daily has its own small content set.

### 4.2 A simple choice of approach

Two cards. Shown before the board. The **only** difference between them:

| | Hints | Journal entry |
|---|---|---|
| **Relaxed Dig** | Available | Standard |
| **Precision Dig** | Disabled | Carries a **precision seal** |

That is the whole mechanic. Not difficulty tiers, not reward multipliers, not
separate heart budgets — one toggle and one badge.

**Both paths give the identical artifact and the identical mural tile.**
Precision is a self-imposed constraint that earns a mark, the way a speedrun
category does. It never gates content and never pays better. The moment it
pays better it stops being optional and becomes the correct answer, and then
there is no choice on the screen at all.

Per the earlier decision, the choice is **made fresh each day** — no
remembered default. That is what guarantees the player sees today's site and
the mural state before they start.

### 4.3 A satisfying reveal

The single highest-value piece of work in v1, and the one most likely to be
under-budgeted.

The beat: last cell lands → crosses and grid furniture fade → the filled
cells settle into a solid silhouette → the shape holds for a moment → its
name appears → it drops into the journal, and one mural tile warms up behind
it.

This is where "rewarding" lives. A dialog saying *"Artifact found! +15 coins"*
would discharge the entire feature in one flat note. The existing
`PuzzleFeedback.kt` and `Motion.kt` already set a house style for restrained,
cause-driven animation; this follows it.

### 4.4 The Discovery Journal

Compact, and *compact is a requirement, not a limitation*. One entry per
discovery:

- the artifact's silhouette, rendered from the solved grid
- its name
- one line of flavour
- the date found
- a precision seal, if earned

A scrolling grid of small silhouettes, newest first. Tap for the line of
flavour. No tabs, no filters, no sorting, no rarity tiers. If a player wants
to see what they have found, two seconds of scrolling shows them.

It lives alongside the Archive, which is already the app's record-keeping
surface and already speaks in this voice.

### 4.5 The monthly mural

One artwork per month, restoring itself one tile per discovery, framed and
shelved in the Museum at month end. Unchanged from
`DAILY-DIG-OPTIONS.md` §B, which remains correct.

The mural is the **reason to return**; the artifact is the **reward for
showing up**. Both land from one solve. That is the whole retention argument
and it does not need a third mechanism.

---

## 5. "Never punish" — and what it forces

This clause has sharper teeth than it looks, and it overturns something we
previously agreed to.

### Tiles fill in discovery order, not calendar order

The earlier design put day N of the month at calendar position N, so a missed
day left a visible hole and a mural that could never be completed. That is
precisely the punishment the brief forbids — and worse, it is *permanent* and
*visible every single day for the rest of the month*.

**v1: the Nth discovery fills the Nth tile.** Miss three days and your mural
is three tiles behind; it has no holes in it and it is still finishable.

For that to be true the mural must be **smaller than the month**. Proposed
**24 tiles** (a 6×4 grid) against 28–31 days: miss up to a week and you still
finish. Finish early and the remaining days still yield artifacts for the
journal, which continues to accrue.

24 tiles is also a better-looking grid than a 7-column calendar, and it stops
the mural from *looking* like an attendance chart — which is the visual
language of exactly the guilt the brief rules out.

### No breakable streak in the Daily Dig UI

A streak counter is a punishment mechanism wearing a reward's clothes: its
entire motive force is the threat of losing it. The brief rules it out.

The Journal already shows **total discoveries**, a number that only ever goes
up. That is the honest version of the same idea.

The existing `dailyStreakCount` save field and its 30-day milestone in
`SaveRepository.claimDailyReward` are **left exactly as they are** — they
belong to the wallet, they already work, and ripping them out is unrelated
scope. The Daily Dig simply does not display or depend on them.

### Nothing expires except the dig itself

Today's dig is today's. Miss it and it is gone — that is what makes it daily,
and it is the one unavoidable loss in the design. Nothing *else* is taken
away: no tile is destroyed, no counter resets, no multiplier decays, no
progress is clawed back.

---

## 6. Asset efficiency: the artifact *is* the puzzle

The brief says asset-efficient, and thirty new artifact illustrations a month
is not that.

**The solved grid is the artifact.** Daily puzzles are *curated pictograms* —
the filled cells deliberately depict the thing: an amphora, an oil lamp, a
key, a fish hook, a coin. Solving the board draws the object. The journal
renders the same grid at thumbnail size.

Zero new image assets, ever. An artifact is a row-string grid plus a name plus
one line of flavour — the shape the content manifest already ships
(`ContentDto`, `PuzzleSolution.fromRowStrings`). Adding a hundred artifacts
adds text, not megabytes.

It is also what makes the reveal *work*. A random fill resolves into noise
and the "mystery" is a lie; a pictogram resolves into a recognisable object
and the player genuinely did not know what they were uncovering.

### The divergence this creates, stated plainly

The main game has an explicit, tutorial-stated rule: **a nonogram's silhouette
has nothing to do with the artwork behind it** (`Puzzle.kt`, section 4). The
daily inverts that — here the silhouette is the whole point.

This is a deliberate divergence, not an oversight, and it must be **visible in
the fiction** or it will read as an inconsistency. The framing that does the
work: on an expedition you are *clearing tesserae off a mosaic*; in the Daily
Dig you are *recording the outline of an object in the ground*. Different
activities, honestly different rules. The Daily Dig's first-run copy should
say so in one sentence.

### Content cost

~24–31 pictograms a month. Authored as row-strings, validated by the existing
`tools/puzzlegen` solver to guarantee each is uniquely solvable by deduction —
**a hand-drawn pictogram is not automatically a valid nonogram**, and shipping
one that needs guessing would be the worst possible bug in a feature called
"curated".

That validation gate is non-negotiable and the tooling for it already exists
(`solve_by_deduction`, `count_solutions`).

---

## 7. Explicitly out of v1

B's list, plus what falls out with it:

| Out | Why |
|---|---|
| Multi-layer shafts | A second game. Not calm. Unattributable. |
| Press-your-luck banking | Same. |
| New currencies, preservation kits | Nothing to buy, nothing to lose. |
| Multiple daily puzzles | One dig a day is the feature's name. |
| Weekly mystery / attribution | Complex, content-hungry, needs layers to earn its information economy. |
| Strategy tiers beyond the two | Two is a choice; five is a settings menu. |
| Dig conditions (the five modifiers) | Texture before the structure is proven. |
| Breakable streaks | Punishment. |
| Field Grade medals | The precision seal already covers "I did it the hard way", for a fraction of the work. |
| Leaderboards, sharing, accounts | No backend. |
| Timers | Not calm. Rejected twice now. |
| 12×12 boards | Phase 0 measured ~24dp cells. Unnecessary at one board a day. |

**Existing coin rewards are not "adding a currency."** The daily already pays
via `CoinEconomy.dailyPuzzleReward(hintsUsed)`. v1 keeps that untouched and
does not build anything on top of it. See the open questions.

---

## 8. What it costs

| Work | Where | Size |
|---|---|---|
| `DailyDig` domain model — date → site, artifact, pictogram | new, `domain/model/` | Small |
| Mural model + fill-in-discovery-order rule | new, sibling of `plotState()` | Medium |
| Approach picker screen | new | Small |
| Hints-disabled mode | `PuzzleViewModel` — hints are currently uncapped and always available | Small |
| Reveal sequence | `PuzzleScreen` / `PuzzleFeedback` | **Medium — do not under-budget** |
| Discovery Journal screen | new, beside `ArchiveScreen` | Medium |
| Daily Dig screen rebuild | `ArchiveAndDailyDig.kt` | Medium |
| Persistence: discoveries, seals, mural fill | `GameSave` + `SaveRepository` | Small |
| Pictogram authoring + solvability gate | `tools/puzzlegen` | Small code, real content time |
| One month of mural art | — | The usual blocker |

No geometry work: Phase 0 already proved `PuzzleBoardDrawing.kt` is
size-agnostic, and v1 stays at 10×10 anyway.

**Still art-agnostic.** The mural resolves through one function,
`muralForMonth(year, month): Mural?`, `null` is a first-class answer, and no
screen names a mural asset directly. That constraint survives from
`DAILY-DIG-OPTIONS.md` §6 and is the reason a missing month degrades instead
of crashing.

---

## 9. Build order

Three steps, each shippable, each a smaller bet than the last was.

**Step 1 — The dig and the reveal.** Daily site selection, curated pictogram,
the approach picker, the reveal sequence. No mural, no journal. The question
this answers: *is solving a daily pictogram and watching it resolve
satisfying on its own?* If it is not, nothing stacked on top will save it.

**Step 2 — The Journal.** Discoveries persist and accumulate. The question:
*does a growing collection make people come back?*

**Step 3 — The Mural.** The month-long restoration and its Museum framing.
The question: *does a long-horizon goal hold attention past week one?*

Deliberately in that order: step 1 is the riskiest and cheapest to test, and
steps 2 and 3 are pointless if step 1 is flat.

---

## 10. How we will know it worked

Written now, before anyone is invested in the answer.

- **Step 1 succeeds** if the reveal still feels good on day five. If it is
  being skipped by then, the beat is too long or the pictograms are too
  similar.
- **Step 2 succeeds** if players open the Journal unprompted. If it is only
  ever seen on the way out of a dig, it is a receipt, not a collection.
- **Step 3 succeeds** if a partially-filled mural pulls people back after a
  missed day. If a missed day instead reads as failure, section 5 did not go
  far enough and the mural needs more slack.
- **The whole thing fails** if Precision Dig is chosen by nearly everyone or
  nearly no one. Both mean it is not a choice: the first that Relaxed is
  pointless, the second that Precision is.

---

## 11. Open questions

1. **Coins.** Keep `dailyPuzzleReward(hintsUsed)` exactly as-is, or drop the
   daily's coin payout entirely so the artifact and the tile are the whole
   reward? Dropping it is more in keeping with "calm and curiosity-driven";
   keeping it costs nothing and is already built. *Leaning: keep, unchanged,
   and never mention it on the reveal screen.*
2. **Mural size.** 24 tiles (6×4) as proposed, or a different slack margin?
   This sets how many days a player may miss and still finish.
3. **Precision seal on a mistake.** Does the seal require no hints only, or no
   hints *and* no lost hearts? *Leaning: hints only — it matches the brief's
   words exactly and is one unambiguous criterion.*
4. **Relaxed and hearts.** Does "no pressure" mean hearts are hidden entirely
   in Relaxed Dig, or that they are shown but cannot end the dig? *Leaning:
   shown, never fatal — removing them entirely makes a mistake invisible,
   which is its own small dishonesty.*
5. **Journal naming.** Is a repeated artifact type ("Amphora") acceptable, or
   must every one of the ~300 a year be distinct? *Leaning: types repeat,
   entries are dated — a real find catalogue has eleven amphorae in it.*
6. **Mural art supply.** Unchanged, and still the only hard external blocker.

---

## 12. REVIEW RESPONSE — 2026-11-19

B approved the direction with three concerns and one instruction. All four are
resolved here; where this contradicts anything above, **this section wins.**

> Approved, but build Step 1 first, with a small batch of exceptionally good
> puzzles, and test whether the daily solve/reveal is compelling before
> committing to the Journal and Mural.

### 12.1 Content fatigue — conceded, and answered four ways

The concern is correct: ~300 bespoke objects a year is a real burden, and a
run of small silhouettes will start to rhyme.

**(a) Author in monthly assemblages, not daily one-offs.** A month is one
site, and a site yields a coherent *assemblage*: the Harbour Site gives an
anchor, a net weight, a fish hook, a cleat, a shell, an amphora. This is how
real site reports are organised, it is far faster to author twenty-four
related objects than twenty-four unrelated ones, and the set is better
because it was designed as a set. The mural and its artifacts finally share a
subject instead of merely sharing a month.

**(b) Finds may be fragmentary.** Most of what comes out of the ground is a
sherd, not a whole pot. A rim fragment, a broken handle, half a lamp — these
are *archaeologically truer* than a parade of intact objects, they are
genuinely different silhouettes, and they are the direct answer to "too easy
to recognise". A complete amphora is instantly legible; a rim sherd is a
small mystery you have to read the catalogue entry to resolve.

**(c) Repetition is bounded by a measurement, not by vigilance.** "Feels
repetitive" becomes a number: minimum Hamming distance between any two grids
in the bank, enforced by the validator, with a stricter floor inside any
fourteen-day window. A human will not notice two pictograms that are nine
cells apart. A tool will, every time, for free.

**(d) We are not committing to 300.** Step 1 needs **fourteen**. A season
(three assemblages, ~75) is the next commitment, and only if Step 1 earns it.
The content bill was being paid in advance for a loop nobody had played yet —
which is the same mistake as building all three steps at once.

**Naming carries the variety the silhouette cannot.** "Amphora" is dull on
the eleventh sighting; *"Wine amphora, rim sherd, scorched"* is a catalogue
entry. Form × condition × detail is a cheap text grammar, and a real find
catalogue has eleven amphorae in it.

### 12.2 The daily choice — conceded entirely, and it gets cheaper

B is right, and my defence of it had already expired without my noticing: I
argued the forced daily pick was load-bearing because it made the player see
*the day's condition* — and dig conditions were cut from v1 two sections
earlier. What remained was friction with a dead justification attached.

**§4.2 is replaced. There is no approach-picker screen.**

The precision seal is **earned by behaviour, not declared in advance.** Every
dig begins with the seal intact, shown as a small unbroken wax seal in the
board header. Taking a hint cracks it — visibly, once, with a confirm on the
hint button the first few times (*"using a hint will break today's seal"*).
Complete the dig with the seal intact and the Journal entry carries it.

This is better on every axis that matters:

- **Zero friction.** No screen, no tap, straight into the dig.
- **Zero new UI surface.** One header glyph instead of a picker screen.
- **It teaches itself.** The stake is visible at the exact moment it is
  risked, which is the only moment the player cares.
- **Nobody is locked in.** A player who starts relaxed and realises they do
  not need hints keeps the seal anyway. Declaring up front would have
  punished exactly the player who was doing well.
- **It is strictly less code than either alternative B offered.**

It costs the commitment framing of an up-front declaration. That framing was
worth something, but not a screen, and not in a feature budgeted at two to
five minutes. If testing shows the seal goes unnoticed, the upgrade path is a
remembered toggle — B's own suggestion — and nothing built here is wasted.

**The brief's "simple choice of excavation approach" is still honoured**, just
relocated: the choice is made *during* the dig, by whether you reach for a
hint, rather than before it in a dialog.

### 12.3 The reveal and pictogram quality — agreed, and made measurable

"They are the feature, not polish" is right, so they get gates rather than
good intentions.

**The reveal is specified as a beat, not a vibe**, and it is the one piece of
Step 1 allowed to take disproportionate time:

| Beat | What happens |
|---|---|
| Settle | Last cell lands. Crosses and grid rules fade out. |
| Resolve | Filled cells lose their borders and merge into one solid silhouette. |
| Hold | A beat of nothing. The player reads the shape. **This pause is the feature.** |
| Name | The catalogue entry fades in beneath it. |
| File | The silhouette shrinks into the Journal. (Step 2.) |

No coin total, no score, no dialog with an OK button. The existing
`Motion.kt` / `PuzzleFeedback.kt` house style — restrained, cause-driven —
already points here.

**Pictogram quality becomes a validator**, not a review meeting. A pictogram
ships only if it passes, mechanically:

1. Exactly one solution (`count_solutions == 1`).
2. Fully solvable by line deduction alone, no guessing
   (`solve_by_deduction` leaves no unknowns, and `grids_match`).
3. Deduction rounds inside a band — the existing difficulty proxy.
4. Fill ratio inside a band tuned for silhouettes rather than random fills.
5. Bounded free information: a cap on blank and full lines.
6. **Distinct** from every other pictogram in the bank by a minimum cell
   distance, and more distinct still from its near neighbours in the
   calendar.

Legibility at thumbnail size stays a human call — a tool cannot tell an
amphora from a vase — but everything above is arithmetic, and arithmetic does
not get tired on the two-hundredth object.

### 12.4 Revised Step 1 scope

Per the instruction: Step 1 only, small batch, prove the solve and the reveal.

- Pictogram **authoring format and validator** (the quality gates above).
- **One partial assemblage: fourteen pictograms**, hand-authored.
- `DailyDig` domain selection: `epochDay` → today's artifact.
- The dig itself, the live seal, and the reveal sequence.
- **No Journal. No mural. No new persistence beyond what the dig needs.**

If the solve and the reveal are not compelling at fourteen days, nothing in
Steps 2 and 3 would have rescued them.

---

## 13. STEP 1 CONTENT TRIAL — built and measured, 2026-11-19

The validator (`tools/puzzlegen/pictogram.py`) and the first assemblage
(`tools/puzzlegen/assemblages/harbour.txt`) are built and passing **14/14**.
This section records what the data said, because it bears directly on B's
content-fatigue concern and partly confirms it.

### The first pass scored 4/14

Fourteen silhouettes, hand-drawn with care, and ten of them were unshippable.
That is the single best argument for the gate existing: every one of those ten
would have gone out on a reviewer's nod.

| Pass | Score | What was wrong |
|---|---|---|
| 1 | 4/14 | Symmetry, mostly. Also two trivially easy boards. |
| 2 | 6/14 | Symmetry mostly fixed; distinctness now dominant. |
| 3 | 11/14 | Composition variety added. |
| 4 | 13/14 | One object re-shaped. |
| 5 | **14/14** | One ring enlarged — a single pair was one cell short. |

### Finding 1: symmetrical objects make bad nonograms

The first draft had a perfectly round coin, a symmetrical arrowhead and a
straight diagonal pin. All three were rejected outright. The coin **stalled
with 96 of 100 cells unknown and had two solutions** — a mirror-symmetric
silhouette yields mirror-symmetric clues, and the solver cannot tell one half
from the other.

This is a problem because the most iconic archaeological objects are exactly
the symmetrical ones: coins, rings, arrowheads, amphorae.

**The fix turned out to be what the design already wanted.** Break symmetry
with *damage*: a clipped coin, a snapped barb, a comb missing teeth at one
end. Real finds are damaged, the catalogue entries read better for it, and
the puzzle becomes solvable. §12.1(b) argued for fragmentary finds on
archaeological grounds; it turns out they are also a **nonogram fairness
requirement**. Two independent arguments landing on the same answer is the
best kind of design evidence.

Diagonals are the other trap: a clean 45° line stalled with **all 100 cells
unknown**.

### Finding 2: four constraints squeeze hard at 10×10 — B's concern is real

A pictogram must simultaneously:

1. **Fill the frame** — too many blank lines is free information. This is why
   small objects cannot simply be placed in a corner.
2. **Be asymmetric** — or it is ambiguous (finding 1).
3. **Be distinct** from its neighbours by 26 of 100 cells.
4. **Read as the object** at thumbnail size.

(1) and (3) actively fight: everything that fills a 10×10 frame is a centred
mass, and centred masses resemble each other. Twelve of the fourteen failures
across passes 2 and 3 were distinctness, not fairness.

**The lever that worked was composition, not subject.** Deliberately varying
gross shape — tall/wide, solid/linear, lobed/pointed — fixed clashes that
redrawing the same object never did. A horizontal comb and a vertical pin are
far apart; two different "compact objects with a hole" are not, however
different they are in real life.

**Calibration note, so nobody tunes this by feel later:** two independent
grids at 0.4 fill would sit ~48 cells apart by chance. Our authored set
clusters at 25–34. So 26 is not an arbitrary bar — it is roughly *half* of
statistical independence, and the set is genuinely more self-similar than
random. The threshold was not lowered to make the art pass, and it should not
be.

**What this means for the content plan:** B's instinct was right. ~300 a year
at 10×10 is not merely a lot of drawing, it is a **tightening** problem —
each new pictogram must clear a bar that every previous one has already
crowded. Fourteen took five passes. The honest read is that a 10×10 bank
plateaus somewhere well short of 300 distinct, fair, legible silhouettes.

Options when we reach that wall, **none of which need deciding now**:

- Rotate a smaller bank across years, dated in the Journal (a real catalogue
  does have eleven amphorae in it).
- Let distinct assemblages reuse a gross shape when they are months apart —
  the window rule already allows this and the current 14 do not exercise it.
- Revisit 12×12, which buys 44% more cells. Phase 0 measured ~24dp cells,
  which is tight but not impossible for one board a day.

### Finding 3: the tool cannot judge art, and did not pretend to

All fourteen are *fair, unique and distinct*. They are **not yet
exceptional**, and I will not claim otherwise — they are programmer-art
silhouettes that pass every arithmetic gate. `oil_lamp_clay` and
`net_weight_lead` in particular read as abstract blobs more than as objects.

`--contact-sheet` exists precisely so a human can make that call in ten
seconds, and it says: good enough to test the loop with, not good enough to
ship a year of. A designer pass on these fourteen is worth more than fourteen
more of mine.

### Artefacts produced

| File | What |
|---|---|
| `tools/puzzlegen/pictogram.py` | Validator. Six gates, full failure list per pictogram, contact sheet, manifest emitter. Refuses to write JSON if anything fails. |
| `tools/puzzlegen/assemblages/harbour.txt` | Fourteen Harbour Site finds. Plain text, prose editable without touching code. |
| `app/src/main/assets/content/daily_harbour.json` | Generated manifest, 14 artifacts, same row-string shape the app already parses. |

No Kotlin written yet. The content pipeline is the part that had to exist
before the screen, because a reveal with nothing good to reveal proves
nothing.

---

*Written 2026-11-19. Specification, review response, and the Step 1 content
pipeline. No file under `app/src/main/java` has been modified.*
