# Daily Dig — Interactive Design

> # SUPERSEDED — 2026-11-19
>
> **Do not build from this document.** It is kept as the record of what was
> considered and why it was rejected. `DAILY-DIG-V1.md` is the spec.
>
> B cut this scope the same day it was written: no multi-layer shafts, no
> press-your-luck, no weekly mystery, no new currencies, no strategy tiers.
> The reasoning is sound and recorded in `DAILY-DIG-V1.md` §2 — shipped as a
> bundle, none of it could have been attributed, and press-your-luck is not
> calm, which is the one thing Relic actually is.
>
> **Still valid and carried forward:** the Phase 0 spike result in section 15
> (board geometry is size-agnostic; two small defects found), and the
> "strategy is chosen fresh each day" decision in section 14.

Status: **superseded design proposal.** Nothing implemented. Extended
`DAILY-DIG-OPTIONS.md`; both are now historical.

Brief from B: the Monthly Mural is the right spine, but the *act of playing*
needs to be interesting. Specifically asked for:

1. Choose your dig strategy
2. Multi-layer deep dig
3. Weekly mystery / story

All three are good, all three fit the fiction, and — importantly — they are
not three features. They are one feature with three faces, and building them
as three parallel systems would be the mistake that sinks this.

---

## 1. The shape of the thing

Four nested cadences, each feeding the next:

| Cadence | You do | You get | Surface |
|---|---|---|---|
| **A day** | Pick a method, sink a shaft, bank when you like | One mural tile, coins, evidence | Daily Dig |
| **A week** | Accumulate evidence, then attribute the find | A named artefact, correctly or wrongly labelled | Archive |
| **A month** | Fill in the calendar | A framed mural | Museum |
| **Forever** | — | A shelf of murals and attributions, some of them embarrassing | Museum |

The day is the loop. The week is the *reason* the day has a decision in it.
The month is the reason the week matters. Nothing here is a side activity
bolted to the others; each one is the stake of the one below it.

---

## 2. The unifying architecture (read this before the fun bits)

Three systems that each independently reach into the puzzle engine and bend it
would be a disaster: three places that set hearts, three that pick a board
size, three that decide payout. Within two months nobody could answer "why do
I have two hearts today".

**One pipeline. Three inputs. One output.**

```
  DigCondition (drawn from the day)  ─┐
  DigStrategy  (chosen by the player) ─┼──►  DigPlan  ──►  DigRun
  MysteryWeek  (the current arc)     ─┘                     │
                                                            ├─ layer 1 → PuzzleSession
                                                            ├─ layer 2 → PuzzleSession
                                                            └─ layer 3 → PuzzleSession
```

- **`DigPlan`** is a pure value: the layer list, the heart budget, the hint
  budget, the payout multipliers, which modifiers are live. Built by one
  function from the three inputs. Testable without a single Android import,
  exactly like `TileGeometry` and `Progress.kt` already are.
- **`DigRun`** is the mutable-over-time state: which layer you're on, what
  you've banked, hearts left.
- **`PuzzleSession` is not touched.** It already takes any board size. A layer
  *produces* a session; it does not subclass one.

That is the whole SOLID argument: Strategy, Condition and Mystery are
**inputs to a plan**, never behaviours scattered through the ViewModel. Adding
a fourth input later costs one parameter, not a refactor.

**The single rule that keeps this sane:** anything that wants to change how a
dig plays must do it by contributing to `DigPlan`. If a feature cannot be
expressed as a `DigPlan` change, it does not ship until we understand why.

---

## 3. System One — Choose Your Dig Strategy

Before the board appears, the player picks a **field method**. Three cards.
This is a real trade-off made before you know how the day will go, which is
the definition of an interesting decision.

| Method | Hearts | Hints | Shaft | Payout | For |
|---|---|---|---|---|---|
| **Test Pit** | 3 | 2 | 1 layer, 5×5 | ×0.5 | "I have ninety seconds" |
| **Grid Survey** | 3 | 2 | up to 3 layers, 8×8 → 10×10 → 10×10 hard | ×1.0 | The default |
| **Deep Shaft** | 2 | 3 | up to 4 layers, 10×10 → 12×12 → bedrock | ×1.8 | "I want the week's answer" |

**Test Pit is the most important one on the list** and the least exciting to
describe. It is the anti-churn valve. The single biggest killer of a daily
habit is the day you have no time, miss it, break the streak and never return.
A sixty-second option means the streak survives a bad Tuesday. It restores the
mural tile like any other method — just pays half and yields less evidence.

**Deep Shaft is where the week is won.** Fewer hearts, bigger boards, but the
only method that reliably reaches the layers that hold the good evidence.

### Why this is on-theme

These are real excavation methods. A test pit, a grid survey and a deep
sounding are three things an actual field archaeologist chooses between, for
exactly these reasons — time, certainty, and depth of information. The game
does not have to invent a fiction; it has to stop ignoring one.

### Interaction with Conditions

The day's `DigCondition` is drawn *first and shown before the choice*. "Site
conditions: fragile mosaic" is information you use to pick your method —
maybe today is not the day for Deep Shaft's two hearts. A condition the player
discovers *after* committing would be a gotcha; shown before, it is the thing
that makes the choice non-obvious.

### Cost

Small. One data class, one picker screen, and threading a heart/hint budget
through `PuzzleViewModel` (see section 9 — `LIFE_BUDGET` is currently a hard
constant in five places).

---

## 4. System Two — Multi-Layer Deep Dig

Today's dig is a **shaft**, not a board. Solve a layer and you may go deeper.
Each layer is older, harder and richer.

```
  ░░░░░░░░  topsoil        5×5   easy     base pay
  ▒▒▒▒▒▒▒▒  occupation     8×8   medium   +pay, +evidence
  ▓▓▓▓▓▓▓▓  destruction   10×10  hard     ++pay, ++evidence
  ████████  foundation    12×12  bedrock  rare, big
```

Rendered as a soil cross-section down the side of the screen, your current
depth marked, artefacts embedded in the strata you've cleared. It is the most
visually distinctive thing in the whole app and it is unmistakably this game.

### The decision that makes it a game

**Hearts do not refill between layers.** Finish a layer with one heart left and
the question is real: bank and walk away, or go down one more?

- **"Backfill and record"** — bank everything. Run over. Safe.
- **"Keep digging"** — next layer, same hearts.

**Busting only costs the current layer.** Everything banked is banked;
everything from the layer you lost on is gone. Run over, no retry.

This is push-your-luck, the oldest and best-tested way to make deterministic
content tense. The nonogram does not change. The *stakes* change, continuously,
and the player sets them.

### The streak is never the stake

Non-negotiable: **solving layer one banks the mural tile and the streak,
automatically and immediately.** Greed can cost you coins, evidence and a
better grade. Greed can never cost you the calendar or the streak.

Without that rule, push-your-luck becomes a punishment for engaging with the
best part of the design, and the correct play becomes "always bank at layer
one" — which deletes the mechanic.

### Time budget

The floor is what matters. Layer one at 5×5 or 8×8 is one to three minutes,
and it is *complete* — tile restored, streak safe, day done. Everything below
is opt-in. The ceiling can be twenty minutes for the person who wants twenty
minutes; the requirement "five minutes, not fifty" is about the floor, and the
floor holds.

### Cost

Medium. A run-level state machine above `PuzzleViewModel`, a between-layers
bank/continue screen, the strata visual, and ~3 puzzles per day instead of 1
(a generator parameter, not a content bill).

---

## 5. System Three — The Weekly Mystery

Monday you find something. You don't know what it is. By Sunday you have to
say what it is, in writing, on a museum plaque, with your name on it.

### The loop

- Each solved layer yields an **evidence card**: a physical observation.
  *"Tesserae are glass, not stone."* *"A coin of Hadrian in the fill."*
  *"Burn layer directly above the floor surface."*
- **Depth buys evidence.** Layer one gives one card. Each layer deeper gives
  another, and the deep cards are the *diagnostic* ones — the shallow cards
  narrow it to three candidates, the deep cards narrow it to one.
- Sunday: **The Attribution.** Four candidate identifications. Pick one.
- Correct → large coin reward, and the artefact enters the Archive with your
  attribution on the plaque.
- Wrong → you still get the artefact. The plaque reads *"attributed in
  error"*, and the correct identification is shown. No coins.

### This is the keystone, and here is why

It is the thing that makes System Two's decision *mean* something. Without the
mystery, "go deeper" buys coins, and coins are abstract. With it, going deeper
buys **information**, and information buys Sunday. A player who took the Test
Pit every day is guessing between four options on Sunday. A player who ran
Deep Shaft on Wednesday and Thursday *knows*.

That is a deduction game sitting on top of a deduction game, and it is the
answer to "a nonogram is a nonogram". The nonogram stopped being the only
thing you are thinking about.

### It also gives the Archive a job

`ArchiveScreen` is currently a read-only list of `note` and `provenance`
strings. Under this design it becomes the evidence board: this week's cards,
the candidates still standing, and a shelf of past attributions including the
ones you got wrong. The screen already exists and already speaks in exactly
this voice. It has simply never been asked to do anything.

### The content problem, and the answer

Hand-writing 7 evidence cards and 4 candidates every week is 570-odd strings a
year. That is not a content plan, it is a resignation letter.

**Build a grammar, not a library.** An artefact archetype is a small set of
axes — material, context, date marker, workmanship, damage — and each axis has
a handful of values with an evidence line attached. A mystery is a point in
that space; the candidates are nearby points; the evidence cards are the axis
readings. Roughly 12 archetypes and 40 evidence lines covers a year with real
variation, and adding one axis multiplies the space rather than adding to it.

DRY applies to prose too. Four hundred bespoke strings that are secretly
permutations of thirty ideas is the same sin as four hundred copy-pasted
functions.

### Cost

Medium code (evidence persistence, the attribution screen, the Archive
rework), medium-to-high content (the grammar is the hard, one-time thinking).

---

## 6. A Thursday, narrated

The design is only good if the minute-to-minute reads well. So:

> Open the app. The Daily Dig card says **"Day 19 · Dust storm"** and shows the
> mural so far — eighteen tiles, two of them cracked and empty from the weekend
> you were away.
>
> Tap in. The week's banner: **"Unidentified vessel, Harbour site."** Three
> evidence cards already pinned. Four candidates; two of them still plausible.
>
> Pick a method. Dust storm means hidden row clues, so Deep Shaft's two hearts
> look expensive — but you need one more diagnostic card before Sunday. You
> take it anyway.
>
> Layer one, 10×10. Solved with both hearts. Tile 19 lights up on the mural.
> Streak safe. Evidence: *"Rim sherd, wheel-thrown."*
>
> Bank, or dig? Dig.
>
> Layer two, 12×12, dust storm biting. One heart gone. Solved.
> Evidence: *"Glaze is tin-opacified."* One candidate just died.
>
> Bedrock below. One heart. The payout is good and the last card would settle
> it. You bank.
>
> Sunday: two candidates, three diagnostic cards, and a decision you can
> actually reason about.

That is a daily puzzle game with a decision in it. Four times, in about six
minutes.

---

## 7. How the three interlock

This is the part worth protecting in review:

- **Strategy** decides how deep you *can* go. (Shaft shape.)
- **Layers** decide how deep you *did* go. (Push-your-luck.)
- **Mystery** decides why you *would*. (Information as the prize.)

Remove any one and the other two sag. Strategy without layers is a
difficulty dropdown. Layers without the mystery are a coin faucet with a
gamble attached. The mystery without layers is a weekly quiz with no way to
earn the answer.

They are also, structurally, the same object three times: a choice, its
consequence, and the thing the consequence was for.

---

## 8. What I would cut, and what I would not

Pedantry time. This is a lot of feature, and YAGNI deserves a hearing.

| Element | Keep? | Reasoning |
|---|---|---|
| Three strategies | **Keep** | Two is a toggle, four is a menu. Three is a choice. |
| Test Pit specifically | **Keep, first** | It is the retention valve. Ship it even if the other two slip. |
| Hearts persisting across layers | **Keep** | This single rule *is* the mechanic. Refilling deletes it. |
| Layer one banks the streak | **Keep, non-negotiable** | Without it the design punishes engagement. |
| Four layers | **Cut to three** | The fourth is a time-sink and a balancing nightmare. Add it later if three proves too short. |
| Bedrock / 12×12 | **Defer** | Board readability at 12×12 on a phone is unproven. Prove it before designing around it. |
| Weekly mystery | **Keep** | It is the keystone. But it is Phase 3 — it needs layers to exist first. |
| Evidence grammar | **Keep** | The alternative is an unbounded writing commitment. |
| Branching narrative / characters | **Cut** | Thin writing is worse than none. Curator voice stays a Phase 4 wrapper. |
| Per-layer conditions | **Cut** | Conditions apply to the *run*. Per-layer stacking is combinatorial unwinnability nobody can test. |
| Two rule-changing conditions at once | **Cut** | Same reason. One rule modifier maximum, ever. |

---

## 9. What the engine actually needs

Concrete, because "it'll be fine" is not an estimate.

| Change | Where | Size |
|---|---|---|
| Variable heart budget | `LIFE_BUDGET = 3` is a `const` read in `PuzzleViewModel` (×3) and as the *total* in `LivesRow` (×2). Must become state carried on `PuzzleUiState` and passed to `LivesRow`. | Small, touches a hot file |
| Hint budget | Currently unbounded; `hintsUsed` is counted but never capped. Needs a ceiling. | Small |
| Run-level state above the board | New `DigRunViewModel` owning layer index, bank, hearts. `PuzzleViewModel` stays per-board. | Medium |
| Non-10×10 boards in the UI | Model is fine. **Board drawing and clue gutters at 5×5 and 12×12 are unverified.** `PuzzleBoardDrawing.kt` is 25KB of careful geometry. | Unknown — **spike this first** |
| Multi-size puzzle generation | `generate.py` already takes `size`. | Trivial |
| Mural + calendar unlock | Per `DAILY-DIG-OPTIONS.md` Phase 1. | Medium |
| Evidence persistence | New save fields: week id, cards held, attribution made. | Small |
| Attribution screen + Archive rework | New screen, rework `ArchiveAndDailyDig.kt`. | Medium |
| Economy rebalance | `CoinEconomy` standing instruction. Multipliers up to ×1.8 and a weekly jackpot change every number in it. | Must not skip |

**The one real unknown is board rendering at other sizes.** Everything else is
work; that is a risk. It should be a half-day spike before any of this is
committed to.

---

## 10. The collision with a decision we already made

Yesterday we locked **"first attempt is final."** That rule and push-your-luck
are in direct tension: bust on layer three and, read literally, the day is
gone forever with no recourse.

That is too harsh, and it would teach players never to dig deep — killing the
mechanic we built the week around. The resolution:

> **"Final" attaches to the day's *grade and tile*, not to the run's bonus
> layers.** Layer one is the attempt, and it is final. Layers below it are a
> gamble whose only stake is what they themselves pay. Busting ends the run
> and keeps everything banked.

So the finality rule survives intact where it mattered — you cannot farm a day
for a better mural tile or a better Field Grade — and the gamble stays a
gamble instead of a trap. Section 12 records this as an amendment.

---

## 11. Revised phasing

Each phase is shippable alone. Each phase is also *cuttable* — if we stop
after any of them, what exists is coherent.

**Phase 0 — Spike.** Render a 5×5 and a 12×12 board. Decide the supported
size range before designing further. Half a day, and it gates everything.

**Phase 1 — The Mural.** As already specified. Single board, single layer, no
strategy picker. The daily is a calendar you fill in.

**Phase 2 — Strategy.** Three methods, variable heart and hint budgets, the
picker screen. Test Pit lands here. Still one layer each — Grid Survey and
Deep Shaft differ only in board size and payout for now.

**Phase 3 — The Shaft.** Multi-layer runs, bank/continue, hearts persisting,
the strata cross-section. Strategy cards gain their real meaning.

**Phase 4 — The Mystery.** Evidence cards, the grammar, the Sunday
attribution, the Archive rework.

**Phase 5 — Conditions and voice.** The five conditions from
`DAILY-DIG-OPTIONS.md`, then curator flavour over the top.

Note the reorder: **conditions moved later.** They are variety, and variety is
worth less than structure. A player with three strategies and a shaft already
has a different Thursday from their Wednesday; conditions on top of a flat
single-board daily would have been papering over the hole that Phases 2 and 3
actually fill.

---

## 12. Amendments to `DAILY-DIG-OPTIONS.md` §6

| Previously decided | Now |
|---|---|
| Replay: first attempt is final | **Amended.** Final applies to the day's tile and grade. Bonus layers are a per-run gamble. See section 10. |
| Conditions at launch (Phase 2), five of them | **Deferred to Phase 5.** Count unchanged. Structure before texture. |
| Monthly Mural is the spine | **Unchanged.** Still the spine; the shaft hangs off it. |
| No timer | **Unchanged, and reinforced.** Push-your-luck supplies the tension a timer would have faked. |
| Art-agnostic mural source | **Unchanged**, and now also applies to evidence: no screen may name an artefact string directly. |

---

## 13. Decisions needed

1. **Scope:** all four phases, or stop after the shaft (Phase 3) and judge the
   mystery on how Phase 3 feels?
2. **Board sizes:** pending the Phase 0 spike — is 5×5 to 10×10 enough, or do
   we want 12×12 bedrock?
3. **Bust penalty:** lose only the busted layer's reward (proposed), or lose
   the whole run's unbanked total including layers you cleared?
4. **Attribution stakes:** wrong answer costs nothing but pride (proposed), or
   should it also cost the week's coin bonus?
5. **Strategy memory:** remember yesterday's choice as the default, or make
   the player pick deliberately every day?
6. **Evidence grammar authorship:** do you want to write the archetype axes,
   or should I draft a first pass for you to edit?

---

## 14. DECIDED — 2026-11-19

Section 13 was put to B and answered. Where this contradicts anything above,
**this section wins.**

| # | Question | Decision |
|---|---|---|
| 1 | Scope | **All five phases.** Phase 0 spike first regardless. |
| 2 | Board sizes | Pending the spike. |
| 3 | Bust penalty | **Lose everything not explicitly banked.** Harsher than proposed. |
| 4 | Attribution | **Costs nothing but pride.** Wrong plaque, no coins, artefact still awarded. |
| 5 | Strategy memory | **Fresh choice every day.** No remembered default. |
| 6 | Evidence grammar | **I draft the axes and lines; B edits the voice.** |

### Decision 3 changes the shaft for the better — read this

"Lose everything not explicitly banked" collapses the between-layers decision
from *incremental banking* into **one repeated question**: stop and take
everything, or continue and risk everything. There is no partial bank.

That is strictly simpler than the per-layer banking in section 4, and it is
the classic press-your-luck shape — the one that is actually fun. Section 4's
"busting only costs the current layer" is **overturned**. Banking is a single
act that ends the run.

```
  layer cleared ──► "Backfill and record"  ──► bank the whole run, run ends
                └─► "Keep digging"         ──► next layer, entire pot at risk
  hearts gone   ──► run ends, unbanked pot lost
```

### The consequence that needs a guard rail

If evidence is part of the unbanked pot, a greedy player can end a day with
**nothing** — and a week of bad luck leaves Sunday's attribution as a blind
guess between four candidates. That is not tension, it is a dead week.

The guard rail follows directly from a rule already locked, so it is a
derivation rather than a new decision:

> **Layer one's output is never in the pot.** Clearing layer one immediately
> and permanently banks the mural tile, the streak, the base coin payout and
> **one evidence card**. Layers two and below contribute to the at-risk pot.

This is the same boundary section 10 already drew for finality: layer one is
*the attempt*, everything below it is *the gamble*. Now both rules sit on the
same line instead of two different ones. Every day therefore yields at least
one evidence card, so Sunday always has something to reason from, and the
harsher bust rule bites exactly where it should — on greed, never on
participation.

### Decision 5 is load-bearing, not friction

Forcing a fresh pick each day means the strategy screen is seen every single
day, which means **the day's condition and the week's evidence state are seen
every single day**. A remembered default would let a player tap straight
through to the board and never once notice the mystery existed. The extra tap
is the feature.

### Still open

- Supported board size range — **blocked on the Phase 0 spike.**
- Whether a bust should still count the day as "played" for the streak.
  Per the guard rail above it must, since layer one already banked it. Noted
  so nobody re-litigates it by accident.
- Economy re-run, Phase 3 and again at Phase 4. A ×1.8 multiplier on an
  at-risk pot is a very different curve from a flat daily payout.

---

## 15. PHASE 0 SPIKE — RESULT: PASS (with one caveat)

Run 2026-11-19 by reading the geometry rather than building a throwaway
screen, because the question turned out to be answerable from the source with
more certainty than a screenshot would have given.

### Verdict

**`PuzzleBoardDrawing.kt` is already fully size-agnostic. No geometry work is
required to support other board sizes.** The 25KB of careful geometry I
flagged as the project's main risk is, on inspection, careful in exactly the
right way.

Evidence:

- `cellSizeFor(available, boardSize, gutters)`, `plaqueSizeFor(...)`,
  `layoutBoard(...)`, `BoardLayout.cellRect`, `BoardLayout.cellAt` — every one
  takes `boardSize: Int` as a parameter. There is **no hard-coded 10** in the
  layout path.
- Clue gutters are **measured from the real clue text** via
  `measureClueGutters` + `TextMeasurer`, not estimated as a multiple of a
  cell. A 5×5 with single-digit clues automatically reserves less gutter; a
  12×12 with three two-digit runs automatically reserves more. Somebody
  already fought this battle (the comment on `ClueGutters` describes losing
  it the first time) and the fix generalises for free.
- `cellAt` bounds-checks against `boardSize`, so touch handling follows.

### The caveat: cell size at 12×12

Cell size is the binding constraint, not layout correctness. Back-of-envelope
on a 360dp-wide phone, with `FrameInnerWidth = 0.924` and `labelMedium` clues:

| Board | Approx. cell | Verdict |
|---|---|---|
| 5×5 | ~62dp | Luxurious |
| 8×8 | ~37dp | Comfortable |
| 10×10 | ~30dp | Today's shipping value |
| 12×12 | ~24dp | **Renderable, but 19% below today and tight for drag-painting** |

Clue text does **not** scale with the board (deliberately — it is a fixed sp
style), so as the board grows the gutter stays the same absolute width while
the cells shrink. 12×12 is where that starts to hurt.

**Recommendation stands: ship 5×5 through 10×10, defer 12×12 bedrock.** That
range covers every layer in the shaft as designed, and the deferral now costs
us nothing because the fourth layer was already cut in section 8.

### Two small defects found en route

Neither blocks anything; both should be fixed when multi-size lands.

1. **`val major = i % 5 == 0`** (line 551) hard-codes the heavy rule to every
   fifth cell. At 10×10 that is correct and at 5×5 it is harmless (rules fall
   on the outer edges only). At 12×12 it rules at 0, 5, 10 and leaves a
   two-cell remainder — not broken, just visibly wrong to anyone who has seen
   a nonogram. The step wants to be a function of `boardSize`, which is a
   two-line change in the one place that currently assumes it.
2. **`cellSizeFor` ends in `.coerceAtLeast(1f)`.** A pathological board size
   therefore renders silently as a smear of one-pixel cells rather than
   failing. Fine as a divide-by-zero guard, wrong as a policy. Multi-size
   support should pair it with a `require`d supported range, in the spirit of
   `Expedition`'s own init-block invariants — this codebase's house style is
   to fail loudly at load rather than render something subtly wrong.

### What this changes in the plan

Phase 0 is **complete and closed**. Section 13's open question 2 is answered:
**supported range 5×5 to 10×10.** Phase 1 may begin without further
investigation, and the "unknown" row in section 9's table is now a known.

---

*Written 2026-11-19. Design and one read-only spike. No file under `app/` has
been modified.*
