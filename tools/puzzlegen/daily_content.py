"""Daily Dig content: crops, hand-written launch challenges and story templates.

Tooling, not shipped code. Everything a person authors lives here; the
solving and admission live in `daily_kinds.py` / `daily_solver.py`, and the
assembly in `daily.py`.
"""

from __future__ import annotations

# Source sizes, copied from content/manifest.json. Crops are checked against
# them so a "square" crop is square in source pixels, not just in UV space.
ART = {
    "amphora_olive": (1024, 1536),
    "galley_harbor": (1374, 1145),
    "dolphins_courtyard": (1254, 1254),
    "lotus_nile": (1145, 1374),
    "bowl_stags": (1254, 1254),
    "muse_laurel": (1254, 1254),
    # The other eight arts the app ships, added so the Daily Dig uses all fourteen.
    "astronomer_moon": (1254, 1254),
    "muse_halo": (1254, 1254),
    "crane_moon": (1254, 1254),
    "scholar_study": (1254, 1254),
    "koi_blossoms": (1254, 1254),
    "kaveri_sunset": (1254, 1254),
    "temple_elephants": (1254, 1254),
    "yali_temple": (1254, 1254),
}

# (id, art, left, top, width-as-u, subject, note). Height is derived so the
# crop is square in source pixels -- the board is square and art never stretches.
#
# 27 crops. The count is deliberately not a multiple of 5 (the number of
# kinds) or 3: crop and kind would otherwise lock together, so a given
# painting would always come with the same twist.
#
# 32 more follow, four on each art the first 27 left out, framed by eye
# against the artwork itself. 59 in all, which is prime: any stride walks
# through every crop before it returns to one.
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
    # Added with the five-type rotation.
    ("muse_profile", "muse_laurel", 0.45, 0.22, 0.40,
     "A quiet profile", "A muse in profile, her gaze fixed ahead."),
    ("muse_brooch", "muse_laurel", 0.12, 0.58, 0.40,
     "The golden brooch", "A gold brooch pins a red mantle at the shoulder."),
    ("dolphin_leap", "dolphins_courtyard", 0.28, 0.05, 0.60,
     "The leaping dolphin", "A dolphin arcs high over the waves."),
    ("dolphin_surf", "dolphins_courtyard", 0.28, 0.38, 0.60,
     "A dolphin in the surf", "A second dolphin rides the curling surf."),
    ("dolphin_shell", "dolphins_courtyard", 0.33, 0.62, 0.34,
     "The scallop shell", "A shell rests among the breaking waves."),
    ("stag_first", "bowl_stags", 0.10, 0.26, 0.42,
     "The first stag", "A stag bounds past the olive branches."),
    ("stag_second", "bowl_stags", 0.46, 0.26, 0.42,
     "The second stag", "Its companion leaps close behind."),
    ("bowl_foot", "bowl_stags", 0.28, 0.50, 0.44,
     "The palmette foot", "Palmettes fan out above the foot of the bowl."),
    ("galley_cargo", "galley_harbor", 0.15, 0.42, 0.40,
     "Cargo and oars", "Amphorae ride the deck above a row of oars."),
    ("galley_eye", "galley_harbor", 0.66, 0.40, 0.30,
     "The watching eye", "A painted eye guards the prow."),
    ("galley_pennant", "galley_harbor", 0.25, 0.10, 0.28,
     "The red pennant", "A red pennant snaps above a full sail."),
    ("lotus_collar", "lotus_nile", 0.07, 0.50, 0.50,
     "The broad collar", "Bands of blue and gold fall across her shoulders."),
    ("lotus_ibis", "lotus_nile", 0.62, 0.55, 0.30,
     "The white ibis", "An ibis wades among the reeds."),
    ("lotus_bird_sun", "lotus_nile", 0.54, 0.07, 0.35,
     "The bird and the sun", "A bird crosses the sun above the river."),
    ("lotus_temple", "lotus_nile", 0.55, 0.17, 0.42,
     "The river temple", "Palms and a temple stand beyond the water."),
    ("olive_picker", "amphora_olive", 0.17, 0.36, 0.45,
     "The olive picker", "A harvester reaches up into the branches."),
    ("olive_basket", "amphora_olive", 0.47, 0.40, 0.36,
     "The basket of olives", "A second harvester gathers the fallen fruit."),
    ("amphora_foot", "amphora_olive", 0.22, 0.62, 0.55,
     "The palmette foot", "Palmettes ring the foot of the vessel."),
    # ---- The astronomer's balcony ----
    ("astro_gaze", "astronomer_moon", 0.10, 0.20, 0.36,
     "The astronomer's gaze", "A scholar rests his chin and studies the night sky."),
    ("astro_armillary", "astronomer_moon", 0.58, 0.24, 0.40,
     "The armillary sphere", "Bronze rings turn about a golden axis."),
    ("astro_moon", "astronomer_moon", 0.42, 0.02, 0.50,
     "The moon and the constellations", "Lines of stars cross the sky above the hills."),
    ("astro_book", "astronomer_moon", 0.50, 0.54, 0.45,
     "The star book", "A chart of the heavens lies open beside a running glass."),
    # ---- The muse in her halo ----
    ("halo_profile", "muse_halo", 0.46, 0.16, 0.40,
     "The muse in profile", "A muse gazes upward, framed by a blue halo."),
    ("halo_wreath", "muse_halo", 0.22, 0.08, 0.46,
     "The laurel wreath", "Gold leaves crown her flowing curls."),
    ("halo_meander", "muse_halo", 0.02, 0.02, 0.38,
     "The meander border", "A Greek key winds around the medallion."),
    ("halo_olive", "muse_halo", 0.60, 0.44, 0.38,
     "The olive sprig", "Dark olives ripen on a leafy branch."),
    # ---- The crane and the moon ----
    ("crane_gaze", "crane_moon", 0.28, 0.10, 0.40,
     "The crane's gaze", "A red-crowned crane lifts its head toward the moon."),
    ("crane_blossoms", "crane_moon", 0.02, 0.02, 0.45,
     "The plum blossoms", "Red and white blossoms crowd a twisting branch."),
    ("crane_fullmoon", "crane_moon", 0.56, 0.02, 0.42,
     "The golden moon", "A full moon hangs above drifting cloud bands."),
    ("crane_peak", "crane_moon", 0.45, 0.44, 0.52,
     "The snow peak", "A white-capped peak mirrors in the moonlit lake."),
    # ---- The scholar's study ----
    ("scholar_face", "scholar_study", 0.17, 0.08, 0.42,
     "The scholar", "A scholar reads, deep in thought."),
    ("scholar_lantern", "scholar_study", 0.60, 0.02, 0.40,
     "The bamboo lantern", "A glowing lantern is painted with bamboo leaves."),
    ("scholar_scroll", "scholar_study", 0.34, 0.42, 0.46,
     "The unrolled scroll", "A long scroll is held open in both hands."),
    ("scholar_desk", "scholar_study", 0.56, 0.52, 0.42,
     "The writing desk", "Brushes, a jar and bound books wait on the desk."),
    # ---- The koi pond ----
    ("koi_blue", "koi_blossoms", 0.14, 0.30, 0.44,
     "The blue koi", "A blue-patched koi turns through the water."),
    ("koi_red", "koi_blossoms", 0.40, 0.38, 0.44,
     "The red koi", "An orange-and-white koi circles beneath it."),
    ("koi_bridge", "koi_blossoms", 0.50, 0.04, 0.48,
     "The red bridge", "A stone lantern watches over an arched garden bridge."),
    ("koi_iris", "koi_blossoms", 0.02, 0.46, 0.44,
     "The irises", "Purple irises rise beside the pond."),
    # ---- The Kaveri at sunset ----
    ("kaveri_coracle", "kaveri_sunset", 0.14, 0.48, 0.50,
     "The coracle", "A round basket boat rests on the river."),
    ("kaveri_sun", "kaveri_sunset", 0.50, 0.10, 0.48,
     "The setting sun", "The sun sinks behind distant hills."),
    ("kaveri_steps", "kaveri_sunset", 0.02, 0.36, 0.46,
     "The river steps", "Stone steps lead down to the water."),
    ("kaveri_tree", "kaveri_sunset", 0.04, 0.02, 0.46,
     "The flowering tree", "Pink blossoms crown an old riverside tree."),
    # ---- The temple elephant ----
    ("elephant_head", "temple_elephants", 0.40, 0.14, 0.50,
     "The festival elephant", "A garlanded elephant wears a golden headdress."),
    ("elephant_cloth", "temple_elephants", 0.08, 0.26, 0.44,
     "The caparison", "A red-and-gold cloth covers its back."),
    ("elephant_lamps", "temple_elephants", 0.58, 0.40, 0.40,
     "The brass lamps", "Oil lamps burn before the temple."),
    ("elephant_temple", "temple_elephants", 0.58, 0.02, 0.40,
     "The temple roof", "A tiled roof rises over carved pillars."),
    # ---- The yali ----
    ("yali_head", "yali_temple", 0.46, 0.06, 0.42,
     "The roaring yali", "A mythic guardian bares its teeth."),
    ("yali_wing", "yali_temple", 0.24, 0.16, 0.40,
     "The yali's wing", "Curling feathers sweep back from its shoulder."),
    ("yali_lamp", "yali_temple", 0.62, 0.20, 0.36,
     "The hanging lamp", "A small flame burns beside a carved pillar."),
    ("yali_lotus", "yali_temple", 0.10, 0.62, 0.38,
     "The lotus frieze", "Lotus blossoms ring the foot of the panel."),
]

# The nine launch challenges, hand-written and kept exactly as shipped so
# their ids, boards and saved progress never move. Order here is the order of
# the first schedule epoch.
LAUNCH_CHALLENGES = [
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

# Story templates for generated challenges. `{s}` is the crop's subject in
# lower case ("the olive harvest"), so every day reads as its own find.
#
# Titles are an adjective and a noun, "The Hurried Survey", walked in a
# coprime stride so neighbours differ. Every pool holds more titles than the
# bank has days of that kind (checked in daily.py), so no title is ever used
# twice: a title identifies one dig.
TITLE_PARTS = {
    "restoration": (
        ["Hurried", "Careless", "Pencilled", "Doubtful", "Midnight", "Faded", "Rival", "Tentative",
         "Borrowed", "Unsteady"],
        ["Survey", "Sketch", "Tracing", "Field Notes", "Draft", "Copy"],
    ),
    "sealed_discovery": (
        ["Buried", "Sealed", "Locked", "Silted", "Collapsed", "Hidden", "Lower", "Drowned",
         "Forgotten", "Hollow"],
        ["Gallery", "Vault", "Chamber", "Passage", "Stair", "Cellar"],
    ),
    "lost_records": (
        ["Smudged", "Torn", "Faded", "Chipped", "Water-Stained", "Burnt", "Worn", "Cracked",
         "Scattered", "Weathered"],
        ["Ledger", "Register", "Tablet", "Archive", "Tally", "Inscription"],
    ),
    "mirror_relic": (
        ["Folded", "Perfect", "Twin", "Even", "Balanced", "Matched", "Mirrored", "Paired",
         "Symmetrical", "Level"],
        ["Relic", "Reflection", "Pattern", "Halves", "Craft", "Design"],
    ),
    # The three ways a Corrupted Tablet lies each get their own vocabulary.
    "twin_ink": (
        ["Doubled", "Two-Faced", "Echoed", "Rival", "Split", "Twinned"],
        ["Inscription", "Reading", "Verse", "Line"],
    ),
    "grand_total": (
        ["Sealed", "Stamped", "Royal", "Counted", "Witnessed", "Official"],
        ["Tally", "Census", "Ledger", "Count"],
    ),
    "smudged": (
        ["Blurred", "Smeared", "Runny", "Inky", "Blotted", "Faint"],
        ["Numbers", "Figures", "Marks", "Entries"],
    ),
}
TITLE_STRIDE = 7  # coprime with every pool size above


def title_for(key: str, nth: int) -> str:
    """The `nth` title of a pool: unique for `nth` below the pool's size."""
    adjectives, nouns = TITLE_PARTS[key]
    total = len(adjectives) * len(nouns)
    index = (nth * TITLE_STRIDE) % total
    return f"The {adjectives[index % len(adjectives)]} {nouns[index // len(adjectives)]}"


def title_capacity(key: str) -> int:
    adjectives, nouns = TITLE_PARTS[key]
    return len(adjectives) * len(nouns)


NARRATIVES = {
    "restoration": [
        "A survey of {s} was pencilled in haste. Some marks hold; some do not.",
        "Someone sketched {s} before the dust settled. The clues can still set it straight.",
        "The first notes on {s} are part right and part wrong. Check each against the numbers.",
        "A tired surveyor copied {s} from memory. Test every pencilled mark.",
    ],
    "sealed_discovery": [
        "Packed earth hides part of {s}. Finish the marked line to loosen the next covering.",
        "Fallen stone buries {s}. Each line you record clears more ground.",
        "Sediment has sealed {s} in stages. Work from the exposed edge inwards.",
        "{s} lies under hardened silt. Open it one covering at a time.",
    ],
    "lost_records": [
        "Part of the record of {s} has worn away. The clues that remain still decide every square.",
        "Water has blurred some of the tally for {s}. What survives is enough.",
        "A few lines of the register for {s} are lost. Follow the crossings to recover them.",
        "Time has taken some of the numbers for {s}. Deduce what is missing.",
    ],
    "mirror_relic": [
        "The craftsman worked {s} in matching halves. What you uncover on one side appears on the other.",
        "{s} was made to be perfectly balanced. Fill one half and its twin follows.",
        "Both halves of {s} are the same. Only the left clues are written down.",
        "A symmetrical find: {s}. The fold down the middle does half the work.",
    ],
    "twin_ink": [
        "The scribe wrote one clue of {s} twice and never crossed one out. Let the rest of the board decide which.",
        "Two readings survive for a line of {s}. Only one fits the other clues.",
        "A line in the record of {s} has a rival reading beside it. Test both against the grid.",
        "{s} was copied from two sources that disagree on one line. Work out which source was right.",
    ],
    "grand_total": [
        "A seal on the tablet of {s} states how many squares the relic holds. One side of the clues does not add up to it.",
        "The registrar stamped the true total of {s} in the corner. Add up the rows and the columns: one side lies.",
        "Trust the seal: it is the one honest number on the record of {s}. Find the side that disagrees.",
        "Someone tampered with the clues for {s}, but not with the seal. The totals point to the culprit.",
    ],
    "smudged": [
        "Water ran across a few clues on the tablet of {s}. One smudged number is false; every clean one is true.",
        "Ink has bled on some of the clues for {s}. The false clue hides among the smudges.",
        "A careless hand smeared the record of {s}. Only the blurred clues can be wrong. Find the one that is.",
        "A few numbers for {s} are blurred beyond trust. Test each against the rest of the board.",
    ],
}

COMPLETIONS = {
    "restoration": ["{S}, restored from a careless first survey.", "{S}, corrected at last.",
                    "{S}, its sketch set straight."],
    "sealed_discovery": ["{S}, freed from the silt.", "{S}, standing clear of the rubble.",
                         "{S}, uncovered layer by layer."],
    "lost_records": ["{S}, recovered from a worn record.", "{S}, its ledger made whole.",
                     "{S}, read from what survived."],
    "mirror_relic": ["{S}, both halves matched.", "{S}, balanced down the fold.",
                     "{S}, a perfect pair."],
    "twin_ink": ["{S}, the true reading chosen.", "{S}, its twin forgery struck out.",
                 "{S}, read correctly at last."],
    "grand_total": ["{S}, matching its seal.", "{S}, its total vindicated.", "{S}, the seal confirmed."],
    "smudged": ["{S}, its smudges read true.", "{S}, the false ink found.", "{S}, cleaned of doubt."],
}

# Rotation order of the five kinds, repeating. Five against the seven-day week
# is coprime, so a kind never settles on one weekday.
KIND_ORDER = ["restoration", "sealed_discovery", "lost_records", "mirror_relic", "corrupted_tablet"]
# How a kind plays differently from one day to the next. Kinds missing here
# play one way. Day N of a kind takes option N modulo the count, so the
# options alternate and every one is met inside the first few weeks.
KIND_VARIANTS = {
    "sealed_discovery": ["row", "column"],
    "lost_records": ["row", "column"],
    "corrupted_tablet": ["twin_ink", "grand_total", "smudged"],
}
KIND_SLUG = {
    "restoration": "restoration",
    "sealed_discovery": "sealed",
    "lost_records": "lost",
    "mirror_relic": "mirror",
    "corrupted_tablet": "corrupted",
}
