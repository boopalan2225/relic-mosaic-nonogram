# Daily Dig variety: Corrupted Tablet styles, all 14 arts, and how many levels never repeat

What was built, how it stays fair, and the numbers. Everything here was checked against the shipped bank and on the emulator; nothing is committed.

## 1. Short version

| | Before | Now |
|---|---|---|
| Digs in the bank | 59 | **289** |
| Days before the schedule repeats | 59 (then it looped over the same 50) | **289** (2026-11-16 to 2027-08-31) |
| Arts the Daily Dig uses | 6 of 14 | **all 14** |
| Crops (framings of an art) | 27 | **59** |
| Ways a day can play (variants) | 5 kinds | **9 variants** |
| Titles repeated | 9 | **0** (289 distinct) |
| Corrupted Tablet | 1 way to lie, sometimes a coin flip | **3 styles, each provably fair** |

Note on "12 arts": the app ships **14** playable arts (`manifest.json`). The Daily Dig now uses all of them. If you meant two of them are not meant for the Daily Dig, say which and they come out by deleting their crops from `daily_content.py`.

## 2. The three Corrupted Tablet styles

A Corrupted Tablet has one false clue. The old version said "find it" and gave a hint that only said the totals disagree. Often that left several lines equally plausible, so a heart was paid for a guess. Each style now gives the player something they can **check**.

Where they live: `domain/daily/DailyCorruption.kt` (rules), `DailyChallenge.kt` (`CorruptionStyle`, `suspects`, `twinReadings`), UI in `DailyBoardView.kt`, `DailySeal.kt`, `DailyReadingDialog.kt`.

### Twin Ink
The suspect line prints **both readings**. The gutter shows a large gold ⇄ in that line's slot, and the status line spells out both ("The clue for row 9 reads "7 1" or "6 1""). Solve the rest of the board; only one reading lets the crossing clues come out right. Tap the marker and pick one.
- Right: free. Wrong: one heart, **and the true clue is restored anyway**, so a wrong pick never leaves the dig stuck.
- Fair because the false reading is refuted by line logic alone (checked at build time).

### Grand Total Seal
A wax-seal medallion in the empty corner prints the **true number of filled squares**. Add up the rows, add up the columns: the side that disagrees with the seal has the false clue (it is always off by exactly one). Tap a clue to accuse it.
- Checked on device: seal 57, rows added to 57, columns to 58, so the columns lie.
- Fair because on the lying side, **every other line is refutable by line logic**. The liar is the only line left standing.

### Suspect Smudges
Two to four clues are smudged (gold, italic, glowing), the false one among them. Every other clue is honest and cannot be accused. Tap the smudged clue you think lies.
- Fair because **each decoy is refutable by line logic**. Exactly one smudged line is consistent with the rest of the board.
- Tapping an honest clue does nothing (verified).

### Rules shared by all three
- **Pencil ground.** The player is told these lines may lie, so marks on them are free: no heart, and no correction. A correction would be a free peek at the answer. Once the lie is found, any wrong pencilled marks are tidied up for free. Verified on device: a wrong fill on a smudged row cost nothing and stayed; accusing the real liar then turned it into a cross, hearts unchanged.
- **One accusation per line.** A wrong accusation costs one heart and clears that line for good ("its ink is honest now"). The same slip cannot be paid for twice and a dig always ends.
- **Nothing leaks.** Hints never reason from a suspect line or from a mark resting on one. Finished lines never auto-cross a suspect line, because crossing only the truly empty squares of a line that matches a false clue would show which squares are filled. Screen readers hear both Twin Ink readings, never one as fact.
- The old "the totals disagree" hint is gone (`DailyHint.TotalsDisagree`, `totalsRevealed`): the seal and the readings replace it.

## 3. Content: all 14 arts

32 new crops, four on each art the bank was not using, framed by eye against the artwork. 59 crops in all (a prime number, so a stride walks every crop before returning to one).

| Art | Crops | Art | Crops |
|---|---|---|---|
| amphora_olive | 5 | astronomer_moon (new) | 4 |
| galley_harbor | 5 | muse_halo (new) | 4 |
| dolphins_courtyard | 4 | crane_moon (new) | 4 |
| lotus_nile | 6 | scholar_study (new) | 4 |
| bowl_stags | 4 | koi_blossoms (new) | 4 |
| muse_laurel | 3 | kaveri_sunset (new) | 4 |
| | | temple_elephants (new) | 4 |
| | | yali_temple (new) | 4 |

## 4. How many levels never repeat

**Shipped: 289 days, nothing repeats.** For all 289 digs: distinct board, distinct title, distinct (crop, kind, variant) pairing. The generator asserts all three and refuses to write the bank otherwise. 

What does come back, honestly: the **picture**. Over 289 days a crop shows 4 to 7 times, never within 7 days of itself (mean gap about 57 days). It always comes with a different twist and a different board.

### Where the ceiling comes from

A level is a **crop** (59) played as a **variant** (9: Restoration 1, Sealed rows/columns 2, Lost rows/columns 2, Mirror 1, Corrupted three styles 3). Boards are not the limit: the generator found 289 admissible ones in 8.5 seconds.

Distinct (crop, variant) pairings available: 59 x 9 = **531**.

The weekly rotation hands each kind every fifth day, so the kind with the fewest pairings sets the limit:

| Kind | Variants | Pairings (59 crops) |
|---|---|---|
| Restoration | 1 | 59 (56 fresh, 3 spent at launch) |
| Mirror Relic | 1 | 59 |
| Sealed Discovery | 2 | 118 |
| Lost Records | 2 | 118 |
| Corrupted Tablet | 3 | 177 |

Restoration and Mirror run dry first: 56 x 5 + 9 launch = **289 days**. That is exactly what shipped.

### What raises it
- **Each new crop = +5 fresh days** (one per kind). 
- **A second variant for both Restoration and Mirror Relic = about 590 days** (the limit moves to 118 x 5). One alone gains nothing, because the other still caps it.
- Ideas for those variants (not built): Mirror Relic folding horizontally (`MirrorAxis` has only `VERTICAL` today, so it needs a second value plus fold drawing), Restoration with a different number of false marks.

## 5. Dev tools

The Daily Dig dev menu was one flat list per kind. With about 60 digs per kind that is unusable, so:
- **Variant chips** under each kind that has more than one: Twin Ink / Grand Seal / Smudges, Rows / Columns, plus "All".
- **Prev / Next / Random work inside the chosen variant**, not the whole kind.
- The header names where you are: "Corrupted Tablet - Twin Ink - 7 of 19".
- "Reveal false clue" understands Twin Ink (picks the true reading) as well as accusations.

## 6. Generator and fairness checks

`tools/puzzlegen/` is restored from git history (it was removed in `017aebb`). Run `python3 tools/puzzlegen/daily.py`; it writes `daily_bank.json` in about 9 seconds and is deterministic per challenge id. Before restoring I confirmed it reproduced the old bank **byte for byte**, so it is the real source of the bank. If you removed it on purpose, delete `tools/` again; the app does not depend on it.

Two independent checks:
1. `daily_kinds.py` admits a dig only if its twist is solvable from what the player sees.
2. `daily_verify.py` then re-proves every Corrupted Tablet from the stored JSON alone. It confirms the lie surfaces by line deduction, that doubting the liar rebuilds the true board, and the style's own claim (seal arithmetic, refutable decoys). All 56 pass.

The launch nine are byte-identical to before. 57 of the old 59 boards are unchanged; `lost-007` and `lost-008` changed because Lost Records now alternates rows and columns deliberately instead of drawing at random. Both are in the epoch that starts 2026-11-25, which has not been served yet.

## 7. Checked on the emulator
Twin Ink: the marker and both readings show, a wrong pick cost one heart and restored the true clue, and a hint worked on a clean line (that hints skip suspect lines is by construction in `DailyHints.kt`, not something I could see on screen). Grand Seal: the seal reads correctly, the arithmetic points at the right side. Smudges: honest clues ignore taps, a wrong accusation costs a heart and clears that line, a right one restores the clue, pencil-ground marks are free and tidied afterwards. Help text is style-specific.

Not done: no unit tests (per your workflow), nothing committed.

## 8. Carrying this into regular games
The reusable pieces are small and have no Daily Dig dependency: the "refutable decoy" admission test, pencil ground, one-accusation-per-line, and the rule that a hint never reasons from a line the player was told may lie. Twin Ink ("two readings, let the board decide") would also work as an occasional twist on a normal level.

## 9. Things to know
- The bank's `style` field is required. An older bank file fails loudly at load.
- Saves are compatible: the new `clearedLines` field defaults to empty, and the old `totalsRevealed` key is ignored.
- Two narratives repeat in the bank (287 distinct of 289). Titles never do.
