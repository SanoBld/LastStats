"""
Downloads the Noto Sans fonts the website uses for every alphabet Google Sans Flex lacks, and writes
site/css/fonts-intl.css.

    python tools/site-fonts/fetch_fonts.py

Google Sans Flex (site/assets/fonts) only has the Latin alphabet. Pages in Russian, Arabic, Japanese,
Chinese... and the scrobble backup PDF need other fonts. They are stored in the site itself, split by
character ranges like Google Fonts does: a browser only downloads the pieces a page really shows.

Output:
    site/assets/fonts/noto/<family>-<weight>-<n>.woff2
    site/css/fonts-intl.css   (@font-face rules with unicode-range, relative urls)
Run it again to update the fonts; the old pieces are replaced.

Google serves variable fonts (a weight axis). Each piece is pinned to the weight of its @font-face rule
(400 or 700) and saved as a plain static font: smaller, and the PDF of the backup page (which cannot
apply a weight axis) gets the right weight instead of the font's default one (Thin for CJK).
Needs fontTools and brotli:  pip install fonttools brotli
To pin pieces already downloaded without downloading again:

    python tools/site-fonts/fetch_fonts.py --pin
"""
import io
import re
import sys
import urllib.request
from pathlib import Path

from fontTools.ttLib import TTFont
from fontTools.varLib import instancer

ROOT = Path(__file__).resolve().parents[2]
OUT_DIR = ROOT / "site" / "assets" / "fonts" / "noto"
CSS_OUT = ROOT / "site" / "css" / "fonts-intl.css"
WEIGHTS = "400;700"
# family -> subsets to keep (None = all). Noto Sans only fills what Google Sans Flex lacks.
FAMILIES = {
    "Noto Sans": {"cyrillic-ext", "cyrillic", "greek-ext", "greek", "latin-ext"},
    "Noto Sans Arabic": None,
    "Noto Sans Hebrew": None,
    "Noto Sans Thai": None,
    "Noto Sans JP": None,
    "Noto Sans SC": None,
    "Noto Sans TC": None,
    "Noto Sans KR": None,
}
# A recent browser: Google then answers with woff2 pieces and unicode-range.
UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36"


def get(url):
    req = urllib.request.Request(url, headers={"User-Agent": UA})
    with urllib.request.urlopen(req, timeout=60) as r:
        return r.read()


def pin(data, weight):
    """A static font at this weight, from a variable woff2 piece (unchanged when it is already static)."""
    font = TTFont(io.BytesIO(data))
    if "fvar" not in font:
        return data
    axes = {a.axisTag: a.defaultValue for a in font["fvar"].axes}
    if "wght" in axes:
        axes["wght"] = float(weight)
    font = instancer.instantiateVariableFont(font, axes, updateFontNames=False)
    font.flavor = "woff2"
    out = io.BytesIO()
    font.save(out)
    return out.getvalue()


def pin_existing():
    total = 0
    files = sorted(OUT_DIR.glob("*.woff2"))
    for i, path in enumerate(files, 1):
        weight = re.search(r"-(\d{3})-\d+\.woff2$", path.name).group(1)
        data = pin(path.read_bytes(), weight)
        path.write_bytes(data)
        total += len(data)
        if i % 100 == 0:
            print("%d / %d" % (i, len(files)))
    print("pinned %d pieces, total %.1f MB" % (len(files), total / 1e6))


def main():
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    for old in OUT_DIR.glob("*.woff2"):
        old.unlink()
    rules = []
    total = 0
    for family, keep in FAMILIES.items():
        css = get("https://fonts.googleapis.com/css2?family=%s:wght@%s&display=swap"
                  % (family.replace(" ", "+"), WEIGHTS)).decode("utf-8")
        slug = family.lower().replace(" ", "-")
        n = 0
        # Latin-like pieces have a "/* subset */" comment before them, the Chinese/Japanese/Korean ones none.
        for subset, block in re.findall(r"(?:/\*\s*([^*]+?)\s*\*/\s*)?(@font-face\s*{[^}]*})", css):
            if keep is not None and subset not in keep:
                continue
            weight = re.search(r"font-weight:\s*(\d+)", block).group(1)
            url = re.search(r"url\(([^)]+)\)", block).group(1)
            rng = re.search(r"unicode-range:\s*([^;]+);", block)
            n += 1
            name = "%s-%s-%d.woff2" % (slug, weight, n)
            data = pin(get(url), weight)
            (OUT_DIR / name).write_bytes(data)
            total += len(data)
            rules.append(
                "@font-face{font-family:'%s';font-style:normal;font-weight:%s;font-display:swap;"
                "src:url(../assets/fonts/noto/%s) format('woff2');%s}"
                % (family, weight, name, ("unicode-range:%s;" % rng.group(1).strip()) if rng else "")
            )
        print("%-18s %4d pieces" % (family, n))
    CSS_OUT.write_text(
        "/* Noto Sans for the alphabets Google Sans Flex lacks. Made by tools/site-fonts/fetch_fonts.py,\n"
        "   do not edit by hand. SIL Open Font License 1.1. */\n" + "\n".join(rules) + "\n",
        encoding="utf-8",
    )
    print("total %.1f MB, %d rules -> %s" % (total / 1e6, len(rules), CSS_OUT.relative_to(ROOT)))


if __name__ == "__main__":
    pin_existing() if "--pin" in sys.argv else main()
