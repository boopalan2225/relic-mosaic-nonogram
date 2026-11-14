#!/usr/bin/env bash
#
# Relic — app chrome export.
#
# Sibling to export-art.sh, deliberately separate rather than a mode flag on
# it. That script ships the six *expedition artworks*: content, keyed by a
# stable content id, sampled by the puzzle board at native resolution. This
# one ships *chrome*: the wordmark and the two painted header backdrops, in
# light/dark pairs, drawn at a known on-screen size. Different inputs,
# different sizing rule, different destination. Folding them together would
# mean a script that does neither job plainly.
#
#   res/drawable-nodpi/relic_logo_{light,dark}.webp
#   res/drawable-nodpi/header_home_{light,dark}.webp
#   res/drawable-nodpi/header_expedition_{light,dark}.webp
#
# res/ rather than assets/: these are fixed chrome fetched with
# painterResource(), not content streamed through ArtImageCache, so they want
# the resource system's own caching rather than ours. -nodpi because the
# width is chosen here, not scaled per bucket.
#
# TRIMMING. The masters disagree about padding -- the dark banners sit
# letterboxed inside a 4400x1500 frame while light-home is full bleed. Left
# alone, the same composable would render at two different effective sizes
# depending on the theme. Every master is therefore cropped to its own alpha
# bounding box first, measured by tools/alpha-bbox.py on a downscaled proxy
# (full-resolution unfiltering in pure Python is far too slow, and padding
# edges do not need sub-pixel accuracy).
#
# The light/dark pair for a given role still ends up a percent or two apart
# in aspect ratio -- they are painted, not generated from one template. That
# is handled in Compose by drawing them with ContentScale.FillWidth and
# letting the height follow the intrinsic ratio, rather than forcing both
# into one box here. Cropping to a shared aspect would eat the baked-in
# rounded corners of the expedition banner; stretching to one would distort
# a human face by ten percent.
#
# Idempotent. Re-run after replacing any master.

set -euo pipefail

cd "$(dirname "$0")/.."

MASTERS="${1:-$HOME/Downloads/header-no-background-asset}"
OUT="app/src/main/res/drawable-nodpi"
PROXY="$(mktemp -d)"
trap 'rm -rf "$PROXY"' EXIT

# Longest edge of the measuring proxy. Only needs to resolve a padding edge.
PROXY_EDGE=600
# Anything at or below this alpha counts as padding.
ALPHA_FLOOR=8
EFFORT=6

# master : output name : delivery width : quality
#
# Widths are chosen from how large the thing is actually drawn. The banners
# span the full screen width, so 1440 covers xxxhdpi with nothing spare. The
# wordmark is drawn at roughly a third of that and carries fine lettering, so
# it gets a higher quality at a smaller size.
ASSETS=(
  "light-logo:relic_logo_light:1000:92"
  "dark-logo:relic_logo_dark:1000:92"
  "light-home:header_home_light:1440:88"
  "dark-home:header_home_dark:1440:88"
  "light-inprogress:header_expedition_light:1440:88"
  "dark-inprogress:header_expedition_dark:1440:88"
)

mkdir -p "$OUT"

printf '%-26s %12s %14s %10s %9s\n' OUTPUT MASTER TRIMMED DELIVERED BYTES

total_master=0
total_out=0

for entry in "${ASSETS[@]}"; do
  IFS=':' read -r stem name width quality <<<"$entry"
  master="$MASTERS/$stem.png"

  if [[ ! -f "$master" ]]; then
    echo "MISSING MASTER: $master" >&2
    exit 1
  fi

  full_w=$(sips -g pixelWidth "$master" | awk '/pixelWidth/{print $2}')
  full_h=$(sips -g pixelHeight "$master" | awk '/pixelHeight/{print $2}')

  sips -Z "$PROXY_EDGE" --out "$PROXY/$stem.png" "$master" >/dev/null
  proxy_w=$(sips -g pixelWidth "$PROXY/$stem.png" | awk '/pixelWidth/{print $2}')
  read -r bx by bw bh < <(python3 tools/alpha-bbox.py "$PROXY/$stem.png" "$ALPHA_FLOOR")

  # Scale the proxy box back up, then grow it by one proxy pixel on every
  # side. Rounding outward is the safe direction: a sliver of leftover
  # transparency is invisible, a sliver of clipped laurel is not.
  read -r cx cy cw ch < <(
    awk -v s="$full_w/$proxy_w" -v bx="$bx" -v by="$by" -v bw="$bw" -v bh="$bh" \
        -v fw="$full_w" -v fh="$full_h" 'BEGIN {
      split(s, p, "/"); k = p[1] / p[2];
      x = int(bx * k - k); y = int(by * k - k);
      w = int(bw * k + 2 * k + 0.5); h = int(bh * k + 2 * k + 0.5);
      if (x < 0) x = 0; if (y < 0) y = 0;
      if (x + w > fw) w = fw - x; if (y + h > fh) h = fh - y;
      print x, y, w, h;
    }'
  )

  cwebp -quiet -q "$quality" -m "$EFFORT" -sharp_yuv -alpha_q 100 \
        -crop "$cx" "$cy" "$cw" "$ch" -resize "$width" 0 \
        "$master" -o "$OUT/$name.webp"

  m_bytes=$(stat -f%z "$master")
  o_bytes=$(stat -f%z "$OUT/$name.webp")
  out_h=$(awk -v w="$width" -v cw="$cw" -v ch="$ch" 'BEGIN{printf "%d", w*ch/cw + 0.5}')
  total_master=$((total_master + m_bytes))
  total_out=$((total_out + o_bytes))

  printf '%-26s %12s %14s %10s %9s\n' \
    "$name.webp" "${full_w}x${full_h}" "${cw}x${ch}" "${width}x${out_h}" "$o_bytes"
done

echo
echo "masters  : $total_master bytes (not shipped)"
echo "delivery : $total_out bytes added to the bundle (M4 size gate)"
