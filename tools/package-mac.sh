#!/bin/sh
# Builds slot for this Mac and puts it into a .dmg. Without an Apple certificate the app is only signed for itself,
# so macOS asks people once before they can open it.
set -e
cd "$(dirname "$0")/.."
version=$(sed -n 's/^slot.version=//p' gradle.properties)
arch=$(uname -m)
[ -n "$JAVA_HOME" ] || JAVA_HOME=$(/usr/libexec/java_home -v 21)
export JAVA_HOME
./gradlew :desktopApp:createDistributable --console=plain -q
stage=$(mktemp -d)
trap 'rm -rf "$stage"' EXIT
cp -R desktopApp/build/compose/binaries/main/app/slot.app "$stage/"
# Apple's packaging tool refuses versions that start with 0. Finder should still show the real one.
plist="$stage/slot.app/Contents/Info.plist"
/usr/libexec/PlistBuddy -c "Set :CFBundleShortVersionString $version" -c "Set :CFBundleVersion $version" "$plist"
codesign --force --deep --sign - "$stage/slot.app"
codesign --verify --deep --strict "$stage/slot.app"
ln -s /Applications "$stage/Applications"
out="build/slot-$version-mac-$arch.dmg"
mkdir -p build
hdiutil create -quiet -ov -volname slot -srcfolder "$stage" -format UDZO "$out"
echo "$out"
