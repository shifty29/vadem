# Den geladenen Build verstehen

Öffne **Charakter → Build-Analyse**. Vadem verbreitert das Overlay für diese Ansicht. Über **Zurück** kommst du wieder zur vorherigen Seite. Hast du noch keinen Guide, kannst du unter **Charakter → Build** eine `.build`-Datei oder ein ZIP mit mehreren Stufen laden. Für den Vergleich mit deiner Figur [lies einmal den Charakter ein](ausruestung.md#charakter-aus-der-desktop-version-aktualisieren).

## Spielweise

Wähle oben den Skill, den du wirklich benutzt. Vadem merkt sich deine Wahl für diese Figur. **Auswahl zurücksetzen** stellt den in Path of Building (PoB) gewählten Hauptskill wieder her. Fehlt diese Angabe, siehst du einen Vorschlag aus den bekannten Skills.

<img src="bilder/build-spielweise.png" width="780" alt="Armour Piercing Rounds mit Multishot I und Armour Explosion, daneben die Skills aus dem Guide und der Figur">

| Auf der Karte | Bedeutung |
| --- | --- |
| Figur und Build | Im eingelesenen Stand vorhanden und in dieser Guide-Stufe vorgesehen |
| Figur | Eingelesen, im aktuellen Plan nicht vorgesehen |
| Build | Im Plan vorgesehen, an dieser Figur noch nicht bestätigt |

Die Linien zeigen, welche Supports zum ausgewählten Skill gehören. Die Herkunft sagt für sich allein nichts darüber aus, ob der Support wirkt. Beachte dazu die Hinweise unter der Grafik.

Bei **Armour Piercing Rounds** ist zum Beispiel wichtig, wann die Rüstung komplett bricht. **Armour Explosion** löst erst dann aus. Teste am Boss einmal mit und einmal ohne **Multishot I**, wie viele Bolzen das Ziel treffen. Die Anzahl der Projektile allein verrät dir den Schaden am Boss nicht.

### Zwei Skills kombinieren

<img src="bilder/build-kombination.png" width="780" alt="Zwei anklickbare Schritte für Permafrost Bolts und Fragmentation Rounds">

Wähle einen der beiden Skills, um die Reihenfolge zu sehen. Bei **Permafrost Bolts → Fragmentation Rounds** ist der richtige Moment entscheidend. Erst muss der Gegner eingefroren sein. Ein Klick auf eine der beiden Karten öffnet die zugehörigen Supports. **Nur im Guide** bedeutet, dass die Gemme für deine Figur noch nicht bestätigt ist.

Weitere Beispiele sind **Armour Piercing Rounds → High Velocity Rounds**, **Gas Grenade → Explosive Shot**, **Lightning Rod → Lightning Arrow** und **Contagion → Essence Drain**. Vadem erkennt ausgewählte Kombinationen aus den eingelesenen und den aktuell geplanten Skills. Welche Tasten du im Spiel drückst, kann Vadem nicht erkennen.

## Passivbaum

<img src="bilder/build-passivbaum.png" width="780" alt="Fortschritt im Endziel und auf dem aktuellen Level mit anklickbaren Passivknoten">

In dieser **Testfigur** sind 15 Punkte verteilt. 11 davon gehören zu den 62 Knoten des Endziels. 6 passen zu den 24 Knoten für das aktuelle Level. Die beiden Balken können dieselben Punkte enthalten. Du brauchst sie nicht zu addieren.

- **Endziel** zählt die letzte Stufe mit Passivbaum, auch eine manuell wählbare Endgame-Stufe. Der Klassenstart, doppelte Einträge und später entfernte Punkte zählen nicht dazu. Unbekannte Knoten weist Vadem gesondert aus.
- **Aktuelles Level** erscheint, wenn für das Level andere Knoten geplant sind. Offene Knoten zeigen, was der Guide noch vorsieht. Wie viele Punkte du tatsächlich ausgeben kannst, hängt auch von deinen Questbelohnungen ab.
- **Grün** ist verteilt, **Gold** ist jetzt offen und **Blau** folgt später. Klicke einen Kreis für Name und Werte an. Bei erreichbaren großen Knoten der aktuellen Stufe kannst du ein Ziel auswählen. **Weg zum nächsten Knoten** zeigt dir die einzelnen Schritte.

## Schaden

<img src="bilder/build-schaden.png" width="780" alt="Grundtreffer der Armbrust und Vergleich zweier gespeicherter Testrechnungen">

**Für einen Fund im Spiel** kopierst du den Gegenstand mit **Strg+C** und prüfst ihn wie gewohnt. Öffne **Skill-Schaden vergleichen**. Bei einem passenden Angriff zeigt Vadem, wie sich der bekannte Anteil am einzelnen Treffer ändert. Die Rechnung verwendet den mittleren Waffentreffer, erkannte feste Schadensboni auf Angriffe, die Gem-Stufe und gegebenenfalls den Abschlag von Multishot I. Prüfe den angezeigten Waffensatz. Bei unklarer Zuordnung entfällt die Rechnung.

**Ein Treffer und die DPS unter G sind verschiedene Größen.** Angriffstempo, Nachladen, zusätzliche Treffer, passive Boni, andere Supports und die Verteidigung des Gegners können das Ergebnis ändern. Auch ein höherer Grundtreffer kann bei einer langsameren Waffe weniger Schaden pro Sekunde bedeuten.

**Für die Skill-DPS, auch bei Zaubern**, verwende die beiden Karten A und B.

1. Wähle in PoB für PoE2 den Hauptskill und stelle unter **Configuration** das Gegnerlevel ein. Speichere den berechneten Build als XML-Datei A.
2. Erstelle mit **Save As** eine Kopie B. Tausche genau ein angelegtes Teil, lass die übrigen Einstellungen gleich und speichere B erneut.
3. Wähle in Vadem **Schaden**, den gleichen Skill und beide Dateien. Vadem prüft unter anderem die Klasse, das Level, den Hauptskill, Gems, Passivbaum, Waffensatz und die Gegnerkonfiguration. Stimmen sie nicht überein, zeigt es den Grund an.
4. Über den Balken steht, welchen Wert PoB gespeichert hat. Vadem bevorzugt `CombinedDPS` und verwendet sonst `TotalDPS`. Die gezeigten 80 und 100 DPS stammen aus Testdateien. Sie sind kein Richtwert für Level 14.

Vadem übernimmt die gespeicherten Rechenergebnisse. Es simuliert keinen laufenden Kampf. Die Dateien werden nur gelesen. Der Vergleich ändert deine Ausrüstung nicht und wird beim Figurenwechsel, beim Beenden oder mit **Vergleich löschen** verworfen.

## Zurück zur Übersicht

**Spielweise**, **Passivbaum** und **Schaden** liegen auf derselben Ebene. **Zurück** bringt dich direkt zu der Seite, aus der du die Analyse geöffnet hast. Beim Einstieg über einen gemerkten Fund siehst du wieder diesen Fund mit dem gewählten Waffensatz. Mit **Jetzt**, **Charakter** oder **Nachschlagen** wechselst du direkt zur jeweiligen Übersicht.

## Technische Grundlagen

Die Angriffswerte stammen aus den Gem- und Skilltabellen von [Path of Building für PoE2](https://github.com/PathOfBuildingCommunity/PathOfBuilding-PoE2), Version 0.28.1. `werkzeug/Daten.java` erzeugt daraus `programm/daten/treffer.txt`. Die Tabelle enthält 165 Angriffe. Für die Anzeige müssen unter anderem eine unterstützte Waffenart und die eingelesene Gem-Stufe feststehen.
