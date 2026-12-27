# EinsKomma

Eine Noten-App für die Oberstufe — native Android-App (Kotlin + Jetpack Compose) und Web-Version, beide im selben Repo — als Alternative zu etablierten Noten-Apps wie Notan.

Das Besondere: **Untis-Support.** Du meldest dich per QR-Code (oder manuell) mit deinem Untis-Konto an, Fächer und Lehrer werden automatisch importiert und du wählst direkt danach deine Klasse. Danach rechnet die App Noten und Schnitt pro Fach und Halbjahr — standardmäßig alles lokal auf dem Gerät.

**Website & Download:** https://einskomma.netlify.app — APK direkt von der Website laden, ohne Umweg über GitHub.

## Features

- **Untis-Login per QR-Code** (ML-Kit-Scanner) oder manuell; automatischer Import von Fächern und Lehrern
- **Halbjahr 1 / Halbjahr 2 / Ende** strikt getrennt
- **Schriftlich & mündlich getrennt**, je max. 2 Noten, einstellbare Gewichtung pro Halbjahr per Slider
- **Overrides** pro Note und Endnoten-Setzung auf dem Ende-Screen; Override-Note zeigt die berechnete Note in Klammern
- **Jahresschnitt** über beide Halbjahre, Leistungskurse mit einstellbarer Fach-Gewichtung
- **Mehrere Jahrgänge** (5–13): Jahres-Dropdown zum Wechseln, Wischen wechselt das Halbjahr
- **Sortierung** der Fächer, Einstellung bleibt gespeichert
- **Kontextmenü** per Long-Press auf ein Fach (Schnellaktionen, Fach-Icon)
- **Widgets** (Schnitt + Noten), **PDF-Export**, **eigene Fächer-Icons** mit Auto-Vorschlag nach Fachname
- **Dark Mode** nach System-Einstellung, Notenfarbe verläuft rot→gelb→grün mit dem Wert
- **Android + Web synchronisiert** über optionalen App-Login (E-Mail + Passwort, Supabase-Backend); Passwörter werden maskiert eingegeben

## Screenshots

Dark Mode mit Beispieldaten (siehe [`example_noten.json`](example_noten.json)):

![Übersicht Halbjahr 1 mit Fächern und Schnitt](docs/screenshots/home.png)
![Fach-Detail: Noten, Gewichtung, Override](docs/screenshots/subject.png)
![Ende: Jahresschnitt über beide Halbjahre](docs/screenshots/ende.png)
![Jahrgangs-Dropdown: 5-13](docs/screenshots/years.png)

## Datenschutz

Noten, Fächer und Untis-Session liegen standardmäßig lokal auf dem Gerät bzw. im Browser-Speicher. Mit optionalem App-Login (E-Mail + Passwort) werden die Noten zusätzlich in Supabase gespeichert und zwischen Android und Web synchronisiert. Die App spricht ausschließlich die Untis-API deiner Schule an, sobald du dich einloggst.

## Lizenz

[CC BY-NC 4.0](LICENSE) — du darfst die App modifizieren und weitergeben, auch kommerziell genutzte Derivate sind ausgeschlossen (NonCommercial).

## Build

```bash
./gradlew assembleDebug        # APK unter app/build/outputs/apk/debug/
./gradlew testDebugUnitTest    # Unit-Tests für Notenberechnung
```

Benötigt JDK 17+ und Android-SDK. Die Web-Version (`web/app/index.html`, Single-File-HTML) läuft direkt im Browser ohne Build. Unter `ios/` liegt ein rudimentärer iOS-Port (Xcode-Projekt), ohne Release-Anspruch.

## Technik

- Kotlin, Jetpack Compose, Material 3
- Untis-Anbindung nach dem Protokoll von BetterUntis (jsonrpc_intern, TOTP für 2FA)
- Speicherung als JSON im app-internen Storage
