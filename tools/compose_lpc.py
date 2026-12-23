"""Bake the app's character, item and monster PNGs from LPC sheets.

usage: python3 -I tools/compose_lpc.py <recipe> <source_dir> <out_dir>
       python3 -I tools/compose_lpc.py --selftest

<recipe> is tools/lpc_recipe.json after tools/resolve_lpc.py filled in its layers;
<source_dir> holds the downloaded spritesheets/... files (art/source).
Every output is a <canvas>x<canvas> RGBA PNG. Item images keep only what shows over the base
character: item pixels under a base part with a higher zPos are erased (see art decisions).
"""
import json
import os
import sys

from PIL import Image, ImageChops


def place_frame(sheet, frame, row, col, canvas=128):
    """Cut one frame and put it on the canvas: 64px frames centred, 128 as is, 192 cropped to the centre."""
    if sheet.height == frame:  # single-row sheet (hurt)
        row = 0
    if col < 0:
        col += sheet.width // frame
    cell = sheet.crop((col * frame, row * frame, (col + 1) * frame, (row + 1) * frame))
    off = (canvas - frame) // 2
    if off >= 0:
        out = Image.new("RGBA", (canvas, canvas))
        out.paste(cell, (off, off))
        return out
    return cell.crop((-off, -off, -off + canvas, -off + canvas))


def recolor(img, pairs):
    """Replace each source palette colour (±1 per channel) by its target. Returns (image, pixels changed)."""
    if not pairs:
        return img, 0
    table = {}
    for src, dst in pairs:
        s = tuple(int(src[i:i + 2], 16) for i in (1, 3, 5))
        d = tuple(int(dst[i:i + 2], 16) for i in (1, 3, 5))
        for dr in (-1, 0, 1):
            for dg in (-1, 0, 1):
                for db in (-1, 0, 1):
                    table.setdefault((s[0] + dr, s[1] + dg, s[2] + db), d)
    changed = 0
    data = bytearray(img.tobytes())
    for i in range(0, len(data), 4):
        t = table.get((data[i], data[i + 1], data[i + 2])) if data[i + 3] else None
        if t:
            changed += 1
            data[i:i + 3] = bytes(t)
    return Image.frombytes("RGBA", img.size, bytes(data)), changed


def erase_under(img, covers):
    """Make img transparent wherever any of the cover images has a non-transparent pixel."""
    if not covers:
        return img
    cover = covers[0].getchannel("A")
    for c in covers[1:]:
        cover = ImageChops.lighter(cover, c.getchannel("A"))
    cover = cover.point(lambda v: 255 if v else 0)
    out = img.copy()
    out.putalpha(ImageChops.subtract(img.getchannel("A"), cover))
    return out


def stack(layers, canvas):
    out = Image.new("RGBA", (canvas, canvas))
    for _, im in sorted(layers, key=lambda t: t[0]):  # stable: recipe order breaks zPos ties
        out = Image.alpha_composite(out, im)
    return out


class Sheets:
    def __init__(self, src):
        self.src, self.cache = src, {}

    def get(self, file, pairs):
        key = (file, json.dumps(pairs))
        if key not in self.cache:
            im = Image.open(os.path.join(self.src, "spritesheets", file)).convert("RGBA")
            im, changed = recolor(im, pairs)
            if pairs and not changed:
                sys.exit(f"recolor matched no pixel in {file}: source does not use the base palette")
            self.cache[key] = im
        return self.cache[key]


def part_layers(sheets, parts, gender, anim, row, col, canvas):
    out = []
    for p in parts:
        for L in p["layers"][gender][anim]:
            out.append((L["z"], place_frame(sheets.get(L["file"], p["recolor"]), L["frame"], row, col, canvas)))
    return out


def supports(parts, gender, anim):
    return all(anim in p["layers"][gender] for p in parts)


def save(img, out_dir, name):
    if img.getchannel("A").getbbox() is None:
        sys.exit(f"{name} is empty")
    img.save(os.path.join(out_dir, name + ".png"))


def main(recipe_path, src, out_dir):
    r = json.load(open(recipe_path))
    canvas, crow, mrow = r["canvas"], r["row"]["character"], r["row"]["monster"]
    sheets = Sheets(src)
    os.makedirs(out_dir, exist_ok=True)
    n = 0
    for cls, poses in r["poses"].items():
        items = {i: parts for i, parts in r["items"].items() if i.split("_")[0] == cls}
        for g in r["genders"]:
            for pose, (anim, col) in poses.items():
                base = part_layers(sheets, r["bases"][cls][g], g, anim, crow, col, canvas)
                save(stack(base, canvas), out_dir, f"{cls}_{g}_base_{pose}")
                n += 1
                for item_id, parts in items.items():
                    if not supports(parts, g, anim):  # staffs have no casting pose: casting is bare-handed
                        continue
                    own = part_layers(sheets, parts, g, anim, crow, col, canvas)
                    own = [(z, erase_under(im, [b for bz, b in base if bz > z])) for z, im in own]
                    save(stack(own, canvas), out_dir, f"{item_id}_{g}_{pose}")
                    n += 1
    for name, parts in r["monsters"].items():
        for pose, (anim, col) in r["monster_poses"].items():
            save(stack(part_layers(sheets, parts, "male", anim, mrow, col, canvas), canvas),
                 out_dir, f"monster_{name}_{pose}")
            n += 1
    print(f"wrote {n} images")


def selftest():
    sheet = Image.new("RGBA", (64 * 3, 64 * 2))
    sheet.putpixel((64 * 2 + 5, 64 + 7), (1, 2, 3, 255))  # row 1, col 2 (= col -1)
    f = place_frame(sheet, 64, 1, -1)
    assert f.size == (128, 128) and f.getpixel((32 + 5, 32 + 7)) == (1, 2, 3, 255)
    big = Image.new("RGBA", (192, 192))
    big.putpixel((40, 50), (9, 9, 9, 255))
    assert place_frame(big, 192, 0, 0).getpixel((8, 18)) == (9, 9, 9, 255)
    hurt = Image.new("RGBA", (128, 64))
    hurt.putpixel((70, 3), (4, 4, 4, 255))
    assert place_frame(hurt, 64, 1, -1).getpixel((32 + 6, 32 + 3)) == (4, 4, 4, 255)
    im = Image.new("RGBA", (2, 1))
    im.putdata([(0x10, 0x20, 0x31, 255), (0x50, 0x50, 0x50, 255)])
    out, n = recolor(im, [["#102030", "#AABBCC"]])
    assert n == 1 and [out.getpixel((x, 0)) for x in (0, 1)] == [(0xAA, 0xBB, 0xCC, 255), (0x50, 0x50, 0x50, 255)]
    item = Image.new("RGBA", (2, 1), (5, 5, 5, 255))
    cover = Image.new("RGBA", (2, 1))
    cover.putpixel((0, 0), (1, 1, 1, 10))
    assert [erase_under(item, [cover]).getpixel((x, 0))[3] for x in (0, 1)] == [0, 255]
    print("selftest ok")


if __name__ == "__main__":
    if sys.argv[1:] == ["--selftest"]:
        selftest()
    else:
        main(*sys.argv[1:])
