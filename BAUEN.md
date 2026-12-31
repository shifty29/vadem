# Aufbau und Bauen

- `src/vadem`: der Quelltext (Java 25, keine fremden Bibliotheken)
- `programm`: was neben dem Programm liegt: Anleitung, Karten, Daten, Schriften, Lizenzen
- `setup`: Bauskript, Installationsprogramm, Programmzeichen
- `test`: Prüfungen, zum Beispiel `Rules` (GGG-Regeln), `Damage` (kaputte Dateien, fehlendes oder riesiges Log), `Everyday` (Alltag mit Neustarts), `Campaign` (ganze Kampagne)
- `website`: die Seite, entsteht aus denselben Textdateien wie das Programm, und in `website/dienst` ein kleiner Dienst, der Besuche zählt und Nachrichten annimmt
- `GGG-PRUEFUNG.md`: welche Regel wie eingehalten wird
- `docs/redaktion.md`: wie Texte geschrieben werden und was auf welche Ebene gehört

Code und Texte entstehen mit Hilfe von KI-Werkzeugen.

## Wo was steht

| Klasse | Aufgabe |
|---|---|
| `App` | Start, setzt alles zusammen, sieht viermal pro Sekunde nach Neuem und zeigt die beiden Fenster |
| `Storage` | der eigene Datenordner, einzige Klasse, die schreibt |
| `Settings`, `Messages` | Einstellungen, und was gerade nicht geht |
| `Session` | liest das Log ein und führt den Stand: welcher Charakter spielt und was abgehakt ist |
| `GameLog`, `LogTail`, `Entry` | Logdatei finden, neue Zeilen lesen, Chat verwerfen |
| `Roster`, `Hero`, `Progress` | Charaktere auseinanderhalten, Stand aus den Meldungen ableiten |
| `Guide`, `Route`, `Lead` | Anleitung einlesen, nächsten Schritt bestimmen, und was davon groß dasteht: Hauptweg, eigenes Ziel oder Abstecher |
| `Purpose` | „Personen und Quests“: welche Schritte zu einer Person oder Quest gehören |
| `Travel` | der Weg in ein anderes Gebiet: der Satz unter „Hin“ und der goldene Ring aus derselben Regel |
| `Language` | übersetzt Meldungen eines Spiels auf Deutsch in den englischen Wortlaut, danach kennt das Programm nur noch den (`programm/daten/spielsprachen.txt`) |
| `Areas`, `Terms` | Gebiete ohne eigene Schritte, Begriffe von A bis Z |
| `Atlas` | die Karten im Endgame: Name, Boss, Stufe, Besonderheiten |
| `Maps`, `MapWindow`, `Labels` | Kartenskizzen, Kartenfenster und Namen, die sich nicht verdecken |
| `Board`, `RichText`, `Names`, `Icons`, `Theme` | Zeichnen, Farben, Symbole. `Board` ist ein Blatt mit Randspalte: Links steht der Weg mit seinen Abzweigen, rechts davon der Text, Kästen gibt es keine |
| `Terrain` | Höhenlinien in der Kopfzeile, für jedes Gebiet eigene. Nur Zierde, mit dem Gelände im Spiel haben sie nichts zu tun |
| `GuideWindow` | das Hauptfenster: Kopfzeile, Reiter, welche Karte offen ist |
| `NowTab`, `HeroTab`, `LookupTab` | Inhalt der Reiter „Jetzt“, „Charakter“ und „Nachschlagen“ |
| `StepView`, `ItemPage`, `SettingsPage` | ein Schritt der Anleitung, ein kopierter Gegenstand, die Einstellungen |
| `Belongings` | was Vadem sonst über den Charakter weiß: Ausrüstung, Skills, Ziel im Passivbaum |
| `Builds` | gespeicherte Build-Dateien und welche für welchen Charakter gilt |
| `Stages` | macht aus mehreren Stufen eines Guides einen Build, in dem jeder Eintrag nur für die Level seiner Stufe gilt |
| `Build`, `Gems`, `Tree`, `TreeView`, `Tiers`, `Json` | Build-Datei, Namen der Gems, Passivbaum und sein Bild, Ausrüstungsstufen |
| `Updates` | fragt GitHub nach der neuesten Version, einzige Klasse mit Internetzugriff |
| `Clip`, `Copied` | liest auf Tastendruck oder Klick einmal die Zwischenablage, einzige Klasse, die das kann, und sagt, was es war. Hinein legt sie nur, was der Spieler mit „Kopieren“ anklickt: den Suchtext oder seine vorgemerkten Fehler |
| `Snapshot`, `Importer`, `ImportPage` | Charakter aus Code oder XML-Datei von Path of Building lesen, übernehmen, Seite „Charakter einlesen“ |
| `Item`, `Bases`, `GearCheck` | kopierten Gegenstand verstehen, Grundtypen und Erklärungen, Urteil und Vergleich |
| `Swap` | was nach einem Tausch nicht mehr geht und womit es sich ausgleichen lässt |
| `Perils` | was die Zeilen auf einem Waystone für den Spieler heißen (`programm/daten/kartenzeilen.txt`) |
| `Advice` | eine einzige Liste: was den Charakter stärker macht und woher es kommt. Alle Stellen im Fenster zeigen Ausschnitte davon |
| `Pictures` | Bilder aus `programm/bilder` |
| `Keys`, `Native` | welche F-Taste was auslöst, und die sieben Windows-Funktionen für Tasten und die eigenen Fenster |
| `Panels` | welche Fenster des Spiels offen sind, erschlossen aus den Tasten, und wohin das eigene dann rückt |
| `Opener`, `Tray` | Ordner, Webseiten und Dateiauswahl öffnen, Zeichen neben der Uhr |

## Anleitung ändern

Die Texte liegen in `programm/anleitung`. Wie eine Datei aufgebaut ist, steht oben in `akt1.txt`, was im Endgame dazukommt, in `endgame.txt`. Namen und Bosse der Karten stehen in `programm/daten/atlas.txt`, Namen von Gebieten ohne eigene Schritte in `gebiete.txt`, das Verzeichnis „Begriffe von A bis Z“ in `begriffe.txt` und `gegenstaende.txt`. Personen mit Ausrufezeichen und der Name der laufenden Liga stehen in `personen.txt`. Beginnt eine neue Liga, dort den Namen ändern und alle Schritte der Art `LIGA` durchsehen. `./test.sh Checks` meldet Tippfehler in Feldern, unbekannte Gebiete und Karten, die nicht passen.

## Nach einem Update des Spiels

Grundtypen, Gems, Skillregeln und Passivbaum erzeugt `werkzeug/Daten.java` neu, aus Klonen von [PathOfBuilding-PoE2](https://github.com/PathOfBuildingCommunity/PathOfBuilding-PoE2) und [poe2-skilltree-export](https://github.com/grindinggear/poe2-skilltree-export):

```
java -Xss16m werkzeug/Daten.java PathOfBuilding-PoE2 poe2-skilltree-export
```

Danach zeigt `git diff`, was sich im Spiel geändert hat, und `./test.sh FactsTest`, was in den Dateien von Hand nicht mehr stimmt. Neue Arten von Ausrüstung meldet das Werkzeug mit einem Fehler, damit nichts still verschwindet.

## Prüfen

Unter Linux mit JDK 25 und `xvfb`:

```
./build.sh
./test.sh Rules
./test.sh Mitschnitt Client.txt   # spielt ein echtes Log Gebiet für Gebiet durch und schreibt auf, was Vadem dabei zeigt. Das Log nie ins Projekt legen
./test.sh Checks
./test.sh Redaktion      # Regeln aus docs/redaktion.md, die sich messen lassen
./test.sh Textmenge      # wie viele Wörter in jeder Ansicht stehen, mit einem Dateinamen dahinter auch der Text jeder Ansicht
./test.sh UpdateCheck    # Frage nach neuen Versionen, Laden mit Prüfsumme, mit "echt" gegen GitHub (Ordner bilder muss da sein)
./test.sh PanelsTest     # Tasten des Spiels, zur Seite rücken, Chat, Suche nach dem Log (Ordner bilder muss da sein)
./test.sh GearTest       # Gegenstände verstehen und beurteilen (Ordner bilder muss da sein)
./test.sh SwapTest       # was nach einem Tausch nicht mehr geht: Attribute, Spirit, Resistenzen, Charms, und womit es sich ausgleichen lässt
./test.sh StagesTest     # Builds in mehreren Stufen, als ZIP und als einzelne Dateien (Ordner bilder muss da sein)
./test.sh LanguageTest   # eine übersetzte Anleitung behält Haken, Antworten und Ziel in beide Richtungen
./test.sh AdviceTest     # Tipps, Boni, Skills, Sammelerfassung und Rücknahme mit GearCaptureTest (Ordner bilder muss da sein)
./test.sh KnownTest      # Unbekanntes steht nie als leer, passend oder geschafft da (Ordner bilder muss da sein)
./test.sh AimTest        # eigenes Ziel, Abstecher, zwei Bücher, Skill mit Quelle, Teile prüfen, „Personen und Quests“, ein echter Abend. Mit "zeigen" steht der Text jeder Station da (Ordner bilder muss da sein)
./test.sh SnapshotTest   # Charakter einlesen, Ansagen vor dem Tod (Ordner bilder muss da sein)
./test.sh EndgameTest    # Karten, Hideout, Hauptquest nach der Kampagne, Tausende Karten im Verlauf
./test.sh BuildTest      # eigener Build je Charakter, unbekannte Sätze vor einem Tod
./test.sh Damage
./test.sh RouteTest      # nach Niederlagen, bei freier Reihenfolge und nach Siegen stimmt der nächste Schritt
./test.sh RosterTest     # mehrere Charaktere, unbekannte Namen, Vorschau und Zurücknehmen beim Einlesen (Ordner bilder muss da sein)
./test.sh BonusTest      # dauerhafte Boni: gefunden, abgegeben, vergessen, Log mitten in der Kampagne (Ordner bilder muss da sein)
./test.sh BookTest       # Bücher mit Punkten: am Fundort, mitgenommen, mehrdeutig, unbekannt, Neustart, ältere Fassung (Ordner bilder muss da sein)
./test.sh NameTest       # Boni von Mitspielern, Figur ohne Namen, keine Namen in Meldungen (Ordner bilder muss da sein)
./test.sh SignalTest     # Schlusssätze nur vom richtigen Sprecher am richtigen Ort, Fragen im kleinen Fenster, Nebengebiete (Ordner bilder muss da sein)
./test.sh RetryTest      # der zweite Versuch am selben Boss: Ansagen, Resistenz, „bereit“ (Ordner bilder muss da sein)
./test.sh BackTest       # nachlesen und zurück an dieselbe Stelle, Begriffe von A bis Z, Gebietsnamen, Vorschau, Legende (Ordner bilder muss da sein)
./test.sh LogTest        # Chat bleibt draußen, gekürztes Log, Sprache, falsche Datei (Ordner bilder muss da sein)
./test.sh ReplayTest     # 27 erfundene Verläufe aus test/wiedergabe.txt: als Datei, als Strom, in Stücken und mit Neustart, dazu Dateigrenzen
./test.sh FactsTest      # Namen, Level, Ausgänge, Bosse, Händler und Zahlen gegen Spieldaten und Programm
./test.sh PaintTest      # Werte, Stern und goldener Ring sind auch wirklich gezeichnet
./test.sh Campaign test/route.txt   # jede Station der Kampagne gegen test/route-erwartet.txt, mit "neu" dahinter wird die Erwartung neu geschrieben
./test.sh Gegenproben    # die Proben aus der Prüfung von außen
test/alltag.sh
./test.sh Shots          # Bilder aller Ansichten im Ordner bilder
```

## Testpaket bauen

`setup/testpaket.sh ZIELORDNER` baut ein ZIP, das ohne Installation läuft. Darin startet `Vadem testen.bat` das Programm mit einem eigenen Ordner `Testdaten`. Beim ersten Start kopiert sie Verlauf, Einstellungen und Builds dorthin, prüft jede Datei und benutzt die Kopie erst dann. Das installierte Vadem ändert sie nicht.

## Setup-Datei bauen

Unter Windows mit JDK 25 und NSIS (`winget install NSIS.NSIS`):

```
powershell -ExecutionPolicy Bypass -File setup\bauen.ps1
```

Für eine neue Version die Nummer und das Datum in `App.java` und im Kopf von `GGG-PRUEFUNG.md` ändern, `docs/neuigkeiten.md` anpassen, dieselbe Nummer in `website/ausgabe.txt` eintragen (sie steht neben dem Knopf zum Herunterladen) und ein Tag wie `v1.1.0` setzen. GitHub baut dann die Setup-Datei, installiert sie zur Probe und legt den Release an.

## Website

Das Zeichen ist die Raute mit dem Weg und dem Stern (`website/statisch/mark.svg`, im Schriftzug `vadem.svg` und in `symbol.png`). Es bleibt bei jeder Überarbeitung. Nur wo es kleiner als etwa 32 Pixel ist, steht die einfache Raute aus `favicon.svg`.

`website/bauen.sh` schreibt die fertige Seite nach `website/out`. Texte der Seiten liegen pro Sprache in einem Ordner, zum Beispiel `website/de`. Auf dem Server einmal `website/.env` mit `DOMAIN=...` und `ZUGANG=...` (der Code für das Postfach, mindestens 12 Zeichen) und `website/anschrift.txt` für das Impressum anlegen, danach bringt `git pull && docker compose up -d --build` im Ordner `website` die neue Fassung online. `website/melden.sh` sagt danach Bing und anderen Suchmaschinen Bescheid.

### Dienst: Besuche und Nachrichten

`website/pruefen.sh` baut die Seite und prüft den Dienst (JDK 25 und Node).

| Klasse | Aufgabe |
|---|---|
| `Dienst` | nimmt Anfragen vom Webserver an, Grenzen gegen Missbrauch |
| `Zaehler` | Summen je Tag. Adresse und Browser werden nur im Arbeitsspeicher und nur bis Mitternacht zu einer Prüfzahl verrechnet |
| `Postfach` | Nachrichten und Auszüge, nach einem Jahr gelöscht |
| `Auszug` | prüft jede Zeile einer Client.txt gegen `website/auszug.txt`, so wie vorher `mitmachen.js` im Browser |
| `Zugang`, `Uebersicht`, `Downloads` | Anmeldung und Übersicht unter `/postfach/`, Zahlen von GitHub |

Der Webserver fragt vor jeder Seite kurz beim Dienst an, siehe `website/Caddyfile`. Steht er still, kommt die Seite trotzdem, nur gezählt wird dann nicht. Ein Link mit `?von=name` zeigt in der Übersicht, woher jemand kam, auch wenn das Programm dort es nicht verrät. Die Daten liegen im Volume `vadem_post`.
