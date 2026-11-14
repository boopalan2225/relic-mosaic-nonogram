# Art masters

Original PNG artwork. **Not tracked by git** and **never shipped in the app**.
Two distinct sets, with two distinct export scripts:

| Directory | What | Exporter | Delivered to |
|---|---|---|---|
| `level-arts/` | The six expedition artworks | `tools/export-art.sh` | `app/src/main/assets/art/` |
| `chrome/` | Wordmark + painted header bands | `tools/export-chrome.sh` | `app/src/main/res/drawable-nodpi/` |

Canonical source for `level-arts/`: `~/Desktop/Screenshots/level-arts/`

## Regenerating delivery assets

```bash
./tools/export-art.sh
./tools/export-chrome.sh            # defaults to ~/Downloads/header-no-background-asset
./tools/export-chrome.sh art-masters/chrome
```

Both are idempotent. Re-run after replacing any master.

## Current measurements (2026-11-13)

| Asset id | Master px | Master bytes | Full WebP | Thumb WebP |
|---|---|---:|---:|---:|
| `muse_laurel` | 1254×1254 | 4,409,557 | 1,013,928 | 139,260 |
| `dolphins_courtyard` | 1254×1254 | 4,545,002 | 1,098,652 | 154,758 |
| `lotus_nile` | 1145×1374 | 4,138,389 | 1,006,624 | 178,708 |
| `amphora_olive` | 1024×1536 | 3,935,766 | 1,017,288 | 223,722 |
| `bowl_stags` | 1254×1254 | 4,122,055 | 1,020,680 | 148,276 |
| `galley_harbor` | 1374×1145 | 4,250,460 | 1,087,536 | 134,562 |

Masters 25,401,229 B → delivery **7,223,994 B** (~24% of master size).

## Chrome measurements (2026-11-14)

| Output | Master px | Trimmed px | Delivered px | Bytes |
|---|---|---|---:|---:|
| `relic_logo_light` | 3500×1850 | 3179×1645 | 1000×517 | 144,046 |
| `relic_logo_dark` | 3450×1900 | 3220×1696 | 1000×527 | 150,442 |
| `header_home_light` | 4999×1056 | 4999×1056 | 1440×304 | 91,224 |
| `header_home_dark` | 4400×1500 | 4356×887 | 1440×293 | 101,244 |
| `header_expedition_light` | 5000×1044 | 4933×983 | 1440×287 | 78,320 |
| `header_expedition_dark` | 4400×1500 | 4378×968 | 1440×318 | 120,548 |

Chrome delivery total: **685,824 B**.

Note the "Trimmed" column. The masters disagree about padding — the dark
banners arrive letterboxed inside a 4400×1500 frame while `light-home` is
full bleed — so each is cropped to its own alpha bounding box before
encoding. Without that, the same composable renders at two different
effective sizes depending on the theme. `tools/alpha-bbox.py` does the
measuring.

Each light/dark pair still differs by a percent or two in aspect ratio; they
are painted separately, not generated from one template. Compose handles
this with `ContentScale.FillWidth` rather than forcing a shared box — see
`ui/common/SceneryHeader.kt`.


Delivery assets stay at native resolution on purpose: the board magnifies these
crops, and the sharpness gate in the master guide (§6) is already tight at
209–256 source pixels per plot. Shrinking the delivery asset would spend the
exact budget the gate is measuring.

## Rights

Provenance, tool/creator, commercial terms and credits per artwork are still to
be recorded — see the M4 release gate in `ROADMAP.md`.
