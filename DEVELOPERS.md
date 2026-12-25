# slot for developers

slot publishes Android apps to [Zapstore](https://zapstore.dev) and looks after them. It is one Kotlin Multiplatform app for Mac, Windows, Linux, Android and the web. It has no backend: profiles, signing keys, drafts and recovery stay on the person's device.

slot is under the [Mozilla Public License 2.0 with the Commons Clause](LICENSE): free to use and change, not to sell. How to take part is in [CONTRIBUTING.md](CONTRIBUTING.md).

## What happens when somebody publishes

1. **Read the file.** `AppFile` parses the APK or AAB in plain Kotlin, on every platform: package, version, architectures, permissions, icon, certificate, signing lineage.
2. **Seal it.** On desktop and Android slot creates a signing key, or imports one, and signs with `apksig`. On desktop `bundletool` turns an AAB into an APK first.
3. **Prove ownership.** The app's key signs a message that names the publisher (NIP-C1, kind 30509).
4. **Sign** three records: the app (32267), the file (3063) and the release (30063), as in NIP-82, together with the permission to upload. All of them are fixed before the first one is signed and each signature is stored at once, so nobody approves anything twice. See [signing](docs/signing.md).
5. **Upload** the APK and the pictures to Zapstore's file server (Blossom), then send the records. An interrupted publication repeats exactly the same ones.
6. **Wait for the verdict.** Zapstore reads the APK itself. slot asks until the app is listed, or explains what was refused.

People never see any of these words. Zapstore runs on Nostr, and a "profile" in slot is a Nostr key pair. It can live in slot, in a remote signer (NIP-46), in a signer app (NIP-55) or in a browser extension (NIP-07).

## The parts

| Folder | What it is |
| --- | --- |
| `core` | The engine, without interface: files, sealing, vault, recovery, network, publishing |
| `ui` | Every screen, shared by all platforms (Compose Multiplatform, Material 3) |
| `desktopApp`, `androidApp`, `webApp` | Thin shells: windows, file dialogs, notifications, background work |
| `tools` | Texts, test store, library list, Mac packaging, Blender scenes of the sloth, the safety pages and the store pictures |
| `store` | slot's own page on Zapstore: [texts](store/listing.md) and pictures |
| `docs` | [How slot follows Zapstore](docs/zapstore.md), [what a package contains](docs/package.md), [how slot asks for signatures](docs/signing.md), [testing](docs/testing.md), [releasing](docs/releasing.md) |

Good places to start reading: `core/.../publish/Slot.kt` (everything the interface can ask for), `publish/Publisher.kt` (the steps above), `net/Catalog.kt` (what the store says), `ui/.../Shell.kt` (navigation).

Records, signatures, signers and relays come from [Quartz](https://github.com/vitorpamplona/amethyst/tree/main/quartz). It is published over Nostr, and the Magpie plugin in `settings.gradle.kts` checks every file against one trusted key.

## Run it

You need a Java 21 JDK. For Android you also need the Android SDK with platform 37, and a `local.properties` with `sdk.dir=/path/to/sdk`.

```
./gradlew :desktopApp:run                      # start on this computer
./gradlew :androidApp:installDebug             # on a connected phone, beside a real slot
./gradlew :webApp:wasmJsBrowserDevelopmentRun  # in the browser
```

**This talks to the real Zapstore.** To try things out, use the local copy instead. It needs Go and git:

```
tools/teststore/start.sh
SLOT_HOME=/tmp/slot-trial SLOT_TEST_RELAY=ws://localhost:3334 SLOT_TEST_FILES=http://localhost:3335 ./gradlew :desktopApp:run
```

## Test it

```
./gradlew :core:desktopTest
```

`StoreTest` needs the test store and is skipped without it. More in [docs/testing.md](docs/testing.md).

## Build packages

| Command | Result |
| --- | --- |
| `tools/package-mac.sh` | `build/slot-<version>-mac-arm64.dmg` |
| `./gradlew :desktopApp:packageMsi` | Windows installer, on Windows |
| `./gradlew :desktopApp:packageDeb` or `packageRpm` | Linux package, on Linux |
| `./gradlew :androidApp:assembleRelease` | APK, signed when `SLOT_KEYSTORE` is set |
| `./gradlew :webApp:wasmJsBrowserDistribution` | Static files in `webApp/build/dist/wasmJs/productionExecutable` |

There is no CI. Releases are built by hand, see [docs/releasing.md](docs/releasing.md). The Windows and Linux packages haven't been built yet.

## What works where

| | Desktop | Android | Web |
| --- | --- | --- | --- |
| First publication of an app | yes | yes | no, it needs the app's key |
| Update, edit, answer comments, take down | yes | yes | yes, when the new file is already signed with the app's key |
| Turn an .aab into an app | yes | no | no |
| Make and hold app keys | yes | yes | no, a browser is no safe place for them |
| Carry on in the background | while slot is open | yes | while the tab is open |

## Texts

Every text is one line in `tools/strings.py`: key, English, German. Run `python3 tools/strings.py` after a change.

## Another store later

A store's addresses and limits are in `core/.../net/Store.kt`. The code that speaks to it is in `Catalog`, `Files` and `Publisher`. File reading, sealing, profiles, recovery and most screens don't depend on Zapstore.

## Rules

- No secret in logs, errors, clipboard histories or this repository.
- Whatever a person began is saved, step by step (`Slot.keep`, `Slot.hold`). Leaving is never a decision to throw something away.
- slot never signs with a profile by itself, except where the key is on the device and the person started the publication.
- What strangers can send (comments, names, pictures, links) goes through the limits in [docs/safety.md](docs/safety.md).
- slot never re-signs an app without saying so, and never publishes again by itself after a refusal.
- Test only with throwaway keys and the test store.
