#!/usr/bin/env python3
"""Generates and verifies the puzzle bank, then writes the content manifest.

    python3 tools/puzzlegen/generate.py                 # vertical slice (M1)
    python3 tools/puzzlegen/generate.py --all           # all six (M3)
    python3 tools/puzzlegen/generate.py muse_laurel     # one expedition

Every puzzle has to clear two independent checks before it ships:

1. **Fair** -- solvable by line-at-a-time deduction alone, no guessing.
2. **Unique** -- exhaustive search finds exactly one solution.

Section 4 insists these be verified separately, and it is right to. Deduction
filling the whole grid does imply uniqueness, so check 2 is redundant *if the
deduction solver is correct*. That "if" is the entire reason check 2 exists:
the two code paths share no logic, so a bug in one does not excuse the other.

Output is deterministic. Puzzle N of expedition E always seeds from the same
string, so regenerating produces an identical bank and content diffs stay
reviewable.
"""

from __future__ import annotations

import argparse
import json
import random
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))

from content import (  # noqa: E402
    BOARD_SIZE,
    CATEGORY_ORDER,
    EXPEDITIONS,
    VERTICAL_SLICE,
    ExpeditionSpec,
    by_id,
)
from nonogram import (  # noqa: E402
    clue_for_line,
    clues_for_grid,
    count_solutions,
    grids_match,
    solve_by_deduction,
)

REPO_ROOT = Path(__file__).resolve().parents[2]
CONTENT_DIR = REPO_ROOT / "app" / "src" / "main" / "assets" / "content"
PUZZLE_DIR = CONTENT_DIR / "puzzles"

MANIFEST_VERSION = 1
MAX_ATTEMPTS = 20000

# Deduction rounds required, by position through the expedition. The first
# plots a player meets should yield quickly; later ones should genuinely ask
# more.
#
# These are ranges, not caps, and that matters. With a cap, a "demanding" plot
# could be satisfied by a two-round puzzle, and the bank would end up uniformly
# easy with a ramp painted on top. Enforcing a minimum makes the label describe
# the puzzle instead of merely hoping.
#
# Thresholds come from measuring 3000 candidate grids: rounds run 2..13, with
# 21% at 2, 61% at 3-4 and 18% at 5 or more. So every band is reachable without
# the generator thrashing.
DIFFICULTY_BANDS = (
    # (position through expedition, min rounds, max rounds, label)
    (0.25, 2, 2, "gentle"),
    (0.60, 3, 4, "steady"),
    (1.00, 5, 99, "demanding"),
)


def band_for(position: float) -> tuple[int, int, str]:
    for threshold, low, high, label in DIFFICULTY_BANDS:
        if position <= threshold:
            return low, high, label
    _, low, high, label = DIFFICULTY_BANDS[-1]
    return low, high, label


def is_interesting(grid: list[list[int]]) -> bool:
    """Rejects shapes that are legal but dull to solve.

    Blank and full lines are free information. A few make a puzzle pleasant;
    a gridful makes it a formality.
    """
    size = len(grid)
    lines = [grid[y] for y in range(size)]
    lines += [[grid[y][x] for y in range(size)] for x in range(size)]

    blank = sum(1 for line in lines if not any(line))
    full = sum(1 for line in lines if all(line))
    if blank > 3 or full > 2:
        return False

    filled = sum(sum(line) for line in grid)
    ratio = filled / (size * size)
    return 0.30 <= ratio <= 0.70


def generate_puzzle(
    puzzle_id: str,
    position: float,
    size: int = BOARD_SIZE,
) -> dict:
    """Finds one puzzle that is interesting, fair and unique."""
    rng = random.Random(f"relic:{puzzle_id}")
    min_rounds, max_rounds, label = band_for(position)

    for attempt in range(1, MAX_ATTEMPTS + 1):
        density = rng.uniform(0.42, 0.62)
        grid = [
            [1 if rng.random() < density else 0 for _ in range(size)]
            for _ in range(size)
        ]

        if not is_interesting(grid):
            continue

        column_clues, row_clues = clues_for_grid(grid)

        solved, rounds = solve_by_deduction(column_clues, row_clues, size)
        if solved is None or any(None in row for row in solved):
            continue
        if not min_rounds <= rounds <= max_rounds:
            continue
        if not grids_match(solved, grid):
            raise AssertionError(
                f"{puzzle_id}: deduction produced a grid that is not the answer. "
                "Clue extraction and the solver disagree -- fix before shipping."
            )

        solutions = count_solutions(column_clues, row_clues, size)
        if solutions != 1:
            # Should be unreachable: full deduction implies uniqueness. Reaching
            # it means one of the two verifiers is wrong, which is exactly what
            # running both is meant to surface.
            raise AssertionError(
                f"{puzzle_id}: deduction solved it, but exhaustive search found "
                f"{solutions} solutions. The verifiers disagree."
            )

        return {
            "id": puzzle_id,
            "rows": ["".join(str(cell) for cell in row) for row in grid],
            "difficulty": label,
            "rounds": rounds,
            "attempts": attempt,
        }

    raise RuntimeError(
        f"{puzzle_id}: no fair, unique puzzle within {MAX_ATTEMPTS} attempts for "
        f"the '{label}' band ({min_rounds}-{max_rounds} rounds). Widen the band "
        "or the density range."
    )


def verify_geometry(spec: ExpeditionSpec) -> None:
    """The aspect gate from section 5, checked before any content is written."""
    deviation = spec.aspect_deviation()
    if deviation > 0.005:
        raise SystemExit(
            f"{spec.id}: artwork {spec.width}x{spec.height} does not match a "
            f"{spec.columns}x{spec.rows} map (off by {deviation * 100:.2f}%). "
            "Patches would not be square. Fix the grid or approve a new crop."
        )
    if not 0 <= spec.starter_column < spec.columns:
        raise SystemExit(f"{spec.id}: starter column is off the map")
    if not 0 <= spec.starter_row < spec.rows:
        raise SystemExit(f"{spec.id}: starter row is off the map")


def build_expedition(spec: ExpeditionSpec) -> tuple[dict, dict]:
    verify_geometry(spec)

    started = time.monotonic()
    puzzles = []
    for index in range(spec.plot_count):
        position = (index + 1) / spec.plot_count
        puzzle = generate_puzzle(f"{spec.id}-p{index:02d}", position)
        puzzles.append(puzzle)
        print(
            f"  plot {index:>2}/{spec.plot_count}  {puzzle['difficulty']:<10}"
            f" {puzzle['rounds']} rounds, {puzzle['attempts']} attempts",
            flush=True,
        )

    elapsed = time.monotonic() - started
    print(f"  {spec.plot_count} puzzles in {elapsed:.1f}s")

    bank = {
        "version": MANIFEST_VERSION,
        "expeditionId": spec.id,
        "boardSize": BOARD_SIZE,
        "puzzles": [
            {"id": p["id"], "rows": p["rows"], "difficulty": p["difficulty"]}
            for p in puzzles
        ],
    }

    entry = {
        "id": spec.id,
        "version": MANIFEST_VERSION,
        "title": spec.title,
        "category": spec.category,
        "art": {
            "id": spec.id,
            "path": f"art/{spec.id}.webp",
            "thumbnailPath": f"art/{spec.id}_thumb.webp",
            "width": spec.width,
            "height": spec.height,
        },
        "mapColumns": spec.columns,
        "mapRows": spec.rows,
        "starterPlot": {"column": spec.starter_column, "row": spec.starter_row},
        "puzzleIds": [p["id"] for p in puzzles],
        "note": spec.note,
        "provenance": "Modern illustration in an ancient style. Rights record pending.",
    }
    return entry, bank


def write_json(path: Path, payload: dict) -> int:
    path.parent.mkdir(parents=True, exist_ok=True)
    text = json.dumps(payload, indent=2, ensure_ascii=False) + "\n"
    path.write_text(text, encoding="utf-8")
    return len(text.encode("utf-8"))


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("expeditions", nargs="*", help="expedition ids to build")
    parser.add_argument("--all", action="store_true", help="build all six")
    args = parser.parse_args()

    if args.all:
        specs = list(EXPEDITIONS)
    elif args.expeditions:
        specs = [by_id(name) for name in args.expeditions]
    else:
        specs = [by_id(name) for name in VERTICAL_SLICE]

    print(f"Building {len(specs)} expedition(s): {', '.join(s.id for s in specs)}\n")

    entries = []
    total_bytes = 0
    total_puzzles = 0
    for spec in specs:
        print(f"{spec.id} ({spec.columns}x{spec.rows}, {spec.plot_count} plots)")
        entry, bank = build_expedition(spec)
        entries.append(entry)
        total_bytes += write_json(PUZZLE_DIR / f"{spec.id}.json", bank)
        total_puzzles += spec.plot_count
        print()

    built = {entry["id"] for entry in entries}
    categories = [
        {
            "id": category,
            "expeditionIds": [e["id"] for e in entries if e["category"] == category],
        }
        for category in CATEGORY_ORDER
        if any(e["category"] == category for e in entries)
    ]

    manifest = {
        "version": MANIFEST_VERSION,
        "boardSize": BOARD_SIZE,
        "categories": categories,
        "expeditions": entries,
    }
    total_bytes += write_json(CONTENT_DIR / "manifest.json", manifest)

    print(f"{total_puzzles} puzzles, {total_bytes:,} bytes of content JSON")
    missing = [spec.id for spec in EXPEDITIONS if spec.id not in built]
    if missing:
        print(f"Not built (no puzzle bank, so not in the manifest): {', '.join(missing)}")


if __name__ == "__main__":
    main()
