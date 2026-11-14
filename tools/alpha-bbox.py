#!/usr/bin/env python3
"""
Alpha bounding box of a PNG, in pixels: "LEFT TOP WIDTH HEIGHT".

Why this exists: the chrome art masters arrive with wildly inconsistent
transparent padding -- the dark banners are letterboxed inside a 4400x1500
frame while their light twins are full-bleed. Shipping them untrimmed would
make the same component render at two different effective sizes depending on
the theme. `cwebp` can crop but cannot measure, and ImageMagick is not a
dependency this repo has earned yet, so we measure here.

Deliberately a *measuring* tool only. It prints numbers and touches nothing;
the export script decides what to do with them.

Pure stdlib on purpose. Handles the one PNG flavour these masters actually
are -- 8-bit RGBA, non-interlaced -- and refuses anything else loudly rather
than guessing. Run it on a downscaled proxy (see tools/export-chrome.sh):
unfiltering megapixels a byte at a time in Python is slow, and padding edges
do not need sub-pixel precision.
"""

import struct
import sys
import zlib


def decode_rgba(path):
    """Return (width, height, pixels) for an 8-bit RGBA non-interlaced PNG."""
    data = open(path, "rb").read()
    if data[:8] != b"\x89PNG\r\n\x1a\n":
        raise SystemExit(f"{path}: not a PNG")

    pos, idat, width, height = 8, bytearray(), None, None
    while pos < len(data):
        (length,) = struct.unpack(">I", data[pos : pos + 4])
        kind = data[pos + 4 : pos + 8]
        chunk = data[pos + 8 : pos + 8 + length]
        if kind == b"IHDR":
            width, height, depth, colour, _, _, interlace = struct.unpack(
                ">IIBBBBB", chunk
            )
            if (depth, colour, interlace) != (8, 6, 0):
                raise SystemExit(
                    f"{path}: need 8-bit RGBA non-interlaced, got "
                    f"depth={depth} colour={colour} interlace={interlace}"
                )
        elif kind == b"IDAT":
            idat += chunk
        elif kind == b"IEND":
            break
        pos += 12 + length

    raw = zlib.decompress(bytes(idat))
    bpp, stride = 4, width * 4
    out = bytearray(height * stride)
    prev = bytearray(stride)
    read = 0

    for y in range(height):
        filter_type = raw[read]
        read += 1
        line = bytearray(raw[read : read + stride])
        read += stride

        if filter_type == 1:  # Sub
            for i in range(bpp, stride):
                line[i] = (line[i] + line[i - bpp]) & 0xFF
        elif filter_type == 2:  # Up
            for i in range(stride):
                line[i] = (line[i] + prev[i]) & 0xFF
        elif filter_type == 3:  # Average
            for i in range(stride):
                left = line[i - bpp] if i >= bpp else 0
                line[i] = (line[i] + ((left + prev[i]) >> 1)) & 0xFF
        elif filter_type == 4:  # Paeth
            for i in range(stride):
                left = line[i - bpp] if i >= bpp else 0
                up = prev[i]
                upleft = prev[i - bpp] if i >= bpp else 0
                pa = abs(up - upleft)
                pb = abs(left - upleft)
                pc = abs(left + up - 2 * upleft)
                if pa <= pb and pa <= pc:
                    pred = left
                elif pb <= pc:
                    pred = up
                else:
                    pred = upleft
                line[i] = (line[i] + pred) & 0xFF
        elif filter_type != 0:
            raise SystemExit(f"{path}: bad filter type {filter_type} on row {y}")

        out[y * stride : (y + 1) * stride] = line
        prev = line

    return width, height, out


def alpha_bbox(width, height, pixels, threshold):
    stride = width * 4
    left, top, right, bottom = width, height, -1, -1

    for y in range(height):
        row = y * stride
        for x in range(width):
            if pixels[row + x * 4 + 3] > threshold:
                if x < left:
                    left = x
                if x > right:
                    right = x
                if y < top:
                    top = y
                if y > bottom:
                    bottom = y

    if right < 0:
        raise SystemExit("image is fully transparent")
    return left, top, right - left + 1, bottom - top + 1


def main():
    if len(sys.argv) < 2:
        raise SystemExit("usage: alpha-bbox.py <png> [alpha-threshold]")
    threshold = int(sys.argv[2]) if len(sys.argv) > 2 else 8
    width, height, pixels = decode_rgba(sys.argv[1])
    print(*alpha_bbox(width, height, pixels, threshold))


if __name__ == "__main__":
    main()
