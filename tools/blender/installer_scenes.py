"""Pictures that help people past their computer's warning, and for the installers themselves.

    blender -b --factory-startup -P installer_scenes.py -- --scene mac1 --lang en --out out.png [--res 900] [--samples 64]

The sloth sits on the warning and puts its long arm on the one button that leads on. The windows are drawn after the real ones,
but as things of slot's own world, so nobody takes a picture for the window itself. All backgrounds are transparent.
"""
import argparse
import math
import os
import sys

import bpy

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import safety_scenes as safe  # noqa: E402

app, kit = safe.app, safe.kit
FONTS = os.path.join(HERE, "../../ui/src/commonMain/composeResources/font")
ICON = os.path.join(HERE, "../../desktopApp/icons/slot.png")
FACE = -0.17  # everything on a window lies right in front of this

WORDS = {
    "en": {
        "blocked": "“slot” Not Opened", "verify": ["Apple could not verify “slot” is free of", "malware that may harm your Mac", "or compromise your privacy."], "trash": "Move to Trash", "done": "Done",
        "privacy": "Privacy & Security", "rows": ["General", "Appearance", "Displays"], "security": "Security", "was": ["“slot” was blocked to", "protect your Mac."], "anyway": "Open Anyway",
        "protected": "Windows protected your PC", "smart": ["Microsoft Defender SmartScreen prevented an", "unrecognized app from starting."], "info": "More info", "dont": "Don’t run",
        "about": ["App:  slot-setup.exe", "Publisher:  Unknown publisher"], "run": "Run anyway",
    },
    "de": {
        "blocked": "„slot“ nicht geöffnet", "verify": ["Apple konnte nicht überprüfen, ob „slot“", "frei von Schadsoftware ist, die deinem Mac", "oder deiner Privatsphäre schadet."], "trash": "In den Papierkorb", "done": "Fertig",
        "privacy": "Datenschutz & Sicherheit", "rows": ["Allgemein", "Erscheinungsbild", "Displays"], "security": "Sicherheit", "was": ["„slot“ wurde blockiert, um", "deinen Mac zu schützen."], "anyway": "Dennoch öffnen",
        "protected": "Der Computer wurde durch Windows geschützt", "smart": ["Microsoft Defender SmartScreen hat den Start", "einer unbekannten App verhindert."], "info": "Weitere Informationen", "dont": "Nicht ausführen",
        "about": ["App:  slot-setup.exe", "Herausgeber:  Unbekannter Herausgeber"], "run": "Trotzdem ausführen",
    },
}


def fonts():
    return {n: bpy.data.fonts.load(os.path.join(FONTS, f)) for n, f in (("title", "bricolage_grotesque_600.ttf"), ("text", "figtree_500.ttf"), ("bold", "figtree_600.ttf"))}


def write(text, x, z, size, mat, font, parent, align="LEFT", y=FACE - 0.012):
    c = bpy.data.curves.new("text", "FONT")
    c.body, c.size, c.font, c.align_x, c.align_y, c.extrude = text, size, font, align, "CENTER", 0.006
    o = bpy.data.objects.new("text", c)
    bpy.context.collection.objects.link(o)
    o.location, o.rotation_euler, o.parent = (x, y, z), (math.pi / 2, 0, 0), parent
    c.materials.append(mat)
    bpy.context.view_layer.update()
    return o.dimensions.x


def flat(w, h, x, z, r, mat, parent, depth=0.05, y=FACE):
    pts = [(-w / 2, h / 2), (w / 2, h / 2), (w / 2, -h / 2), (-w / 2, -h / 2)]
    return kit.slab(kit.rounded(pts, r, 14), depth, mat, (x, y, z), parent, 0.012)


def button(text, w, x, z, back, front, font, parent, right=False, r=0.13, h=0.36):
    """[right]: the one to press. It stands out further and has a brass ring around it."""
    deep = 0.12 if right else 0.04
    flat(w, h, x, z, r, back, parent, deep)
    n = write(text, x, z - 0.005, 0.185, front, font, parent, "CENTER", FACE - deep - 0.03)
    assert n < w - 0.12, "%s is %.2f wide, its button %.2f" % (text, n, w)
    if right:
        mark(w + 0.2, h + 0.2, x, z, r + 0.09, parent)


def mark(w, h, x, z, r, parent):
    pts = kit.rounded([(-w / 2, h / 2), (w / 2, h / 2), (w / 2, -h / 2), (-w / 2, -h / 2)], r, 10)
    c = bpy.data.curves.new("mark", "CURVE")
    c.dimensions, c.bevel_depth, c.bevel_resolution = "3D", 0.032, 8
    sp = c.splines.new("POLY")
    sp.points.add(len(pts) - 1)
    for p, (px, pz) in zip(sp.points, pts):
        p.co = (px, 0, pz, 1)
    sp.use_cyclic_u = True
    o = bpy.data.objects.new("mark", c)
    bpy.context.collection.objects.link(o)
    o.location, o.parent = (x, FACE - 0.06, z), parent
    c.materials.append(safe.brass())


def picture(path, size, x, z, parent):
    bpy.ops.mesh.primitive_plane_add(size=size, location=(x, FACE - 0.02, z), rotation=(math.pi / 2, 0, 0))
    o = bpy.context.object
    o.parent = parent
    m = bpy.data.materials.new("icon")
    m.use_nodes = True
    nt = m.node_tree
    img = nt.nodes.new("ShaderNodeTexImage")
    img.image = bpy.data.images.load(os.path.abspath(path))
    b = next(n for n in nt.nodes if n.type == "BSDF_PRINCIPLED")
    nt.links.new(img.outputs["Color"], b.inputs["Base Color"])
    nt.links.new(img.outputs["Alpha"], b.inputs["Alpha"])
    b.inputs["Roughness"].default_value = 0.6
    o.data.materials.append(m)


def window(w, h, color, r=0.24):
    root = safe.empty("window", (0, 0, 0))
    kit.rounded_box((0, 0, 0), (w, 0.32, h), kit.material("window", color, 0.55, sheen=0.1), bevel=0.14, parent=root)
    return root


def lights(root, x, z):
    for i, c in enumerate(("#E8695B", "#E9B44C", "#5FAE6B")):
        kit.ball((x + i * 0.19, FACE - 0.01, z), (0.062, 0.03, 0.062), kit.material("light%d" % i, c, 0.5), root, seg=32)


def perch(x, top, path, direction, side, tilt=(12, 6, 0), look=(0.6, -1.0), hold=1.12):
    """Sits behind the window's upper edge at x. One paw holds on, the other arm runs along [path] to the button."""
    kit.ball((x, 1.0, top - 0.75), (1.05, 0.55, 1.0), kit.coat())
    kit.head((x, 0.62, top + 0.6), tilt, "sleepy", "smile", look=look).scale = (0.92,) * 3
    s = -side
    kit.tube([(x + 0.85 * s, 0.85, top - 0.3), (x + (hold + 0.04) * s, 0.35, top + 0.06), (x + hold * s, -0.16, top + 0.05)], [0.3, 0.28, 0.23], kit.coat())
    kit.paw((x + hold * s, -0.3, top + 0.02), (0.0, -0.2, -1), r=0.23, claw=0.17)
    pts = [(x + 0.8 * side, 0.85, top - 0.3), (x + 1.08 * side, 0.35, top + 0.1)] + path
    n = len(pts)
    kit.tube(pts, [0.31 - 0.1 * i / (n - 1) for i in range(n)], kit.coat())
    kit.paw(path[-1], direction, r=0.21, claw=0.2)


def mac(step, w):
    f = fonts()
    ink, soft = kit.material("ink", "#1D2B25", 0.6), kit.material("soft", "#5C6B64", 0.7)
    white, grey, blue = kit.material("print", "#FFFFFF", 0.5), kit.material("grey", "#CBD4D6", 0.6), kit.material("blue", "#2F7BE5", 0.45, coat=0.2)
    if step == 1:
        W, H = 4.7, 3.3
        root = window(W, H, "#EDF1F2")
        picture(ICON, 0.86, 0, 1.0, root)
        write(w["blocked"], 0, 0.36, 0.27, ink, f["bold"], root, "CENTER")
        for i, t in enumerate(w["verify"]):
            write(t, 0, 0.03 - i * 0.235, 0.175, soft, f["text"], root, "CENTER")
        button(w["trash"], 1.75, -0.98, -1.12, grey, soft, f["bold"], root)
        button(w["done"], 1.6, 0.86, -1.12, blue, white, f["bold"], root, right=True)
        perch(0.95, H / 2, [(2.12, -0.42, H / 2 - 0.35), (2.26, -0.5, 0.3), (2.24, -0.52, -0.5), (1.98, -0.56, -0.98)], (-0.75, -0.05, -0.5), 1, hold=1.52)
    else:
        W, H = 5.2, 3.3
        root = window(W, H, "#EDF1F2")
        flat(1.72, H - 0.24, -W / 2 + 0.98, 0, 0.14, kit.material("side", "#D9E1E3", 0.7), root, 0.02)
        lights(root, -W / 2 + 0.34, H / 2 - 0.32)
        left = -W / 2 + 0.3
        for i, t in enumerate(w["rows"]):
            write(t, left + 0.08, 0.78 - i * 0.36, 0.165, soft, f["text"], root, y=FACE - 0.05)
        flat(1.56, 0.33, -W / 2 + 0.98, -0.32, 0.09, blue, root, 0.05)
        write(w["privacy"], left + 0.08, -0.325, 0.165 if len(w["privacy"]) < 20 else 0.125, white, f["bold"], root, y=FACE - 0.09)
        x = -W / 2 + 2.12
        write(w["security"], x, 0.98, 0.25, ink, f["bold"], root)
        flat(2.86, 1.5, x + 1.38, -0.08, 0.14, white, root, 0.02)
        for i, t in enumerate(w["was"]):
            write(t, x + 0.12, 0.4 - i * 0.24, 0.18, ink, f["text"], root, y=FACE - 0.05)
        button(w["anyway"], 1.62, x + 1.1, -0.48, grey, ink, f["bold"], root, right=True)
        perch(1.0, H / 2, [(2.2, -0.42, H / 2 - 0.35), (2.36, -0.5, 0.45), (2.34, -0.54, -0.1), (2.02, -0.58, -0.42)], (-1, -0.05, -0.18), 1)


def windows(step, w):
    f = fonts()
    white, pale, line = kit.material("print", "#FFFFFF", 0.5), kit.material("pale", "#D5E6F7", 0.6), kit.material("lines", "#5C97D0", 0.55)
    W, H = 5.4, 3.4
    root = window(W, H, "#1F66B0")
    x = -W / 2 + 1.0
    write(w["protected"], x, 1.12, 0.29 if len(w["protected"]) < 30 else 0.235, white, f["title"], root)
    for i, t in enumerate(w["smart"]):
        write(t, x, 0.68 - i * 0.25, 0.18, pale, f["text"], root)
    if step == 1:
        n = write(w["info"], x, -0.08, 0.2, white, f["bold"], root)
        flat(n, 0.018, x + n / 2, -0.21, 0.004, white, root, 0.01)
        mark(n + 0.3, 0.46, x + n / 2, -0.09, 0.16, root)
        button(w["dont"], 1.66, W / 2 - 1.15, -1.22, line, white, f["bold"], root, r=0.04)
        path = [(-2.28, -0.42, H / 2 - 0.35), (-2.44, -0.5, 0.5), (-2.4, -0.54, -0.35), (-2.05, -0.58, -0.62)]
        direction = (0.75, -0.05, 0.5)
    else:
        for i, t in enumerate(w["about"]):
            write(t, x, -0.02 - i * 0.26, 0.18, white, f["bold"], root)
        wide = 1.62 if len(w["run"]) < 12 else 1.95
        button(w["dont"], 1.5, W / 2 - 0.95, -1.2, line, white, f["bold"], root, r=0.04)
        button(w["run"], wide, W / 2 - 1.95 - wide / 2, -1.2, white, kit.material("deep", "#174E8A", 0.6), f["bold"], root, right=True, r=0.04)
        end = W / 2 - 1.95 - wide - 0.42
        path = [(-2.28, -0.42, H / 2 - 0.35), (-2.46, -0.5, 0.5), (-2.42, -0.54, -0.6), (-2.0, -0.58, -1.12), (end, -0.6, -1.2)]
        direction = (1, -0.05, 0.02)
    perch(-1.05, H / 2, path, direction, -1, tilt=(12, -6, 0), look=(-0.6, -1.0))


def warn(system, step, lang):
    (mac if system == "mac" else windows)(step, WORDS[lang])
    kit.camera((0.0, -15, 1.3), (0, 0, 0.68), 75)


def rope(half, z, sag=0.0, r=0.052):
    """Three strands, twisted."""
    m = kit.material("rope", "#C49A62", 0.85, bump=0.4)
    n = int(half * 40)
    for k in range(3):
        pts = []
        for i in range(-n, n + 1):
            x = i / 40
            a = x * 9 + k * 2 * math.pi / 3
            pts.append((x, math.cos(a) * r, z - sag * (1 - (x / half) ** 2) + math.sin(a) * r))
        kit.tube(pts, [r * 1.05] * len(pts), m)


def carry():
    """Climbs along the rope from slot to the Applications folder. Mirrored later, so that it looks to the right. The rope runs through the claws."""
    app.hammock(False)
    rope(9.0, 0.95)
    kit.camera((0, -16, -0.3), (0, 0, -0.45), 48)


SCENES = {"mac1": lambda l: warn("mac", 1, l), "mac2": lambda l: warn("mac", 2, l), "win1": lambda l: warn("win", 1, l), "win2": lambda l: warn("win", 2, l), "carry": lambda l: carry(),
          "hello": lambda l: kit.pose_hello(), "rest": lambda l: app.rest()}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--scene", default="mac1", choices=list(SCENES))
    ap.add_argument("--lang", default="en", choices=list(WORDS))
    ap.add_argument("--out", default="out.png")
    ap.add_argument("--res", type=int, default=640)
    ap.add_argument("--samples", type=int, default=48)
    ap.add_argument("--density", type=float, default=1.0)
    ap.add_argument("--aspect", type=float, default=1.25)
    a = ap.parse_args(sys.argv[sys.argv.index("--") + 1:])
    kit.reset()
    app.palette()
    SCENES[a.scene](a.lang)
    bpy.context.view_layer.update()
    app.felt(a.density)
    app.light()
    kit.render(a.out, a.res, a.samples, "cycles", transparent=True, aspect=a.aspect)


if __name__ == "__main__":
    main()
