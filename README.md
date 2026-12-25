<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/bilder/vadem.svg">
  <img src="docs/bilder/vadem-light.svg" alt="Vadem" width="280">
</picture>

Ein kleines Fenster über Path of Exile 2, das dir in der Kampagne und danach den nächsten Schritt zeigt: was du tun musst, wohin du läufst und woran du merkst, dass du fertig bist.

![Vadem zeigt den nächsten Schritt und eine Kartenskizze](docs/bilder/jetzt.png)

**[Herunterladen für Windows](https://github.com/shifty29/vadem/releases/latest/download/Vadem-Setup.exe)** oder die Kampagne ohne Programm im Browser lesen: [vadem.marvinlorek.de](https://vadem.marvinlorek.de)

Vadem is in German for now and reads the English version of the game. An English translation is planned.

## Was es kann

- **Der nächste Schritt steht immer oben.** Darunter, was sich im selben Gebiet noch lohnt. Nette Beute und alles aus der Liga bleiben zugeklappt.
- **Liest deinen Charakter auf einmal ein.** Mit einem kopierten Code aus [Path of Building](https://github.com/PathOfBuildingCommunity/PathOfBuilding-PoE2) kennt Vadem Ausrüstung, Skills, Passivbaum und alle Boni der Kampagne. Es sagt dir dann genau, was noch fehlt.
- **Prüft deine Ausrüstung.** Gegenstand im Spiel mit Strg+C kopieren, F6 drücken: Vadem sagt, was er macht, ob er zu deinem Level passt und ob er besser ist als das, was du trägst.
- **Sagt dir, was dich stärker macht und woher du es bekommst.** Freie Punkte, bessere Waffe, Flaschen, die Resistenz für den Endboss, vergessene Boni, neue Skills aus deinem Build. Stirbst du zweimal an derselben Stelle, stehen die drei wichtigsten Tipps gleich beim Schritt, in der Stadt die besten Käufe.
- **Erklärt, woran du gestorben bist.** Count Geonor, Jamanra, Viper Napuatzi und andere kündigen viele Angriffe mit einem Satz an. Vadem sagt dir nach einem Tod, welcher es war und was dagegen hilft. Bei allen anderen Bossen zeigt es, was kurz davor zu hören war, und erkennt, wenn es jedes Mal derselbe Satz ist.
- **Fragt nach, statt zu raten.** Manche Boni meldet das Spiel nicht. Dann fragt Vadem einmal, ob du sie hast, und erinnert dich nur, wenn sie fehlen.
- **Schaltet von selbst weiter.** Vadem liest in der Logdatei mit, welches Gebiet du betrittst und was du geschafft hast.
- **Kartenskizze pro Gebiet** mit Ausgang, Wegpunkt und Bossen. Durchsichtigkeit und Größe stellst du ein, Klicks gehen hindurch.
- **Begleitet dich auch nach der Kampagne.** Vadem führt dich durch die Hauptquest im Endgame, vom ersten Waystone bis zum Arbiter of Divinity. In jeder Karte steht, wer der Boss ist, welche Stufe sie hat und ob du nur einen Versuch hast.
- **Weiß nach einer Pause, wo du warst**, auch mit mehreren Charakteren.
- **Build einlesen:** ein Bild vom Passivbaum mit dem Weg zum nächsten Punkt, dazu Skills und Ausrüstung passend zu deinem Level. Ändert der Build einen Skill, sagt Vadem es dir. Jeder Charakter behält seinen eigenen Build.
- **Handbuch** für Währungen, Händler, Resistenzen, Waystones und die Mechaniken im Endgame.

![Der Reiter Charakter mit Tipps und Bezugsquellen](docs/bilder/charakter.png)

## Installieren

1. [Vadem-Setup.exe](https://github.com/shifty29/vadem/releases/latest) laden und öffnen. Administratorrechte braucht es nicht, eine eigene Java-Umgebung ist dabei.
2. Windows zeigt „Der Computer wurde durch Windows geschützt“, weil die Datei nicht mit einem gekauften Zertifikat signiert ist. „Weitere Informationen“, dann „Trotzdem ausführen“. Wer prüfen will: Die Datei baut GitHub aus diesem Quelltext, die SHA-256-Summe liegt beim Release.
3. Das Spiel auf „Windowed Fullscreen“ und auf Englisch stellen, dann Vadem über das Startmenü starten. Level, Punkte und Bosse liest es bisher nur aus der englischen Fassung, Gebiete in jeder Sprache.

Getestet unter Windows 11. Entfernen geht über die Windows-Einstellungen, dabei wirst du gefragt, ob dein gemerkter Stand mit gelöscht werden soll.

## Regeln von Grinding Gear Games

Vadem liest die Logdatei des Spiels und, wenn du es einschaltest, auf Tastendruck einen Gegenstand, den du mit Strg+C kopiert hast, oder per Klick deinen Charakter als Code aus Path of Building. Es schreibt nichts ins Spiel oder in seine Ordner, liest weder Speicher noch Bildschirm, sendet keine Tasten oder Klicks und verschickt nichts über dich oder dein Spiel. Ins Internet geht es nur, wenn du es erlaubst, und dann nur für die Frage nach einer neuen Version bei GitHub. Welche Regel wie eingehalten wird, steht in [GGG-PRUEFUNG.md](GGG-PRUEFUNG.md), und ein Test prüft es bei jeder Änderung am fertigen Programm.

This product isn't affiliated with or endorsed by Grinding Gear Games in any way.

## Etwas stimmt nicht?

[Melde es hier.](https://github.com/shifty29/vadem/issues/new/choose) Die Anleitung liegt als einfacher Text in [`programm/anleitung`](programm/anleitung), Verbesserungen sind auch als Pull Request willkommen. Aufbau und Bauen: [BAUEN.md](BAUEN.md).

## Lizenz und Quellen

Eigener Code: [MIT](LICENSE). Übernommen und angepasst:

| Was | Woher | Lizenz |
|---|---|---|
| Wege der Kampagne | [domistae/poe2-leveling](https://github.com/domistae/poe2-leveling) und Guides zu PoE2 1.0, in eigenen Worten | MIT |
| Kartenskizzen | [Vyary/qutm](https://github.com/Vyary/qutm), umgewandelt, berichtigt, übersetzt | Apache 2.0 |
| Passivbaum, Gems, Gegenstandsstufen, Karten und Bosse im Endgame | [Path of Building Community](https://github.com/PathOfBuildingCommunity/PathOfBuilding-PoE2) | MIT |
| Fakten im Handbuch und zum Endgame | [PoE2DB](https://poe2db.tw), [PoE2-Wiki](https://www.poe2wiki.net), in eigenen Worten | |
| Schriften | Atkinson Hyperlegible Next, Cormorant SC | OFL 1.1 |

Alle Symbole sind selbst gezeichnet. Es sind keine Bilder oder Schriften von Grinding Gear Games enthalten.
