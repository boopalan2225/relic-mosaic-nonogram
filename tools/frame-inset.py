#!/usr/bin/env python3
"""Measure the flat field inside a board-frame master.

`FrameInset*` in PuzzleBoardDrawing.kt says the grid must stay off the
gold, and that the numbers were measured rather than guessed. This is the
measurement. Run it whenever a plaque master is added or repainted:

    python3 tools/frame-inset.py app/src/main/res/drawable-nodpi/puzzle_board_frame_*.webp

Both masters must come back with values the committed constants clear --
there is one set of constants for both, because `layoutBoard` and
`boardAspectRatio` have to agree about where the field is and a per-asset
set is two chances for the frame to stop fitting what it frames.

Gold is found by **saturation**, not by red-minus-blue. The parchment
master's own field is a warm cream whose red runs 60-80 ahead of its blue,
which a red-minus-blue threshold happily reports as frame gold -- that
mistake measures the parchment plaque's left edge at 0.176 instead of
0.060. Saturation separates them cleanly: parchment sits near 0.32, the
gold rule near 0.60, and the teal master's field is cold so it never
competes at all.

Requires Pillow.
"""

import sys

from PIL import Image

GOLD_SATURATION = 0.45


def is_frame(pixel: tuple[int, int, int, int]) -> bool:
    """True for frame gold, and for the transparent margin around it."""
    red, green, blue, alpha = pixel
    if alpha < 128:
        return True
    high, low = max(red, green, blue), min(red, green, blue)
    saturation = 0.0 if high == 0 else (high - low) / high
    return red > blue and saturation > GOLD_SATURATION


def centre_run(line: list[tuple[int, int, int, int]]) -> tuple[int, int]:
    """The contiguous non-frame run straddling the middle of `line`."""
    middle = len(line) // 2
    start = middle
    while start > 0 and not is_frame(line[start - 1]):
        start -= 1
    end = middle
    while end < len(line) - 1 and not is_frame(line[end + 1]):
        end += 1
    return start, end + 1


def measure(path: str) -> None:
    image = Image.open(path).convert("RGBA")
    width, height = image.size
    pixels = image.load()

    left, right = centre_run([pixels[x, height // 2] for x in range(width)])
    top, bottom = centre_run([pixels[width // 2, y] for y in range(height)])

    print(path)
    print(
        f"    left={left / width:.3f} right={1 - right / width:.3f} "
        f"top={top / height:.3f} bottom={1 - bottom / height:.3f}"
    )
    print(
        "    note: the committed constants are deliberately more generous "
        "than these,\n          and FrameInsetBottom more so again -- the "
        "teal master rules a gold\n          flourish *inside* its own field "
        "along the bottom edge."
    )


if __name__ == "__main__":
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    for argument in sys.argv[1:]:
        measure(argument)
