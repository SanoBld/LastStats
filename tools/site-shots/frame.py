"""
Turns raw phone screenshots into the pictures of the site (screen only) and of the README (framed).

    python tools/site-shots/frame.py RAW_FOLDER

RAW_FOLDER holds plain screenshots taken on the phone (any size, e.g. 1080 x 2400), named after the
picture they replace: dashboard.png, weekly_recap.png, charts.png, rankings.png, history.png,
discover.png, artist_detail.png, album_view.png, album_light.png, flip_card.png, achievements.png,
profile.png. Any other name works too (it is just added).

For each one it writes
    site/assets/img/projects/laststats/<name>.webp   740 x 1656, the screen alone with
                                                     transparent corners: the site draws the phone
    docs/screenshots/<name>.png                      1080 x 1920, in a phone, for the README

In the README pictures the phone sits on a soft backdrop made from the screenshot's own colours (as Material You does
with a wallpaper), in a rounded frame like the current pictures. Needs Pillow: pip install pillow
"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageStat

ROOT = Path(__file__).resolve().parents[2]
OUT_W, OUT_H = 1080, 1920
PHONE_W = 780            # width of the phone in the picture
BEZEL = 16               # frame around the screen
SCREEN_R = 78            # corner radius of the screen
SHADOW = 60
SITE_W, SITE_H, SITE_R = 740, 1656, 76  # picture of the site (same ratio as --screen in css/home.css)


def rounded_mask(size, r):
    m = Image.new("L", size, 0)
    ImageDraw.Draw(m).rounded_rectangle((0, 0, size[0] - 1, size[1] - 1), r, fill=255)
    return m


def backdrop(shot):
    """Blurred, darkened picture of the screen itself, with a light diagonal glow."""
    bg = shot.copy().resize((OUT_W // 8, OUT_H // 8)).resize((OUT_W, OUT_H), Image.BICUBIC)
    bg = bg.filter(ImageFilter.GaussianBlur(60))
    mean = ImageStat.Stat(bg).mean[:3]
    tint = Image.new("RGB", (OUT_W, OUT_H), tuple(int(c * 0.45) for c in mean))
    bg = Image.blend(bg, tint, 0.55)
    glow = Image.new("L", (OUT_W, OUT_H), 0)
    ImageDraw.Draw(glow).ellipse((-400, 900, 900, 2400), fill=120)
    glow = glow.filter(ImageFilter.GaussianBlur(220))
    light = Image.new("RGB", (OUT_W, OUT_H), tuple(min(255, int(c * 1.6) + 30) for c in mean))
    return Image.composite(light, bg, glow)


def frame(path: Path) -> Image.Image:
    shot = Image.open(path).convert("RGB")
    sw = PHONE_W - 2 * BEZEL
    sh = round(shot.height * sw / shot.width)
    max_sh = OUT_H - 2 * 110 - 2 * BEZEL
    if sh > max_sh:  # very tall screen: keep the top (status bar and content), as the old pictures
        shot = shot.crop((0, 0, shot.width, round(max_sh * shot.width / sw)))
        sh = max_sh
    screen = shot.resize((sw, sh), Image.LANCZOS)

    out = backdrop(shot)
    pw, ph = PHONE_W, sh + 2 * BEZEL
    x, y = (OUT_W - pw) // 2, (OUT_H - ph) // 2

    shadow = Image.new("L", (OUT_W, OUT_H), 0)
    ImageDraw.Draw(shadow).rounded_rectangle((x, y + 30, x + pw, y + ph + 30), SCREEN_R + BEZEL, fill=150)
    shadow = shadow.filter(ImageFilter.GaussianBlur(SHADOW))
    out.paste(Image.new("RGB", out.size, (0, 0, 0)), (0, 0), shadow)

    body = Image.new("RGB", (pw, ph), (205, 205, 214))
    inner = Image.new("RGB", (pw - 6, ph - 6), (28, 28, 32))
    body.paste(inner, (3, 3), rounded_mask(inner.size, SCREEN_R + BEZEL - 3))
    body.paste(screen, (BEZEL, BEZEL), rounded_mask(screen.size, SCREEN_R))
    out.paste(body, (x, y), rounded_mask((pw, ph), SCREEN_R + BEZEL))
    return out


def screen_only(path: Path) -> Image.Image:
    shot = Image.open(path).convert("RGB")
    h = round(shot.height * SITE_W / shot.width)
    shot = shot.resize((SITE_W, h), Image.LANCZOS)
    out = Image.new("RGB", (SITE_W, SITE_H))
    out.paste(shot, (0, 0))  # a taller screen loses its bottom
    out.putalpha(rounded_mask(out.size, SITE_R))
    return out


def main():
    if len(sys.argv) != 2:
        print(__doc__)
        sys.exit(1)
    src = Path(sys.argv[1])
    shots = sorted(p for p in src.iterdir() if p.suffix.lower() in (".png", ".jpg", ".jpeg", ".webp"))
    if not shots:
        print("No screenshot in", src)
        sys.exit(1)
    site = ROOT / "site/assets/img/projects/laststats"
    site.mkdir(parents=True, exist_ok=True)
    (ROOT / "docs/screenshots").mkdir(parents=True, exist_ok=True)
    for p in shots:
        img = frame(p)
        name = p.stem
        screen_only(p).save(site / f"{name}.webp", "WEBP", quality=82, method=6)
        img.save(ROOT / "docs/screenshots" / f"{name}.png", optimize=True)
        print("framed", name)


if __name__ == "__main__":
    main()
