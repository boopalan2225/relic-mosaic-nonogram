"""The six expeditions, exactly as specified in section 2 of the master guide.

One table, derived from the real files on disk. The aspect gate W/H = C/R holds
exactly for all six, so every patch is square and no artwork needs cropping.

| Expedition        | Source px   | Map | Plots | px per plot |
|-------------------|-------------|-----|-------|-------------|
| muse_laurel       | 1254 x 1254 | 6x6 |  36   | 209.0       |
| dolphins_courtyard| 1254 x 1254 | 6x6 |  36   | 209.0       |
| lotus_nile        | 1145 x 1374 | 5x6 |  30   | 229.0       |
| amphora_olive     | 1024 x 1536 | 4x6 |  24   | 256.0       |
| bowl_stags        | 1254 x 1254 | 5x5 |  25   | 250.8       |
| galley_harbor     | 1374 x 1145 | 6x5 |  30   | 229.0       |

181 puzzles across the set.
"""

from __future__ import annotations

from dataclasses import dataclass

BOARD_SIZE = 10
"""Every shipped puzzle is 10x10. Section 4."""


@dataclass(frozen=True)
class ExpeditionSpec:
    id: str
    title: str
    category: str
    width: int
    height: int
    columns: int
    rows: int
    starter_column: int
    starter_row: int
    note: str

    @property
    def plot_count(self) -> int:
        return self.columns * self.rows

    @property
    def patch_side_px(self) -> float:
        return self.width / self.columns

    def aspect_deviation(self) -> float:
        """How far the artwork strays from its map's aspect ratio. 0.0 is exact."""
        return abs((self.width / self.height) / (self.columns / self.rows) - 1.0)


# Starter plots are centred on each artwork's most recognisable feature, so the
# first thing a player uncovers is worth looking at. These are a judgement call
# and want a human eye on them before release -- see the M1 exit gate.
EXPEDITIONS: tuple[ExpeditionSpec, ...] = (
    ExpeditionSpec(
        id="muse_laurel",
        title="Laurel-Crowned Muse",
        category="roman_mosaics",
        width=1254,
        height=1254,
        columns=6,
        rows=6,
        starter_column=2,
        starter_row=2,
        note="A portrait in tesserae, her laurel wreath picked out in pale stone.",
    ),
    ExpeditionSpec(
        id="dolphins_courtyard",
        title="Dolphins of the Azure Courtyard",
        category="roman_mosaics",
        width=1254,
        height=1254,
        columns=6,
        rows=6,
        starter_column=2,
        starter_row=2,
        note="Dolphins circle a medallion at the heart of a courtyard floor.",
    ),
    ExpeditionSpec(
        id="lotus_nile",
        title="Lotus Offering on the Nile",
        category="egyptian_murals",
        width=1145,
        height=1374,
        columns=5,
        rows=6,
        starter_column=2,
        starter_row=2,
        note="A queen lifts a lotus, the river's gift, toward the painted sun.",
    ),
    ExpeditionSpec(
        id="amphora_olive",
        title="Black-Figure Amphora of the Olive Harvest",
        category="ancient_vessels",
        width=1024,
        height=1536,
        columns=4,
        rows=6,
        starter_column=1,
        starter_row=3,
        note="Figures beat the olive branches across the belly of the vessel.",
    ),
    ExpeditionSpec(
        id="bowl_stags",
        title="Painted Bowl of the Running Stags",
        category="ancient_vessels",
        width=1254,
        height=1254,
        columns=5,
        rows=5,
        starter_column=2,
        starter_row=2,
        note="Stags leap endlessly around the inner rim of a shallow bowl.",
    ),
    ExpeditionSpec(
        id="galley_harbor",
        title="Merchant Galley at the Marble Harbor",
        category="ships_and_harbors",
        width=1374,
        height=1145,
        columns=6,
        rows=5,
        starter_column=3,
        starter_row=2,
        note="A laden galley noses toward a quay of cut marble.",
    ),
)

# One true, short "Did you know?" per artwork, shown on the exhibit page.
# Keyed by expedition id and covers every shipped expedition, including the
# ones the generator has no ExpeditionSpec for yet.
LORE: dict[str, str] = {
    "muse_laurel": "Laurel was sacred to Apollo, god of music and poetry. In the myth, the nymph Daphne turned into a laurel tree to escape him, and Apollo vowed to wear its leaves forever. Victors at the Pythian Games in Delphi were crowned with laurel, and Romans later gave wreaths to triumphant generals and to poets. The word 'laureate' still means 'crowned with laurel'.",
    "dolphins_courtyard": "Sailors saw dolphins as lucky omens, because they so often swam alongside ships. The Greeks told how Dionysus turned a crew of pirates into dolphins, and Romans carried the animal indoors, setting it into the floors of villas and bathhouses. A mosaic floor like this was built from thousands of tiny cut stones called tesserae, pressed into wet mortar one by one.",
    "astronomer_moon": "Around 450 BC the Greek thinker Anaxagoras worked out that the Moon shines only by reflected sunlight, and that an eclipse happens when one body's shadow falls on another. It was a bold idea when many people pictured the Moon as a god. Babylonian astronomers had already noticed that eclipses repeat in an 18-year cycle, and later Greek astronomers used such records to build calendars.",
    "muse_halo": "There were nine Muses, daughters of Zeus and Mnemosyne, whose name means Memory. Each looked after an art: Calliope epic poetry, Clio history, Urania astronomy, and so on. Poets began their works by asking a Muse for help. The word 'museum' comes from the Greek mouseion, a 'seat of the Muses', and the famous Museum of Alexandria worked like an ancient research institute.",
    "lotus_nile": "The blue lotus opens in the morning and closes at dusk, sinking beneath the water at night, so Egyptians saw it as a symbol of the sun and of rebirth. In one creation myth the sun god rose out of a lotus at the dawn of time. Tomb paintings show feast guests holding lotus blossoms to smell, and the flower is carved on columns all over Egypt.",
    "amphora_olive": "Black-figure painters drew their figures in a slip that turned black in the kiln, then scratched fine details through it so the red clay showed underneath. Athens gave olive oil as prizes at the Panathenaic Games, poured into painted amphorae like this one. Olives mattered so much that, by legend, the olive tree was Athena's gift to the city.",
    "bowl_stags": "A bowl is a round canvas with no start or end, so painters loved running animals for it: the chase simply loops. Deer were hunted for meat and hides and admired for their speed, and they appear in art from cave walls to royal palaces. Shallow bowls like this were made to hold food, or to share wine at a feast.",
    "galley_harbor": "Rome's grain fleet fed a city of around a million people, with ships bringing wheat mainly from Egypt and North Africa. Wine, olive oil and fish sauce travelled in amphorae, sealed clay jars. At Rome's river port the broken jars were piled up until they formed a hill, Monte Testaccio, made from an estimated 53 million of them.",
    "crane_moon": "In Japan the crane, called tsuru, is said to live a thousand years, so it stands for long life and good luck. Folding a thousand paper cranes, a tradition called senbazuru, is a way of wishing for health or recovery. Cranes also pair for life, which makes them a popular emblem at weddings.",
    "scholar_study": "A Chinese scholar's desk held the 'four treasures of the study': brush, ink, paper and inkstone. Ink came as a dry stick, ground with a little water on the inkstone, and a fine inkstone could be treasured for generations. Scholars also kept odd rocks, small bronzes and scrolls close by, to inspire the mind as they worked.",
    "koi_blossoms": "Cherry blossoms last only about a week, which in Japan is a reminder to enjoy the moment. Koi are carp bred for colour, and an old legend says a koi that climbs the Dragon Gate waterfall turns into a dragon, so koi stand for perseverance. Some koi live for decades, and a few are said to have passed a century.",
    "kaveri_sunset": "The Kaveri, or Cauvery, is called the 'Ganges of the South'. It rises in the Western Ghats and runs about 800 kilometres to the Bay of Bengal, passing temple towns such as Srirangam and Thanjavur. Its delta has been farmed for rice for ages, and the Chola kings built great temples on its banks.",
    "temple_elephants": "Decorated elephants have long led South Indian temple festivals, wearing gold-threaded cloth over their foreheads and bells at their necks. Many temples kept an elephant for processions and ceremonies. In Kerala, the Thrissur Pooram festival gathers dozens of dressed elephants in a single day.",
    "yali_temple": "A yali is a mythical guardian, part lion, with the trunk or tusks of an elephant and sometimes the body of a horse. Carved rearing up on temple pillars and corridors, it was meant to ward off evil. South Indian temple builders loved the creature, and you can find yalis in stone from Chola times right through to the great temples of the Nayaks.",
}

CATEGORY_ORDER: tuple[str, ...] = (
    "roman_mosaics",
    "egyptian_murals",
    "ancient_vessels",
    "ships_and_harbors",
)

# Section 9 step 1: prove the renderer on a square map and the tallest portrait
# before generating content for all six.
VERTICAL_SLICE: tuple[str, ...] = ("muse_laurel", "amphora_olive")


def by_id(expedition_id: str) -> ExpeditionSpec:
    for spec in EXPEDITIONS:
        if spec.id == expedition_id:
            return spec
    known = ", ".join(spec.id for spec in EXPEDITIONS)
    raise KeyError(f"Unknown expedition '{expedition_id}'. Known: {known}")
