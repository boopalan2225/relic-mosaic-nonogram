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

Variety is by construction, not by luck. Each day is a *kind* (the weekly
rotation), a *variant* of that kind (Twin Ink, Grand Total Seal, rows or
columns...) and a *crop* of the artwork, and the bank asserts that no
(crop, kind, variant) is used twice, that no title is used twice, and that
no board is within MIN_DISTANCE cells of another. See
docs/DAILY-DIG-VARIETY.md for what that adds up to.
"""

from __future__ import annotations

import glob
import json
import random
from collections import deque
from datetime import date
from pathlib import Path

import daily_kinds as kinds
from daily_content import (
    ART, COMPLETIONS, COMPOSITIONS, KIND_ORDER, KIND_SLUG, KIND_VARIANTS, LAUNCH_CHALLENGES, NARRATIVES,
    TITLE_PARTS, title_capacity, title_for,
)
from daily_solver import SIZE, candidates, mirror_candidates
from daily_verify import verify_bank

ROOT = Path(__file__).resolve().parents[2]
CONTENT = ROOT / "app/src/main/assets/content"
OUTPUT = CONTENT / "daily/daily_bank.json"
SCHEMA_VERSION = 2

# How many generated days follow the launch nine, and when they begin. The
# launch epoch covers 2026-11-16 .. 2026-11-24 once; a bank update appends an
# epoch that starts in the future, so no date already handed out changes.
#
# 280 = five kinds x 56. Restoration has no variants, so it has the least
# room: 59 crops less the 3 spent at launch leaves 56 fresh ones, and that is
# how many Restoration days (one in five) the bank can hold without repeating
# a crop. Within those 280 days not one (crop, kind, variant) pairing repeats.
# More than that and the kinds with a single variant (Restoration, Mirror
# Relic) run out of fresh crops first -- the ceiling the variety doc explains.
GENERATED_DAYS = 280
LAUNCH_START = "2026-11-16"
GENERATED_START = "2026-11-25"
CROP_STRIDE = 7  # coprime with the crop count, so consecutive days jump across the art
RECENT_CROPS = 6  # a crop does not return within this many days if another is free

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
            rules = kinds.lost(rng, grid, columns, rows, spec.get("axis"))
        elif kind == "mirror_relic":
            rules = kinds.mirror()
        elif kind == "corrupted_tablet":
            rules = kinds.corrupted(rng, grid, columns, rows, spec["style"])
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


def variant_of(rules: dict) -> str | None:
    """How a kind plays: the axis it works on, or the style it lies in. None if it plays one way."""
    kind = rules["type"]
    if kind == "sealed_discovery":
        return rules["releases"][0]["axis"]
    if kind == "lost_records":
        return "row" if rules["hiddenRows"] else "column"
    if kind == "corrupted_tablet":
        return rules["style"]
    return None


def generated_specs(taken: set[tuple[str, str, str | None]], used_titles: set[str]) -> list[dict]:
    """The days after launch: five kinds in rotation, each kind alternating its variants.

    A day's crop is the first one, walking from a strided start, that this
    (kind, variant) has not used yet -- and, while any other is free, not one
    shown in the last RECENT_CROPS days. So a pairing never repeats, and the
    same painting never comes back-to-back.

    `taken` holds the launch digs' (crop, kind, variant); `used_titles` their titles.
    """
    crops = [entry[0] for entry in COMPOSITIONS]
    by_id = {entry[0]: entry for entry in COMPOSITIONS}
    used: dict[tuple[str, str | None], set[str]] = {}
    for crop, kind, variant in taken:
        used.setdefault((kind, variant), set()).add(crop)
    recent: deque[str] = deque(maxlen=RECENT_CROPS)
    title_counter: dict[str, int] = {}
    specs = []
    for day in range(GENERATED_DAYS):
        kind = KIND_ORDER[day % len(KIND_ORDER)]
        nth = day // len(KIND_ORDER)
        options = KIND_VARIANTS.get(kind)
        variant = options[nth % len(options)] if options else None
        # Restoration, Sealed and Lost already own 001-003 from launch.
        number = nth + (4 if kind in ("restoration", "sealed_discovery", "lost_records") else 1)

        start = (day * CROP_STRIDE) % len(crops)
        walk = [crops[(start + step) % len(crops)] for step in range(len(crops))]
        fresh = [crop for crop in walk if crop not in used.setdefault((kind, variant), set())]
        if not fresh:
            raise RuntimeError(f"{kind}/{variant}: every crop already used; shorten GENERATED_DAYS or add crops")
        crop = next((c for c in fresh if c not in recent), fresh[0])
        used[(kind, variant)].add(crop)
        recent.append(crop)

        # A Corrupted Tablet's style has its own vocabulary; everything else keys on the kind.
        key = variant if kind == "corrupted_tablet" else kind
        title = None
        while title is None:
            index = title_counter.get(key, 0)
            if index >= title_capacity(key):
                raise RuntimeError(f"{key}: out of unused titles")
            title_counter[key] = index + 1
            candidate = title_for(key, index)
            if candidate not in used_titles:
                title = candidate
        used_titles.add(title)

        subject = by_id[crop][5]
        lower = subject[0].lower() + subject[1:]
        specs.append(dict(
            id=f"{KIND_SLUG[kind]}-{number:03d}",
            kind=kind,
            composition=crop,
            axis=variant if kind in ("sealed_discovery", "lost_records") else None,
            style=variant if kind == "corrupted_tablet" else None,
            title=title,
            narrative=NARRATIVES[key][(nth + day) % len(NARRATIVES[key])].format(s=lower),
            completion=COMPLETIONS[key][(nth * 2 + day) % len(COMPLETIONS[key])].format(S=subject),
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

    # Launch boards are authored first, ungated: they must stay exactly as shipped.
    launch = LAUNCH_CHALLENGES
    for spec in launch:
        if spec["composition"] not in known_compositions:
            raise ValueError(f"{spec['id']}: unknown composition {spec['composition']}")
    known = regular_boards()
    challenges = [author(spec, known, gated=False) for spec in launch]

    # Their variants are only known once authored (a lost dig's axis is drawn).
    taken = {(c["compositionId"], c["rules"]["type"], variant_of(c["rules"])) for c in challenges}
    generated = generated_specs(taken, {c["title"] for c in challenges})
    challenges += [author(spec, known, gated=True) for spec in generated]

    ids = [c["id"] for c in challenges]
    if len(set(ids)) != len(ids):
        raise ValueError("Duplicate challenge ids")
    titles = [c["title"] for c in challenges]
    if len(set(titles)) != len(titles):
        raise ValueError("Duplicate titles: " + ", ".join(sorted({t for t in titles if titles.count(t) > 1})))
    pairs = [(c["compositionId"], c["rules"]["type"], variant_of(c["rules"])) for c in challenges]
    if len(set(pairs)) != len(pairs):
        raise ValueError("A (crop, kind, variant) pairing repeats")
    verify_bank(challenges)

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

    summary(challenges, compositions)
    print(f"wrote {OUTPUT.relative_to(ROOT)} ({OUTPUT.stat().st_size} bytes)")


def summary(challenges: list[dict], compositions: list[dict]) -> None:
    by_variant: dict[tuple[str, str | None], int] = {}
    for c in challenges:
        key = (c["rules"]["type"], variant_of(c["rules"]))
        by_variant[key] = by_variant.get(key, 0) + 1
    for (kind, variant), count in sorted(by_variant.items(), key=lambda item: (KIND_ORDER.index(item[0][0]), str(item[0][1]))):
        print(f"{kind:<18} {variant or '-':<12} {count:>4}")
    arts_used = {c["artId"] for c in compositions if any(ch["compositionId"] == c["id"] for ch in challenges)}
    print(f"{len(challenges)} challenges over {len(compositions)} crops of {len(arts_used)} arts")


if __name__ == "__main__":
    main()
