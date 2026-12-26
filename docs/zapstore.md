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

The store's server lets a publisher in when one of these is true (`relay/pkg/policy/gate.go`): they have already published an app there, they are on Zapstore's publisher list, their web of trust score is high enough, or they can prove that they own an app that is already listed. A profile with a history usually passes and a new one usually doesn't.

A person on Zapstore's team adds new publishers to the list, on request. In the seven requests on GitHub between May and November 2026 that asked for this, the answer came after 6 minutes to a little over 3 days. The team also asked why a profile was empty. That is why slot does the following:

- **Before:** it recommends an existing profile before a new one is made. Whoever publishes with a new one reads before pressing the button that the first app may take a few days.
- **Asking:** it writes the complete request, with the app, its ID, the profile and its key. When the person opens it, slot makes the name and picture of a new profile public, so that the team sees who is asking (`Publisher.introduce`).
- **Waiting:** the page shows three steps: request sent, Zapstore lets you in, app goes live. It says when slot last looked, and leads to the request instead of starting a second one. After four days without an answer it suggests a look at the request, because Zapstore may have asked something.
- **Looking:** slot asks every 5 minutes while it is open, and on Android every 15 minutes or so when it is closed. The permission to upload is asked for once and kept, so this costs people nothing.
- **In:** slot says so with a notification and on the page, and carries on by itself. Everything else of that profile that was waiting goes on as well. From then on the door stays open, because the profile has published.

Zapstore's terms mention a one-time fee, and the team has announced one for unknown profiles. If the server states it, slot shows the amount and Zapstore's own page. slot takes no part in the payment. Blocked files and profiles lead to Zapstore's public list with the reason.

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
| Pictures | In a row at the top of the app's page, large on a tap (`ui/Gallery`) |
| Comments | Zapstore's order: newest first, answers below in the order they were written, the version a comment is about, people by name with a link to their page (`net/Talk`, `ui/Talk`) |
| Answers and own comments | Written with the same tags as Zapstore's app, so they appear there in the same place (`Events.reply`, `Events.comment`) |
| Links in comments | Shown with the place they really lead to before anything opens (`net/Destination`, `ui/Links`), see [safety](safety.md) |
| Thank-yous | Added up from receipts of the developer's own wallet service. Those with words stand between the comments |

A package from an AI or a build job can bring all of this along in Zapstore's own `zapstore.yaml`. See [package](package.md).

## Versions

- Phones compare the build number. slot raises it when a file repeats an old one, so people never have to know it exists.
- The visible version is free text for the store. Its app compares only the build number, so any name works, with or without numbers.
- slot offers five ways and shows by example how each goes on (`Versions`, `Naming`): counting (1, 2, 3), the month (2026.12, 2027.1), numbers with a meaning (1.0, 1.0.1, 1.1, 2.0), the newest Bitcoin block (981549) and a name of its own (Spring). The first version can be named too.
- Words can follow any number, as in 1.3 Lima. After a city from slot's list, the next one from A to Z is suggested. A fix keeps its city. For other words slot asks.
- The Bitcoin block comes from mempool.space, or blockstream.info if that doesn't answer (`Catalog.block`). Both are asked only when somebody has chosen this way. Without an answer the tool's own number stands.
- slot recognises the way the last version was named and continues it. It asks how big the change is for numbers with a meaning, and what the version is called for names. When a tool always writes the same number, slot counts on.
- The name is part of the public record only. Inside the app file, the version its tool wrote stays as it is.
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
| Asking for `supported_nip` | Only matters for Nostr apps, and the question would confuse everybody else. slot takes it from a package's `zapstore.yaml` and keeps it (`Page.nips`, `Events.asset`) |
| Delegates for build servers | They hold a lasting right to publish. slot asks for one approval at a time |
| Automatic release sources | They need a public code repository. Zapstore's own `zsp` does this well |
| Download counts | Zapstore doesn't offer them to developers yet |

## Not tested against the real store

slot was only tested against the store's server software on the same computer. The first real publication, admission of a real profile and the fee display still need a trial by a person with their own app.
