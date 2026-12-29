# Ausrüstung und Charakter

Unter **Charakter** stehen die drei wichtigsten Änderungen oben im goldenen Rahmen. Die Zahl am Reiter zählt auch die weiteren Tipps zum Aufklappen. Fehlende Angaben zählen dabei nicht mit. **Großansicht** verbreitert den Charakterbereich im selben Overlay. „Jetzt“ bleibt schmal.

<img src="bilder/charakter-manager.png" width="370" alt="Drei Änderungen mit einer weiteren zum Aufklappen, darunter die Seiten der Figur">

## Ausrüstung ohne PoB erfassen

1. Stelle das Spiel auf Englisch. Wähle **Charakter → Ausrüstung** und schalte die Gegenstandsprüfung ein. Falls Vadem nach der Figur fragt, wähle die richtige.
2. Öffne **Mehrere Teile erfassen**. Halte die Maus im Spiel über ein getragenes Teil und drücke **Strg+C**. Wenn Vadem die Kopie nicht direkt anzeigen soll, drücke danach die eingestellte Prüftaste, normalerweise **F6**. Wiederhole das für weitere Teile.
3. Wähle vor einem Ring die passende Seite. Einen freien Ringplatz kannst du ausdrücklich als leer markieren. Ein ausgelassener Platz behält seinen bisherigen Stand.
4. Prüfe Namen und Plätze. Ein Klick entfernt einen Eintrag. **Alle übernehmen** speichert die Vorschau für diese Figur. **Verwerfen** und der Wechsel auf eine andere Seite brechen ab.

<img src="bilder/sammeln.png" width="620" alt="Vorschau mit Armbrust, Stiefeln, linkem Ring und einem ausdrücklich leeren rechten Platz">

Die Vorschau ordnet die Hauptwaffe und passende Zweithand des ersten Satzes sowie den ersten Charm zu. Weitere Waffensätze, zwei einzeln geführte Waffen, weitere Charms und identische Ringe prüfst du einzeln oder über den vollständigen Import. Konflikte in den Händen werden nicht automatisch aufgelöst. Die Zwischenablage sagt nicht, ob ein Teil angelegt ist. Kopiere in dieser Ansicht nur getragene Teile.

## Behalten oder ersetzen

**Woran liegt es?** stellt Waffenwerte und Lücken im Skillplan getrennt dar. Öffne ein getragenes Teil für die Begründung und Ziele beim nächsten Fund. Kopiere einen Fund außerhalb der Sammelansicht für den direkten Vergleich. „Trage ich“ aktualisiert den Platz erst nach deiner Bestätigung.

<img src="bilder/ausruestungsmanager.png" width="620" alt="Aufgeklappte Armbrust mit Qualität, Runenplatz und Vergleich zur einfachen Basis">

- Die Waffen-DPS vergleichen Trefferwerte und Angriffstempo mit einfachen Waffen derselben Art auf deinem Level. Skills, Nachladen, Spielweise und besondere Effekte von Uniques können das Ergebnis im Kampf ändern. Prüfe deinen benutzten Skill im Spiel mit G.
- Vor einem nahen Aktboss warnt Vadem auch bei unvollständigen Daten, wenn ein Tausch gerade die benötigte Resistenz kostet. Den aktuellen Gesamtwert zeigt das Spiel mit C. Ein dauerhafter Bonus wie der von Beira kann unabhängig davon schon früher offen sein.
- Bei einer weißen Ringbasis ist die Aufwertung zufällig. Vadem kennt weder den Inhalt der Truhe noch den aktuellen Vorrat der Händler.
- Für Passivbaum, Skillgruppen, Gem-Stufen und berechnete Werte gibt es weiter **Charakter einlesen** mit dem PoB-Code. Ein ausgewiesenes Gegnerlevel mehr als drei Stufen über der importierten Figur blendet den PoB-Schadenswert aus. Das ist eine Plausibilitätsregel. Auch bei passendem Level kann in PoB ein anderer Skill ausgewählt sein.
- Bei einem passenden Skill ab Stufe 5 unterscheidet Vadem in Akt 1 zwischen dem Weg zum Henker, der Befreiung von Leitis und der Abholung. **Bei Leitis abgeholt** unter **Skills** bestätigt nur die Abholung. Ob der Gem noch vorhanden ist, lässt sich daraus nicht ableiten.

## Weitere Spielmenüs

Unter **Einstellungen → Fenster des Spiels** den Buchstaben des Spielmenüs bei „Links“, „Rechts“ oder „Vollbild“ eintragen. Je Seite gibt es zwei freie Einträge. Vadem rückt bei einem Vollbildmenü an den näheren Rand. Ein Mausklick im Spiel ist für Vadem unsichtbar. Bei einer falschen Position setzt **Esc** den vermuteten Fensterzustand zurück, wenn kein Chat offen ist.

## Technische Orientierung und Prüfung

Die Beispiele zeigen den Java-Zeichencode mit erfundenen Testdaten. Die Referenzen für die Trennung von Erkennung, Zuordnung und Übernahme sind [Exiled Exchange 2, Parser.ts](https://github.com/Kvan7/Exiled-Exchange-2/blob/HEAD/renderer/src/parser/Parser.ts) und [Path of Building, ImportTab.lua](https://github.com/PathOfBuildingCommunity/PathOfBuilding-PoE2/blob/HEAD/src/Classes/ImportTab.lua). Vadem verwendet dafür den bestehenden Java-Parser und die eigenen Tauschregeln. Es wurden weder fremde Quelltexte kopiert noch neue Dienste eingebunden.

Ein direkter Kontozugriff wäre ein separates Projekt mit [GGG-Registrierung und Autorisierung](https://www.pathofexile.com/developer/docs). Die Sammelansicht bekommt nur bereits freigegebene Kopien über denselben Weg wie der Einzelvergleich. Sie liest weder Bildschirm noch Speicher und sendet keine Tastendrücke.

Mit JDK 25 nach dem Build decken AdviceTest, SnapshotTest, PanelsTest, StagesTest, BonusTest und SwapTest die geänderten Abläufe ab. Vor einer Veröffentlichung unter Windows mit laufendem Spiel prüfen, ob beim Wechsel von schmal zu breit am rechten Rand alle Bedienelemente erreichbar bleiben, ob die zusätzlichen Buchstaben im Chat ignoriert werden und ob die Sammelansicht mit beiden Einstellungen für Strg+C funktioniert.
