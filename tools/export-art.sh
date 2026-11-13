#!/usr/bin/env bash
#
# Relic — art delivery export.
#
# Masters (PNG, ~25 MiB total) live in art-masters/level-arts/ and are never
# shipped. This script produces the two delivery assets each expedition needs:
#
#   assets/art/<id>.webp        native resolution, the thing the board samples
#   assets/art/<id>_thumb.webp  small card image for Collection / Museum lists
#
# Native resolution is deliberate. Section 6 of the master guide flags a
# sharpness risk at 209 source px per plot; downscaling the delivery asset
# would make that worse, and upscaling invents no detail. Quality is spent
# here, bytes are saved on the thumbnails.
#
# Idempotent. Re-run after replacing any master.

set -euo pipefail

cd "$(dirname "$0")/.."

MASTERS="art-masters/level-arts"
OUT="app/src/main/assets/art"

# Native-size quality. High, because the board magnifies these crops.
FULL_Q=92
# Thumbnails are never magnified, so they can be cheap.
THUMB_Q=82
THUMB_LONG_EDGE=512
# cwebp effort: 6 is the slowest/smallest. Export is offline, so we can afford it.
EFFORT=6

# id : master filename
# The id is the stable content key used by the manifest and the save data.
# Renaming a master must not change an id.
ASSETS=(
  "muse_laurel:Classical Laurel-Wreathed Mosaic Portrait.png"
  "dolphins_courtyard:Roman Mosaic Dolphins Medallion.png"
  "lotus_nile:Ancient Egyptian Queen Mosaic with Lotus.png"
  "amphora_olive:Olive Harvest Amphora Mosaic.png"
  "bowl_stags:Roman Mosaic Bowl with Leaping Deer.png"
  "galley_harbor:Ancient Merchant Galley Mosaic.png"
)

mkdir -p "$OUT"

printf '%-20s %10s %10s %10s %8s\n' ID MASTER FULL THUMB RATIO

total_master=0
total_full=0
total_thumb=0

for entry in "${ASSETS[@]}"; do
  id="${entry%%:*}"
  file="${entry#*:}"
  master="$MASTERS/$file"

  if [[ ! -f "$master" ]]; then
    echo "MISSING MASTER: $master" >&2
    exit 1
  fi

  cwebp -quiet -q "$FULL_Q" -m "$EFFORT" -sharp_yuv "$master" -o "$OUT/$id.webp"
  cwebp -quiet -q "$THUMB_Q" -m "$EFFORT" -sharp_yuv \
        -resize "$THUMB_LONG_EDGE" 0 "$master" -o "$OUT/${id}_thumb.webp"

  m_bytes=$(stat -f%z "$master")
  f_bytes=$(stat -f%z "$OUT/$id.webp")
  t_bytes=$(stat -f%z "$OUT/${id}_thumb.webp")

  total_master=$((total_master + m_bytes))
  total_full=$((total_full + f_bytes))
  total_thumb=$((total_thumb + t_bytes))

  printf '%-20s %10s %10s %10s %7s%%\n' \
    "$id" \
    "$(numfmt --to=iec "$m_bytes" 2>/dev/null || echo "$m_bytes")" \
    "$(numfmt --to=iec "$f_bytes" 2>/dev/null || echo "$f_bytes")" \
    "$(numfmt --to=iec "$t_bytes" 2>/dev/null || echo "$t_bytes")" \
    "$((f_bytes * 100 / m_bytes))"
done

echo
echo "masters   : $total_master bytes"
echo "delivery  : $((total_full + total_thumb)) bytes  (full $total_full + thumb $total_thumb)"
echo
echo "Delivery total is the figure to weigh against the bundle-size gate (M4)."
