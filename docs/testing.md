# Testing

Everything needs a Java 21 JDK. Android also needs the Android SDK.

| What | Command | Needs |
| --- | --- | --- |
| Engine: files, sealing, recovery, publishing | `./gradlew :core:desktopTest` | The test store for `StoreTest` and one part of `SignerTest`, otherwise those are skipped |
| Links, pictures from strangers, places for the recovery file | `./gradlew :core:desktopTest --tests '*SafetyTest'` and `./gradlew :desktopApp:test --tests '*PlacesTest'` | |
| Same records as Zapstore's own tool | the same, with `ZSP=/path/to/zsp` | [zsp 2.2.0](https://github.com/zapstore/zsp) |
| A person's way through the app, with pictures | `./gradlew :desktopApp:test` | The test store, and about 3 GB of free memory |

## The test store

```
tools/teststore/start.sh
```

This runs Zapstore's own server on this computer. It starts with empty data every time. **Restart it before every test run**: an app from the last run belongs to the last run's profile, so slot rightly reports it as taken.

To try the desktop app against it, without touching your own data:

```
SLOT_HOME=/tmp/slot-trial SLOT_TEST_RELAY=ws://localhost:3334 SLOT_TEST_FILES=http://localhost:3335 ./gradlew :desktopApp:run
```

In this mode slot reaches no public server at all. `http://127.0.0.1:3337/allow?id=<public key in hex>` lets a profile in.

## Rules

- Never test with a real profile, a real app key or the real store.
- Test keys are made during the test and thrown away.
