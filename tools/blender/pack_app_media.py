"""Crops the renders of app_scenes.py and writes them where the app expects them.

    python3 pack_app_media.py <folder with final_rest.png, final_proud.png, swing/> <drawable folder>
"""
import glob
import sys

from PIL import Image

src, out = sys.argv[1], sys.argv[2]
for name in ("rest", "proud"):
    im = Image.open(f"{src}/final_{name}.png")
    im = im.crop(im.getbbox())
    im.save(f"{out}/sloth_{name}.webp", quality=90, method=6)
    print(name, im.size)

frames = [Image.open(f) for f in sorted(glob.glob(f"{src}/swing/*.png"))]
boxes = [f.getbbox() for f in frames]
box = (min(b[0] for b in boxes) - 4, min(b[1] for b in boxes) - 4, max(b[2] for b in boxes) + 4, max(b[3] for b in boxes) + 4)
w, h = box[2] - box[0], box[3] - box[1]
columns = 6
sheet = Image.new("RGBA", (w * columns, h * (len(frames) // columns)))
for i, f in enumerate(frames):
    sheet.paste(f.crop(box), (i % columns * w, i // columns * h))
sheet.save(f"{out}/sloth_swing.webp", quality=88, method=6)
rope = 0.315 * frames[0].size[1]  # where the camera of the swing scene sees the rope
print("frames", len(frames), "size", (w, h), "ROPE_AT", round((rope - box[1]) / h, 3))
