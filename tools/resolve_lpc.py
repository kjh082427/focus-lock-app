"""Fill tools/lpc_recipe.json with resolved LPC layer data, and list the PNGs to download.

usage: python3 -I tools/resolve_lpc.py <recipe> <lpc_root> <files.txt> [<credits.md> <credits.txt>]

<lpc_root> holds the LPC generator's sheet_definitions/, palette_definitions/ and CREDITS.csv
(read as data only). <files.txt> lists every spritesheets/... PNG path in that repository.
For every part reference in the recipe this adds "title", "layers" (zPos, frame size, file per
gender per animation), "recolor" ([from, to] hex pairs) and "credits"; then rewrites the recipe
and prints one spritesheets/... path per line for every file the recipe uses.
With the two extra paths it also writes the credits table (markdown) and the same as plain text.
"""
import csv
import glob
import json
import os
import sys

# custom LPC animations we use -> (animation they stand for, frame size in px)
CUSTOM = {"walk_128": ("walk", 128), "slash_128": ("slash", 128),
          "slash_oversize": ("slash", 192), "thrust_oversize": ("thrust", 192)}


def layer_file(path, anim, variant, custom):
    """Path (without spritesheets/) of one layer's sheet, following the generator's layout."""
    if custom:
        return path + variant + ".png" if variant else path.rstrip("/") + ".png"
    return f"{path}{anim}/{variant}.png" if variant else f"{path}{anim}.png"


def resolve_layers(d, variant, gender, anim, files):
    """[(zPos, frame px, file)] of one definition for one gender and animation."""
    layers = [d[k] for k in sorted(d, key=lambda k: int(k[6:]) if k.startswith("layer_") else 0)
              if k.startswith("layer_")]
    custom = [L for L in layers if CUSTOM.get(L.get("custom_animation"), ("",))[0] == anim]
    out = []
    if custom:
        for L in custom:
            f = layer_file(L[gender], anim, variant, True)
            if "spritesheets/" + f not in files:
                sys.exit(f"missing custom sheet {f} ({d['name']}, {gender}, {anim})")
            out.append((L["zPos"], CUSTOM[L["custom_animation"]][1], f, L[gender]))
    else:
        for L in layers:
            if L.get("custom_animation") or gender not in L:
                continue
            f = layer_file(L[gender], anim, variant, False)
            if "spritesheets/" + f in files:
                out.append((L["zPos"], 64, f, L[gender]))
    if not out:
        sys.exit(f"no sheet for {d['name']} ({gender}, {anim}, variant {variant})")
    return out


def recolor_pairs(d, colors, root):
    rc = d.get("recolors") or {}
    entries = [rc] if "material" in rc else [v for k, v in rc.items() if k.startswith("color_")]
    pairs = []
    for material, target in colors.items():
        e = next((e for e in entries if e.get("material") == material), None)
        if e is None:
            sys.exit(f"{d['name']} has no {material} recolor")
        meta = json.load(open(f"{root}/palette_definitions/{material}/meta_{material}.json"))
        base = e.get("base") or meta["base"]
        first = base.split(".")[0] if "." in base else meta["default"]  # palette set searched first
        base = base.split(".")[-1]
        pal = {}
        paths = sorted(glob.glob(f"{root}/palette_definitions/{material}/{material}_*.json"))
        for p in sorted(paths, key=lambda p: not p.endswith(f"_{first}.json")):
            for k, v in json.load(open(p)).items():
                pal.setdefault(k, v)
        if base not in pal or target not in pal or len(pal[base]) != len(pal[target]):
            sys.exit(f"palette {material}: cannot map {base} -> {target}")
        if base != target:
            pairs += [[a, b] for a, b in zip(pal[base], pal[target])]
    return pairs


def credit_rows(dirs, rows):
    """One credit per (folder, authors, urls, licences) found in CREDITS.csv for each folder."""
    out = []
    for dr in dirs:
        hits = [r for r in rows if r["filename"].startswith(dr)]
        if not hits:
            sys.exit(f"no CREDITS.csv row for {dr}")
        for r in hits:
            c = {k: r[k].strip() for k in ("authors", "licenses", "urls")}
            c["dir"] = dr
            if c not in out:
                out.append(c)
    return out


REPO = "https://github.com/LiberatedPixelCup/Universal-LPC-Spritesheet-Character-Generator"
CHECKED = "2026-12-20"
# art that does not come from the LPC repository
EXTRA_ROWS = [
    ("bg_far.png, bg_ground.png", "focus-lock-app (자체 제작, tools/make_bg.py)", "흐르는 배경", "-", "자체 제작(외부 소스 없음)"),
    ("art/source/effects/starsteel_spells/", "StarsteelGaming", "Spell Effects", "https://opengameart.org/content/spell-effects-by-starsteelgaming", "CC0"),
    ("art/source/effects/cethiel_slash/", "Cethiel", "Weapon Slash - Effect", "https://opengameart.org/content/weapon-slash-effect", "CC0"),
]


def pick_license(licenses):
    """CC-BY-SA 3.0 where offered (Ruling R4), else the most permissive attribution licence listed."""
    ls = [x.strip() for x in licenses.split(",")]
    if any("NC" in x or "ND" in x for x in ls):
        sys.exit(f"non-commercial / no-derivatives licence: {licenses}")
    for pref in ("CC-BY-SA 3.0", "CC0", "CC-BY 4.0", "CC-BY 3.0", "CC-BY 3.0+", "CC-BY-SA 4.0", "GPL 3.0", "OGA-BY 3.0"):
        if pref in ls:
            return pref
    sys.exit(f"no usable licence in: {licenses}")


def credit_table(parts):
    """Rows (folders, authors, title, urls, licence): credits with the same title, authors, urls and
    licences are merged and list every folder they cover."""
    groups = {}
    for p in parts:
        for c in p["credits"]:
            key = (f"LPC: {p['title']}", c["authors"], c["urls"], c["licenses"])
            dirs = groups.setdefault(key, [])
            if c["dir"] not in dirs:
                dirs.append(c["dir"])
    rows = [(sorted(dirs), a.replace(",", ", "), t, u.replace(",", " "), pick_license(l))
            for (t, a, u, l), dirs in groups.items()]
    return sorted(rows) + [([r[0]],) + r[1:] for r in EXTRA_ROWS]


def uncovered(files, rows):
    """Files (spritesheets-relative) that no credit row's folder covers."""
    return sorted(f for f in files if not any(f.startswith(d) for r in rows for d in r[0]))


def all_parts(recipe):
    parts = [p for b in recipe["bases"].values() for ps in b.values() for p in ps]
    return parts + [p for ps in list(recipe["items"].values()) + list(recipe["monsters"].values()) for p in ps]


def write_credits(recipe, md_path, txt_path, used):
    rows = credit_table(all_parts(recipe))
    missing = uncovered(used, rows)
    if missing:
        sys.exit("files without a credit row: " + ", ".join(missing))
    head = ("그림 출처. 캐릭터·아이템·몬스터는 Universal LPC Spritesheet Character Generator(" + REPO + ")의 "
            "부품을 겹치고 색을 바꿔 만든 수정본이며, 같은 조건(아래 라이선스)으로 공개한다. "
            f"작가·라이선스·URL은 그 저장소의 CREDITS.csv에서 옮겼다(확인 날짜 {CHECKED}). "
            "LPC 파일 칸의 폴더는 art/source/spritesheets/ 아래 경로다.")
    md = ["# 그림 출처 (CREDITS)", "", head, "",
          "| 파일 | 작가 | 제목 | URL | 라이선스 | 확인 날짜 |", "|---|---|---|---|---|---|"]
    md += ["| " + "<br>".join(f"`{d}`" for d in ds) + f" | {a} | {t} | {u} | {l} | {CHECKED} |"
           for ds, a, t, u, l in rows]
    md += ["", "## 참고", ""] + [f"- {n}" for n in recipe.get("notes", [])]
    with open(md_path, "w") as f:
        f.write("\n".join(md) + "\n")
    txt = [head, ""] + recipe.get("notes", []) + [""]
    for ds, a, t, u, l in rows:
        txt += [t, "  파일: " + ", ".join(ds), f"  작가: {a}", f"  라이선스: {l}", f"  URL: {u}", ""]
    with open(txt_path, "w") as f:
        f.write("\n".join(txt))


def main(recipe_path, root, files_txt, credits_md=None, credits_txt=None):
    recipe = json.load(open(recipe_path))
    files = set(open(files_txt).read().split())
    defs = {os.path.basename(p)[:-5]: p for p in glob.glob(f"{root}/sheet_definitions/**/*.json", recursive=True)}
    rows = list(csv.DictReader(open(f"{root}/CREDITS.csv", newline="")))
    used = set()

    def fill(part, genders, anims):
        d = json.load(open(defs[part["def"]]))
        part["title"] = d["name"]
        part["layers"] = {}
        dirs = []
        for g in genders:
            part["layers"][g] = {}
            for a in anims:
                ls = resolve_layers(d, part.get("variant"), g, a, files)
                part["layers"][g][a] = [{"z": z, "frame": fr, "file": f} for z, fr, f, _ in ls]
                used.update(f for _, _, f, _ in ls)
                dirs += [dr for *_, dr in ls if dr not in dirs]
        part["recolor"] = recolor_pairs(d, part.get("colors", {}), root)
        part["credits"] = credit_rows(dirs, rows)

    for cls, by_gender in recipe["bases"].items():
        anims = sorted({a for a, _ in recipe["poses"][cls].values()})
        for g, parts in by_gender.items():
            for p in parts:
                fill(p, [g], anims)
    for item_id, parts in recipe["items"].items():
        anims = sorted({a for a, _ in recipe["poses"][item_id.split("_")[0]].values()})
        for p in parts:
            fill(p, recipe["genders"], anims)
    for parts in recipe["monsters"].values():
        for p in parts:
            fill(p, ["male"], sorted({a for a, _ in recipe["monster_poses"].values()}))

    with open(recipe_path, "w") as f:
        json.dump(recipe, f, indent=1, ensure_ascii=False)
        f.write("\n")
    if credits_md:
        write_credits(recipe, credits_md, credits_txt, used)
    print("\n".join("spritesheets/" + u for u in sorted(used)))


if __name__ == "__main__":
    if len(sys.argv) == 2 and sys.argv[1] == "--selftest":
        assert layer_file("a/b/", "walk", None, False) == "a/b/walk.png"
        assert layer_file("a/b/", "walk", "iron", False) == "a/b/walk/iron.png"
        assert layer_file("a/fg/", "slash", None, True) == "a/fg.png"
        assert layer_file("a/fg/", "slash", "iron", True) == "a/fg/iron.png"
        d = {"name": "t", "layer_1": {"zPos": 140, "male": "w/u/"},
             "layer_2": {"zPos": 150, "custom_animation": "slash_128", "male": "w/s/"}}
        fs = {"spritesheets/w/u/walk/x.png", "spritesheets/w/u/slash/x.png", "spritesheets/w/s/x.png"}
        assert resolve_layers(d, "x", "male", "walk", fs) == [(140, 64, "w/u/walk/x.png", "w/u/")]
        assert resolve_layers(d, "x", "male", "slash", fs) == [(150, 128, "w/s/x.png", "w/s/")]  # custom wins
        assert pick_license("OGA-BY 3.0,CC-BY-SA 3.0,GPL 3.0") == "CC-BY-SA 3.0"
        assert pick_license("OGA-BY 3.0+,GPL 3.0,CC-BY 4.0") == "CC-BY 4.0"
        assert pick_license("OGA-BY 3.0") == "OGA-BY 3.0"
        rows = [{"filename": "h/a/walk.png", "authors": "x", "licenses": "CC0", "urls": "u"},
                {"filename": "h/b/walk.png", "authors": "x", "licenses": "CC0", "urls": "u"},
                {"filename": "h/c/walk.png", "authors": "x", "licenses": "CC-BY 3.0", "urls": "u"}]
        parts = [{"title": "T", "credits": credit_rows(["h/a/", "h/b/", "h/c/"], rows)}]
        t = credit_table(parts)
        assert [r[0] for r in t[:2]] == [["h/a/", "h/b/"], ["h/c/"]], t  # licences differ -> not merged
        assert uncovered({"h/b/walk.png", "h/c/walk.png"}, t) == []
        assert uncovered({"h/d/walk.png"}, t) == ["h/d/walk.png"]
        print("selftest ok")
    else:
        main(*sys.argv[1:])
