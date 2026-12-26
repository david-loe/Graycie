# Graycie lokal betreiben

Umsetzung für `1.3.0+david-loe.2` auf Basis von `2bb9943`. Die Häkchen kennzeichnen Änderungen im Projekt. Die [Geräteprüfungen](TESTING.md#privacy-regression-checks) und der signierte GitHub-Release stehen aus.

## 1. App-Nutzung privat halten

- [x] In `ManagerController` die zuletzt erkannte App nur im Arbeitsspeicher halten. Den alten Schlüssel `lastRecognisedPackage` beim ersten Start nach dem Update gezielt löschen. App-Auswahl, laufende Pause und die gesicherte Farbkorrektur müssen einen Neustart überstehen. Keine Schreibvorgänge auslösen, wenn sich nur das Vordergrundpaket ändert.
- [x] In `ForegroundAccessibilityService` die Debug-Ausgabe mit Fensterpaketen und die zweite Fensterabfrage entfernen. Wie in SiteLimiters `PrivacyLog` bei Bedarf nur feste Ereignisnamen verwenden. Keine Paketnamen, Suchtexte, Fensterdaten oder Fehlermeldungen aus fremden Apps protokollieren.
- [x] In `SnoozeCoordinator` und `SnoozeNotificationManager` den Paketnamen aus der Benachrichtigungsschnittstelle entfernen. Die pausierte App nur innerhalb von Graycie anzeigen. Den Hinweis mit [setLocalOnly](https://developer.android.com/reference/android/app/Notification.Builder#setLocalOnly(boolean)) gegen Spiegelung kennzeichnen und auf dem Sperrbildschirm ausblenden. Der Hinweis allein garantiert keine Vertraulichkeit.
- [x] Für die Aktion zum Reaktivieren der Bedienungshilfe ab Android 12 [Entsperrung verlangen](https://developer.android.com/reference/androidx/core/app/NotificationCompat.Action.Builder#setAuthenticationRequired(boolean)). Auf älteren Geräten bei gesperrtem Bildschirm die Aktion im privaten Empfänger ablehnen und die Wiederaufnahme nach dem Entsperren ermöglichen. Ein Tipp auf den Meldungstext öffnet weiterhin nur Graycie.

**Abnahme** — Mit erfundenen Testpaketen zwischen zwei Apps gleicher Farbregel wechseln. Weder im privaten Speicher noch in Graycies Logs darf der zuletzt erkannte Paketname neu auftauchen. Eine konfigurierte Auswahl darf gespeichert bleiben. Upgrade während einer Pause, Neustart, gesperrtes Gerät, abgelehnte Benachrichtigungen und Wiederaufnahme bei geschlossener App testen.

## 2. Fensterzugriff an die aktive Funktion koppeln

SiteLimiter setzt den [Paketfilter des Dienstes](https://developer.android.com/reference/android/accessibilityservice/AccessibilityServiceInfo#packageNames) bei Änderungen der Browserauswahl neu. Für Graycie eignet sich das bei alleiniger Auto-Pause. Bei aktiver Farbregel muss Graycie auch das Verlassen einer ausgewählten App erkennen.

| Zustand | Verarbeitung in Graycie | Nachweis |
|---|---|---|
| Graustufen aus, keine Auto-Pause konfiguriert | Fensterereignisse abbestellen, ausstehende Prüfungen stoppen, flüchtige Paketdaten löschen | Kein Zugriff auf Fenster oder deren Wurzelknoten nach dem Abschalten |
| Graustufen aus, Auto-Pause konfiguriert | Nur Fensterzustandswechsel ausgewählter Pakete empfangen. Ereignispaket lokal prüfen, keine Fensterliste abrufen | Nur konfigurierte Apps lösen eine Pause aus. Die Farbkorrektur bleibt unverändert |
| Graustufen an | Bisherige Erkennung mit Fenstermerkmalen und Paketnamen beibehalten. Keine Texte, Titel oder Gesten auswerten | Beide Farbregeln funktionieren auch beim Wechsel zu einer nicht ausgewählten App, auf dem Startbildschirm, im geteilten Bildschirm und bei Bild-in-Bild |

- [x] In `ForegroundAccessibilityService` die drei Zustände beim Verbinden und bei Änderungen der Einstellungen anwenden. Vor jeder verzögerten Prüfung den Zustand kontrollieren. Beim Einschalten die aktuelle Situation neu ermitteln. Die Wiederherstellung der Farbkorrektur bleibt unabhängig davon möglich.
- [x] Den App-Katalog im Dienst nur für aktive Farbregeln aktualisieren. In `ManagerViewModel` Namen und Icons erst für die Auswahllisten laden. Auf der Startseite während einer Pause nur das betroffene Label auflösen.
- [x] `SPEC.md` mit `SnoozeCoordinatorTest` und der Oberfläche abgleichen. Derzeit beschreibt die Spezifikation Auto-Pause nur bei eingeschalteten Graustufen. Die Tests erlauben sie auch bei ausgeschalteten Graustufen. Dieses Verhalten beibehalten und im Setup erklären, welche Fenstermerkmale tatsächlich verarbeitet werden.

## 3. Indirekte Übertragungswege schließen

- [x] In `ManagerScreen` den Autor als Text erhalten und die Browseraktion entfernen. Den zugehörigen Compose-Test und `docs/TESTING.md` anpassen. Kopieren bleibt eine bewusste Aktion für den festen ADB-Befehl. „Open safely“ startet die gewählte App ohne Nutzungsdaten.
- [x] Den automatischen [Emoji-Schriftabruf](https://developer.android.com/reference/androidx/emoji2/text/DefaultEmojiCompatConfig) im zusammengeführten Manifest deaktivieren. Systemschrift und mitgelieferte Fonts verwenden. Die übrigen AndroidX-Initialisierungen erhalten. Darstellung von App-Namen mit Emoji auf älteren Geräten prüfen.
- [x] `allowBackup=false` und `fullBackupContent=false` beibehalten. In `data_extraction_rules.xml` wie bei SiteLimiter alle neun Speicherbereiche für Cloud-Backup und Gerätewechsel explizit ausschließen, insbesondere `sharedpref` und `device_sharedpref`. Die [Android-Backupregeln](https://developer.android.com/identity/data/autobackup) im gebauten APK prüfen.

## 4. Vor jeder Veröffentlichung prüfen

- [x] In beiden GitHub-Workflows das verpackte Manifest von Debug und Release auslesen. Unerwartete Berechtigungen einschließlich `INTERNET`, neue exportierte Komponenten und eine erneut aktive Emoji-Initialisierung müssen die Prüfung fehlschlagen lassen. Den Prüfer mit einer absichtlich abweichenden Testdatei testen.
- [x] Wie SiteLimiter Tests und Signierung trennen, den Release-Commit gegen den Hauptzweig prüfen und eine SHA-256-Datei zur signierten APK veröffentlichen. Paketkennung und Signaturschlüssel beibehalten. In `docs/TESTING.md` die Gradle-Aufrufe berichtigen, da der Wrapper im Projekt fehlt.
- [ ] Auf dem Pixel 8a mit synthetischen Testdaten Kaltstart, App-Wechsel, Pause, Neustart und Wiederaufnahme offline testen. Zusätzlich bei bestehender Verbindung den Verkehr der App-UID und separat ausgelöste Browser- und Systemaktionen prüfen. Für den Sperrbildschirm auch ein Gerät oder einen Emulator unter Android 12 testen.

## Installation und Grenzen

Die [Play-Protect-Warnung beim Browserdownload](https://developers.google.com/android/play-protect/warning-dev-guidance?hl=de) separat dokumentieren. Beide Apps deklarieren einen Bedienungshilfedienst. Die unterschiedliche Scanentscheidung lässt sich aus den Manifesten allein nicht erklären. Die Änderungen garantieren keine Freigabe. Bei fortbestehender Sperre die signierte Version und die Funktionsbeschreibung für einen Einspruch vorbereiten.

Die automatische Farbsteuerung bleibt erhalten. Ein rein manueller Modus ohne Bedienungshilfedienst wäre eine eigene Produktentscheidung und würde die automatische App-Erkennung sowie Auto-Pause verlieren.
