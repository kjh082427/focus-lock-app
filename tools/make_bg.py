"""Draw the battle background bg_field (256x128 opaque pixel art: sky, clouds, hills, grass).

usage: python3 -I tools/make_bg.py <out_png>
Deterministic: no randomness. The grass starts at y=88 so LPC feet (y≈94 on the 128 canvas)
stand on it when the app scales background and sprites by the same factor.
"""
import math
import sys

from PIL import Image, ImageDraw

W, H, GROUND = 256, 128, 88
SKY = [(110, 170, 230), (130, 185, 235), (150, 200, 240), (172, 214, 244)]
CLOUD, CLOUD_SHADE = (250, 252, 255), (214, 228, 242)
HILL_FAR, HILL_NEAR = (120, 170, 120), (84, 142, 78)
GRASS, GRASS_DARK, GRASS_LIGHT, DIRT = (98, 168, 72), (70, 132, 54), (140, 200, 96), (126, 92, 58)


def draw():
    im = Image.new("RGBA", (W, H))
    d = ImageDraw.Draw(im)
    band = GROUND // len(SKY)
    for i, c in enumerate(SKY):  # banded sky, lighter toward the horizon
        d.rectangle((0, i * band, W - 1, GROUND - 1 if i == len(SKY) - 1 else (i + 1) * band - 1), fill=c)
    for cx, cy, s in ((40, 18, 1.0), (150, 12, 1.3), (215, 30, 0.8)):  # clouds from overlapping ellipses
        for dx, dy, rx, ry in ((0, 0, 14, 5), (-9, 2, 9, 4), (10, 2, 10, 4), (2, -3, 8, 4)):
            x, y = cx + dx * s, cy + dy * s
            d.ellipse((x - rx * s, y - ry * s + 1, x + rx * s, y + ry * s + 1), fill=CLOUD_SHADE)
            d.ellipse((x - rx * s, y - ry * s, x + rx * s, y + ry * s - 1), fill=CLOUD)
    for x in range(W):  # two rows of rolling hills (tile horizontally: periods divide 256)
        far = int(GROUND - 22 - 8 * math.sin(2 * math.pi * x / 128) - 4 * math.sin(2 * math.pi * x / 64))
        near = int(GROUND - 10 - 6 * math.sin(2 * math.pi * (x + 40) / 256 * 3) - 2 * math.sin(2 * math.pi * x / 32))
        d.line((x, far, x, GROUND - 1), fill=HILL_FAR)
        d.line((x, near, x, GROUND - 1), fill=HILL_NEAR)
    d.rectangle((0, GROUND, W - 1, H - 1), fill=GRASS)
    d.line((0, GROUND, W - 1, GROUND), fill=GRASS_LIGHT)
    for x in range(0, W, 3):  # tufts and soil specks on a fixed pattern
        h = (x * 7) % 5
        y = GROUND + 4 + (x * 13) % (H - GROUND - 8)
        d.line((x, y, x, y - 1 - h % 3), fill=GRASS_DARK if h % 2 else GRASS_LIGHT)
        if x % 21 == 0:
            d.point((x + 1, y + 2), fill=DIRT)
    return im


if __name__ == "__main__":
    if sys.argv[1:] == ["--selftest"]:
        a, b = draw(), draw()
        assert a.size == (W, H) and a.tobytes() == b.tobytes()
        assert a.getchannel("A").getextrema() == (255, 255)
        print("selftest ok")
    else:
        draw().save(sys.argv[1])
