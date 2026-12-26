#!/usr/bin/env python3
"""Makes slot-VERSION-linux.deb and slot-VERSION-linux.AppImage from the program that app.sh put together.

    python3 tools/installers/linux.py VERSION

Needs Pillow and mksquashfs (or its path in MKSQUASHFS). It runs on any system, because a .deb is only an archive with a certain order.
"""
import datetime
import io
import os
import shutil
import subprocess
import sys
import tarfile
import tempfile
import time

from PIL import Image

ID = "dev.slot.desktop"
HERE = "tools/installers/linux"
PROGRAM = os.environ.get("ALL", "build/installers") + "/linux/slot"
OUT = os.environ.get("OUT", "build")
NOW = int(time.time())

CONTROL = """Package: slot
Version: {version}
Architecture: amd64
Maintainer: slot <DoktorShift@users.noreply.github.com>
Installed-Size: {size}
Depends: libc6 (>= 2.31), libstdc++6, zlib1g, libx11-6, libxext6, libxi6, libxrender1, libxtst6, libfreetype6, libfontconfig1, libgl1, libasound2t64 | libasound2, xdg-utils
Recommends: libnotify-bin, gnome-keyring | kwalletmanager
Section: devel
Priority: optional
Homepage: https://github.com/DoktorShift/slot
Description: Puts the Android app you built into Zapstore
 slot takes the file your app tool gave you, checks it in plain words, puts it
 on Zapstore and looks after it from then on: updates, comments and the keys
 to your app. It needs no account and has no server of its own.
"""


def shared(version):
    """The menu entry, the icon in every size, what the software centre shows, and the kinds of files slot opens."""
    def text(name):
        with open(f"{HERE}/{ID}.{name}", "rb") as f:
            return f.read()

    today = datetime.date.today().isoformat().encode()
    out = {
        f"usr/share/applications/{ID}.desktop": text("desktop"),
        f"usr/share/mime/packages/{ID}.xml": text("mime.xml"),
        f"usr/share/metainfo/{ID}.metainfo.xml": text("metainfo.xml").replace(b"@VERSION@", version.encode()).replace(b"@DATE@", today),
    }
    icon = Image.open("desktopApp/icons/slot.png").convert("RGBA")
    for s in (512, 256, 128, 64, 48, 32):
        b = io.BytesIO()
        icon.resize((s, s), Image.LANCZOS).save(b, "PNG", optimize=True)
        out[f"usr/share/icons/hicolor/{s}x{s}/apps/{ID}.png"] = b.getvalue()
    return out


def add(tar, name, data=None, mode=0o644, link=None, folder=False):
    t = tarfile.TarInfo("./" + name)
    t.mtime, t.uid, t.gid, t.uname, t.gname, t.mode = NOW, 0, 0, "root", "root", mode
    if folder:
        t.type, t.mode = tarfile.DIRTYPE, 0o755
    elif link:
        t.type, t.linkname, t.mode = tarfile.SYMTYPE, link, 0o777
    else:
        t.size = len(data)
    tar.addfile(t, io.BytesIO(data) if data is not None else None)


def packed(fill):
    b = io.BytesIO()
    with tarfile.open(fileobj=b, mode="w:xz", format=tarfile.GNU_FORMAT, preset=6) as tar:
        fill(tar)
    return b.getvalue()


def deb(version, path):
    """For Ubuntu, Mint and Debian. Their own tools refresh the menu, the icons and the file kinds afterwards."""
    size = sum(os.path.getsize(os.path.join(d, f)) for d, _, fs in os.walk(PROGRAM) for f in fs) // 1024

    def data(tar):
        made = set()

        def folders(name):
            parts = name.split("/")[:-1]
            for i in range(len(parts)):
                p = "/".join(parts[: i + 1])
                if p not in made:
                    made.add(p)
                    add(tar, p, folder=True)

        for d, subs, files in os.walk(PROGRAM):
            subs.sort()
            for f in sorted(files):
                full = os.path.join(d, f)
                name = "opt/slot/" + os.path.relpath(full, PROGRAM)
                folders(name)
                if os.path.islink(full):
                    add(tar, name, link=os.readlink(full))
                else:
                    with open(full, "rb") as src:
                        add(tar, name, src.read(), 0o755 if os.access(full, os.X_OK) else 0o644)
            if not subs and not files:
                folders("opt/slot/" + os.path.relpath(d, PROGRAM) + "/")
        with open("LICENSE", "rb") as f:
            extra = {**shared(version), "usr/share/doc/slot/copyright": f.read()}
        for name, content in extra.items():
            folders(name)
            add(tar, name, content)
        folders("usr/bin/slot")
        add(tar, "usr/bin/slot", link="/opt/slot/bin/slot")

    control = CONTROL.format(version=version, size=size).encode()
    parts = [("debian-binary", b"2.0\n"), ("control.tar.xz", packed(lambda t: add(t, "control", control))), ("data.tar.xz", packed(data))]
    with open(path, "wb") as o:
        o.write(b"!<arch>\n")
        for name, content in parts:
            o.write(f"{name:<16}{NOW:<12}{0:<6}{0:<6}{'100644':<8}{len(content):<10}`\n".encode())
            o.write(content + (b"\n" if len(content) % 2 else b""))


def appimage(version, path):
    """One file that runs on nearly every other Linux."""
    with tempfile.TemporaryDirectory(prefix="slot-appimage-") as work:
        root = work + "/slot.AppDir"
        shutil.copytree(PROGRAM, root + "/opt/slot", symlinks=True)
        for name, content in shared(version).items():
            os.makedirs(os.path.dirname(f"{root}/{name}"), exist_ok=True)
            with open(f"{root}/{name}", "wb") as f:
                f.write(content)
        shutil.copy(f"{HERE}/{ID}.desktop", root)
        shutil.copy(f"{root}/usr/share/icons/hicolor/256x256/apps/{ID}.png", root)
        os.symlink(f"{ID}.png", root + "/.DirIcon")
        with open(root + "/AppRun", "w") as f:
            f.write('#!/bin/sh\nexec "$(dirname "$(readlink -f "$0")")/opt/slot/bin/slot" "$@"\n')
        os.chmod(root + "/AppRun", 0o755)
        packed_dir = work + "/slot.squashfs"
        subprocess.run([os.environ.get("MKSQUASHFS", "mksquashfs"), root, packed_dir, "-all-root", "-noappend", "-quiet", "-no-progress", "-no-xattrs",
                        "-comp", "zstd", "-Xcompression-level", "19", "-processors", "4"], check=True)
        with open(path, "wb") as o:
            for part in ("build/installers/dl/runtime-x86_64", packed_dir):
                with open(part, "rb") as f:
                    shutil.copyfileobj(f, o)
        os.chmod(path, 0o755)


def main():
    version, *only = sys.argv[1:]
    if not only or "deb" in only:
        deb(version, f"{OUT}/slot-{version}-linux.deb")
    if not only or "appimage" in only:
        appimage(version, f"{OUT}/slot-{version}-linux.AppImage")


if __name__ == "__main__":
    main()
