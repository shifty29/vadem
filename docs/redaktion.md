# Redaktionelles Konzept

Gilt für jeden Text in Vadem und auf der Website. Was sich messen lässt, prüft `test/Redaktion.java`.

## Ziel

Wer spielt, sieht kurz herüber und spielt weiter. Der Text sagt, was zu tun ist, und hört dann auf. Er ist ruhig, genau und freundlich. Er erklärt Neues, aber nichts, was der Spieler schon sieht.

## Drei Ebenen

| Ebene | Steht wo | Was dort steht | Was dort nicht steht |
|---|---|---|---|
| 1. Handlung | Zeile über dem Schritt, Titel, eine Zeile darunter | Wofür der Schritt ist, was zu tun ist, in der Reihenfolge des Spiels | Begründung, Lob, Sonderfälle |
| 2. Orientierung | „Weg“, „Boss“, „Fertig“ | Wo es liegt, was den Kampf entscheidet, woran man das Ende sieht, wenn Vadem es nicht selbst merkt | Alles, was der Titel schon sagt |
| 3. Auf Nachfrage | „Mehr dazu“, Handbuch, Hilfe | Tipps, Gründe, Sonderfälle, einzelne Angriffe, Fehler melden | Nichts wird gestrichen, nur weil es hier steht |

Ein Bossangriff steht nur dann auf Ebene 2, wenn er töten kann oder den Kampf entscheidet. Die übrigen stehen auf Ebene 3. Nach einem Tod rückt nach vorn, was kurz davor zu hören war.

## Jede Zeile braucht einen Grund

Vor jeder Zeile steht die Frage: Was weiß der Spieler danach, was er vorher auf diesem Bildschirm nicht wusste? Ist die Antwort „nichts“, entfällt die Zeile.

- **Belohnung:** steht einmal je Ansicht.
- **Zielname:** steht einmal. Nennt ihn der Titel, wiederholt ihn die Zeile darüber nicht.
- **Gebietsname:** Führt der Schritt in ein Gebiet, ist er dort fertig. Das wird nicht erklärt.
- **Bedienung:** steht in Einstellungen und Hilfe. Auf der Hauptansicht nur, solange jemand neu ist.
- **Zahlen:** Vergleicht Vadem zwei Teile, stehen die Werte im Vergleich und nicht noch einmal darüber.

Beurteilt wird immer die ganze Ansicht, nie der einzelne Satz.

Nach jedem Kürzen wird die alte Fassung Schritt für Schritt danebengelegt: Jede Tatsache, die dort stand, muss noch irgendwo stehen, meist unter „Mehr dazu“. Und jeder gekürzte Satz wird darauf gelesen, ob man ihn falsch verstehen kann.

## Abläufe

Was zusammengehört, steht in einer Zeile in der Reihenfolge, in der man es tut: „Kopf aufheben und im Inventar mit rechts anklicken.“ Eine neue Zeile beginnt, wenn ein neuer Ort oder eine neue Entscheidung kommt.

## Feste Bezeichnungen

Sie heißen überall gleich, damit man sie nach dem zweiten Mal nicht mehr liest, sondern erkennt.

| Bezeichnung | Bedeutung |
|---|---|
| Hauptweg | nächster Schritt der Hauptquest |
| Dein Ziel | vom Spieler gewählt |
| Abstecher | freiwillig, danach geht es zurück |
| Lohnt sich hier, Kann warten | Freiwilliges im selben Gebiet |
| Weg, Boss, Fertig | Orientierung |
| Hin, Dort | Reise in ein anderes Gebiet |
| Erledigt, Buch benutzt | Schritt abhaken |
| Mehr dazu, Weniger | Ebene 3 auf und zu |
| Offene Frage | Vadem kann etwas nicht selbst erkennen |

## Sprache

- Anrede „du“. Aufforderung oder Grundform, aber innerhalb einer Zeile nicht gemischt.
- Spielbegriffe wie im Spiel, beim ersten Mal mit einem Wort erklärt.
- Aussagen statt Fragen. Fragezeichen stehen nur, wo Vadem wirklich eine Antwort braucht.
- Bedingungen als kurzer Satz: „Fehlt der Schädel, liegt er noch beim großen Altar.“
- Keine Umgangssprache, die Nähe vorspielt („umhauen“, „knallen“), keine Werbung („einfach“, „sofort“ ohne Bedeutung), kein Trost („macht nichts“).
- Unsicheres heißt „meist“ oder „vermutlich“. Widersprechen sich Quellen, steht das da.
- Keine Gedankenstriche als Satzzeichen.
- Warnungen, Fristen und alles, was sich nicht rückgängig machen lässt, bleiben vollständig, auch wenn die Zeile dadurch länger wird.

## Umfang

Eine Überarbeitung darf die sichtbare Textmenge nicht erhöhen. Gemessen wird mit `./test.sh Textmenge`: Das Werkzeug geht die ganze Kampagne durch und zählt die Wörter jeder Ansicht.

Richtwerte je Schritt: Titel 9 Wörter, Zeile darunter 26, „Weg“ 34, „Boss“ 34.

## Reihenfolge beim Schreiben

1. Ansicht im Programm ansehen, nicht den Text in der Datei.
2. Doppeltes streichen.
3. Was nicht jeder braucht, auf Ebene 3 legen.
4. Erst dann am Satz arbeiten.
5. Ansicht noch einmal ansehen und messen.
