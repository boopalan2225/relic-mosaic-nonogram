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
}

# (id, art, left, top, width-as-u, subject, note). Height is derived so the
# crop is square in source pixels -- the board is square and art never stretches.
#
# 27 crops. The count is deliberately not a multiple of 5 (the number of
# kinds) or 3: crop and kind would otherwise lock together, so a given
# painting would always come with the same twist.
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
# Titles, narratives and completions are picked by different strides so the
# same title does not always meet the same sentence.
TITLES = {
    "restoration": ["A Hurried Survey", "Pencil and Doubt", "The Surveyor's Slip",
                    "Notes in the Margin", "A Careless Hand", "Smudged Field Notes", "The Overnight Copy"],
    "sealed_discovery": ["Beneath the Silt", "The Sealed Gallery", "Under the Rubble",
                         "The Locked Vault", "Behind the Collapse", "A Door of Packed Earth", "The Lower Chamber"],
    "lost_records": ["The Smudged Ledger", "A Torn Register", "Faded Tally Marks",
                     "The Chipped Tablet", "Water-Stained Records", "The Burnt Archive", "Worn Inscriptions"],
    "mirror_relic": ["The Folded Relic", "A Perfect Reflection", "Twin Halves", "The Even Pair",
                     "Two Hands, One Pattern", "The Symmetrical Find", "Mirrored Craft",
                     "Left Answers Right", "The Balanced Piece", "A Matched Set"],
    "corrupted_tablet": ["The Forged Number", "A Lying Inscription", "The Careless Scribe",
                         "One False Line", "The Tampered Tablet", "A Doubtful Count",
                         "The Counterfeit Clue", "A Scribe's Slip", "The Crooked Tally", "One Wrong Mark"],
}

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
    "corrupted_tablet": [
        "A scribe slipped while copying {s}: one clue is false. Find it, and the relic restores.",
        "One number on this tablet of {s} cannot be trusted. Check the totals, then the lines.",
        "The tally for {s} was tampered with. A single clue lies; the rest tell the truth.",
        "Something on this record of {s} does not add up. Flag the false clue to set it right.",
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
    "corrupted_tablet": ["{S}, its false clue exposed.", "{S}, the forgery undone.",
                         "{S}, rebuilt from an honest count."],
}

# Rotation order of the five kinds, repeating. Five against the seven-day week
# is coprime, so a kind never settles on one weekday.
KIND_ORDER = ["restoration", "sealed_discovery", "lost_records", "mirror_relic", "corrupted_tablet"]
KIND_SLUG = {
    "restoration": "restoration",
    "sealed_discovery": "sealed",
    "lost_records": "lost",
    "mirror_relic": "mirror",
    "corrupted_tablet": "corrupted",
}
