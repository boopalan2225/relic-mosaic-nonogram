# Art masters

Original PNG artwork for the six expeditions. **Not tracked by git** (~25 MiB)
and **never shipped in the app**.

Canonical source: `~/Desktop/Screenshots/level-arts/`

## Regenerating delivery assets

```bash
./tools/export-art.sh
```

Writes native-resolution and thumbnail WebP into `app/src/main/assets/art/`,
which *is* tracked. Re-run after replacing any master.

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

Delivery assets stay at native resolution on purpose: the board magnifies these
crops, and the sharpness gate in the master guide (§6) is already tight at
209–256 source pixels per plot. Shrinking the delivery asset would spend the
exact budget the gate is measuring.

## Rights

Provenance, tool/creator, commercial terms and credits per artwork are still to
be recorded — see the M4 release gate in `ROADMAP.md`.
