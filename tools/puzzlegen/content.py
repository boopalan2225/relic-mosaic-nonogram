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
