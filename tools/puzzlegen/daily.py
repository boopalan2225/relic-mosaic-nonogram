"""Daily Dig challenge bank: authors and admits every challenge.

Tooling, not shipped code. Writes `app/src/main/assets/content/daily/daily_bank.json`
(schema v2) and refuses to write anything if a single challenge fails admission.

Five kinds rotate (docs/DAILY-DIG-FIVE-CHALLENGES.md). Each board must be
solvable by line deduction from the information the player actually has --
which also proves the solution unique under that information -- and:

- Restoration Day: the clues alone suffice; the sketch mixes true and false
  claims, false ones of both kinds, each on a cell the opening pass decides.
- Sealed Discovery: each release line is decidable using only the cells open
  at that stage, so no stage ever needs a covered cell marked.
- Lost Records: still fully solvable with the hidden clues removed entirely,
  all of them on one axis.
- Mirror Relic: symmetric, solvable with the mirror rule but *not* without it
  (the right-hand column clues are not printed).
- Corrupted Tablet: the printed clues have no solution, and exactly one
  single-clue removal repairs them back to the true board.

New boards are also kept at least MIN_DISTANCE cells away from every regular
puzzle and every earlier daily board, rotated or mirrored, so no level is a
disguised copy of another.

Deterministic: every random choice is seeded from the challenge id, so a rerun
writes the same bank. The nine launch challenges are never regenerated
differently. Usage: `python3 tools/puzzlegen/daily.py`.
"""

from __future__ import annotations

import glob
import json
import random
from datetime import date
from pathlib import Path

import daily_kinds as kinds
from daily_content import (
    ART, COMPLETIONS, COMPOSITIONS, KIND_ORDER, KIND_SLUG, LAUNCH_CHALLENGES, NARRATIVES, TITLES,
)
from daily_solver import SIZE, candidates, mirror_candidates

ROOT = Path(__file__).resolve().parents[2]
CONTENT = ROOT / "app/src/main/assets/content"
OUTPUT = CONTENT / "daily/daily_bank.json"
SCHEMA_VERSION = 2

# How many generated days follow the launch nine, and when they begin. The
# launch epoch covers 2026-11-16 .. 2026-11-24 once; a bank update appends an
# epoch that starts in the future, so no date already handed out changes.
GENERATED_DAYS = 50
LAUNCH_START = "2026-11-16"
GENERATED_START = "2026-11-25"
CROP_STRIDE = 7  # coprime with the crop count, so consecutive days jump across the art

# Two boards closer than this many cells (of 100) read as the same level.
MIN_DISTANCE = 20


# ---- Board distance -------------------------------------------------------

def _bits(rows) -> int:
    value = 0
    for row in rows:
        for cell in row:
            value = (value << 1) | int(cell)
    return value


def _transforms(grid):
    """The eight rotations and mirror images of a square grid."""
    size = len(grid)
    results = []
    current = [list(row) for row in grid]
    for _ in range(4):
        results.append(current)
        results.append([row[::-1] for row in current])
        current = [[current[size - 1 - x][y] for x in range(size)] for y in range(size)]
    return results


def too_close(grid, known: list[int]) -> bool:
    """Whether `grid`, in any orientation, is within MIN_DISTANCE cells of a known board."""
    variants = {_bits(t) for t in _transforms(grid)}
    return any(bin(v ^ k).count("1") < MIN_DISTANCE for v in variants for k in known)


def regular_boards() -> list[int]:
    boards = []
    for path in sorted(glob.glob(str(CONTENT / "puzzles/*.json"))):
        for puzzle in json.loads(Path(path).read_text())["puzzles"]:
            boards.append(_bits([[c for c in row] for row in puzzle["rows"]]))
    return boards


# ---- Authoring ------------------------------------------------------------

def author(spec: dict, known: list[int], gated: bool) -> dict:
    rng = random.Random(f"relic-daily:{spec['id']}")
    kind = spec["kind"]
    source = mirror_candidates(rng) if kind == "mirror_relic" else candidates(rng)
    for grid, columns, rows, decided, rounds in source:
        if gated and too_close(grid, known):
            continue
        if kind == "restoration":
            rules = kinds.restoration(rng, grid, decided)
        elif kind == "sealed_discovery":
            rules = kinds.sealed(grid, columns, rows, spec["axis"])
        elif kind == "lost_records":
            rules = kinds.lost(rng, grid, columns, rows)
        elif kind == "mirror_relic":
            rules = kinds.mirror()
        elif kind == "corrupted_tablet":
            rules = kinds.corrupted(rng, grid, columns, rows)
        else:
            raise ValueError(f"{spec['id']}: unknown kind {kind}")
        if rules is None:
            continue
        known.append(_bits(grid))
        return {
            "id": spec["id"],
            "contentVersion": 1,
            "compositionId": spec["composition"],
            "title": spec["title"],
            "narrative": spec["narrative"],
            "completionNote": spec["completion"],
            "rows": ["".join(str(cell) for cell in row) for row in grid],
            "rounds": rounds,
            "rules": rules,
        }
    raise RuntimeError(f"{spec['id']}: no admissible board")


def generated_specs() -> list[dict]:
    """The days after launch: five kinds in rotation, each on its own crop."""
    specs = []
    for day in range(GENERATED_DAYS):
        kind = KIND_ORDER[day % len(KIND_ORDER)]
        nth = day // len(KIND_ORDER)
        # Restoration, Sealed and Lost already own 001-003 from launch.
        number = nth + (4 if kind in ("restoration", "sealed_discovery", "lost_records") else 1)
        composition = COMPOSITIONS[(day * CROP_STRIDE) % len(COMPOSITIONS)]
        subject = composition[5]
        lower = subject[0].lower() + subject[1:]
        specs.append(dict(
            id=f"{KIND_SLUG[kind]}-{number:03d}",
            kind=kind,
            composition=composition[0],
            axis="row" if nth % 2 == 0 else "column",
            title=TITLES[kind][nth % len(TITLES[kind])],
            narrative=NARRATIVES[kind][(nth + day) % len(NARRATIVES[kind])].format(s=lower),
            completion=COMPLETIONS[kind][(nth * 2 + day) % len(COMPLETIONS[kind])].format(S=subject),
        ))
    return specs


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
    known_compositions = {c["id"] for c in compositions}
    if len(known_compositions) != len(compositions):
        raise ValueError("Duplicate composition ids")

    launch = LAUNCH_CHALLENGES
    generated = generated_specs()
    specs = launch + generated
    ids = [spec["id"] for spec in specs]
    if len(set(ids)) != len(ids):
        raise ValueError("Duplicate challenge ids")
    for spec in specs:
        if spec["composition"] not in known_compositions:
            raise ValueError(f"{spec['id']}: unknown composition {spec['composition']}")

    # Launch boards are authored first, ungated: they must stay exactly as shipped.
    known = regular_boards()
    challenges = [author(spec, known, gated=False) for spec in launch]
    challenges += [author(spec, known, gated=True) for spec in generated]

    bank = {
        "schemaVersion": SCHEMA_VERSION,
        "boardSize": SIZE,
        "compositions": compositions,
        "challenges": challenges,
        "schedule": {
            "version": 1,
            "epochs": [
                {"start": LAUNCH_START, "challengeIds": [spec["id"] for spec in launch]},
                {"start": GENERATED_START, "challengeIds": [spec["id"] for spec in generated]},
            ],
        },
    }
    date.fromisoformat(LAUNCH_START)
    date.fromisoformat(GENERATED_START)
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    OUTPUT.write_text(json.dumps(bank, indent=1) + "\n")

    for kind in KIND_ORDER:
        count = sum(1 for c in challenges if c["rules"]["type"] == kind)
        print(f"{kind:<18} {count:>3} challenges")
    print(f"{len(challenges)} challenges, {len(compositions)} crops")
    print(f"wrote {OUTPUT.relative_to(ROOT)} ({OUTPUT.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
