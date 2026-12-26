"""The sloth as it appears inside the app: needle-felted wool, natural colours, soft window light.

    blender -b --factory-startup -P app_scenes.py -- --scene hammock --out out.png [--res 900] [--samples 64]
    blender -b --factory-startup -P app_scenes.py -- --scene hammock --out frames/ --frames 0-35

Same character and poses as sloth.py. Only the surface, palette and light differ, so the
mascot reads as a crafted object and not as a cartoon. All backgrounds are transparent.
"""
import argparse
import math
import os
import sys

import bpy
from mathutils import Matrix

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import sloth as kit  # noqa: E402

kit.COAT, kit.COAT_DARK, kit.CREAM, kit.PATCH = "#C08A5C", "#8A5A38", "#FFF1DA", "#7A4A32"
kit.CLAW, kit.PARCEL, kit.PARCEL_DARK, kit.TAB = "#EADBC2", "#6A32C9", "#45199A", "#C9A8EE"

_tube = kit.tube


def _ink_above_wool(points, radii, mat, parent=None):
    """Eyes and mouth are stitched on top of the fibres."""
    if mat.name == "ink":
        points = [(x, y - 0.02, z) for x, y, z in points]
        radii = [r * 1.15 for r in radii]
    return _tube(points, radii, mat, parent)


kit.tube = _ink_above_wool

WOOL = {"coat": (0.05, 105), "face": (0.017, 210), "belly": (0.05, 95), "lid": (0.012, 170)}


def palette():
    """material() hands back an existing material by name, so these win over the kit's own."""
    kit.material("belly", "#E2B98C", 0.9, sheen=0.3, bump=0.3)
    kit.material("coat", kit.COAT, 0.95, sheen=0.3, bump=0.5)
    kit.material("lid", "#8A583C", 0.95, sheen=0.2, bump=0.3)
    kit.material("face", kit.COAT, 0.95, sheen=0.25, bump=0.35, image=kit.face_image())
    kit.material("ink", kit.INK, 0.32, coat=0.35)
    kit.material("parcel", kit.PARCEL, 0.62, coat=0.05, bump=0.12)
    kit.material("base", kit.PARCEL_DARK, 0.7)


def felt(density=1.0, bends=3):
    """Covers everything woollen with very short, matted fibres. Each more in bends doubles the memory it takes."""
    todo = []
    for o in list(bpy.context.scene.objects):
        mats = [m.name for m in getattr(o.data, "materials", []) if m] if o.data else []
        kind = next((k for k in WOOL if k in mats), None)
        if kind:
            todo.append((o, kind))
    for o, kind in todo:
        if o.type == "CURVE":
            bpy.ops.object.select_all(action="DESELECT")
            o.select_set(True)
            bpy.context.view_layer.objects.active = o
            bpy.ops.object.convert(target="MESH")
            o = bpy.context.view_layer.objects.active
        # Fibre lengths follow the object's scale, so bake it in and hang the part from the swing, if any.
        root = o.parent
        while root and root.name != "swing":
            root = root.parent
        o.data = o.data.copy()
        o.data.transform((root.matrix_world.inverted() if root else Matrix()) @ o.matrix_world)
        o.parent = root
        o.matrix_parent_inverse = Matrix()
        o.matrix_basis = Matrix()
        length, per_area = WOOL[kind]
        surface = sum(p.area for p in o.data.polygons)
        mod = o.modifiers.new("wool", "PARTICLE_SYSTEM")
        st = mod.particle_system.settings
        st.type = "HAIR"
        st.count = int(surface * per_area * 55 * density)
        st.hair_length = length
        st.hair_step = 3
        st.render_step = bends
        st.display_step = 2
        st.child_type = "SIMPLE"
        st.child_percent = 0
        st.rendered_child_count = 9
        st.child_radius = 0.035
        st.child_roundness = 1.0
        st.roughness_1 = 0.012
        st.roughness_1_size = 0.12
        st.roughness_2 = 0.02
        st.roughness_endpoint = 0.02
        st.child_length = 1.0
        st.root_radius, st.tip_radius, st.radius_scale = 0.9, 0.25, 0.0055
        st.use_advanced_hair = True
        st.factor_random = 0.006
        st.material = next(i + 1 for i, m in enumerate(o.data.materials) if m and m.name == kind)
        mod.particle_system.seed = len(o.name) * 7 + st.count % 97


def light():
    kit.area((-4.5, -6, 6), (0, 0, 0), 900, 6, "#FFF0DC")
    kit.area((5, -5, 1.5), (0, 0, -0.5), 330, 7, "#F3E9DE")
    kit.area((3.5, 5, 5), (0, 0, 0), 700, 4, "#FFE2C4")
    kit.world("#F4F1EA", 0.85)


def hammock(moving):
    """Hangs from a line that the app draws itself, so the claws close around empty space at z = 0.95."""
    kit.rope_z = lambda x: 0.95
    make = lambda: kit.hammock(-0.95, eyes="closed" if not moving else "sleepy")
    if moving:
        kit.swing(make, (0, 0, 0.95), 3.2, frames=36, axis=0)
    else:
        make()
    kit.camera((0, -16, -0.15), (0, 0, -0.35), 82)


def rest():
    kit.pose_hug()


def proud():
    """Holds the finished parcel up. Content, not jumping for joy."""
    kit.torso()
    kit.feet()
    kit.head((0, -0.12, 0.08), (-3, 5, 0), "happy", "smile")
    kit.parcel((0, -0.95, -1.4), 1.25, rot=(0, -4, 0))
    for s in (-1, 1):
        kit.arm(s, [(0.62, 0.05, -0.85), (1.05, -0.4, -1.05), (0.78, -1.05, -1.4)], (-1, -0.35, -0.1))
    kit.camera((0, -12, 0), (0, 0, -0.75), 78)


def grow():
    """A small sprout in the sloth’s hands, for the app's progress page."""
    kit.torso()
    kit.feet()
    kit.head((-0.15, -0.12, 0.1), (-3, -9, 0), "happy", "smile")
    pot = kit.material("pot", "#7840CB", bump=0.16)
    kit.rounded_box((0, -1.08, -1.87), (1.25, 1, 1.05), pot, 0.28)
    kit.rounded_box((0, -1.08, -1.41), (1.4, 1.09, 0.24), kit.material("rim", "#AB77ED"), 0.1)
    stem = kit.material("stem", "#458749")
    kit.tube([(0, -1.15, -1.31), (0.18, -1.2, -0.95), (0.49, -1.2, -0.72)], [0.06, 0.05, 0.04], stem)
    for x, z, angle, green in [(-0.15, -0.86, 0.48, "#86BC48"), (0.76, -0.5, -0.62, "#59A045")]:
        kit.ball((x, -1.22, z), (0.49, 0.13, 0.23), kit.material(green, green, bump=0.15), rot=(0, angle, 0))
    for side in (-1, 1):
        kit.arm(side, [(0.62, 0.05, -0.9), (1, -0.5, -1.45), (0.66, -1.34, -1.73)], (-1, -0.45, -0.1))
    kit.camera((0, -12, 0.45), (0, 0, -0.7), 99)


SCENES = {"grow": grow, "hammock": lambda: hammock(False), "swing": lambda: hammock(True), "rest": rest, "proud": proud, "hello": kit.pose_hello, "look": kit.pose_oops}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--scene", default="rest", choices=list(SCENES))
    ap.add_argument("--out", default="out.png")
    ap.add_argument("--res", type=int, default=640)
    ap.add_argument("--samples", type=int, default=48)
    ap.add_argument("--density", type=float, default=1.0)
    ap.add_argument("--frames")
    a = ap.parse_args(sys.argv[sys.argv.index("--") + 1:])
    kit.reset()
    palette()
    SCENES[a.scene]()
    bpy.context.view_layer.update()
    felt(a.density)
    light()
    if a.frames:
        sc = bpy.context.scene
        sc.frame_start, sc.frame_end = map(int, a.frames.split("-"))
        sc.frame_step = 2
        kit.render(os.path.join(a.out, ""), a.res, a.samples, "cycles", transparent=True, anim=True)
    else:
        kit.render(a.out, a.res, a.samples, "cycles", transparent=True)


if __name__ == "__main__":
    main()
