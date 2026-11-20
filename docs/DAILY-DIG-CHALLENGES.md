# Daily Dig — Challenge Framework & Implementation Brief

Status: **proposed implementation brief; owner review required before Android work.**
Date: 2026-11-20. Revision 2: UI, art-under-grid, input and runtime contracts added.
Companion: [interactive visual reference](daily-dig-reference/index.html).
Read sections 18–25 as implementation contracts as well as the feature overview.
When HTML and this brief disagree, this brief wins; HTML is an illustrative mood/layout reference.

## 1. Product decision and authority

B has explicitly retired the old Daily Dig product direction. The replacement
is driven by interesting daily gameplay, not collection pressure, a mural,
coins, streaks, or precision badges. `DAILY-DIG-V1.md`, `DAILY-DIG-DESIGN.md`
and `DAILY-DIG-OPTIONS.md` are historical input, not requirements for this replacement.
Do not delete those records or unrelated work.

**Promise:** one curated excavation, familiar nonogram skills, a different
problem to think through. Target session: roughly 3–7 minutes, not timed.

The direction is agreed; detailed rules below are recommended defaults, not
claims that B has individually approved every interaction. Review the decision
register before treating this document as a final specification.

## 2. Scope and non-goals

Launch candidates:
- Restoration Day: evaluate an unreliable provisional sketch.
- Sealed Discovery: progressively open covered parts of one board.
- Lost Records: solve from incomplete clue information.
- Colourful reused art, resumable sessions, undo/redo, assistance, completion record.

Not part of this build: mural, streaks, broken seals, timer, leaderboard,
reward multipliers, puzzle combinations, Shikaku, server scheduling, downloadable
packs, a plugin registry, or a scripting language. Do not change expedition rules.

> ## Revision 2 (owner decisions) -- supersedes anything below that disagrees
>
> 1. **Hearts and hints.** Three hearts per visit and two hints per dig, each
>    refillable through the shared rewarded-ad dialog. Ad-granted hints are saved
>    with the session; hearts are per visit, like an expedition board.
> 2. **Wrong marks are corrected, exactly like an expedition board.** A mark the
>    answer disagrees with costs one heart (once per stroke) and is corrected on
>    the spot: a wrong fill becomes a cross, a wrong cross is cleared (never turned
>    into a fill, which would pay the player for being wrong). A drag halts at its
>    first wrong cell. The rule is shared code (`PuzzleSolution.disagrees`,
>    `CellMark.withdrawn`). This **replaces** the earlier "non-correcting board":
>    every mention below of no auto-correction, answer-independent hearts or a
>    non-correcting presentation is superseded. Hints still reason only from
>    visible clues and the player's own marks, and never read the answer.
> 3. **No Undo / Redo.** With wrong marks corrected and touch-again-to-clear, there
>    is nothing left to undo; expeditions have none either. Every undo/redo, history
>    and delta requirement below is dropped, along with the saved undo/redo stacks.
> 4. **Lean screen.** A hero card (kind, hearts, title, story, painting, progress
>    bar), the board, one objective line only where it carries live information
>    (Sealed Discovery), and Fill/Cross beside a Hint pill.
> 5. **Calendar replaces the Discovery journal.** Boards will repeat as the bank
>    cycles, so a list of "discoveries" would show the same panel twice. The
>    completed state now links to a **Dig calendar** instead: a month grid from the
>    day the player joined to today, finished days lit gold, with current streak,
>    best streak and total digs above it. This **reverses** the "no streaks" line in
>    the scope list for Daily Dig only: the streak is *derived* from the completed
>    records (`dailyStreak`), never stored, and still pays no coins. The join day is
>    stamped once at app start (`DailySaveDto.joinedEpochDay`); saves from before it
>    existed fall back to the earliest completed dig, then to today.
> 6. **"How to play" is an "i" button beside Hint.** The header help icon is gone,
>    and so is the short-lived info badge on the kind chip. A round "i" sits on the
>    same toolbar row as Fill / Cross / Hint and opens the how-to dialog. It shares
>    that row on purpose: the board is height-bound, so any extra row (a labelled
>    pill on its own row was tried) shrinks every cell.
> 7. **Developer replay.** Debug builds get a small DEV button beside Settings in the
>    header (Replay / Next / Today in a dialog), drawn over the completion overlay
>    too. Replay restarts the dig on screen from a
>    clean board as a *preview*: nothing is written, so records, calendar and streak
>    are untouched and a second completion cannot count twice.
> 8. **Finished lines cross themselves.** When a visible line's filled squares match its
>    clue (after wrong marks are corrected), its remaining blank squares are crossed
>    automatically, on expeditions too. Crosses never gate completion, so this only
>    removes busywork -- except in Sealed Discovery, where a covering lifts only once
>    its release line is fully resolved (every square filled or crossed): the
>    auto-cross runs *before* that check, and repeats after a release opens new
>    ground. It only ever crosses squares the answer says are empty, skips covered
>    squares, hidden-clue lines and lines with a pencilled Restoration sketch mark,
>    and ignores lines with nothing to fill (so a `0` line is not crossed unasked).

The player enters today's excavation, not a challenge-type picker. Type switches
and stage switches in the HTML are **reference tools only**, not production UI.

## 3. Experience contract

1. Home offers today's situation: an attractive art detail, title, one-line problem.
2. Entry opens the board directly, with a compact narrative and contextual guidance.
3. Board retains familiar Fill/Cross gestures. Undo, redo, hint and help stay available.
4. The twist creates meaningful deductions during play.
5. Completion removes solving furniture and presents the restored colour detail.
6. A record is saved before the reveal; returning shows the same completed result.

No automatic punishment. Missing a day does not reset anything. A started dig
survives midnight and app/process restart. Do not show blank missed-day slots.

## 4. Art direction and reuse

### 4.1 Shared art library, distinct daily compositions

Six full paintings currently ship: `muse_laurel`, `dolphins_courtyard`,
`lotus_nile`, `amphora_olive`, `bowl_stags`, `galley_harbor`.
The proposed release library is ten paintings; four additions are not yet supplied.
Do not fabricate their IDs or count them as available content.

Author a named, deliberately framed region from a source painting. Store its
normalised UV rectangle; do not create duplicate full-resolution exports for each
challenge. A crop must read as a composition at phone size, not an arbitrary map tile.
Reuse is allowed; a repeated crop is not a newly painted artwork.

Target approximately 3–5 good compositions per painting **where the art supports it**.
This is a planning estimate, not a guaranteed 30–50 approved crop bank.
Use existing six paintings for the first three vertical slices; never block them
on the four new paintings.

### 4.2 Presentation

Keep Relic's cream paper, warm stone, serif headings, teal actions and gold rules.
Colour comes primarily from the painting, not rainbow status badges.
Use warm covering materials, legible pencil annotations, and worn clue tablets.
**Default grid rendering is continuous artwork, not flat coloured squares.** Adjacent
filled cells must expose adjacent pieces of one painting. Avoid abstract-looking,
over-zoomed crops; include a recognisable subject. A small framed composition preview
above the board is the proposed visual clarification; it is not yet reflected in HTML.
Keep clues on an opaque, quiet surface. Do not put small numbers over detailed art.
Select square or near-square compositions suitable for a 10×10 board; retain
source aspect ratio and never stretch a painting to force a crop.

The reference uses existing art with provisional crop framing. Its progress states
are illustrative, not approved authored challenge content or final animation assets.

### 4.3 Puzzle and painting are independent

As in expeditions, a binary solution is not an extracted silhouette of the painting.
The clues determine the marks. Colour is restoration feedback, not evidence about
whether a mark is correct. Explain this briefly on first entry.

During play, every filled cell exposes its art window, **including incorrect fills**.
Crosses and unknown cells use distinct opaque treatments. Any pre-exposed decorative
art windows must be independent of the answer and non-interactive, outside the grid.
Never selectively draw only correct marks, pulse only correct cells, or show a
solution-based progress percentage. That would leak the answer.
At completion the whole crop appears, including art under empty cells.

### 4.4 New painting brief

Each of the four new paintings should remain a strong whole composition while
supporting several secondary subjects, distributed colour, varied motif shapes,
and enough source detail for close framing. Do not crowd the art into a sprite sheet.
Confirm usage rights for existing and new paintings before release: current manifest
provenance explicitly says rights records are pending.

## 5. Common nonogram behaviour

Use predominantly 10×10 boards initially. Size is not the difficulty mechanism.
Marks are UNKNOWN, FILLED or CROSSED; user marks persist even when wrong.
Do not call `withMistakesCorrected()` in the new daily flow.
Do not render a wrong mark differently unless the player explicitly requests help.
Undo/redo operates per committed stroke, including edits to provisional sketch marks.
A new action after undo clears the redo branch.

Solved means the filled set exactly equals the unique solution. Crosses remain
optional for ordinary completion. In Sealed Discovery all regions must also be open.
Explicit line resolution for unlocking has an additional rule, defined below.

Do not silently redefine expedition `PuzzleSession` behaviour. Introduce daily policy
at the caller/rule layer; share immutable mark operations and geometry where appropriate.

## 6. Restoration Day

Starting information:
- All clues are visible and trustworthy.
- A small authored mix of correct and incorrect provisional marks is prefilled.
- Both filled and crossed sketch marks may be supplied.
- Every provisional mark is editable; none is authoritative.

The sketch has a pencil/notched-outline treatment distinct from player marks.
Editing a sketch cell changes its provenance to player-authored. Undo restores both
its previous mark and provenance. Clearing it must not silently restore the sketch.
Restart explicitly returns to the original authored sketch, with a confirmation.

Instruction: “Some pencilled marks may be misplaced. Trust the clues.”
Do not reveal the error locations or require a repair-count checklist.
Normal unique solution completion suffices; no separate repair submission action.

Content requirement: reliable clues alone support a fair solve. The intended path
must include examining conflicting sketch claims, not just erasing the sketch first.
Hints must never treat provisional claims as trusted logical premises.

## 7. Sealed Discovery

Starting information:
- All clues visible; covered cells unreadable and non-editable.
- Roughly 2–3 coherent regions open in an authored sequence.
- A visible line marker explains which exposed row/column releases which region.
- The release condition cannot involve cells in the region it releases.

Release condition: all cells of the designated already-accessible line are explicitly
FILLED or CROSSED, and their runs match that line's visible clue. This is a local
clue-consistency check, **not** comparison to the hidden answer. Crosses are required
only for these release lines; contextual copy explains that exception.

Unlocks are permanent once earned. Undo changes marks, not already-opened regions.
Save unlock state together with the action that earns it. Animations may replay
cosmetically, but must not re-award progress. A covered region never intercepts a
stroke in a way that paints inaccessible cells; clip/filter stroke targets by access.

The content path must be completable with the cells available at each stage, without
hidden-answer checks or circular dependencies. Hints may reason about covered cells
from visible clues, but must choose an actionable explanation in the accessible area.

## 8. Lost Records

Hide a small authored set of whole row/column clues. A damaged-clue glyph is not
`0`, an empty list, or a wildcard run. All surviving clues remain trustworthy.

The solution must be unique using only the surviving clues and stated rules.
It must also have an intended human-style deduction path; uniqueness alone is insufficient.
A hidden line initially permits all binary patterns consistent with its known marks,
not just patterns that match its secret original clue.

Players use ordinary marks; no number-entry tool. Restore all lost inscriptions
at completion for the initial version. Do not reveal a missing clue when a player
happens to enter the correct line: that is an answer oracle.
Hints must not access hidden clues as logical constraints.

**Hard rule found during implementation: all lost lines lie on one axis.** If a
row *and* a column are both lost, the cell where they cross is constrained by no
clue, so the board can never be unique. The generator (`tools/puzzlegen/daily.py`)
and the app's loader both reject mixed-axis payloads. Line-solvable 10x10 boards
usually tolerate two or three lost lines on one axis; four rarely survive.

## 9. Assistance and contradictions

Current `nextHint()` consults solution mistakes and assumes every clue is present.
It is not safe to reuse unchanged. Build a player-visible-information deduction context.

Normal hints explain an available deduction using visible clues, access rules and
trusted facts. A sketch is not a trusted fact. Player marks are assumptions, not proof.
When assumptions conflict, explain the visible inconsistency without silently fixing it.
If fair logic cannot identify one bad cell, say so; do not accuse an arbitrary cell.

An optional explicit “Reveal a cell” fallback may use the answer only after the player
asks. Label it as assistance, persist its use neutrally, and never break a reward.
Do not introduce a false claim that the ordinary hint algorithm detects all logical errors.

## 10. Technical boundaries

Prefer concrete, typed components over an extensible-everything framework:

| Component | Responsibility |
|---|---|
| ChallengeDefinition | Stable ID/version, kind, board, source art/crop, copy, configuration |
| ChallengeRules | Initial setup, input eligibility, visible information, transitions |
| DailySession | Marks/provenance, open regions, undo/redo, assistance, lifecycle |
| DailyBoardPresentation | Clues, mark styling, access overlays, focus and semantics |
| DailySchedule | Explicit date-to-challenge mapping with stable historical identity |
| DailyRecord | Persisted completed challenge, date, art reference, assistance metadata |

Use a sealed family of three rule configurations. Do not add a registry or combine
arbitrary mechanics at launch. Future non-nonogram games may share schedule/records,
not the nonogram engine. Keep cohesive files preferably below 600 lines.

### Existing code touchpoints

- `domain/puzzle/BoardStroke.kt`: reuse axis/matching-mark concepts, not its current
  answer-dependent halt policy. Daily strokes must never call `disagrees()` or halt on
  wrong marks. Add an explicit stroke policy or extract answer-independent primitives;
  retain expedition behaviour. Enforce access policy before applying any changes.
- `domain/puzzle/PuzzleSession.kt`: reusable immutable marks and solution completion;
  avoid its correction and solution-based progress for the daily presentation.
- `domain/puzzle/Deduction.kt`: adapt/refactor analysis boundary for visible information;
  keep expedition hint behaviour stable.
- `ui/daily/DailyDigViewModel.kt`: replace artifact-modulo loading and seal flow.
- `ui/daily/DailyBoard.kt`: current solution-gated silhouette renderer is unsuitable;
  replace daily-specific rendering, retain genuine shared primitives.
- `ui/puzzle/PuzzleBoardDrawing.kt`, `BoardGestures.kt`: reuse geometry and interactions.
- `ui/art/ArtPlacement.kt`: reuse continuous source transforms; add crop fitting only
  where needed without changing expedition whole-art rules.
- `data/content/ContentDto.kt`, `ContentRepository.kt`: new versioned daily content boundary.
- `data/save/GameSave.kt`, `SaveRepository.kt`: additive daily session/record storage.
- `ui/RelicNavHost.kt`, Home surfaces: wire today's/resume/completed entry consistently.

Read each current file before editing; some files may already exceed preferred size.
Keep changes local; no commits/pushes unless B requests them.

## 11. Content format

Use bundled, versioned definitions. Store the solution once; derive full clues.
Store clue-visibility metadata separately. Separate reusable art compositions from challenges.
Illustrative shape (not a shipped schema):

```json
{
  "schemaVersion": 1,
  "id": "harbour-sealed-001",
  "contentVersion": 1,
  "kind": "sealed_discovery",
  "title": "Beneath the Harbour Floor",
  "narrative": "Record the exposed edge to loosen the next covering.",
  "compositionId": "harbour-detail-01",
  "solutionRows": ["<10 binary row strings, supplied by authoring>"],
  "rules": {
    "initialRegions": ["edge"],
    "releases": [{"line": {"axis": "row", "index": 0}, "region": "chamber"}]
  }
}
```

The example deliberately omits a real puzzle. Do not copy it into production assets.
A composition contains art ID, named subject, UV bounds and completion note.
Reject unsupported versions, invalid bounds, duplicate IDs and malformed rule data.
Keep old definitions available while saves reference them; never mutate an ID/version's answer.

## 12. Persistence, dates and availability

Persist challenge ID/content version, scheduled date, start/completion timestamps,
marks, provenance, open regions, assistance, and sufficient history to resume undo/redo.
Bound history if necessary without dropping the current valid state.
Save after committed actions. Store completion and journal record atomically/idempotently
before animation. Reopening must never award another completion.

Use local calendar dates for an offline launch; pin the scheduled identity at session
start. Changing timezone/clock must not overwrite another session. Do not claim cheat-proof dates.
Use a schedule mapping rather than `epochDay mod artifactCount`, which changes when the bank grows.
Bundle an explicit dated schedule and a documented stable fallback rotation for beyond
its horizon. Fallback repeats are allowed and must never be represented as unseen content.

Recommendation: retain past released challenges without expiry. A past-digs shelf may
be a later UI slice; do not delete started or completed sessions to enforce “today only”.
Until a shelf exists, provide a clear resume route for any unfinished prior-day session.

## 13. Content production and schedule

First author three vertical slices using existing art, one per kind. Then consider
a launch bank around 28–31 challenges; quantity is provisional until authoring effort is known.
Suggested rhythm: Restoration / Sealed / Lost / Restoration / Sealed / Lost / curated repeat type.
Sunday is an editorial slot, not a fourth mechanic or a promised special event.

Admission requires unique solution under the actual challenge information, a fair
deduction path, valid access sequence, readable crop and a compelling twist-specific moment.
Ordinary nonogram validation alone does not prove any of these new variants.
Target 3–7 minutes through later observed play, not an asserted solver-time conversion.
No tests or validation scripts are to be written/run during the current design phase.

## 14. Implementation sequence (only after design approval)

1. Confirm decision register; author real example boards and approved crops.
2. Introduce typed definitions, rule context, versioning and daily session persistence.
3. Establish non-correcting board rendering, undo/redo and accessible input.
4. Deliver Restoration end-to-end with art reveal and durable completion record.
5. Deliver Lost Records with genuine partial-information deductions.
6. Deliver Sealed Discovery with accessible stage progression and persistent unlocks.
7. Wire Home/resume/history surfaces and explicit schedule.
8. Expand curated bank, finalise art rights and phone-scale presentation.

Compile/manual preview checks are allowed when implementation begins. Automated tests
and a release verification plan are deferred until B asks, per workflow preference.

## 15. UI and accessibility contract

Retain theme tokens and both app themes. HTML shows a light-direction concept only;
it does not approve a dark theme or certify accessibility compliance.
Support large text, screen-reader cell/clue descriptions, logical focus order and
non-colour distinctions for sketch/covered/missing states. Production controls should
meet Android target-size guidance (48dp). Never rely on tiny cells as the only input
method; retain accessible focused-cell marking controls. Respect reduced motion.
Animations must not gate input unnecessarily, cause layout jumps, or lose saved state.
No paid/ad gate is introduced into the daily loop by this brief.

## 16. Review decision register

| Decision | Proposed default | Status |
|---|---|---|
| Product hook | Interesting daily mechanics, not retention rewards | B direction |
| Retire old feature concept | Yes; reuse plumbing only | B direction |
| Three initial types | Restoration, Sealed Discovery, Lost Records | B proposal |
| Art library | Reuse six paintings, grow to ten | B plan; additions pending |
| Daily marks | No auto-correction; undo/redo | Review |
| Restoration | Mixed reliable/unreliable editable sketch marks | Review |
| Unlock rule | Explicit resolved line, clue-consistent; permanent unlocks | Review |
| Lost clues | Whole clues hidden; restore only at completion | Review |
| Art relationship | Continuous painting under grid; independent binary solution | Review |
| Composition preview | Small framed subject preview; not an answer hint | Review |
| Input/accessibility | Section 19 gestures; explicit focused-cell controls | Review |
| Missed days | No expiry; preserve/resume unfinished digs | Review |
| Records | Compact record, no precision badge or mural | Review |
| Launch bank | Approximately one month, subject to production capacity | Review |

## 17. Companion reference boundaries

Open `daily-dig-reference/index.html` locally. It uses relative local art paths,
no external services, no downloaded dependencies and no uploaded project assets.
Tabs change reference examples. Stage buttons show scripted opening/middle/completion
states; they do not execute deductions. Home/board/record views illustrate the journey.
The crop inspector illustrates source reuse. All example titles, crops, clue values,
marks and progression are provisional. No HTML example is certified uniquely solvable.
The Android implementation must use approved authored boards, not copy these visual fixtures.
The current HTML's scattered art windows read too much like plain colours. Do not
copy that weakness: follow the recognisable continuous-art contract in sections 4 and 20.

## 18. UI drafting instructions and navigation

Draft the following in both app themes before production polish: Home card, active
board for each kind, contextual help, hint/contradiction, restart confirmation,
loading, unavailable/error, save failure, reveal and completed record. Include one
small-height phone and large-text layout. Use approved authored boards in final drafts.

### Screen composition (top to bottom)

1. System-safe inset and existing painted mosaic header; Back, Daily Dig nameplate,
   Help. Retain a Settings route without adding a second competing header.
2. Compact challenge-type label, serif daily title, one short narrative sentence.
3. Small framed composition thumbnail and subject label. It previews the same crop,
   not the whole source or solution mask; it must not crowd out the board.
4. Board plaque: column clues above, row clues left, aligned grid and overlays.
5. One contextual status line: sketch guidance, next release condition, or missing
   inscription guidance. Never show solution-based “correct cells” progress.
6. Fill/Cross segmented control; Undo, Redo, Hint; expandable focused-cell actions.
7. Reserved completion/assistance area, with safe bottom inset. Help/restart can live
   in a sheet/overflow; do not squeeze all actions onto one narrow row.

Use existing semantic colours, typography and painted assets. Starting spacing:
16dp screen sides, 8dp related gaps, 16–24dp section gaps, 48dp action targets.
These are drafting constraints, not permission to ignore existing component sizing.
Measure clue gutters from displayed information; missing-clue slots must not disclose
hidden run count through their width/height. Preserve gutter geometry during reveal.
Maintain strong five-cell separators and a stable board rectangle across phases.
At normal text size prioritise a full-width board; at large text/short height allow
surrounding content to scroll while controls remain reachable. Do not shrink clues
below readable type sizes merely to fit a fixed device screenshot.

Home card states: “Explore today's dig”, “Continue today's dig”, “View discovery”.
A separate quiet “Continue earlier dig” route lists unfinished earlier sessions;
selecting today never overwrites them. Daily entry is not a mode chooser.
Back saves/retains committed work and returns to the previous route; no exit penalty.
Journal opens the compact record, newest completion first; completed records are
read-only. Do not introduce replay/reset of completed records in the initial scope.

## 19. Input contract (touch, focus and actions)

- Default mode is Fill on first entry; restore per-session selected mode on resume.
- Tap an accessible cell: selected mark becomes UNKNOWN if already present;
  otherwise replace its current mark with the selected Fill/Cross mark.
- Tap acts on release, not pointer-down. Clue gutters and outside-grid touches do
  not create marks. Tapping a covered cell explains its release condition only.
- Drag starts from the original down cell after touch slop. First dominant movement
  locks row/column; horizontal wins exact ties. Project later positions onto it.
- The origin may replace any mark. Later cells change only if their pre-stroke mark
  equals the origin's pre-stroke mark. Never consult the solution for this rule.
- Interpolate every traversed cell between pointer samples in order; no gaps on fast
  swipes. A cell changes at most once per stroke; reverse dragging does not toggle it.
- Crossing an inaccessible cell ends the paintable segment; no jumping across a seal.
  Out-of-board movement is clamped at the edge; leaving the board adds no new cells.
- No stop-on-mistake, mistake flash, negative sound or answer-dependent haptic.
- Pointer cancellation discards the uncommitted stroke. A second finger cancels
  preview marks and suspends painting until all fingers lift. Do not copy the current
  gesture helper's `onPaintFinish()` behaviour if it commits on a second finger.
- Proposed launch default: no pinch/pan for the 10×10 daily board; multi-touch still
  must not paint. Revisit zoom only if phone accessibility review requires it.
- End of a valid gesture commits one action. Mode change, navigation and app background
  cancel any pending preview first. Never save half a drag as committed work.
- Disable Undo/Redo when their stacks are empty. Each changes one complete stroke;
  hint-applied marks are also one reversible action. Feedback never reveals correctness.
- Focused-cell controls explicitly Set Fill / Set Cross / Clear without toggle
  ambiguity. TalkBack selection does not mark; its named action does. Keyboard/D-pad
  arrows move focus, Enter uses selected mark, and named buttons remain available.
- Describe row/column (one-based to users), current mark, sketch provenance, cover
  state and visible clues. Never speak the solution or missing clue values.
- Restart requires confirmation, resets active marks/provenance/open regions/history
  to authored starting state, and retains assistance history. It never deletes a
  completed record. Help and “Cancel” never mutate the board.

## 20. Rendering and illustration contract

Paint one source artwork through one continuous crop transform, clipped to the board.
For normalised bounds `(u0,v0,u1,v1)`, source crop is those bounds multiplied by source
width/height. For a square board, admit square source-pixel crops (tolerance for
floating-point rounding); reject invalid aspect rather than stretch. Cell `(x,y)`
is the corresponding `1/size` slice of that same transform. Share drawing and
hit-test geometry. Never independently round each cell's source rectangle.

Draw order: plaque/sheet, art windows for all FILLED marks, opaque unknown/cross
surfaces, crosses, sketch hatching, inaccessible-region covers, grid, focus/hint
outlines, clue gutters/trigger indicators. Covered cells always occlude underlying
marks/art. A sketch fill can expose art, but no sketch mark is correctness-coded.
Keep accessibility/low-distraction `solidFillMode` as an opt-in exception: use a single
semantic fill during solving, retain the composition preview and final full-art reveal.
The colourful artwork is the default, not randomly assigned per-cell flat colours.

Local line satisfaction may dim visible clues based only on their run match, not
answer match. Never derive a hidden line's dimming, description or reserved gutter
from secret runs. Clue satisfaction is not proof of global correctness.

Completion beats (initial drafting values, adjust after owner motion review):
settle about 250ms, remove solving overlays/reveal full art about 500ms, hold about
600ms, then show name/note and Done. Lost Records may briefly restore inscriptions
before grid fade. Reduced motion goes directly to full art and caption. Keep the
board/preview geometry stable and no compulsory multi-second wait to leave.
Back during reveal is safe; reopening shows the completed record, not a stuck animation.

## 21. Runtime state, transitions and durability

Use an immutable state flow with phases Loading, Unavailable, RecoverableError,
Playing, SavingCompletion and Completed. Reveal progress is ephemeral presentation,
not authoritative game state. Modal/help/focus state must not be confused with marks.

Single action pipeline: cancel/commit stroke as appropriate → enforce access/input
policy → apply mark and provenance changes → evaluate local releases → check completion
→ persist snapshot (and record if completed) → publish durable state/reveal event.
Serialise actions/writes in the ViewModel/repository; prevent a slow older save from
replacing newer work. Stroke preview may be optimistic, but clearly retain its last
durable base. On write failure retain the last committed base, keep the proposed
change available for Retry, disable further mutations, and offer safe navigation with
an explicit unsaved-work warning. Never display “Recorded” before a successful write.
No-op actions neither add history nor trigger saves/reveals. Finish events are idempotent.

Use `DataStore.updateData` via an additive daily persistence API; do not route new
completion through old featured-plot claim/streak/economy methods. Completion record
and session status belong in one atomic update. Prefer a focused daily save adapter
rather than growing the existing large repository indefinitely. Coroutine reducers
must use current state (`update {}`), never capture a receiver across a suspension.

Observe settings with lifecycle-safe flows, not one-time reads. Cache decoded art by
asset ID using existing caches; load off the UI thread. Memoise board geometry,
clue measurement and source transforms; no solver/content-bank parse in Canvas draw.
Use viewModelScope for jobs and lifecycle-aware state collection in Compose.

## 22. Data contracts and content admission details

Recommended bundled files: daily compositions, challenge definitions, and schedule,
under a separate versioned daily content directory. Final names are implementation
choices; do not overwrite expedition puzzle banks or `daily_harbour.json` in place.
Use explicit wire enum values and zero-based content coordinates; domain types validate
on load. Unknown kinds/versions fail gracefully, not via a blank board or app crash.

Definition fields: schema version, ID, content version, kind, board size, binary rows,
composition ID, localisable title/narrative/help/completion copy, and exactly one typed
rules payload. Composition fields: stable ID, source art ID, normalised crop bounds,
subject/name/note. Schedule fields: date, definition ID/version and schedule version.
Snapshot key: scheduled local date + definition ID/version. Do not key only by art ID.

Restoration payload: unique in-bounds sketch coordinates with FILLED/CROSSED marks;
require a genuine mixture of correct/incorrect claims in authoring metadata. Sealed
payload: regions with unique IDs and non-overlapping cell lists partitioning the board,
initial-open IDs, and releases (visible line → region). Require all regions reachable;
trigger lines must be fully accessible before release. Lost payload: unique hidden
row/column indices; never ship a misleading visible placeholder clue as real data.

Persist marks, sketch provenance, open-region set, mode, assistance log, timestamps,
status and undo/redo deltas. A delta includes before/after marks and provenance, not
just target marks. Open-region discovery is monotonic except explicit Restart; undo
must not remove discoveries. Retain up to 100 recent reversible actions per session
as a proposed bound; dropping older history must not alter current marks. Version saves
and support absent daily fields as empty on upgrade. Completed records retain source
references/copy needed to display even after editorial rotation.

Authoring must reject duplicate IDs/coordinates, nonbinary rows, mismatched dimensions,
invalid UVs, missing assets/rights, conflicting payloads, invalid dates, cycles and
unreachable release paths. For Lost Records, count solutions using surviving clues
only. For Sealed Discovery, establish stage-local deducibility and release safety;
a release must not rely on consulting the answer or mark an inaccessible cell.
For Restoration, do not seed hints with provisional marks as facts. Each challenge
needs a documented opening deduction and twist-specific satisfying moment, not just
a solver-pass number. These are future content admission requirements, not scripts
to implement or run during the present planning phase.

## 23. Error, migration and schedule edge cases

- Missing/malformed today's definition: show a calm unavailable state and Retry;
  retain all sessions. Do not silently substitute a different answer under the same ID.
- Missing art: allow a labelled neutral-board fallback with usable clues and marks;
  retain completion and load the painting later. Do not claim an image has loaded.
- Missing old content version: preserve saved data and show a recoverable message;
  never reinterpret marks against a replacement solution. Bundle referenced versions.
- Invalid saved daily snapshot: quarantine/retain raw data, keep other progress intact,
  and offer an explicit reset of only that unfinished session. Never reset all saves.
- Schedule exhaustion: stable fallback uses a fixed anchor date and ordered versioned
  bank. Updating the bank creates a new future schedule epoch, not a remapping of
  previously assigned dates. Limit “past digs” availability to dates already released;
  clock manipulation is not security-enforced in the offline launch.
- Date/timezone change: pin existing session identity; refresh today's entry on resume
  without ejecting an active puzzle. Store scheduled and actual completion dates separately.
- Process death: restore last durable state, no half stroke, no duplicate record.
  Keep separate sessions for unfinished days; no growing in-memory board collection.
- Legacy state: old silhouette daily has no known durable completion record. Do not
  invent one. Preserve legacy wallet/featured-plot streak data; hide it from this new
  feature instead of deleting unrelated economy history. No coin claims on completion.

## 24. Integration handoff and scope control

Wire content/repository dependencies through AppContainer and existing ViewModel
factories. Reuse existing navigation ownership; add typed daily identity arguments if
needed rather than passing large boards through routes. Daily art reuse never marks
an expedition plot complete or unlocks a paid expedition. Launch daily access is
independent of expedition purchase/progress. Daily screen introduces no ad banner.
Keep all strings in resources/content localisation boundaries; no copy embedded in
Canvas primitives. In RTL, keep puzzle coordinates consistent and explain numbering;
do not accidentally mirror artwork/solution independently of clues.

Prefer new focused domain/rules, daily presentation, and save adapter files. Exact
class/file names are not API commitments; separation of responsibilities is. Follow
small-diff implementation steps, read affected files, and compile after coherent slices
once coding is approved. No Android work, test writing/running, commits or pushes
are authorised by this documentation request.

## 25. Readiness and unresolved inputs

This is the central implementation brief, not a claim that content already exists.
An implementer must not silently decide the Review rows in section 16. Before coding,
B should confirm those defaults or change them; before content launch we also need:
- Three real authored example boards with fair deduction paths.
- Approved recognisable crops and subject labels; improved art-forward visual draft.
- Four additional paintings if ten remains the release commitment, with cleared rights.
- Approved launch-bank size, release start date, and offline fallback content order.
- Phone-scale and dark-theme UI/motion review; HTML alone does not approve these.

All core UI, touch/focus input, rule, rendering, storage, scheduling and failure
contracts are now specified at planning level. Remaining implementation details may
be chosen for code cohesion; new product behaviour or contradictions require updating
this brief rather than being quietly invented. Verification work remains deferred
until B asks; completeness of a document is not proof that an implementation works.
