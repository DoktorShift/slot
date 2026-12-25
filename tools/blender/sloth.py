"""slot mascot kit: one parametric sloth, reused by every scene.

    blender -b -P sloth.py -- --scene hug --out hug.png [--res 900] [--samples 48] [--engine eevee|cycles]

The character follows the approved icon: warm brown coat, cream mask with two
lobes, dark eye patches, two claws per paw, purple parcel with a ribbon tab.
It faces -Y. Units are arbitrary; the head is two units wide.
"""
import argparse
import math
import os
import sys

import bpy
import numpy as np
from mathutils import Euler, Vector

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

COAT, COAT_DARK, CREAM, PATCH = "#B5683A", "#8E4B29", "#FBE6C6", "#6E3A26"
INK, CLAW, PARCEL, PARCEL_DARK, TAB = "#21120F", "#FFF1DA", "#6A14D8", "#3F0A8C", "#CF93FF"

HEAD = (1.0, 0.86, 0.9)  # ellipsoid radii


def lin(hex_, a=1.0):
    h = hex_.lstrip("#")
    out = []
    for i in (0, 2, 4):
        c = int(h[i:i + 2], 16) / 255
        out.append(c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4)
    return (*out, a)


def material(name, color, rough=0.55, sheen=0.0, coat=0.0, emit=0.0, bump=0.0, image=None):
    m = bpy.data.materials.get(name)
    if m:
        return m
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    nt = m.node_tree
    b = next(n for n in nt.nodes if n.type == "BSDF_PRINCIPLED")
    b.inputs["Base Color"].default_value = lin(color)
    b.inputs["Roughness"].default_value = rough
    b.inputs["Sheen Weight"].default_value = sheen
    b.inputs["Sheen Roughness"].default_value = 0.45
    b.inputs["Sheen Tint"].default_value = lin("#FFD9B0")
    b.inputs["Coat Weight"].default_value = coat
    b.inputs["Coat Roughness"].default_value = 0.18
    if emit:
        b.inputs["Emission Color"].default_value = lin(color)
        b.inputs["Emission Strength"].default_value = emit
    if image is not None:
        uv = nt.nodes.new("ShaderNodeUVMap")
        tex = nt.nodes.new("ShaderNodeTexImage")
        tex.image = image
        tex.extension = "EXTEND"
        nt.links.new(uv.outputs[0], tex.inputs[0])
        nt.links.new(tex.outputs[0], b.inputs["Base Color"])
    if bump:
        noise = nt.nodes.new("ShaderNodeTexNoise")
        noise.inputs["Scale"].default_value = 90
        noise.inputs["Detail"].default_value = 3
        coord = nt.nodes.new("ShaderNodeTexCoord")
        bn = nt.nodes.new("ShaderNodeBump")
        bn.inputs["Strength"].default_value = bump
        bn.inputs["Distance"].default_value = 0.02
        nt.links.new(coord.outputs["Object"], noise.inputs["Vector"])
        nt.links.new(noise.outputs[0], bn.inputs["Height"])
        nt.links.new(bn.outputs[0], b.inputs["Normal"])
    return m


def coat():
    return material("coat", COAT, 0.62, sheen=0.35, bump=0.18)


def smooth(o):
    for p in o.data.polygons:
        p.use_smooth = True
    return o


def ball(loc, scale, mat, parent=None, rot=(0, 0, 0), seg=64):
    bpy.ops.mesh.primitive_uv_sphere_add(segments=seg, ring_count=seg // 2, radius=1, location=loc, rotation=rot)
    o = smooth(bpy.context.object)
    o.scale = scale
    o.data.materials.append(mat)
    if parent:
        o.parent = parent
    return o


def tube(points, radii, mat, parent=None):
    """A smooth limb through points, with rounded ends."""
    cu = bpy.data.curves.new("tube", "CURVE")
    cu.dimensions = "3D"
    cu.bevel_depth = 1
    cu.bevel_resolution = 10
    cu.resolution_u = 20
    sp = cu.splines.new("BEZIER")
    sp.bezier_points.add(len(points) - 1)
    for bp, p, r in zip(sp.bezier_points, points, radii):
        bp.co, bp.radius = p, r
        bp.handle_left_type = bp.handle_right_type = "AUTO"
    o = bpy.data.objects.new("tube", cu)
    bpy.context.collection.objects.link(o)
    cu.materials.append(mat)
    if parent:
        o.parent = parent
    for p, r in ((points[0], radii[0]), (points[-1], radii[-1])):
        ball(p, (r, r, r), mat, parent, seg=32)
    return o


def rounded_box(loc, dims, mat, bevel=0.2, parent=None, rot=(0, 0, 0)):
    bpy.ops.mesh.primitive_cube_add(size=1, location=loc, rotation=rot)
    o = bpy.context.object
    o.scale = dims
    bpy.ops.object.transform_apply(location=False, rotation=False, scale=True)
    b = o.modifiers.new("b", "BEVEL")
    b.width, b.segments = bevel, 10
    smooth(o)
    o.data.materials.append(mat)
    if parent:
        o.parent = parent
    return o


def slab(outline, depth, mat, loc, parent=None, bevel=0.03, rot=(math.pi / 2, 0, 0)):
    """An extruded flat shape. outline is a list of (x, z) seen from the front."""
    cu = bpy.data.curves.new("slab", "CURVE")
    cu.dimensions = "2D"
    cu.fill_mode = "BOTH"
    cu.extrude, cu.bevel_depth, cu.bevel_resolution = depth, bevel, 5
    sp = cu.splines.new("POLY")
    sp.points.add(len(outline) - 1)
    for p, (x, z) in zip(sp.points, outline):
        p.co = (x, z, 0, 1)
    sp.use_cyclic_u = True
    o = bpy.data.objects.new("slab", cu)
    bpy.context.collection.objects.link(o)
    o.location, o.rotation_euler = loc, rot
    cu.materials.append(mat)
    if parent:
        o.parent = parent
    return o


def rounded(poly, r, n=8):
    """Round the corners of a polygon."""
    out = []
    for i, p in enumerate(poly):
        a, b, c = Vector(poly[i - 1]), Vector(p), Vector(poly[(i + 1) % len(poly)])
        u, v = (a - b), (c - b)
        rr = min(r, u.length / 2.05, v.length / 2.05)
        p0, p2 = b + u.normalized() * rr, b + v.normalized() * rr
        for k in range(n + 1):
            t = k / n
            q = p0 * (1 - t) ** 2 + b * 2 * t * (1 - t) + p2 * t ** 2
            out.append((q.x, q.y))
    return out


def face_image(size=1536):
    """Coat, cream mask and eye patches, drawn as distance fields and projected from the front."""
    img = bpy.data.images.get("face")
    if img:
        return img
    ax = np.linspace(-1.05, 1.05, size)
    x, z = np.meshgrid(ax, ax)

    def ell(cx, cz, rx, rz, deg=0.0):
        t = math.radians(deg)
        dx, dz = x - cx, z - cz
        u, v = dx * math.cos(t) + dz * math.sin(t), -dx * math.sin(t) + dz * math.cos(t)
        k = np.sqrt((u / rx) ** 2 + (v / rz) ** 2)
        return (k - 1) * min(rx, rz)

    def join(a, b, k=0.08):
        h = np.clip(0.5 + 0.5 * (b - a) / k, 0, 1)
        return b * (1 - h) + a * h - k * h * (1 - h)

    mask = join(ell(-0.35, 0.16, 0.45, 0.45), ell(0.35, 0.16, 0.45, 0.45), 0.03)
    mask = join(mask, ell(0, -0.26, 0.73, 0.52), 0.10)
    patch = np.minimum(ell(-0.49, -0.03, 0.37, 0.235, 32), ell(0.49, -0.03, 0.37, 0.235, -32))
    aa = 2.1 / size * 1.6
    m = np.clip(0.5 - mask / aa, 0, 1)[..., None]
    p = np.clip(0.5 - patch / aa, 0, 1)[..., None]
    srgb = lambda h: np.array([int(h[i:i + 2], 16) / 255 for i in (1, 3, 5)])
    rgb = srgb(COAT) * (1 - m) + srgb(CREAM) * m
    rgb = rgb * (1 - p * m) + srgb(PATCH) * p * m
    px = np.ones((size, size, 4), np.float32)
    px[..., :3] = rgb
    img = bpy.data.images.new("face", size, size)
    img.pixels.foreach_set(px.ravel())
    img.pack()
    return img


def front(x, z):
    """Depth of the head surface at (x, z), including the muzzle."""
    a, b, c = HEAD
    r = max(0.0, 1 - (x / a) ** 2 - (z / c) ** 2)
    return -b * math.sqrt(r) - muzzle(x, z)


def muzzle(x, z):
    return 0.13 * math.exp(-((x / 0.36) ** 2 + ((z + 0.27) / 0.27) ** 2))


def head(loc, rot, eyes="closed", mouth="smile", look=(0.0, 0.0), brows=None):
    root = bpy.data.objects.new("head", None)
    bpy.context.collection.objects.link(root)
    root.location, root.rotation_euler = loc, Euler([math.radians(d) for d in rot])

    bpy.ops.mesh.primitive_uv_sphere_add(segments=160, ring_count=96, radius=1)
    o = smooth(bpy.context.object)
    uv = o.data.uv_layers.active or o.data.uv_layers.new()
    for v in o.data.vertices:
        v.co = Vector((v.co.x * HEAD[0], v.co.y * HEAD[1], v.co.z * HEAD[2]))
        if v.co.y < 0:
            v.co.y -= muzzle(v.co.x, v.co.z)
    for poly in o.data.polygons:
        for li in poly.loop_indices:
            co = o.data.vertices[o.data.loops[li].vertex_index].co
            # Behind the ears everything is coat: pin those faces to a coat pixel.
            uv.data[li].uv = ((co.x + 1.05) / 2.1, (co.z + 1.05) / 2.1) if poly.center.y < 0.02 else (0.01, 0.99)
    o.data.materials.append(material("face", COAT, 0.6, sheen=0.3, bump=0.12, image=face_image()))
    o.parent = root

    ink = material("ink", INK, 0.22, coat=0.6)
    tube([(-0.12, 0.06, 0.8), (0.08, 0.0, 1.0), (0.36, -0.06, 1.1)], [0.2, 0.15, 0.035], coat(), root)
    tube([(-0.26, 0.1, 0.78), (-0.14, 0.1, 0.92), (0.06, 0.06, 1.0)], [0.16, 0.12, 0.05], coat(), root)

    ball((0, front(0, -0.13) - 0.04, -0.13), (0.15, 0.1, 0.105), ink, root)

    if mouth == "smile":
        pts = [(x, front(x, z) - 0.004, z) for x, z in
               ((-0.2, -0.36), (-0.1, -0.43), (0, -0.45), (0.1, -0.43), (0.2, -0.36))]
        tube(pts, [0.026] * 5, ink, root)
    elif mouth == "open":
        ball((0, front(0, -0.42) + 0.02, -0.42), (0.15, 0.07, 0.115), material("mouth", "#5A1420", 0.5), root)
        ball((0, front(0, -0.47) - 0.012, -0.475), (0.09, 0.05, 0.05), material("tongue", "#F07A6A", 0.5), root)
    elif mouth == "flat":
        pts = [(x, front(x, z) - 0.004, z) for x, z in ((-0.13, -0.42), (0, -0.4), (0.13, -0.43))]
        tube(pts, [0.026] * 3, ink, root)

    for s in (-1, 1):
        cx, cz = 0.42 * s, 0.03
        if eyes in ("closed", "happy"):
            k = -1 if eyes == "closed" else 1
            pts = []
            for t in (-1, -0.5, 0, 0.5, 1):
                x, z = cx + 0.15 * t, cz + k * 0.085 * (1 - t * t) - k * 0.03
                pts.append((x, front(x, z) - 0.006, z))
            tube(pts, [0.026, 0.036, 0.04, 0.036, 0.026], ink, root)
        else:
            dx, dz = look
            y = front(cx, cz)
            ball((cx + dx * 0.04, y + 0.035, cz + dz * 0.04), (0.135, 0.09, 0.145), ink, root)
            glint = material("glint", "#FFFFFF", 0.2, emit=1.2)
            ball((cx + dx * 0.05 - 0.045, y - 0.05, cz + dz * 0.04 + 0.055), (0.036, 0.018, 0.036), glint, root, seg=24)
            if eyes == "sleepy":  # a heavy upper lid is the character's signature
                lid = ball((cx, y + 0.045, cz + 0.095), (0.18, 0.125, 0.105), material("lid", PATCH, 0.6, sheen=0.2),
                           root, rot=(0.25, 0, -0.18 * s))
                lid.name = "lid"
    return root


def paw(loc, direction, parent=None, r=0.27, spread=0.13, claw=0.2):
    """A round paw with two claws pointing along direction."""
    d = Vector(direction).normalized()
    side = d.cross(Vector((0, -1, 0)))
    side = side.normalized() if side.length > 0.05 else Vector((1, 0, 0))
    ball(loc, (r, r, r), coat(), parent, seg=48)
    m = material("claw", CLAW, 0.3, coat=0.5)
    out = Vector((0, -1, 0))
    for s in (-1, 1):
        a = Vector(loc) + side * spread * s + d * r * 0.62 + out * r * 0.62
        b = a + d * claw * 0.62 + out * 0.045
        c = a + d * claw + out * 0.0
        tube([a, b, c], [0.078, 0.074, 0.045], m, parent)


def parcel(loc, size=2.2, rot=(0, 0, 0), arrow=True, color=PARCEL, dark=PARCEL_DARK, tab=TAB, key=""):
    root = bpy.data.objects.new("parcel", None)
    bpy.context.collection.objects.link(root)
    root.location, root.rotation_euler = loc, Euler([math.radians(d) for d in rot])
    w, d, h = size, size * 0.56, size * 0.8
    body = material("parcel" + key, color, 0.34, coat=0.35)
    rounded_box((0, 0, 0), (w, d, h), body, bevel=size * 0.095, parent=root)
    rounded_box((0, 0.0, -h / 2 + size * 0.012), (w * 0.996, d * 0.996, size * 0.12),
                material("base" + key, dark, 0.4), bevel=size * 0.05, parent=root)
    t = size * 0.075
    ribbon = material("tab" + key, tab, 0.4, sheen=0.2)
    shape = [(-t, 0.02 * size), (t, 0.02 * size), (t * 1.05, -0.17 * size), (0, -0.125 * size), (-t * 1.05, -0.17 * size)]
    slab(rounded(shape, size * 0.012), 0.006 * size, ribbon, (0, -d / 2 - 0.006 * size, h / 2 - 0.02 * size), root, 0.006 * size)
    rounded_box((0, 0, h / 2 + 0.002 * size), (t * 2, d * 0.9, 0.018 * size), ribbon, bevel=0.006 * size, parent=root)
    if arrow:
        k = size / 2.2
        shape = [(0, 0.5), (0.4, 0.09), (0.155, 0.09), (0.155, -0.33), (-0.155, -0.33), (-0.155, 0.09), (-0.4, 0.09)]
        cream = material("print", "#FFF6E2", 0.45)
        zc = -0.17 * size + 0.12 * k
        slab([(x * k, z * k) for x, z in rounded(shape, 0.06)], 0.012 * k, cream, (0, -d / 2 - 0.004, zc), root, 0.012 * k)
        bar = [(-0.36, 0.045), (0.36, 0.045), (0.36, -0.045), (-0.36, -0.045)]
        slab([(x * k, z * k) for x, z in rounded(bar, 0.04)], 0.012 * k, cream, (0, -d / 2 - 0.004, zc - 0.47 * k), root, 0.012 * k)
    return root


def belly(loc, scale):
    return ball(loc, scale, material("belly", "#D79A66", 0.62, sheen=0.35, bump=0.18))


# ---------------------------------------------------------------- stage

def reset():
    bpy.ops.wm.read_factory_settings(use_empty=True)
    w = bpy.data.worlds.new("w")
    bpy.context.scene.world = w
    w.use_nodes = True


def world(color, strength=1.0):
    nt = bpy.context.scene.world.node_tree
    bg = next((n for n in nt.nodes if n.type == "BACKGROUND"), None) or nt.nodes.new("ShaderNodeBackground")
    out = next((n for n in nt.nodes if n.type == "OUTPUT_WORLD"), None) or nt.nodes.new("ShaderNodeOutputWorld")
    nt.links.new(bg.outputs[0], out.inputs[0])
    bg.inputs[0].default_value = lin(color)
    bg.inputs[1].default_value = strength


def area(loc, target, power, size, color="#FFFFFF"):
    l = bpy.data.lights.new("area", "AREA")
    l.energy, l.size, l.color = power, size, lin(color)[:3]
    o = bpy.data.objects.new("area", l)
    bpy.context.collection.objects.link(o)
    o.location = loc
    o.rotation_euler = (Vector(target) - Vector(loc)).to_track_quat("-Z", "Y").to_euler()
    return o


def camera(loc, target, lens=70):
    c = bpy.data.cameras.new("cam")
    c.lens = lens
    o = bpy.data.objects.new("cam", c)
    bpy.context.collection.objects.link(o)
    o.location = loc
    o.rotation_euler = (Vector(target) - Vector(loc)).to_track_quat("-Z", "Y").to_euler()
    bpy.context.scene.camera = o
    return o


def studio(key="#FFF1E0", rim="#C9A6FF", power=1.0):
    area((-4, -6, 6), (0, 0, 0), 620 * power, 5, key)
    area((5, -4, 2.5), (0, 0, -0.5), 170 * power, 6, "#FFE3D0")
    area((3.5, 5, 5), (0, 0, 0), 520 * power, 3, rim)
    world("#FFF4E8", 0.45)


def render(out, res, samples, engine, transparent=True, aspect=1.0, anim=False, views=("Khronos PBR Neutral", "Standard")):
    sc = bpy.context.scene
    if engine == "cycles":
        sc.render.engine = "CYCLES"
        prefs = bpy.context.preferences.addons["cycles"].preferences
        try:
            prefs.compute_device_type = "METAL"
            prefs.get_devices()
            for d in prefs.devices:
                d.use = d.type == "METAL"
            sc.cycles.device = "GPU"
        except Exception as e:
            print("cycles on cpu:", e)
        sc.cycles.samples = samples
        sc.cycles.use_denoising = True
        sc.cycles.max_bounces = 6
    else:
        names = [e.identifier for e in sc.render.bl_rna.properties["engine"].enum_items]
        sc.render.engine = next(n for n in names if "EEVEE" in n)
        sc.eevee.taa_render_samples = samples
    sc.render.film_transparent = transparent
    sc.render.resolution_x, sc.render.resolution_y = int(res * aspect), res
    sc.render.image_settings.file_format = "PNG"
    sc.render.image_settings.color_mode = "RGBA" if transparent else "RGB"
    for vt in views:
        try:
            sc.view_settings.view_transform = vt
            break
        except TypeError:
            continue
    sc.render.filepath = os.path.abspath(out) + ("/" if anim else "")
    bpy.ops.render.render(animation=anim, write_still=not anim)


# ---------------------------------------------------------------- poses

def torso(loc=(0, 0.15, -1.45), scale=(0.86, 0.68, 1.02), tummy=True):
    ball(loc, scale, coat())
    if tummy:
        belly((loc[0], loc[1] - 0.2, loc[2] - 0.08), (scale[0] * 0.72, scale[1] * 0.82, scale[2] * 0.76))


def feet(z=-2.3, x=0.62, y=-0.5):
    for s in (-1, 1):
        tube([(0.5 * s, 0.05, z + 0.12), (x * s, y * 0.5, z + 0.02), ((x + 0.06) * s, y, z)], [0.38, 0.36, 0.3], coat())
        paw(((x + 0.06) * s, y - 0.06, z + 0.03), (0.12 * s, -0.3, 1), r=0.3, claw=0.17)


def arm(s, pts, direction, r=0.27, radii=None):
    """s is -1 for screen left, 1 for screen right. pts runs from shoulder to wrist."""
    pts = [(x * s, y, z) for x, y, z in pts]
    n = len(pts)
    tube(pts, radii or [0.36 - 0.09 * i / (n - 1) for i in range(n)], coat())
    d = (direction[0] * s, direction[1], direction[2])
    paw(pts[-1], d, r=r)


def pose_hug():
    """The approved mascot: asleep on the parcel."""
    ball((0.05, 0.72, -1.2), (1.22, 0.7, 1.25), coat())
    parcel((0, -0.35, -1.6), 2.2)
    head((-0.06, -0.42, 0.16), (10, -15, 0), "closed").scale = (1.14, 1.14, 1.14)
    for s in (-1, 1):
        tube([(0.75 * s, 0.6, -0.5), (1.08 * s, 0.05, -0.5), (1.02 * s, -0.75, -0.66), (0.9 * s, -1.0, -0.98)],
             [0.42, 0.43, 0.38, 0.3], coat())
        paw((0.88 * s, -1.04, -1.0), (-0.05 * s, 0, -1), r=0.3)
    camera((0, -12, 0.35), (0, 0, -0.75), 80)


def pose_hello():
    torso()
    feet()
    head((0, -0.12, 0.1), (4, 7, 0), "sleepy", "smile")
    arm(1, [(0.62, 0.05, -0.85), (1.15, -0.1, -0.75), (1.4, -0.2, -0.15), (1.42, -0.25, 0.3)], (0.12, 0, 1))
    arm(-1, [(0.62, 0.05, -0.85), (1.0, -0.25, -1.3), (0.72, -0.75, -1.62)], (-0.7, -0.2, -0.35))
    camera((0, -12, 0), (0.12, 0, -0.72), 78)


def pose_carry():
    """Working: walks the parcel over, eyes on it."""
    torso()
    feet()
    head((0, -0.05, 0.12), (12, -5, 6), "sleepy", "smile", look=(0.3, -1.0))
    parcel((0, -0.95, -1.42), 1.25, rot=(0, 5, 0))
    for s in (-1, 1):
        arm(s, [(0.62, 0.05, -0.85), (1.05, -0.4, -1.05), (0.78, -1.05, -1.42)], (-1, -0.35, -0.1))
    camera((0, -12, 0), (0, 0, -0.75), 78)


def pose_cheer():
    torso()
    feet()
    head((0, -0.12, 0.05), (-6, 0, 0), "happy", "open")
    for s in (-1, 1):
        arm(s, [(0.6, 0.05, -0.85), (1.12, 0.0, -0.5), (1.3, -0.05, 0.25), (1.02, -0.1, 0.95)], (-0.25, 0, 1))
    parcel((0, -0.05, 1.62), 1.15, rot=(0, -7, 0))
    camera((0, -12, 0.2), (0, 0, -0.05), 66)


def pose_oops():
    """Something needs a hand: curious, never alarmed."""
    torso()
    feet()
    head((0.02, -0.1, 0.1), (10, 13, -10), "open", "flat", look=(-1.0, -0.8))
    parcel((-1.5, -0.75, -2.0), 1.15, rot=(0, 14, 16), arrow=True)
    arm(-1, [(0.62, 0.05, -0.85), (1.05, -0.35, -1.1), (1.28, -0.85, -1.36)], (0.2, -0.2, -1))
    arm(1, [(0.62, 0.05, -0.85), (1.08, -0.3, -0.55), (0.8, -0.78, -0.3)], (-0.5, -0.1, 0.9))
    camera((0, -12, 0), (-0.25, 0, -0.75), 74)


def rope_z(x):
    return 0.95 + 0.012 * x * x


def hammock(x0=0.0, eyes="sleepy", load=True):
    """Hangs under the line by all four limbs, the parcel asleep on its belly."""
    ball((x0 + 0.95, 0.1, -0.95), (1.3, 0.72, 0.74), coat())
    belly((x0 + 0.95, 0.0, -0.76), (1.12, 0.66, 0.66))
    head((x0 - 0.72, -0.35, -0.62), (4, -16, -8), eyes, "smile").scale = (0.95,) * 3
    for px, py, hx in ((0.25, -0.45, -0.05), (0.35, 0.5, 0.35), (1.75, -0.4, 2.0), (1.85, 0.5, 2.4)):
        z = rope_z(x0 + hx)
        tube([(x0 + px, py, -0.75), (x0 + (px + hx) / 2 + 0.05, py * 0.9 - 0.05, 0.12), (x0 + hx, py * 0.35 - 0.05, z - 0.08)],
             [0.36, 0.31, 0.25], coat())
        paw((x0 + hx, py * 0.3 - 0.1, z + 0.02), (0.05, -0.25, 1), r=0.25, claw=0.17, spread=0.12)
    if load:
        parcel((x0 + 1.02, -0.2, 0.05), 1.1, rot=(0, -6, 0))


def world_line():
    """Direction 1. The version history is a line, and the sloth travels along it."""
    world("#C9EAF0", 1.0)
    rope = material("rope", "#C99B5F", 0.8, bump=0.4)
    tube([(x, 0, rope_z(x)) for x in np.linspace(-9, 9, 13)], [0.055] * 13, rope)
    hammock(1.15)
    for i, (x, c, d, t) in enumerate(((-4.9, "#F4B83F", "#B87A12", "#FFE3A0"), (-3.1, "#F0705A", "#A83A2B", "#FFC2B0"),
                                      (-1.3, "#2E9E8F", "#17635B", "#A6E8DC"))):
        z = rope_z(x)
        drop = 0.75 + 0.12 * (i % 2)
        tube([(x, 0, z), (x, 0, z - drop)], [0.022, 0.022], rope)
        ball((x, -0.02, z), (0.1, 0.1, 0.1), rope, seg=24)
        parcel((x, 0, z - drop - 0.46), 1.12, rot=(0, (-4, 3, -2)[i], (10, -8, 6)[i]), arrow=False, color=c, dark=d, tab=t, key=str(i))
    leaf_ = [material("leaf%d" % i, c, 0.5, sheen=0.2) for i, c in enumerate(("#3E8E5A", "#2C6E4C", "#6DB071"))]
    rng = np.random.default_rng(4)
    for i in range(46):
        side = -1 if i % 2 else 1
        x, y, z = side * rng.uniform(4.6, 7.6), rng.uniform(1.2, 4), rng.uniform(1.7, 3.9)
        o = ball((x, y, z), (0.75, 0.09, 0.3), leaf_[i % 3], rot=(rng.uniform(-.5, .5), rng.uniform(-1.1, 1.1), rng.uniform(-.5, .5)), seg=24)
    ball((0, 26, -13), (30, 5, 13), material("hill", "#8FD3A8", 1.0), seg=64)
    ball((-14, 32, -12), (20, 5, 14), material("hill2", "#B4E3C4", 1.0), seg=64)
    area((-5, -7, 8), (0, 0, 0), 1150, 5, "#FFF0D2")
    area((6, -5, 1), (1, 0, -1), 260, 6, "#DDF3FF")
    camera((-0.75, -16, 0.35), (-0.75, 0, 0.1), 56)


def swing(make, pivot, sway, slide=0.0, phase=0.0, frames=72, axis=1):
    """Hang whatever make() builds from a pivot and let it swing in a seamless loop."""
    before = set(bpy.data.objects)
    make()
    root = bpy.data.objects.new("swing", None)
    bpy.context.collection.objects.link(root)
    root.location = pivot
    bpy.context.view_layer.update()
    for o in set(bpy.data.objects) - before - {root}:
        if o.parent is None:
            o.parent = root
            o.matrix_parent_inverse = root.matrix_world.inverted()
    for f in range(0, frames + 1, 3):
        t = 2 * math.pi * f / frames + phase
        rot = [0.0, 0.0, 0.0]
        rot[axis] = math.radians(sway) * math.sin(t)
        root.rotation_euler = rot
        root.location = (pivot[0] + slide * math.sin(t - 0.6), pivot[1], pivot[2])
        root.keyframe_insert("rotation_euler", frame=f)
        root.keyframe_insert("location", frame=f)


def loop_line():
    """The waiting loop: a slow swing that says work is going on and nothing is wrong."""
    global hammock
    still = hammock
    hammock = lambda x: swing(lambda: still(x), (x + 1.0, 0, rope_z(x)), 2.4, slide=0.12, axis=0)
    try:
        world_line()
    finally:
        hammock = still


def world_hatch():
    """Direction 2. The name made literal: a slot in the wall, and somebody kind behind it."""
    world("#FFE9D8", 0.55)
    wall = rounded_box((0, 1.0, 0), (26, 1.0, 16), material("wall", "#E8573F", 0.7, bump=0.05), bevel=0.02)
    cut = rounded_box((1.7, 1.0, 0.35), (4.9, 3, 2.6), material("cut", "#5B1D18", 0.8), bevel=1.0)
    cut.modifiers["b"].segments = 24
    bo = wall.modifiers.new("slot", "BOOLEAN")
    bo.object, bo.operation = cut, "DIFFERENCE"
    cut.hide_render = True
    lip = [(x, z) for x, z in rounded([(-2.72, 1.57), (2.72, 1.57), (2.72, -1.57), (-2.72, -1.57)], 1.15, 20)]
    frame = bpy.data.curves.new("lip", "CURVE")
    frame.dimensions, frame.bevel_depth, frame.bevel_resolution = "3D", 0.2, 10
    sp = frame.splines.new("POLY")
    sp.points.add(len(lip) - 1)
    for pt, (x, z) in zip(sp.points, lip):
        pt.co = (x + 1.7, 0.45, z + 0.35, 1)
    sp.use_cyclic_u = True
    fo = bpy.data.objects.new("lip", frame)
    bpy.context.collection.objects.link(fo)
    frame.materials.append(material("lip", "#FFD9A8", 0.35, coat=0.4))
    rounded_box((1.7, 4.2, 0.35), (9, 0.2, 7), material("inside", "#7A2A20", 0.9), bevel=0.02)
    ball((1.75, 1.35, -0.9), (1.25, 0.7, 1.2), coat())
    head((1.62, 0.05, 0.42), (6, -9, 6), "sleepy", "smile", look=(-0.7, -0.9)).scale = (1.12,) * 3
    parcel((0.35, -1.15, -1.72), 1.75, rot=(0, -6, 8))
    for s, pts, d in ((-1, [(0.75, 0.7, -0.62), (-0.35, -0.2, -0.75), (-0.62, -1.3, -1.35)], (0.5, 0, -1)),
                      (1, [(2.7, 0.7, -0.62), (2.05, -0.55, -0.85), (1.32, -1.45, -1.45)], (-0.6, 0, -1))):
        tube(pts, [0.42, 0.38, 0.3], coat())
        paw(pts[-1], d, r=0.3)
    area((-5, -13, 8), (0.5, 0, 0), 3000, 9, "#FFF1DE")
    area((5, -7, 0), (1, 0, 0), 260, 6, "#FFD2C0")
    area((1.7, 2.6, 2.4), (1.7, 0.8, 0), 160, 2, "#FFC98A")
    camera((-0.55, -17, -0.2), (-0.55, 0, -0.35), 58)


def world_night():
    """Direction 3. You go to bed, the sloth takes the shift."""
    world("#2A3E7D", 0.8)
    floor = rounded_box((0, 6, -2.75), (60, 30, 0.4), material("floor", "#1C2A57", 0.75), bevel=0.02)
    ball((-5.4, 14, 1.9), (1.2, 1.2, 1.2), material("moon", "#FFF3CF", 0.9, emit=1.5))
    cols = (("#F4B83F", "#B87A12", "#FFE3A0"), ("#F0705A", "#A83A2B", "#FFC2B0"), ("#2E9E8F", "#17635B", "#A6E8DC"))
    spots = ((3.35, 0.5, -1.78, 1.95, -8), (3.2, 0.4, -0.45, 1.35, 12), (-0.7, 0.9, -1.85, 1.75, 14))
    for i, (x, y, z, k, r) in enumerate(spots):
        c, d, t = cols[i]
        parcel((x, y, z), k, rot=(0, 0, r), arrow=False, color=c, dark=d, tab=t, key=str(i))
    ball((1.42, 0.75, -1.35), (1.2, 0.7, 1.15), coat())
    parcel((1.4, -0.35, -1.68), 2.15)
    head((1.34, -0.42, 0.05), (10, -15, 0), "closed").scale = (1.12,) * 3
    for s in (-1, 1):
        tube([(1.4 + 0.75 * s, 0.6, -0.6), (1.4 + 1.06 * s, 0.05, -0.6), (1.4 + 1.0 * s, -0.75, -0.76), (1.4 + 0.88 * s, -1.0, -1.08)],
             [0.42, 0.43, 0.38, 0.3], coat())
        paw((1.4 + 0.86 * s, -1.04, -1.1), (-0.05 * s, 0, -1), r=0.3)
    brass = material("brass", "#D9A24A", 0.3, coat=0.5)
    ball((-1.95, -0.9, -2.5), (0.42, 0.42, 0.08), brass)
    ball((-1.95, -0.9, -2.02), (0.33, 0.33, 0.42), material("glow", "#FFC26B", 0.4, emit=5))
    ball((-1.95, -0.9, -1.55), (0.3, 0.3, 0.1), brass)
    l = bpy.data.lights.new("lamp", "POINT")
    l.energy, l.color, l.shadow_soft_size = 420, lin("#FFB765")[:3], 0.5
    lo = bpy.data.objects.new("lamp", l)
    bpy.context.collection.objects.link(lo)
    lo.location = (-1.6, -2.1, -1.2)
    area((-4, -8, 7), (1.4, 0, 0), 900, 6, "#B9C8FF")
    area((6, 4, 5), (1, 0, 0), 700, 3, "#8FA8FF")
    camera((-0.6, -15, 0.5), (-0.6, 0, -0.35), 62)


POSES = {"hug": pose_hug, "hello": pose_hello, "carry": pose_carry, "cheer": pose_cheer, "oops": pose_oops}
WORLDS = {"loop": loop_line, "line": world_line, "hatch": world_hatch, "night": world_night}


def main():
    argv = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    ap = argparse.ArgumentParser()
    ap.add_argument("--scene", default="hug", choices=[*POSES, *WORLDS])
    ap.add_argument("--out", default="out.png")
    ap.add_argument("--res", type=int, default=640)
    ap.add_argument("--samples", type=int, default=32)
    ap.add_argument("--frames", help="render an animation range, e.g. 0-35, to OUT/0000.png")
    ap.add_argument("--engine", default="eevee", choices=["eevee", "cycles"])
    a = ap.parse_args(argv)
    reset()
    if a.scene in POSES:
        POSES[a.scene]()
        studio()
        render(a.out, a.res, a.samples, a.engine)
    else:
        WORLDS[a.scene]()
        if a.frames:
            sc = bpy.context.scene
            sc.frame_start, sc.frame_end = map(int, a.frames.split("-"))
            render(os.path.join(a.out, ""), a.res, a.samples, a.engine, transparent=False, aspect=16 / 9, anim=True)
        else:
            render(a.out, a.res, a.samples, a.engine, transparent=False, aspect=16 / 9)


if __name__ == "__main__":
    main()
