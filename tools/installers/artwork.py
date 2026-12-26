#!/usr/bin/env python3
"""The pictures of the installers, put together from what tools/blender/installer_scenes.py renders.

    python3 tools/installers/artwork.py pack FOLDER   takes fresh renders from FOLDER into the repository
    python3 tools/installers/artwork.py               makes build/installers/look: backgrounds, wizard pictures, the help page

Only the first needs Blender's renders. The packed ones are part of the repository, so making an installer never needs Blender.
"""
import base64
import os
import shutil
import sys

from PIL import Image, ImageDraw, ImageFilter, ImageFont

FONTS = "ui/src/commonMain/composeResources/font"
ART = "tools/installers/art"
GUIDES = "docs/images"
OUT = "build/installers/look"
DEEP, GREEN, MID, CREAM, PAPER, INK = "#123A30", "#17463A", "#48816D", "#F8F0E0", "#F3F5F0", "#1D2B25"
STEPS = {"mac1": "open-on-mac-1", "mac2": "open-on-mac-2", "win1": "open-on-windows-1", "win2": "open-on-windows-2"}


def pack(renders):
    os.makedirs(ART, exist_ok=True)
    for name in ("carry", "hello", "rest"):
        Image.open(f"{renders}/{name}-en.png").save(f"{ART}/{name}.webp", quality=92, method=6)
    for scene, name in STEPS.items():
        for lang in ("en", "de"):
            im = Image.open(f"{renders}/{scene}-{lang}.png")
            im = im.crop((60, 10, 1010, 820)).resize((792, 675), Image.LANCZOS)
            im.save(f"{GUIDES}/{name}{'' if lang == 'en' else '-de'}.webp", quality=88, method=6)


def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))


def fade(size, top, bottom, until=1.0):
    """From top to bottom, reaching the lower colour at [until] of the height."""
    a, b = rgb(top), rgb(bottom)
    column = Image.new("RGB", (1, size[1]))
    for y in range(size[1]):
        t = min(1, y / (size[1] * until))
        t = t * t * (3 - 2 * t)
        column.putpixel((0, y), tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3)))
    return column.resize(size)


def font(name, size):
    return ImageFont.truetype(f"{FONTS}/{name}.ttf", size)


def art(name):
    im = Image.open(f"{ART}/{name}.webp").convert("RGBA")
    return im


def shadow(canvas, box, strength=90, blur=26):
    layer = Image.new("L", canvas.size, 0)
    ImageDraw.Draw(layer).ellipse(box, fill=strength)
    canvas.paste(Image.new("RGB", canvas.size, rgb("#0B251F")), (0, 0), layer.filter(ImageFilter.GaussianBlur(blur)))


def windows():
    """Four times the size the wizard shows at 100 %, so it stays sharp on every screen."""
    for name, who, top, width in (("welcome", "hello", 520, 610), ("goodbye", "rest", 560, 560)):
        c = fade((656, 1256), "#24604F", DEEP)
        d = ImageDraw.Draw(c)
        d.text((56, 64), "slot", font=font("bricolage_grotesque_600", 148), fill=CREAM)
        im = art(who)
        im = im.crop(im.getbbox())
        im = im.resize((width, round(im.height * width / im.width)), Image.LANCZOS)
        y = 1256 - 84 - im.height
        shadow(c, (70, 1256 - 128, 586, 1256 - 52))
        c.paste(im, ((656 - width) // 2, y), im)
        c.save(f"{OUT}/{name}.bmp")
    c = Image.new("RGB", (600, 228), rgb(PAPER))
    im = art("hello")
    im = im.crop(im.getbbox()).resize((300, 380), Image.LANCZOS)
    c.paste(im, (272, 14), im)
    c.save(f"{OUT}/header.bmp")
    shutil.copy("desktopApp/icons/Slot.ico", f"{OUT}/setup.ico")


# Where things lie in the Mac window, in points. package.py places the real icons on the same spots.
WINDOW = (680, 510)
SLOT, FOLDER, HELP = (124, 232), (556, 232), (124, 408)


def mac():
    """The names under the icons are black or white, depending on the Mac. The green is chosen so that both can be read on it."""
    k = 2
    c = fade((WINDOW[0] * k, WINDOW[1] * k), "#1F5445", MID, 0.3)
    d = ImageDraw.Draw(c)
    middle = WINDOW[0] * k // 2
    d.text((middle, 62), "Drag slot over to Applications", font=font("bricolage_grotesque_600", 56), fill=CREAM, anchor="mm")
    d.text((middle, 122), "Zieh slot hinüber in den Ordner „Applications“", font=font("figtree_500", 29), fill="#D5E4DB", anchor="mm")

    im = art("carry").transpose(Image.Transpose.FLIP_LEFT_RIGHT)
    scale = 0.86
    im = im.resize((round(im.width * scale), round(im.height * scale)), Image.LANCZOS)
    line = 172 + round(121 * scale)  # the rope's middle
    for x, y in (SLOT, FOLDER):
        for half, color in ((6, "#8F6636"), (3, "#D8A964")):
            d.line([(x * k, line), (x * k, y * k)], fill=color, width=half * 2)
    body = im.crop((0, round(190 * scale), im.width, im.height)).getbbox()  # the sloth without the rope
    left = middle - (body[0] + body[2]) // 2
    twist = 26.93 * 10  # ten turns of the rope: its end is laid on again until it reaches the edge
    end = im.crop((im.width - 280, 0, im.width, im.height))
    x = left + im.width - 280 + twist
    while x < c.width:
        c.paste(end, (round(x), 172), end)
        x += twist
    c.paste(im, (left, 172), im)
    for x, _ in (SLOT, FOLDER):
        d.ellipse((x * k - 15, line - 17, x * k + 15, line + 17), fill="#B9854A")
        d.ellipse((x * k - 10, line - 14, x * k + 8, line + 6), fill="#DDB070")

    x = (HELP[0] + 78) * k
    top = 354 * k
    d.text((x, top), "Your Mac will warn you once", font=font("bricolage_grotesque_600", 38), fill="#FFFFFF")
    say = font("figtree_500", 27)
    for i, t in enumerate(("slot isn’t registered with Apple yet. This page shows", "the two clicks that open it anyway.", "Dein Mac warnt dich einmal. Die Seite zeigt, wie es weitergeht.")):
        d.text((x, top + 58 + i * 36 + (10 if i == 2 else 0)), t, font=say, fill="#FFFFFF")
    c.save(f"{OUT}/background@2x.png")
    c.resize(WINDOW, Image.LANCZOS).save(f"{OUT}/background.png")


HELP_WORDS = {
    "en": {
        "title": "Your Mac will warn you once",
        "lead": "slot isn’t registered with Apple yet, so your Mac can’t check who made it. Two clicks tell your Mac that you want to open it.",
        "one": "Open slot, then click Done", "one_text": "Open slot from your Applications folder. Your Mac says it couldn’t check it. Click <b>Done</b>, not Move to Trash.",
        "two": "Click Open Anyway", "two_text": "Open <b>System Settings</b>, then <b>Privacy &amp; Security</b>, and scroll down to Security. Click <b>Open Anyway</b> next to slot and confirm with your password.",
        "late": "No button there? It only stays for about an hour. Open slot once more, then look again.",
        "end": "That was it. From now on slot opens like every other app.",
        "care": "Only do this for a slot you downloaded from <b>github.com/DoktorShift/slot</b>. For any other app, take your Mac’s warning seriously.",
    },
    "de": {
        "title": "Dein Mac warnt dich einmal",
        "lead": "slot ist noch nicht bei Apple registriert, deshalb kann dein Mac nicht prüfen, wer es gemacht hat. Mit zwei Klicks sagst du ihm, dass du slot öffnen möchtest.",
        "one": "slot öffnen, dann auf Fertig klicken", "one_text": "Öffne slot im Ordner Programme. Dein Mac sagt, dass er es nicht prüfen konnte. Klick auf <b>Fertig</b>, nicht auf In den Papierkorb.",
        "two": "Auf Dennoch öffnen klicken", "two_text": "Öffne die <b>Systemeinstellungen</b>, dann <b>Datenschutz &amp; Sicherheit</b>, und scroll nach unten zu Sicherheit. Klick neben slot auf <b>Dennoch öffnen</b> und bestätige mit deinem Passwort.",
        "late": "Kein Knopf da? Er bleibt nur etwa eine Stunde. Öffne slot noch einmal und schau dann wieder nach.",
        "end": "Das war’s. Ab jetzt öffnet sich slot wie jede andere App.",
        "care": "Mach das nur mit einem slot, das du von <b>github.com/DoktorShift/slot</b> geladen hast. Nimm die Warnung bei jeder anderen App ernst.",
    },
}


def data(path, kind):
    with open(path, "rb") as f:
        return f"data:{kind};base64,{base64.b64encode(f.read()).decode()}"


def help_page():
    """One sheet per language. A browser turns it into the PDF that lies on the disk image."""
    faces = "".join(f"@font-face{{font-family:{n};font-weight:{w};src:url({data(f'{FONTS}/{f}.ttf', 'font/ttf')})}}"
                    for n, w, f in (("Title", 600, "bricolage_grotesque_600"), ("Text", 400, "figtree_400"), ("Text", 600, "figtree_600")))
    sheets = ""
    for lang, w in HELP_WORDS.items():
        end = "" if lang == "en" else "-de"
        step = lambda n, picture: f"""<section><img src="{data(f'{GUIDES}/open-on-mac-{picture}{end}.webp', 'image/webp')}" alt="">
            <div><h2>{picture}. {w[n]}</h2><p>{w[n + '_text']}</p>{f'<p class="late">{w["late"]}</p>' if n == 'two' else ''}</div></section>"""
        sheets += f"""<main lang="{lang}"><header><h1>{w['title']}</h1><p>{w['lead']}</p></header>{step('one', 1)}{step('two', 2)}
            <footer><strong>{w['end']}</strong><p>{w['care']}</p></footer></main>"""
    with open(f"{OUT}/help.html", "w") as f:
        f.write(f"""<!doctype html><html><head><meta charset="utf-8"><title>If your Mac warns you</title><style>{faces}
@page{{size:A4;margin:0}} *{{box-sizing:border-box;margin:0}} body{{font:400 12.5pt/1.5 Text;color:{INK};-webkit-print-color-adjust:exact}}
main{{width:210mm;height:297mm;background:{PAPER};display:flex;flex-direction:column;break-after:page}} main:last-child{{break-after:auto}}
header{{background:{GREEN};color:{CREAM};padding:17mm 18mm 13mm}} h1{{font:600 31pt/1.1 Title;letter-spacing:-.01em}} header p{{margin-top:4mm;max-width:145mm}}
section{{display:grid;grid-template-columns:92mm 1fr;gap:8mm;align-items:center;padding:8mm 18mm 0 14mm}} section img{{width:100%}}
h2{{font:600 17pt/1.2 Title;color:{GREEN};margin-bottom:2.5mm}} b{{font-weight:600}} .late{{margin-top:3mm;color:#55655D;font-size:11pt}}
footer{{margin:auto 18mm 15mm;padding-top:6mm;border-top:.3mm solid #C9D3CB}} footer strong{{font:600 14pt/1.3 Title;color:{GREEN}}} footer p{{margin-top:2mm;font-size:11pt}}
</style></head><body>{sheets}</body></html>""")


def main():
    if sys.argv[1:2] == ["pack"]:
        return pack(sys.argv[2])
    os.makedirs(OUT, exist_ok=True)
    windows()
    mac()
    help_page()


if __name__ == "__main__":
    main()
