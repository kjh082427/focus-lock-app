"""Bake attack effects fx_<kind><1..3>.png (48x48 RGBA) from the CC0 sources in art/source/effects.

usage: python3 -I tools/make_fx.py <effects_dir> <out_dir>
"""
import os
import sys

from PIL import Image, ImageOps

C = 48
SPELL, SLASH = "starsteel_spells", "cethiel_slash"
STEEL = ((120, 150, 190), (255, 255, 255))
PURPLE = ((92, 40, 160), (236, 214, 255))
PALE = ((150, 170, 220), (255, 255, 255))
# kind: (folder, files, size after scaling (w, h), rotation, duotone or None)
FX = {
    "slash": (SLASH, ("Classic_10", "Classic_11", "Classic_12"), (40, 48), 0, STEEL),
    "stab": (SLASH, ("Classic_26", "Classic_27", "Classic_29"), (40, 48), -45, STEEL),
    "fire": (SPELL, ("Fireball4", "Fireball5", "Fireball8"), (44, 22), 0, None),
    "ice": (SPELL, ("Icespear2", "Icespear3", "Icespear4"), (40, 20), 0, None),
    "bolt": (SPELL, ("Thundersphere2", "Thundersphere3", "Thundersphere4"), (48, 24), 0, PURPLE),
    "orb": (SPELL, ("Thundersphere1", "Thundersphere7", "Thundersphere1"), (40, 20), 0, PALE),
    "hit": (SPELL, ("Thundersphere2", "Thundersphere4", "Thundersphere7"), (64, 32), 0, PALE),
}


def duotone(im, pair):
    a = im.getchannel("A")
    out = ImageOps.colorize(ImageOps.autocontrast(ImageOps.grayscale(im.convert("RGB")), mask=a.point(lambda v: 255 if v > 40 else 0)), *pair)
    out.putalpha(a)
    return out


def bake(src, spec):
    folder, files, size, rot, pair = spec
    for f in files:
        im = Image.open(os.path.join(src, folder, f + ".png")).convert("RGBA")
        if rot:
            im = im.rotate(rot, Image.BICUBIC, expand=True)
            im = im.crop(im.getchannel("A").getbbox())
            size = (size[0], max(1, round(im.height * size[0] / im.width)))
        im = im.resize(size, Image.BOX if folder == SLASH else Image.NEAREST)
        # hard alpha steps keep the soft slash art looking like pixels next to the LPC sprites
        im.putalpha(im.getchannel("A").point(lambda v: 0 if v < 48 else 150 if v < 130 else 235))
        if pair:
            im = duotone(im, pair)
        out = Image.new("RGBA", (C, C))
        out.paste(im, ((C - im.width) // 2, (C - im.height) // 2))
        yield out


if __name__ == "__main__":
    for kind, spec in FX.items():
        for i, im in enumerate(bake(sys.argv[1], spec), 1):
            assert im.getchannel("A").getbbox(), kind
            im.save(os.path.join(sys.argv[2], f"fx_{kind}{i}.png"))
    print(f"wrote {3 * len(FX)} effects")
