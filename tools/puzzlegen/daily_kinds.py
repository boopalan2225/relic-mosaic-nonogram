"""Daily Dig kind builders: the twist for each challenge kind, admitted or refused.

Each builder takes an already-admitted base board and returns the `rules`
payload for the bank, or `None` if this board cannot carry that twist (the
caller draws another). Admission rules follow docs/DAILY-DIG-CHALLENGES.md
section 22 and docs/DAILY-DIG-FIVE-CHALLENGES.md.
"""

from __future__ import annotations

from daily_solver import SIZE, deduce
from nonogram import count_solutions

# Sealed Discovery stages: three bands across the board, opened in order.
BANDS = (range(0, 3), range(3, 7), range(7, 10))
REGION_KEYS = "abc"


def restoration(rng, grid, decided):
    """A sketch of six true and four false claims, every false one on an early-decided cell."""
    early = sorted(cell for cell, found in decided.items() if found == 0)
    if len(early) < 8:
        return None
    for _ in range(50):
        wrong = rng.sample(early, 4)
        right = rng.sample(sorted(set(decided) - set(wrong)), 6)
        sketch = [["."] * SIZE for _ in range(SIZE)]
        for x, y in right:
            sketch[y][x] = "#" if grid[y][x] else "x"
        for x, y in wrong:
            sketch[y][x] = "x" if grid[y][x] else "#"
        if {sketch[y][x] for x, y in wrong} == {"#", "x"}:
            return {"type": "restoration", "sketchRows": ["".join(row) for row in sketch]}
    return None


def sealed(grid, columns, rows, axis):
    """Three bands, each release line decidable using only the cells already open."""

    def band_of(x, y):
        position = y if axis == "row" else x
        return next(i for i, band in enumerate(BANDS) if position in band)

    def resolved(state, index):
        line = state[index] if axis == "row" else [state[y][index] for y in range(SIZE)]
        return None not in line

    clues = rows if axis == "row" else columns
    state, open_bands, releases = None, {0}, []
    for stage in range(len(BANDS)):
        writable = [[band_of(x, y) in open_bands for x in range(SIZE)] for y in range(SIZE)]
        state, _, _ = deduce(columns, rows, writable, state)
        if state is None:
            return None
        if stage == len(BANDS) - 1:
            break
        # Prefer the line nearest the covering: "record the exposed edge".
        trigger = next(
            (i for i in reversed(BANDS[stage]) if clues[i] and resolved(state, i)), None
        )
        if trigger is None:
            return None
        releases.append({"axis": axis, "index": trigger, "region": REGION_KEYS[stage + 1]})
        open_bands.add(stage + 1)
    if state != grid:
        return None
    region_rows = [
        "".join(REGION_KEYS[band_of(x, y)] for x in range(SIZE)) for y in range(SIZE)
    ]
    return {
        "type": "sealed_discovery",
        "regionRows": region_rows,
        "initialOpen": ["a"],
        "releases": releases,
    }


def lost(rng, grid, columns, rows, axis=None):
    """Two or three clues worn away, all on `axis` (drawn at random if not given).

    Losing a row *and* a column leaves the cell where they cross constrained
    by nothing at all, so the board can never be unique -- a hard rule.
    """
    axis = axis or rng.choice(("row", "column"))
    clues = rows if axis == "row" else columns
    lines = [i for i in range(SIZE) if clues[i]]
    for count in (3, 2):
        for _ in range(150):
            hidden = sorted(rng.sample(lines, count))
            hidden_rows = hidden if axis == "row" else []
            hidden_columns = hidden if axis == "column" else []
            solved, _, _ = deduce(
                [None if i in hidden_columns else c for i, c in enumerate(columns)],
                [None if i in hidden_rows else c for i, c in enumerate(rows)],
            )
            if solved == grid:
                return {"type": "lost_records", "hiddenRows": hidden_rows, "hiddenColumns": hidden_columns}
    return None


def mirror():
    """The board is already symmetric and admitted; the twist is just the fold."""
    return {"type": "mirror_relic", "axis": "vertical"}


def _corrupt(clue, rng):
    """A different, still-legal clue for a line: one run changed by one."""
    for _ in range(30):
        runs = list(clue)
        position = rng.randrange(len(runs))
        runs[position] += rng.choice((-1, 1))
        if runs[position] < 1 or sum(runs) + len(runs) - 1 > SIZE:
            continue
        if runs != list(clue):
            return tuple(runs)
    return None


def corrupted(rng, grid, columns, rows, style):
    """One false clue, and a style of tell that lets the player find it by reasoning.

    A run changed by one means the printed row total and column total always
    disagree by exactly one. Every style demands, of the lie itself:

    - the printed clue set has *no* solution, and line deduction alone hits
      the contradiction (so the lie surfaces without any guessing), and
    - exactly one single-clue removal repairs it, back to the true board
      (so the corrupted line is identifiable, never ambiguous).

    Then, per style, what the player is given to catch it with:

    - `twin_ink`: the line prints both readings. Nothing more is needed: the
      false reading is refuted by line logic, the true one is the board.
    - `grand_total`: a seal prints the true total, so the lying *side* is
      known. Every other line on that side must be refutable by line logic
      (doubting it, with the lie still printed, hits a contradiction), so the
      liar is the only line left that can be doubted.
    - `smudged`: the liar and one or two decoys are smudged. Each decoy is
      refutable the same way, so exactly one smudged line is consistent.

    That last test ("doubt this one line, does deduction contradict?") is the
    whole fairness argument: a decoy a player cannot rule out would make the
    heart they pay for a coin flip.
    """
    rows = [tuple(r) for r in rows]
    columns = [tuple(c) for c in columns]
    for _ in range(25):
        axis = rng.choice(("row", "column"))
        index = rng.randrange(SIZE)
        true_clue = (rows if axis == "row" else columns)[index]
        shown = _corrupt(true_clue, rng)
        if shown is None:
            continue
        printed_rows, printed_columns = rows[:], columns[:]
        if axis == "row":
            printed_rows[index] = shown
        else:
            printed_columns[index] = shown
        if count_solutions(printed_columns, printed_rows, SIZE) != 0:
            continue
        if deduce(printed_columns, printed_rows)[0] is not None:
            continue
        repairs = [
            (kind, line)
            for kind in ("row", "column")
            for line in range(SIZE)
            if _repairs(grid, printed_columns, printed_rows, kind, line)
        ]
        if repairs != [(axis, index)]:
            continue
        rules = {
            "type": "corrupted_tablet", "axis": axis, "index": index,
            "shown": list(shown), "style": style,
        }
        refutable = [
            (kind, line)
            for kind in ("row", "column")
            for line in range(SIZE)
            if (kind, line) != (axis, index) and _refuted(printed_columns, printed_rows, kind, line)
        ]
        if style == "twin_ink":
            rules["falseFirst"] = rng.random() < 0.5
            return rules
        if style == "grand_total":
            same_side = [(kind, line) for kind in (axis,) for line in range(SIZE) if line != index]
            if all(pair in refutable for pair in same_side):
                return rules
            continue
        if style == "smudged":
            if not refutable:
                continue
            decoys = rng.sample(refutable, min(len(refutable), 2))
            rules["smudged"] = [
                {"axis": kind, "index": line} for kind, line in sorted(decoys + [(axis, index)])
            ]
            return rules
        raise ValueError(f"unknown corruption style {style}")
    return None


def _refuted(columns, rows, axis, index):
    """Whether doubting one printed clue is refuted by line logic alone.

    Treat that clue as unknown and keep every other clue as printed (the lie
    included). If deduction then contradicts itself, the doubted clue cannot
    be the false one: the lie is somewhere else.
    """
    rows, columns = list(rows), list(columns)
    (rows if axis == "row" else columns)[index] = None
    return deduce(columns, rows)[0] is None


def _repairs(grid, columns, rows, axis, index):
    """Whether dropping one printed clue lets deduction rebuild the true board."""
    rows, columns = list(rows), list(columns)
    (rows if axis == "row" else columns)[index] = None
    solved, _, _ = deduce(columns, rows)
    return solved == grid
