"""Prepares the app's own screens for store_pictures.py.

    python3 store_screens.py <folder with en-app.png, de-app.png …> <folder with t1-en.png …> <out folder>

The screens are 360 × 728 points. This puts Android's status and gesture bars around them and takes out the
parts that hang in front of the phone in the picture, so nothing is seen twice.
"""
import os
import sys

from PIL import Image, ImageDraw, ImageFilter, ImageFont

FONTS = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../ui/src/commonMain/composeResources/font/")
PAGE, INK, SOFT, GREEN, ROPE = "#F3F6F0", "#13211B", "#53635A", "#2E6F62", "#C1955C"
TOP, BOTTOM = 32, 20
CARDS = ((20, 99, 340, 175), (20, 233, 340, 309), (20, 367, 340, 443))
SHOTS = ((20, 342, 105, 512), (115, 342, 200, 512), (210, 342, 295, 512))
HALF = {"en": (528, 587)}
ROW = (24, 546, 336, 612)
TAGS = {"en": (("1.1.2", "Dec 5, 2026"), ("1.2.0", "Live now"), ("1.3.0", "Next")),
        "de": (("1.1.2", "5. Dez. 2026"), ("1.2.0", "Jetzt live"), ("1.3.0", "Als Nächstes"))}


def font(name, size):
    return ImageFont.truetype(f"{FONTS}{name}.ttf", round(size))


def bars(im, clock="9:41"):
    k = im.width / 360
    out = Image.new("RGB", (im.width, im.height + round((TOP + BOTTOM) * k)))
    above, below = im.getpixel((2, 2)), im.getpixel((2, im.height - 3))
    out.paste(above, (0, 0, out.width, round(TOP * k)))
    out.paste(below, (0, round(TOP * k) + im.height, out.width, out.height))
    out.paste(im, (0, round(TOP * k)))
    ink, d = INK if sum(above) > 380 else "#E6EEE8", ImageDraw.Draw(out)
    d.text((24 * k, 17 * k), clock, ink, font("figtree_600", 13.5 * k), anchor="lm")
    cx, cy, r = out.width / 2, 17 * k, 5.5 * k
    d.ellipse((cx - r, cy - r, cx + r, cy + r), "#050706")
    x, w, h = out.width - 24 * k, 22 * k, 11 * k
    d.rounded_rectangle((x - w, cy - h / 2, x, cy + h / 2), 3.4 * k, outline=ink, width=round(1.3 * k))
    d.rounded_rectangle((x - w + 2.6 * k, cy - h / 2 + 2.6 * k, x - 6 * k, cy + h / 2 - 2.6 * k), 1.4 * k, ink)
    for i in range(4):
        bh, bx = (4 + 2.4 * i) * k, x - w - 26 * k + i * 4.6 * k
        d.rounded_rectangle((bx, cy + h / 2 - bh, bx + 3 * k, cy + h / 2), k, ink)
    gy, gw = out.height - 10 * k, 108 * k
    d.rounded_rectangle((cx - gw / 2, gy - 2 * k, cx + gw / 2, gy + 2 * k), 2 * k, ink)
    return out


def shade(im, rects, radius, strength, blur, down):
    """The shadow of something that floats in front of the screen. A lit screen shows none by itself."""
    k = im.width / 360
    m = Image.new("L", im.size, 0)
    for x0, y0, x1, y1 in rects:
        ImageDraw.Draw(m).rounded_rectangle((x0 * k, (y0 + down) * k, x1 * k, (y1 + down) * k), radius * k, fill=round(255 * strength))
    im.paste(Image.new("RGB", im.size, "#0D2019"), (0, 0), m.filter(ImageFilter.GaussianBlur(blur * k)))


def tag(kind, title, sub, k=8):
    """One version as it hangs on the rope in the app: 104 × 52 points."""
    fill, ink, soft = {"past": ("#FFFFFF", INK, SOFT), "live": (GREEN, "#FFFFFF", "#DCEBE4"), "next": (PAGE, INK, SOFT)}[kind]
    im = Image.new("RGB", (104 * k, 52 * k), fill)
    d = ImageDraw.Draw(im)
    if kind == "next":
        d.rounded_rectangle((0, 0, im.width - 1, im.height - 1), 15 * k, outline=ROPE, width=round(2.2 * k))
    d.text((im.width / 2, 24.5 * k), title, ink, font("figtree_600", 18 * k), anchor="ms")
    d.text((im.width / 2, 40.5 * k), sub, soft, font("figtree_500", 12.5 * k), anchor="ms")
    return im


def main(src, shots, out):
    os.makedirs(out, exist_ok=True)
    for lang in TAGS:
        for scene in ("app", "describe", "live", "update", "home"):
            im = Image.open(f"{src}/{lang}-{scene}.png").convert("RGB")
            k = im.width / 360
            d = ImageDraw.Draw(im)
            if scene == "home":
                for i, r in enumerate(CARDS):
                    im.crop([round(v * k) for v in r]).save(f"{out}/{lang}-card-{i}.png")
                    d.rectangle([(r[0] - 2) * k, (r[1] - 1) * k, (r[2] + 2) * k, (r[3] + 1) * k], PAGE)
                shade(im, CARDS, 20, 0.30, 11, 13)
            if scene == "live" and lang in HALF:
                # The card that begins at the bottom edge would only be half a sentence.
                y0, y1 = (v * k for v in HALF[lang])
                d.rectangle((0, y0, im.width, y1), im.getpixel((2, round(y0))))
            if scene == "describe":
                for r in SHOTS:
                    d.rectangle([(r[0] - 1) * k, (r[1] - 1) * k, (r[2] + 1) * k, (r[3] + 1) * k], PAGE)
                    d.rounded_rectangle([v * k for v in r], 14 * k, "#E2EAE0")
                # Behind the pictures only scraps of the next row would be left.
                d.rectangle([v * k for v in ROW], im.getpixel((round(60 * k), round((ROW[1] - 2) * k))))
                shade(im, SHOTS, 14, 0.30, 12, 14)
            bars(im).save(f"{out}/{lang}-{scene}.png")
        for i, kind in enumerate(("past", "live", "next")):
            tag(kind, *TAGS[lang][i]).save(f"{out}/{lang}-tag-{i}.png")
        for i in (1, 2, 3):
            Image.open(f"{shots}/t{i}-{lang}.png").convert("RGB").save(f"{out}/{lang}-shot-{i - 1}.png")


if __name__ == "__main__":
    main(*sys.argv[1:4])
