"""slot's pictures for app stores: the app's real screens, photographed on a small set.

    blender -b --factory-startup -P store_pictures.py -- --scene app --screens <folder> --lang en --out en-app.png [--res 2560] [--samples 96]

The folder comes from store_screens.py, the words are set afterwards by store_words.py. One rope runs through
all pictures: where one ends, the next goes on. Sloth and wool are the ones of app_scenes.py.

The set is rendered linear and graded here. Screens keep the exact colours of the app: they are marked while
rendering and left out of the grading.
"""
import argparse
import math
import os
import sys
import tempfile

import bpy
import numpy as np
from mathutils import Euler, Matrix, Vector

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import app_scenes as wool  # noqa: E402
import sloth as kit  # noqa: E402

WIDE, HIGH = 8.0, 8.0 * 16 / 9  # what the camera sees at y = 0
FAR = 19.0  # camera distance
ARGS = None


def tex(name):
    return os.path.join(os.path.abspath(ARGS.screens), f"{ARGS.lang}-{name}.png")


def empty(name, loc=(0, 0, 0), rot=(0, 0, 0), parent=None):
    o = bpy.data.objects.new(name, None)
    bpy.context.collection.objects.link(o)
    o.location, o.rotation_euler, o.parent = loc, [math.radians(d) for d in rot], parent
    return o


# ---------------------------------------------------------------- surfaces

def nodes(name):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    nt = m.node_tree
    return m, nt, next(n for n in nt.nodes if n.type == "BSDF_PRINCIPLED"), next(n for n in nt.nodes if n.type == "OUTPUT_MATERIAL")


def metal(name, color, rough):
    m = bpy.data.materials.get(name)
    if not m:
        m, _, b, _ = nodes(name)
        b.inputs["Base Color"].default_value = kit.lin(color)
        b.inputs["Metallic"].default_value = 1
        b.inputs["Roughness"].default_value = rough
    return m


def wood():
    m = bpy.data.materials.get("wood")
    if m:
        return m
    m, nt, b, _ = nodes("wood")
    co, sc, no, ra, bu = (nt.nodes.new("ShaderNode" + n) for n in ("TexCoord", "Mapping", "TexNoise", "ValToRGB", "Bump"))
    sc.inputs["Scale"].default_value = (9, 9, 0.9)
    no.inputs["Scale"].default_value, no.inputs["Detail"].default_value, no.inputs["Distortion"].default_value = 3, 8, 0.6
    ra.color_ramp.elements[0].position, ra.color_ramp.elements[1].position = 0.32, 0.7
    ra.color_ramp.elements[0].color, ra.color_ramp.elements[1].color = kit.lin("#A9793F"), kit.lin("#DDB47C")
    bu.inputs["Strength"].default_value, bu.inputs["Distance"].default_value = 0.25, 0.02
    nt.links.new(co.outputs["Object"], sc.inputs[0])
    nt.links.new(sc.outputs[0], no.inputs["Vector"])
    nt.links.new(no.outputs[0], ra.inputs[0])
    nt.links.new(ra.outputs[0], b.inputs["Base Color"])
    nt.links.new(no.outputs[0], bu.inputs["Height"])
    nt.links.new(bu.outputs[0], b.inputs["Normal"])
    b.inputs["Roughness"].default_value = 0.55
    return m


def leaf_image(n=512):
    """Veins, once as colour and once as height."""
    img = bpy.data.images.get("veins")
    if img:
        return img
    v, u = np.mgrid[0:1:n * 1j, -1:1:n * 1j]
    rib = np.exp(-(u / 0.022) ** 2)
    f = (v * 9.5 - np.abs(u) * 2.4 - 0.5 * np.abs(u) ** 2) % 1.0
    side = np.exp(-(np.minimum(f, 1 - f) / 0.045) ** 2) * (1 - 0.55 * np.abs(u))
    fine = 0.5 + 0.5 * np.sin(v * 330 + np.sin(u * 60) * 2.2)
    px = np.ones((n, n, 4), np.float32)
    px[..., 0] = np.clip(rib + 0.62 * side, 0, 1)
    px[..., 1] = np.clip(0.55 * (1 - f) + 0.08 * fine + rib, 0, 1)
    px[..., 2] = 0
    img = bpy.data.images.new("veins", n, n)
    img.colorspace_settings.name = "Non-Color"
    img.pixels.foreach_set(px.ravel())
    img.pack()
    return img


def foliage(key, dark, light, through, glow=0.38):
    """Leaves let light through: a waxy top mixed with a translucent body."""
    m = bpy.data.materials.get("leaf-" + key)
    if m:
        return m
    m, nt, b, out = nodes("leaf-" + key)
    im, sp, mx, bu, tr, sh, ob, hs = (nt.nodes.new("ShaderNode" + n) for n in
                                      ("TexImage", "SeparateColor", "Mix", "Bump", "BsdfTranslucent", "MixShader", "ObjectInfo", "HueSaturation"))
    im.image = leaf_image()
    mx.data_type = "RGBA"
    a, z = [i for i in mx.inputs if i.type == "RGBA"][:2]
    a.default_value, z.default_value = kit.lin(dark), kit.lin(light)
    nt.links.new(im.outputs[0], sp.inputs[0])
    nt.links.new(sp.outputs[0], mx.inputs[0])
    nt.links.new(next(o for o in mx.outputs if o.type == "RGBA"), hs.inputs["Color"])
    ma = nt.nodes.new("ShaderNodeMapRange")
    ma.inputs["To Min"].default_value, ma.inputs["To Max"].default_value = 0.72, 1.28
    nt.links.new(ob.outputs["Random"], ma.inputs[0])
    nt.links.new(ma.outputs[0], hs.inputs["Value"])
    nt.links.new(hs.outputs[0], b.inputs["Base Color"])
    b.inputs["Roughness"].default_value = 0.42
    b.inputs["Coat Weight"].default_value, b.inputs["Coat Roughness"].default_value = 0.25, 0.25
    bu.inputs["Strength"].default_value, bu.inputs["Distance"].default_value = 0.5, 0.03
    nt.links.new(sp.outputs[1], bu.inputs["Height"])
    nt.links.new(bu.outputs[0], b.inputs["Normal"])
    tr.inputs[0].default_value = kit.lin(through)
    sh.inputs[0].default_value = glow
    nt.links.new(b.outputs[0], sh.inputs[1])
    nt.links.new(tr.outputs[0], sh.inputs[2])
    nt.links.new(sh.outputs[0], out.inputs[0])
    return m


def shown(path, gloss=0.35):
    """Something the app draws. It shines by itself, in its own colours, behind a thin coat of glass."""
    m, nt, b, _ = nodes("shown")
    im = nt.nodes.new("ShaderNodeTexImage")
    im.image, im.interpolation = bpy.data.images.load(path), "Cubic"
    b.inputs["Base Color"].default_value = (0, 0, 0, 1)
    b.inputs["Roughness"].default_value = 0.12
    b.inputs["Specular IOR Level"].default_value = gloss
    nt.links.new(im.outputs[0], b.inputs["Emission Color"])
    b.inputs["Emission Strength"].default_value = 1
    mark = nt.nodes.new("ShaderNodeOutputAOV")
    mark.aov_name = "shown"
    next(i for i in mark.inputs if i.name == "Value").default_value = 1
    return m


# ---------------------------------------------------------------- things

def corner_rect(w, h, r, n=16):
    out = []
    for cx, cz, a0 in ((w / 2 - r, h / 2 - r, 0), (-w / 2 + r, h / 2 - r, 90), (-w / 2 + r, -h / 2 + r, 180), (w / 2 - r, -h / 2 + r, 270)):
        # a little fuller than a circle, like the corners of real devices
        for i in range(n + 1):
            t = math.radians(90 * i / n)
            c, s, e = math.cos(t), math.sin(t), 2 / 2.35
            x, z = r * c ** e if c > 1e-9 else 0, r * s ** e if s > 1e-9 else 0
            q = math.radians(a0)
            out.append((cx + x * math.cos(q) - z * math.sin(q), cz + x * math.sin(q) + z * math.cos(q)))
    return out


def pane(path, w, h, r, loc, parent, gloss=0.35, rot=(0, 0, 0)):
    pts = corner_rect(w, h, r)
    me = bpy.data.meshes.new("pane")
    me.from_pydata([(x, 0, z) for x, z in pts], [], [list(range(len(pts)))])
    uv = me.uv_layers.new(name="UVMap")
    for loop in me.loops:
        x, z = pts[loop.vertex_index]
        uv.data[loop.index].uv = (x / w + 0.5, z / h + 0.5)
    if me.polygons[0].normal.y > 0:
        me.flip_normals()
    me.materials.append(shown(path, gloss))
    o = bpy.data.objects.new("pane", me)
    bpy.context.collection.objects.link(o)
    o.location, o.rotation_euler, o.parent = loc, [math.radians(d) for d in rot], parent
    return o


def phone(path, width, loc, rot=(0, 0, 0)):
    """The origin is the middle of the upper edge, the front looks to -y."""
    im = bpy.data.images.load(path)
    root = empty("phone", loc, rot)
    rim = width * 0.024
    sw = width - 2 * rim
    sh = sw * im.size[1] / im.size[0]
    h, r = sh + 2 * rim, width * 0.135
    mid = -h / 2
    e = width * 0.011
    frame = metal("frame", "#77746C", 0.27)
    kit.slab(corner_rect(width - 2 * e, h - 2 * e, r - e), width * 0.034, frame, (0, 0, mid), root, bevel=e)
    glass = kit.material("glass", "#050706", 0.06, coat=1.0)
    front = -width * 0.034 - e
    kit.slab(corner_rect(width - 3.0 * e, h - 3.0 * e, r - 1.5 * e), 0.004, glass, (0, front - 0.004, mid), root, bevel=0.012)
    pane(path, sw, sh, r - rim, (0, front - 0.024, mid), root)
    for z, k in ((0.235, 0.115), (0.37, 0.07)):
        kit.rounded_box((width / 2 + 0.012, 0, -h * z), (0.075, width * 0.026, h * k), frame, bevel=0.028, parent=root)
    root["front"], root["w"], root["h"], root["sw"], root["rim"] = front - 0.024, width, h, sw, rim
    return root


def spot(ph, x, y):
    """A place on the phone's screen, given in the app's points."""
    k = ph["sw"] / 360
    return (x - 180) * k, -ph["rim"] - (y + 32) * k


def card(path, w, loc, parent=None, r=0.2, rot=(0, 0, 0), color="#FFFFFF", thick=0.05, gloss=0.25):
    im = bpy.data.images.load(path)
    h = w * im.size[1] / im.size[0]
    root = empty("card", loc, rot, parent)
    b = 0.022
    kit.slab(corner_rect(w - 2 * b, h - 2 * b, r - b), thick, kit.material("card" + color, color, 0.45, coat=0.3), (0, 0, 0), root, bevel=b)
    pane(path, w - 0.012, h - 0.012, r - 0.006, (0, -thick - b - 0.004, 0), root, gloss)
    root["h"] = h
    return root


def line(level=3.55, sag=0.24, deep=None):
    """Every picture's rope starts and ends at the same height and level, however far it sags in between."""
    if deep is None:
        return lambda x: level - sag * math.cos(2 * math.pi * x / WIDE)
    return lambda x: level + sag - (deep + sag) * (0.5 + 0.5 * math.cos(2 * math.pi * x / WIDE)) ** 0.8


def rope(at, back=lambda x: 0.0, x0=-WIDE * 0.8, x1=WIDE * 0.8, turns=9, thick=0.128, wide=WIDE):
    """Three strands of seven yarns each. The twist repeats with the picture, so neighbours meet."""
    mats = [kit.material(f"rope{i}", c, 0.9, sheen=0.35, bump=0.5) for i, c in enumerate(("#C79A62", "#B98B52", "#D2A971"))]
    xs = np.linspace(x0, x1, int((x1 - x0) * 22))
    big, small, yarn = thick * 0.46, thick * 0.30, thick * 0.2
    for k in range(3):
        for j in range(7):
            pts = []
            for x in xs:
                a = 2 * math.pi * (x / wide * turns + k / 3)
                b = -2 * math.pi * (x / wide * turns * 2 + j / 6)
                q = small if j < 6 else 0
                y, z = big * math.cos(a) + q * math.cos(b), big * math.sin(a) + q * math.sin(b)
                pts.append((x, y + back(x), at(x) + z, 1))
            cu = bpy.data.curves.new("yarn", "CURVE")
            cu.dimensions, cu.bevel_depth, cu.bevel_resolution = "3D", yarn, 2
            sp = cu.splines.new("POLY")
            sp.points.add(len(pts) - 1)
            sp.points.foreach_set("co", np.array(pts).ravel())
            sp.use_smooth = True
            cu.materials.append(mats[(k + j) % 3])
            o = bpy.data.objects.new("yarn", cu)
            bpy.context.collection.objects.link(o)


def cord(points, r=0.026, parent=None, mat=None):
    kit.tube(points, [r] * len(points), mat or kit.material("rope1", "#B98B52", 0.9, sheen=0.35, bump=0.5), parent)


def peg(x, parent, z=0.0, tilt=0.0):
    """A wooden clothes peg that bites the phone's upper edge. z is where its jaws meet the edge."""
    p = empty("peg", (x, 0, z), (0, tilt, 0), parent)
    for s in (-1, 1):
        o = kit.rounded_box((0, s * 0.255, 0.2), (0.24, 0.13, 1.3), wood(), bevel=0.035, parent=p, rot=(math.radians(-4.5 * s), 0, 0))
        o.location.x += 0.001 * s
    wire = metal("wire", "#B9B7B0", 0.3)
    for z in (0.16, 0.24):
        o = kit.tube([(-0.135, -0.34, z), (0.135, -0.34, z)], [0.02, 0.02], wire, p)
    for s in (-1, 1):
        kit.tube([(0.135 * s, -0.34, 0.2), (0.15 * s, 0, 0.24), (0.135 * s, 0.34, 0.2)], [0.02] * 3, wire, p)
        kit.ball((0.14 * s, 0, 0.24), (0.035, 0.11, 0.11), wire, p, seg=24)


LEAF = {}


def leaf_mesh(kind):
    """kind: how much it folds along the middle, how much it droops, how wide it is."""
    if kind in LEAF:
        return LEAF[kind]
    fold, droop, wide = kind
    n, m = 26, 10
    co, uv, fa = [], [], []
    for i in range(n + 1):
        v = i / n
        w = wide * (math.sin(math.pi * v ** 0.78) ** 0.85 if 0 < v < 1 else 0) * (1 - 0.12 * v) + 0.004
        for j in range(m + 1):
            u = j / m * 2 - 1
            a = droop * v
            y = (math.sin(a) / droop) if droop else v
            z = -((1 - math.cos(a)) / droop) if droop else 0
            up = abs(u) * w * fold - 0.05 * w * math.sin(v * 21 + (1 if u > 0 else 0)) * abs(u) ** 2
            co.append((u * w * math.cos(fold * 0.8), y - up * math.sin(a) * 0.4, z + up))
            uv.append((u * 0.5 + 0.5, v))
    for i in range(n):
        for j in range(m):
            a = i * (m + 1) + j
            fa.append((a, a + 1, a + m + 2, a + m + 1))
    me = bpy.data.meshes.new("leaf")
    me.from_pydata(co, [], fa)
    la = me.uv_layers.new(name="UVMap")
    for l in me.loops:
        la.data[l.index].uv = uv[l.vertex_index]
    for p in me.polygons:
        p.use_smooth = True
    LEAF[kind] = me
    return me


def leaf(loc, along, face, size, mat, rng):
    """along: where the tip points. face: where the upper side looks."""
    y = Vector(along).normalized()
    x = y.cross(Vector(face)).normalized()
    z = x.cross(y)
    kind = (round(float(rng.choice([0.22, 0.4, 0.55])), 2), round(float(rng.choice([0.35, 0.7, 1.05])), 2), 0.24)
    me = leaf_mesh(kind)
    o = bpy.data.objects.new("leaf", me)
    bpy.context.collection.objects.link(o)
    if not me.materials:
        me.materials.append(mat)
    o.material_slots[0].link = "OBJECT"
    o.material_slots[0].material = mat
    o.matrix_world = Matrix.Translation(loc) @ Matrix((x, y, z)).transposed().to_4x4() @ Matrix.Diagonal((size, size, size, 1))
    return o


def sprig(points, n, size, mat, seed=1, face=(0, -1, 0.35), spread=55, stem=0.035):
    """A twig through points with leaves left and right."""
    rng = np.random.default_rng(seed)
    P = [Vector(p) for p in points]
    kit.tube([tuple(p) for p in P], [stem * (1 - 0.6 * i / (len(P) - 1)) for i in range(len(P))], kit.material("twig", "#6B4A2C", 0.8, bump=0.3))
    face = Vector(face).normalized()
    seg = [(b - a).length for a, b in zip(P, P[1:])]
    for i in range(n):
        t = (i + 0.6) / n * sum(seg)
        k = 0
        while k < len(seg) - 1 and t > seg[k]:
            t -= seg[k]
            k += 1
        d = (P[k + 1] - P[k]).normalized()
        p = P[k] + d * t
        side = d.cross(face).normalized() * (1 if i % 2 else -1)
        a = math.radians(spread + rng.uniform(-14, 14)) if i < n - 1 else rng.uniform(-0.2, 0.2)
        along = d * math.cos(a) + side * math.sin(a) + face * rng.uniform(-0.25, 0.2)
        leaf(p, along, face + side * rng.uniform(-0.5, 0.5) + d * rng.uniform(-0.3, 0.3), size * rng.uniform(0.78, 1.12) * (1 - 0.25 * i / n), mat, rng)


def near(points, n, size, mat, seed=1, face=(0, -1, 0.35)):
    """A twig close to the lens. x and z say where it is seen, as if it were at y = 0, so nothing in front lands on what matters."""
    k = lambda y: (FAR + y) / FAR
    mid = sum(k(y) for _, y, _ in points) / len(points)
    sprig([(x * k(y), y, z * k(y)) for x, y, z in points], n, size * mid, mat, seed, face, stem=0.035 * mid)


def canopy(mat, sun, seed, where, n=9, size=1.7, dist=9.0):
    """Leaves between sun and wall, outside the picture: only their shadows are seen."""
    rng = np.random.default_rng(seed)
    s = Vector(sun).normalized()
    before = set(bpy.data.objects)
    for x, z in where:
        c = Vector((x, WALL, z)) - s * dist
        a = rng.uniform(0, 6.28)
        d = Vector((math.cos(a), 0, math.sin(a)))
        sprig([c - d * size * 1.4, c, c + d * size * 1.4 + Vector((0, 0, -0.5))], n, size, mat, seed=int(rng.integers(1e6)), face=-s)
    for o in set(bpy.data.objects) - before:
        o.visible_camera = o.visible_glossy = False


WALL = 2.6


def wall(color, deep):
    """Painted plaster: fine grain, faint trowel marks, a little darker towards the floor."""
    m, nt, b, _ = nodes("wall")
    co, n1, n2, ad, bu, sx, rm, mx = (nt.nodes.new("ShaderNode" + n) for n in ("TexCoord", "TexNoise", "TexNoise", "Math", "Bump", "SeparateXYZ", "MapRange", "Mix"))
    n1.inputs["Scale"].default_value, n1.inputs["Detail"].default_value = 0.7, 6
    n2.inputs["Scale"].default_value, n2.inputs["Detail"].default_value = 26, 4
    ad.operation, ad.inputs[1].default_value = "MULTIPLY_ADD", 0.12
    geo = nt.nodes.new("ShaderNodeNewGeometry")
    for n in (n1, n2):
        nt.links.new(geo.outputs["Position"], n.inputs["Vector"])
    nt.links.new(n2.outputs[0], ad.inputs[0])
    nt.links.new(n1.outputs[0], ad.inputs[2])
    nt.links.new(ad.outputs[0], bu.inputs["Height"])
    bu.inputs["Strength"].default_value, bu.inputs["Distance"].default_value = 0.35, 0.12
    nt.links.new(bu.outputs[0], b.inputs["Normal"])
    nt.links.new(geo.outputs["Position"], sx.inputs[0])
    rm.inputs["From Min"].default_value, rm.inputs["From Max"].default_value = 7, -8
    nt.links.new(sx.outputs[2], rm.inputs[0])
    mx.data_type = "RGBA"
    a, z = [i for i in mx.inputs if i.type == "RGBA"][:2]
    a.default_value, z.default_value = kit.lin(color), kit.lin(deep)
    nt.links.new(rm.outputs[0], mx.inputs[0])
    nt.links.new(next(o for o in mx.outputs if o.type == "RGBA"), b.inputs["Base Color"])
    b.inputs["Roughness"].default_value = 0.92
    bpy.ops.mesh.primitive_plane_add(size=120, location=(0, WALL, 0), rotation=(math.pi / 2, 0, 0))
    bpy.context.object.data.materials.append(m)
    bpy.context.object.name = "wall"


def sun(direction, power, color, soft=3.0):
    l = bpy.data.lights.new("sun", "SUN")
    l.energy, l.angle, l.color = power, math.radians(soft), kit.lin(color)[:3]
    o = bpy.data.objects.new("sun", l)
    bpy.context.collection.objects.link(o)
    o.rotation_euler = Vector(direction).to_track_quat("-Z", "Y").to_euler()


def gather(make, loc, size=1.0, tilt=0.0):
    """Moves a whole pose. felt() keeps the wool of everything under an object called swing in place."""
    before = set(bpy.data.objects)
    make()
    root = empty("swing")
    bpy.context.view_layer.update()
    for o in set(bpy.data.objects) - before - {root}:
        if o.parent is None:
            o.parent = root
    root.location, root.scale = loc, (size,) * 3
    root.rotation_euler = (0, math.radians(tilt), 0)
    return root


def reach(at, loc, size, eyes="happy"):
    """Holds on to the rope with one arm and to the phone with the other."""
    up = lambda x: (at(x * size + loc[0]) - loc[2]) / size

    def make():
        kit.ball((0.05, 0.75, -1.3), (1.2, 0.62, 1.3), kit.coat())
        kit.head((0.06, -0.38, 0.2), (7, 9, 4), eyes, "smile").scale = (1.14,) * 3
        kit.tube([(0.7, 0.6, -0.55), (1.2, 0.1, -0.42), (1.3, -0.62, -0.5), (1.22, -0.98, -0.86)], [0.42, 0.42, 0.37, 0.3], kit.coat())
        kit.paw((1.21, -1.03, -0.92), (0.02, 0, -1), r=0.3)
        hx = -1.72
        kit.tube([(-0.62, 0.6, -0.6), (-1.32, 0.42, -0.1), (-1.74, 0.12, 0.85), (hx, -0.02, up(hx) - 0.12)], [0.42, 0.38, 0.33, 0.27], kit.coat())
        kit.paw((hx, -0.1, up(hx) + 0.0), (0.06, -0.25, 1), r=0.27, claw=0.18, spread=0.13)

    return gather(make, loc, size)


# ---------------------------------------------------------------- the pictures

GREENS = ("#24453A", "#5F8263", "#93B07C")
PALE = ("#5E8A63", "#A9C79B", "#D5E8A8")
GOLD = ("#B9812F", "#E3B965", "#F6C66B")
NIGHT = ("#16382D", "#2F6350", "#4E8C62")
DAY = (0.55, 0.92, -0.62)


def corners(mat, seed=3, left=True, right=True):
    """Out of focus, close to the lens, and only in the corners."""
    if left:
        near([(-5.0, -7, -7.2), (-3.7, -7.3, -6.3), (-2.9, -7.6, -5.4)], 7, 1.7, mat, seed, face=(0.2, -1, 0.5))
    if right:
        near([(5.6, -6, 5.3), (4.7, -6.4, 4.6), (4.2, -6.8, 3.7)], 6, 1.2, mat, seed + 1, face=(-0.2, -1, 0.3))


def app():
    at = line()
    wall("#42685B", "#1D3D33")
    g = foliage("green", *GREENS)
    canopy(g, DAY, 5, ((-3.6, 5.4), (3.2, 3.6), (-2.6, -0.6), (3.9, -3.4), (0.4, 6.8)))
    ph = phone(tex("app"), 5.2, (0.35, 0, 0.42), (0, 0, 0))
    reach(at, (0.2, 1.0, 1.42), 1.3)
    rope(at)
    corners(g, 3, right=False)
    sprig([(5.2, 1.6, 1.3), (3.9, 1.2, 0.9), (3.05, 0.9, -0.2)], 7, 1.25, g, 8)
    lights(DAY, 3.6, "#FFE3B8", "#CFE6DA", 0.42)


def hung(name, width, tilt, turn, pegs=1.25):
    """A phone on the line, held by two pegs. The rope follows the way it is turned."""
    at = line()
    r = math.radians(turn)
    back = lambda x: math.tan(r) * x * math.exp(-(x / 2.4) ** 4)
    ph = phone(tex(name), width, (0, 0, at(0) - 0.42), (0, tilt, turn))
    for s in (-1, 1):
        peg(pegs * s, ph, 0.12, tilt=1.5 * s)
    rope(at, back)
    return ph


def describe():
    wall("#DDE6D6", "#B9CBB9")
    g = foliage("pale", *PALE)
    canopy(g, DAY, 11, ((-3.4, 4.6), (3.4, 5.6), (-3.8, -2.6), (3.0, -4.8), (3.4, 0.6)))
    ph = hung("describe", 4.7, 2.2, 13)
    k = ph["sw"] / 360
    for i, (dx, dz, out, ry, rz, s) in enumerate(((-0.62, -0.32, 0.75, -7, -4, 1.62), (0.42, 0.0, 1.25, 1, -2, 1.74), (1.6, -0.36, 0.8, 8, 3, 1.62))):
        x, z = spot(ph, 62.5 + 95 * i, 427)
        card(tex(f"shot-{i}"), 85 * k * s, (x + dx, ph["front"] - out, z + dz), ph, r=0.24, rot=(0, ry, rz), color="#F7FAF6")
    near([(-5.0, -5, -7.4), (-3.9, -5.5, -6.5), (-3.2, -5.9, -5.6)], 6, 1.5, g, 9, face=(0.2, -1, 0.5))
    lights(DAY, 2.7, "#FFEBCB", "#EAF1FF", 0.62)


def live():
    wall("#5B3A9C", "#2B1758")
    g = foliage("gold", *GOLD, glow=0.45)
    d = (0.7, 0.9, -0.5)
    canopy(foliage("shade", *GREENS), d, 21, ((-3.0, 5.0), (3.6, 2.6), (-3.8, -1.8), (3.2, -5.2)))
    hung("live", 4.9, -2.0, -12)
    rng = np.random.default_rng(12)
    for x, y, z, s in ((-3.05, -0.6, 2.2, .62), (3.2, 0.7, 1.35, .6), (-3.35, 0.9, -0.5, .55), (3.35, -1.4, -1.9, .72), (-2.95, -1.9, -3.4, .8), (3.1, 0.6, -4.6, .6),
                       (-3.5, 1.3, 4.6, .45), (3.55, -4.5, 4.5, .62), (-2.35, -7.5, -5.75, .85), (2.2, -8.5, -6.2, .8), (0.5, 1.4, 3.05, .4), (-1.0, -3.2, -6.6, .7)):
        q = (FAR + min(y, 0)) / FAR
        leaf((x * q, y, z * q), rng.normal(size=3), rng.normal(size=3) + np.array((0, -1.2, 0.4)), s * q, g, rng)
    lights(d, 4.0, "#FFD9A8", "#C9B4FF", 0.5, rim="#FFB56B")


def update():
    """The three versions hang in the room, and once more in the app below."""
    at = line()
    wall("#EADBC0", "#CDB48C")
    g = foliage("green", *GREENS)
    canopy(g, DAY, 31, ((-3.4, 5.0), (3.5, 6.0), (3.7, -1.6), (-3.7, -4.6)))
    phone(tex("update"), 5.2, (0, 0.6, 1.0), (0, 0, 0))
    rope(at)
    knot = kit.material("rope1", "#B98B52", 0.9, sheen=0.35, bump=0.5)
    for i, (x, w, drop, tilt, color) in enumerate(((-2.5, 2.1, 0.4, 2.5, "#FFFFFF"), (0.0, 2.45, 0.44, 0, "#2E6F62"), (2.5, 2.1, 0.4, -2.5, "#C1955C"))):
        z = at(x)
        c = card(tex(f"tag-{i}"), w, (x, -0.2, z - drop - w * 0.25), r=0.33, rot=(0, tilt, 0), color=color, thick=0.07)
        top = c["h"] / 2
        for s in (-1, 1):
            cord([(0.0, 0.2, top + drop - 0.02), (0.17 * s, 0.03, top - 0.03)], 0.024, c)
        kit.ball((x, 0, z), (0.17, 0.19, 0.19), knot, seg=32)
    lights(DAY, 2.9, "#FFE8C8", "#F4F1EA", 0.55)


def home():
    wall("#CFE0D6", "#98B7A9")
    g = foliage("green", *GREENS)
    canopy(g, (0.5, 0.92, -0.6), 41, ((-3.6, 5.8), (2.8, 4.4), (-3.4, -0.4), (3.8, -3.0), (-2.8, -5.6)))
    ph = hung("home", 4.7, -1.8, -15)
    k = ph["sw"] / 360
    for i, (dx, dz, out, rz, s) in enumerate(((-0.42, 0.04, 0.7, 2, 1.13), (0.46, 0.0, 1.15, 0, 1.17), (-0.2, -0.04, 0.85, 1, 1.15))):
        x, z = spot(ph, 180, 137 + 134 * i)
        card(tex(f"card-{i}"), 320 * k * s, (x + dx, ph["front"] - out, z + dz), ph, r=0.3, rot=(0, 0, rz))
    corners(g, 17, right=False)
    lights((0.5, 0.92, -0.6), 2.9, "#FFE9C6", "#E6F0FF", 0.58)


def seal():
    """Evening. The parcel is safe, somebody sleeps on it."""
    at = line()
    wall("#1C4A3E", "#0B2A22")
    g = foliage("night", *NIGHT)
    s, x0 = 1.72, 0.0
    gather(kit.pose_hug, (x0, -0.6, -0.55), s)
    seat = -0.55 - 1.6 * s - 0.88 * s - 0.1
    kit.rounded_box((0, -0.75, seat - 0.12), (6.1, 2.3, 0.26), wood(), bevel=0.07).rotation_euler = (0, 0, 0)
    for sx in (-1, 1):
        x = 2.72 * sx
        cord([(x, 0, at(x)), (x, -0.35, seat - 0.3)], 0.055)
        kit.ball((x, 0, at(x)), (0.17, 0.2, 0.2), kit.material("rope1", "#B98B52", 0.9), seg=32)
        kit.ball((x, -0.35, seat - 0.33), (0.13, 0.13, 0.13), kit.material("rope1", "#B98B52", 0.9), seg=32)
    # a lantern on the line
    lx = -3.02
    brass = metal("brass", "#C89A52", 0.28)
    lz = at(lx) - 1.25
    cord([(lx, 0, at(lx)), (lx, -0.3, lz + 0.62)], 0.022)
    kit.ball((lx, -0.3, lz + 0.4), (0.36, 0.36, 0.12), brass)
    kit.ball((lx, -0.3, lz + 0.52), (0.1, 0.1, 0.12), brass, seg=24)
    kit.ball((lx, -0.3, lz), (0.3, 0.3, 0.42), kit.material("glow", "#FFB45E", 0.4, emit=5), seg=48)
    kit.ball((lx, -0.3, lz - 0.4), (0.34, 0.34, 0.1), brass)
    l = bpy.data.lights.new("lamp", "POINT")
    l.energy, l.color, l.shadow_soft_size = 560, kit.lin("#FFB968")[:3], 0.45
    o = bpy.data.objects.new("lamp", l)
    bpy.context.collection.objects.link(o)
    o.location = (lx + 0.35, -1.6, lz)
    d = (-0.55, 0.92, -0.55)
    canopy(g, d, 51, ((3.6, 5.2), (4.4, -2.6), (0.2, 6.6)))
    rope(at)
    corners(g, 23, right=False)
    lights(d, 2.1, "#FFE9CF", "#BFD8E8", 0.4, rim="#FFCB8A")


def banner():
    at = lambda x: 2.55 - 0.3 * math.cos(2 * math.pi * x / 16)
    wall("#42685B", "#1D3D33")
    g = foliage("green", *GREENS)
    canopy(g, DAY, 61, ((-7, 3.4), (-3.5, -2.4), (0.6, 2.6), (4.2, 3.6), (7.2, -0.6), (-7.4, -3.2)))
    phone(tex("app"), 4.5, (4.35, 0, -0.45), (0, 0, 0))
    reach(at, (4.2, 1.0, 0.5), 1.3)
    rope(at, x0=-13, x1=13, turns=18, wide=16)
    near([(9.2, -6, -4.6), (7.8, -6.4, -3.8), (7.0, -6.7, -2.9)], 7, 1.4, g, 3, face=(-0.2, -1, 0.5))
    near([(-9.0, -5, 4.9), (-7.6, -5.4, 3.9), (-6.6, -5.8, 3.2)], 6, 1.2, g, 6, face=(0.2, -1, 0.3))
    lights(DAY, 3.6, "#FFE3B8", "#CFE6DA", 0.42)


SCENES = {f.__name__: f for f in (app, describe, live, update, home, seal, banner)}


def lights(direction, power, key, sky, ambient, rim="#FFF0D8"):
    sun(direction, power, key)
    kit.area((-8, -9, 7), (0, 0, 0), 420, 7, key)
    kit.area((9, -8, 1), (0, 0, -1), 130, 8, sky)
    o = kit.area((5.5, 1.8, 6.5), (0, 0, 0), 430, 2.5, rim) or bpy.context.object
    # It draws an edge along things. On the wall it would only be a bright spot.
    lit = bpy.data.collections.new("lit")
    for t in bpy.data.objects:
        if t.type not in ("LIGHT", "EMPTY", "CAMERA") and t.name != "wall":
            lit.objects.link(t)
    o.light_linking.receiver_collection = lit
    kit.world(sky, ambient)


# ---------------------------------------------------------------- camera, film, grading

def camera(wide, near=0.7):
    lens = 36 * FAR / (16 if wide else HIGH)
    c = kit.camera((0, -FAR, 0), (0, 0, 0), lens)
    c.data.dof.use_dof = True
    c.data.dof.focus_distance = FAR - near
    c.data.dof.aperture_fstop = lens / 1000 / 0.5  # half a unit of glass
    c.data.dof.aperture_blades = 9


def shoot(path, size, samples):
    sc = bpy.context.scene
    layer = bpy.context.view_layer
    a = layer.aovs.add()
    a.name, a.type = "shown", "VALUE"
    fmt = sc.render.image_settings
    try:
        fmt.media_type = "MULTI_LAYER_IMAGE"
    except (AttributeError, TypeError):
        pass
    fmt.file_format = "OPEN_EXR_MULTILAYER"
    fmt.color_depth, fmt.exr_codec = "16", "ZIP"
    sc.render.engine = "CYCLES"
    # A Mac's graphics chip is faster, but takes 8 GB and more for itself, whatever the scene.
    if ARGS.gpu:
        prefs = bpy.context.preferences.addons["cycles"].preferences
        prefs.compute_device_type = "METAL"
        prefs.get_devices()
        for d in prefs.devices:
            d.use = d.type == "METAL"
    sc.cycles.device = "GPU" if ARGS.gpu else "CPU"
    sc.cycles.samples, sc.cycles.use_adaptive_sampling, sc.cycles.adaptive_threshold = samples, True, 0.015
    sc.cycles.use_denoising = True
    sc.cycles.max_bounces, sc.cycles.transparent_max_bounces = 6, 4
    sc.cycles.sample_clamp_indirect = 6
    sc.render.resolution_x, sc.render.resolution_y = size
    sc.render.filepath = path
    bpy.ops.render.render(write_still=True)


def develop(exr, out, exposure=1.0):
    import OpenImageIO as oiio
    img = oiio.ImageInput.open(exr)
    data, names = {}, []
    sub = 0
    while img.seek_subimage(sub, 0):
        s = img.spec()
        px = img.read_image(sub, 0, 0, s.nchannels, "float").reshape(s.height, s.width, s.nchannels)
        for i, n in enumerate(s.channelnames):
            data[(s.getattribute("name") or "") + "." + n] = px[..., i]
        sub += 1
    img.close()
    pick = lambda *ends: next(v for k, v in data.items() if any(k.endswith(e) for e in ends))
    c = np.stack([pick("Combined." + ch) for ch in "RGB"], -1)
    m = np.clip(pick("shown.X", "shown.V", "shown.Value", "shown"), 0, 1)[..., None]
    print("channels", sorted(data)[:12])

    def blur(x, r):
        k = np.exp(-np.arange(-3 * r, 3 * r + 1) ** 2 / (2 * r * r))
        k /= k.sum()
        for ax in (0, 1):
            pad = [(0, 0)] * x.ndim
            pad[ax] = (3 * r, 3 * r)
            y = np.pad(x, pad, mode="edge")
            x = sum(w * np.take(y, range(i, i + x.shape[ax]), axis=ax) for i, w in enumerate(k))
        return x

    H, W = c.shape[:2]
    # light spills a little around bright things, as in a lens
    f = 8
    small = np.minimum(c, 4)[:H // f * f, :W // f * f].reshape(H // f, f, W // f, f, 3).mean((1, 3))
    halo = blur(np.maximum(small - 0.75, 0), max(2, W // f // 45))
    yy, xx = np.linspace(0, halo.shape[0] - 1, H), np.linspace(0, halo.shape[1] - 1, W)
    y0, x0 = np.minimum(yy.astype(int), halo.shape[0] - 2), np.minimum(xx.astype(int), halo.shape[1] - 2)
    fy, fx = (yy - y0)[:, None, None], (xx - x0)[None, :, None]
    halo = (halo[y0][:, x0] * (1 - fx) + halo[y0][:, x0 + 1] * fx) * (1 - fy) + (halo[y0 + 1][:, x0] * (1 - fx) + halo[y0 + 1][:, x0 + 1] * fx) * fy
    room = (c + 0.10 * halo) * exposure
    gy, gx = np.mgrid[-1:1:H * 1j, -1:1:W * 1j]
    room *= (1 - 0.20 * np.clip((gx ** 2 * 0.7 + gy ** 2 * 0.8), 0, 1.5))[..., None]
    # Khronos PBR Neutral: keeps colours true and only folds the highlights in
    x = room.min(-1, keepdims=True)
    room = room - np.where(x < 0.08, x - 6.25 * x * x, 0.04)
    p = room.max(-1, keepdims=True)
    s = 0.76
    d = 1 - s
    np_ = 1 - d * d / (p + d - s)
    g = 1 - 1 / (0.15 * (p - np_) + 1)
    room = np.where(p < s, room, (room * np_ / np.maximum(p, 1e-6)) * (1 - g) + np_ * g)
    srgb = lambda v: np.where(v <= 0.0031308, v * 12.92, 1.055 * np.maximum(v, 1e-9) ** (1 / 2.4) - 0.055)
    room = srgb(np.clip(room, 0, 1))
    room = room + 0.05 * (room - 0.5) * (1 - np.abs(2 * room - 1))  # a soft S
    lum = room.mean(-1, keepdims=True)
    room = lum + (room - lum) * 0.93
    room += (1 - lum) * lum * np.array((0.014, 0.002, -0.016))  # warm middle
    app_ = srgb(np.clip(c, 0, 1))
    done = np.clip(room * (1 - m) + app_ * m, 0, 1)
    done += np.random.default_rng(1).normal(0, 0.0035, done.shape[:2])[..., None] * (1 - m)
    o = oiio.ImageOutput.create(out)
    o.open(out, oiio.ImageSpec(W, H, 3, "uint8"))
    o.write_image((np.clip(done, 0, 1) * 255 + 0.5).astype(np.uint8))
    o.close()


def main():
    global ARGS
    ap = argparse.ArgumentParser()
    ap.add_argument("--scene", required=True, choices=list(SCENES))
    ap.add_argument("--screens", required=True)
    ap.add_argument("--lang", default="en")
    ap.add_argument("--out", default="out.png")
    ap.add_argument("--res", type=int, default=2560, help="height, or width for the banner")
    ap.add_argument("--samples", type=int, default=96)
    ap.add_argument("--density", type=float, default=0.55, help="of the sloth's fur")
    ap.add_argument("--gpu", action="store_true")
    ap.add_argument("--exposure", type=float, default=1.0)
    ARGS = a = ap.parse_args(sys.argv[sys.argv.index("--") + 1:])
    kit.reset()
    wool.palette()
    SCENES[a.scene]()
    bpy.context.view_layer.update()
    if a.scene in ("app", "seal", "banner"):
        wool.felt(a.density, bends=2)
    wide = a.scene == "banner"
    camera(wide, 1.9 if a.scene == "seal" else 0.7)
    with tempfile.TemporaryDirectory() as tmp:
        shoot(tmp + "/film.exr", (a.res, round(a.res / 2.048)) if wide else (round(a.res * 9 / 16), a.res), a.samples)
        develop(tmp + "/film.exr", os.path.abspath(a.out), a.exposure)


if __name__ == "__main__":
    main()
