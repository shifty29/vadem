# Ausrüstung und Charakter

Unter **Charakter** stehen die drei wichtigsten Änderungen oben im goldenen Rahmen. **3 von 4** heißt, dass drei Änderungen sichtbar sind und du eine weitere aufklappen kannst. Darunter folgen die Seiten deiner Figur und am Ende die Knöpfe zum Aktualisieren. Unbekannte Teile zählen nicht als Schwachstellen. **Großansicht** verbreitert den Charakterbereich im selben Overlay. „Jetzt“ bleibt schmal.

<img src="bilder/charakter-manager.png" width="370" alt="Drei konkrete Änderungen, darunter die Seiten der Figur und die Knöpfe zum Aktualisieren">

Über [Charakter → Build-Analyse](build-analyse.md) prüfst du die Spielweise, den gesamten Passivbaum und den Effekt eines Tauschs auf deinen Skill.

## Ausrüstung ohne PoB erfassen

1. Stelle das Spiel auf Englisch. Schalte unter **Charakter → Ausrüstung** die Gegenstandsprüfung ein. Öffne **Mehrere Teile erfassen**. Bestätige bei der Nachfrage die Figur. Solange ihr Name fehlt, kannst du einzelne Funde prüfen.
2. Wähle vor dem Kopieren den **Waffensatz** und bei Waffen die Hand. Schild, Fokus und Köcher gehören zur Zweithand des gewählten Satzes. Bei Ringen wählst du die Seite, bei Charms die Nummer. Wähle den dritten Ring nur, wenn du diesen Platz im Spiel hast.
3. Zeige im Spiel auf das getragene Teil und drücke **Strg+C**. Ist die direkte Anzeige aus, drücke danach die Prüftaste, normalerweise **F6**. Prüfe den Platz in der Vorschau. Ein Klick auf eine Karte entfernt nur diesen Eintrag. Kopiere dann das nächste Teil.
4. Bei gleichlautenden Teilen an zwei Plätzen wähle **Weiteres Exemplar bestätigen** oder **Kopie ignorieren**. Für freie Plätze gibt es **Weiteren Platz als leer markieren**. Übersprungene Plätze behalten ihren bisherigen Stand.
5. Prüfe die Figur, die bisherigen Teile und die Vorschau. **Alle übernehmen** speichert die Änderungen gemeinsam. **Verwerfen** oder der Wechsel auf eine andere Seite beendet die Vorschau. **Nur Leiste** hält sie offen.

<img src="bilder/sammeln.png" width="620" alt="Vorschau mit Armbrust, Stiefeln, linkem Ring und einem ausdrücklich leeren rechten Platz">

**Beispiel für Satz II.** Du trägst jetzt eine Armbrust. Vadem kennt dort noch Keule und Schild. Wähle Satz II und Haupthand, kopiere die Armbrust und prüfe den angezeigten Schild. Ist er abgelegt, wähle **Zweithand in Satz II ist jetzt leer**. Erst dann kannst du beides zusammen übernehmen. Satz I bleibt unverändert.

**Gürtel und Charms.** Kopiere den Gürtel mit der Zahl seiner Plätze. Vadem berücksichtigt bis zu sechs Plätze, einen bekannten Zusatzplatz durch Hunter's Talisman und die Sperre durch Oasis. Fehlt eine Zahl oder widersprechen sich Angaben, prüfe den Gürtel erneut. Wechsle bei einem kleineren Gürtel die betroffenen Charms in der Vorschau oder bestätige die frei gewordenen Plätze. Ein Teilimport, der einen getragenen Charm auslässt und seinen Platz abschaffen würde, lässt Gürtel und Charms unverändert. Ein ausdrücklich leerer Platz im Import zählt als eigene Angabe.

**Letzte Erfassung zurücknehmen** steht unter **Charakter → Ausrüstung** auch nach einem Neustart für die bestätigte Figur bereit. Nachträglich einzeln bearbeitete Plätze bleiben erhalten. Bei Waffen betrifft das beide Hände desselben Satzes, bei Charms die gesamte Gruppe mit dem Gürtel. Eine neue Erfassung mit Änderungen ersetzt den letzten Rücknahmestand. Das Einlesen aus PoB und dessen Rücknahme beenden diesen Stand. Die Erfassung selbst lässt die eigene Rücknahme des letzten PoB-Imports bestehen.

Die Zwischenablage enthält weder den Waffensatz noch die Bestätigung, dass du das Teil trägst. Kopiere in dieser Ansicht nur getragene Teile. Bei einem Speicherfehler bleibt die Vorschau zur erneuten Prüfung offen.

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

**Letztes Einlesen zurücknehmen** steht unter **Charakter → Charakter einlesen**. Wenn du später einen Ring ersetzt hast, bleibt der neue Ring erhalten. Passt ein später erfasster Charm nicht mehr zum früheren Gürtel oder würde eine frühere Waffe die neue Zweithand verdrängen, bleibt alles unverändert. Prüfe den genannten Platz. Möchtest du beide Änderungen rückgängig machen, wähle zuerst **Letzte Erfassung zurücknehmen** unter **Ausrüstung** und dann **Letztes Einlesen zurücknehmen**.

Bei einem Speicherfehler prüfe den Datenordner und versuche es erneut. Nach einem unterbrochenen Einlesen prüft Vadem beim nächsten Start den zugehörigen Eintrag im Verlauf, bevor es den vorbereiteten Stand verwendet.

## Behalten oder ersetzen

Wähle einen Platz im Raster. **Unbekannt** bedeutet, dass der Vergleich noch fehlt. **Leer** ist eine bestätigte Angabe. **Gut**, **Prüfen** und **Schwach** sind Einschätzungen der bekannten Werte auf deinem Level. Auch ein gutes Teil kann beim Wechsel die Voraussetzungen eines anderen Teils kosten.

Bei Angriffswaffen zeigen zwei Balken den Waffenschaden pro Sekunde. Im Beispiel erreicht die getragene Armbrust **51 Waffen-DPS**, die stärkste gewöhnliche Basis derselben Art bis Level 14 **26 Waffen-DPS**. Die 26 sind ein Vergleichswert, kein Ziel für deinen Skill. Nutze **G**, um vor und nach einem Wechsel denselben Angriff zu vergleichen. Auch Support Gems, Nachladen und die Zeit, in der du dem Boss ausweichst, beeinflussen den tatsächlichen Schaden.

Öffne ein getragenes Teil für die Begründung und Ziele beim nächsten Fund. Kopiere einen Fund außerhalb der Sammelansicht für den direkten Vergleich. „Trage ich“ aktualisiert den Platz erst nach deiner Bestätigung.

<img src="bilder/ausruestungsmanager.png" width="620" alt="Aufgeklappte Armbrust mit Qualität, Runenplatz und Vergleich zur einfachen Basis">

Mit **Für diese Sitzung merken** bleiben bis zu drei Funde für diese Figur im Arbeitsspeicher. Öffne sie unter **Gemerkte Funde** erneut. Bei Waffen bleibt der gewählte Platz beim Öffnen erhalten, solange der Satz noch belegt ist. Beim Öffnen berechnet Vadem den Vergleich mit deiner jetzigen Ausrüstung neu. **Trage ich** ist eine eigene Entscheidung. Bei erneuter Anmeldung, beim Figurenwechsel und beim Ausschalten der Gegenstandsprüfung verschwindet die Liste.

<img src="bilder/fund-vergleich.png" width="370" alt="Vergleich zweier Armbrüste mit Handlungsempfehlung und Merkliste">

- Die Waffen-DPS vergleichen Trefferwerte und Angriffstempo mit einfachen Waffen derselben Art auf deinem Level. Skills, Nachladen, Spielweise und besondere Effekte von Uniques können das Ergebnis im Kampf ändern. Prüfe deinen benutzten Skill im Spiel mit G.
- Vor einem nahen Aktboss warnt Vadem auch bei unvollständigen Daten, wenn ein Tausch gerade die benötigte Resistenz kostet. Den aktuellen Gesamtwert zeigt das Spiel mit C. Ein dauerhafter Bonus wie der von Beira kann unabhängig davon schon früher offen sein.
- Bei einer weißen Ringbasis ist die Aufwertung zufällig. Vadem kennt weder den Inhalt der Truhe noch den aktuellen Vorrat der Händler.
- Unter **Deine Werte** nennt Vadem den in PoB ausgewählten Skill und, falls enthalten, die Beiträge aus Full DPS. Diese können den ausgewählten Skill bereits enthalten. Die Vorschau vergleicht zwei PoB-Stände nur für denselben Skill, dasselbe bekannte Gegnerlevel und einen übereinstimmenden Konfigurationssatz. Auch andere Unterschiede zwischen den Builds können sich auf diese Zahlen auswirken. Nach einem manuellen Ausrüstungswechsel verschwinden alte Schadenszahlen bis zum nächsten passenden Import. Ein ausgewiesenes Gegnerlevel mehr als drei Stufen über der importierten Figur blendet den PoB-Schadenswert aus. Das ist eine Plausibilitätsregel. Auch bei passendem Level kann in PoB ein anderer Skill ausgewählt sein.
- Bei einem passenden Skill ab Stufe 5 unterscheidet Vadem in Akt 1 zwischen dem Weg zum Henker, der Befreiung von Leitis und der Abholung. **Bei Leitis abgeholt** unter **Skills** bestätigt nur die Abholung. Ob der Gem noch vorhanden ist, lässt sich daraus nicht ableiten.

## Wenn ein Teil andere Teile mitträgt

Ein Ring gibt dir 22 Geschick. Von deinen 61 bleiben ohne ihn 39. Deine Brustrüstung braucht 40 und gibt selbst 18 Stärke. Fällt sie aus, bleiben von 50 Stärke nur 32. Damit fehlt auch der Waffe die Voraussetzung von 40 Stärke. Brauchst du den anderen Ring für nichts davon und verbessert der Fund alle verglichenen Werte, zeigt Vadem diesen Platz zuerst. Der Vergleich ändert deine Ausrüstung erst mit **Trage ich**.

Unter **Weitere Folgen und Alternativen** findest du bei langen Warnungen die betroffenen Skills und mögliche Ersatzquellen. Prüfe mit **C** die Werte und mit **G** die Skills. Vadem verfolgt die bekannten festen Boni im eingelesenen Waffensatz. Unbekannte Teile, besondere Regeln und prozentuale Änderungen können die tatsächliche Wirkung verändern.

<img src="bilder/ring-folgen.png" width="370" alt="Ringvergleich mit Verlust von Geschick, Stärke und Spirit am linken Platz">

## Werkbank in Akt 1

Öffne im Clearfell Encampment bei Renly die Salvage Bench. Wenn du dort zerlegen kannst, wähle **Werkbank schon nutzbar**. Vadem lässt den Umweg dann für diese Figur aus. Das bestätigt weder die Abgabe noch den Inhalt der Truhe. **Wieder öffnen** nimmt die Antwort zurück.

Mit einem Blacksmith’s Whetstone erhöhst du die Qualität einer physischen Angriffswaffe. Für Rüstung verwendest du Armourer’s Scrap. Das Material wird dabei verbraucht. Zum Zerlegen an der Werkbank eignen sich überzählige Waffen oder Rüstungsteile mit Qualität. Das zerlegte Teil geht verloren. Fehlen Attribute oder Resistenzen, hilft die Qualitätsverbesserung dagegen nicht.

Wenn die Werkbank fehlt, prüfe die Smithing Tools im Inventar. Gib sie Renly oder hole sie in Ogham Village. Die Blacksmith’s Chest und die Blank Rune sind davon getrennt. Das Betreten des Gebiets und ein beiläufiger Dialog belegen keinen Fund.

<img src="bilder/werkbank.png" width="370" alt="Werkbank prüfen, bei Bedarf Smithing Tools besorgen">

## Einen Fund in mehreren Waffensätzen prüfen

Sind mehrere Waffensätze bekannt, wähle beim Fund den Satz und bei zwei Waffen die Hand. Der helle Rand zeigt die Auswahl. **Trage ich** speichert den Fund erst nach deiner Bestätigung am angezeigten Platz.

Ein Fund mit 45 Waffen-DPS bringt bei einer Waffe mit 60 Waffen-DPS einen Verlust von 15. Bei einer zweiten mit 20 Waffen-DPS gewinnt dieselbe Figur 25 Waffen-DPS. **DPS-Tipp** markiert den größten Zuwachs ohne erkannten Nachteil in den geprüften Waffenwerten. Prüfe auch die Auswirkungen auf deinen Skill, die zweite Hand und deine Schutzwerte.

Wähle **Skill-Schaden vergleichen** für die Details zum geöffneten Fund. Ist dein Hauptskill in diesem Satz deaktiviert, kann Vadem einen eingelesenen Angriff zeigen, der nur für diesen Satz vorgesehen ist. Deine gespeicherte Skillwahl bleibt erhalten. Wenn die Daten für einen Treffer fehlen, prüfe den Angriff im Spiel mit G.

## Wenn Vadem den Gegenstandstext verdeckt

Bei eingeschaltetem Ausweichen hält Vadem nach der Inventartaste neben dem Inventar möglichst noch eine Inventarbreite frei. Unter **Einstellungen → Fenster des Spiels → Platz für Itemtext** kannst du den Abstand von 0 bis 200 % ändern. Bei 0 % bleibt nur Platz für das Inventar. Vadem schätzt die Breite aus der Bildschirmhöhe. Wo der Text im Spiel erscheint, kann es nicht sehen.

- **Anderer Rand** schiebt die Anleitung vorübergehend auf die andere Seite.
- **Nur Leiste** lässt einen kleinen Knopf stehen. Mit **Weiterlesen** kommst du zum gewählten Fund und zur gleichen Lesestelle zurück. Beides geht beim Fundvergleich auch ohne eingerichtete Spielmenüs.
- Du hast das Inventar mit der Maus geschlossen? **Wie vorher** stellt den bisherigen Fensterplatz wieder her. Auch die Inventartaste zum Schließen oder **Esc** außerhalb des Chats beenden das Ausweichen, wenn es eingeschaltet ist.

Die beiden gespeicherten Plätze bleiben dabei erhalten. Ziehst du die Anleitung selbst an eine andere Stelle, änderst du den gewählten Platz.

Beim Wechsel der Figur verwirft Vadem eine noch ausstehende Kopie. Warte, bis du ein Gebiet betreten hast und die Figur feststeht. Bestätige bei Bedarf den Namen oben im Fenster und kopiere den Gegenstand erneut.

## Weitere Spielmenüs

Unter **Einstellungen → Fenster des Spiels** den Buchstaben oder die Ziffer des Spielmenüs bei „Links“, „Rechts“ oder „Vollbild“ eintragen. Je Seite gibt es zwei freie Einträge. Vadem rückt bei einem Vollbildmenü an den näheren Rand. Ein Mausklick im Spiel ist für Vadem unsichtbar. Bei einer falschen Position setzt **Esc** den vermuteten Fensterzustand zurück, wenn kein Chat offen ist.

## Daten und Grenzen

Die Bilder zeigen Testfiguren. Die Kopie eines Gegenstands reicht für eine Vorschau. Vadem prüft lesbare Werte und Abhängigkeiten. Besondere Eigenschaften können offenbleiben.

Die Regeln zu Waffen und Supports verwenden die [Skilldaten von PoB 0.28.1](https://github.com/PathOfBuildingCommunity/PathOfBuilding-PoE2/blob/cce19dded62c037ef570ebbcb7080dc18adb83cb/src/Modules/CalcTools.lua). Bei Armbrüsten werden Munition und Geschoss getrennt geprüft. Bei unbekannten oder typverändernden Supports und besonderen Begleitern kann die Typwarnung entfallen.

Exportierte Codes und lokale Dateien im [PoB2-Format](https://github.com/PathOfBuildingCommunity/PathOfBuilding-PoE2/blob/cce19dded62c037ef570ebbcb7080dc18adb83cb/src/Modules/Build.lua) liefern gespeicherte Werte. Vadem führt keinen fremden Build-Code aus. Für den Vergleich vollständiger Skill-DPS brauchst du zwei passende Rechnungen. Siehe [Build-Analyse](build-analyse.md).

Die Daten erzeugt [Daten.java](../werkzeug/Daten.java) aus den bereits verwendeten PoB2-Quellen. Siehe [Bauanleitung](../BAUEN.md) und die mitgelieferte MIT-Lizenz. Für Renly wurden [Questdaten](https://pathofexile2.th.gl/db/quests/quest_renlystools), [Gebietsdaten](https://poe2db.tw/Ogham_Village) und ein [Guide zur Freischaltung je Liga](https://www.gamesteed.org/guide/path-of-exile-2-how-to-salvage-and-disenchant-items) abgeglichen. Der Guide allein reicht nicht, um bei einer neuen Figur die Freischaltung anzunehmen.

Ein direkter Kontozugriff wäre ein separates Projekt mit [GGG-Registrierung und Autorisierung](https://www.pathofexile.com/developer/docs). Die Sammelansicht bekommt nur bereits freigegebene Kopien über denselben Weg wie der Einzelvergleich. Sie liest weder Bildschirm noch Speicher und sendet keine Tastendrücke.

Mit JDK 25 nach dem Build decken AdviceTest mit GearCaptureTest, SnapshotTest, PanelsTest, StagesTest, BonusTest, GearTest und SwapTest die geänderten Abläufe ab. Vor einer Veröffentlichung unter Windows mit laufendem Spiel prüfen, ob beim Wechsel von schmal zu breit am rechten Rand alle Bedienelemente erreichbar bleiben, ob die zusätzlichen Tasten im Chat ignoriert werden und ob die Sammelansicht mit beiden Einstellungen für Strg+C funktioniert.

### Fenster unter Windows prüfen

1. Stelle die Anleitung an den rechten Rand und öffne das Inventar mit der eingestellten Taste. Zeige auf Gegenstände ganz links und rechts. Blende einen breiten Vergleich ein. Prüfe den Abstand bei 0, 100 und 200 %.
2. Wähle die Zweithand im dritten Satz, scrolle und probiere **Anderer Rand**, **Nur Leiste** und **Weiterlesen**. Schließe das Inventar einmal mit der Maus und wähle **Wie vorher**. Wiederhole mit der Inventartaste und mit **Esc**. Prüfe Fenstergröße, Position, Hand und Lesestelle.
3. Öffne Charakter und Inventar nacheinander. Prüfe den Wechsel zu Passivbaum, Suche und Chat. Wechsle mit Alt+Tab aus dem Spiel und zurück. Die Anleitung darf keine Eingabe abfangen. Ein mit F8 ausgeblendetes Fenster muss ausgeblendet bleiben.
4. Wiederhole den Ablauf schmal und breit bei 100, 125 und 150 % auf einem Bildschirm und auf zwei WQHD-Bildschirmen mit unterschiedlicher Skalierung. Lege einen Platz links vom Hauptbildschirm an. Prüfe beide Plätze nach einem Neustart und nach Abziehen des zweiten Bildschirms.
5. Kopiere ein Teil und wechsle sofort das Fenster oder die Figur. Ist der Wechsel schon im Log angekommen, darf der alte Auftrag keinen Fund öffnen. Prüfe nach der Rückkehr mit einer neuen Kopie auch die Sammelansicht.
6. Erfasse zwei Waffen in Satz III, einen gleichlautenden zweiten Ring und einen Gürtel mit mehreren Charms. Entferne eine Vorschaukarte und kopiere sie erneut. Lege in Satz II eine Armbrust statt Keule und Schild fest. Prüfe den Namen der Zweithand, bestätige den leeren Platz und vergleiche nach dem Speichern alle drei Sätze.
7. Erfasse einen kleineren Gürtel. Prüfe vor dem Speichern die betroffenen Charm-Plätze. Ändere danach einen Ring einzeln und starte neu. Nimm die letzte Erfassung zurück. Gürtel und Charms sollen wieder dem früheren Stand entsprechen, der Ring der späteren Änderung. Prüfe den Ablauf auch mit einer zweiten Figur und einer erneuten Anmeldung kurz vor dem Klick.
8. Lies eine Figur mit größerem Gürtel ein und belege einen neu verfügbaren Charm-Platz. Prüfe nach dem Neustart, dass die Rücknahme des Einlesens den Konflikt nennt. Nimm zuerst die Erfassung zurück und dann den Import. Prüfe nach einem weiteren Neustart Gürtel und Charms.
9. Öffne **Build-Analyse → Schaden** mit zwei Waffensätzen. Prüfe einen freigegebenen und einen gesperrten Satz sowie zwei lokale PoB-Dateien. Tausche anschließend einen Ring. Die alte Skill-DPS der Figur muss verschwinden, der getrennte Dateivergleich bleibt verfügbar.
10. Vergleiche einen Ring, dessen Austausch eine Attributgrenze unterschreitet. Kontrolliere die angezeigten Folgen und klappe die Alternativen auf und zu. Öffne anschließend einen anderen Fund und prüfe, ob die alte Auswahl verschwunden ist.
11. Zeige eine Einhandwaffe mit Schild und dann eine Zweihandwaffe. Vergleiche die Feuerresistenz mit C. Wiederhole die Probe mit einem Waffensatz, in dem der Schild bleiben darf. Prüfe bei fehlender Zweithand, dass Vadem keinen Verlust erfindet.
