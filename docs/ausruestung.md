# Ausrüstung und Charakter

Unter **Charakter** stehen die drei wichtigsten Änderungen oben im goldenen Rahmen. **3 von 4** heißt, dass drei Änderungen sichtbar sind und du eine weitere aufklappen kannst. Darunter folgen die Seiten deiner Figur und am Ende die Knöpfe zum Aktualisieren. Unbekannte Teile zählen nicht als Schwachstellen. **Großansicht** verbreitert den Charakterbereich im selben Overlay. „Jetzt“ bleibt schmal.

<img src="bilder/charakter-manager.png" width="370" alt="Drei konkrete Änderungen, darunter die Seiten der Figur und die Knöpfe zum Aktualisieren">

Über [Charakter → Build-Analyse](build-analyse.md) prüfst du die Spielweise, den gesamten Passivbaum und den Effekt eines Tauschs auf deinen Skill.

## Ausrüstung ohne PoB erfassen

1. Stelle das Spiel auf Englisch. Wähle **Charakter → Ausrüstung** und schalte die Gegenstandsprüfung ein. Falls Vadem nach der Figur fragt, wähle die richtige.
2. Öffne **Mehrere Teile erfassen**. Halte die Maus im Spiel über ein getragenes Teil und drücke **Strg+C**. Wenn Vadem die Kopie nicht direkt anzeigen soll, drücke danach die eingestellte Prüftaste, normalerweise **F6**. Wiederhole das für weitere Teile.
3. Wähle vor einem Ring die passende Seite. Einen freien Ringplatz kannst du ausdrücklich als leer markieren. Ein ausgelassener Platz behält seinen bisherigen Stand.
4. Prüfe Namen und Plätze. Ein Klick entfernt einen Eintrag. **Alle übernehmen** speichert die Vorschau für diese Figur. **Verwerfen** und der Wechsel auf eine andere Seite brechen ab.

<img src="bilder/sammeln.png" width="620" alt="Vorschau mit Armbrust, Stiefeln, linkem Ring und einem ausdrücklich leeren rechten Platz">

Die Vorschau ordnet die Hauptwaffe und passende Zweithand des ersten Satzes sowie den ersten Charm zu. Weitere Waffensätze, zwei einzeln geführte Waffen, weitere Charms und identische Ringe prüfst du einzeln oder über den vollständigen Import. Konflikte in den Händen werden nicht automatisch aufgelöst. Die Zwischenablage sagt nicht, ob ein Teil angelegt ist. Kopiere in dieser Ansicht nur getragene Teile.

## Charakter ohne Desktop-Installation einlesen

Unter **Charakter → Charakter einlesen → Im Browser** findest du den Weg über [PoB Web](https://pob.awx.at/). Das ist ein externer Dienst. Prüfe bei der Anmeldung, welche Daten er lesen darf. Vadem selbst bekommt keine Anmeldung und synchronisiert sich nicht automatisch.

1. Wähle **Login with Path of Exile**, melde dich bei GGG an und wähle deine Figur.
2. Warte, bis dein Build geladen ist. Öffne **Import**. Klicke ins Feld **Import Build** und kopiere den ganzen Code mit **Strg+A**, **Strg+C**.
3. Klicke in Vadem auf **Einfügen**. Vergleiche Klasse, Level und die getragenen Teile mit deiner Figur. Übernimm den Stand erst, wenn alles passt.

<img src="bilder/einlesen.png" width="370" alt="Browser-Anleitung, Einfügen und lokale Alternativen auf der Importseite">

**Share** lädt den Build hoch und erzeugt einen Link. Für Vadem brauchst du nur den langen Code. Kopiere niemals ein Login-Token. Vadem ruft auch keine Maxroll-Links ab. Der Ablauf basiert auf [PoB Web](https://github.com/krauthaufen/pob-web/tree/af1607dcf758ca60320027b5e1697f5acf344b39/packages/web/src), dessen Oberfläche sich unabhängig von Vadem ändern kann.

## Charakter aus der Desktop-Version aktualisieren

1. Aktualisiere die Figur in Path of Building für PoE2. Lade dort Ausrüstung und Skills sowie den Passivbaum und speichere den Build.
2. Wähle **Charakter → Charakter einlesen → PoB-Datei öffnen** und die gespeicherte XML-Datei. Prüfe Klasse, Level und die Unterschiede. **Verwerfen** lässt den bisherigen Stand unangetastet.
3. Bestätige erst dann die Übernahme. Wenn du später in PoB neu gespeichert hast, genügt in derselben Sitzung **Dieselbe Datei neu lesen**. Vadem überwacht weder Datei noch Spiel. Der kopierte PoB-Code funktioniert weiterhin.

## Behalten oder ersetzen

Wähle einen Platz im Raster. **Unbekannt** bedeutet, dass der Vergleich noch fehlt. **Leer** ist eine bestätigte Angabe. **Gut**, **Prüfen** und **Schwach** sind Einschätzungen der bekannten Werte auf deinem Level. Auch ein gutes Teil kann beim Wechsel die Voraussetzungen eines anderen Teils kosten.

Bei Angriffswaffen zeigen zwei Balken den Waffenschaden pro Sekunde. Im Beispiel erreicht die getragene Armbrust **51 Waffen-DPS**, die stärkste gewöhnliche Basis derselben Art bis Level 14 **26 Waffen-DPS**. Die 26 sind ein Vergleichswert, kein Ziel für deinen Skill. Nutze **G**, um vor und nach einem Wechsel denselben Angriff zu vergleichen. Auch Support Gems, Nachladen und die Zeit, in der du dem Boss ausweichst, beeinflussen den tatsächlichen Schaden.

Öffne ein getragenes Teil für die Begründung und Ziele beim nächsten Fund. Kopiere einen Fund außerhalb der Sammelansicht für den direkten Vergleich. „Trage ich“ aktualisiert den Platz erst nach deiner Bestätigung.

<img src="bilder/ausruestungsmanager.png" width="620" alt="Aufgeklappte Armbrust mit Qualität, Runenplatz und Vergleich zur einfachen Basis">

Mit **Für diese Sitzung merken** bleiben bis zu drei Funde für diese Figur im Arbeitsspeicher. Öffne sie unter **Gemerkte Funde** erneut. Die Kurzansicht nennt pro Platz den ersten Unterschied. Beim Öffnen berechnet Vadem den Vergleich mit deiner jetzigen Ausrüstung neu. **Trage ich** ist eine eigene Entscheidung. Wenn du die Figur wechselst oder die Gegenstandsprüfung ausschaltest, verschwindet die Liste.

<img src="bilder/fund-vergleich.png" width="370" alt="Vergleich zweier Armbrüste mit Handlungsempfehlung und Merkliste">

- Die Waffen-DPS vergleichen Trefferwerte und Angriffstempo mit einfachen Waffen derselben Art auf deinem Level. Skills, Nachladen, Spielweise und besondere Effekte von Uniques können das Ergebnis im Kampf ändern. Prüfe deinen benutzten Skill im Spiel mit G.
- Vor einem nahen Aktboss warnt Vadem auch bei unvollständigen Daten, wenn ein Tausch gerade die benötigte Resistenz kostet. Den aktuellen Gesamtwert zeigt das Spiel mit C. Ein dauerhafter Bonus wie der von Beira kann unabhängig davon schon früher offen sein.
- Bei einer weißen Ringbasis ist die Aufwertung zufällig. Vadem kennt weder den Inhalt der Truhe noch den aktuellen Vorrat der Händler.
- Unter **Deine Werte** nennt Vadem den in PoB ausgewählten Skill und, falls enthalten, die Beiträge aus Full DPS. Diese können den ausgewählten Skill bereits enthalten. Die Vorschau vergleicht zwei PoB-Stände nur für denselben Skill, dasselbe bekannte Gegnerlevel und einen übereinstimmenden Konfigurationssatz. Auch andere Unterschiede zwischen den Builds können sich auf diese Zahlen auswirken. Nach einem manuellen Ausrüstungswechsel verschwinden alte Schadenszahlen bis zum nächsten passenden Import. Ein ausgewiesenes Gegnerlevel mehr als drei Stufen über der importierten Figur blendet den PoB-Schadenswert aus. Das ist eine Plausibilitätsregel. Auch bei passendem Level kann in PoB ein anderer Skill ausgewählt sein.
- Bei einem passenden Skill ab Stufe 5 unterscheidet Vadem in Akt 1 zwischen dem Weg zum Henker, der Befreiung von Leitis und der Abholung. **Bei Leitis abgeholt** unter **Skills** bestätigt nur die Abholung. Ob der Gem noch vorhanden ist, lässt sich daraus nicht ableiten.

## Werkbank in Akt 1

Öffne im Clearfell Encampment bei Renly die Salvage Bench. Wenn du dort zerlegen kannst, wähle **Werkbank schon nutzbar**. Vadem lässt den Umweg dann für diese Figur aus. Das bestätigt weder die Abgabe noch den Inhalt der Truhe. **Wieder öffnen** nimmt die Antwort zurück.

Wenn die Werkbank fehlt, prüfe die Smithing Tools im Inventar. Gib sie Renly oder hole sie in Ogham Village. Die Blacksmith’s Chest und die Blank Rune sind davon getrennt. Das Betreten des Gebiets und ein beiläufiger Dialog belegen keinen Fund.

<img src="bilder/werkbank.png" width="370" alt="Werkbank prüfen, bei Bedarf Smithing Tools besorgen">

## Weitere Spielmenüs

Unter **Einstellungen → Fenster des Spiels** den Buchstaben oder die Ziffer des Spielmenüs bei „Links“, „Rechts“ oder „Vollbild“ eintragen. Je Seite gibt es zwei freie Einträge. Vadem rückt bei einem Vollbildmenü an den näheren Rand. Ein Mausklick im Spiel ist für Vadem unsichtbar. Bei einer falschen Position setzt **Esc** den vermuteten Fensterzustand zurück, wenn kein Chat offen ist.

## Technische Orientierung und Prüfung

Die Bilder stammen aus Vadem mit künstlichen Testfiguren. Für die Umsetzung haben wir folgende Ansätze verglichen.

| Quelle | Was in Vadem daraus folgt | Grenze |
|---|---|---|
| [Exiled Exchange 2, Parser](https://github.com/Kvan7/Exiled-Exchange-2/blob/HEAD/renderer/src/parser/Parser.ts) | Erkennen, einem Platz zuordnen und übernehmen sind getrennte Schritte. | Eine Kopie belegt keinen getragenen Gegenstand. |
| [ExileLens, Vergleich](https://github.com/arewoz/ExileLens/blob/HEAD/src/exilelens/items/compare.py) | Einen Fund gegen den aktuellen Stand prüfen. Nach einem Wechsel alte Ergebnisse verwerfen. | Vadem vergleicht lesbare Werte und Abhängigkeiten. Individuelle Modifikatoren können offenbleiben. |
| [Path of Building 2, CalcTools](https://github.com/PathOfBuildingCommunity/PathOfBuilding-PoE2/blob/cce19dded62c037ef570ebbcb7080dc18adb83cb/src/Modules/CalcTools.lua) | Waffenanforderungen, Skillteile und Bedingungen für Supports aus den Daten von PoB 0.28.1. Die Reihenfolge von AND, OR und NOT bleibt erhalten. Bei Armbrüsten werden Munition und Geschoss getrennt geprüft. | Bei unbekannten oder typverändernden Supports und Minion-Sonderfällen verzichtet Vadem auf die allgemeine Typwarnung. Die Prüfung deckt keine komplette Rotation ab. |
| [PoB2, Build-Format](https://github.com/PathOfBuildingCommunity/PathOfBuilding-PoE2/blob/cce19dded62c037ef570ebbcb7080dc18adb83cb/src/Modules/Build.lua) und [pob-web](https://github.com/krauthaufen/pob-web) | Dieselbe Importlogik für exportierte Codes und lokal gespeicherte Builds. PoB liefert die berechneten Zahlen. | Für einen echten DPS-Vergleich mit einem beliebigen Fund müsste die gesamte Berechnung samt Konfiguration erneut laufen. Vadem führt keinen fremden Build-Code aus. |

Die Daten erzeugt [Daten.java](../werkzeug/Daten.java) aus den bereits verwendeten PoB2-Quellen. Siehe [Bauanleitung](../BAUEN.md) und die mitgelieferte MIT-Lizenz. Für Renly wurden [Questdaten](https://pathofexile2.th.gl/db/quests/quest_renlystools), [Gebietsdaten](https://poe2db.tw/Ogham_Village) und ein [Guide zur Freischaltung je Liga](https://www.gamesteed.org/guide/path-of-exile-2-how-to-salvage-and-disenchant-items) abgeglichen. Der Guide allein reicht nicht, um bei einer neuen Figur die Freischaltung anzunehmen.

Ein direkter Kontozugriff wäre ein separates Projekt mit [GGG-Registrierung und Autorisierung](https://www.pathofexile.com/developer/docs). Die Sammelansicht bekommt nur bereits freigegebene Kopien über denselben Weg wie der Einzelvergleich. Sie liest weder Bildschirm noch Speicher und sendet keine Tastendrücke.

Mit JDK 25 nach dem Build decken AdviceTest, SnapshotTest, PanelsTest, StagesTest, BonusTest, GearTest und SwapTest die geänderten Abläufe ab. Vor einer Veröffentlichung unter Windows mit laufendem Spiel prüfen, ob beim Wechsel von schmal zu breit am rechten Rand alle Bedienelemente erreichbar bleiben, ob die zusätzlichen Tasten im Chat ignoriert werden und ob die Sammelansicht mit beiden Einstellungen für Strg+C funktioniert.
