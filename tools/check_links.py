"""Check relative links in docs/**/*.md and art/CREDITS.md.

usage: python3 -I tools/check_links.py [repo_root]   (default: current folder)
       python3 -I tools/check_links.py --selftest
Looks at [text](path) and <path> links, resolves them against the linking file's folder,
ignores http(s)/mailto/anchor-only links, strips #anchors. Exit 1 and list broken ones.
"""
import glob
import os
import re
import sys
import tempfile

LINK = re.compile(r"\[[^\]]*\]\(([^)\s]+)(?:\s+\"[^\"]*\")?\)|<([^<>\s]+)>")
SKIP = re.compile(r"^(https?:|mailto:|#)")
FENCE = re.compile(r"^\s*(```|~~~)")


def broken(root):
    files = glob.glob(os.path.join(root, "docs", "**", "*.md"), recursive=True)
    credits = os.path.join(root, "art", "CREDITS.md")
    if os.path.isfile(credits):
        files.append(credits)
    out = []
    for f in sorted(files):
        fenced = False
        for no, line in enumerate(open(f, encoding="utf-8"), 1):
            if FENCE.match(line):
                fenced = not fenced
            if fenced:
                continue
            for m in LINK.finditer(re.sub(r"`[^`]*`", "", line)):
                t = (m.group(1) or m.group(2)).split("#")[0]
                # <...> only counts when it looks like a file path
                if not t or SKIP.match(m.group(1) or m.group(2)) or (m.group(2) and "/" not in t and "." not in t):
                    continue
                if not os.path.exists(os.path.join(os.path.dirname(f), t)):
                    out.append(f"{os.path.relpath(f, root)}:{no}: {t}")
    return out


def selftest():
    with tempfile.TemporaryDirectory() as d:
        os.makedirs(os.path.join(d, "docs", "a"))
        open(os.path.join(d, "docs", "b.md"), "w").write("x")
        open(os.path.join(d, "docs", "a", "ok.md"), "w").write(
            "[ok](../b.md#h) [web](https://x.y/z) [top](#t) `[c](no.md)` <../b.md>\n```\n[f](no.md)\n```\n")
        assert broken(d) == []
        open(os.path.join(d, "docs", "a", "bad.md"), "w").write("[x](missing.md) <gone.md>\n")
        assert [b.split(": ")[1] for b in broken(d)] == ["missing.md", "gone.md"], broken(d)
    print("selftest ok")


if __name__ == "__main__":
    if sys.argv[1:] == ["--selftest"]:
        selftest()
    else:
        bad = broken(sys.argv[1] if len(sys.argv) > 1 else ".")
        print("\n".join(bad) or "no broken links")
        sys.exit(1 if bad else 0)
