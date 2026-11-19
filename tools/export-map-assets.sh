#!/usr/bin/env bash
#
# Relic — expedition map chrome export.
#
# Third sibling of export-art.sh (expedition artworks) and export-chrome.sh
# (wordmark and headers). This one ships the five pieces the in-progress
# expedition screen is dressed in:
#
#   res/drawable-nodpi/map_frame.webp        stone ring with corner leaves
#   res/drawable-nodpi/map_tile_locked.webp  locked plot, padlock engraved
#   res/drawable-nodpi/map_badge_check.webp  restored-plot seal
#   res/drawable-nodpi/map_chest.webp        reward on the progress rail
#   res/drawable-nodpi/map_connector.webp    gold bar joining adjacent seals
#
# EXPLICIT CROPS, not measured ones. export-chrome.sh measures padding because
# its masters are interchangeable banners. The frame is not: ui/map/StoneFrame.kt
# holds a table of corner rectangles and mortar joints in *this exact crop's*
# pixel space. A measurement that came out one pixel different on another run
# would silently shift every cut by a pixel, so the crop is pinned and the
# table is derived from it. If the frame master is ever replaced, re-measure
# with tools/measure-map-frame.py and update both together.
#
# DELIVERY WIDTHS come from how large each piece is drawn. The frame is drawn
# at roughly 0.8x its native size, so it ships native. Everything else is
# drawn far smaller than its master (the tile at ~150px from a 950px master),
# and Compose's bitmap sampling has no mipmaps, so a big downscale at draw
# time shimmers. They are shrunk here, once, with a proper filter, to about 2x
# their largest on-screen size.
#
# Idempotent. Re-run after replacing any master.

set -euo pipefail

cd "$(dirname "$0")/.."

MASTERS="${1:-$HOME/Downloads/in-progress-expedition-asset-package}"
OUT="app/src/main/res/drawable-nodpi"
EFFORT=6

# output : master file : crop x y w h (master px) : delivery width : quality
#
# The padding around the four icons is a measured alpha box grown outward by
# a pixel -- a sliver of leftover transparency is invisible, clipped stone is
# not. The frame's box is the exact one StoneFrame.kt is written against.
ASSETS=(
  "map_frame|Green checkmark button.webp|102 84 1060 1085|1060|90"
  "map_tile_locked|Green checkmark button-2.webp|157 137 950 953|320|92"
  "map_badge_check|Green checkmark button-5.webp|129 102 992 1010|160|92"
  "map_chest|Green checkmark button-4.webp|158 145 991 888|256|92"
  "map_connector|Green checkmark button-3.webp|198 439 1284 51|640|92"
)

mkdir -p "$OUT"
printf '%-20s %12s %10s %9s\n' OUTPUT CROP DELIVERED BYTES

total=0
for entry in "${ASSETS[@]}"; do
  IFS='|' read -r name file crop width quality <<<"$entry"
  master="$MASTERS/$file"
  if [[ ! -f "$master" ]]; then
    echo "MISSING MASTER: $master" >&2
    exit 1
  fi
  read -r cx cy cw ch <<<"$crop"

  cwebp -quiet -q "$quality" -m "$EFFORT" -sharp_yuv -alpha_q 100 \
        -crop "$cx" "$cy" "$cw" "$ch" -resize "$width" 0 \
        "$master" -o "$OUT/$name.webp"

  bytes=$(stat -f%z "$OUT/$name.webp")
  out_h=$(awk -v w="$width" -v cw="$cw" -v ch="$ch" 'BEGIN{printf "%d", w*ch/cw + 0.5}')
  total=$((total + bytes))
  printf '%-20s %12s %10s %9s\n' "$name.webp" "${cw}x${ch}" "${width}x${out_h}" "$bytes"
done

echo
echo "delivery : $total bytes added to the bundle (M4 size gate)"
