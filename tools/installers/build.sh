#!/bin/sh
# Makes slot's installers, all three on one Mac: tools/installers/build.sh [mac] [windows] [linux]
# Needs Java 21, Node, Python 3, Chrome, and for Windows and Linux: brew install makensis squashfs
# They land in build/, or in the folder that OUT names.
set -e
cd "$(dirname "$0")/../.."
[ -n "$JAVA_HOME" ] || JAVA_HOME=$(/usr/libexec/java_home -v 21)
export JAVA_HOME OUT="${OUT:-build}" ALL="${ALL:-build/installers}"
version=$(sed -n 's/^slot.version=//p' gradle.properties)
dl=build/installers/dl
mkdir -p "$OUT" "$ALL" "$dl"

# Everything that ends up in people's hands is pinned to one exact file.
fetch() {
  [ -f "$dl/$1" ] || curl -sSfL --retry 5 -o "$dl/$1" "$2/$1"
  echo "$3  $dl/$1" | shasum -a 256 -c - >/dev/null || { echo "$1 isn't the expected file" >&2; exit 1; }
}
java=https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.13.1%2B2

python=build/installers/venv/bin/python
[ -x $python ] || { python3 -m venv build/installers/venv; $python -m pip -q install dmgbuild==2.0.0 pillow==13.0.0; }
$python tools/installers/artwork.py

for system in ${@:-mac windows linux}; do
  case $system in
    mac) tools/package-mac.sh; continue ;;
    windows) fetch OpenJDK21U-jdk_x64_windows_hotspot_21.0.13.1_2.zip "$java" bbebea1469996b276683c9299c227b294f85c847039c82633218186a4ad4fbf2 ;;
    linux)
      fetch OpenJDK21U-jdk_x64_linux_hotspot_21.0.13.1_2.tar.gz "$java" bb8a93f9ae6e7a693b2b721e85dbeff26ae1a77447985a8d7afcdd9c7cf6222e
      fetch runtime-x86_64 https://github.com/AppImage/type2-runtime/releases/download/20251108 2fca8b443c92510f1483a883f60061ad09b46b978b2631c807cd873a47ec260d ;;
    *) echo "mac, windows or linux?" >&2; exit 1 ;;
  esac
  ./gradlew :desktopApp:parts -Pslot.for=$system --console=plain -q
  tools/installers/app.sh $system "$version"
  if [ $system = linux ]; then $python tools/installers/linux.py "$version"
  else
    full() { case $1 in /*) echo "$1" ;; *) echo "$PWD/$1" ;; esac; }
    "${MAKENSIS:-makensis}" -V2 -INPUTCHARSET UTF8 -DVERSION="$version" -DOUT="$(full "$OUT")/slot-$version-windows-setup.exe" \
      -DART="$PWD/build/installers/look" -DFROM="$(full "$ALL")/windows/slot" tools/installers/windows.nsi
  fi
done
ls -l "$OUT"/slot-"$version"-*
