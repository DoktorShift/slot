# How slot asks for a signature

Most people let slot make a profile. Its key stays in the device's protected storage, and slot signs when they press publish. This page is about everybody else: people whose key lives in a signer app or a browser extension.

## Four ways, one behaviour

| Where the key is | How slot asks | Code |
| --- | --- | --- |
| On this device | Directly | `Signers` |
| In a signer app on a phone (NIP-46) | Encrypted messages through relays | `net/RemoteLink` |
| In a signer app on the same Android phone (NIP-55) | Android opens the app | `androidApp/PhoneSigner` |
| In a browser extension (NIP-07) | In the web version directly, on a computer through a local page | `web/ExtensionSigner`, `desktop/BrowserSigner` |

All of them go through `ProfileSigner.signAll`. It checks every answer before anything leaves slot: right profile, unchanged content, valid signature.

## What people can rely on

- **One round.** Permission to upload and all records are asked for together, before the upload. After that, nobody has to stay.
- **Never twice.** All records are fixed first, with their final ids, and stored in the job. Each signature is stored the moment it arrives. After a crash, a declined request or a lost connection, slot asks only for what is missing (`Publisher.approve`).
- **Late is fine.** slot waits ten minutes. An approval that comes later still counts while slot is open, and the publication carries on by itself.
- **Always a way on.** While slot waits, people can ask again, connect again or cancel. None of these throws an approval away.

Prepared records are dated anew after 24 hours. The permission to upload lasts 30 days for a person's signer, because being let in by the store can take a while. It is valid for these exact files on this one server.

## Meeting a signer app

Signer app and slot meet at relays, and not every relay is suited to that. Some refuse these messages, some are down, and some count messages per internet address. `relay.damus.io` allows about eight a minute and then bans the address for an hour. A phone and a computer in the same home share an address, so they reach that limit together. The signer app then shows the relay's message, which reads as if the person had broken a rule.

So slot

- sends one throwaway message to each candidate before it shows a code, and uses two that delivered it (`Relays.delivering`),
- never uses a relay that counts per household,
- repeats an unanswered request twice at most, as the very same message, which signer apps recognise,
- stops at once when a relay says "banned", and says that the signer app can't be reached instead of blaming the person,
- keeps the places that worked when a signer app proposes others (`switch_relays`), and says goodbye when a profile is removed or connected anew (`logout`).

## Browser extensions on a computer

Extensions only talk to web pages. `BrowserSigner` serves one page on `127.0.0.1`, opens it in the browser and hands it one question at a time.

- The server listens only on this computer and only while slot runs.
- It answers only to its own address, so a foreign website can't reach it under another name.
- The page needs a secret that is made at every start and travels behind the `#`, which browsers never send.
- The page may load slot's own script and what the extension brings along, and may connect to nothing but slot.

## Tests

`SignerTest` runs slot against a simulated phone and relays that ban, vanish and deliver twice, including a whole publication to the local store that is interrupted half way. `BrowserTest` speaks to the local page as a browser does, and as a stranger would.

Not tested with a real signer app, a real extension or an Android phone.
