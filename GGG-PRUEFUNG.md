# Hält sich Vadem an die Regeln von GGG?

Stand: 22.12.2026, Version 1.1.0. Regeln: https://www.pathofexile.com/developer/docs (Abschnitte „Third-Party Policy“ und „Developer Guidelines“).

GGG gibt keinem Programm eine Garantie. Diese Prüfung zeigt, dass Vadem alles meidet, was dort verboten ist.

| Regel von GGG | Was Vadem macht | Womit geprüft |
|---|---|---|
| Kein Programm, das in das Spiel oder seine Dateien eingreift | Eigenes Programm mit eigenen Fenstern. Kein Zugriff auf den Spielprozess, kein Speicher, keine Änderung an Spieldateien | Test `Rules`: keine Prozess-, Speicher- oder Startfunktionen im fertigen Programm |
| Logdatei lesen nur, wenn der Spieler weiß, was mit den Daten passiert | Beim ersten Start steht, was gelesen und gespeichert wird. Vor „Einverstanden“ wird das Log nicht gelesen | Test `Everyday`, Phase 1 |
| Keine Makros, keine automatischen Eingaben | Es gibt keine Funktion, die Tasten oder Klicks erzeugt | Test `Rules`: `java.awt.Robot` und `SendInput` kommen nicht vor |
| Bildschirm oder Zwischenablage nur auf Tastendruck | Wird gar nicht benutzt | Test `Rules` |
| Keine undokumentierten Schnittstellen, kein Abgreifen der Website | Das Programm hat keinen Netzwerkzugriff. Zwei Knöpfe öffnen die Website oder GitHub in deinem Browser | Test `Rules`: keine Netzwerkklassen |
| Pflichthinweis, dass GGG nicht dahintersteht | Beim ersten Start, unter „Über das Programm“, im Installationsprogramm und in der LIESMICH.txt | Test `Rules` und Sichtprüfung |
| Nicht wie ein Produkt von GGG aussehen, keine Logos | Eigener Name, eigenes Zeichen, eigene Farben und freie Schriften | Sichtprüfung |
| Keine Bilder oder Texte aus dem Spiel verbreiten | Alle Zeichen sind im Code gezeichnet, Texte in eigenen Worten. Namen von Gebieten und Bossen sind nur genannt | Test `Rules`: keine Bilddateien im Programmordner außer dem eigenen Zeichen |
| Kein Geld | Kostenlos, keine Werbung | |

## Windows-Funktionen

Java kann zwei Dinge unter Windows nicht selbst. Dafür ruft `Native.java` genau sechs Funktionen von Windows auf:

- `FindWindowW`, `GetWindowLongPtrW`, `SetWindowLongPtrW`: nur für das eigene Kartenfenster, gesucht über den eigenen Titel. Damit gehen Mausklicks durch die Karte hindurch.
- `RegisterHotKey`, `UnregisterHotKey`, `PeekMessageW`: melden zwei Tasten bei Windows an (Karte, Anleitung) und nur, solange das Spiel vorn ist. Sie blenden eigene Fenster ein und aus. Ans Spiel geht nichts.

## Schreibzugriffe

Nur die Klasse `Storage` schreibt, und nur nach `%APPDATA%\Vadem`. Einen Ordner, in dessen Pfad „Path of Exile“ steht, lehnt sie ab. Das Installationsprogramm lehnt ihn ebenfalls ab.

Die Build-Datei für den Passivbaum des Spiels kopierst du selbst in dessen Ordner. Vadem öffnet ihn nur im Explorer.

## Was verboten bliebe

Diese Wünsche gehen mit GGGs Regeln nicht und kommen deshalb nicht hinein: Position auf der Spielkarte auslesen, Karte im Spiel aufdecken, Gegner oder Beute aus dem Speicher lesen, automatisch trinken, handeln oder in die Stadt gehen.
