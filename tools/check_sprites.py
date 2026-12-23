"""Check that res/drawable-nodpi holds exactly the sprites the app expects.

usage: python3 -I tools/check_sprites.py <res_dir> [recipe]   (recipe defaults to tools/lpc_recipe.json)
       python3 -I tools/check_sprites.py --selftest
Exit 1 if any file is missing, unexpected, wrongly named, not RGBA, the wrong size or has no
transparent pixel (backgrounds are meant to be opaque and are exempt). Names follow SpriteLayers.kt.
"""
import json
import os
import re
import sys
import tempfile

from PIL import Image

NAME = re.compile(r"^[a-z0-9_]+$")


def expected(r):
    """{file name without .png: (width, height)}"""
    c = (r["canvas"], r["canvas"])
    out = {}
    for cls, poses in r["poses"].items():
        for g in r["genders"]:
            for pose, spec in poses.items():
                out[f"{cls}_{g}_base_{pose}"] = c
                for item_id, parts in r["items"].items():
                    # a part without this animation gets no image (staffs while casting)
                    if item_id.split("_")[0] == cls and all(spec[0] in p["layers"][g] for p in parts):
                        out[f"{item_id}_{g}_{pose}"] = c
    for name in r["monsters"]:
        for pose in r["monster_poses"]:
            out[f"monster_{name}_{pose}"] = c
    out.update({n: tuple(size) for n, size in r["backgrounds"].items()})
    out.update({f"fx_{k}{i}": tuple(r["effects"]["size"]) for k in r["effects"]["kinds"] for i in (1, 2, 3)})
    return out


def problems(res_dir, want, opaque=()):
    found = {f[:-4] for f in os.listdir(res_dir) if f.endswith(".png")} if os.path.isdir(res_dir) else set()
    out = [f"missing: {n}" for n in sorted(set(want) - found)]
    out += [f"unexpected: {n}" for n in sorted(found - set(want))]
    for n in sorted(found & set(want)):
        if not NAME.match(n):
            out.append(f"bad name: {n}")
        im = Image.open(os.path.join(res_dir, n + ".png"))
        if im.mode != "RGBA":
            out.append(f"not RGBA ({im.mode}): {n}")
        elif im.size != want[n]:
            out.append(f"size {im.size} != {want[n]}: {n}")
        elif n not in opaque and im.getchannel("A").getextrema()[0] != 0:
            out.append(f"no transparent pixel: {n}")
    return out


def selftest():
    with tempfile.TemporaryDirectory() as d:
        Image.new("RGBA", (4, 4)).save(os.path.join(d, "ok.png"))
        Image.new("RGBA", (2, 2)).save(os.path.join(d, "small.png"))
        Image.new("RGB", (4, 4)).save(os.path.join(d, "rgb.png"))
        Image.new("RGBA", (4, 4), (1, 1, 1, 255)).save(os.path.join(d, "solid.png"))
        Image.new("RGBA", (4, 4)).save(os.path.join(d, "extra.png"))
        want = {n: (4, 4) for n in ("ok", "small", "rgb", "solid", "gone")}
        assert problems(d, {"solid": (4, 4)}, opaque={"solid"}) == ["unexpected: extra", "unexpected: ok",
                                                                     "unexpected: rgb", "unexpected: small"]
        p = problems(d, want)
        assert p == ["missing: gone", "unexpected: extra", "not RGBA (RGB): rgb",
                     "size (2, 2) != (4, 4): small", "no transparent pixel: solid"], p
    r = {"canvas": 8, "genders": ["male"], "poses": {"mage": {"idle": ["walk", 0]}},
         "items": {"mage_feet_basic": [], "rogue_feet_basic": []},
         "monsters": {"orc": []}, "monster_poses": {"down": 0}, "backgrounds": {"bg": [16, 8]},
         "effects": {"size": [4, 4], "kinds": ["hit"]}}
    assert expected(r) == {"mage_male_base_idle": (8, 8), "mage_feet_basic_male_idle": (8, 8),
                           "monster_orc_down": (8, 8), "bg": (16, 8),
                           "fx_hit1": (4, 4), "fx_hit2": (4, 4), "fx_hit3": (4, 4)}
    print("selftest ok")


if __name__ == "__main__":
    if sys.argv[1:] == ["--selftest"]:
        selftest()
        sys.exit(0)
    recipe = sys.argv[2] if len(sys.argv) > 2 else os.path.join(os.path.dirname(os.path.abspath(__file__)), "lpc_recipe.json")
    r = json.load(open(recipe))
    want = expected(r)
    found = problems(sys.argv[1], want, opaque=set(r["backgrounds"]))
    for line in found:
        print(line)
    print(f"{len(want)} expected, {len(found)} problems")
    sys.exit(1 if found else 0)
