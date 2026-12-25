"""Pictures for everything about keys: the chest is the recovery file, the brass key its password.

    blender -b --factory-startup -P safety_scenes.py -- --scene asleep --out out.png [--res 900] [--samples 64]
    blender -b --factory-startup -P safety_scenes.py -- --scene chest --out frames/ --frames 0-15

The sloth sleeps on the chest once everything is safe, and stays awake until then. All backgrounds are transparent.
"""
import argparse
import math
import os
import sys

import bpy
from mathutils import Vector

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import app_scenes as app  # noqa: E402

kit = app.kit
FRAMES = 16  # ten to close the lid, six to turn the key
app.WOOL["cloud"] = (0.05, 100)


def brass():
    m = kit.material("brass", "#D9AE62", 0.3)
    next(n for n in m.node_tree.nodes if n.type == "BSDF_PRINCIPLED").inputs["Metallic"].default_value = 1.0
    return m


def steel():
    m = kit.material("steel", "#C9CCD1", 0.3)
    next(n for n in m.node_tree.nodes if n.type == "BSDF_PRINCIPLED").inputs["Metallic"].default_value = 0.9
    return m


def empty(name, loc, parent=None):
    o = bpy.data.objects.new(name, None)
    bpy.context.collection.objects.link(o)
    o.location = loc
    o.parent = parent
    return o


def hollow(o, dims, loc, bevel):
    """Takes a rounded box out of another one."""
    cut = kit.rounded_box(loc, dims, kit.material("lining", "#F1DDBB", 0.9, sheen=0.3, bump=0.25), bevel=bevel, parent=o.parent)
    mod = o.modifiers.new("cut", "BOOLEAN")
    mod.object, mod.operation, mod.solver = cut, "DIFFERENCE", "EXACT"
    mod.material_mode = "TRANSFER"
    cut.hide_render = cut.hide_viewport = True


def ring(loc, major, minor, mat, parent, rot=(math.pi / 2, 0, 0)):
    bpy.ops.mesh.primitive_torus_add(location=loc, rotation=rot, major_radius=major, minor_radius=minor, major_segments=72, minor_segments=24)
    o = kit.smooth(bpy.context.object)
    o.data.materials.append(mat)
    o.parent = parent
    return o


def key(parent, k=1.0, cord=False):
    """Hangs from its ring; the bit points down."""
    b = brass()
    ring((0, 0, 0), 0.34 * k, 0.095 * k, b, parent)
    kit.tube([(0, 0, -0.42 * k), (0, 0, -0.9 * k), (0, 0, -1.5 * k)], [0.085 * k] * 3, b, parent)
    for z in (-0.5, -0.62):
        ring((0, 0, z * k), 0.09 * k, 0.045 * k, b, parent, rot=(0, 0, 0))
    kit.rounded_box((0.2 * k, 0, -1.4 * k), (0.34 * k, 0.12 * k, 0.17 * k), b, bevel=0.035 * k, parent=parent)
    kit.rounded_box((0.16 * k, 0, -1.13 * k), (0.26 * k, 0.12 * k, 0.15 * k), b, bevel=0.035 * k, parent=parent)
    if cord:
        kit.tube([(0, 0, 0.3 * k), (0.02, 0, 0.75 * k)], [0.035 * k] * 2, kit.material("rope", "#C49A62", 0.85, bump=0.4), parent)


def chest(loc, size=2.2, rot=(0, 0, 0), lid=0.0, turned=True, filled=False, handle=True, **_):
    """The parcel's sister: the same violet, but it closes. [lid] is how far it stands open, in degrees."""
    root = empty("chest", loc)
    root.rotation_euler = [math.radians(d) for d in rot]
    w, d, h = size, size * 0.62, size * 0.8
    low, high = h * 0.62, h * 0.38
    violet = kit.material("parcel", kit.PARCEL, 0.62, coat=0.05, bump=0.12)
    dark = kit.material("base", kit.PARCEL_DARK, 0.7)
    seam = -h / 2 + low
    body = kit.rounded_box((0, 0, -h / 2 + low / 2), (w, d, low), violet, bevel=size * 0.075, parent=root)
    kit.rounded_box((0, 0, -h / 2 + size * 0.012), (w * 0.996, d * 0.996, size * 0.12), dark, bevel=size * 0.05, parent=root)
    rim = kit.rounded_box((0, 0, seam - size * 0.02), (w * 1.012, d * 1.012, size * 0.05), brass(), bevel=size * 0.018, parent=root)
    hinge = empty("hinge", (0, d / 2 - size * 0.02, seam), root)
    top = kit.rounded_box((0, -d / 2 + size * 0.02, high / 2), (w, d, high), violet, bevel=size * 0.12, parent=hinge)
    edge = kit.rounded_box((0, -d / 2 + size * 0.02, size * 0.012), (w * 1.012, d * 1.012, size * 0.035), brass(), bevel=size * 0.014, parent=hinge)
    if filled:
        inner = (w * 0.86, d * 0.78, low)
        for o in (body, rim):
            hollow(o, inner, (0, 0, seam - low / 2 + size * 0.09), size * 0.05)
        for o in (top, edge):
            hollow(o, (w * 0.86, d * 0.78, high * 1.5), (0, -d / 2 + size * 0.02, -size * 0.03), size * 0.08)
        # What is inside: apps, each in a colour of its own.
        for i, (x, y, z, c, tilt) in enumerate(((-0.27, 0.02, 0.0, "#E9AE3C", -9), (0.03, 0.06, 0.055, "#E2674F", 5), (0.29, -0.01, -0.01, "#2E9E8F", 13))):
            tile = kit.rounded_box((x * size, y * size, seam + z * size), (size * 0.27, size * 0.085, size * 0.3), kit.material("app%d" % i, c, 0.6, sheen=0.2, bump=0.12), bevel=size * 0.04, parent=root, rot=(math.radians(-6), math.radians(tilt), 0))
            kit.ball((x * size + 0.004 * tilt, y * size - size * 0.045, seam + z * size + size * 0.035), (size * 0.052, size * 0.016, size * 0.052), kit.material("print", "#FFF6E2", 0.45), root, seg=32)
            tile.name = "app"
    hinge.rotation_euler = (math.radians(-lid), 0, 0)
    if handle:
        kit.tube([(-size * 0.13, -d / 2 + size * 0.02, high - size * 0.01), (-size * 0.1, -d / 2 + size * 0.02, high + size * 0.085), (size * 0.1, -d / 2 + size * 0.02, high + size * 0.085), (size * 0.13, -d / 2 + size * 0.02, high - size * 0.01)],
                 [size * 0.02] * 4, brass(), hinge)
    # The lock sits on the body, right below the seam, and the key stays in it.
    y = -d / 2 - size * 0.01
    plate = kit.ball((0, y, seam - size * 0.15), (size * 0.115, size * 0.028, size * 0.115), brass(), root)
    plate.name = "plate"
    bow = empty("bow", (0, y - size * 0.03, seam - size * 0.15), root)
    bow.rotation_euler = (0, math.radians(0 if turned else 90), 0)
    b = brass()
    kit.tube([(0, 0.02, 0), (0, -size * 0.09, 0)], [size * 0.032] * 2, b, bow)
    ring((0, -size * 0.1, size * 0.085), size * 0.062, size * 0.021, b, bow)
    kit.ball((0, -size * 0.1, 0.0), (size * 0.036,) * 3, b, bow, seg=32)
    return root, hinge, bow


def closing():
    """The lid falls shut, then the key turns. Played backwards, the chest opens."""
    _, hinge, bow = chest((0, 0, 0), 2.2, rot=(0, 0, -16), lid=104, turned=False, filled=True)
    for f in range(FRAMES):
        t = min(1, f / 9)
        fall = 1 - t * t * (3 - 2 * t)
        hinge.rotation_euler = (math.radians(-104 * fall), 0, 0)
        hinge.keyframe_insert("rotation_euler", frame=f)
        u = max(0, min(1, (f - 10) / 5))
        bow.rotation_euler = (0, math.radians(90 * (1 - u * u * (3 - 2 * u))), 0)
        bow.keyframe_insert("rotation_euler", frame=f)
    kit.camera((0, -13, 4.6), (0, 0, 0.36), 138)


def guard(eyes, mouth, look=(0, 0), tilt=(10, -15, 0)):
    """The approved pose, with the chest in place of the parcel."""
    kit.ball((0.05, 0.72, -1.2), (1.22, 0.7, 1.25), kit.coat())
    chest((0, -0.35, -1.6), 2.2, handle=False)
    kit.head((-0.06, -0.42, 0.18), tilt, eyes, mouth, look=look).scale = (1.14,) * 3
    for s in (-1, 1):
        kit.tube([(0.75 * s, 0.6, -0.5), (1.08 * s, 0.05, -0.5), (1.04 * s, -0.75, -0.66), (0.98 * s, -1.05, -0.95)], [0.42, 0.43, 0.38, 0.3], kit.coat())
        kit.paw((0.97 * s, -1.1, -0.98), (-0.05 * s, 0, -1), r=0.3)
    kit.camera((0, -12, 0.35), (0, 0, -0.75), 90)


def peek():
    """Looks over an edge that the app draws, at whatever is written below it."""
    edge = kit.rounded_box((0, -0.45, -2.62), (8, 0.5, 4), kit.material("edge", "#FFFFFF"), bevel=0.01)
    nt = edge.data.materials[0].node_tree
    hole = nt.nodes.new("ShaderNodeHoldout")
    out = next(n for n in nt.nodes if n.type == "OUTPUT_MATERIAL")
    nt.links.new(hole.outputs[0], out.inputs[0])
    kit.ball((0, 0.75, -1.3), (1.15, 0.6, 1.1), kit.coat())
    kit.head((0, 0.35, -0.04), (11, 7, 0), "sleepy", None, look=(-0.5, -1.0))
    for s in (-1, 1):
        kit.tube([(1.0 * s, 0.6, -0.95), (1.32 * s, 0.1, -0.62), (1.28 * s, -0.5, -0.56)], [0.36, 0.33, 0.27], kit.coat())
        kit.paw((1.28 * s, -0.66, -0.58), (0.0, -0.2, -1), r=0.27, claw=0.2)
    kit.camera((0, -12, 0.2), (0, 0, -0.05), 114)


def cloud():
    wool = kit.material("cloud", "#EFEAF4", 0.95, sheen=0.3, bump=0.3)
    glow = next(n for n in wool.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    glow.inputs["Emission Color"].default_value, glow.inputs["Emission Strength"].default_value = kit.lin("#E9E2FF"), 0.04
    for x, y, z, r in ((-1.3, 0, -0.6, 0.6), (-0.6, 0.1, -0.32, 0.86), (0.45, 0.15, -0.24, 0.96), (1.3, 0, -0.56, 0.68), (0, -0.05, -0.62, 0.8)):
        kit.ball((x, y, z), (r, r * 0.85, r * 0.86), wool)
    chest((0.02, -0.32, 0.62), 1.3, rot=(0, -5, -14))
    kit.camera((0, -13, 2.0), (0, 0, 0.12), 112)


def stick():
    root = empty("stick", (0, 0, 0))
    root.rotation_euler = (math.radians(-12), math.radians(38), math.radians(-14))
    violet = kit.material("parcel", kit.PARCEL, 0.62, coat=0.05, bump=0.12)
    kit.rounded_box((0, 0, -0.25), (0.98, 0.42, 2.1), violet, bevel=0.17, parent=root)
    kit.rounded_box((0, 0, 0.86), (0.99, 0.43, 0.16), brass(), bevel=0.05, parent=root)
    kit.rounded_box((0, 0, 1.24), (0.7, 0.26, 0.72), steel(), bevel=0.03, parent=root)
    for s in (-1, 1):
        kit.rounded_box((0.16 * s, -0.125, 1.32), (0.15, 0.03, 0.15), kit.material("ink", kit.INK, 0.5), bevel=0.01, parent=root)
    cream = kit.material("print", "#FFF6E2", 0.45)
    kit.slab(kit.rounded([(-0.26, 0.3), (0.26, 0.3), (0.26, -0.3), (-0.26, -0.3)], 0.09), 0.012, cream, (0, -0.215, -0.2), root, 0.012)
    ring((0, 0, -1.36), 0.2, 0.05, brass(), root)
    rope = kit.material("rope", "#C49A62", 0.85, bump=0.4)
    kit.tube([(0.0, -0.02, -1.52), (-0.5, -0.1, -1.75), (-0.62, 0.0, -1.2), (-0.72, 0.1, -0.72)], [0.045] * 4, rope, root)
    kit.camera((0, -13, 1.2), (-0.1, 0, 0.0), 140)


def lone_key():
    key(empty("key", (0, 0, 0.6)), 1.15)
    kit.camera((0, -12, 0), (0.05, 0, -0.1), 165)


SCENES = {
    "chest": closing, "asleep": lambda: guard("closed", "smile"), "awake": lambda: guard("open", "flat", look=(-0.8, -0.1), tilt=(3, -7, 7)),
    "peek": peek, "cloud": cloud, "stick": stick, "key": lone_key,
}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--scene", default="asleep", choices=list(SCENES))
    ap.add_argument("--out", default="out.png")
    ap.add_argument("--res", type=int, default=640)
    ap.add_argument("--samples", type=int, default=48)
    ap.add_argument("--density", type=float, default=1.0)
    ap.add_argument("--frame", type=int, default=0)
    ap.add_argument("--frames")
    a = ap.parse_args(sys.argv[sys.argv.index("--") + 1:])
    kit.reset()
    app.palette()
    SCENES[a.scene]()
    bpy.context.view_layer.update()
    app.felt(a.density)
    app.light()
    kit.area((-2.6, -7, 3.2), (0, 0, 0), 170, 0.8, "#FFFFFF")
    kit.area((0, 3, 7), (0, 0, 0), 240, 2.5, "#FFF6E8")
    sc = bpy.context.scene
    if a.frames:
        sc.frame_start, sc.frame_end = map(int, a.frames.split("-"))
        kit.render(os.path.join(a.out, ""), a.res, a.samples, "cycles", transparent=True, anim=True)
    else:
        sc.frame_set(a.frame)
        kit.render(a.out, a.res, a.samples, "cycles", transparent=True)


if __name__ == "__main__":
    main()
