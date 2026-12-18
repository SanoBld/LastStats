"""Rebuilds site/assets/fonts/material-symbols-rounded.woff2 with exactly the icons the site uses.

The site shows icons with the Material Symbols Rounded font (class "ms", the icon name as text). Its font file
only holds the icons listed here, so a new icon name shows as plain text until this script is run again.

Usage (from the repository root):  python tools/site-fonts/update_icons.py
It reads every page, script and style of site/, keeps the words that are real Material Symbols names, and
downloads the matching font from Google Fonts (Rounded, weight 400, FILL axis kept). Needs network access.
"""
import glob
import os
import re
import sys
import urllib.parse
import urllib.request

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
SITE = os.path.join(ROOT, "site")
OUT = os.path.join(SITE, "assets", "fonts", "material-symbols-rounded.woff2")
NAMES_URL = ("https://raw.githubusercontent.com/google/material-design-icons/master/variablefont/"
             "MaterialSymbolsRounded%5BFILL,GRAD,opsz,wght%5D.codepoints")
CSS_URL = "https://fonts.googleapis.com/css2?family=Material+Symbols+Rounded:opsz,wght,FILL,GRAD@24,400,0..1,0&display=block&icon_names="
# Google Fonts only sends woff2 to a modern browser
UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0 Safari/537.36"


def get(url):
    with urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": UA}), timeout=60) as r:
        return r.read()


def main():
    names = {line.split()[0] for line in get(NAMES_URL).decode("utf8").splitlines() if line.strip()}
    files = glob.glob(os.path.join(SITE, "*.html")) + glob.glob(os.path.join(SITE, "js", "*.js")) + glob.glob(os.path.join(SITE, "css", "*.css"))
    found = set()
    for f in files:
        t = open(f, encoding="utf8").read()
        found |= set(re.findall(r'class="[^"]*\bms\b[^"]*"[^>]*>\s*([a-z0-9_]+)\s*<', t))
        found |= set(re.findall(r"content:\s*'([a-z0-9_]+)'", t))
        # icon names kept in scripts ({ icon: 'flag' }, textContent = 'add'): any quoted word that is an icon
        found |= {m for m in re.findall(r"""['"`]([a-z][a-z0-9_]{1,40})['"`]""", t) if m in names}
    icons = sorted(n for n in found if n in names)
    css = get(CSS_URL + urllib.parse.quote(",".join(icons), safe=",")).decode("utf8")
    m = re.search(r"url\((https://[^)]+)\)\s*format\('woff2'\)", css)
    if not m:
        sys.exit("Google Fonts sent no woff2 file:\n" + css[:500])
    data = get(m.group(1))
    open(OUT, "wb").write(data)
    print(f"{len(icons)} icons, {len(data) // 1024} KB -> {os.path.relpath(OUT, ROOT)}")
    print(", ".join(icons))


if __name__ == "__main__":
    main()
