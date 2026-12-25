"""slot's pictures for app stores: real screens of the app, hung on its line.

    blender -b --factory-startup -P store_pictures.py -- --scene app --screen screen.png --out out.png [--res 1920] [--samples 96]

One rope runs through all pictures: where one picture ends, the next one goes on. The words are set
afterwards by store_words.py. Same sloth and wool as app_scenes.py.
"""
import argparse
import math
import os
import sys

import bpy
import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import app_scenes as wool  # noqa: E402
import sloth as kit  # noqa: E402

WIDE, HIGH = 8.0, 8.0 * 16 / 9  # what the camera sees at y = 0
WALLS = {"app": "#1F5A4B", "describe": "#DCE8DC", "live": "#4A1B99", "update": "#EBC98F", "home": "#DCE8DC", "seal": "#1F5A4B", "banner": "#1F5A4B"}


def line(level, sag=0.24, wide=WIDE):
    return lambda x: level - sag * math.cos(2 * math.pi * x / wide)


def rope(at, x0, x1, turns=10, wide=WIDE):
    """Three strands, twisted. The twist repeats with the picture, so neighbours meet."""
    mat = kit.material("rope", "#B88A52", 0.85, sheen=0.3, bump=0.35)
    xs = np.linspace(x0, x1, int((x1 - x0) * 14))
    for k in range(3):
        a = [2 * math.pi * (x / wide * turns + k / 3) for x in xs]
        kit.tube([(x, 0.052 * math.cos(t), at(x) + 0.052 * math.sin(t)) for x, t in zip(xs, a)], [0.062] * len(xs), mat)


def corner_rect(w, h, r, n=14):
    out = []
    for cx, cz, a0 in ((w / 2 - r, h / 2 - r, 0), (-w / 2 + r, h / 2 - r, 90), (-w / 2 + r, -h / 2 + r, 180), (w / 2 - r, -h / 2 + r, 270)):
        out += [(cx + r * math.cos(math.radians(a0 + 90 * i / n)), cz + r * math.sin(math.radians(a0 + 90 * i / n))) for i in range(n + 1)]
    return out


def screen(path, w, h, r, y, parent):
    """The app's own pixels, neither lit nor tinted by the scene."""
    pts = corner_rect(w, h, r)
    me = bpy.data.meshes.new("screen")
    me.from_pydata([(x, y, z) for x, z in pts], [], [list(range(len(pts)))])
    uv = me.uv_layers.new(name="UVMap")
    for loop in me.loops:
        x, z = pts[loop.vertex_index]
        uv.data[loop.index].uv = (x / w + 0.5, z / h + 0.5)
    m = bpy.data.materials.new("screen")
    m.use_nodes = True
    nt = m.node_tree
    nt.nodes.clear()
    tex, em, out = nt.nodes.new("ShaderNodeTexImage"), nt.nodes.new("ShaderNodeEmission"), nt.nodes.new("ShaderNodeOutputMaterial")
    tex.image = bpy.data.images.load(os.path.abspath(path))
    tex.interpolation = "Cubic"
    nt.links.new(tex.outputs[0], em.inputs[0])
    nt.links.new(em.outputs[0], out.inputs[0])
    me.materials.append(m)
    o = bpy.data.objects.new("screen", me)
    bpy.context.collection.objects.link(o)
    o.parent = parent


def threads(half, drop, root, y=0.0):
    """Two threads from a knot at the root's origin."""
    string = kit.material("string", "#B98A4E", 0.85, bump=0.2)
    for s in (-1, 1):
        kit.tube([(0, 0, 0), (s * half, y, -drop + 0.02)], [0.028, 0.028], string, root)
        kit.ball((s * half, y, -drop), (0.075, 0.075, 0.06), string, root, seg=24)
    kit.ball((0, 0, 0), (0.15, 0.17, 0.15), string, root, seg=32)


def phone(path, width, at, x=0.0, drop=0.85, tilt=0.0, turn=0.0, forward=0.0):
    """A phone hung by two threads from one knot. It turns around that knot, as a real one would."""
    im = bpy.data.images.load(os.path.abspath(path))
    ratio = im.size[1] / im.size[0]
    root = bpy.data.objects.new("phone", None)
    bpy.context.collection.objects.link(root)
    sw, sh, edge = width - 0.24, (width - 0.24) * ratio, 0.12
    h = sh + 2 * edge
    mid = -drop - h / 2
    body = kit.material("body", "#18211D", 0.32, coat=0.5)
    shell = kit.slab(corner_rect(width - 0.12, h - 0.12, 0.5), 0.12, body, (0, 0, mid), root, bevel=0.06)
    shell.name = "shell"
    holder = bpy.data.objects.new("holder", None)
    bpy.context.collection.objects.link(holder)
    holder.parent, holder.location = root, (0, 0, mid)
    screen(path, sw, sh, 0.46, -0.184, holder)
    if drop:
        threads(width * 0.3, drop, root)
    root.location = (x, forward, at(x))
    root.rotation_euler = (0, math.radians(tilt), math.radians(turn))
    return root


def sloth_on(at, x, eyes="sleepy", size=1.0):
    """The hammock pose, moved to where the rope is."""
    kit.rope_z = lambda u: 0.95 + (at(u * size + x) - at(x)) / size
    gather(lambda: kit.hammock(-0.95, eyes=eyes), (x, 0, at(x) - 0.95 * size), size)


def gather(make, loc, size=1.0, tilt=0.0):
    """Moves a whole pose. felt() keeps the wool of everything under an object called swing in place."""
    before = set(bpy.data.objects)
    make()
    root = bpy.data.objects.new("swing", None)
    bpy.context.collection.objects.link(root)
    bpy.context.view_layer.update()
    for o in set(bpy.data.objects) - before - {root}:
        if o.parent is None:
            o.parent = root
    root.location, root.scale = loc, (size,) * 3
    root.rotation_euler = (0, math.radians(tilt), 0)


def wall(color, y=1.9):
    bpy.ops.mesh.primitive_plane_add(size=90, location=(0, y, 0), rotation=(math.pi / 2, 0, 0))
    bpy.context.object.data.materials.append(kit.material("wall", color, 1.0))


def light(power=1.0):
    kit.area((-7, -12, 10), (0, 0, 0), 1150 * power, 6, "#FFF3E2")
    kit.area((9, -12, 0), (0, 0, -1), 260 * power, 8, "#EEF1FF")
    kit.world("#FFFFFF", 0.6)


def portrait(scene, path):
    at = line(3.55)
    if scene == "app":
        sloth_on(at, 0.1, eyes="happy", size=1.06)
        phone(path, 5.5, line(0.2), drop=0.0, tilt=0, turn=0, forward=-0.6)
    elif scene == "seal":
        gather(kit.pose_hug, (0, -1.2, at(0) - 3.6), 1.72)
        knot = bpy.data.objects.new("knot", None)
        bpy.context.collection.objects.link(knot)
        knot.location = (0, 0, at(0))
        threads(1.75, 4.2, knot, y=0.6)
    else:
        lean = {"describe": (1.6, 9), "live": (-1.4, -9), "update": (1.4, 9), "home": (-1.6, -9)}[scene]
        phone(path, 4.1, at, tilt=lean[0], turn=lean[1])
    rope(at, -WIDE * 0.75, WIDE * 0.75)
    kit.camera((0, -30, 0), (0, 0, 0), 36 * 30 / HIGH)


def banner():
    """The wide one. The words go to the left, below the rope."""
    at = line(2.75, 0.3, 16)
    sloth_on(at, 4.35, eyes="happy", size=1.3)
    rope(at, -12, 12, turns=20, wide=16)
    kit.camera((0, -30, 0), (0, 0, 0), 36 * 30 / 16)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--scene", required=True, choices=list(WALLS))
    ap.add_argument("--screen")
    ap.add_argument("--out", default="out.png")
    ap.add_argument("--res", type=int, default=1920)
    ap.add_argument("--samples", type=int, default=96)
    ap.add_argument("--density", type=float, default=1.0)
    a = ap.parse_args(sys.argv[sys.argv.index("--") + 1:])
    kit.reset()
    wool.palette()
    wide = a.scene == "banner"
    banner() if wide else portrait(a.scene, a.screen)
    bpy.context.view_layer.update()
    if a.scene in ("app", "seal", "banner"):
        wool.felt(a.density)
    wall(WALLS[a.scene])
    light()
    # "Standard" keeps the colours of the screens exactly as they are in the app.
    kit.render(a.out, a.res, a.samples, "cycles", transparent=False, aspect=2.048 if wide else 9 / 16, views=("Standard",))


if __name__ == "__main__":
    main()
