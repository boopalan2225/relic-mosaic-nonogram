"""Hand-authored pictogram validation for the Daily Dig.

This is tooling, not shipped code. It runs at content-build time over an
assemblage of hand-drawn silhouettes and either passes them or explains,
per pictogram, exactly why not.

## Why this exists separately from `generate.py`

`generate.py` *searches* for puzzles: it rolls random grids until one is fair,
unique and interesting. Nobody cares what the result depicts, and the
expedition boards are explicitly not meant to depict anything.

A Daily Dig pictogram is the opposite. The picture is the point -- it *is* the
artifact the player uncovers -- so the grid is authored by a human and the
tool's job is to *judge* it, never to invent it. Search and judgement are
different jobs with different failure modes, and fusing them would mean a
rejected amphora got quietly replaced by a random blob that happened to pass.

Both lean on the same verifiers in `nonogram.py`. That is deliberate and is
the only duplication-free part of the arrangement: there is exactly one
implementation of "is this nonogram fair and unique", and both callers use it.

## What this does *not* check

Whether the thing looks like an amphora. No tool can, and pretending otherwise
would be the most dangerous kind of green tick. Legibility at thumbnail size
is a human gate, and `--contact-sheet` exists to make that gate quick.

Usage:

    python3 tools/puzzlegen/pictogram.py tools/puzzlegen/assemblages/harbour.txt
    python3 tools/puzzlegen/pictogram.py <file> --contact-sheet
    python3 tools/puzzlegen/pictogram.py <file> --json out.json
"""

from __future__ import annotations

import argparse
import json
import sys
from dataclasses import dataclass, field
from pathlib import Path

from nonogram import clues_for_grid, count_solutions, grids_match, solve_by_deduction

FILLED_CHAR = "#"
EMPTY_CHAR = "."

BOARD_SIZE = 10
"""Daily Dig boards are 10x10, same as every expedition board.

Phase 0 measured the renderer as size-agnostic from 5x5 up, but v1 has one
board a day and no reason to vary it. A second size is a content decision
nobody has asked for yet.
"""

# ---------------------------------------------------------------------------
# Quality bands
#
# These differ from `generate.py`'s `is_interesting`, and the difference is
# the whole reason this file exists rather than a flag on that one.
#
# A *random* grid with four blank lines is dull: the blank lines are free
# information and there is no compensating structure, because there is no
# subject. A *pictogram* with four blank lines is composition -- an object
# does not fill its frame to the edges, and forcing it to would produce
# silhouettes that all look like rectangles.
#
# So the blank-line cap is looser and the fill band reaches lower, while the
# real difficulty gate -- deduction rounds -- is unchanged and does the actual
# work. Rounds measure how much thinking the board asks for, which is the
# thing we care about; fill ratio is only a proxy for it.
# ---------------------------------------------------------------------------

MIN_FILL_RATIO = 0.20
MAX_FILL_RATIO = 0.65

MAX_BLANK_LINES = 6
"""Across all 20 lines (10 rows + 10 columns). An object with clear margin
top and bottom already spends four of these."""

MAX_FULL_LINES = 2

MIN_ROUNDS = 2
MAX_ROUNDS = 12
"""Deduction passes that deduced something. Below 2 the board falls open in
one sweep; above 12 it is a grind rather than a two-to-five-minute dig."""

MIN_DISTANCE = 18
"""Minimum differing cells between any two pictograms in a bank.

The number that answers "many small silhouettes may feel repetitive". Out of
100 cells, two grids 18 apart are visibly different objects; two grids 6
apart are the same object with a dent in it. A human reviewer will not catch
this on the two-hundredth pictogram. Arithmetic does not get tired.
"""

MIN_NEIGHBOUR_DISTANCE = 26
"""Stricter floor for pictograms within `NEIGHBOUR_WINDOW` of each other.

Repetition is felt in *time*, not in the bank. Two similar objects eleven
months apart are a non-event; the same pair on consecutive Tuesdays is the
complaint B raised.
"""

NEIGHBOUR_WINDOW = 14


@dataclass
class Pictogram:
    """One authored artifact: a silhouette plus its catalogue entry."""

    id: str
    name: str
    note: str
    rows: list[str]
    source_line: int

    @property
    def grid(self) -> list[list[int]]:
        return [[1 if c == FILLED_CHAR else 0 for c in row] for row in self.rows]

    @property
    def filled(self) -> int:
        return sum(row.count(FILLED_CHAR) for row in self.rows)


@dataclass
class Report:
    """What the validator concluded about one pictogram."""

    pictogram: Pictogram
    failures: list[str] = field(default_factory=list)
    rounds: int = 0
    fill_ratio: float = 0.0
    nearest: tuple[str, int] | None = None

    @property
    def ok(self) -> bool:
        return not self.failures


# ---------------------------------------------------------------------------
# Parsing
# ---------------------------------------------------------------------------


class AssemblageError(Exception):
    """A malformed assemblage file. Always reported with a line number."""


def parse_assemblage(path: Path) -> tuple[str, list[Pictogram]]:
    """Reads an assemblage file into pictograms.

    The format is plain text on purpose. Artifact names and notes are *prose*,
    and prose gets edited by whoever owns the voice -- which should not require
    knowing Python, JSON comma rules, or how to escape a quote mark.

        site: Harbour Site

        id:   bronze_fish_hook
        name: Bronze fish hook
        note: Barbed, and still sharp enough to catch a thumb.
        ..........
        ...####...
        ( ten rows of 10 )

    Blank lines separate entries. `#` at the start of a line is a comment --
    unambiguous, because a grid row is always exactly 10 characters and a
    comment never is.
    """
    text = path.read_text(encoding="utf-8")
    site = ""
    pictograms: list[Pictogram] = []

    current: dict[str, str] = {}
    rows: list[str] = []
    start_line = 0

    def flush(at_line: int) -> None:
        nonlocal current, rows, start_line
        if not current and not rows:
            return
        missing = [key for key in ("id", "name", "note") if key not in current]
        if missing:
            raise AssemblageError(
                f"{path}:{start_line}: entry is missing {', '.join(missing)}"
            )
        if len(rows) != BOARD_SIZE:
            raise AssemblageError(
                f"{path}:{start_line}: '{current['id']}' has {len(rows)} rows, "
                f"expected {BOARD_SIZE}"
            )
        pictograms.append(
            Pictogram(
                id=current["id"],
                name=current["name"],
                note=current["note"],
                rows=rows,
                source_line=start_line,
            )
        )
        current = {}
        rows = []

    for number, raw in enumerate(text.splitlines(), start=1):
        line = raw.rstrip()
        stripped = line.strip()

        if not stripped:
            flush(number)
            continue
        if stripped.startswith("#") and len(stripped) != BOARD_SIZE:
            continue

        if set(stripped) <= {FILLED_CHAR, EMPTY_CHAR}:
            if len(stripped) != BOARD_SIZE:
                raise AssemblageError(
                    f"{path}:{number}: grid row is {len(stripped)} cells, "
                    f"expected {BOARD_SIZE}"
                )
            if not rows:
                start_line = number
            rows.append(stripped)
            continue

        if ":" not in stripped:
            raise AssemblageError(
                f"{path}:{number}: expected 'key: value' or a row of "
                f"'{FILLED_CHAR}' and '{EMPTY_CHAR}', got {stripped!r}"
            )

        key, _, value = stripped.partition(":")
        key = key.strip().lower()
        value = value.strip()

        if key == "site":
            site = value
            continue
        if key not in ("id", "name", "note"):
            raise AssemblageError(f"{path}:{number}: unknown key {key!r}")
        if rows:
            flush(number)
        if not current:
            start_line = number
        current[key] = value

    flush(len(text.splitlines()) + 1)

    if not site:
        raise AssemblageError(f"{path}: no 'site:' line")
    duplicates = {p.id for p in pictograms if [q.id for q in pictograms].count(p.id) > 1}
    if duplicates:
        raise AssemblageError(f"{path}: duplicate ids: {', '.join(sorted(duplicates))}")

    return site, pictograms


# ---------------------------------------------------------------------------
# Validation
# ---------------------------------------------------------------------------


def distance(a: Pictogram, b: Pictogram) -> int:
    """Cells that differ between two silhouettes. 0 means identical."""
    return sum(
        1
        for row_a, row_b in zip(a.rows, b.rows)
        for cell_a, cell_b in zip(row_a, row_b)
        if cell_a != cell_b
    )


def _line_counts(grid: list[list[int]]) -> tuple[int, int]:
    """(blank lines, full lines) across rows and columns together."""
    size = len(grid)
    lines = [grid[y] for y in range(size)]
    lines += [[grid[y][x] for y in range(size)] for x in range(size)]
    return (
        sum(1 for line in lines if not any(line)),
        sum(1 for line in lines if all(line)),
    )


def validate(pictograms: list[Pictogram]) -> list[Report]:
    """Judges every pictogram, and the bank as a whole.

    Collects *all* failures per pictogram rather than stopping at the first.
    An author fixing one silhouette wants the full list in one pass, not a
    six-round game of whack-a-mole.
    """
    reports = [Report(pictogram=p) for p in pictograms]

    for report in reports:
        picto = report.pictogram
        grid = picto.grid
        size = len(grid)

        report.fill_ratio = picto.filled / (size * size)
        if not MIN_FILL_RATIO <= report.fill_ratio <= MAX_FILL_RATIO:
            report.failures.append(
                f"fill ratio {report.fill_ratio:.2f} outside "
                f"{MIN_FILL_RATIO:.2f}-{MAX_FILL_RATIO:.2f}"
            )

        blank, full = _line_counts(grid)
        if blank > MAX_BLANK_LINES:
            report.failures.append(f"{blank} blank lines, max {MAX_BLANK_LINES}")
        if full > MAX_FULL_LINES:
            report.failures.append(f"{full} full lines, max {MAX_FULL_LINES}")

        column_clues, row_clues = clues_for_grid(grid)

        solved, rounds = solve_by_deduction(column_clues, row_clues, size)
        report.rounds = rounds

        if solved is None:
            report.failures.append("clues contradict each other (solver bug?)")
        elif any(None in row for row in solved):
            unknown = sum(row.count(None) for row in solved)
            report.failures.append(
                f"deduction stalls with {unknown} cells unknown -- needs guessing"
            )
        elif not grids_match(solved, grid):
            # Not a content problem. Two independent implementations have
            # disagreed, which is exactly what running both is for.
            raise AssertionError(
                f"{picto.id}: deduction produced a grid that is not the answer. "
                "Clue extraction and the solver disagree -- fix before shipping."
            )
        elif not MIN_ROUNDS <= rounds <= MAX_ROUNDS:
            report.failures.append(
                f"{rounds} deduction rounds, want {MIN_ROUNDS}-{MAX_ROUNDS}"
            )

        solutions = count_solutions(column_clues, row_clues, size)
        if solutions != 1:
            report.failures.append(
                f"{solutions} solutions found -- a daily must be unambiguous"
            )

    for index, report in enumerate(reports):
        nearest_id, nearest_distance = "", 10_000
        for other_index, other in enumerate(reports):
            if other_index == index:
                continue
            gap = distance(report.pictogram, other.pictogram)
            if gap < nearest_distance:
                nearest_id, nearest_distance = other.pictogram.id, gap

            window = abs(other_index - index) <= NEIGHBOUR_WINDOW
            floor = MIN_NEIGHBOUR_DISTANCE if window else MIN_DISTANCE
            if gap < floor and other_index > index:
                report.failures.append(
                    f"only {gap} cells different from '{other.pictogram.id}' "
                    f"(needs {floor}{' -- within the 14-day window' if window else ''})"
                )

        if nearest_id:
            report.nearest = (nearest_id, nearest_distance)

    return reports


# ---------------------------------------------------------------------------
# Output
# ---------------------------------------------------------------------------


def contact_sheet(pictograms: list[Pictogram], columns: int = 5) -> str:
    """Every silhouette side by side, for the one gate a tool cannot hold.

    Legibility is a human call. Making it a fast human call is the most this
    file can honestly do about it.
    """
    blocks: list[str] = []
    for start in range(0, len(pictograms), columns):
        batch = pictograms[start : start + columns]
        width = BOARD_SIZE * 2 + 2
        blocks.append("  ".join(p.id[: width - 2].ljust(width) for p in batch))
        for y in range(BOARD_SIZE):
            painted = [
                "".join("██" if c == FILLED_CHAR else "  " for c in p.rows[y]).ljust(
                    width
                )
                for p in batch
            ]
            blocks.append("  ".join(painted))
        blocks.append("")
    return "\n".join(blocks)


def report_text(site: str, reports: list[Report]) -> str:
    lines = [f"{site}: {len(reports)} pictograms", ""]
    for report in reports:
        picto = report.pictogram
        mark = "ok  " if report.ok else "FAIL"
        nearest = (
            f"  nearest {report.nearest[0]} @{report.nearest[1]}"
            if report.nearest
            else ""
        )
        lines.append(
            f"  {mark}  {picto.id:<24} "
            f"fill {report.fill_ratio:.2f}  rounds {report.rounds:>2}{nearest}"
        )
        for failure in report.failures:
            lines.append(f"          - {failure}")

    passed = sum(1 for r in reports if r.ok)
    lines += ["", f"{passed}/{len(reports)} passed"]
    return "\n".join(lines)


def to_manifest(site: str, reports: list[Report]) -> dict:
    """The shipping form. Only passing pictograms, because a failing one is
    not a puzzle, it is a draft."""
    return {
        "site": site,
        "artifacts": [
            {
                "id": r.pictogram.id,
                "name": r.pictogram.name,
                "note": r.pictogram.note,
                "rows": [
                    "".join("1" if c == FILLED_CHAR else "0" for c in row)
                    for row in r.pictogram.rows
                ],
                "rounds": r.rounds,
            }
            for r in reports
            if r.ok
        ],
    }


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    parser.add_argument("assemblage", type=Path)
    parser.add_argument(
        "--contact-sheet",
        action="store_true",
        help="print every silhouette for a legibility read",
    )
    parser.add_argument(
        "--json",
        type=Path,
        help="write the passing pictograms to a manifest file",
    )
    args = parser.parse_args()

    try:
        site, pictograms = parse_assemblage(args.assemblage)
    except AssemblageError as error:
        print(error, file=sys.stderr)
        return 2

    if not pictograms:
        print(f"{args.assemblage}: no pictograms found", file=sys.stderr)
        return 2

    reports = validate(pictograms)

    if args.contact_sheet:
        print(contact_sheet(pictograms))

    print(report_text(site, reports))

    failed = [r for r in reports if not r.ok]
    if args.json:
        if failed:
            print(
                f"\nrefusing to write {args.json}: {len(failed)} pictograms failed",
                file=sys.stderr,
            )
            return 1
        args.json.write_text(
            json.dumps(to_manifest(site, reports), indent=2) + "\n", encoding="utf-8"
        )
        print(f"\nwrote {args.json}")

    return 1 if failed else 0


if __name__ == "__main__":
    raise SystemExit(main())
