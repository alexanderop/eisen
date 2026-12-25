# Workout finden

Konzept für Android ab 42e99bb. [Demo öffnen](wod-ideas-ux.html). Keine Änderung am App-Code. Die Demo zeigt den Ausschnitt Training → WODs. Suche, Benchmarks und manuelles Erstellen bleiben in der App erhalten. Kein eigener Heute-Baustein, da erst die gewählte Einheit für Heute relevant ist.

## Vergleich

- [SmartWOD](https://smartwod.app/wod-generator) führt von der Gerätewahl über den Vorschlag zum Timer. Der [Hersteller-Screenshot](https://smartwod.app/assets/img/screens-generator-1200.webp) zeigt „Surprise me“ und „Start workout“. Die Gewichtung ist unbekannt.
- [The WOD Generator](https://www.thewodgenerator.com/) bietet Kategorien und Ausrüstungsfilter, [die App](https://apps.apple.com/us/app/the-wod-generator-workout/id964854703) auch Favoriten. Bei Eisen soll eine bearbeitbare Kopie entstehen.
- [WOD Shuffle](https://www.wodshuffleapp.com/) bietet erneutes Mischen und Schütteln zum Rückgängigmachen. Sichtbares Zurück macht diese Funktion leichter auffindbar. Das ist eine Hypothese.

## Befunde und Entwurf

Android-Quellen unter apps/android/app/src/main/kotlin/io/github/alexanderop/eisen. Orientierung an docs/brainstorm/train-page-ux.html und den WOD-Screentests.

1. feature/timer/wod/ui/WodScreens.kt ab Zeile 474 beendet die Liste bei aktiver Suche vor den eigenen WODs. Einstieg vor den Suchergebnissen platzieren. Nach Speichern das Ergebnis direkt öffnen.
2. core/Exercises.kt Zeilen 15–19, 71, 99, 107, 136 beschreibt die Gewichtsart. Jede Ausführung braucht zusätzlich erforderliche Geräte, Anzahl, Bewegung, Schwierigkeitsstufe und passende Formate. Fehlende Zuordnungen ausschließen. „Kettlebell + Bodyweight“ verlangt beides. Die Angabe verfügbarer Geräte allein erzwingt deren Einsatz nicht.
3. feature/timer/wod/Wod.kt definiert For Time, AMRAP, EMOM und Tabata. Erst das Format wählen, dann kompatible Übungsplätze besetzen. Für EMOM die Summe der geschätzten Arbeitszeiten plus Wechsel unter der Intervalllänge mit Pausenreserve halten. Für For Time die Rundenzahl aus dem Zeitbudget abschätzen. Annahmen vor Freigabe mit realen Durchläufen kalibrieren. Keine automatischen Gewichtsvorgaben.
4. Die Demo bewertet Kombinationen aus zehn Übungen mit unterschiedlichen Bewegungsmustern und zieht Punkte für Überschneidungen mit den letzten sechs Vorschlägen ab. Zeiten und Mengen sind Beispiele. Für Android die besten gültigen Kombinationen gewichtet ziehen, reproduzierbar per Seed. Wenn alle ausgeschöpft sind, „Noch einmal mischen“ oder „Filter ändern“ anbieten. Niemals Geräte hinzufügen. Bei Behalten bleibt die Übung, die Menge kann sich mit dem Format ändern.
5. app/elm/UpdateWod.kt sucht beim Start bekannte IDs. Ungespeicherte Ideen als unveränderliche Kopie an den Lauf übergeben. Speichern vergibt einmalig eine eigene ID und übernimmt Übungen, Reihenfolge, Zeit, Lasten und Mengen. Unabhängig vom bestehenden Builder-Entwurf halten. Erfolg, Abbruch und Wiederanlauf separat testen.

## Prüfung und offene Aufgaben

Chromium mit 320 und 390 Pixel Breite. Auswahl, Behalten, neu mischen, zurück, Abbruch, benennen, speichern, erneut öffnen und Startvorschau durchlaufen. 200 generierte Vorschläge auf Gerätefokus und Modus geprüft. Keine Laufzeitprüfung der Android-App, keine menschlichen Tests. Demo-Speicher gilt bis zum Neuladen. Für Android zusätzlich Prozessneustart, doppelte Eingabe, große Schrift, TalkBack und einen bestehenden Entwurf bei aktiver Suche prüfen.

- Du hast zwölf Minuten, eine Kettlebell und freien Boden. Finde ein Training mit und ohne Gewicht.
- Die erste Idee war besser. Wie kommst du wieder zu ihr?
- Du möchtest das Training am Wochenende wiederholen. Was erwartest du morgen in der App?
