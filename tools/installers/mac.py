#!/usr/bin/env python3
"""Makes the disk image for the Mac: slot on the left, Applications on the right, the rope between them, and a page that helps past the warning.

    python3 tools/installers/mac.py APP OUT.dmg

APP is a finished slot.app; it goes in exactly as it is. Needs dmgbuild (pip install dmgbuild) and Chrome or Chromium for the help page.
The window is written into the image directly, so Finder never has to open for it.
"""
import os
import subprocess
import sys
import tempfile

import artwork
import dmgbuild

HELP = "If your Mac warns you.pdf"
CHROME = os.environ.get("CHROME", "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome")


def main():
    app, out = sys.argv[1:3]
    look = os.path.abspath(artwork.OUT)
    pdf = f"{look}/{HELP}"
    with tempfile.TemporaryDirectory(prefix="slot-help-") as profile:
        subprocess.run([CHROME, "--headless=new", "--disable-gpu", "--no-first-run", f"--user-data-dir={profile}", "--no-pdf-header-footer", f"--print-to-pdf={pdf}", f"file://{look}/help.html"],
                       check=True, timeout=50, stderr=subprocess.DEVNULL)
    width, height = artwork.WINDOW
    dmgbuild.build_dmg(out, "slot", settings={
        "format": "ULMO",
        "files": [app, pdf],
        "symlinks": {"Applications": "/Applications"},
        "hide_extensions": [HELP],  # never slot.app: the mark would break its seal, and Finder hides that ending by itself
        "icon": "desktopApp/icons/Slot.icns",
        "background": f"{look}/background.png",
        "window_rect": ((240, 200), (width, height + 28)),  # 28 is the title bar
        "default_view": "icon-view",
        "show_status_bar": False, "show_tab_view": False, "show_toolbar": False, "show_pathbar": False, "show_sidebar": False,
        "icon_size": 104, "text_size": 13, "arrange_by": None, "label_pos": "bottom",
        "icon_locations": {"slot.app": artwork.SLOT, "Applications": artwork.FOLDER, HELP: artwork.HELP},
    })


if __name__ == "__main__":
    main()
