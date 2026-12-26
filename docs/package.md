# The package

Many people have a project and an AI, but no app file. slot gives them one message to copy. The AI answers with one ZIP that holds the app and everything its page in the store needs.

## What's inside

```
app.apk
zapstore.yaml
icon.png
images/01.png, 02.png, …
notes.md
```

`zapstore.yaml` is Zapstore's own format, the one its tool [zsp](https://github.com/zapstore/zsp) reads. slot invents nothing here, so the same folder also works without slot.

| Field | Where it goes |
| --- | --- |
| `name`, `summary`, `description` | The page. 50, 120 and 8,000 characters at most |
| `tags` | Keywords, up to 10 |
| `website`, `repository`, `license` | Links and details. Only `https` addresses, and no example ones |
| `icon`, `images` | Only files inside the package, up to 8 pictures in the order given. slot never loads pictures from an address |
| `release_notes` | What's new. From a list of all changes, slot takes the newest part |
| `release_source` | Which file is the app, if there are several |
| `supported_nips` | Which Nostr standards the app speaks. slot asks nobody about it, attaches it to the file and keeps it for the next versions |

Other fields are ignored.

## What slot forgives

- The files are in a folder, or the ZIP is inside another ZIP, as build services do it.
- `zapstore.yaml` is missing: the only app in the ZIP is taken, with `icon.png` and `images/` next to it.
- A colon in a sentence, a missing quotation mark, a list without indentation (`Page.read`).
- Blanks that nobody filled in are left empty instead of being published.
- A picture that can't be read is left out.

## Who has the last word

The person. A second package replaces what the first one said, but no text that was changed by hand. Once an app is in the store, a package only fills gaps and brings the notes for the new version (`Slot.accept`).

## The message

It is a text file per language: [pack-en.md](../ui/src/commonMain/composeResources/files/pack-en.md) and [pack-de.md](../ui/src/commonMain/composeResources/files/pack-de.md). Lines can start with a mark, and `packMessage` keeps those that apply:

| Mark | Kept when |
| --- | --- |
| `[new]` | slot doesn't know the app yet |
| `[update]` | It makes the next version of an app in slot. Name, ID and last version are filled in |
| `[ours]` | slot holds the app's key, or will make it |
| `[theirs]` | The key is somewhere else |
| `[key]` | A key could turn up that has to be handled with care |

**Why the debug key?** An AI that creates a signing key writes its password into a chat or a repository, and the person loses both sooner or later. So the AI signs with the key every Android tool has, slot recognises it (`hasTestSeal`) and puts the app's own key on. That key is made on the person's device and is part of the recovery file. Only when people already use the app does its old key have to stay.

When you change the message, try it on a real project with an AI that knows nothing about slot. This shows what slot makes of its ZIP:

```sh
SLOT_KIT=/path/to/package.zip ./gradlew :core:desktopTest --tests '*KitTest' -i | grep KIT
```
