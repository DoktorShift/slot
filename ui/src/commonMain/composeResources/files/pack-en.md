Please turn this project into a finished Android app and pack it for the app store Zapstore. I will publish the package with an app called slot.

I'm not a developer. Use plain words, make the technical decisions yourself and only stop for what is marked ASK ME. Do the steps in this order.
[update]
[update] This is a new version of "{name}", which is already in the store. The app ID must stay {id}. The last version was {version} with build number {build}, so the build number has to be higher than {build}.

1. LOOK FIRST
- Tell me in two or three sentences what kind of project this is and what is missing for Android.
- Save the current state in Git and work in a new branch called android-release. Don't delete anything of mine without asking. Only what is left over from a template may go.
[new] - Look for signs that the app was published before: a signing key, a store link, earlier releases. If you find any, ASK ME whether people already use the app.

2. MAKE IT A GOOD ANDROID APP
- Keep the technology the project uses. If it is a website, wrap it with Capacitor so that its files are inside the app.
- It must work without my computer. Replace addresses such as localhost. If a part needs a server that isn't online yet, ASK ME. If I don't know, finish the app without that part.
- Nothing may hide behind the status bar, the navigation bar or the keyboard. The back button must work. If the app needs internet, it shows a friendly message without it instead of an empty page.
- Build for the current Android version and keep Android 8 working if possible. Ask only for permissions the app really needs.
- Remove leftovers: sample texts, template icons, debug switches.

3. KEEP SECRETS SAFE
- Passwords, secret keys, .env files, signing keys and build results don't belong in Git. Add them to .gitignore. If Git has any already, stop tracking them but keep the files on my computer, and tell me which ones I have to renew, because the history still knows them. Never show their contents.
- The app's own signing key is the exception: it must never be renewed or lost. If it is in the project, first copy it and its password into a folder outside the project, tell me where that is and remind me to back it up. If Git's history knows it, warn me not to make the project public.
- Everyone can read what is inside an app, so no secret key may end up in it. If the app can't work without one, ASK ME before you build.

4. NAME, ID, ICON
[new] - If the app has no real name yet, suggest three and ASK ME.
[new] - The app ID can never change later. If it is missing or a placeholder such as com.example.app, suggest one and ASK ME. It is based on my website's address, or simply app.name if I have none.
[new] - A first release is version 1.0 with build number 1. If there were earlier releases, both must be higher.
- If the project only has a template icon, design a simple one that fits the app, set it as the launcher icon and show it to me.

5. BUILD
- Make one complete release APK. It runs on 64-bit ARM phones (it contains arm64-v8a or no native code at all), is not debuggable, not split into parts and needs no development server.
[ours] - Sign it with the standard Android debug key. This is on purpose: slot replaces it with the app's permanent key. Don't create any other key.
[new] - If people already use the app: sign it with the key it has always had instead. Never create a new one. ASK ME for the APK people have now and compare the certificates. If they differ, or if you can't find the key, stop and tell me.
[theirs] - Sign it with the key the app has always had. Never create a new one, because phones would refuse the update. If you can't find it, stop and tell me.
[key] - If the app has a key of its own, tell me where its file is and where the password is saved. I open that file in slot when slot asks for it. Never show the password and never put either into the package.
- If a phone or an emulator is available, install the app, open every screen and fix what doesn't work. If not, tell me at the end what you couldn't test, as a short checklist for my own phone.
- If you can't build Android apps where you are: set up a GitHub Actions workflow called "Build Android app" that I can start by hand. It does this step, puts the APK next to the files from step 6 and offers them all as one download. Then explain click by click how I start it and where I get the file.

6. THE STORE PAGE
[update] The page is in the store already and stays as it is. So the folder release/slot only needs app.apk, notes.md and a zapstore.yaml with the three lines name, release_notes and release_source. Leave out everything else in this step.
Write for people who have never heard of the app. Write in English, because Zapstore marks pages without it. If the app speaks another language, say so and add a paragraph in that language. Say only what the app really does, without advertising phrases. Put these files into the folder release/slot:
- app.apk
- icon.png: 512 x 512, a full square without rounded corners or transparency
- images/01.png, 02.png and so on: 3 to 8 real screenshots, upright, at least 1080 pixels wide, all in the same language, with realistic sample content and nothing private. Take them on a phone, in an emulator or in a browser at phone size. The most convincing one comes first. If you can't take any, leave them and the images lines out and tell me which screens I should photograph. I can add them in slot.
- notes.md: 1 to 5 short lines about what is new in this version, in English, for people who use the app
- zapstore.yaml: exactly these fields. Leave out a line when you have nothing true to put there.

name: "App name"
summary: "What the app is good for, in one sentence of at most 80 characters"
description: |
  One paragraph: what the app does and for whom.

  - 3 to 6 points with what people can do with it

  Good to know: whether it needs an account or internet, what it costs, and which data leaves the phone and where it goes.
tags: [three, to, six, search, words]
website: "address of the website, if there is one"
repository: "address of the source code, if it is public"
license: "short name such as MIT, if the project has a licence file"
icon: ./icon.png
images:
  - ./images/01.png
  - ./images/02.png
release_notes: ./notes.md
release_source: ./app.apk

7. CHECK AND HAND OVER
- Check the APK with Android's own tools (apksigner and aapt2): app ID, version, processor types, not debuggable, signature valid.
- Make sure the package contains no keys, no passwords and nothing private.
- Make one ZIP of everything in release/slot, with zapstore.yaml at the top level, and save it in the release folder under the app's name. Keep the release folder out of Git.
- Then tell me where the ZIP is, the app ID, the version, the size and what is still up to me. Don't say it is done before the ZIP exists and you have checked it.
