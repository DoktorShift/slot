"""Crops the renders of safety_scenes.py and writes them where the app expects them.

    python3 pack_safety_media.py <folder with asleep.png, awake.png, ..., chest/> <drawable folder>
"""
import glob
import sys

from PIL import Image

src, out = sys.argv[1], sys.argv[2]
for name, high in (("asleep", 640), ("awake", 640), ("peek", 330), ("cloud", 420), ("stick", 460), ("key", 460)):
    im = Image.open(f"{src}/{name}.png")
    im = im.crop(im.getbbox())
    im = im.resize((round(im.width * high / im.height), high), Image.LANCZOS)
    im.save(f"{out}/safe_{name}.webp", quality=88, method=6)
    print(name, im.size)

frames = [Image.open(f) for f in sorted(glob.glob(f"{src}/chest/*.png"))]
boxes = [f.getbbox() for f in frames]
box = (min(b[0] for b in boxes) - 4, min(b[1] for b in boxes) - 4, max(b[2] for b in boxes) + 4, max(b[3] for b in boxes) + 4)
w, h = box[2] - box[0], box[3] - box[1]
sheet = Image.new("RGBA", (w * 4, h * (len(frames) // 4)))
for i, f in enumerate(frames):
    sheet.paste(f.crop(box), (i % 4 * w, i // 4 * h))
sheet.save(f"{out}/safe_chest.webp", quality=86, method=6)
print("chest", len(frames), "frames of", (w, h), "closed chest ends at", frames[-1].getbbox()[1] - box[1])
