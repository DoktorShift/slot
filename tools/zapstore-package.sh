#!/bin/sh
# Packs slot's own page and app into one ZIP for slot: build/slot-<version>-zapstore.zip
# In slot, choose it as the next version. slot puts the right seal on the app and takes over notes, pictures and everything else that is missing.
set -e
cd "$(dirname "$0")/.."
version=$(sed -n 's/^slot.version=//p' gradle.properties)
apk=build/slot-$version-android.apk
[ -f "$apk" ] || { echo "$apk is missing" >&2; exit 1; }
out=build/slot-$version-zapstore.zip
rm -f "$out"
zip -q -X "$out" zapstore.yaml CHANGELOG.md docs/images/icon.png store/pictures/en/0*.jpg
# Without compression, slot can read the app right out of the package.
zip -q -X -0 "$out" "$apk"
echo "$out"
