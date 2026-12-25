# How slot follows Zapstore

Checked on 25 December 2026 against Zapstore's [publishing guide](https://zapstore.dev/help/publish), the source of its server (`zapstore/relay`, 9229935), its publishing tool (`zapstore/zsp` 2.2.0, d9193cc) and its Android app (2.0.6). Where the documents and the server differ, slot follows the server.

## What the store requires

| Zapstore says | What slot does | Where |
| --- | --- | --- |
| One complete arm64-v8a APK per release | Refuses other files before anything else is asked, and explains how to get the right one. Turns an .aab into an APK on a computer | `apk/AppFile`, `jvm/ApkSealer` |
| At most 500 MB per app, 500 KB per picture, 64 KB per record | Checks the app size at once, shrinks pictures by itself, limits texts | `AppFile`, `ui/Pictures`, `Events` |
| A version code higher than the last | Raises it when it holds the app's key. Otherwise gives the exact request for the app tool | `Slot.accept`, `Intake.needsBuild` |
| A claim signed with the app's key that names the publisher | Creates it during the first publication. For an app that is already listed, it goes out before the upload, because the store asks for it first | `Publisher.claimFirst` |
| Claims last two years, renewal from 30 days before | Renews by itself for profiles on the device. Asks for one confirmation when a signer app holds the profile | `Publisher.renewProof` |
| Channel `main` | Always `main`. slot offers no other, because the store lists no other | `Events.release` |
| A changed certificate needs a signing lineage | Reads the lineage, accepts the file only with it, and names every older certificate in the record | `apk/Signature`, `Events.asset` |
| At most 3 new apps a day per profile, 10 releases an hour per address | Waits as long as the store says and carries on by itself | `Publisher.refusal`, `Trouble.TooMany` |
| Unfinished publications are dropped after a few hours | Sends files again when they may be gone. Signed records are kept and sent again unchanged, never signed twice | `Publisher.sendFilesAgain` |
| A late refusal is only reported when a record is sent again | Asks again every 3 minutes until the store has decided | `Publisher.check` |

## Getting in

The store decides by itself, from its publisher list and a web of trust score. Nobody reviews by hand. A profile with a history usually passes and a new one usually doesn't.

- slot recommends an existing profile before a new one is made, and again when the store refuses.
- A permission to upload is asked for once and kept, so looking whether the door is open costs people nothing.
- For a new profile it writes a complete request and carries on by itself after admission.
- Zapstore's terms mention a one-time fee. If the server announces one, slot shows the amount and Zapstore's own page. slot takes no part in the payment.
- Blocked files and profiles lead to Zapstore's public list with the reason.

## The page people see

| On the app page | How slot fills it |
| --- | --- |
| Name, icon | From the file, can be changed |
| Summary, description | Own fields. The preview shows headings, lists and bold text as the store does |
| "No English" note | slot recommends English where the description is written |
| Screenshots | Up to 8, in the chosen order |
| Licence | Short SPDX name, 48 characters |
| "Android 10 or newer" | slot shows the higher of the app's own minimum and the store's |
| Claimed by | The profile the app belongs to. It is shown beside every publish button |
| Thanks (zaps) | Go to the Lightning address on that profile, never to a field in the listing |
| Comments | Shown on the app's page in slot, with answers |

## Versions

- Phones compare the build number. slot raises it when a file repeats an old one, so people never have to know it exists.
- The visible version is free text for the store. When a tool always writes the same one, slot counts on (1.0 becomes 1.0.1) and offers the next number for a small fix, something new or a big change (`Versions`).
- The app's page in slot says which version is live, which one comes next and which ones came before.

## Looking after an app

- **Already published by this profile:** slot finds these apps when a profile is connected, at every start and every 30 minutes, whichever tool published them. When Zapstore doesn't answer, it says so and looks again after two minutes (`Slot.adoptApps`). For the next version it asks for the app's key file.

- **Already listed from a public source:** slot says so and takes the page over with the first own release.
- **Changed elsewhere:** releases and texts are compared when the app is opened and every 30 minutes. Local edits are never replaced.
- **No longer listed:** slot says so and links to the public reasons. It never publishes again by itself.
- **Taken down:** one deletion removes every record of the app, including those from the store's indexer, and stops the indexing.

## Left out on purpose

| What | Why |
| --- | --- |
| `min_allowed_version` | Forces people off an older version. One wrong number locks out everybody |
| `supported_nip` | Only matters for Nostr apps, and the question would confuse everybody else |
| Delegates for build servers | They hold a lasting right to publish. slot asks for one approval at a time |
| `zapstore.yaml` and automatic release sources | They need a public code repository. Zapstore's own `zsp` does this well |
| Download counts | Zapstore doesn't offer them to developers yet |

## Not tested against the real store

slot was only tested against the store's server software on the same computer. The first real publication, admission of a real profile and the fee display still need a trial by a person with their own app.
