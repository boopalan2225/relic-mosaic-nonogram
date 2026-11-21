"""Daily Dig solver helpers: line deduction and the board candidates.

Shared by the kind builders in `daily_kinds.py` and the bank assembly in
`daily.py`. Tooling, not shipped code.
"""

from __future__ import annotations

import random

from generate import is_interesting
from nonogram import _fits, clues_for_grid, count_solutions, placements

SIZE = 10
MAX_ATTEMPTS = 20_000
BASE_ROUNDS = (3, 6)
# Symmetric boards decide two cells per deduction, so they finish a little sooner.
MIRROR_ROUNDS = (2, 7)
HALF = SIZE // 2


def deduce(columns, rows, writable=None, grid=None, mirror=False):
    """Line deduction. A `None` clue is lost and constrains nothing.

    `writable` limits which cells may be decided -- a covered cell stays
    unknown however obvious it is, because the player cannot mark it.
    `mirror` is the Mirror Relic rule: a cell and its left-right twin always
    carry the same mark, so deciding one decides both (exactly what the app's
    board does when the player marks either).

    Returns (grid, rounds, round_each_cell_was_decided), or grid=None on a
    contradiction.
    """
    grid = [row[:] for row in grid] if grid else [[None] * SIZE for _ in range(SIZE)]
    decided: dict[tuple[int, int], int] = {}
    rounds = 0
    while True:
        changed = False
        for horizontal in (True, False):
            for index in range(SIZE):
                clue = rows[index] if horizontal else columns[index]
                if clue is None:
                    continue
                cells = [(k, index) if horizontal else (index, k) for k in range(SIZE)]
                known = [grid[y][x] for x, y in cells]
                options = [p for p in placements(clue, SIZE) if _fits(p, known)]
                if not options:
                    return None, rounds, decided
                for k, (x, y) in enumerate(cells):
                    if grid[y][x] is not None or (writable and not writable[y][x]):
                        continue
                    values = {option[k] for option in options}
                    if len(values) == 1:
                        value = values.pop()
                        grid[y][x] = value
                        decided[(x, y)] = rounds
                        if mirror and grid[y][SIZE - 1 - x] is None:
                            grid[y][SIZE - 1 - x] = value
                            decided[(SIZE - 1 - x, y)] = rounds
                        changed = True
        if not changed:
            return grid, rounds, decided
        rounds += 1


def candidates(rng: random.Random):
    """Base boards: interesting, fully deducible, unique, moderately demanding."""
    for _ in range(MAX_ATTEMPTS):
        density = rng.uniform(0.45, 0.60)
        grid = [[1 if rng.random() < density else 0 for _ in range(SIZE)] for _ in range(SIZE)]
        if not is_interesting(grid):
            continue
        columns, rows = clues_for_grid(grid)
        solved, rounds, decided = deduce(columns, rows)
        if solved != grid or not BASE_ROUNDS[0] <= rounds <= BASE_ROUNDS[1]:
            continue
        if count_solutions(columns, rows, SIZE) != 1:
            raise AssertionError("Deduction solved a board exhaustive search calls ambiguous")
        yield grid, columns, rows, decided, rounds
    raise RuntimeError("No admissible base board within the attempt budget")


def mirror_clues(columns):
    """Column clues of a Mirror Relic as printed: the far half is implied, so blank."""
    return [clue if x < HALF else None for x, clue in enumerate(columns)]


def mirror_candidates(rng: random.Random):
    """Symmetric boards that are solvable *only because of* the mirror rule.

    The printed clues are every row clue plus the left five column clues. A
    board qualifies when deduction with the mirror rule fills it, and plain
    deduction (no mirror) cannot -- otherwise the rule would be decoration.
    """
    for _ in range(MAX_ATTEMPTS):
        density = rng.uniform(0.45, 0.60)
        half = [[1 if rng.random() < density else 0 for _ in range(HALF)] for _ in range(SIZE)]
        grid = [row + row[::-1] for row in half]
        if not is_interesting(grid):
            continue
        columns, rows = clues_for_grid(grid)
        printed = mirror_clues(columns)
        solved, rounds, decided = deduce(printed, rows, mirror=True)
        if solved != grid or not MIRROR_ROUNDS[0] <= rounds <= MIRROR_ROUNDS[1]:
            continue
        plain, _, _ = deduce(printed, rows)
        if plain == grid:
            continue
        yield grid, columns, rows, decided, rounds
    raise RuntimeError("No admissible mirror board within the attempt budget")
