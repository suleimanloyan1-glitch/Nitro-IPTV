# Nitro IPTV – Android-Prototyp (Galaxy S23)

## Enthalten
- Xtream Codes API-Anmeldung
- Live-TV-Liste und Videowiedergabe (Media3/ExoPlayer)
- VOD-/Filmliste und Wiedergabe
- Serienliste und Episodenabruf
- Favoriten während der laufenden App-Sitzung
- kurzer EPG-Abruf für ausgewählte Live-Sender
- dunkles Nitro-Design

## APK ohne eigenen PC über GitHub Actions bauen
1. Auf dem Handy im Browser GitHub öffnen und ein neues leeres Repository erstellen.
2. ZIP entpacken (z.B. mit „Eigene Dateien“). Die enthaltenen Projektdateien in das Repository hochladen. Wichtig: auch den Ordner `.github/workflows` samt `android.yml` hochladen.
3. Im GitHub-Repository den Reiter **Actions** öffnen.
4. Den Workflow **Build Nitro IPTV APK** auswählen und **Run workflow** drücken.
5. Nach erfolgreichem Lauf den Eintrag öffnen und unter **Artifacts** `NitroIPTV-debug` herunterladen.
6. ZIP des Artifacts entpacken und `app-debug.apk` auf dem Galaxy S23 installieren. Android kann nach Erlaubnis für Installationen aus dieser Quelle fragen.

## Noch nicht fertig / Einschränkungen
- Dies ist ein Prototyp-Quellcode, keine geprüfte oder signierte Play-Store-App.
- Favoriten werden nicht dauerhaft gespeichert.
- Serien werden als einfache Episodenliste angezeigt; Staffelüberschriften können je nach Server variieren.
- EPG hängt von den Daten des IPTV-Servers ab.
- Sender-/Film-Kategorien, Suche, Logos und Fehlerbehandlung können weiter verbessert werden.
- Einige IPTV-Server verwenden abweichende Xtream-API-Implementierungen; Kompatibilität ist nicht garantiert.

## Sicherheit
Die App sendet Serveradresse, Benutzername und Passwort an den vom Nutzer eingetragenen IPTV-Server. Zugangsdaten werden in dieser Version nicht dauerhaft gespeichert. HTTPS wird empfohlen. Nur Inhalte abspielen, zu deren Nutzung du berechtigt bist.
