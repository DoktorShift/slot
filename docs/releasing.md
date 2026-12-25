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

## The web version

Copy `webApp/build/dist/wasmJs/productionExecutable` to the host. The page already carries its security policy. Two more headers belong on the server: `X-Frame-Options: DENY` (so no other site can put slot in a frame) and `Cache-Control: no-cache` for `index.html`, `start.js` and `slot.js`.

Profiles and drafts live in the browser under the page's address. **Moving slot to another address leaves them behind**, so choose the address once.

## Android shrinking

`isMinifyEnabled` is off. Shrinking would make the app much smaller, but it rewrites the code that signs other people's apps. Turn it on together with a full run on a phone, not before.
