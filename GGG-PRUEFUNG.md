# Hält sich Vadem an die Regeln von GGG?

Stand: 30.12.2026, Version 1.22.0. Regeln: https://www.pathofexile.com/developer/docs (Abschnitte „Third-Party Policy“ und „Developer Guidelines“).

GGG erlaubt Programme, die getrennt vom Spiel laufen, sieht sie aber nicht gern. Wörtlich steht dort: „While not encouraged, these are permitted.“ Eine Garantie gibt GGG keinem Programm, und die Regeln können sich ändern. Diese Prüfung zeigt, dass Vadem alles meidet, was dort heute verboten ist.

| Regel von GGG | Was Vadem macht | Womit geprüft |
|---|---|---|
| Kein Programm, das in das Spiel oder seine Dateien eingreift | Eigenes Programm mit eigenen Fenstern. Kein Zugriff auf den Spielprozess, kein Speicher, keine Änderung an Spieldateien | Test `Rules`: Das fertige Programm darf nur benutzen, was dort ausdrücklich erlaubt ist |
| Logdatei lesen nur, wenn der Spieler weiß, was mit den Daten passiert | Beim ersten Start steht, was gelesen und gespeichert wird. Vor „Einverstanden“ wird das Log nicht gelesen | Test `Everyday`, Phase 1 |
| Keine Makros, keine automatischen Eingaben | Es gibt keine Funktion, die Tasten oder Klicks erzeugt. Tipps, Hilfe und Fragen sind nur Text in Vadems eigenem Fenster, handeln tust du selbst. Sie kennen nur, was in der Logdatei steht, was du selbst gezeigt hast und was in deiner Build-Datei steht | Test `Rules`: `java.awt.Robot` ist gesperrt, und außer den sieben Windows-Funktionen unten ist keine erlaubt |
| Bildschirm oder Zwischenablage höchstens einmal pro Tastendruck, und der Spieler weiß, was damit passiert | Den Bildschirm liest Vadem nie. Die Zwischenablage nur, wenn du selbst die Taste dafür drückst, in Vadem auf „Einfügen“ klickst oder, falls du das eigens erlaubt hast, im Spiel Strg+C drückst, und dann genau einmal. Meldet das Spiel nach Strg+C einen Fokusverlust oder eine neue Anmeldung, verwirft Vadem den Auftrag. Auch bei unklarer Figur oder entzogener Freigabe entfällt der ausstehende Lesezugriff. Fehlt das Log in diesem Moment, liegt dort ein anderes oder fängt es von vorn an, auch nicht. Dann sieht Vadem bei keiner Taste des Spiels mehr nach, bis das Spiel sich wieder meldet. Die Grenze davon: Ob das Spiel vorn ist, weiß Vadem nur aus dessen Log. Schreibt das Spiel diese Zeile gar nicht oder erst später als 0,15 Sekunden nach Strg+C, merkt Vadem es nicht. Die Taste gibt es erst, wenn du sie unter „Charakter“, „Ausrüstung“ einschaltest. Kopieren tust du selbst. Was weder ein Gegenstand aus dem Spiel noch ein Code aus Path of Building ist, wird sofort verworfen. Gespeichert wird nur, was du danach bestätigst. Beim Einzelvergleich bleibt das letzte Teil im Arbeitsspeicher. In der Sammelansicht bleiben die ausgewählten Teile bis zur Bestätigung oder zum Verlassen der Vorschau im Arbeitsspeicher. Beim Entzug der Freigabe und beim Charakterwechsel wird die Vorschau verworfen. Vom zuletzt übernommenen Code aus Path of Building bleibt nur eine Prüfzahl, an der Vadem denselben Code wiedererkennt | Test `Rules`: Nur die Klasse `Clip` kommt an die Zwischenablage, auf Änderungen lauschen kann sie nicht. Gelesen wird an genau drei Stellen in `App`: bei der Taste, beim Knopf „Einfügen“ und nach Strg+C, jeweils einmal. Hinein legt sie nur den Suchtext für den Händler, wenn du auf „Kopieren“ klickst. Einfügen tust du selbst. Test `GearTest`: Bei sechs Arten, wie das Log unterbrochen sein kann, liest Vadem nichts und holt auch nichts nach. Test `PanelsTest`: Dann fragt es Windows auch nach keiner Taste. Tests `GearTest` und `SnapshotTest`: ohne Zustimmung aus, ohne Bestätigung wird nichts gemerkt |
| Keine undokumentierten Schnittstellen, kein Abgreifen der Website | Mit Servern von GGG spricht das Programm nie. Den Charakter holt Path of Building über die offizielle Schnittstelle, mit deiner Anmeldung auf der Seite von GGG. Du gibst Vadem den kopierten Code oder wählst eine gespeicherte PoB2-Datei aus. Vadem braucht weder Passwort noch Konto. Auf Wunsch öffnest du den externen Dienst PoB Web in deinem Browser. Vadem übergibt nur die feste Startadresse ohne Spieldaten und erhält keine Anmeldedaten. Nur wenn du es erlaubst, fragt es beim Start GitHub nach der neuesten Version, und nur wenn du dann auf „Aktualisieren“ klickst, lädt es das Installationsprogramm von dort und startet es. Knöpfe öffnen die Website, GitHub oder die Seite, die in deiner Build-Datei steht (nur https), in deinem Browser | Test `Rules`: Netzwerk nur in der Klasse `Updates`, nur mit der Adresse von Vadem bei GitHub, ohne Möglichkeit, etwas hochzuladen. Test `UpdateCheck`: Stimmt die Prüfsumme nicht, wird nichts gestartet |
| Pflichthinweis, dass GGG nicht dahintersteht | Beim ersten Start, unter „Nachschlagen“, „Über Vadem“, im Installationsprogramm und in der LIESMICH.txt | Test `Rules` und Sichtprüfung |
| Nicht wie ein Produkt von GGG aussehen, keine Logos | Eigener Name, eigenes Zeichen, eigene Farben und freie Schriften | Sichtprüfung |
| Keine Bilder oder Texte aus dem Spiel verbreiten | Alle Zeichen und Bilder sind selbst gestaltet, Texte in eigenen Worten. Namen von Gebieten und Bossen sind nur genannt | Sichtprüfung der Bilder in `programm/bilder` |
| Kein Geld | Kostenlos, keine Werbung | |

## Was der Test kann und was nicht

`Rules` liest das übersetzte Programm und vergleicht jede benutzte Java- und Windows-Funktion mit einer Erlaubnisliste. Er läuft bei jeder Änderung und vor jeder Veröffentlichung, dort an der `Vadem.jar`, die in der Setup-Datei steckt. Er beweist nicht, dass das Programm fehlerfrei ist, und er prüft nicht das mitgelieferte Java.

## Windows-Funktionen

Java kann drei Dinge unter Windows nicht selbst. Dafür ruft `Native.java` genau sieben Funktionen von Windows auf:

- `FindWindowW`, `GetWindowLongPtrW`, `SetWindowLongPtrW`: nur für das eigene Kartenfenster, gesucht über den eigenen Titel. Damit gehen Mausklicks durch die Karte hindurch.
- `RegisterHotKey`, `UnregisterHotKey`, `PeekMessageW`: melden bis zu vier Tasten bei Windows an (Karte, Anleitung, zweiter Fensterplatz, Gegenstand prüfen) und nur, solange das Spiel vorn ist. Die Taste zum Prüfen ist zusätzlich zusammen mit Strg angemeldet, damit sie auch gilt, wenn man Strg nach dem Kopieren noch hält. Sie wirken nur auf die eigenen Fenster. Ans Spiel geht nichts.
- `GetAsyncKeyState`: Damit fragt Vadem, ob eine Taste gerade gedrückt ist. Das gibt es nur, wenn du „Einschalten“ geklickt hast, nur solange das Spiel vorn ist, und nur für die Tasten, die Inventar, Charakter, Skills, Passivbaum und Weltkarte öffnen, und bis zu sechs selbst zugewiesene Buchstaben oder Ziffern für weitere Menüs, dazu Strg, Alt, Enter und Esc. Die zusätzlichen Belegungen sind anfangs ausgeschaltet. Damit rückt das eigene Fenster zur Seite, und nach Strg+C zeigt es das kopierte Teil. Die Tasten kommen im Spiel an wie immer. Vadem merkt sich keine, schreibt keine auf und fragt nach keiner anderen (Test `PanelsTest`).

## Ansagen der Bosse

Manche Bosse rufen einen Satz, bevor sie angreifen. Das Spiel schreibt ihn in die Logdatei. Vadem wertet ihn erst nach einem Tod aus und erklärt dann, welcher Angriff es war. Während des Kampfes meldet es sich bewusst nicht. Die Sätze selbst stehen auch vorher unter „Mehr dazu“.

Bei allen anderen Bossen weiß die Anleitung nicht, was ein Satz bedeutet. Dann zeigt Vadem nach einem Tod nur, was höchstens zehn Sekunden davor zu hören war, und zählt mit, ob es wieder derselbe Satz ist.

## Chat und andere Spieler

In der Logdatei stehen auch Chat und Namen anderer Spieler. Gemerkt werden davon nur zwei Arten von Zeilen: Sätze eines Bosses, solange man in dem Gebiet ist, in dem man gegen ihn kämpft, und Sätze der Story, an denen Vadem einen Fortschritt erkennt. Kennt die Anleitung den Sprecher nicht, bleibt nur dieser eine Satz, ohne Namen und ohne alles Übrige. Namen anderer Spieler, die aufsteigen oder sterben, werden nicht gespeichert, und was ältere Versionen davon gemerkt haben, nimmt Vadem beim Start heraus (Tests `BuildTest` und `LogTest`). Bekommt ein Mitspieler einen Bonus, zählt der nicht. Ob das Spiel gerade vorn ist, erkennt Vadem nur an der technischen Zeile des Spiels, nie an einem Gespräch mit demselben Text (Test `ReplayTest`).

## Lokale PoB-Datei und Vergleiche

Unter **Charakter einlesen** öffnet Vadem eine ausdrücklich ausgewählte PoB2-XML-Datei bis 8 MB. Der Knopf für das erneute Einlesen verwendet den Pfad aus der aktuellen Sitzung. Vadem durchsucht keine Ordner nach Figuren, überwacht die Datei nicht und schreibt nicht hinein. Die Auswertung liest die Datenfelder als Text. Sie führt keine Skripte oder externen Verweise aus. Der bestätigte Stand und ein Prüfwert landen wie beim PoB-Code in den Einstellungen. Die Merkliste für Funde bleibt im Arbeitsspeicher. Figurenwechsel und das Ausschalten der Gegenstandsprüfung leeren sie.

**Build-Analyse → Schaden** vergleicht zwei ausdrücklich gewählte PoB2-Dateien lokal. Die Werte für A und B bleiben im Arbeitsspeicher, bis du den Vergleich löschst, die Figur wechselst oder Vadem schließt. Die manuelle Skillwahl speichert Vadem wie die anderen Einstellungen pro Figur. Die Grafik des Passivbaums verwendet die mitgelieferten Daten und den bekannten Stand der Figur. Klicks ändern nur die Anzeige und die Zielwahl in Vadem.

## Schreibzugriffe

Nur die Klasse `Storage` schreibt, und nur nach `%APPDATA%\Vadem`. Sie löst vorher alle Verweise auf und lehnt jeden Ordner ab, der in einem Ordner namens „Path of Exile“ liegt oder über dem eine `logs\Client.txt` steht. Verweise an Stelle der eigenen Dateien folgt sie nicht. Das Installationsprogramm lehnt einen Ordner mit „Path of Exile“ oder „PathOfExile“ im Pfad ebenfalls ab.

Builds, die als ZIP kommen, liest Vadem nur im Speicher. Es entpackt nichts auf die Platte und legt das ZIP unverändert in seinen eigenen Ordner.

Die Build-Datei für den Passivbaum des Spiels kopierst du selbst in dessen Ordner. Vadem öffnet ihn nur im Explorer.

## Was verboten bliebe

Diese Wünsche gehen mit GGGs Regeln nicht und kommen deshalb nicht hinein: Position auf der Spielkarte auslesen, Karte im Spiel aufdecken, Gegner oder Beute aus dem Speicher lesen, automatisch trinken, handeln oder in die Stadt gehen.
