"""Daily Dig bank verification: re-proves every Corrupted Tablet's fairness from the stored bank.

Tooling, not shipped code. `daily_kinds.py` admits a challenge; this module
re-derives the same claims from nothing but the JSON that will ship (the
board's rows and the `rules` payload), the way `generate.py` checks fairness
and uniqueness separately: the two paths share no admission logic, so a bug
in one cannot excuse the other.

What it proves for every Corrupted Tablet, whatever its style:

- the false clue really differs from the true one and still fits a line;
- with the false clue printed, line deduction alone reaches a contradiction
  (the lie surfaces by reasoning, not by luck), and no solution exists;
- treating the false line as unknown rebuilds the true board by deduction.

and, per style, the thing the player is handed to catch it with:

- Grand Total: the rows and the columns add up to the seal's number on the
  honest side and to one more or fewer on the lying side; and doubting any
  other line on the lying side contradicts.
- Suspect Smudges: the smudged set holds the liar and at least one decoy, and
  doubting any decoy contradicts, so exactly one smudged line is consistent.
"""

from __future__ import annotations

from daily_solver import SIZE, deduce
from nonogram import clues_for_grid, count_solutions


def verify_bank(challenges: list[dict]) -> None:
    checked = 0
    for challenge in challenges:
        if challenge["rules"]["type"] == "corrupted_tablet":
            _verify_corrupted(challenge)
            checked += 1
    print(f"verified {checked} corrupted tablets")


def _doubt(columns, rows, axis, index):
    """The printed clues with one line treated as unknown."""
    rows, columns = list(rows), list(columns)
    (rows if axis == "row" else columns)[index] = None
    return columns, rows


def _verify_corrupted(challenge: dict) -> None:
    ident = challenge["id"]
    rules = challenge["rules"]
    grid = [[int(ch) for ch in row] for row in challenge["rows"]]
    columns, rows = clues_for_grid(grid)
    rows = [tuple(r) for r in rows]
    columns = [tuple(c) for c in columns]
    axis, index, shown = rules["axis"], rules["index"], tuple(rules["shown"])

    true_clue = (rows if axis == "row" else columns)[index]
    _require(shown != true_clue, ident, "the false clue equals the true one")
    _require(all(run >= 1 for run in shown) and sum(shown) + len(shown) - 1 <= SIZE, ident,
             "the false clue cannot fit a line")

    printed_rows, printed_columns = rows[:], columns[:]
    (printed_rows if axis == "row" else printed_columns)[index] = shown

    _require(deduce(printed_columns, printed_rows)[0] is None, ident,
             "line deduction does not contradict the printed clues")
    _require(count_solutions(printed_columns, printed_rows, SIZE) == 0, ident,
             "the printed clues have a solution")
    rebuilt, _, _ = deduce(*_doubt(printed_columns, printed_rows, axis, index))
    _require(rebuilt == grid, ident, "doubting the false line does not rebuild the true board")

    def refuted(other_axis: str, other_index: int) -> bool:
        return deduce(*_doubt(printed_columns, printed_rows, other_axis, other_index))[0] is None

    style = rules["style"]
    if style == "twin_ink":
        _require(isinstance(rules.get("falseFirst"), bool), ident, "twin ink needs falseFirst")
        _require(not rules.get("smudged"), ident, "twin ink must not smudge lines")
    elif style == "grand_total":
        seal = sum(sum(clue) for clue in rows)
        _require(seal == sum(sum(clue) for clue in columns), ident, "the true clues disagree with themselves")
        printed_totals = {
            "row": sum(sum(clue) for clue in printed_rows),
            "column": sum(sum(clue) for clue in printed_columns),
        }
        honest = "column" if axis == "row" else "row"
        _require(printed_totals[honest] == seal, ident, "the honest side does not match the seal")
        _require(abs(printed_totals[axis] - seal) == 1, ident, "the lying side is not off by exactly one")
        for other in range(SIZE):
            if other != index:
                _require(refuted(axis, other), ident, f"{axis} {other} cannot be ruled out on the lying side")
    elif style == "smudged":
        smudged = {(line["axis"], line["index"]) for line in rules["smudged"]}
        _require(len(smudged) == len(rules["smudged"]), ident, "a smudged line is listed twice")
        _require((axis, index) in smudged, ident, "the false line is not smudged")
        _require(2 <= len(smudged) <= 4, ident, "smudging outside 2-4 lines")
        for other_axis, other_index in smudged - {(axis, index)}:
            _require(refuted(other_axis, other_index), ident,
                     f"decoy {other_axis} {other_index} cannot be ruled out")
    else:
        raise AssertionError(f"{ident}: unknown corruption style {style}")


def _require(condition: bool, ident: str, message: str) -> None:
    if not condition:
        raise AssertionError(f"{ident}: {message}")
