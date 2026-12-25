<p align="center"><img src="docs/images/slot.png" width="120" alt=""></p>

<h1 align="center">slot</h1>

<p align="center"><b>You built an app. slot puts it where people can get it.</b></p>

Maybe you made your app with an AI tool, maybe you wrote it yourself. Either way you now have a file, and you want other people to use it. slot takes that file and puts it on [Zapstore](https://zapstore.dev), a free app store for Android phones.

You don't need any technical knowledge, and slot itself needs no account.

<p align="center"><img src="store/pictures/en/banner.jpg" width="820" alt="A sloth hangs on a rope and holds a phone. The phone shows an app that slot has put on Zapstore."></p>

## What you need

- **Your app as a file.** Its name ends in `.apk` or `.aab`. In your app tool, look for *Export*, *Build* or *Download app*.
- **A Mac with an Apple chip (M1 or newer) or an Android phone** (Android 8 or newer).

Windows and Linux will follow.

## Get slot

Open the [latest release](../../releases/latest) and download the file for your device.

### On a Mac

1. Download the file that ends in `.dmg` and open it.
2. Drag slot into your *Applications* folder.
3. Open slot. The first time, your Mac will say that it can't check who made it. Click **Done**.
4. Open **System Settings → Privacy & Security**, scroll down and click **Open Anyway** next to slot.

You only do this once. Your Mac asks because this early version isn't registered with Apple yet.

### On an Android phone

1. Download the file that ends in `.apk` and tap it.
2. If your phone asks, allow your browser to install apps.
3. Tap **Install**.

## Put your first app out there

1. **Add your file.** Drag it onto slot, or choose it. slot checks whether it will run on today's phones. If something is wrong, slot tells you what, and gives you a sentence you can paste into your app tool to fix it.
2. **Say who it's from.** You, your business or your project. People see this name next to your app.
3. **Save your recovery file.** More on this below. It matters.
4. **Describe your app.** One sentence and two or three pictures are enough.
5. **Publish.** slot does the rest and tells you when your app is live. You get a link and a code to share.

**The very first time, Zapstore wants to know who you are.** Somebody on its team lets new publishers in, once:

1. slot has written the request for you. You send it on GitHub, where you need a free account.
2. Zapstore reads it. Often that takes a few hours, sometimes a few days. slot keeps looking and shows you where things stand.
3. You're in. slot tells you and carries on with your app by itself.

From then on, updates and new apps go out right away. Do you already have a profile you use in other apps? Connect it. One with a history often gets in without asking.

**You can stop any time.** Everything you've filled in is saved, and you'll find it on slot's first page.

## Keep your recovery file safe

When you publish, slot gives you one file and asks you for a password.

> **This file is the only way back to your apps if you lose your computer or phone.** Nobody else has a copy, and nobody can reset the password. Not even us.

Put a copy somewhere else, such as a USB stick or your cloud folder, and write the password down.

## Give your versions a name

People see a name next to every version of your app. You choose how you want to do it, and slot continues from there:

| Your way | How it goes on |
| --- | --- |
| Just count | 1, 2, 3 |
| The month | 2026.12, then 2027.1 |
| Numbers with a meaning | 1.0, then 1.0.1 for a small fix, 1.1 for something new, 2.0 for a big change |
| The Bitcoin block | 981549, the newest block at that moment |
| A name of its own | Spring, Harbour, First light |

You can add a city to any number: 1.0 Amsterdam, then 1.1 Bergen, and so on from A to Z. slot always knows the next one. A word of your own works just as well.

You can't do anything wrong here. The name is only for people. Phones notice an update by themselves.

## Afterwards

- **New version?** Give slot the new file and write what changed. People get the update on their phones.
- **Which version is live?** All your versions hang on one line, with the live one in colour. Tap one to see what it brought.
- **Already on Zapstore?** Connect the profile you published with, and slot finds your apps by itself.
- **Want to change the text or pictures?** Do it any time, without a new file.
- **Comments?** Read and answer them in slot.
- **Changed your mind?** You can take your app off the store again.
- **Somebody wants to thank you?** People can send you a little Bitcoin from your app's page. slot shows you how to get your own address for it, step by step.

## Questions

**What does it cost?**
slot costs nothing and takes no share of anything. Zapstore's terms mention a one-time fee for some new publishers. If there is one, slot shows it before you decide.

**Will my app be in the Google Play Store too?**
No. slot publishes to Zapstore. Your app can be in both.

**What do people need to install my app?**
An Android phone with Android 10 or newer and the free Zapstore app.

**Where is my data?**
On your device. slot has no server. Your app, its description and the name you chose become public when you publish. Nothing else does. If you name your versions after the Bitcoin block, slot asks mempool.space for its number.

**My profile is in a signer app or a browser extension. Does that work?**
Yes. Choose *Connect a profile*. Your key stays where it is, and slot asks there for everything at once when you publish.

**Can somebody else publish an update to my app?**
No. Your app carries a seal that only you have. slot makes it for you and keeps it on your device.

## This is version 0.3.0

It is still an early version, and you should know what that means:

- It was tested against a copy of Zapstore's server and against simulated signer apps, not yet with a real publication.
- The Android version hasn't been tried on a phone by us yet. If you like to be first, it's for you.
- Try it with an app you can afford to experiment with first.

Something doesn't work? [Tell us here](../../issues), in your own words.

---

Want to look inside or build it yourself? Read [DEVELOPERS.md](DEVELOPERS.md).
