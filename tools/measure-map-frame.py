"""Measure the stone frame: bbox, band thickness, mortar joints, leaf extents."""
import sys
import numpy as np
from PIL import Image

SRC = sys.argv[1] if len(sys.argv) > 1 else "Green checkmark button.webp"   # the frame master
im = Image.open(SRC).convert("RGBA")
a = np.array(im)
alpha = a[..., 3] > 40
H, W = alpha.shape
ys, xs = np.where(alpha)
x0, x1, y0, y1 = xs.min(), xs.max(), ys.min(), ys.max()
print(f"canvas {W}x{H}  frame bbox x[{x0},{x1}] y[{y0},{y1}]  outer {x1-x0+1}x{y1-y0+1}")

# Leaves = strongly green pixels.
r, g, b = a[..., 0].astype(int), a[..., 1].astype(int), a[..., 2].astype(int)
leaf = alpha & (g > r + 25) & (g > b + 40)
cx, cy = (x0 + x1) // 2, (y0 + y1) // 2
for name, sx, sy in [("TL", lambda x: x < cx, lambda y: y < cy), ("TR", lambda x: x >= cx, lambda y: y < cy),
                     ("BL", lambda x: x < cx, lambda y: y >= cy), ("BR", lambda x: x >= cx, lambda y: y >= cy)]:
    m = np.zeros_like(leaf)
    yy, xx = np.where(leaf)
    sel = np.array([sx(x) and sy(y) for x, y in zip(xx, yy)])
    lx, ly = xx[sel], yy[sel]
    print(f"leaf {name}: x[{lx.min()},{lx.max()}] y[{ly.min()},{ly.max()}]  "
          f"reach from outer corner: dx={(lx.max()-x0) if name[1]=='L' else (x1-lx.min())} "
          f"dy={(ly.max()-y0) if name[0]=='T' else (y1-ly.min())}")

# Band thickness along the middle of each side (first opaque run from the outside).
def run_from(line_alpha, start):
    n = len(line_alpha)
    i = start
    while i < n and not line_alpha[i]:
        i += 1
    j = i
    while j < n and line_alpha[j]:
        j += 1
    return i, j  # [i, j) first opaque run

top = run_from(alpha[:, cx], 0)
bot_i, bot_j = run_from(alpha[::-1, cx], 0)
left = run_from(alpha[cy, :], 0)
rgt_i, rgt_j = run_from(alpha[cy, ::-1], 0)
print("thickness top", top[1]-top[0], "bottom", bot_j-bot_i, "left", left[1]-left[0], "right", rgt_j-rgt_i)
print("inner opening x[%d,%d] y[%d,%d]" % (left[1], W-rgt_j, top[1], H-bot_j))

# Mortar joints: dark thin vertical lines in the top band -> luminance minima per column.
def joints(strip, axis_len, off):
    lum = (0.299 * strip[..., 0] + 0.587 * strip[..., 1] + 0.114 * strip[..., 2])
    op = strip[..., 3] > 200
    col = np.where(op.sum(axis=0) > 0, (lum * op).sum(axis=0) / np.maximum(op.sum(axis=0), 1), 255)
    k = 5
    sm = np.convolve(col, np.ones(k) / k, mode="same")
    out = []
    for i in range(12, len(sm) - 12):
        if sm[i] == sm[i - 12:i + 13].min() and sm[i] < np.median(sm[sm < 255]) - 14:
            out.append(i + off)
    # dedupe
    ded = []
    for p in out:
        if not ded or p - ded[-1] > 20:
            ded.append(p)
    return ded

t_mid = (top[0] + top[1]) // 2
strip = a[t_mid - 12:t_mid + 12, :, :]
print("top-edge joints x:", joints(strip, W, 0))
b_mid = H - 1 - (bot_i + bot_j) // 2
strip = a[b_mid - 12:b_mid + 12, :, :]
print("bottom-edge joints x:", joints(strip, W, 0))

def vjoints(x_mid):
    strip = a[:, x_mid - 12:x_mid + 12, :]
    strip = np.transpose(strip, (1, 0, 2))
    return joints(strip, H, 0)

print("left-edge joints y:", vjoints((left[0] + left[1]) // 2))
print("right-edge joints y:", vjoints(W - 1 - (rgt_i + rgt_j) // 2))
