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

**Was sagt die Zahl unter G?** Wähle in Vadem den benutzten Skill. Prüfe, ob daneben die richtige Waffe und der richtige Satz stehen. Vergleiche unter **G** denselben Skill vor und nach dem Tausch. Ein Waffenwert allein sagt wenig darüber aus, wie oft dein Angriff trifft oder wie lange du nachlädst.

<img src="bilder/rapid-shot.png" width="780" alt="Rapid Shot auf Stufe 5 mit getrennten Werten für die Waffe, den Grundtreffer und die gespeicherte PoB-Rechnung">

### Beispiel mit Rapid Shot auf Level 14

| Anzeige | Was sie beschreibt |
| --- | --- |
| 26,10 Waffen-DPS | Sturdy Crossbow ohne Zusätze. Ein mittlerer Treffer von 18 bei 1,45 Angriffen pro Sekunde. Die Ausrüstungsübersicht rundet auf 26. |
| 43,65 Waffen-DPS | Die getragene Armbrust der Testfigur. 19,75 × 2,21 ergibt gerundet 43,65. |
| 4,75 pro Treffer | Der bekannte Anteil eines einzelnen Treffers. Rapid Shot auf Stufe 5 verwendet 37 % des Grundschadens. Mit Multishot I bleiben davon 65 %. Hier ergibt 19,75 × 0,37 × 0,65 gerundet 4,75. |
| 81 Treffer-DPS | Ein gespeicherter Testwert aus PoB beim gewählten Gegnerlevel. Er lässt sich aus dem Grundtreffer allein nicht ableiten. |

Steht unter G bei Rapid Shot zum Beispiel **73 DPS**, vergleiche die 73 mit der neuen Anzeige für Rapid Shot. Die 26 beziehen sich nur auf den Grundtyp der Waffe. Vergleiche in einer zweiten Probe am gleichen Gegner jeweils eine ganze Ladung samt Nachladen. Starte beide Male bei gleicher Hitze. Zusätzliche Projektile müssen den Gegner auch treffen.

**Für einen Fund im Spiel** kopierst du den Gegenstand mit **Strg+C** und öffnest **Skill-Schaden vergleichen**. Die Teilrechnung berücksichtigt den mittleren Waffentreffer, erkannte feste Schadensboni auf Angriffe, die Gem-Stufe und gegebenenfalls Multishot I oder II. Bei Multishot II bleiben 75 % pro Treffer. Weitere Supports, passive Boni und die gegnerische Verteidigung können den Vergleich verändern. Bei zwei angreifenden Waffen oder einem widersprüchlichen Support entfällt die Einzelrechnung.

**Für den zuletzt eingelesenen Stand** zeigt Vadem passende Skill-DPS aus PoB, sofern Skill, Satz, Level und Gegnerangabe passen. Nach einer Änderung der Teile oder Supports aktualisiere die Figur in PoB und lies sie erneut ein. Die Feuerrate gilt während des Schießens. Die mittlere Rate aus PoB berücksichtigt das Nachladen bereits. Vadem zeigt die vorhandenen Angaben aus der Datei und ergänzt fehlende Zeiten nicht.

### Zwei PoB-Dateien vergleichen

<img src="bilder/build-schaden.png" width="780" alt="Grundtreffer der Armbrust und Vergleich zweier gespeicherter Testrechnungen">

**Für die Skill-DPS, auch bei Zaubern**, verwende die beiden Karten A und B.

1. Wähle in PoB für PoE2 den Hauptskill und stelle unter **Configuration** das Gegnerlevel ein. Speichere den berechneten Build als XML-Datei A.
2. Erstelle mit **Save As** eine Kopie B. Tausche genau ein angelegtes Teil, lass die übrigen Einstellungen gleich und speichere B erneut.
3. Wähle in Vadem **Schaden**, den gleichen Skill und beide Dateien. Vadem prüft unter anderem die Klasse, das Level, den Hauptskill, Gems, Passivbaum, Waffensatz und die Gegnerkonfiguration. Stimmen sie nicht überein, zeigt es den Grund an.
4. Über den Balken steht, welchen Wert PoB gespeichert hat. Vadem bevorzugt die kombinierten DPS (`CombinedDPS`) und verwendet sonst die Treffer-DPS (`TotalDPS`). Für beide Dateien muss dieselbe Messgröße vorliegen. Eine geänderte Waffe in einem unbeteiligten Satz zählt nicht als Verbesserung des gewählten Skills. Die gezeigten 80 und 100 DPS stammen aus Testdateien. Sie sind kein Richtwert für Level 14.

Vadem übernimmt die gespeicherten Rechenergebnisse. Es simuliert keinen laufenden Kampf. Die Dateien werden nur gelesen. Der Vergleich ändert deine Ausrüstung nicht und wird beim Figurenwechsel, beim Beenden oder mit **Vergleich löschen** verworfen.

## Zurück zur Übersicht

**Spielweise**, **Passivbaum** und **Schaden** liegen auf derselben Ebene. **Zurück** bringt dich direkt zu der Seite, aus der du die Analyse geöffnet hast. Beim Einstieg über einen gemerkten Fund siehst du wieder diesen Fund mit dem gewählten Waffensatz. Mit **Jetzt**, **Charakter** oder **Nachschlagen** wechselst du direkt zur jeweiligen Übersicht.

## Technische Grundlagen

Die Angriffswerte stammen aus den Gem- und Skilltabellen von [Path of Building für PoE2](https://github.com/PathOfBuildingCommunity/PathOfBuilding-PoE2), Version 0.28.1. `werkzeug/Daten.java` erzeugt daraus `programm/daten/treffer.txt`. Die Tabelle enthält 165 Angriffe. Für die Anzeige müssen unter anderem eine unterstützte Waffenart und die eingelesene Gem-Stufe feststehen.
