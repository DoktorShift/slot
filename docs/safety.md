# Safety

Most people who use slot have never held a key before. These are the decisions that keep them from losing one, and from being tricked.

## The recovery file

One encrypted file holds every key slot made: app seals and profiles. The format is in `publish/Recovery.kt`.

| Risk | What slot does |
| --- | --- |
| The password is weak or forgotten | slot suggests one of about 98 bits and asks for its last four characters, so it has been written down. The chest closes when they are right. A password of one's own must be long and not a common one. Dashes, spaces and capitals don't matter when it's typed later |
| The file is broken | It is opened once before it is handed out (`Slot.recoveryFile`) |
| It gets tidied up, or is lost with the device | slot looks at where it went (`Host.keep`, `Places`) and asks for a copy in the cloud or on a stick. On a computer the save dialog opens right there (`Places.near`). Without a copy, the sloth stays awake |
| It lands in public | A project folder is refused before anything is written |
| It is out of date | A new key is added to the file where it lies (`Slot.renewRecovery`). slot only replaces a file that opens with the known password, and keeps every key that was in it. When that isn't possible, it asks |
| It doesn't work when it's needed | "Try your recovery file" opens it as on a new device and names what is missing. slot suggests it after a month, then every six months |
| Too many warnings | Only a key that nobody could bring back makes the file outdated. A profile in a signer app doesn't, because it only needs to be connected again |

A new app can't be published before its key is in a recovery file. The copy elsewhere can be put off, and slot reminds once a week.

On the web, slot can't see where a file goes and can't renew it, so it asks. On Android it can do both where the chosen folder allows it.

Taking a single key out is possible, one step further away, with a word about who may never have it.

## Links from strangers

`Destination` reads a link the way a browser does and says which part of the address somebody owns.

- **With a pointer:** a paper tag hangs from the link and shows the site and the whole address. An address that is written out opens on a click.
- **With a finger:** there is no way to look first, so a sheet shows the same and asks.
- **Words that hide the address** always ask, on every device.
- **A doubt** makes it a warning that sets what the words say above the place they lead to. "Don't open" is the big button: words that name another site, a site that poses as Zapstore, unusual letters, a bare number, a download.
- Zapstore's own pages open at once.

slot doesn't fetch a page's title or picture for the card. That would tell the stranger's server who is looking, and a page can claim to be anything.

Only `https` is opened. What stands before an `@` in an address is dropped.

## Pictures from strangers

Zapstore limits files that are uploaded to Zapstore. A commenter's picture can lie on any server, so slot has limits of its own:

- It stops reading after 6 MB, whatever the server announces, and gives up after 20 seconds (`net/Fetch`).
- It reads a picture's size before unfolding it. More than 16 megapixels are refused, because a file of 100 KB can fill gigabytes.
- At most three are fetched at a time, and faces are kept small in memory.

The server that holds the picture sees the address of the device, as in every app that shows such pictures.

## How it looks

Keys are hard to picture, so slot shows them as things (`ui/Keepsakes`):

- **The violet chest** is the recovery file, the **brass key** its password. The lid closes when a password is written down, and opens when a file is tried out.
- **On the rope** hangs what belongs together: file, second copy, trial. What is missing is pale.
- **The sloth** keeps watch over the chest and sleeps once everything is safe. It also looks over the edge of a warning. It appears nowhere else on these pages.

The pictures come from `tools/blender/safety_scenes.py` and are packed by `tools/blender/pack_safety_media.py`. With less motion set in the system, nothing swings or opens; the pictures just change.
