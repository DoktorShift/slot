"""Sets the words on the renders of store_pictures.py and writes the files for the store.

    python3 store_words.py <folder with en-app.png … banner.png> <out folder>

Zapstore takes at most 500 KB per picture, so every file is kept below that.
"""
import os
import sys

from PIL import Image, ImageDraw, ImageFont

FONTS = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../ui/src/commonMain/composeResources/font/")
LIGHT, DARK = "#F4F8F1", "#13211B"
ORDER = ("app", "describe", "live", "update", "home", "seal")
WORDS = {
    "en": {"app": "Your app,\nout in the world", "describe": "Add the file and\nsay what it does", "live": "Press publish.\nslot does the rest",
           "update": "Always know which\nversion is live", "home": "Every app under\nthe right name", "seal": "Only you can\nupdate your app"},
    "de": {"app": "Deine App,\ndraußen in der Welt", "describe": "Datei wählen,\nkurz beschreiben", "live": "Veröffentlichen.\nDen Rest macht slot",
           "update": "Sieh immer, welche\nVersion live ist", "home": "Jede App unter dem\nrichtigen Namen", "seal": "Nur du kannst deine\nApp aktualisieren"},
}
INK = {"app": LIGHT, "describe": DARK, "live": LIGHT, "update": DARK, "home": DARK, "seal": LIGHT}


def width(text, font, track):
    return sum(advance(a, b, font) + track for a, b in zip(text, text[1:] + " ")) - track


def advance(a, b, font):
    """Width of a in front of b, kerning included."""
    return font.getlength(a + b) - font.getlength(b)


def write(d, xy, text, font, ink, track, middle=False):
    x, y = xy
    x -= width(text, font, track) / 2 if middle else 0
    for a, b in zip(text, text[1:] + " "):
        d.text((x, y), a, ink, font, anchor="ls")
        x += advance(a, b, font) + track


def headline(im, text, ink, size, x, y, middle):
    font = ImageFont.truetype(FONTS + "bricolage_grotesque_600.ttf", size)
    lines = text.split("\n")
    while middle and max(width(l, font, -0.028 * font.size) for l in lines) > im.width * 0.87:
        font = ImageFont.truetype(FONTS + "bricolage_grotesque_600.ttf", font.size - 2)
    for i, l in enumerate(lines):
        write(ImageDraw.Draw(im), (x, y + i * font.size * 1.08), l, font, ink, -0.028 * font.size, middle)


def save(im, path):
    for q in (95, 92, 88, 84):
        im.save(path, quality=q, subsampling=0, optimize=True)
        if os.path.getsize(path) < 480_000:
            break
    print(path, im.size, os.path.getsize(path) // 1000, "KB")


def find(src, lang, name):
    """A picture without any words of its own is only needed once."""
    return next((p for p in (f"{src}/{lang}-{name}.png", f"{src}/{name}.png") if os.path.exists(p)), None)


def main(src, out):
    for lang, words in WORDS.items():
        os.makedirs(f"{out}/{lang}", exist_ok=True)
        for n, name in enumerate(ORDER, 1):
            path = find(src, lang, name)
            if not path:
                print("missing", lang, name)
                continue
            im = Image.open(path).convert("RGB").resize((1080, 1920), Image.LANCZOS)
            k = im.width / 1080
            headline(im, words[name], INK[name], round(112 * k), im.width / 2, 205 * k, True)
            save(im, f"{out}/{lang}/{n:02d}-{name}.jpg")
    for lang, text in (("en", "Put your app\nwhere people\nfind it"), ("de", "Bring deine\nApp zu den\nLeuten")):
        path = find(src, lang, "banner")
        if path:
            im = Image.open(path).convert("RGB").resize((2048, 1000), Image.LANCZOS)
            headline(im, text, LIGHT, round(im.height * 0.15), im.width * 0.065, im.height * 0.5, False)
            save(im, f"{out}/{lang}/banner.jpg")


if __name__ == "__main__":
    main(*sys.argv[1:3])
