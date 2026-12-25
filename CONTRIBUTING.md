# Join in

slot gets better when people who use it say what's missing, and when people who change it share what they made.

## Something doesn't work, or you have an idea

[Open an issue](../../issues) and tell us in your own words, in English or German. Helpful to know: Mac or phone, the version (in slot under *Settings*), what you did and what happened.

**Never post your recovery file, its password or a key file.** Nobody here will ever ask you for them.

## You improved a text

You don't need to build anything for that. All texts are in `tools/strings.py`, one per line, English and German next to each other. The message for the AI is in `ui/src/commonMain/composeResources/files/pack-en.md` and `pack-de.md`. Edit the file here on GitHub and send the change.

If you tried the AI message with your own project, tell us how it went. Which kind of project, which AI, and where it got stuck.

## You changed the code

1. Read [DEVELOPERS.md](DEVELOPERS.md). It explains the parts and how to run slot.
2. For anything big, open an issue first, so that nobody works for nothing.
3. Run the tests ([testing](docs/testing.md)). They use a store on your own computer and never touch the real Zapstore.
4. Send a pull request that says what gets better for the people who use slot.

What we look for:

- **Plain words.** Somebody who has never heard of a keystore must be able to use it.
- **Nothing gets lost and nothing leaks.** Keys and passwords never appear in logs, messages or test data.
- **Nothing happens behind anyone's back.** slot never publishes, signs or uploads without a clear yes.
- **Zapstore's rules come first.** [How slot follows them](docs/zapstore.md).

## The licence

slot is under the [Mozilla Public License 2.0 with the Commons Clause](LICENSE). What you contribute comes under the same licence, and you keep your copyright.

If you pass on a changed slot, the licence asks you to publish your changes to slot's files. Please also send them here. Then everybody gets them.
