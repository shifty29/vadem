<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/bilder/vadem.svg">
  <img src="docs/bilder/vadem-light.svg" alt="Vadem" width="280">
</picture>

Ein kleines Fenster über Path of Exile 2, das dir in der Kampagne den nächsten Schritt zeigt: was du tun musst, wohin du läufst und woran du merkst, dass du fertig bist.

![Vadem zeigt den nächsten Schritt und eine Kartenskizze](docs/bilder/story.png)

**[Herunterladen für Windows](https://github.com/shifty29/vadem/releases/latest/download/Vadem-Setup.exe)** oder die Kampagne ohne Programm im Browser lesen: [vadem.marvinlorek.de](https://vadem.marvinlorek.de)

Vadem is in German for now and reads the English version of the game. An English translation is planned.

## Was es kann

- **Story und Optional getrennt.** Die Hauptquest steht für sich, dauerhafte Boni und Beute in einem eigenen Reiter.
- **Prüft deine Ausrüstung.** Gegenstand im Spiel mit Strg+C kopieren, F6 drücken: Vadem sagt, was er macht, ob er zu deinem Level passt und ob er besser ist als das, was du trägst.
- **Sagt dir, ob du bereit bist.** Vor jedem Endboss ein Boss-Check: Level, Punkte, Waffe, Flaschen, Resistenz, vergessene Boni. Stirbst du zweimal an derselben Stelle, steht da, was jetzt am meisten hilft.
- **Einkaufszettel in der Stadt:** die drei wichtigsten Käufe und bei wem es sie gibt.
- **Schaltet von selbst weiter.** Vadem liest in der Logdatei mit, welches Gebiet du betrittst und was du geschafft hast.
- **Kartenskizze pro Gebiet** mit Ausgang, Wegpunkt und Bossen. Durchsichtigkeit und Größe stellst du ein, Klicks gehen hindurch.
- **Weiß nach einer Pause, wo du warst**, auch mit mehreren Charakteren.
- **Build einlesen:** ein Bild vom Passivbaum mit dem Weg zum nächsten Punkt, dazu Skills und Ausrüstung passend zu deinem Level. Ändert der Build einen Skill, sagt Vadem es dir.
- **Handbuch** für Währungen, Händler, Resistenzen und die ersten Schritte nach der Kampagne.

![Der Reiter Optional](docs/bilder/optional.png)

## Installieren

1. [Vadem-Setup.exe](https://github.com/shifty29/vadem/releases/latest) laden und öffnen. Administratorrechte braucht es nicht, eine eigene Java-Umgebung ist dabei.
2. Windows zeigt „Der Computer wurde durch Windows geschützt“, weil die Datei nicht mit einem gekauften Zertifikat signiert ist. „Weitere Informationen“, dann „Trotzdem ausführen“. Wer prüfen will: Die Datei baut GitHub aus diesem Quelltext, die SHA-256-Summe liegt beim Release.
3. Das Spiel auf „Windowed Fullscreen“ und auf Englisch stellen, dann Vadem über das Startmenü starten. Level, Punkte und Bosse liest es bisher nur aus der englischen Fassung, Gebiete in jeder Sprache.

Getestet unter Windows 11. Entfernen geht über die Windows-Einstellungen, dabei wirst du gefragt, ob dein gemerkter Stand mit gelöscht werden soll.

## Regeln von Grinding Gear Games

Vadem liest die Logdatei des Spiels und, wenn du es einschaltest, auf Tastendruck einen Gegenstand, den du mit Strg+C kopiert hast. Es schreibt nichts ins Spiel oder in seine Ordner, liest weder Speicher noch Bildschirm, sendet keine Tasten oder Klicks und verschickt nichts über dich oder dein Spiel. Ins Internet geht es nur, wenn du es erlaubst, und dann nur für die Frage nach einer neuen Version bei GitHub. Welche Regel wie eingehalten wird, steht in [GGG-PRUEFUNG.md](GGG-PRUEFUNG.md), und ein Test prüft es bei jeder Änderung am fertigen Programm.

This product isn't affiliated with or endorsed by Grinding Gear Games in any way.

## Etwas stimmt nicht?

[Melde es hier.](https://github.com/shifty29/vadem/issues/new/choose) Die Anleitung liegt als einfacher Text in [`programm/anleitung`](programm/anleitung), Verbesserungen sind auch als Pull Request willkommen. Aufbau und Bauen: [BAUEN.md](BAUEN.md).

## Lizenz und Quellen

Eigener Code: [MIT](LICENSE). Übernommen und angepasst:

| Was | Woher | Lizenz |
|---|---|---|
| Wege der Kampagne | [domistae/poe2-leveling](https://github.com/domistae/poe2-leveling) und Guides zu PoE2 1.0, in eigenen Worten | MIT |
| Kartenskizzen | [Vyary/qutm](https://github.com/Vyary/qutm), umgewandelt, berichtigt, übersetzt | Apache 2.0 |
| Passivbaum, Gems, Gegenstandsstufen | [Path of Building Community](https://github.com/PathOfBuildingCommunity/PathOfBuilding-PoE2) | MIT |
| Fakten im Handbuch | [PoE2-Wiki](https://www.poe2wiki.net), in eigenen Worten | |
| Schriften | Atkinson Hyperlegible Next, Cormorant SC | OFL 1.1 |

Alle Symbole sind selbst gezeichnet. Es sind keine Bilder oder Schriften von Grinding Gear Games enthalten.
