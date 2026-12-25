# Releasing slot

1. Raise `slot.version` and `slot.versionCode` in `gradle.properties`.
2. Restart the test store and run the tests ([testing](testing.md)).
3. If libraries changed, run `./gradlew -I tools/libraries.init.gradle.kts slotDeps --no-configuration-cache` and bring `licenses.txt` up to date.
4. Build each package on its own system. The commands are in [DEVELOPERS.md](../DEVELOPERS.md). There is no CI, on purpose.
5. Sign, then try each package on a real device before anyone else gets it.

## Signing

Keys never go into this folder.

| Package | What it needs |
| --- | --- |
| Android | A key of slot's own, given through `SLOT_KEYSTORE`, `SLOT_KEYSTORE_PASSWORD`, `SLOT_KEY_ALIAS` and, if different, `SLOT_KEY_PASSWORD`. Keep it for good: without it nobody can update slot. slot can make one and publish itself |
| Mac | An Apple Developer ID and notarisation. Without them macOS warns people when they open slot |
| Windows | A code signing certificate. Without it Windows warns people when they install slot |
| Linux | Nothing |
| Web | Any host with HTTPS that serves `.wasm` as `application/wasm` |

## Store pictures

`store/pictures` shows real screens of slot, photographed on a small set in Blender. When the screens change, take new ones (360 × 728 points at 4.5 pixels per point, with invented data) as `en-app.png`, `en-describe.png` and so on, and render again:

```
python3 tools/blender/store_screens.py screens pictures screens/ready
blender -b --factory-startup -P tools/blender/store_pictures.py -- --scene app --lang en --screens screens/ready --out renders/en-app.png
python3 tools/blender/store_words.py renders store/pictures
```

`pictures` holds the three invented screenshots of the example app (`t1-en.png` to `t3-de.png`). The scenes are `app`, `describe`, `live`, `update` and `home`, once per language, plus `seal` and `banner`. While you work on a scene, `--res 960 --samples 24 --density 0.4` is enough. With `--gpu` a Mac renders several times faster, but needs about 10 GB of free memory for it. The headlines are in `store_words.py`, which also keeps every file below Zapstore's 500 KB.

`store_screens.py` cuts the app cards out of the `home` screen, and its shadows follow the pictures in `describe`. If those pages change, bring `CARDS` and `SHOTS` up to date.

## Pictures inside slot

The chest, the key, the sloth on watch and the two places for a copy are `ui/src/commonMain/composeResources/drawable/safe_*.webp`. To change one, render it again and pack all of them:

```
blender -b --factory-startup -P tools/blender/safety_scenes.py -- --scene asleep --res 860 --samples 56 --out renders/asleep.png
blender -b --factory-startup -P tools/blender/safety_scenes.py -- --scene chest --frames 0-15 --res 560 --samples 40 --out renders/chest
python3 tools/blender/pack_safety_media.py renders ui/src/commonMain/composeResources/drawable
```

The scenes are `asleep`, `awake`, `peek`, `cloud`, `stick`, `key` and `chest`; the last one has 16 frames, from open to locked. The script prints the size of each picture. If the shape of the chest or the edge under the peeking sloth changes, bring `CHEST_SHAPE` in `Keepsakes.kt` and `PEEK_EDGE` in `Parts.kt` up to date.

## The web version

Copy `webApp/build/dist/wasmJs/productionExecutable` to the host. The page already carries its security policy. Two more headers belong on the server: `X-Frame-Options: DENY` (so no other site can put slot in a frame) and `Cache-Control: no-cache` for `index.html`, `start.js` and `slot.js`.

Profiles and drafts live in the browser under the page's address. **Moving slot to another address leaves them behind**, so choose the address once.

## Android shrinking

`isMinifyEnabled` is off. Shrinking would make the app much smaller, but it rewrites the code that signs other people's apps. Turn it on together with a full run on a phone, not before.
