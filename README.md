<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/bilder/vadem.svg">
  <img src="docs/bilder/vadem-light.svg" alt="Vadem" width="280">
</picture>

Ein kleines Fenster über Path of Exile 2, das dir in der Kampagne und danach den nächsten Schritt zeigt: was du tun musst, wohin du läufst und woran du merkst, dass du fertig bist.

![Vadem zeigt den nächsten Schritt und eine Kartenskizze](docs/bilder/jetzt.png)

**[Herunterladen für Windows](https://github.com/shifty29/vadem/releases/latest/download/Vadem-Setup.exe)** oder die Kampagne ohne Programm im Browser lesen: [vadem.marvinlorek.de](https://vadem.marvinlorek.de)

Vadem is in German for now and reads the English version of the game. An English translation is planned.

## Was es kann

- **Der nächste Schritt steht immer oben**, und darüber, wofür er gut ist: Hauptweg, dein Ziel oder ein Abstecher. Darunter, was sich im selben Gebiet noch lohnt. Nette Beute und alles aus der Liga bleiben zugeklappt.
- **Behält dein eigenes Ziel im Blick.** Wähl einen Boss, einen Bonus oder eine Quest, und Vadem führt dich hin, auch nach Tod, Umweg und Neustart. Nachschlagen kannst du auch: „Personen und Quests“
- **Erfasst mehrere Teile ohne Path of Building.** Unter [Charakter → Ausrüstung → Mehrere Teile erfassen](docs/ausruestung.md) kopierst du die getragenen Teile nacheinander. Wähle vor der Kopie Waffensatz und Hand, Ringseite oder Charm-Platz. Prüfe die Vorschau und wähle „Alle übernehmen“. Die letzte Erfassung lässt sich auch nach einem Neustart zurücknehmen.
- **Liest deinen Charakter auf einmal ein.** Öffne eine gespeicherte XML-Datei aus [Path of Building für PoE2](https://github.com/PathOfBuildingCommunity/PathOfBuilding-PoE2) oder füge den Build-Code ein. Ohne Desktop-Installation kannst du ihn über [PoB Web im Browser](docs/ausruestung.md#charakter-ohne-desktop-installation-einlesen) kopieren. Die Anmeldung beim externen Dienst ist optional. Vadem zeigt vor der Übernahme, welche Teile, Skills und Punkte sich ändern. Die Datei kannst du in derselben Sitzung erneut lesen.
- **Erklärt den geladenen Build.** [Charakter → Build-Analyse](docs/build-analyse.md) zeigt Skills und Supports als Grafik, den gesamten geplanten Passivbaum mit deinem Fortschritt und den Schaden beim Tausch. Für die Skill-DPS kannst du zwei gespeicherte PoB-Rechnungen vergleichen.
- **Vergleicht Funde.** Die [Platzübersicht](docs/ausruestung.md) zeigt den Stand jedes Teils. Zwei Balken vergleichen die Waffen-DPS deiner Angriffswaffe mit der besten Basis derselben Art bis zu deinem Level. Merke bis zu drei Alternativen für diese Sitzung und prüfe sie auch nach einem Wechsel erneut. Bei importierten Skills prüft Vadem zusätzlich Waffen und Support Gems.
- **Prüft deine Ausrüstung.** Gegenstand im Spiel mit Strg+C kopieren, auf Wunsch reicht das schon, sonst danach F6: Vadem sagt, was er macht, ob er zu deinem Level passt, ob er besser ist als das, was du trägst, und was dich der Wechsel kostet: Stärke, Spirit, Resistenz oder ein Skill, der danach ausfällt.
- **Sagt dir, was dich stärker macht und woher du es bekommst.** Freie Punkte, bessere Waffe, Flaschen, die Resistenz für den Endboss, vergessene Boni, neue Skills aus deinem Build. Stirbst du zweimal an derselben Stelle, stehen die drei wichtigsten Tipps gleich beim Schritt, in der Stadt die besten Käufe.
- **Zeigt, was kurz vor deinem Tod zu hören war.** The Executioner, Count Geonor, Jamanra, Viper Napuatzi und andere kündigen viele Angriffe mit einem Satz an. Stirbst du kurz danach, erklärt Vadem, welcher Angriff das ist, was dagegen hilft und ob es schon beim Tod davor derselbe war. Bei allen anderen Bossen steht nur der Satz da. Welcher Treffer dich getötet hat, meldet das Spiel nicht.
- **Fragt nach, statt zu raten.** Manche Boni meldet das Spiel nicht. Dann fragt Vadem einmal, ob du sie hast, und erinnert dich nur, wenn sie fehlen.
- **Schaltet von selbst weiter.** Vadem liest in der Logdatei mit, welches Gebiet du betrittst und was du geschafft hast.
- **Kartenskizzen für Akt 1 bis 4** mit Ausgang, Wegpunkt und Bossen. Durchsichtigkeit und Größe stellst du ein, Klicks gehen hindurch. In Akt 5 und 6 kannst du eigene Zeichen setzen.
- **Begleitet dich auch nach der Kampagne.** Vadem führt dich durch die Hauptquest im Endgame, vom ersten Waystone bis zum Arbiter of Divinity. In jeder Karte steht, wer der Boss ist, welche Stufe sie hat und ob du nur einen Versuch hast. Kopierst du einen Waystone, steht da, woran man darin stirbt.
- **Weiß nach einer Pause, wo du warst**, auch mit mehreren Charakteren.
- **Build einlesen:** ein Bild vom Passivbaum mit dem Weg zum nächsten Punkt, dazu Skills und Ausrüstung passend zu deinem Level. Ändert der Build einen Skill, sagt Vadem es dir. Guides mit mehreren Stufen lädst du als ZIP, Vadem wechselt mit deinem Level. Jeder Charakter behält seinen eigenen Build.
- **Handbuch** für Währungen, Händler, Resistenzen, Waystones und die Mechaniken im Endgame, dazu Begriffe von A bis Z zum Anklicken.

![Der Reiter Charakter mit Tipps und Bezugsquellen](docs/bilder/charakter.png)

## Installieren

1. [Vadem-Setup.exe](https://github.com/shifty29/vadem/releases/latest) laden und öffnen. Administratorrechte braucht es nicht, eine eigene Java-Umgebung ist dabei.
2. Windows zeigt „Der Computer wurde durch Windows geschützt“, weil die Datei nicht mit einem gekauften Zertifikat signiert ist. „Weitere Informationen“, dann „Trotzdem ausführen“. Wer prüfen will: Die Datei baut GitHub aus diesem Quelltext, die SHA-256-Summe liegt beim Release.
3. Das Spiel auf „Windowed Fullscreen“ und auf Englisch stellen, dann Vadem über das Startmenü starten. Level, Punkte und Bosse liest es bisher nur aus der englischen Fassung, Gebiete in jeder Sprache.

Getestet unter Windows 11. Entfernen geht über die Windows-Einstellungen, dabei wirst du gefragt, ob dein gemerkter Stand mit gelöscht werden soll.

## Regeln von Grinding Gear Games

Vadem liest die Logdatei des Spiels und, wenn du es einschaltest, auf Tastendruck einen Gegenstand, den du mit Strg+C kopiert hast, oder per Klick deinen Charakter als Code oder selbst gewählte XML-Datei aus Path of Building. Erlaubst du es, sieht es außerdem bei wenigen Tasten nach, ob du sie im Spiel gerade drückst, damit es dem Inventar Platz macht. Es schreibt nichts ins Spiel oder in seine Ordner, liest weder Speicher noch Bildschirm, sendet keine Tasten oder Klicks und verschickt nichts über dich oder dein Spiel. Ins Internet geht es nur, wenn du es erlaubst, und dann nur für die Frage nach einer neuen Version bei GitHub und, wenn du auf „Aktualisieren“ klickst, um sie zu laden. Welche Regel wie eingehalten wird, steht in [GGG-PRUEFUNG.md](GGG-PRUEFUNG.md), und ein Test prüft es bei jeder Änderung am fertigen Programm.

This product isn't affiliated with or endorsed by Grinding Gear Games in any way.

## Erzähl uns, wie es war

Vadem sucht Leute, die damit spielen. [Schreib uns ohne Anmeldung](https://vadem.marvinlorek.de/mitmachen/), was geholfen hat und wo du hängen geblieben bist. Dort kannst du auch einen Auszug aus deiner Client.txt mitschicken. Dein Browser schneidet vorher Chat, Namen und alles andere weg, was nicht zur Kampagne gehört.

[Fehler melden geht auch hier auf GitHub.](https://github.com/shifty29/vadem/issues/new/choose) Die Anleitung liegt als einfacher Text in [`programm/anleitung`](programm/anleitung), Verbesserungen sind auch als Pull Request willkommen. Aufbau und Bauen: [BAUEN.md](BAUEN.md).

## Lizenz und Quellen

Eigener Code: [MIT](LICENSE). Übernommen und angepasst:

| Was | Woher | Lizenz |
|---|---|---|
| Wege der Kampagne | [domistae/poe2-leveling](https://github.com/domistae/poe2-leveling) und Guides zu PoE2 1.0, in eigenen Worten | MIT |
| Kartenskizzen | [Vyary/qutm](https://github.com/Vyary/qutm), umgewandelt, berichtigt, übersetzt | Apache 2.0 |
| Passivbaum, Gems, Gegenstandsstufen, Gebietsnamen, Karten und Bosse im Endgame | [Path of Building Community](https://github.com/PathOfBuildingCommunity/PathOfBuilding-PoE2) | MIT |
| Fakten im Handbuch und zum Endgame | [PoE2DB](https://poe2db.tw), [PoE2-Wiki](https://www.poe2wiki.net), in eigenen Worten | |
| Schriften | Atkinson Hyperlegible Next, Grenze | OFL 1.1 |

Alle Symbole sind selbst gezeichnet. Es sind keine Bilder oder Schriften von Grinding Gear Games enthalten.
