"""Nonogram logic: clue extraction, fair solving, and uniqueness counting.

This is tooling, not shipped code. It runs once at content-build time and its
output is a bank of verified puzzles.

## Why this duplicates logic that already exists in Kotlin

`PuzzleSolution.deriveClues()` in the app does clue extraction too. That looks
like duplication, and normally it would be. Here it is the point.

Section 4 of the master guide requires that a puzzle have exactly one solution
*and* be reachable by human-style deduction, and that the two be verified
**separately**. If the generator imported the app's extractor, a bug in it
would be invisible: the generator would produce clues that are wrong in the
same way the app reads them, and every puzzle would pass. Two independent
implementations that have to agree catch precisely that.

The named example is real. The prototype's extractor forgot that a blank
terminates a run, merging [2, 3] into [5]. Clues like that look perfectly
plausible and are quietly unsolvable.

Only the Kotlin version ever ships. The manifest stores solutions, never clues,
so there is exactly one clue implementation in the app.
"""

from __future__ import annotations

from functools import lru_cache

Clue = tuple[int, ...]
Line = tuple[int, ...]


def clue_for_line(line) -> Clue:
    """Run lengths in a line of 0/1 cells.

    A blank closes the current run. So does the end of the line. That is the
    whole rule, and it is the one the prototype got wrong.
    """
    runs: list[int] = []
    current = 0
    for cell in line:
        if cell == 1:
            current += 1
        elif current:
            runs.append(current)
            current = 0
    if current:
        runs.append(current)
    return tuple(runs)


def clues_for_grid(grid: list[list[int]]) -> tuple[list[Clue], list[Clue]]:
    """Returns (column_clues, row_clues), each in index order."""
    size = len(grid)
    rows = [clue_for_line(grid[y]) for y in range(size)]
    columns = [clue_for_line([grid[y][x] for y in range(size)]) for x in range(size)]
    return columns, rows


@lru_cache(maxsize=None)
def placements(clue: Clue, length: int) -> tuple[Line, ...]:
    """Every complete line of `length` cells satisfying `clue`.

    Cached because a 10-cell board only has a few hundred distinct clues, and
    generation asks for the same ones over and over.
    """
    if not clue:
        return ((0,) * length,)

    count = len(clue)
    if sum(clue) + count - 1 > length:
        return ()

    results: list[Line] = []

    def place(index: int, earliest: int, cells: list[int]) -> None:
        if index == count:
            results.append(tuple(cells + [0] * (length - len(cells))))
            return
        # Leave room for this run and every run after it, plus their gaps.
        remaining = sum(clue[index:]) + (count - index - 1)
        for start in range(earliest, length - remaining + 1):
            place(
                index + 1,
                start + clue[index] + 1,
                cells + [0] * (start - len(cells)) + [1] * clue[index],
            )

    place(0, 0, [])
    return tuple(results)


def _fits(candidate: Line, known) -> bool:
    return all(cell is None or cell == value for cell, value in zip(known, candidate))


def solve_by_deduction(
    column_clues: list[Clue],
    row_clues: list[Clue],
    size: int,
) -> tuple[list[list[int | None]] | None, int]:
    """Solves using only line-at-a-time deduction, the way a person does.

    For each line, take every placement still consistent with what is known; any
    cell that holds the same value across all of them is forced, so it can be
    filled in. Repeat until nothing changes.

    Deliberately no guessing and no contradiction search. A puzzle that needs
    "assume this, follow it twelve steps, hit a contradiction, backtrack" is not
    a calm puzzle, and section 1 promises calm.

    Returns (grid, rounds). `rounds` counts only passes that deduced something,
    which is a usable proxy for how much work the puzzle asks of a player. The
    grid may contain None, meaning deduction stalled and a human would have had
    to guess. `None` instead of a grid means the clues contradict each other.
    """
    grid: list[list[int | None]] = [[None] * size for _ in range(size)]
    rounds = 0

    while True:
        changed = False

        for y in range(size):
            known = grid[y]
            options = [p for p in placements(row_clues[y], size) if _fits(p, known)]
            if not options:
                return None, rounds
            for x in range(size):
                if known[x] is None:
                    values = {option[x] for option in options}
                    if len(values) == 1:
                        known[x] = values.pop()
                        changed = True

        for x in range(size):
            known = [grid[y][x] for y in range(size)]
            options = [p for p in placements(column_clues[x], size) if _fits(p, known)]
            if not options:
                return None, rounds
            for y in range(size):
                if grid[y][x] is None:
                    values = {option[y] for option in options}
                    if len(values) == 1:
                        grid[y][x] = values.pop()
                        changed = True

        if not changed:
            return grid, rounds
        rounds += 1


def _column_prefix_viable(prefix: list[int], clue: Clue, length: int) -> bool:
    """Whether a partially filled column could still satisfy its clue.

    The last run in the prefix is still open — more rows may extend it — so it
    is checked as a lower bound rather than an exact match.
    """
    runs: list[int] = []
    open_run = 0
    for cell in prefix:
        if cell == 1:
            open_run += 1
        elif open_run:
            runs.append(open_run)
            open_run = 0

    closed = len(runs)
    if closed > len(clue):
        return False
    if any(runs[i] != clue[i] for i in range(closed)):
        return False

    if open_run:
        if closed >= len(clue) or open_run > clue[closed]:
            return False
        still_needed = (clue[closed] - open_run) + sum(clue[closed + 1:]) + max(
            0, len(clue) - closed - 1
        )
    else:
        still_needed = sum(clue[closed:]) + max(0, len(clue) - closed - 1)

    return still_needed <= length - len(prefix)


def count_solutions(
    column_clues: list[Clue],
    row_clues: list[Clue],
    size: int,
    limit: int = 2,
) -> int:
    """Counts solutions by exhaustive search, stopping at `limit`.

    Completely separate from `solve_by_deduction`, which is the point: section 4
    warns that a line solver stalling does not prove a puzzle is ambiguous. This
    settles ambiguity on its own terms.

    Stops at 2 by default — "more than one" is all the caller needs to know.
    """
    row_options = [placements(row_clues[y], size) for y in range(size)]
    found = 0
    chosen: list[Line] = []

    def descend(y: int) -> None:
        nonlocal found
        if found >= limit:
            return
        if y == size:
            found += 1
            return
        for option in row_options[y]:
            chosen.append(option)
            viable = all(
                _column_prefix_viable(
                    [chosen[r][x] for r in range(len(chosen))], column_clues[x], size
                )
                for x in range(size)
            )
            if viable:
                descend(y + 1)
            chosen.pop()
            if found >= limit:
                return

    descend(0)
    return found


def grids_match(solved: list[list[int | None]], expected: list[list[int]]) -> bool:
    return all(
        solved[y][x] == expected[y][x]
        for y in range(len(expected))
        for x in range(len(expected))
    )
