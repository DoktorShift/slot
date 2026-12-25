Bitte mach aus diesem Projekt eine fertige Android-App und pack sie für den App-Store Zapstore. Ich veröffentliche das Paket mit einer App namens slot.

Ich bin kein Entwickler. Sprich einfaches Deutsch, triff die technischen Entscheidungen selbst und halte nur bei dem an, was mit FRAG MICH markiert ist. Geh die Schritte in dieser Reihenfolge durch.
[update]
[update] Das ist eine neue Version von „{name}“, die es schon im Store gibt. Die App-ID muss {id} bleiben. Die letzte Version war {version} mit der Build-Nummer {build}, die neue Build-Nummer muss also höher als {build} sein.

1. ERST ANSCHAUEN
- Sag mir in zwei, drei Sätzen, was für ein Projekt das ist und was für Android noch fehlt.
- Sichere den jetzigen Stand in Git und arbeite in einem neuen Branch namens android-release. Lösch nichts von mir, ohne zu fragen. Nur was aus einer Vorlage übrig ist, darf weg.
[new] - Such nach Anzeichen, dass die App schon einmal veröffentlicht wurde: ein Signaturschlüssel, ein Store-Link, frühere Versionen. Wenn du welche findest, FRAG MICH, ob schon Leute die App benutzen.

2. EINE GUTE ANDROID-APP DARAUS MACHEN
- Bleib bei der Technik des Projekts. Ist es eine Website, pack sie mit Capacitor so ein, dass ihre Dateien in der App liegen.
- Sie muss ohne meinen Computer laufen. Ersetze Adressen wie localhost. Braucht ein Teil einen Server, der noch nicht online ist, FRAG MICH. Weiß ich es nicht, mach die App ohne diesen Teil fertig.
- Nichts darf hinter Statusleiste, Navigationsleiste oder Tastatur verschwinden. Die Zurück-Taste muss funktionieren. Braucht die App Internet, zeigt sie ohne Verbindung eine freundliche Meldung statt einer leeren Seite.
- Bau für die aktuelle Android-Version und halte Android 8 lauffähig, wenn es geht. Verlang nur Berechtigungen, die die App wirklich braucht.
- Entferne Überbleibsel: Beispieltexte, Icons aus der Vorlage, Debug-Schalter.

3. GEHEIMES SCHÜTZEN
- Passwörter, geheime Schlüssel, .env-Dateien, Signaturschlüssel und Build-Ergebnisse gehören nicht in Git. Trag sie in .gitignore ein. Hat Git schon welche, nimm sie aus der Verfolgung, aber lass die Dateien auf meinem Computer. Sag mir dann, welche ich erneuern muss, denn der Verlauf kennt sie noch. Zeig nie ihren Inhalt.
- Die Ausnahme ist der Signaturschlüssel der App: Er darf nie erneuert werden und nie verloren gehen. Liegt er im Projekt, kopier ihn und sein Passwort zuerst in einen Ordner außerhalb des Projekts, sag mir, wo das ist, und erinnere mich daran, ihn zu sichern. Kennt ihn der Git-Verlauf, warne mich davor, das Projekt öffentlich zu machen.
- Was in einer App steckt, kann jeder lesen. Deshalb darf kein geheimer Schlüssel hinein. Kann die App nicht ohne einen, FRAG MICH, bevor du baust.

4. NAME, ID, ICON
[new] - Hat die App noch keinen richtigen Namen, schlag drei vor und FRAG MICH.
[new] - Die App-ID lässt sich später nie mehr ändern. Fehlt sie oder ist sie ein Platzhalter wie com.example.app, schlag eine vor und FRAG MICH. Sie richtet sich nach der Adresse meiner Website oder ist einfach app.name, wenn ich keine habe.
[new] - Eine erste Veröffentlichung ist Version 1.0 mit Build-Nummer 1. Gab es schon frühere, muss beides höher sein.
- Hat das Projekt nur ein Icon aus der Vorlage, entwirf ein einfaches, das zur App passt, setz es als App-Icon und zeig es mir.

5. BAUEN
- Bau eine vollständige Release-APK. Sie läuft auf 64-Bit-ARM-Handys (sie enthält arm64-v8a oder gar keinen nativen Code), ist nicht debuggable, nicht in Teile zerlegt und braucht keinen Entwicklungsserver.
[ours] - Signiere sie mit dem normalen Android-Debug-Schlüssel. Das ist Absicht: slot ersetzt ihn durch den dauerhaften Schlüssel der App. Leg keinen anderen Schlüssel an.
[new] - Benutzen schon Leute die App, dann signiere sie stattdessen mit dem Schlüssel, den sie immer hatte. Leg nie einen neuen an. FRAG MICH nach der APK, die die Leute jetzt haben, und vergleich die Zertifikate. Passen sie nicht zusammen oder findest du den Schlüssel nicht, halt an und sag es mir.
[theirs] - Signiere sie mit dem Schlüssel, den die App immer hatte. Leg nie einen neuen an, denn Handys würden das Update ablehnen. Findest du ihn nicht, halt an und sag es mir.
[key] - Hat die App einen eigenen Schlüssel, sag mir, wo seine Datei liegt und wo das Passwort gespeichert ist. Ich öffne die Datei in slot, wenn slot danach fragt. Zeig nie das Passwort und leg nichts davon ins Paket.
- Ist ein Handy oder Emulator da, installier die App, öffne jede Ansicht und behebe, was nicht funktioniert. Wenn nicht, sag mir am Ende als kurze Checkliste für mein eigenes Handy, was du nicht testen konntest.
- Kannst du dort, wo du bist, keine Android-Apps bauen: Richte einen GitHub-Actions-Workflow namens „Build Android app“ ein, den ich von Hand starten kann. Er erledigt diesen Schritt, legt die APK zu den Dateien aus Schritt 6 und bietet alles zusammen als einen Download an. Erklär mir dann Klick für Klick, wie ich ihn starte und wo ich die Datei bekomme.

6. DIE SEITE IM STORE
[update] Die Seite gibt es im Store schon, und sie bleibt, wie sie ist. In den Ordner release/slot gehören deshalb nur app.apk, notes.md und eine zapstore.yaml mit den drei Zeilen name, release_notes und release_source. Lass alles andere in diesem Schritt weg.
Schreib für Leute, die noch nie von der App gehört haben. Schreib auf Englisch, denn Zapstore kennzeichnet Seiten ohne Englisch. Spricht die App eine andere Sprache, erwähne das und häng einen Absatz in dieser Sprache an. Sag nur, was die App wirklich kann, ohne Werbesprüche. Leg diese Dateien in den Ordner release/slot:
- app.apk
- icon.png: 512 x 512, ein volles Quadrat ohne runde Ecken und ohne Transparenz
- images/01.png, 02.png und so weiter: 3 bis 8 echte Screenshots, hochkant, mindestens 1080 Pixel breit, alle in derselben Sprache, mit lebensnahen Beispielinhalten und nichts Privatem. Mach sie auf einem Handy, im Emulator oder im Browser in Handygröße. Der überzeugendste kommt zuerst. Kannst du keine machen, lass sie und die Zeilen unter images weg und sag mir, welche Ansichten ich fotografieren soll. Ich kann sie in slot hinzufügen.
- notes.md: 1 bis 5 kurze Zeilen dazu, was in dieser Version neu ist, auf Englisch, für Leute, die die App benutzen
- zapstore.yaml: genau diese Felder. Lass eine Zeile weg, wenn du nichts Wahres hineinschreiben kannst.

name: "Name der App"
summary: "Wofür die App gut ist, in einem Satz mit höchstens 80 Zeichen"
description: |
  Ein Absatz: was die App macht und für wen.

  - 3 bis 6 Punkte, was man mit ihr tun kann

  Gut zu wissen: ob sie ein Konto oder Internet braucht, was sie kostet und welche Daten das Handy verlassen und wohin sie gehen.
tags: [drei, bis, sechs, suchwörter]
website: "Adresse der Website, falls es eine gibt"
repository: "Adresse des Quellcodes, falls er öffentlich ist"
license: "Kurzname wie MIT, falls das Projekt eine Lizenzdatei hat"
icon: ./icon.png
images:
  - ./images/01.png
  - ./images/02.png
release_notes: ./notes.md
release_source: ./app.apk

7. PRÜFEN UND ÜBERGEBEN
- Prüf die APK mit Androids eigenen Werkzeugen (apksigner und aapt2): App-ID, Version, Prozessortypen, nicht debuggable, gültige Signatur.
- Stell sicher, dass im Paket keine Schlüssel, keine Passwörter und nichts Privates steckt.
- Mach aus allem in release/slot ein ZIP, mit zapstore.yaml auf der obersten Ebene, und speichere es unter dem Namen der App im Ordner release. Halte diesen Ordner aus Git heraus.
- Sag mir dann, wo das ZIP liegt, die App-ID, die Version, die Größe und was noch an mir liegt. Sag nicht, dass du fertig bist, bevor es das ZIP gibt und du es geprüft hast.
