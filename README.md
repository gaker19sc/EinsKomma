# EinsKomma

Eine native Android-Notenapp (Kotlin + Jetpack Compose) für die Oberstufe — als Alternative zu etablierten Noten-Apps wie Notan.

Das Besondere: **Untis-Support.** Du meldest dich per QR-Code (oder manuell) mit deinem Untis-Konto an, und Fächer, Lehrer, Kurse und Leistungskurse werden automatisch importiert. Danach rechnet die App Noten und Schnitt pro Fach und Halbjahr — alles lokal auf dem Gerät.

**Website & Download:** https://einskomma.netlify.app — APK direkt von der Website laden, ohne Umweg über GitHub.

## Features

- **Untis-Login per QR-Code** (ML-Kit-Scanner) oder manuell; automatischer Import von Fächern, Lehrern und Kursarten (Grundkurs/Leistungskurs)
- **Zwei Notenskalen**: 1–15 Punkte (Oberstufe) und 1–6 Noten (Mittel-/Unterstufe); Schnitt wird ungerundet in Noten angezeigt
- **Halbjahr 1 / Halbjahr 2 / Ende** strikt getrennt; der App merkt sich das aktive Halbjahr
- **Schriftlich & mündlich getrennt**, je max. 2 Noten, einstellbare Gewichtung pro Halbjahr per Slider
- **Overrides** pro Note und Endnote-Setzung auf dem Ende-Screen; Override-Note zeigt die berechnete Note in Klammern
- **Jahresschnitt** über beide Halbjahre, Leistungskurse mit einstellbarer Fach-Gewichtung
- **Widgets** (Schnitt + Noten), **PDF-Export**, **eigene Fächer-Icons** mit Auto-Vorschlag nach Fachname
- **Dark Mode** nach System-Einstellung, Notenfarbe verläuft rot→gelb→grün mit dem Wert

## Screenshots

Dark Mode mit Beispieldaten (siehe [`example_noten.json`](example_noten.json)):

![Übersicht Halbjahr 1 mit Fächern und Schnitt](docs/screenshots/home.png)
![Fach-Detail: Noten, Gewichtung, Override](docs/screenshots/subject.png)
![Ende: Jahresschnitt über beide Halbjahre](docs/screenshots/ende.png)
![Jahres-Dropdown: 11/12/13](docs/screenshots/years.png)

## Datenschutz

Alle Daten (Fächer, Noten, Untis-Session) liegen ausschließlich lokal auf dem Gerät. Es gibt keinen eigenen Server und kein Konto. Die App spricht ausschließlich die Untis-API deiner Schule an, sobald du dich einloggst.

## Build

```bash
./gradlew assembleDebug        # APK unter app/build/outputs/apk/debug/
./gradlew testDebugUnitTest    # Unit-Tests für Notenberechnung
```

Benötigt JDK 17+ und Android-SDK.

## Technik

- Kotlin, Jetpack Compose, Material 3
- Untis-Anbindung nach dem Protokoll von BetterUntis (jsonrpc_intern, TOTP für 2FA)
- Speicherung als JSON in app-interne storage