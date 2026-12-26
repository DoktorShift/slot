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
arrive_body|Choose the file your app tool gave you. It ends in .apk, .aab or .zip. It stays on this device until you publish.|Wähle die Datei aus deinem App-Baukasten. Sie endet auf .apk, .aab oder .zip und bleibt auf diesem Gerät, bis du sie veröffentlichst.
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
problem_source_body|slot needs the finished app. The AI you built it with can make it for you.|slot braucht die fertige App. Die KI, mit der du sie gebaut hast, kann sie für dich machen.
problem_set|This holds an app in pieces|Hier steckt eine App in Einzelteilen
problem_set_body|Export one complete .apk or the .aab file instead.|Exportiere stattdessen eine vollständige .apk oder die .aab-Datei.
problem_whole_prompt|Build one complete, universal release APK that needs no other files, and pack it again.|Baue eine vollständige, universelle Release-APK, die keine weiteren Dateien braucht, und pack sie noch einmal.
problem_split|This is only part of an app|Das ist nur ein Teil einer App
problem_split_body|It needs other files to run. Export a “universal” .apk or the .aab file instead.|Zum Laufen braucht sie weitere Dateien. Exportiere eine „universelle“ .apk oder die .aab-Datei.
problem_arm|This app won’t run on today’s phones|Diese App läuft nicht auf heutigen Handys
problem_arm_body|It was built without support for 64-bit ARM, which nearly every phone uses.|Sie wurde ohne Unterstützung für 64-Bit-ARM gebaut, das fast jedes Handy nutzt.
problem_arm_prompt|Build a release APK that includes the arm64-v8a ABI, and pack it again.|Baue eine Release-APK, die die ABI arm64-v8a enthält, und pack sie noch einmal.
problem_computer|This version only works next to your computer|Diese Version läuft nur neben deinem Computer
problem_computer_body|It’s a development build that loads its content from your computer. Build a release version instead.|Es ist ein Entwicklungs-Build, der seine Inhalte von deinem Computer lädt. Baue stattdessen eine Release-Version.
problem_computer_prompt|Build a standalone Android release APK with the JavaScript bundle included, not a development or debug build. Then pack it again.|Baue eine eigenständige Android-Release-APK mit eingebettetem JavaScript-Bundle, keinen Entwicklungs- oder Debug-Build. Pack sie dann noch einmal.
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
step_recovery_title|One file brings it all back|Eine Datei bringt alles zurück
recovery_password|Choose a password|Passwort wählen
recovery_password_hint|At least 10 characters. slot can’t reset it.|Mindestens 10 Zeichen. slot kann es nicht zurücksetzen.
recovery_repeat|Repeat the password|Passwort wiederholen
recovery_mismatch|The passwords don’t match yet|Die Passwörter stimmen noch nicht überein
recovery_save|Save recovery file|Sicherungsdatei sichern
recovery_saved|Recovery file saved|Sicherungsdatei gesichert
restore_title|Open your recovery file|Sicherungsdatei öffnen
restore_body|It ends in .slotrecovery. Your profiles, apps and seals come back, and nothing on this device is overwritten.|Sie endet auf .slotrecovery. Profile, Apps und Siegel kommen zurück, und auf diesem Gerät wird nichts überschrieben.
restore_action|Bring everything back|Alles zurückholen
restore_done|Welcome back. %1$d apps restored.|Willkommen zurück. %1$d Apps wiederhergestellt.
restore_not_file|That isn’t a slot recovery file.|Das ist keine slot-Sicherungsdatei.
restore_newer|This file was made by a newer slot. Update slot first.|Diese Datei stammt von einer neueren slot-Version. Aktualisiere zuerst slot.
wrong_password|That password doesn’t open the file.|Dieses Passwort öffnet die Datei nicht.
wrong_key_file|slot can’t read this key file.|slot kann diese Schlüsseldatei nicht lesen.
wrong_key_other|This key belongs to another app.|Dieser Schlüssel gehört zu einer anderen App.
step_describe_title|How should people see it?|Stell deine App vor
field_app_name|Name|Name
field_summary|In one sentence|In einem Satz
field_summary_hint|What does it do for people?|Was bringt sie den Leuten?
field_pictures|Pictures|Bilder
field_pictures_hint|Two or three screenshots from a phone work best.|Zwei oder drei Screenshots vom Handy wirken am besten.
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
update_raised|Your app tool hadn’t counted on, so slot did it for you. Phones notice the update.|Dein App-Baukasten hatte nicht weitergezählt, das hat slot übernommen. Handys merken das Update.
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
wait_title|Zapstore would like to meet you first|Zapstore möchte dich erst kennenlernen
wait_body|Your app is ready. Anyone can publish on Zapstore, so its team takes a look at everyone who is new there. That way people can trust what they find.|Deine App ist fertig. Auf Zapstore kann jeder veröffentlichen, deshalb schaut sich das Team dort alle an, die neu sind. So können die Leute dem vertrauen, was sie finden.
wait_asked_title|Zapstore has your request|Zapstore hat deine Anfrage
wait_asked_body|There’s nothing left for you to do. slot looks every few minutes while it’s open, and right away when you open it again.|Du musst nichts mehr tun. Solange slot offen ist, sieht es alle paar Minuten nach, und beim nächsten Öffnen sofort.
wait_request|Open the request|Anfrage öffnen
wait_copy|Copy the request|Anfrage kopieren
wait_sent|I’ve sent it|Ich habe sie abgeschickt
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
ownership_missing|This app’s seal isn’t on this device.|Das Siegel dieser App ist nicht auf diesem Gerät.
ownership_until|Zapstore has confirmed you as the owner until %1$s. slot renews it in time.|Zapstore hat dich bis %1$s als Eigentümer bestätigt. slot verlängert rechtzeitig.
export_key|Save the key file|Schlüsseldatei sichern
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
profile_known|Let in by Zapstore|Von Zapstore hineingelassen
profile_unknown|Not let in by Zapstore yet|Von Zapstore noch nicht hineingelassen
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
insights|Insights|Einblicke
insight_first|One version published|Eine Version veröffentlicht
insight_many|%1$d versions published|%1$d Versionen veröffentlicht
insight_latest|Latest · %1$s|Zuletzt · %1$s
insight_versions|Versions|Versionen
insight_comments|Comments|Kommentare
insight_trend|%1$d comments in 7 days|%1$d Kommentare in 7 Tagen
insight_trend_one|1 comment in 7 days|1 Kommentar in 7 Tagen
insight_period|Last 28 days|Letzte 28 Tage
insight_week|Last 7 days|Letzte 7 Tage
insight_check|Refresh|Aktualisieren
insight_wait|Looking for comments…|Suche nach Kommentaren …
insight_cached|Couldn’t refresh. Showing the last comments found.|Aktualisieren fehlgeschlagen. Du siehst die zuletzt gefundenen Kommentare.
insight_no_words|No comments from other profiles here yet. Share your app’s link and ask what people think.|Hier gibt es noch keine Kommentare von anderen Profilen. Teile den Link zu deiner App und frag nach ihrer Meinung.
insight_limited|The latest 200 posts cover less than four weeks, so there’s no fair weekly comparison yet.|Die letzten 200 Beiträge reichen keine vier Wochen zurück. Für einen fairen Wochenvergleich fehlen Daten.
insight_more_files|Show more files|Mehr Dateien anzeigen
insight_scope|Counts include comments and replies from other profiles that slot could find, up to 200 posts. Some may be missing.|slot zählt gefundene Kommentare und Antworten anderer Profile aus bis zu 200 Beiträgen. Manche können fehlen.
insight_thanks|Verified thank-yous|Bestätigte Dankeschöns
insight_by_version|Comments by version|Kommentare nach Version
insight_other|No clear version|Nicht eindeutig zugeordnet
insight_more|Show more versions|Mehr Versionen anzeigen
insight_private|Zapstore keeps installs private and doesn’t share download counts.|Installationen bleiben privat. Zapstore gibt keine Downloadzahlen weiter.
insight_tech|For developers|Für Entwickler
insight_build|Build number|Build-Nummer
insight_hash|APK SHA-256|APK-SHA-256
insight_github|GitHub downloads|GitHub-Downloads
insight_repository|Public repository link|Link zum öffentlichen Repository
insight_github_ask|Check GitHub|Auf GitHub nachsehen
insight_github_note|Ask GitHub about installers in up to five recent public releases. Repeat downloads count. These files can differ from the one on Zapstore.|Frage GitHub nach Installationsdateien aus bis zu fünf aktuellen öffentlichen Versionen. Mehrfache Downloads zählen mit. Die Dateien können sich von der auf Zapstore unterscheiden.
insight_github_failed|Couldn’t load the counts. Check that the repository is public or try again later.|Die Zahlen ließen sich nicht laden. Prüfe, ob das Repository öffentlich ist, oder versuche es später erneut.
insight_github_none|No APK, DMG, EXE, MSI, DEB or AppImage files found in these releases.|In diesen Versionen wurden keine APK-, DMG-, EXE-, MSI-, DEB- oder AppImage-Dateien gefunden.
insight_github_link|Use a link like https://github.com/owner/project|Verwende einen Link wie https://github.com/name/projekt
inbox_all|All|Alle
inbox_open|No reply yet|Ohne Antwort
inbox_read|Read comments|Kommentare lesen
inbox_show|All conversations|Alle Gespräche
inbox_search|Search comments|Kommentare suchen
inbox_reset|Clear filters|Filter löschen
inbox_nothing|No conversations match.|Keine passenden Gespräche.
inbox_answered|You’ve replied to every comment shown here.|Du hast auf alle Kommentare hier geantwortet.
inbox_any|All versions|Alle Versionen
inbox_thread|Conversation|Gespräch
inbox_draft|Draft|Entwurf
inbox_replying|Reply to %1$s|Antwort an %1$s
inbox_more|More actions for %1$s|Weitere Aktionen für %1$s
inbox_replies|%1$d replies|%1$d Antworten
inbox_one|1 reply|1 Antwort
inbox_to|To %1$s|An %1$s
inbox_unavailable|This conversation is no longer available.|Dieses Gespräch ist nicht mehr verfügbar.
insight_then|%1$d in the previous 7 days|%1$d in den 7 Tagen davor
insight_people|Comments from %1$d profiles|Kommentare von %1$d Profilen
insight_person|Comments from one profile|Kommentare von einem Profil
insight_week_1|Week 1|Woche 1
insight_week_2|Week 2|Woche 2
insight_week_3|Week 3|Woche 3
insight_week_4|Week 4|Woche 4
insight_selected|%1$s to %2$s|%1$s bis %2$s
insight_explain|About these numbers|Über diese Zahlen
talk_title|What people say|Was andere sagen
talk_none|No comments yet. People write them on your app’s page in Zapstore.|Noch keine Kommentare. Sie entstehen auf der Seite deiner App bei Zapstore.
talk_offline|Comments couldn’t be loaded.|Die Kommentare konnten nicht geladen werden.
talk_answer|Answer|Antworten
talk_write|Write|Schreiben
talk_comment|Write a comment|Kommentar schreiben
talk_comment_label|Your comment, visible to everyone|Dein Kommentar, für alle sichtbar
talk_send_comment|Send comment|Kommentar senden
talk_comment_sent|Comment sent|Kommentar gesendet
talk_count|Comments: %1$d|Kommentare: %1$d
talk_you|You|Du
talk_on|on|zu
talk_sats|%1$s sats|%1$s Sats
talk_hide|Hide answers|Antworten ausblenden
talk_show_one|Show 1 answer|1 Antwort zeigen
talk_show|Show %1$d answers|%1$d Antworten zeigen
talk_older|Show older comments|Ältere Kommentare zeigen
talk_copy|Copy text|Text kopieren
talk_person|Show on Zapstore|Bei Zapstore zeigen
ago_now|now|gerade
ago_minutes|%1$d min|%1$d Min.
ago_hours|%1$d h|%1$d Std.
ago_day|yesterday|gestern
ago_days|%1$d days|%1$d Tage
pictures_none|Add pictures of your app|Bilder deiner App hinzufügen
pictures_none_note|People see them first on your app’s page. Two or three are enough.|Auf der Seite deiner App sieht man sie zuerst. Zwei oder drei genügen.
picture_open|Picture %1$d of %2$d, open large|Bild %1$d von %2$d, groß öffnen
picture_failed|Picture %1$d of %2$d couldn’t be loaded. Try again|Bild %1$d von %2$d wurde nicht geladen. Erneut versuchen
picture_place|%1$d of %2$d|%1$d von %2$d
picture_before|Previous picture|Voriges Bild
picture_after|Next picture|Nächstes Bild
picture_look|View large|Groß ansehen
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
version_fix|Small fix|Korrektur
version_feature|Something new|Etwas Neues
version_major|Big change|Viel Neues
version_taken|%1$s is already out. Choose another name.|%1$s gibt es schon. Wähle einen anderen Namen.
version_note|This is the name people see. Phones notice the update by themselves.|Das ist der Name, den die Leute sehen. Handys merken das Update von selbst.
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
wait_once|You only do this once. From then on, updates and new apps go out right away.|Das machst du nur einmal. Danach gehen Updates und neue Apps sofort raus.
wait_step_ask|Send your request|Anfrage abschicken
wait_step_ask_body|slot has written it for you. It opens on GitHub, where Zapstore collects them. You need a free account there, and anyone can read it.|slot hat sie schon geschrieben. Sie öffnet sich auf GitHub, wo Zapstore sie sammelt. Du brauchst dort ein kostenloses Konto, und jeder kann sie lesen.
wait_step_ask_open|Press the green button below the text on GitHub. Then come back and tell slot that it’s sent.|Drück auf GitHub den grünen Knopf unter dem Text. Komm dann zurück und sag slot, dass sie abgeschickt ist.
wait_step_asked|Request sent|Anfrage abgeschickt
wait_step_asked_on|On %1$s|Am %1$s
wait_step_read|Zapstore lets you in|Zapstore lässt dich hinein
wait_step_read_body|Someone on the team reads it. Often that takes a few hours, sometimes a few days.|Jemand aus dem Team liest sie. Oft dauert das ein paar Stunden, manchmal ein paar Tage.
wait_step_live|%1$s goes live|%1$s geht live
wait_step_live_body|slot publishes it by itself, exactly as it is now.|slot veröffentlicht sie von selbst, genau so, wie sie jetzt ist.
wait_step_live_approve|slot tells you. You confirm once, and it goes out.|slot sagt dir Bescheid. Du bestätigst einmal, dann geht sie raus.
wait_asked_body_closed|There’s nothing left for you to do. slot keeps looking, even when it’s closed, and tells you when you’re in.|Du musst nichts mehr tun. slot schaut weiter nach, auch wenn es geschlossen ist, und sagt dir Bescheid, sobald du drin bist.
wait_late_title|This is taking longer than usual|Das dauert länger als sonst
wait_late_body|Zapstore may have asked you something. Have a look at your request.|Vielleicht hat Zapstore eine Rückfrage. Sieh dir deine Anfrage einmal an.
wait_again|Open it again|Noch einmal öffnen
wait_read|Read the request|Anfrage lesen
wait_mine|See my request|Meine Anfrage ansehen
wait_mine_note|Your requests on GitHub, with Zapstore’s answers|Deine Anfragen auf GitHub, mit den Antworten von Zapstore
wait_look|Look now|Jetzt nachsehen
wait_not_yet|Not yet. slot keeps looking.|Noch nicht. slot schaut weiter nach.
wait_looked_now|slot has just looked.|slot hat gerade nachgesehen.
wait_looked_min|slot last looked %1$s minutes ago.|slot hat zuletzt vor %1$s Minuten nachgesehen.
wait_edit|Change something first|Erst noch etwas ändern
wait_edit_note|Texts, pictures or the version. Your request stays valid.|Texte, Bilder oder die Version. Deine Anfrage bleibt gültig.
wait_in_title|You’re in!|Du bist drin!
wait_in_body|Zapstore has let you in. From now on, whatever you publish goes out right away.|Zapstore hat dich hineingelassen. Ab jetzt geht alles, was du veröffentlichst, sofort raus.
live_in|Zapstore knows you now, so your next update goes out right away.|Zapstore kennt dich jetzt, dein nächstes Update geht also sofort raus.
door_soon|You’re new on Zapstore, so its team lets you in once before your first app appears. That can take a few days. After that, everything goes out right away.|Du bist neu bei Zapstore, deshalb lässt dich das Team einmal hinein, bevor deine erste App erscheint. Das kann ein paar Tage dauern. Danach geht alles sofort raus.
step_done|Done|Erledigt
step_now|Now|Jetzt
step_ahead|Comes next|Kommt noch
notify_in|You’re in! %1$s is going live now|Du bist drin! %1$s geht jetzt live
notify_in_approve|You’re in! Confirm %1$s and it goes live|Du bist drin! Bestätige %1$s, dann geht sie live
status_ask|Send your request|Anfrage abschicken
profile_asked|Asked Zapstore on %1$s|Bei Zapstore angefragt am %1$s
short_link|Link|Link
short_view|Store|Store
short_code|Code|Code
naming_title|Name this version|Version benennen
naming_body|You can’t get this wrong. Phones notice updates by themselves.|Falsch machen kannst du hier nichts. Handys merken Updates von selbst.
naming_count|Just count|Einfach zählen
naming_count_note|1, 2, 3 and so on|1, 2, 3 und so weiter
naming_month|The month|Der Monat
naming_month_note|%1$s now, %2$s next month|Jetzt %1$s, im nächsten %2$s
naming_steps|Numbers with a meaning|Zahlen mit Bedeutung
naming_steps_note|1.0.1 for a small fix, 1.1 for something new, 2.0 for a big change|1.0.1 für eine Korrektur, 1.1 für etwas Neues, 2.0 für viel Neues
naming_block|The Bitcoin block|Der Bitcoin-Block
naming_block_note|The number of the newest block, about 144 more each day|Die Nummer des neuesten Blocks, jeden Tag etwa 144 mehr
naming_block_then|The next version takes the newest block again.|Die nächste Version nimmt wieder den neuesten Block.
naming_block_asking|slot asks mempool.space for the newest block…|slot fragt mempool.space nach dem neuesten Block…
naming_block_failed|mempool.space isn’t answering. You can also type the number yourself.|mempool.space antwortet nicht. Du kannst die Nummer auch selbst eintippen.
naming_block_again|Ask again|Noch mal fragen
naming_city|Add a city|Eine Stadt dazu
naming_city_note|%1$s, then %2$s, and so on from A to Z|%1$s, dann %2$s und so weiter von A bis Z
naming_words|A name of its own|Ein eigener Name
naming_words_note|Spring, Harbour, First light|Frühling, Hafen, Erstes Licht
naming_early|Still trying out|Noch am Testen
naming_ready|Ready for everyone|Bereit für alle
naming_field|People see|Die Leute sehen
naming_hint|Spring|Frühling
naming_then|After that, slot suggests %1$s.|Danach schlägt slot %1$s vor.
naming_use|Use this name|Diesen Namen nehmen
version_first|First version|Erste Version
version_block|Block %1$s|Block %1$s
version_word|The word after the number|Das Wort nach der Nummer
version_words|What’s this version called?|Wie heißt diese Version?
version_words_hint|The last one was “%1$s”.|Die letzte hieß „%1$s“.
version_change|Name it differently|Anders benennen
description_none|Tell people more. You can also do this later.|Erzähl mehr darüber. Das geht auch später.
links_title|Links and details|Links und Details
links_none|Website, source code, licence, keywords|Website, Quellcode, Lizenz, Stichwörter
pack_file|pack-en.md|pack-de.md
pack_none|I don’t have a file yet|Ich habe noch keine Datei
pack_resume|My AI is working on it|Meine KI ist dran
pack_fix|Let your AI make it|Von deiner KI machen lassen
pack_next|Have your AI make the next version|Nächste Version von der KI machen lassen
pack_next_note|You copy one message for it|Du kopierst eine Nachricht für sie
pack_title|Your AI packs your app|Deine KI packt deine App
pack_body|You copy one message. The AI you built your app with does the rest: it makes the app file and prepares your page in the store.|Du kopierst eine Nachricht. Die KI, mit der du deine App gebaut hast, macht den Rest: Sie baut die App-Datei und bereitet deine Seite im Store vor.
pack_next_title|The next version of %1$s|Die nächste Version von %1$s
pack_next_body|You copy one message. Your AI makes the new app file and writes down what has changed.|Du kopierst eine Nachricht. Deine KI baut die neue App-Datei und schreibt auf, was sich geändert hat.
pack_turn_title|Now it’s your AI’s turn|Jetzt ist deine KI dran
pack_turn_body|This can take a while. You can close slot, it remembers where you were.|Das kann eine Weile dauern. Du kannst slot schließen, es merkt sich, wo du warst.
pack_step_copy|Copy the message|Kopier die Nachricht
pack_step_copy_body|It’s ready as it is.|Sie ist fertig, so wie sie ist.
pack_step_copied|Message copied|Nachricht kopiert
pack_step_paste|Paste it where you built your app|Füg sie dort ein, wo du die App gebaut hast
pack_step_paste_body|The AI does the work and asks when it needs you.|Die KI macht die Arbeit und fragt, wenn sie dich braucht.
pack_step_add|Add the package here|Füg das Paket hier hinzu
pack_step_add_body|One file that ends in .zip, with the app, icon, texts and pictures. You can still change all of it.|Eine Datei, die auf .zip endet, mit App, Icon, Texten und Bildern. Alles davon kannst du noch ändern.
pack_step_add_web|Do this in slot on a Mac or an Android phone. A browser isn’t a safe place for the key that protects your app.|Das machst du in slot auf einem Mac oder Android-Handy. Ein Browser ist kein sicherer Ort für den Schlüssel, der deine App schützt.
pack_step_add_next|One file that ends in .zip. Your page in the store stays as it is.|Eine Datei, die auf .zip endet. Deine Seite im Store bleibt, wie sie ist.
pack_copy|Copy message|Nachricht kopieren
pack_add|Add package|Paket hinzufügen
pack_again|Copy again|Noch mal kopieren
pack_copied|Copied. Now paste it where your AI is.|Kopiert. Füg es jetzt bei deiner KI ein.
pack_send|Send it to my computer|An meinen Computer schicken
pack_stuck|Something isn’t working|Etwas klappt nicht
pack_message|What the message says|Was in der Nachricht steht
pack_message_note|The package uses Zapstore’s own format, zapstore.yaml. Zapstore’s tool for developers can read it too.|Das Paket benutzt Zapstores eigenes Format, zapstore.yaml. Auch Zapstores Werkzeug für Entwickler kann es lesen.
pack_stuck_title|What’s wrong?|Woran hängt es?
pack_stuck_body|Choose what fits. slot copies a reply for your AI.|Wähl, was passt. slot kopiert eine Antwort für deine KI.
pack_stuck_apk|You only got an .apk? That’s fine too. Add it and fill in the rest in slot.|Du hast nur eine .apk bekommen? Auch gut. Füg sie hinzu und ergänze den Rest in slot.
stuck_build|My AI can’t build Android apps|Meine KI kann keine Android-Apps bauen
stuck_build_reply|Then set up the GitHub Actions workflow “Build Android app” that builds the package, as described in step 5. If the project isn’t on GitHub yet, help me with that first. Explain click by click how I start it and where I download the package.|Dann richte den GitHub-Actions-Workflow „Build Android app“ ein, der das Paket baut, wie in Schritt 5 beschrieben. Falls das Projekt noch nicht auf GitHub ist, hilf mir zuerst dabei. Erklär mir Klick für Klick, wie ich ihn starte und wo ich das Paket herunterlade.
stuck_error|There’s an error while building|Beim Bauen kommt ein Fehler
stuck_error_reply|The build failed. Read the complete error message, find the cause, fix it and build again. Don’t switch off checks just to make the error disappear. If it fails three times, tell me in plain words what is missing and what I can do.|Der Build ist fehlgeschlagen. Lies die ganze Fehlermeldung, finde die Ursache, behebe sie und bau noch einmal. Schalte keine Prüfungen ab, nur damit der Fehler verschwindet. Wenn es dreimal scheitert, sag mir in einfachen Worten, was fehlt und was ich tun kann.
stuck_key|It asks for a key or a password|Sie fragt nach einem Schlüssel oder Passwort
stuck_key_reply|If nobody uses the app yet, you need nothing from me: sign with the standard Android debug key, slot replaces it later. If people already use the app, tell me which key file you need and where it usually is. I won’t type its password into this chat, so read it from a local file that isn’t in Git.|Wenn noch niemand die App benutzt, brauchst du nichts von mir: Signiere mit dem normalen Android-Debug-Schlüssel, slot ersetzt ihn später. Wenn schon Leute die App benutzen, sag mir, welche Schlüsseldatei du brauchst und wo sie normalerweise liegt. Das Passwort tippe ich nicht in diesen Chat, lies es also aus einer lokalen Datei, die nicht in Git ist.
stuck_broken|The app doesn’t work on my phone|Die App läuft auf meinem Handy nicht richtig
stuck_broken_reply|The finished app doesn’t work properly on my phone. Ask me what I see. Then find the cause in the release version, not only in the development version, fix it, raise the build number and make the package again.|Die fertige App läuft auf meinem Handy nicht richtig. Frag mich, was ich sehe. Such dann die Ursache in der Release-Version und nicht nur in der Entwicklungsversion, behebe sie, erhöhe die Build-Nummer und mach das Paket noch einmal.
stuck_page|Texts or pictures are missing|Texte oder Bilder fehlen
stuck_page_reply|The package isn’t complete. Do step 6 again: write zapstore.yaml with name, summary, description and tags, and add icon.png and real screenshots. If you can’t take screenshots, tell me exactly which screens I should photograph and what to do with the pictures. Then make the ZIP again.|Das Paket ist nicht vollständig. Mach Schritt 6 noch einmal: Schreib zapstore.yaml mit Name, Kurztext, Beschreibung und Suchwörtern und leg icon.png und echte Screenshots dazu. Kannst du keine Screenshots machen, sag mir genau, welche Ansichten ich fotografieren soll und was ich mit den Bildern mache. Mach dann das ZIP noch einmal.
pack_has|In the package: %1$s|Im Paket: %1$s
pack_lacks|Not in it: %1$s. You can add that in the next steps.|Nicht dabei: %1$s. Das kannst du in den nächsten Schritten ergänzen.
pack_word_icon|icon|Icon
pack_word_text|description|Beschreibung
pack_word_picture|1 picture|1 Bild
pack_word_pictures|%1$s pictures|%1$s Bilder
pack_word_no_pictures|pictures|Bilder
pack_word_news|what’s new|Neuigkeiten
pack_filled|This comes from your package. Read it once, because it’s what people will see.|Das kommt aus deinem Paket. Lies es einmal durch, denn genau das sehen die Leute.
link_title|Open this page?|Diese Seite öffnen?
link_doubt_title|Look twice|Schau zweimal hin
link_open|Open|Öffnen
link_open_anyway|Open anyway|Trotzdem öffnen
link_leave|Don’t open|Nicht öffnen
link_copy|Copy the address|Adresse kopieren
link_never|Somebody wrote this link in a comment. slot and Zapstore never ask for your recovery file or a password.|Jemand hat diesen Link in einen Kommentar geschrieben. slot und Zapstore fragen nie nach deiner Sicherungsdatei oder einem Passwort.
link_disguised|The link says something else than where it goes.|Der Link verspricht etwas anderes, als er öffnet.
link_not_store|This isn’t Zapstore’s own site, even if it looks like it.|Das ist nicht die Seite von Zapstore, auch wenn es so aussieht.
link_letters|The address has unusual letters. It may imitate a site you know.|Die Adresse hat ungewöhnliche Buchstaben. Vielleicht ahmt sie eine bekannte Seite nach.
link_number|This is a bare number. Real sites have a name.|Das ist nur eine Nummer. Echte Seiten haben einen Namen.
link_download|This downloads a program or an archive. Open it only if you know and trust the person.|Hier wird ein Programm oder Archiv geladen. Öffne es nur, wenn du die Person kennst und ihr vertraust.
step_recovery_body|If this device ever breaks, you need two things: this file and its password.|Falls dieses Gerät kaputtgeht, brauchst du zwei Dinge: diese Datei und ihr Passwort.
recovery_yours|Write this down|Schreib das auf
recovery_write|On paper or in your password manager. slot can’t reset it.|Auf Papier oder in deinem Passwortmanager. slot kann es nicht zurücksetzen.
recovery_last|Now type the last four|Tippe jetzt die letzten vier
recovery_last_wrong|Those aren’t the last four. Look at what you wrote down.|Das sind nicht die letzten vier. Schau, was du aufgeschrieben hast.
recovery_own|I’d rather choose my own|Lieber selbst eins wählen
recovery_offered|Take slot’s password instead|Doch das Passwort von slot nehmen
recovery_simple|Too easy to guess. Try a few words that don’t belong together.|Zu leicht zu erraten. Nimm ein paar Wörter, die nicht zusammengehören.
recovery_same_password|The file gets the same password as before.|Die Datei bekommt dasselbe Passwort wie bisher.
recovery_renewing|Bringing your recovery file up to date|Deine Sicherungsdatei wird aktualisiert
recovery_renewed|Your recovery file is up to date again|Deine Sicherungsdatei ist wieder aktuell
recovery_nudge_title|Save your recovery file|Sichere deine Sicherungsdatei
recovery_nudge_body|slot made a new key for you, and it’s only on this device so far. If the device breaks, that app can never be updated again.|slot hat einen neuen Schlüssel für dich gemacht, und bisher liegt er nur auf diesem Gerät. Geht es kaputt, lässt sich die App nie wieder aktualisieren.
password_new|Choose a new password|Neues Passwort wählen
password_new_body|slot saves a new recovery file with it. Older files still open with the old password, so delete them afterwards.|slot sichert damit eine neue Datei. Ältere Dateien gehen noch mit dem alten Passwort auf. Lösch sie danach.
project_title|That’s a project folder|Das ist ein Projektordner
project_body|Files in there often end up in public, for example on GitHub. Nothing was saved. Choose another place, such as your cloud folder.|Dateien darin landen oft öffentlich, zum Beispiel auf GitHub. Es wurde nichts gespeichert. Wähle einen anderen Ort, etwa deinen Cloud-Ordner.
project_refused|Not saved: that’s a project folder, and those often end up in public.|Nicht gesichert: Das ist ein Projektordner, und die landen oft öffentlich.
copy_title|Where should the second one go?|Wohin mit der zweiten?
copy_body|So far the file is only on this device. If the device breaks, the file goes with it.|Bisher liegt die Datei nur auf diesem Gerät. Geht es kaputt, ist auch die Datei weg.
copy_body_loose|The first one is in a folder that gets tidied up now and then. And if this device breaks, it goes with it.|Die erste liegt in einem Ordner, der ab und zu aufgeräumt wird. Und geht dieses Gerät kaputt, ist sie weg.
copy_body_web|Your browser put the first one into the downloads. Those get tidied up, and devices break.|Dein Browser hat die erste in die Downloads gelegt. Die werden aufgeräumt, und Geräte gehen kaputt.
copy_cloud|Into my cloud|In meine Cloud
copy_stick|Onto a stick|Auf einen Stick
copy_never|Not into a chat, and not into your app’s project. Others could get hold of it there.|Nicht in einen Chat und nicht in das Projekt deiner App. Dort könnten andere darankommen.
copy_save|Save a copy|Kopie sichern
copy_moved|Done, the copy is there|Fertig, die Kopie liegt dort
copy_mine|There’s already one elsewhere|Woanders liegt schon eine
copy_later|Remind me later|Später erinnern
copy_done|Good. Your apps are safe now.|Gut. Deine Apps sind jetzt sicher.
copy_still|That’s still on this device|Das ist immer noch auf diesem Gerät
copy_still_body|Choose your cloud folder or a USB stick.|Wähle deinen Cloud-Ordner oder einen USB-Stick.
copy_nudge_body|Your recovery file is only on this device. If it breaks, the file is gone too, and your apps can’t be updated any more.|Deine Sicherungsdatei liegt nur auf diesem Gerät. Geht es kaputt, ist auch sie weg, und deine Apps lassen sich nicht mehr aktualisieren.
copy_nudge_action|Put a copy elsewhere|Kopie ablegen
safety|Keep your apps safe|Deine Apps absichern
safety_nothing|There’s nothing to save yet. As soon as slot makes a key for you, it will tell you.|Noch gibt es nichts zu sichern. Sobald slot einen Schlüssel für dich macht, sagt es dir Bescheid.
safety_only|Only on this device so far|Bisher nur auf diesem Gerät
safety_none|Nothing to save yet|Noch nichts zu sichern
safety_good|Your apps are safe|Deine Apps sind sicher
spot_cloud|In your cloud|In deiner Cloud
spot_stick|On a stick|Auf einem Stick
safety_copy|Second copy|Zweite Kopie
safety_copy_yes|You put one there|Hast du abgelegt
safety_copy_no|Not yet|Noch nicht
safety_try|Try your recovery file|Sicherungsdatei ausprobieren
safety_untried|Not yet|Noch nicht
safety_password|Show the password|Passwort zeigen
safety_password_body|Keep it on paper or in your password manager, but not right next to the file.|Bewahre es auf Papier oder im Passwortmanager auf, aber nicht direkt neben der Datei.
safety_renews|When something new comes along, slot updates this file by itself. Leave it where it is and don’t rename it.|Kommt etwas Neues dazu, aktualisiert slot diese Datei von selbst. Lass sie dort liegen und benenne sie nicht um.
safety_lost|Install slot on another one, choose “Open a recovery file” and type the password. Your apps and profiles are back.|Installiere slot auf einem anderen, wähle „Sicherungsdatei öffnen“ und tippe das Passwort. Deine Apps und Profile sind wieder da.
safety_gone|As long as this device works, just save a new one. If both are gone, nobody can help, not even slot or Zapstore: phones accept an update only with the same seal, and only you had it.|Solange dieses Gerät läuft, sichere einfach eine neue. Ist beides weg, kann niemand helfen, auch slot und Zapstore nicht: Handys nehmen Updates nur mit demselben Siegel an, und das hattest nur du.
safety_nobody|Only you. slot and Zapstore never ask for the file or its password. Whoever does wants to take over your app.|Nur du. slot und Zapstore fragen nie nach der Datei oder ihrem Passwort. Wer es tut, will deine App übernehmen.
safety_ai|Don’t give it to an AI either, and don’t put it into your app’s project or on GitHub.|Gib sie auch keiner KI, und leg sie nicht in das Projekt deiner App oder auf GitHub.
safety_signer|No. %1$s lives in a signer app. Back it up there.|Nein. %1$s liegt in einer Signier-App. Sichere es dort.
safety_web|Then your profile is gone from it. The recovery file brings it back.|Dann ist dein Profil dort weg. Die Sicherungsdatei bringt es zurück.
try_body|Do what you would do on a new device: find the file and type its password. Nothing changes here.|Mach, was du auf einem neuen Gerät tun würdest: Such die Datei und tippe ihr Passwort. Hier ändert sich nichts.
try_action|Try it|Ausprobieren
try_no_file|I can’t find it|Ich finde sie nicht
try_no_password|I don’t know the password any more|Ich weiß das Passwort nicht mehr
try_good_title|Everything comes back|Alles kommt zurück
try_good_body|This is what you’d get on a new device. Put the file back where it was.|Das bekämst du auf einem neuen Gerät. Leg die Datei wieder dorthin, wo sie war.
try_old_title|This is an older file|Das ist eine ältere Datei
try_old_body|It opens, but the key for %1$s is missing. Save a new file and use that one from now on.|Sie geht auf, aber der Schlüssel für %1$s fehlt. Sichere eine neue Datei und nimm ab jetzt diese.
try_nudge_title|Would you still find your recovery file?|Würdest du deine Sicherungsdatei noch finden?
try_nudge_body|Try it once while everything is fine. Anything missing can still be put right now.|Probier sie einmal aus, solange alles in Ordnung ist. Was fehlt, lässt sich jetzt noch richten.
recovery_last_right|That’s right. Now save the file.|Stimmt. Jetzt noch die Datei sichern.
copy_cloud_note|iCloud, Google Drive, Dropbox|iCloud, Google Drive, Dropbox
copy_stick_note|Plug it in first|Steck ihn zuerst ein
copy_move_cloud|Drag “%1$s” from your downloads into your cloud folder.|Zieh „%1$s“ aus den Downloads in deinen Cloud-Ordner.
copy_move_stick|Drag “%1$s” from your downloads onto the stick.|Zieh „%1$s“ aus den Downloads auf den Stick.
watch_unsaved|Your apps aren’t safe yet|Deine Apps sind noch nicht sicher
watch_outdated|Your file is missing a key|Deiner Datei fehlt ein Schlüssel
watch_outdated_body|slot made a new key since you saved it. Save the file again, and it’s complete.|Seit dem Sichern hat slot einen neuen Schlüssel gemacht. Sichere die Datei noch einmal, dann ist sie vollständig.
watch_here|Only one step left|Nur noch ein Schritt
watch_safe|Even if this device breaks tomorrow, you get everything back.|Selbst wenn dieses Gerät morgen kaputtgeht, bekommst du alles zurück.
watch_safe_untried|Even if this device breaks tomorrow. Want to see that it really works?|Selbst wenn dieses Gerät morgen kaputtgeht. Willst du sehen, dass es wirklich klappt?
safety_tested|Tried out|Ausprobiert
ask_broken|What if this device breaks?|Was, wenn dieses Gerät kaputtgeht?
ask_gone|What if I lose the file?|Was, wenn ich die Datei verliere?
ask_who|Who may have it?|Wer darf sie haben?
ask_forgot|What if I forget the password?|Was, wenn ich das Passwort vergesse?
ask_forgot_answer|This device still knows it and shows it to you here. On a new device, nobody can. So write it down.|Dieses Gerät kennt es noch und zeigt es dir hier. Auf einem neuen kann das niemand. Schreib es also auf.
ask_signer|Is %1$s in there too?|Ist %1$s auch dabei?
ask_web|What if I clear my browser?|Was, wenn ich meinen Browser leere?
try_profiles|With it: %1$s|Dazu: %1$s
link_says|It says|Da steht
link_leads|It leads to|Es führt zu
stamp_store|Zapstore’s own|Von Zapstore
stamp_not_store|Not Zapstore|Nicht Zapstore
stamp_letters|Odd letters|Fremde Buchstaben
stamp_disguised|Says something else|Vorgetäuscht
stamp_number|Only a number|Nur eine Nummer
stamp_download|A download|Ein Download
key_leaves_go|Take it out anyway|Trotzdem herausnehmen
key_leaves_file|I only want to be safe|Ich will nur abgesichert sein
key_leaves_who|Whoever has it can act as you. Nobody who really wants to help will ever ask for it.|Wer es hat, kann in deinem Namen handeln. Niemand, der wirklich helfen will, fragt danach.
key_leaves_seal|You only need this if another tool, such as Android Studio, should sign your app. Your recovery file already holds the seal.|Das brauchst du nur, wenn ein anderes Werkzeug wie Android Studio deine App signieren soll. Deine Sicherungsdatei enthält das Siegel schon.
key_leaves_profile|You only need this to use the profile in another app. Your recovery file already holds it.|Das brauchst du nur, um das Profil in einer anderen App zu nutzen. Deine Sicherungsdatei enthält es schon.
ownership_body|Only this seal can update your app. Phones refuse every other one.|Nur dieses Siegel kann deine App aktualisieren. Handys lehnen jedes andere ab.
export_key_body|You get a standard .p12 file. Choose a password for it and keep both apart.|Du bekommst eine übliche .p12-Datei. Wähle ein Passwort dafür und bewahre beides getrennt auf.
profile_remove_saved|Your recovery file can bring this profile back.|Deine Sicherungsdatei kann dieses Profil zurückbringen.
profile_remove_signer|It stays in your signer app. You can connect it again at any time.|Es bleibt in deiner Signier-App. Du kannst es jederzeit wieder verbinden.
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
