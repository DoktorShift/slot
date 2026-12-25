T = r'''
continue_|Continue|Weiter
cancel|Cancel|Abbrechen
back|Back|Zurück
close|Close|Schließen
done|Done|Fertig
save|Save|Sichern
copy|Copy|Kopieren
copied|Copied|Kopiert
remove|Remove|Entfernen
retry|Try again|Erneut versuchen
not_now|Not now|Jetzt nicht
details|Technical details|Technische Details
settings|Settings|Einstellungen
profiles|Profiles|Profile
your_apps|Your apps|Deine Apps
add_app|Add an app|App hinzufügen
choose_file|Choose a file|Datei wählen
arrive_title|Put your app out there|Bring deine App nach draußen
arrive_body|Choose the file your app tool gave you. It ends in .apk or .aab. It stays on this device until you publish.|Wähle die Datei aus deinem App-Baukasten. Sie endet auf .apk oder .aab und bleibt auf diesem Gerät, bis du sie veröffentlichst.
arrive_drop|or drop it anywhere in this window|oder zieh sie irgendwo in dieses Fenster
arrive_known|Been here before?|Schon mal hier gewesen?
open_recovery|Open a recovery file|Sicherungsdatei öffnen
connect_profile|Connect a profile|Profil verbinden
drop_here|Let go to add this file|Loslassen, um die Datei hinzuzufügen
status_live|Live|Live
status_draft|Not published yet|Noch nicht veröffentlicht
status_update|Update ready|Update bereit
status_working|Publishing|Wird veröffentlicht
status_waiting|Waiting for Zapstore|Wartet auf Zapstore
status_attention|Needs you|Braucht dich
status_removed|Taken down|Offline genommen
recovery_nudge_title|Your recovery file is out of date|Deine Sicherungsdatei ist nicht aktuell
recovery_nudge_body|Something new needs saving. Without it, a lost device means a lost app.|Es gibt Neues zu sichern. Ohne aktuelle Datei wäre bei Geräteverlust auch die App verloren.
reading|Looking at your file|Deine Datei wird angesehen
version_label|Version %1$s|Version %1$s
works_on|Works on phones with Android %1$s or newer|Läuft auf Handys ab Android %1$s
fact_new|New on Zapstore|Neu bei Zapstore
fact_listed|Already on Zapstore|Schon bei Zapstore
fact_offline|Zapstore couldn’t be reached. slot checks again when you publish.|Zapstore war nicht erreichbar. slot prüft beim Veröffentlichen noch einmal.
fact_no_permissions|Asks for no sensitive permissions|Verlangt keine heiklen Berechtigungen
fact_permissions|People will be asked for: %1$s|Nutzer werden gefragt nach: %1$s
fact_debug|This is a test build. It works, but a release build is smaller and faster.|Das ist eine Testversion. Sie läuft, aber eine Release-Version ist kleiner und schneller.
perm_camera|camera|Kamera
perm_microphone|microphone|Mikrofon
perm_location|location|Standort
perm_contacts|contacts|Kontakte
perm_calendar|calendar|Kalender
perm_sms|text messages|SMS
perm_phone|phone calls|Telefon
perm_photos|photos and files|Fotos und Dateien
perm_bluetooth|nearby devices|Geräte in der Nähe
perm_notifications|notifications|Mitteilungen
perm_health|health sensors|Gesundheitssensoren
seal_create_title|Make this app yours|Mach diese App zu deiner
seal_create_body|slot gives your app its own seal. Phones only accept updates that carry it, so nobody else can ever replace your app.|slot gibt deiner App ein eigenes Siegel. Handys nehmen nur Updates mit diesem Siegel an. So kann niemand deine App ersetzen.
seal_create_action|Make it mine|Zu meiner machen
seal_ask_title|Has anyone installed this app yet?|Hat schon jemand diese App installiert?
seal_ask_body|Your app tool put its own seal on this file. slot can replace it with yours, as long as nobody depends on the old one.|Dein App-Baukasten hat die Datei mit seinem eigenen Siegel versehen. slot kann es durch deines ersetzen, solange niemand vom alten abhängt.
seal_ask_no|No, or only me while testing|Nein, oder nur ich zum Testen
seal_ask_no_note|You’ll reinstall it once on your own phone.|Auf deinem eigenen Handy installierst du sie einmal neu.
seal_ask_yes|Yes, people already use it|Ja, sie ist schon im Einsatz
seal_ask_yes_note|Then the seal has to stay, and slot needs its key file.|Dann muss das Siegel bleiben, und slot braucht die Schlüsseldatei.
seal_keep_title|Everything fits|Alles passt
seal_keep_body|The file already carries the right seal.|Die Datei trägt schon das richtige Siegel.
seal_reapply_body|slot puts your seal on this version, so phones accept it as an update.|slot versieht diese Version mit deinem Siegel, damit Handys sie als Update annehmen.
seal_needed_title|This app’s seal isn’t here|Das Siegel dieser App fehlt hier
seal_needed_body|People already have this app, and their phones only accept updates with its original seal. Open the recovery file or the key file it was first published with.|Diese App ist schon im Umlauf, und Handys nehmen nur Updates mit dem ursprünglichen Siegel an. Öffne die Sicherungsdatei oder die Schlüsseldatei der ersten Veröffentlichung.
seal_web_title|This step needs the slot app|Dieser Schritt braucht die slot-App
seal_web_body|A browser isn’t a safe place for the key that protects your app. Open this file in slot for Mac, Windows, Linux or Android. Your profile and apps come along with the recovery file.|Ein Browser ist kein sicherer Ort für den Schlüssel, der deine App schützt. Öffne diese Datei in slot für Mac, Windows, Linux oder Android. Profil und Apps kommen mit der Sicherungsdatei mit.
seal_android_aab_title|This file needs a computer once|Diese Datei braucht einmal einen Computer
seal_android_aab_body|Files ending in .aab are converted by slot for Mac, Windows or Linux. If your app tool can export an .apk, that works right here.|Dateien mit der Endung .aab wandelt slot für Mac, Windows oder Linux um. Falls dein App-Baukasten eine .apk exportieren kann, geht es direkt hier.
taken_title|Another app already uses this ID|Eine andere App nutzt diese ID schon
taken_body|Every app has a unique ID. This one, %1$s, belongs to another app on Zapstore. Ask your app tool to change it, then export again.|Jede App hat eine eindeutige ID. Diese hier, %1$s, gehört zu einer anderen App bei Zapstore. Lass sie in deinem App-Baukasten ändern und exportiere neu.
taken_prompt|Change my app’s Android application ID (package name) from %1$s to something unique to me, for example com.myname.myapp. Update every place that uses it, then build a new release APK.|Ändere die Android Application ID (den Paketnamen) meiner App von %1$s zu etwas Eigenem, zum Beispiel com.meinname.meineapp. Passe alle Stellen an, die sie verwenden, und baue dann eine neue Release-APK.
copy_prompt|Copy the request for your app tool|Auftrag für den App-Baukasten kopieren
open_key|Open key file|Schlüsseldatei öffnen
key_title|Open your key file|Schlüsseldatei öffnen
key_body|It usually ends in .jks, .keystore or .p12. The password was set when the file was made.|Sie endet meist auf .jks, .keystore oder .p12. Das Passwort wurde beim Erstellen festgelegt.
key_password|Password|Passwort
key_alias|This file holds several keys. Which one?|Diese Datei enthält mehrere Schlüssel. Welcher ist es?
hints_title|Check these after sealing|Nach dem Siegeln prüfen
hint_google_sign_in|Sign in with Google stops working until the new seal is added in your Google project.|Die Anmeldung mit Google geht erst wieder, wenn das neue Siegel in deinem Google-Projekt eingetragen ist.
hint_maps|Google Maps may need the new seal in your Google project.|Google Maps braucht eventuell das neue Siegel in deinem Google-Projekt.
hint_facebook|Facebook login needs the new seal in your Facebook app.|Die Facebook-Anmeldung braucht das neue Siegel in deiner Facebook-App.
hint_links|Links that open your app need the new seal on your website.|Links, die deine App öffnen, brauchen das neue Siegel auf deiner Website.
hint_license|This app checks for a Google Play licence and may refuse to start.|Diese App prüft eine Google-Play-Lizenz und startet eventuell nicht.
hint_purchases|Purchases through Google Play don’t work outside Google Play.|Käufe über Google Play funktionieren außerhalb von Google Play nicht.
copy_seal|Copy the new seal’s fingerprint|Fingerabdruck des neuen Siegels kopieren
sealing|Sealing your app|Deine App wird versiegelt
problem_not_app|That isn’t an Android app|Das ist keine Android-App
problem_not_app_body|slot needs a file that ends in .apk or .aab. Look for “Export”, “Build” or “Download app” in your app tool.|slot braucht eine Datei mit der Endung .apk oder .aab. Such in deinem App-Baukasten nach „Export“, „Build“ oder „App herunterladen“.
problem_damaged|This file is incomplete|Diese Datei ist unvollständig
problem_damaged_body|The download may have stopped early. Download it again and add the new file.|Vielleicht wurde der Download unterbrochen. Lade sie noch einmal herunter und füge die neue Datei hinzu.
problem_iphone|That’s an iPhone app|Das ist eine iPhone-App
problem_iphone_body|Zapstore is for Android. Export the Android version of your app instead.|Zapstore ist für Android. Exportiere stattdessen die Android-Version deiner App.
problem_source|That’s the source code|Das ist der Quellcode
problem_source_body|slot needs the finished app. Ask your app tool to build it first.|slot braucht die fertige App. Lass sie zuerst in deinem App-Baukasten bauen.
problem_source_prompt|Build a signed Android release APK of this app that runs on 64-bit ARM phones, and give me the .apk file to download.|Baue eine signierte Android-Release-APK dieser App für 64-Bit-ARM-Handys und gib mir die .apk-Datei zum Herunterladen.
problem_set|This holds an app in pieces|Hier steckt eine App in Einzelteilen
problem_set_body|Export one complete .apk or the .aab file instead.|Exportiere stattdessen eine vollständige .apk oder die .aab-Datei.
problem_split|This is only part of an app|Das ist nur ein Teil einer App
problem_split_body|It needs other files to run. Export a “universal” .apk or the .aab file instead.|Zum Laufen braucht sie weitere Dateien. Exportiere eine „universelle“ .apk oder die .aab-Datei.
problem_arm|This app won’t run on today’s phones|Diese App läuft nicht auf heutigen Handys
problem_arm_body|It was built without support for 64-bit ARM, which nearly every phone uses.|Sie wurde ohne Unterstützung für 64-Bit-ARM gebaut, das fast jedes Handy nutzt.
problem_arm_prompt|Build a release APK that includes the arm64-v8a ABI.|Baue eine Release-APK, die die ABI arm64-v8a enthält.
problem_computer|This version only works next to your computer|Diese Version läuft nur neben deinem Computer
problem_computer_body|It’s a development build that loads its content from your computer. Build a release version instead.|Es ist ein Entwicklungs-Build, der seine Inhalte von deinem Computer lädt. Baue stattdessen eine Release-Version.
problem_computer_prompt|Build a standalone Android release APK with the JavaScript bundle included, not a development or debug build.|Baue eine eigenständige Android-Release-APK mit eingebettetem JavaScript-Bundle, keinen Entwicklungs- oder Debug-Build.
problem_large|This file is too large for Zapstore|Diese Datei ist zu groß für Zapstore
problem_large_body|The limit is 500 MB. Large videos and images inside the app are the usual reason.|Das Limit liegt bei 500 MB. Meist liegt es an großen Videos und Bildern in der App.
problem_package|This app has no ID|Diese App hat keine ID
problem_package_body|Something went wrong when it was built. Export it again.|Beim Bauen ist etwas schiefgelaufen. Exportiere sie noch einmal.
step_profile_title|Who is it from?|Von wem ist sie?
step_profile_body|People see this name next to your app. It can be you, your business or a project.|Diesen Namen sehen Leute neben deiner App. Das kannst du sein, deine Firma oder ein Projekt.
profile_name|Name|Name
add_picture|Add a picture|Bild hinzufügen
change_picture|Change picture|Bild ändern
profile_local_note|No email, no password. This profile lives on this device and belongs to you.|Keine E-Mail, kein Passwort. Dieses Profil liegt auf diesem Gerät und gehört dir.
profile_have|I already have a profile|Ich habe schon ein Profil
profile_new|New profile|Neues Profil
profile_pick_note|Once an app is published, it stays with its profile.|Nach der Veröffentlichung bleibt eine App bei ihrem Profil.
step_recovery_title|One file to keep safe|Eine Datei zum Aufbewahren
step_recovery_body|It’s the only way to update your apps if this device is ever lost. Keep a copy somewhere else, such as a USB stick or your cloud folder.|Nur damit kannst du deine Apps noch aktualisieren, falls dieses Gerät verloren geht. Bewahre eine Kopie woanders auf, etwa auf einem USB-Stick oder in deinem Cloud-Ordner.
recovery_password|Choose a password|Passwort wählen
recovery_password_hint|At least 10 characters. slot can’t reset it.|Mindestens 10 Zeichen. slot kann es nicht zurücksetzen.
recovery_repeat|Repeat the password|Passwort wiederholen
recovery_mismatch|The passwords don’t match yet|Die Passwörter stimmen noch nicht überein
recovery_suggest|Suggest one|Vorschlag machen
recovery_suggest_note|Write it down or save it in your password manager.|Schreib es auf oder speichere es in deinem Passwortmanager.
recovery_save|Save recovery file|Sicherungsdatei sichern
recovery_saved|Recovery file saved|Sicherungsdatei gesichert
recovery_why|Why can’t slot keep it for me?|Warum bewahrt slot sie nicht für mich auf?
recovery_why_body|slot has no accounts and no server that holds your keys. That’s why nobody can take your apps away, and why this file matters.|slot hat keine Konten und keinen Server mit deinen Schlüsseln. Deshalb kann dir niemand deine Apps wegnehmen, und deshalb ist diese Datei wichtig.
restore_title|Open your recovery file|Sicherungsdatei öffnen
restore_body|It ends in .slotrecovery. Your profiles, apps and seals come back, and nothing on this device is overwritten.|Sie endet auf .slotrecovery. Profile, Apps und Siegel kommen zurück, und auf diesem Gerät wird nichts überschrieben.
restore_action|Bring everything back|Alles zurückholen
restore_done|Welcome back. %1$d apps restored.|Willkommen zurück. %1$d Apps wiederhergestellt.
restore_not_file|That isn’t a slot recovery file.|Das ist keine slot-Sicherungsdatei.
restore_newer|This file was made by a newer slot. Update slot first.|Diese Datei stammt von einer neueren slot-Version. Aktualisiere zuerst slot.
wrong_password|That password doesn’t open the file.|Dieses Passwort öffnet die Datei nicht.
wrong_key_file|slot can’t read this key file.|slot kann diese Schlüsseldatei nicht lesen.
wrong_key_other|This key belongs to another app.|Dieser Schlüssel gehört zu einer anderen App.
step_describe_title|How should people see it?|Wie sollen andere sie sehen?
field_app_name|Name|Name
field_summary|In one sentence|In einem Satz
field_summary_hint|What does it do for people?|Was bringt sie den Leuten?
field_pictures|Pictures|Bilder
field_pictures_hint|Two or three screenshots from a phone work best.|Zwei oder drei Screenshots vom Handy wirken am besten.
field_more|More details|Mehr Details
field_description|Description|Beschreibung
field_website|Website|Website
field_source|Source code link|Link zum Quellcode
field_license|Licence|Lizenz
field_categories|Keywords, separated by commas|Stichwörter, durch Kommas getrennt
change_icon|Change icon|Symbol ändern
move_left|Move left|Nach links
move_right|Move right|Nach rechts
preview|Preview|Vorschau
publish_name|Publish %1$s|%1$s veröffentlichen
publish_version|Publish %1$s|%1$s veröffentlichen
publish_as|as %1$s|als %1$s
publish_changes|Publish changes|Änderungen veröffentlichen
update_title|%1$s %2$s is ready|%1$s %2$s ist bereit
update_notes|What’s new?|Was ist neu?
update_notes_hint|People see this next to the update.|Das sehen Leute neben dem Update.
update_raised|This is the number people see. The internal one hadn’t changed, so slot raised it for you.|Diese Nummer sehen die Leute. Die interne war unverändert, deshalb hat slot sie für dich erhöht.
discard|Discard this file|Diese Datei verwerfen
stop_sealed|Sealed|Versiegelt
stop_admitted|Let in|Drin
stop_sent|Sent|Gesendet
stop_checked|Checked|Geprüft
stop_live|Live|Live
progress_title|%1$s is on its way|%1$s ist unterwegs
progress_hold|%1$s is on hold|%1$s macht kurz Pause
progress_check|Zapstore is checking your app|Zapstore prüft deine App
progress_check_body|It reads your whole app first. That usually takes a few minutes.|Zuerst liest es deine ganze App. Das dauert meist ein paar Minuten.
progress_upload|Sending your app|Deine App wird gesendet
progress_approve|Approve it in your signer app|Bestätige in deiner Signier-App
progress_leave|You can close slot. It carries on when you open it again.|Du kannst slot schließen. Beim nächsten Öffnen geht es weiter.
wait_title|Zapstore doesn’t know this profile yet|Zapstore kennt dieses Profil noch nicht
wait_body|Profiles that others already trust get in by themselves. A new one needs a place on Zapstore’s publisher list, once. Ask for it with this request, and slot carries on by itself as soon as you’re in.|Profile, denen andere schon vertrauen, kommen von selbst hinein. Ein neues braucht einmal einen Platz auf Zapstores Herausgeberliste. Frag mit dieser Anfrage danach, und slot macht von selbst weiter, sobald du drin bist.
wait_asked_title|You’ve asked. slot keeps an eye on it|Du hast gefragt. slot behält es im Blick
wait_asked_body|While it’s open, slot looks again every few minutes and carries on by itself. Your app and everything you wrote are kept.|Solange slot geöffnet ist, sieht es alle paar Minuten nach und macht von selbst weiter. Deine App und alle Texte bleiben erhalten.
wait_request|Open the request|Anfrage öffnen
wait_request_note|It opens on GitHub with everything filled in. You need a free account there.|Sie öffnet sich fertig ausgefüllt auf GitHub. Dort brauchst du ein kostenloses Konto.
wait_copy|Copy the request|Anfrage kopieren
wait_sent|I’ve sent it|Ich habe sie abgeschickt
wait_check|Check now|Jetzt prüfen
wait_other|Use another profile|Anderes Profil verwenden
wait_other_note|One with a history and contacts often gets in right away.|Eins mit Vorgeschichte und Kontakten kommt oft sofort hinein.
trouble_offline|No connection|Keine Verbindung
trouble_offline_body|slot tries again as soon as it can.|slot versucht es so bald wie möglich wieder.
trouble_busy|Zapstore is busy|Zapstore ist gerade ausgelastet
trouble_busy_body|Nothing is lost. slot tries again shortly.|Nichts ist verloren. slot versucht es gleich noch einmal.
trouble_refused|Zapstore didn’t accept this|Zapstore hat das nicht angenommen
trouble_refused_body|This is what it answered:|Das war die Antwort:
trouble_version|A newer version is already out|Es gibt schon eine neuere Version
trouble_version_body|Add the file again, and slot raises its number above the published one.|Füge die Datei noch einmal hinzu, dann setzt slot ihre Nummer über die veröffentlichte.
trouble_seal|The seal doesn’t match|Das Siegel passt nicht
trouble_seal_body|This app is on Zapstore with a different seal, so phones would refuse this file.|Diese App ist bei Zapstore mit einem anderen Siegel. Handys würden diese Datei ablehnen.
trouble_owner|This app belongs to another profile|Diese App gehört zu einem anderen Profil
trouble_owner_body|Connect the profile it was published with.|Verbinde das Profil, mit dem sie veröffentlicht wurde.
trouble_proof|slot can’t prove this app is yours|slot kann nicht belegen, dass die App dir gehört
trouble_proof_body|Open the app’s key file or your recovery file, then try again.|Öffne die Schlüsseldatei der App oder deine Sicherungsdatei und versuche es noch einmal.
trouble_signer_silent|Your signer app didn’t answer|Deine Signier-App hat nicht geantwortet
trouble_signer_silent_body|Open it and check that it’s online. slot then asks only for what’s still missing.|Öffne sie und prüfe, ob sie online ist. slot fragt dann nur nach dem, was noch fehlt.
trouble_signer_declined|Your signer app said no|Deine Signier-App hat abgelehnt
trouble_signer_declined_body|Nothing was published. Try again and approve the request there.|Es wurde nichts veröffentlicht. Versuche es noch einmal und bestätige dort die Anfrage.
trouble_signer_wrong|The wrong profile answered|Das falsche Profil hat geantwortet
trouble_signer_wrong_body|slot stopped before anything went out. Switch to %1$s in your signer app, then try again.|slot hat angehalten, bevor etwas hinausging. Wechsle in deiner Signier-App zu %1$s und versuche es noch einmal.
trouble_file|The app file is gone|Die App-Datei fehlt
trouble_file_body|Add it once more to continue.|Füge sie noch einmal hinzu, um weiterzumachen.
trouble_unknown|Something unexpected happened|Etwas Unerwartetes ist passiert
trouble_unknown_body|Nothing is lost. Try again, or copy the details if it keeps happening.|Nichts ist verloren. Versuche es noch einmal oder kopiere die Details, falls es öfter passiert.
live_title|%1$s is out in the world|%1$s ist in der Welt
live_body|Anyone can install version %1$s from Zapstore now.|Version %1$s kann jetzt jeder bei Zapstore installieren.
live_update_title|%1$s %2$s is live|%1$s %2$s ist live
live_update_body|Phones that have the app will offer the update.|Handys mit der App bieten jetzt das Update an.
live_listing_title|Your changes are live|Deine Änderungen sind live
share_link|Share the link|Link teilen
copy_link|Copy the link|Link kopieren
link_copied|Link copied|Link kopiert
show_code|Show a code to scan|Code zum Scannen zeigen
code_note|Point a phone camera at it.|Einfach die Handykamera darauf richten.
save_code|Save as picture|Als Bild sichern
open_store|View on Zapstore|Bei Zapstore ansehen
app_no_notes|Nothing was written about this version.|Zu dieser Version steht nichts geschrieben.
new_version|Publish an update|Update veröffentlichen
edit_listing|Edit page|Seite bearbeiten
finish_setup|Continue|Weitermachen
ownership_title|Ownership|Eigentum
ownership_body|Only this seal can update your app. It’s stored on this device and in your recovery file.|Nur mit diesem Siegel lässt sich deine App aktualisieren. Es liegt auf diesem Gerät und in deiner Sicherungsdatei.
ownership_missing|This app’s seal isn’t on this device.|Das Siegel dieser App ist nicht auf diesem Gerät.
ownership_until|Zapstore has confirmed you as the owner until %1$s. slot renews it in time.|Zapstore hat dich bis %1$s als Eigentümer bestätigt. slot verlängert rechtzeitig.
export_key|Save the key file|Schlüsseldatei sichern
export_key_body|A standard .p12 file that Android Studio and other tools can open. Choose a password for it.|Eine übliche .p12-Datei, die Android Studio und andere Werkzeuge öffnen. Wähle ein Passwort dafür.
fingerprint|Seal fingerprint (SHA-256)|Fingerabdruck des Siegels (SHA-256)
app_id|App ID|App-ID
take_down|Take off Zapstore|Von Zapstore nehmen
take_down_title|Take %1$s off Zapstore?|%1$s von Zapstore nehmen?
take_down_body|Nobody can install or update it there any more, and Zapstore stops listing it from other sources too. Phones that have it keep it. You can publish it again later.|Dort kann sie niemand mehr installieren oder aktualisieren, und Zapstore nimmt sie auch nicht mehr aus anderen Quellen auf. Wer sie hat, behält sie. Du kannst sie später wieder veröffentlichen.
google_title|Google’s new rule|Googles neue Regel
google_status_undecided|Decide before March 2027|Entscheide dich vor März 2027
google_status_done|Registered|Registriert
google_body|From about March 2027, most Android phones check whether an app is registered with Google. Without it, people wait 24 hours and confirm an extra step the first time.|Ab etwa März 2027 prüfen die meisten Android-Handys, ob eine App bei Google registriert ist. Ohne Registrierung warten Leute beim ersten Mal 24 Stunden und bestätigen einen Extra-Schritt.
google_full|Register with Google|Bei Google registrieren
google_full_note|$25 once, with your ID. Installs stay simple for everyone.|Einmal 25 $, mit Ausweis. Die Installation bleibt für alle einfach.
google_limited|Free account for friends and family|Kostenloses Konto für Freunde und Familie
google_limited_note|No fee. Up to 50 devices.|Ohne Gebühr. Bis zu 50 Geräte.
google_skip|Leave it unregistered|Nicht registrieren
google_skip_note|People have to take the extra steps once per phone.|Leute gehen die Extra-Schritte einmal pro Handy.
google_open|Open Google’s page|Googles Seite öffnen
google_copy|Google asks for these two values:|Google fragt nach diesen beiden Werten:
google_done|I’ve registered it|Ich habe sie registriert
profiles_body|Each app stays with the profile it was published by, so nothing goes out under the wrong name.|Jede App bleibt bei dem Profil, mit dem sie veröffentlicht wurde. So geht nichts unter falschem Namen hinaus.
profile_apps|%1$d apps|%1$d Apps
profile_app_one|1 app|1 App
profile_on_device|Signs on this device|Signiert auf diesem Gerät
profile_remote|Signs with another app|Signiert mit einer anderen App
profile_phone|Signs with a signer app on this phone|Signiert mit einer Signier-App auf diesem Handy
profile_browser|Signs with a browser extension|Signiert mit einer Browser-Erweiterung
profile_known|Known to Zapstore|Bei Zapstore bekannt
profile_unknown|Not known to Zapstore yet|Bei Zapstore noch nicht bekannt
profile_id|Public ID|Öffentliche ID
profile_export|Use this profile elsewhere|Dieses Profil woanders nutzen
profile_export_body|This text holds the profile’s secret, protected by the password you choose. Anyone with both can publish in its name.|Dieser Text enthält das Geheimnis des Profils, geschützt durch dein Passwort. Wer beides hat, kann in seinem Namen veröffentlichen.
profile_remove_blocked|%1$s still has apps in slot, so it stays.|%1$s hat noch Apps in slot und bleibt deshalb.
profile_remove_title|Remove %1$s from this device?|%1$s von diesem Gerät entfernen?
profile_remove_body|Without a recovery file, this profile can’t be brought back.|Ohne Sicherungsdatei lässt sich dieses Profil nicht zurückholen.
connect_title|Connect your profile|Verbinde dein Profil
connect_body|Your profile’s key stays where it is. slot asks there whenever something should be published.|Der Schlüssel deines Profils bleibt, wo er ist. slot fragt dort nach, wenn etwas veröffentlicht werden soll.
connect_scan|Scan this with your signer app|Scanne das mit deiner Signier-App
connect_waiting|Waiting for your app|Warte auf deine App
connect_paste|Or paste a link or key|Oder einen Link oder Schlüssel einfügen
connect_paste_hint|bunker://, nsec, 12 words or you@example.com|bunker://, nsec, 12 Wörter oder du@example.com
connect_device_android|Use a signer app on this phone|Signier-App auf diesem Handy nutzen
connect_device_web|Use my browser extension|Browser-Erweiterung nutzen
connect_action|Connect|Verbinden
connect_error_code|slot doesn’t recognise this. Copy the whole link or key and try again.|Das erkennt slot nicht. Kopiere den ganzen Link oder Schlüssel und versuche es noch einmal.
connect_error_missing|No signer app was found.|Es wurde keine Signier-App gefunden.
connect_done|Connected as %1$s|Verbunden als %1$s
connect_done_apps|Connected as %1$s. %2$d apps found.|Verbunden als %1$s. %2$d Apps gefunden.
unnamed|Unnamed profile|Profil ohne Namen
theme|Appearance|Erscheinungsbild
theme_system|Automatic|Automatisch
theme_light|Light|Hell
theme_dark|Dark|Dunkel
reduce_motion|Less motion|Weniger Bewegung
recovery|Recovery file|Sicherungsdatei
recovery_current|Up to date. Last saved %1$s.|Aktuell. Zuletzt gesichert am %1$s.
recovery_outdated|Needs saving again|Muss neu gesichert werden
recovery_none|Not saved yet|Noch nicht gesichert
vault_note|Your keys are encrypted by this device.|Deine Schlüssel sind durch dieses Gerät verschlüsselt.
vault_fallback|This computer has no protected key store, so slot keeps your keys in a file only your user account can read.|Dieser Computer hat keinen geschützten Schlüsselspeicher. slot bewahrt deine Schlüssel in einer Datei auf, die nur dein Benutzerkonto lesen kann.
about|About|Über slot
about_body|slot %1$s. Free and open to any app store that treats makers well. Today that’s Zapstore.|slot %1$s. Offen für jeden App-Store, der gut mit Machern umgeht. Heute ist das Zapstore.
licenses|Open source licences|Open-Source-Lizenzen
notify_live|%1$s is live on Zapstore|%1$s ist live bei Zapstore
notify_attention|%1$s needs you|%1$s braucht dich
file_menu|File|Ablage
password_show|Show password|Passwort zeigen
password_hide|Hide password|Passwort verbergen
error_generic|That didn’t work. Nothing was changed.|Das hat nicht geklappt. Es wurde nichts geändert.
error_convert|slot couldn’t turn this file into an installable app. Export an .apk instead if you can.|slot konnte aus dieser Datei keine installierbare App machen. Exportiere wenn möglich eine .apk.
error_space|There isn’t enough free space on this device.|Auf diesem Gerät ist nicht genug Speicher frei.
error_picture|slot can’t read this picture. PNG, JPG and WebP work.|slot kann dieses Bild nicht lesen. PNG, JPG und WebP gehen.
saved|Saved|Gesichert
progress_prepare|Getting everything ready|Alles wird vorbereitet
wait_terms|Zapstore’s terms mention a one-time fee for this place. If there is one, you’d pay it to Zapstore. slot takes nothing.|In Zapstores Bedingungen ist für diesen Platz von einer einmaligen Gebühr die Rede. Falls sie anfällt, geht sie an Zapstore. slot nimmt nichts.
wait_fee|Zapstore asks for %1$s once.|Zapstore verlangt einmalig %1$s.
wait_fee_open|See how to pay|So geht die Zahlung
store_terms|Zapstore’s terms|Bedingungen von Zapstore
publish_terms|By publishing you accept Zapstore’s terms.|Mit dem Veröffentlichen nimmst du die Bedingungen von Zapstore an.
trouble_slow|This is taking longer than usual|Das dauert länger als sonst
trouble_slow_body|Zapstore has your app but hasn’t listed it yet. slot keeps asking, and there’s nothing you need to do.|Zapstore hat deine App, führt sie aber noch nicht auf. slot fragt weiter nach, und du musst nichts tun.
trouble_many|Zapstore asks for a short break|Zapstore bittet um eine kurze Pause
trouble_many_body|Only so many apps and versions can go in at once. slot carries on by itself as soon as the limit allows.|Es kann immer nur eine bestimmte Zahl an Apps und Versionen auf einmal hinein. slot macht von selbst weiter, sobald es wieder geht.
trouble_blocked|Zapstore has blocked this|Zapstore hat das gesperrt
trouble_blocked_body|It no longer accepts this file or this profile. The reason for each case is on a public page.|Diese Datei oder dieses Profil wird nicht mehr angenommen. Der Grund steht für jeden Fall auf einer öffentlichen Seite.
see_reasons|See the reasons|Gründe ansehen
status_missing|Not listed|Nicht gelistet
missing_title|Zapstore no longer lists this app|Zapstore führt diese App nicht mehr
missing_body|slot didn’t take it down. If Zapstore removed it, the reason is on its public page. To bring it back, add the file again.|slot hat sie nicht entfernt. Falls Zapstore das war, steht der Grund auf der öffentlichen Seite. Um sie zurückzuholen, füge die Datei noch einmal hinzu.
notice_restored_title|slot recovered its records|slot hat seine Daten wiederhergestellt
notice_restored|They were damaged, so slot went back to the last good copy. Your keys are safe. Please check that the newest changes are here.|Sie waren beschädigt, deshalb nutzt slot den letzten guten Stand. Deine Schlüssel sind sicher. Bitte sieh nach, ob die neuesten Änderungen da sind.
notice_lost_title|slot couldn’t read its records|slot konnte seine Daten nicht lesen
notice_lost|A damaged copy was set aside. Open your recovery file to bring your apps and profiles back.|Eine beschädigte Kopie wurde beiseitegelegt. Öffne deine Sicherungsdatei, um Apps und Profile zurückzuholen.
renew_title|Confirm once more that this app is yours|Bestätige noch einmal, dass diese App dir gehört
renew_body|The proof runs out on %1$s. Approve it in your signer app and it lasts another two years.|Der Nachweis gilt bis %1$s. Bestätige ihn in deiner Signier-App, dann gilt er zwei weitere Jahre.
renew_action|Confirm|Bestätigen
renewed|Confirmed for two more years|Für zwei weitere Jahre bestätigt
fact_unclaimed|Zapstore already lists this app from a public source. Publish it here, and the page becomes yours.|Zapstore führt diese App schon aus einer öffentlichen Quelle. Veröffentliche sie hier, dann gehört die Seite dir.
build_title|This file needs a higher build number|Diese Datei braucht eine höhere Build-Nummer
build_body|Phones only take an update when its number goes up. This app’s key isn’t on this device, so your app tool has to raise it.|Handys nehmen ein Update nur an, wenn seine Nummer steigt. Der Schlüssel dieser App ist nicht auf diesem Gerät, deshalb muss dein App-Baukasten sie erhöhen.
build_prompt|Set the Android versionCode of this app to %1$s, then build the signed release APK again with the same key.|Setze den Android-versionCode dieser App auf %1$s und baue die signierte Release-APK noch einmal mit demselben Schlüssel.
approval_title|Your signer wants a confirmation|Dein Signierdienst möchte eine Bestätigung
approval_body|It asks for it on its own page: %1$s|Er fragt auf seiner eigenen Seite danach: %1$s
approval_open|Open the page|Seite öffnen
profile_edit|Edit profile|Profil bearbeiten
profile_edit_note|This name and picture are public. They change everywhere you use this profile.|Name und Bild sind öffentlich. Sie ändern sich überall, wo du dieses Profil nutzt.
profile_saved|Profile saved|Profil gesichert
error_unsent|Nobody could be reached to save this. Try again in a moment.|Es war niemand erreichbar, um das zu sichern. Versuche es gleich noch einmal.
field_description_hint|English reaches the most people. Lists and **bold** text work too.|Auf Englisch erreichst du die meisten Leute. Listen und **fetter** Text gehen auch.
paste|Paste|Einfügen
talk_title|What people say|Was andere sagen
talk_none|No comments yet. People write them on your app’s page in Zapstore.|Noch keine Kommentare. Sie entstehen auf der Seite deiner App bei Zapstore.
talk_offline|Comments couldn’t be loaded.|Die Kommentare konnten nicht geladen werden.
talk_answer|Answer|Antworten
talk_answer_label|Your answer, visible to everyone|Deine Antwort, für alle sichtbar
talk_send|Send answer|Antwort senden
talk_sent|Answer sent|Antwort gesendet
talk_someone|Someone|Jemand
talk_thanks|%1$s sats arrived as thank-yous|%1$s Sats kamen als Dankeschön an
talk_reports|Problems people reported: %1$d|Gemeldete Probleme: %1$d
thanks|Thank-yous|Dankeschöns
thanks_none|Let people thank you for your apps|Lass dir für deine Apps danken
thanks_title|Let people thank you|Lass dir danken
thanks_body|Someone who loves your app can send you a little Bitcoin, right from its page on Zapstore. All it needs is an address where it can arrive.|Wer deine App mag, kann dir ein wenig Bitcoin schicken, direkt von ihrer Seite bei Zapstore. Es braucht nur eine Adresse, an der es ankommt.
thanks_invite_title|Someone may want to thank you|Vielleicht möchte dir jemand danken
thanks_invite_body|With an address from BuhoGO, a little Bitcoin can go straight from them to you.|Mit einer Adresse von BuhoGO kommt ein wenig Bitcoin direkt bei dir an.
thanks_invite_action|Show me how|Zeig mir, wie
thanks_story_title|You made somebody’s day easier.|Du hast jemandem den Tag leichter gemacht.
thanks_story_body|BuhoGO is the wallet where their thank-you finds you.|BuhoGO ist die Wallet, in der ihr Dankeschön bei dir ankommt.
thanks_now|A coffee’s worth, in seconds|Ein Kaffee, in Sekunden da
thanks_now_body|They smile at your app and send you a little something. It’s with you while they’re still smiling.|Jemand freut sich über deine App und schickt dir eine Kleinigkeit. Sie ist bei dir, während die Freude noch anhält.
thanks_yours|From them to you|Von Mensch zu Mensch
thanks_yours_body|No shop in between, no minimum payout, no waiting for the end of the month. The wallet is yours, and only you hold its key.|Kein Shop dazwischen, kein Mindestbetrag, kein Warten aufs Monatsende. Die Wallet gehört dir, und nur du hast den Schlüssel.
thanks_easy|Ready before the kettle boils|Fertig, bevor das Teewasser kocht
thanks_easy_body|No sign-up, no ID, no forms. Create your wallet and your address is waiting.|Keine Anmeldung, kein Ausweis, keine Formulare. Wallet erstellen, und deine Adresse wartet schon.
thanks_step_open|Open BuhoGO and create your wallet|Öffne BuhoGO und erstelle deine Wallet
thanks_open|Open BuhoGO|BuhoGO öffnen
thanks_scan|Or scan this with your phone|Oder scanne das mit deinem Handy
thanks_step_copy|Tap Receive, then tap your address to copy it|Tippe auf Empfangen und dann auf deine Adresse, um sie zu kopieren
thanks_step_paste|Bring it back here|Bring sie hierher zurück
thanks_address|Your address|Deine Adresse
thanks_save|Start receiving|Dankeschöns empfangen
thanks_save_anyway|Save it anyway|Trotzdem sichern
thanks_words|BuhoGO can show you 12 words. Write them down: they’re the only way back to your money if you lose your phone.|BuhoGO kann dir 12 Wörter zeigen. Schreib sie auf: Verlierst du dein Handy, führen nur sie zurück zu deinem Geld.
thanks_other|You already have a Lightning address from another wallet? It works here just as well.|Du hast schon eine Lightning-Adresse von einer anderen Wallet? Sie funktioniert hier genauso.
thanks_public|The address becomes part of your public profile %1$s.|Die Adresse wird Teil deines öffentlichen Profils %1$s.
thanks_wrong|That isn’t an address yet. It has an @ in the middle, like maria@btc.mybuho.de.|Das ist noch keine Adresse. In der Mitte steht ein @, wie bei maria@btc.mybuho.de.
thanks_unknown|The wallet doesn’t know this name. Compare it with the address in your wallet.|Die Wallet kennt diesen Namen nicht. Vergleiche ihn mit der Adresse in deiner Wallet.
thanks_unchecked|slot couldn’t check this address right now. Compare it once more before you save it.|slot konnte diese Adresse gerade nicht prüfen. Vergleiche sie noch einmal, bevor du sie sicherst.
thanks_done_title|You’re ready for thank-yous|Die Dankeschöns können kommen
thanks_done_body|People can send them from your apps’ pages on Zapstore. They go straight to this address.|Sie kommen von den Seiten deiner Apps bei Zapstore und gehen direkt an diese Adresse.
thanks_done_later|It goes public together with your first app. From then on, people can thank you on its page.|Sie wird zusammen mit deiner ersten App öffentlich. Ab dann kann man dir auf ihrer Seite danken.
thanks_no_receipt|Money arrives here, but Zapstore can’t show that somebody thanked you. That depends on the wallet.|Geld kommt hier an, aber Zapstore kann nicht zeigen, dass dir jemand gedankt hat. Das hängt von der Wallet ab.
thanks_change|Use another address|Andere Adresse verwenden
thanks_stop|Stop receiving|Nicht mehr empfangen
error_offline|No connection right now. Nothing was changed.|Gerade keine Verbindung. Es wurde nichts geändert.
profile_have_note|Zapstore often lets a profile with a history and followers in right away, and people recognise you.|Ein Profil mit Vorgeschichte und Followern lässt Zapstore oft sofort hinein, und die Leute erkennen dich wieder.
progress_approve_phone|Approve it on this phone|Bestätige auf diesem Handy
progress_approve_browser|Approve it in your browser|Bestätige in deinem Browser
approve_sending|Reaching your signer…|Deine Signier-App wird gerufen…
approve_count|%1$d of %2$d approved. After that, slot does the rest by itself.|%1$d von %2$d bestätigt. Danach macht slot allein weiter.
approve_quiet|Nothing showing up? Open your signer app. What you’ve already approved stays approved.|Es kommt nichts an? Öffne deine Signier-App. Was du schon bestätigt hast, bleibt bestätigt.
approve_quiet_browser|Nothing showing up? The page may be hidden behind other tabs. slot can open it again.|Es kommt nichts an? Die Seite liegt vielleicht hinter anderen Tabs. slot kann sie noch einmal öffnen.
approve_again|Ask again|Noch einmal fragen
approve_reconnect|Connect again|Neu verbinden
approve_files|Sending your files|Deine Dateien senden
approve_page|Your app’s page|Die Seite deiner App
approve_file|The app file|Die App-Datei
approve_version|The new version|Die neue Version
approve_owner|Proof that the app is yours|Der Nachweis, dass die App dir gehört
approve_profile|Your profile|Dein Profil
approve_places|Where to find your profile|Wo dein Profil zu finden ist
approve_removal|Taking the app down|Die App offline nehmen
approve_reply|Your answer|Deine Antwort
approve_other|A record|Ein Eintrag
trouble_signer_unreachable|slot can’t reach your signer app|slot erreicht deine Signier-App nicht
trouble_signer_unreachable_body|The place where slot and your signer app meet isn’t answering. Connecting again picks a better one and takes a few seconds. Nothing you did is lost.|Der Treffpunkt von slot und deiner Signier-App antwortet nicht. Beim neuen Verbinden sucht slot einen besseren, das dauert nur ein paar Sekunden. Nichts geht verloren.
trouble_signer_altered|Your signer app changed the content|Deine Signier-App hat den Inhalt verändert
trouble_signer_altered_body|slot stopped before anything went out. Ask again. If it happens twice, use another signer app.|slot hat angehalten, bevor etwas hinausging. Frag noch einmal. Passiert es wieder, nimm eine andere Signier-App.
connect_preparing|Finding a good connection|Suche eine gute Verbindung
connect_no_place|No connection right now. Check your internet, then try again.|Gerade keine Verbindung. Prüfe dein Internet und versuche es noch einmal.
connect_found|Found you. One moment…|Gefunden. Einen Moment…
connect_device_desktop_note|A page opens in your browser and asks there.|In deinem Browser öffnet sich eine Seite und fragt dort nach.
connect_device_waiting|Approve it in your browser|Bestätige in deinem Browser
connect_device_waiting_body|Is your extension in another browser? The page shows you how to continue there.|Ist deine Erweiterung in einem anderen Browser? Die Seite zeigt dir, wie es dort weitergeht.
connect_done_later|Connected as %1$s. slot looks for your apps as soon as Zapstore answers.|Verbunden als %1$s. slot sucht deine Apps, sobald Zapstore antwortet.
connect_done_one|Connected as %1$s. 1 app found.|Verbunden als %1$s. 1 App gefunden.
search_looking|Looking for your apps on Zapstore…|Suche deine Apps bei Zapstore…
search_none|No apps on Zapstore under this profile yet.|Unter diesem Profil gibt es bei Zapstore noch keine Apps.
search_unreachable|Zapstore isn’t answering. slot looks again by itself.|Zapstore antwortet nicht. slot sucht von selbst noch einmal.
search_again|Look for my apps|Nach meinen Apps suchen
kept|Saved as you go. You can leave and carry on any time.|Alles wird laufend gesichert. Du kannst jederzeit gehen und später weitermachen.
checked_note|Waiting for you|Wartet auf dich
checked_continue|Continue|Weiter
checked_gone|That file is gone. Please choose it again.|Diese Datei ist weg. Bitte wähle sie noch einmal.
changes_title|You have changes that aren’t public yet|Du hast Änderungen, die noch nicht öffentlich sind
changes_body|People still see the old texts and pictures.|Die Leute sehen noch die alten Texte und Bilder.
changes_undo|Undo changes|Änderungen verwerfen
version_live|Live now|Jetzt live
version_next|Next|Als Nächstes
version_unfinished|Setup not finished|Einrichtung noch offen
version_card_live|%1$s is live|%1$s ist live
version_field|Version|Version
version_fix|Small fix|Korrektur
version_feature|Something new|Etwas Neues
version_major|Big change|Viel Neues
version_taken|%1$s is already out. Choose another number.|%1$s gibt es schon. Wähle eine andere Nummer.
version_note|This is the number people see. slot looks after the internal one that phones compare.|Diese Nummer sehen die Leute. Um die interne, die Handys vergleichen, kümmert sich slot.
version_stays|%1$s stays live until %2$s is through.|%1$s bleibt live, bis %2$s durch ist.
live_since_update|%1$s took over from %2$s.|%1$s hat %2$s abgelöst.
approve_first|This comes first. The rest follows in one go.|Das kommt zuerst. Der Rest folgt danach in einem Rutsch.
connect_other|This app belongs to %1$s. Switch to that profile in your signer app and connect again.|Diese App gehört zu %1$s. Wechsle in deiner Signier-App zu diesem Profil und verbinde noch einmal.
more|More|Mehr
share|Share|Teilen
home_begun|Not finished yet|Noch nicht fertig
home_moving|%1$s is on its way|%1$s ist unterwegs
home_ready|%1$s is ready to publish|%1$s kann raus
version_live_line|%1$s, live since %2$s|%1$s, live seit %2$s
version_past_line|%1$s, released on %2$s|%1$s, erschienen am %2$s
version_next_line|%1$s comes next|%1$s kommt als Nächstes
version_question|How big is the change?|Wie groß ist die Änderung?
version_other|Use another number|Andere Nummer verwenden
edit_with|New texts and pictures go out together with this version.|Neue Texte und Bilder gehen zusammen mit dieser Version raus.
discard_title|Discard this file?|Diese Datei verwerfen?
discard_body|What you’ve filled in for this app is thrown away too.|Was du für diese App ausgefüllt hast, geht dabei auch verloren.
discard_body_live|What you’ve written for this version is thrown away too. The live version stays as it is.|Was du für diese Version geschrieben hast, geht dabei auch verloren. Die Live-Version bleibt, wie sie ist.
ownership_short|Confirmed until %1$s|Bestätigt bis %1$s
profile_new_note|Made on this device in a moment|In einem Moment auf diesem Gerät erstellt
connect_profile_note|One you already use elsewhere|Eins, das du schon woanders nutzt
profile_its_apps|Apps|Apps
profile_edit_short|Name and picture|Name und Bild
connect_open|Open my signer app|Meine Signier-App öffnen
connect_elsewhere|My signer app is on another device|Meine Signier-App ist auf einem anderen Gerät
connect_elsewhere_note|Shows a code to scan|Zeigt einen Code zum Scannen
connect_paste_only|Paste a link or key|Link oder Schlüssel einfügen
edit|Edit|Bearbeiten
trouble_extension|slot can’t find your browser extension|slot findet deine Browser-Erweiterung nicht
trouble_extension_body|Switch it on for this page, reload it and try again. Everything you did is saved.|Schalte sie für diese Seite ein, lade die Seite neu und versuche es noch einmal. Alles, was du gemacht hast, ist gesichert.
'''
import html
en,de=[],[]
for l in T.strip().split('\n'):
    k,a,b=l.split('|')
    q=lambda s: html.escape(s,quote=False)
    en.append(f'    <string name="{k}">{q(a)}</string>'); de.append(f'    <string name="{k}">{q(b)}</string>')
    assert a.count('%')==b.count('%'),k
assert len({l.split('"')[1] for l in en})==len(en)
for d,x in (('values',en),('values-de',de)):
    open(f'ui/src/commonMain/composeResources/{d}/strings.xml','w').write('<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'+'\n'.join(x)+'\n</resources>\n')
print(len(en),'texts')
