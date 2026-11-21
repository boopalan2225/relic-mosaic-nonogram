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


def lost(rng, grid, columns, rows):
    """Two or three clues worn away, all on one axis.

    Losing a row *and* a column leaves the cell where they cross constrained
    by nothing at all, so the board can never be unique -- a hard rule.
    """
    axis = rng.choice(("row", "column"))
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


def corrupted(rng, grid, columns, rows):
    """One false clue that the player can identify, and nothing else can.

    A run changed by one means the printed row total and column total always
    disagree by exactly one (the player's tell). Admission demands:

    - the printed clue set has *no* solution (the lie must surface), and
    - exactly one single-clue removal repairs it, back to the true board
      (so the corrupted line is identifiable, never ambiguous).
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
        repairs = [
            (kind, line)
            for kind in ("row", "column")
            for line in range(SIZE)
            if _repairs(grid, printed_columns, printed_rows, kind, line)
        ]
        if repairs == [(axis, index)]:
            return {"type": "corrupted_tablet", "axis": axis, "index": index, "shown": list(shown)}
    return None


def _repairs(grid, columns, rows, axis, index):
    """Whether dropping one printed clue lets deduction rebuild the true board."""
    rows, columns = list(rows), list(columns)
    (rows if axis == "row" else columns)[index] = None
    solved, _, _ = deduce(columns, rows)
    return solved == grid
