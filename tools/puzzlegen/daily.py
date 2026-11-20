"""Daily Dig challenge bank: authors and admits the launch challenges.

Tooling, not shipped code. Writes `app/src/main/assets/content/daily/daily_bank.json`
and refuses to write anything if a single challenge fails admission.

Admission follows docs/DAILY-DIG-CHALLENGES.md section 22. Each board must be
solvable by line deduction from the information the player actually has --
which also proves the solution unique under that information -- and:

- Restoration Day: the clues alone suffice; the sketch mixes true and false
  claims, false ones of both kinds, and every false claim sits on a cell the
  opening pass decides, so the conflict surfaces early rather than at the end.
- Sealed Discovery: each release line is decidable using only the cells open
  at that stage, so no stage ever needs a covered cell marked.
- Lost Records: still fully solvable with the hidden clues removed entirely,
  all of them on one axis (a lost row and a lost column would leave their
  crossing cell unconstrained, so no such board can be unique).

Deterministic: every random choice is seeded from the challenge id, so a rerun
writes the same bank. Usage: `python3 tools/puzzlegen/daily.py`.
"""

from __future__ import annotations

import json
import random
from datetime import date
from pathlib import Path

from generate import is_interesting
from nonogram import _fits, clues_for_grid, count_solutions, placements

SIZE = 10
ROOT = Path(__file__).resolve().parents[2]
OUTPUT = ROOT / "app/src/main/assets/content/daily/daily_bank.json"
MAX_ATTEMPTS = 20_000
BASE_ROUNDS = (3, 6)
SCHEMA_VERSION = 1

# Source sizes, copied from content/manifest.json. Crops are checked against
# them so a "square" crop is square in source pixels, not just in UV space.
ART = {
    "amphora_olive": (1024, 1536),
    "galley_harbor": (1374, 1145),
    "dolphins_courtyard": (1254, 1254),
    "lotus_nile": (1145, 1374),
    "bowl_stags": (1254, 1254),
    "muse_laurel": (1254, 1254),
}

# (id, art, left, top, width-as-u, subject, note). Height is derived so the
# crop is square in source pixels -- the board is square and art never stretches.
COMPOSITIONS = [
    ("olive_harvest", "amphora_olive", 0.186, 0.260, 0.664,
     "The olive harvest", "Two figures gather olives beneath a painted tree."),
    ("amphora_neck", "amphora_olive", 0.117, 0.078, 0.762,
     "Neck and handles", "Lotus buds and a running scroll crown the vessel."),
    ("galley_sail", "galley_harbor", 0.088, 0.047, 0.742,
     "The galley under sail", "Oars out and sail full, bound for the harbour."),
    ("harbour_temple", "galley_harbor", 0.625, 0.141, 0.371,
     "The harbour temple", "Columns and cypress above the harbour wall."),
    ("two_dolphins", "dolphins_courtyard", 0.117, 0.078, 0.781,
     "Two dolphins", "A pair of dolphins leaping through curling waves."),
    ("lotus_offering", "lotus_nile", 0.508, 0.374, 0.410,
     "The lotus offering", "A blue lotus raised above the river."),
    ("queen_profile", "lotus_nile", 0.117, 0.130, 0.547,
     "A royal profile", "A queen in a striped headdress, crowned by a cobra."),
    ("leaping_stags", "bowl_stags", 0.129, 0.078, 0.742,
     "Leaping stags", "Two stags in full stride around a painted bowl."),
    ("laurel_crown", "muse_laurel", 0.176, 0.117, 0.605,
     "The laurel crown", "Golden laurel leaves set in a muse's hair."),
]

CHALLENGES = [
    dict(id="restoration-001", kind="restoration", composition="olive_harvest",
         title="An Uncertain Sketch",
         narrative="The first survey misplaced a few marks. The surviving clues can set it right.",
         completion="The harvest scene, restored from a careless first survey."),
    dict(id="sealed-001", kind="sealed_discovery", composition="galley_sail", axis="row",
         title="Beneath the Harbour Floor",
         narrative="Hardened sediment covers the lower trench. Record the exposed edge to loosen it.",
         completion="Sail and oars, freed from the harbour silt."),
    dict(id="lost-001", kind="lost_records", composition="two_dolphins",
         title="The Salt-Worn Tablet",
         narrative="Salt has erased part of the inscription. The surviving records still tell the whole story.",
         completion="The courtyard dolphins, recovered from a damaged record."),
    dict(id="restoration-002", kind="restoration", composition="leaping_stags",
         title="The Apprentice's Tracing",
         narrative="An apprentice traced this frieze in a hurry. Some strokes are true; some are not.",
         completion="The stags run again, their tracing corrected."),
    dict(id="sealed-002", kind="sealed_discovery", composition="queen_profile", axis="column",
         title="The Buried Chamber",
         narrative="Packed earth hides the far side of the chamber. Clear the exposed edge to open the way.",
         completion="A royal profile, brought out of the dark."),
    dict(id="lost-002", kind="lost_records", composition="laurel_crown",
         title="A Weathered Ledger",
         narrative="Rain wore away several lines of the record. What survives is enough.",
         completion="The laurel crown, its ledger made whole."),
    dict(id="restoration-003", kind="restoration", composition="amphora_neck",
         title="Second Opinions",
         narrative="Two surveyors disagreed about this vessel. Their pencilled marks still sit on the grid.",
         completion="The vessel's crown, settled at last."),
    dict(id="sealed-003", kind="sealed_discovery", composition="harbour_temple", axis="row",
         title="Under the Temple Steps",
         narrative="Fallen stone covers the lower steps. Each recorded course loosens the next.",
         completion="The harbour temple, standing clear of the rubble."),
    dict(id="lost-003", kind="lost_records", composition="lotus_offering",
         title="Fragments of the Lotus Hymn",
         narrative="Only parts of the hymn's tally survive. Follow the crossings to recover the rest.",
         completion="The lotus offering, its hymn recovered."),
]

# Epochs never remap the past: a bank update appends an epoch that starts in
# the future, and every earlier date keeps the challenge it was given.
SCHEDULE = {
    "version": 1,
    "epochs": [{"start": "2026-11-16", "challengeIds": [c["id"] for c in CHALLENGES]}],
}

# Sealed Discovery stages: three bands across the board, opened in order.
BANDS = (range(0, 3), range(3, 7), range(7, 10))
REGION_KEYS = "abc"


def deduce(columns, rows, writable=None, grid=None):
    """Line deduction. A `None` clue is lost and constrains nothing.

    `writable` limits which cells may be decided -- a covered cell stays
    unknown however obvious it is, because the player cannot mark it.
    Returns (grid, rounds, round_each_cell_was_decided) or grid=None on a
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
                    if known[k] is not None or (writable and not writable[y][x]):
                        continue
                    values = {option[k] for option in options}
                    if len(values) == 1:
                        grid[y][x] = values.pop()
                        decided[(x, y)] = rounds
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


def restoration(rng, grid, decided):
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
            return {"sketchRows": ["".join(row) for row in sketch]}
    return None


def sealed(grid, columns, rows, axis):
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
    return {"regionRows": region_rows, "initialOpen": ["a"], "releases": releases}


def lost(rng, grid, columns, rows):
    # All lost lines lie on one axis. Losing a row *and* a column leaves the
    # cell where they cross constrained by nothing at all, so the board can
    # never be unique -- not a tuning problem, a hard rule.
    axis = rng.choice(("row", "column"))
    clues = rows if axis == "row" else columns
    lines = [i for i in range(SIZE) if clues[i]]
    # Prefer three lost lines, accept two.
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
                return {"hiddenRows": hidden_rows, "hiddenColumns": hidden_columns}
    return None


def author(spec: dict) -> dict:
    rng = random.Random(f"relic-daily:{spec['id']}")
    for grid, columns, rows, decided, rounds in candidates(rng):
        if spec["kind"] == "restoration":
            rules = restoration(rng, grid, decided)
        elif spec["kind"] == "sealed_discovery":
            rules = sealed(grid, columns, rows, spec["axis"])
        else:
            rules = lost(rng, grid, columns, rows)
        if rules is None:
            continue
        key = {"restoration": "restoration", "sealed_discovery": "sealed",
               "lost_records": "lost"}[spec["kind"]]
        return {
            "id": spec["id"],
            "contentVersion": 1,
            "kind": spec["kind"],
            "compositionId": spec["composition"],
            "title": spec["title"],
            "narrative": spec["narrative"],
            "completionNote": spec["completion"],
            "rows": ["".join(str(cell) for cell in row) for row in grid],
            "rounds": rounds,
            key: rules,
        }
    raise RuntimeError(f"{spec['id']}: no admissible board")


def composition(entry) -> dict:
    cid, art, left, top, width, subject, note = entry
    source_w, source_h = ART[art]
    height = width * source_w / source_h
    bounds = [round(left, 4), round(top, 4), round(left + width, 4), round(top + height, 4)]
    if not (0 <= bounds[0] < bounds[2] <= 1 and 0 <= bounds[1] < bounds[3] <= 1):
        raise ValueError(f"{cid}: crop {bounds} leaves the artwork")
    return {"id": cid, "artId": art, "crop": bounds, "subject": subject, "note": note}


def main() -> None:
    compositions = [composition(entry) for entry in COMPOSITIONS]
    known = {c["id"] for c in compositions}
    ids = [c["id"] for c in CHALLENGES]
    if len(set(ids)) != len(ids):
        raise ValueError("Duplicate challenge ids")
    for spec in CHALLENGES:
        if spec["composition"] not in known:
            raise ValueError(f"{spec['id']}: unknown composition {spec['composition']}")
    for epoch in SCHEDULE["epochs"]:
        date.fromisoformat(epoch["start"])
        if set(epoch["challengeIds"]) - set(ids):
            raise ValueError("Schedule references an unknown challenge")

    challenges = [author(spec) for spec in CHALLENGES]
    bank = {
        "schemaVersion": SCHEMA_VERSION,
        "boardSize": SIZE,
        "compositions": compositions,
        "challenges": challenges,
        "schedule": SCHEDULE,
    }
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    OUTPUT.write_text(json.dumps(bank, indent=1) + "\n")
    for challenge in challenges:
        print(f"{challenge['id']:<16} {challenge['kind']:<17} rounds={challenge['rounds']}")
    print(f"wrote {OUTPUT.relative_to(ROOT)} ({OUTPUT.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
