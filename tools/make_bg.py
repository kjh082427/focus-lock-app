"""Draw the scrolling battle background: bg_far (sky and hills) and bg_ground, both tile horizontally.

usage: python3 -I tools/make_bg.py <out_dir>
Deterministic, no randomness. Muted dusk colours so the scene stays quiet on every app theme.
"""
import math
import os
import sys

from PIL import Image, ImageDraw

W, FAR_H, GROUND_H = 256, 84, 28
SKY = [(52, 58, 98), (70, 74, 118), (96, 92, 138), (130, 112, 152), (168, 134, 158), (204, 160, 160)]
STAR, CLOUD = (176, 180, 214), (150, 136, 172)
HILL_FAR, HILL_NEAR = (88, 88, 132), (62, 70, 108)
GRASS, GRASS_LIGHT, GRASS_DARK = (92, 142, 96), (132, 180, 116), (66, 108, 80)
SOIL, SOIL_DARK, SOIL_LIGHT = (104, 78, 78), (82, 60, 66), (126, 96, 90)


def far():
    im = Image.new("RGBA", (W, FAR_H))
    d = ImageDraw.Draw(im)
    band = FAR_H / len(SKY)
    for i, c in enumerate(SKY):
        d.rectangle((0, round(i * band), W - 1, FAR_H - 1), fill=c)
    for i in range(14):
        d.point(((i * 53 + 11) % W, (i * 17 + 3) % 30), fill=STAR)
    for x0, y, n in ((30, 22, 34), (44, 19, 16), (148, 34, 44), (164, 31, 20)):
        d.rectangle((x0, y, x0 + n, y + 2), fill=CLOUD)
    t = 2 * math.pi / W  # every period divides W, so the tile has no seam
    for x in range(W):
        a = FAR_H - 26 - 7 * math.sin(2 * t * x) - 4 * math.sin(5 * t * x + 1)
        b = FAR_H - 11 - 5 * math.sin(3 * t * x + 2) - 2 * math.sin(8 * t * x)
        d.line((x, int(a), x, FAR_H - 1), fill=HILL_FAR)
        d.line((x, int(b), x, FAR_H - 1), fill=HILL_NEAR)
    return im


def ground():
    im = Image.new("RGBA", (W, GROUND_H), SOIL)
    d = ImageDraw.Draw(im)
    for row, y in enumerate((9, 16, 23)):  # brick-like soil blocks
        d.line((0, y, W - 1, y), fill=SOIL_DARK)
        for x in range(8 * (row % 2), W, 16):
            d.line((x, y, x, min(y + 6, GROUND_H - 1)), fill=SOIL_DARK)
            d.line((x + 2, y + 2, x + 6, y + 2), fill=SOIL_LIGHT)
    d.rectangle((0, 0, W - 1, 5), fill=GRASS)
    d.line((0, 0, W - 1, 0), fill=GRASS_LIGHT)
    for x in range(0, W, 8):  # uneven grass edge
        h = (x // 8 * 5) % 4
        d.rectangle((x, 6, x + 4, 6 + h), fill=GRASS_DARK)
        d.line((x + 5, 2, x + 5, 3), fill=GRASS_LIGHT)
    return im


if __name__ == "__main__":
    for name, im in (("bg_far", far()), ("bg_ground", ground())):
        assert im.getchannel("A").getextrema() == (255, 255)
        im.save(os.path.join(sys.argv[1], name + ".png"))
