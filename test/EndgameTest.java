package vadem;

import java.awt.EventQueue;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;

/** Spielt nach der Kampagne weiter: Karten, Hideout, Portale, die Hauptquest bis zum Ende und was dabei schiefgehen kann. */
public class EndgameTest {
  private static Rig rig;
  private static int seed = 100;

  static void ok(boolean ok, String what) {
    if (!ok) throw new AssertionError(what + "\n" + (rig == null ? "" : String.join("\n", rig.texts())));
    System.out.println("ok  " + what);
  }

  static String next() {
    var step = rig.app.route().next();
    return step == null ? "" : step.title();
  }

  static void map(String id, int tier) throws Exception {
    rig.zone(id, 64 + tier, ++seed);
  }

  static void home() throws Exception {
    rig.zone("HideoutFelled", 65, 7);
  }

  static void town() throws Exception {
    rig.zone("G_Endgame_Town", 65, 1);
  }

  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    EventQueue.invokeAndWait(() -> {
      try {
        play();
        book();
        firstMap();
        onlyOnce();
        perils();
        unknownLevel();
        instances();
        accounts();
        manyMaps();
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });
    System.exit(0);
  }

  private static void play() throws Exception {
    var log = Files.createTempDirectory("log").resolve("Client.txt");
    rig = new Rig(Files.createTempDirectory("stand"), log, true);
    rig.app.allowUpdates(false);
    rig.zone("G1_1", 1, 5);
    rig.line(": ICH (Ranger) is now level 2");
    rig.zone("G6_town", 60, 6);
    rig.zone("G6_6_2", 64, 7);
    rig.line(": ICH (Deadeye) is now level 65");
    ok(next().startsWith("The Beast"), "Letzter Boss der Kampagne ist dran");
    town();
    ok(next().startsWith("Mit Doryani reden und Buch"), "In der Stadt zuerst das Buch");
    rig.line(": You have received 2 Passive Skill Points.");
    ok(next().startsWith("Waystone holen"), "Buch benutzt: jetzt der Waystone");
    rig.has(true, "The Ziggurat Refuge");
    rig.has(false, "Renly");
    rig.has(false, "Noch nicht abgehakt");
    rig.has(true, "Lohnt sich hier");

    // Erste Karte
    map("MapBluff", 1);
    ok(next().equals("Die erste Karte schaffen"), "In der ersten Karte: sie schaffen");
    rig.has(true, "Bluff");
    rig.has(true, "Gebietslevel 65, Stufe 1");
    rig.has(true, "Gressor-Kul");
    rig.has(true, "Diese Karte");
    rig.has(false, "Eigene Karte anlegen");
    rig.has(false, "MapBluff");
    home();
    rig.has(true, "Hideout");
    ok(next().equals("Die erste Karte schaffen"), "Zurück im Hideout: Ob der Boss tot ist, weiß Vadem nicht");
    rig.has(true, "Steht rechts in der Questliste jetzt „Speak to Doryani“?");
    ok(rig.app.route().isInTown(), "Das Hideout zählt wie die Stadt");
    rig.zone("MapBluff", 65, seed);
    ok(rig.app.progress().mapsOpened() == 1, "Durch das Portal zurück ist keine neue Karte");
    town();
    rig.click("Ja");
    ok(next().equals("Mit Doryani und Farrow reden"), "Bestätigt: mit beiden reden");
    map("MapKarst", 1);
    ok(next().equals("Precursor Tower schaffen") && rig.app.progress().mapsOpened() == 2, "Zweite Karte: weiter mit dem Turm");
    rig.has(false, "Steht rechts in der Questliste jetzt „Speak to Doryani“?");
    rig.has(true, "Hauptquest");
    rig.has(true, "Lohnt sich nebenbei");
    rig.has(true, "Spiel dich mit ein paar Karten");

    // Karten der Hauptquest: fragen statt raten
    map("MapUniqueInitialTower", 2);
    ok(next().equals("Precursor Tower schaffen"), "Im Turm steht der Schritt selbst da");
    rig.has(false, "Diese Karte");
    rig.has(false, "Beacon aktiviert?");
    home();
    rig.has(true, "Hast du im Precursor Tower den Beacon aktiviert?");
    rig.click("Noch nicht");
    rig.has(false, "Hast du im Precursor Tower");
    ok(next().equals("Precursor Tower schaffen"), "Noch nicht: Der Turm bleibt dran");
    map("MapUniqueInitialTower", 2);
    home();
    rig.has(true, "Hast du im Precursor Tower");
    rig.click("Ja");
    ok(next().equals("Ancient Gateway öffnen"), "Ja: weiter zum Ancient Gateway");
    map("MapUniqueReactor_02", 2);
    map("MapUberBoss_Monolith", 10);
    ok(next().equals("Burning Monolith ansehen"), "Wer weiter ist, hat das Tor davor geschafft");
    rig.has(false, "Stufe 10");
    ok(rig.app.progress().bestTier() == 2, "Der Burning Monolith zählt nicht als Stufe 10");
    home();
    ok(next().equals("Karten bis Stufe 5 spielen"), "Nach dem Umsehen: Stufe 5");
    rig.has(false, "Hast du ");
    map("MapWillow", 4);
    ok(next().equals("Karten bis Stufe 5 spielen"), "Stufe 4 reicht nicht");
    rig.has(true, "Connal, the Tormented");
    map("MapNeueKarte_2", 5);
    rig.has(true, "Neue Karte");
    rig.has(true, "Diese Karte kennt Vadem noch nicht");
    rig.has(true, "vermutlich Stufe 5");
    ok(next().equals("Karten bis Stufe 5 spielen") && rig.app.progress().bestTier() == 4, "Die abgeleitete Stufe einer unbekannten Karte beweist nichts");
    map("MapMesa", 5);
    ok(next().startsWith("Western Gateway"), "Stufe 5 erreicht: weiter zum Western Gateway");
    rig.has(true, "Geht auch zuerst");
    rig.has(false, "Count Geonor töten");
    rig.has(true, "Eastern Gateway");

    // Freie Reihenfolge
    map("MapUniqueReactor_03", 5);
    ok(next().startsWith("Eastern Gateway"), "Zuerst das andere Tor geht auch");
    home();
    rig.click("Ja");
    ok(next().startsWith("Western Gateway"), "Danach fehlt das westliche");
    map("MapUberBoss_StoneCitadel_Quest", 11);
    home();
    rig.click("Ja");
    ok(next().startsWith("Western Gateway") && rig.app.progress().bestTier() == 11, "Eine Kammer vor dem zweiten Tor: Das Tor bleibt offen");
    map("MapUniqueReactor_01", 6);
    home();
    rig.click("Ja");
    ok(next().startsWith("Western Enigma"), "Stufe 10 ist schon geschafft, also gleich zur Kammer");
    map("MapUberBoss_IronCitadel_Quest", 11);
    rig.has(true, "Count Geonor");
    home();
    rig.click("Ja");
    ok(next().equals("The Arbiter of Ash töten"), "Beide Fragmente: zurück zum Burning Monolith");
    rig.has(false, "Hast du ");
    map("MapUberBoss_Monolith", 10);
    rig.has(true, "Leuchtet ein Kreis");
    for (int i = 0; i < 2; i++) rig.line(": ICH has been slain.");
    rig.has(true, "2-mal gestorben: Das hilft");
    home();
    rig.click("Ja");
    ok(next().equals("Origin Tower ansehen"), "Dann der Origin Tower");
    map("MapUberBoss_Divinity", 15);
    town();
    ok(next().equals("Karten bis Stufe 15 spielen"), "Und hoch bis Stufe 15");

    // Tode in einer gewöhnlichen Karte
    map("MapWillow", 12);
    rig.line(": ICH has been slain.");
    rig.has(true, "Einer in dieser Karte.");
    rig.line(": ICH has been slain.");
    rig.has(true, "2-mal gestorben: Das hilft");
    rig.has(true, "Leichtere Karten spielen");
    rig.has(true, "Waystone Stufe 11 oder niedriger");
    home();
    rig.has(true, "2-mal gestorben in Willow");
    map("MapWillow", 12);
    rig.has(false, "gestorben");
    rig.has(false, "in dieser Karte.");

    // Die Halls und das Ende
    map("MapMothersoul_Female_Quest", 15);
    rig.has(true, "Phya");
    town();
    rig.click("Ja");
    ok(next().startsWith("Patriarch Halls"), "Die zweite Halle fehlt noch");
    map("MapMothersoul_Male_Quest", 15);
    town();
    rig.click("Ja");
    ok(next().equals("Origin Core zusammensetzen"), "Beide Schlüssel: Origin Core");
    map("MapUberBoss_Divinity", 15);
    rig.has(true, "Danach in diesem Gebiet");
    rig.line("The Arbiter of Divinity: Valediction!");
    rig.line(": ICH has been slain.");
    rig.clickBelow("Hauptquest", "Erledigt");
    ok(next().equals("The Arbiter of Divinity töten"), "Dann der letzte Boss");
    rig.has(true, "Er springt auf dich");
    town();
    rig.has(true, "Hast du The Arbiter of Divinity getötet?");
    rig.click("Ja");
    ok(next().isEmpty(), "Alles geschafft");
    rig.has(true, "Die Hauptquest ist geschafft");
    rig.click("Nachschlagen");
    rig.click("Nach der Kampagne");
    rig.has(true, "Hauptquest");
    rig.has(true, "höchste Stufe 15");
    rig.has(true, "Mechaniken im Vergleich");

    // Neustart: derselbe Stand aus dem Gespeicherten
    var before = rig.texts();
    ok(!before.isEmpty() && rig.app.progress().bestTier() == 15, "Höchste Stufe 15");
    var kept = rig.app.progress().mapsOpened();
    map("MapUberBoss_IronCitadel", 16);
    ok(rig.app.progress().bestTier() == 16 && rig.app.progress().mapsOpened() == kept + 1, "Citadel zählt als Stufe 16");
    rig.click("Jetzt");
    rig.has(true, "The Iron Citadel");
  }

  /** Eine Figur mit Level 65, die gerade in The Ziggurat Refuge ankommt. */
  private static Rig arrived() throws Exception {
    rig = new Rig(Files.createTempDirectory("stand"), Files.createTempDirectory("log").resolve("Client.txt"), true);
    rig.app.allowUpdates(false);
    rig.zone("G1_1", 1, 5);
    rig.line(": ICH (Ranger) is now level 2");
    rig.zone("G6_town", 60, 6);
    rig.zone("G6_6_2", 64, 7);
    rig.line(": ICH (Deadeye) is now level 65");
    town();
    return rig;
  }

  private static Rig again(Rig from) throws Exception {
    var to = Files.createTempDirectory("neustart");
    for (String file : List.of("verlauf.txt", "einstellungen.txt")) Files.copy(from.data.resolve(file), to.resolve(file));
    return new Rig(to, from.log, true);
  }

  private static Guide.Step step(String title) {
    return rig.app.guide().sections().stream().flatMap(s -> s.steps().stream()).filter(s -> s.title().equals(title)).findFirst().orElseThrow();
  }

  /** Doryanis Buch: Eine Karte zu öffnen beweist nicht, dass man es benutzt hat. */
  private static void book() throws Exception {
    System.out.println("-- Doryanis Buch");
    var book = "Mit Doryani reden und Buch benutzen";
    for (String answer : List.of("Ja, weiter", "Noch nicht", "")) {
      rig = arrived();
      map("MapBluff", 1);
      ok(next().equals("Die erste Karte schaffen"), "In der Karte zählt die Karte");
      home();
      ok(!rig.app.progress().isDone(step(book)), "Der Kartenbesuch hakt das Buch nicht ab");
      town();
      rig.has(false, "Hast du Doryanis Buch");
      rig.click("Noch nicht");
      rig.has(true, "Hast du Doryanis Buch benutzt und die zwei Punkte bekommen?");
      if (answer.isEmpty()) {
        rig.line(": You have received 2 Passive Skill Points.");
        rig.has(false, "Hast du Doryanis Buch");
      } else rig.click(answer);
      for (var one : List.of(rig, again(rig))) {
        rig = one;
        ok(rig.app.progress().isDone(step(book)) == !answer.equals("Noch nicht"), "Antwort „" + answer + "“ gilt");
      }
      if (answer.equals("Noch nicht")) {
        ok(next().equals(book), "Noch nicht: Das Buch ist wieder als Nächstes dran");
        map("MapUniqueInitialTower", 1);
        ok(!rig.app.progress().isDone(step(book)), "Auch der Turm beweist es nicht");
        town();
        rig.click("Noch nicht");
        rig.has(true, "Hast du Doryanis Buch benutzt und die zwei Punkte bekommen?");
        rig.line(": You have received 2 Passive Skill Points.");
        ok(rig.app.progress().isDone(step(book)), "Die Meldung des Spiels gewinnt gegen das frühere Nein");
      }
    }
  }

  /** Karte besucht, gestorben, freiwillig gegangen, gewonnen: Nur eine Antwort oder ein Beleg schließt den Schritt. */
  private static void firstMap() throws Exception {
    System.out.println("-- Die erste Karte: Besuch, Tod, Rückzug, Sieg");
    String first = "Die erste Karte schaffen";
    String talk = "Mit Doryani und Farrow reden";
    String question = "Steht rechts in der Questliste jetzt „Speak to Doryani“?";
    for (boolean died : new boolean[] {true, false}) {
      for (String answer : List.of("Ja", "Noch nicht", "Unsicher", "Neustart")) {
        rig = arrived();
        rig.line(": You have received 2 Passive Skill Points.");
        map("MapBluff", 1);
        if (died) rig.line(": ICH has been slain.");
        home();
        String what = (died ? "Tod" : "Rückzug") + ", " + answer + ": ";
        rig.has(died, "In Bluff bist du zuletzt gestorben.");
        rig.has(true, question);
        ok(!rig.app.progress().isDone(step(first)) && !rig.app.progress().isDone(step(talk)), what + "Weder Sieg noch Gespräch sind belegt");
        for (int i = 0; i < 5; i++) rig.app.refresh();
        switch (answer) {
          case "Ja" -> {
            rig.click("Ja");
            rig.has(false, question);
            ok(next().equals(talk) && !rig.app.progress().isDone(step(talk)), what + "Als Nächstes kommt das Gespräch, es gilt nicht schon als geführt");
            // Vertan: Der Haken lässt sich zurücknehmen, und alles danach auch.
            rig.app.remember("offen " + step(first).key());
            rig.app.refresh();
            ok(next().equals(first) && !rig.app.progress().isVisible(step(talk)), what + "Zurückgenommen ist wieder die Karte dran");
          }
          case "Noch nicht" -> {
            rig.click("Noch nicht");
            for (int i = 0; i < 5; i++) rig.app.refresh();
            rig.has(false, question);
            ok(next().equals(first), what + "Die Karte bleibt dran");
            town();
            rig.has(false, question);
            rig.zone("MapBluff", 65, seed);
            ok(rig.app.progress().mapsOpened() == 1, what + "Durch dasselbe Portal ist es keine zweite Karte");
            home();
            rig.has(true, question);
            rig.click("Ja");
            ok(next().equals(talk), what + "Ein früheres Nein sperrt den späteren Sieg nicht");
          }
          case "Unsicher" -> {
            rig.click("Unsicher");
            rig.has(true, "Nachsehen: „Speak to Doryani“ heißt geschafft, „Complete the Map“ heißt noch nicht, auch wenn der Boss tot ist.");
            if (died) Shots.save(Shots.shot(rig.app, false), "endgame-unsicher");
            rig.click("Später");
            rig.has(false, question);
            ok(next().equals(first), what + "Offen bleibt offen");
            town();
            rig.has(false, question);
            map("MapBluff", 1);
            town();
            rig.has(true, question);
          }
          default -> {
            rig = again(rig);
            rig.has(true, question);
            ok(next().equals(first), what + "Danach steht dieselbe Frage da");
            map("MapKarst", 1);
            rig.has(false, question);
            ok(next().equals(first), what + "Eine zweite Karte ist kein Beweis für die erste");
            map("MapUniqueInitialTower", 1);
            ok(rig.app.progress().isDone(step(first)) && !rig.app.progress().isDone(step("Precursor Tower schaffen")), what + "Der Turm ist erst nach einer geschafften Karte erreichbar");
            home();
            rig.has(false, question);
            rig.has(true, "Hast du im Precursor Tower den Beacon aktiviert?");
          }
        }
      }
    }
    // Das Gespräch gilt nicht von selbst als geführt, fragt aber nur nach und hält nicht auf.
    rig = arrived();
    rig.line(": You have received 2 Passive Skill Points.");
    map("MapBluff", 1);
    town();
    rig.click("Ja");
    map("MapKarst", 1);
    ok(next().equals("Precursor Tower schaffen") && !rig.app.progress().isDone(step(talk)), "Der Turm ist dran, das Gespräch bleibt offen");
    town();
    rig.has(true, "Hast du nach der ersten Karte mit Doryani und Farrow geredet?");
    rig.click("Noch nicht");
    ok(next().equals(talk), "Noch nicht: Es ist wieder dran");
    map("MapUniqueInitialTower", 1);
    town();
    rig.click("Ja");
    ok(rig.app.progress().isDone(step(talk)), "Ist der Turm geschafft, hat Doryani geredet");
  }

  /** Karten, die nach einem Tod verloren sind: Das steht da, bevor man sie öffnet, und auf der Karte selbst. */
  private static void onlyOnce() throws Exception {
    System.out.println("-- Karten mit nur einem Versuch");
    String warning = "Versuche Du hast nur einen Versuch. Stirbst du dort, ist die Karte verloren";
    var once = Files.readAllLines(Path.of("programm/daten/atlas.txt")).stream().filter(l -> l.endsWith("einmal")).map(l -> l.split(" \\| ")[0]).toList();
    ok(once.size() == 8, "Acht Einträge");
    for (String id : once) {
      rig = arrived();
      rig.line(": You have received 2 Passive Skill Points.");
      rig.zone(id, 79, ++seed);
      String text = String.join("\n", rig.texts());
      ok(text.contains("Du hast nur einen Versuch. Stirbst du dort, ist die Karte verloren"), id + ": steht ohne Klick da");
      if (text.contains("Mehr dazu")) rig.click("Mehr dazu");
      rig.has(false, "darfst du es noch einmal versuchen");
      rig.has(true, "Du hast nur einen Versuch. Stirbst du dort, ist die Karte verloren");
    }
    rig = arrived();
    rig.line(": You have received 2 Passive Skill Points.");
    map("MapWillow", 1);
    rig.has(false, "nur einen Versuch");
    rig.has(false, "Revives Available");
    rig.click("Mehr dazu");
    rig.has(true, "Revives Available");
    rig.has(true, "Stirbst du, darfst du es noch einmal versuchen");
    map("MapNeueKarte_2", 1);
    rig.has(false, "nur einen Versuch");
    rig.has(true, "Diese Karte kennt Vadem noch nicht");
    // Vor dem Einsatz, noch in der Stadt
    town();
    toHalls();
    map("MapUberBoss_Divinity", 15);
    town();
    ok(next().startsWith("Patriarch Halls"), "Die Halls sind dran: " + next());
    rig.has(true, warning);
    rig.has(true, "Braucht Waystone ab Stufe 15");
    Shots.save(Shots.shot(rig.app, false), "endgame-halls");
    rig.app.allowItems(true);
    rig.app.showItem(Copied.of(GearTest.WAYSTONE));
    rig.has(true, "Derelict Mansion, Sacred Reservoir, Sealed Vault, The Jade Isles, The Matriarch Halls, The Patriarch Halls");
  }

  /** Alles, was vor den Patriarch Halls kommt, ist abgehakt. Dafür braucht es Stufe 15. */
  private static void toHalls() throws Exception {
    for (String done : List.of("Die erste Karte schaffen", "Mit Doryani und Farrow reden", "Precursor Tower schaffen", "Ancient Gateway öffnen", "Burning Monolith ansehen", "Karten bis Stufe 5 spielen", "Karten bis Stufe 10 spielen", "The Arbiter of Ash töten", "Origin Tower ansehen", "Karten bis Stufe 15 spielen")) rig.app.remember("haken " + step(done).key());
    for (var gate : rig.app.guide().sections()) for (var one : gate.steps()) if (one.title().contains("Gateway: ") || one.title().contains("Enigma Chamber: ")) rig.app.remember("haken " + one.key());
  }

  private static String stone(int tier, String line) {
    return GearTest.WAYSTONE.replace("Tier 14", "Tier " + tier).replace("20% more Monster Life", line);
  }

  private static void quest(String text, String wanted, String what) {
    rig.app.showItem(Copied.of(text));
    String quest = rig.texts().stream().filter(t -> t.startsWith("Quest ")).findFirst().orElse("");
    ok(quest.endsWith(wanted), what + ": " + quest);
  }

  /** Was die Quest verlangt, ist das eine. Ob der Spieler diesen Stein jetzt nehmen soll, muss zu allem passen, was darüber steht. */
  private static void advice() throws Exception {
    System.out.println("-- Waystone und Hauptquest");
    String calm = "18% increased Rarity of Items found in this Area";
    String deadly = "Players are Marked for Death";
    quest(stone(14, calm), "brauchst du Stufe 15 oder mehr. Heb diesen Stein auf, bis du Level 75 bist.", "Zu schwer");
    rig.has(false, "Spiel diesen");
    quest(stone(16, calm), "Dafür brauchst du Stufe 15 oder mehr. Heb diesen Stein auf, bis du Level 77 bist.", "Reicht, ist aber noch zu schwer");
    quest(stone(14, calm).replace("Corrupted", "") + "--------\nUnidentified\n", "Heb diesen Stein auf, bis du Level 75 bist.", "Zu schwer und nicht identifiziert");
    rig.rise("ICH", "Deadeye", 66, 74);
    quest(stone(14, calm), "Heb diesen Stein auf, bis du Level 75 bist.", "Ein Level zu früh");
    rig.rise("ICH", "Deadeye", 75, 75);
    quest(stone(14, calm), "oder mehr. Spiel diesen auf dem Weg dorthin.", "Ab Level 75");
    quest(stone(14, deadly), "brauchst du Stufe 15 oder mehr.", "Etwas darauf ist gefährlich: kein Zuraten");
    quest(stone(14, "Monsters sing out of tune"), "brauchst du Stufe 15 oder mehr.", "Vadem kennt eine Zeile nicht: kein Zuraten");
    quest(stone(14, calm) + "--------\nUnidentified\n", "Identifizier ihn zuerst.", "Nicht identifiziert");
    rig.rise("ICH", "Deadeye", 76, 80);
    quest(stone(15, calm), "Dafür brauchst du Stufe 15 oder mehr.", "Reicht und passt");
    rig = new Rig(Files.createTempDirectory("stand"), Files.createTempDirectory("log").resolve("Client.txt"), true);
    rig.app.allowUpdates(false);
    rig.app.allowItems(true);
    town();
    rig.app.remember("haken " + step("Waystone holen und die erste Karte öffnen").key());
    toHalls();
    town();
    quest(stone(14, calm), "brauchst du Stufe 15 oder mehr.", "Level unbekannt: kein persönlicher Rat");
  }

  /** Was Vadem nicht kennt, steht da, wie es ist. Nur eindeutige Beute darf wegfallen. */
  private static void lines() {
    System.out.println("-- Einzelne Zeilen eines Waystones");
    String more = "mehr kritische Treffer";
    String harder = "kritische Treffer machen mehr Schaden";
    for (String[] one : new String[][] {{"Monsters have 30% increased Critical Hit Chance", more}, {"Monsters have +5% to Critical Hit Chance", more}, {"+30% to Monster Critical Damage Bonus", harder}, {"Monsters have 30% increased Critical Damage Bonus", harder},
        {"Monsters have 30% increased Critical Hit Chance\n+30% to Monster Critical Damage Bonus", more + ", " + harder}, {"+30% to Monster Critical Damage Bonus\n+30% to Monster Critical Damage Bonus", harder}}) {
      rig.app.showItem(Copied.of(stone(14, one[0])));
      rig.has(true, "Schwerer " + one[1] + ".");
    }
    for (String strange : List.of("Area contains something unknown", "Map has something unknown", "Map contains something unknown", "Area has something unknown", "Monsters do something unknown", "Area contains two Unique Bosses", "12% increased number of Explosions", "Magic something unknown", "Area contains a Mirror of Delirium", "20% increased Pack Size of Exploding Monsters")) {
      rig.app.showItem(Copied.of(stone(14, strange)));
      rig.has(true, "Außerdem " + strange + ".");
      rig.has(false, "Keine macht diese Karte gefährlicher.");
    }
    for (String loot : List.of("18% increased Rarity of Items found in this Area", "14% increased number of Rare Monsters", "Map has 14% increased number of Rare Monsters", "14% increased Pack Size", "Area contains 2 additional Shrines", "Map has 20% increased chance to contain Shrines", "20% increased Waystones found in Area", "9% increased Gold found in this Area", "Map contains an additional Strongbox", "20% increased Quantity of Waystones found in Map", "2% increased Experience gain", "13% increased Rare Monsters", "+7% increased Pack Size", "3% increased Pack Size in Map")) {
      rig.app.showItem(Copied.of(stone(14, loot)));
      rig.has(true, "Keine macht diese Karte gefährlicher.");
      rig.has(false, "Außerdem");
    }
  }

  /** Was auf dem Waystone steht, heißt für den Spieler etwas. Tödliches steht einzeln da, der Rest in einer Zeile, Unbekanntes im Wortlaut. */
  private static void perils() throws Exception {
    System.out.println("-- Zeilen auf einem Waystone");
    String lines = "Monster Damage Penetrates 14(12-15)% Elemental Resistances\n-7% maximum Player Resistances\n31(25-35)% more Monster Life\nMonsters are Armoured\nMonsters deal 22% of Damage as Extra Fire\nPlayers are periodically Cursed with Temporal Chains — Unscalable Value\n18% increased Rarity of Items found in this Area\nMonsters sing out of tune";
    String text = GearTest.WAYSTONE.replace("20% more Monster Life", lines);
    var known = rig.app.perils().of(new Item(text));
    Checks.check(known.stream().filter(Perils.Peril::isDeadly).count() == 2 && known.getFirst().isDeadly(), "Zwei Zeilen sind gefährlich und stehen vorn");
    Checks.check(rig.app.perils().unknown(new Item(text)).equals(List.of("Monsters sing out of tune")), "Beute zählt nicht als Gefahr, Unbekanntes schon: " + rig.app.perils().unknown(new Item(text)));
    rig.app.allowItems(true);
    rig.app.showItem(Copied.of(text));
    rig.has(true, "Gegen Feuer, Kälte und Blitz zählt deine Resistenz 14 % weniger.");
    rig.has(true, "Deine höchste mögliche Resistenz sinkt um 7 %.");
    rig.has(true, "Schwerer Gegner halten mehr aus, mehr Feuerschaden, du bist zeitweise langsamer.");
    rig.has(true, "Außerdem Monsters sing out of tune.");
    Shots.save(Shots.shot(rig.app, false), "endgame-waystone-gefahr");
    rig.app.showItem(Copied.of(GearTest.WAYSTONE.replace("20% more Monster Life", "18% increased Rarity of Items found in this Area")));
    rig.has(true, "Keine macht diese Karte gefährlicher.");
    lines();
    advice();
  }

  /** Ohne Levelmeldung rechnet Vadem keinen persönlichen Abstand aus, und es leitet ihn auch nicht aus dem Gebiet ab. */
  private static void unknownLevel() throws Exception {
    System.out.println("-- Waystone ohne bekanntes Level");
    rig = new Rig(Files.createTempDirectory("stand"), Files.createTempDirectory("log").resolve("Client.txt"), true);
    rig.app.allowUpdates(false);
    town();
    rig.app.allowItems(true);
    rig.app.showItem(Copied.of(GearTest.WAYSTONE));
    rig.has(true, "Öffnet eine Karte der Stufe 14, das ist Gebietslevel 78.");
    rig.has(true, "Deins zeigt Taste C.");
    rig.has(false, "über dir");
    rig.has(false, "höchstens Stufe");
    rig.has(true, "2-mal wiederbeleben");
    Shots.save(Shots.shot(rig.app, false), "endgame-waystone-unbekannt");
    rig.app.showItem(Copied.of(GearTest.CROSSBOW));
    rig.has(false, "für dein Level");
    rig.has(true, "Dein Level kennt Vadem noch nicht");
    rig.app.showItem(Copied.of(GearTest.FLASK));
    rig.has(false, "für dein Level");
    rig.app.showItem(Copied.of(GearTest.BOOTS));
    rig.has(false, "deinem Level.");
    rig.has(true, "10 % Lauftempo");
    rig.line(": ICH (Deadeye) is now level 66");
    rig.app.showItem(Copied.of(GearTest.WAYSTONE));
    rig.has(true, "Das sind 12 Level über dir.");
    rig.has(false, "Deins zeigt Taste C.");
  }

  /** Dieselbe Karte mit anderer Kennzahl ist eine neue, dieselbe Kennzahl ist dieselbe. */
  private static void instances() throws Exception {
    System.out.println("-- Portale und neue Instanzen");
    rig = arrived();
    rig.zone("MapWillow", 75, 101);
    rig.line(": ICH has been slain.");
    home();
    rig.zone("MapWillow", 76, 102);
    ok(rig.app.progress().deathsInMap() == 0, "Neue Instanz: kein Tod");
    rig.line(": ICH has been slain.");
    rig.line(": ICH has been slain.");
    home();
    rig.zone("MapWillow", 75, 101);
    for (var one : List.of(rig, again(rig))) ok(one.app.progress().deathsInMap() == 1 && one.app.progress().mapsOpened() == 2 && one.app.progress().bestTier() == 12, "Zurück in der ersten gilt ihr eigener Stand");
    rig.zone("MapWillow", 75, 101);
    rig.line(": ICH has committed suicide.");
    ok(rig.app.progress().deathsInMap() == 2, "Auch „has committed suicide“ zählt als Tod");
    home();
    rig.zone("EndgameDoodad_BeastGroundZero", 70, 5);
    rig.has(true, "The Chained Beast");
    rig.has(false, "EndgameDoodad");
    ok(rig.app.progress().mapsOpened() == 2, "Ohne Waystone zählt es nicht als Karte");
    rig.zone("Irgendwas_Neues_7", 70, 5);
    rig.has(true, "Unbekanntes Gebiet");
    rig.has(false, "Irgendwas_Neues_7");
    ok(rig.app.progress().bestTier() == 12, "Und ändert nichts am Fortschritt");
  }

  /** Wer lange spielt, hat Tausende Karten im Verlauf. Das Fenster muss trotzdem sofort da sein. */
  private static void manyMaps() throws Exception {
    var log = Files.createTempDirectory("log").resolve("Client.txt");
    var lines = new ArrayList<String>(List.of(Checks.zone("G1_1", 5), Checks.line(": ICH (Ranger) is now level 90"), Checks.zone("G_Endgame_Town", 1)));
    var ids = List.of("MapBluff", "MapWillow", "MapMesa", "MapUberBoss_Monolith", "MapPort");
    for (int i = 0; i < 3000; i++) lines.addAll(List.of(Checks.zone(ids.get(i % ids.size()), 1000 + i).replace("level 5 ", "level 79 "), Checks.line(": ICH has been slain."), Checks.zone("HideoutFelled", 3)));
    Files.write(log, lines);
    long start = System.nanoTime();
    rig = new Rig(Files.createTempDirectory("stand"), log, true);
    while (rig.app.progress().mapsOpened() < 2400) rig.app.tick();
    long read = System.nanoTime();
    rig.app.refresh();
    rig.app.refresh();
    long shown = (System.nanoTime() - read) / 2_000_000;
    System.out.println("    3000 Karten gelesen in " + (read - start) / 1_000_000 + " ms, Anzeige " + shown + " ms");
    ok(shown < 250, "Auch nach 3000 Karten ist die Anzeige sofort da");
  }

  /** Beim Einloggen ins Hideout nennt das Log keinen Charakter. */
  private static void accounts() throws Exception {
    var guide = Guide.load(Path.of("programm/anleitung"));
    String login = Checks.line("Async connecting to fra.login.pathofexile2.com:21267");
    var roster = new Roster(guide);
    Checks.feed(roster, Checks.zone("G1_1", 5), Checks.line(": EINS (Ranger) is now level 2"), Checks.zone("G_Endgame_Town", 1), Checks.line(": EINS (Ranger) is now level 66"),
        login, Checks.zone("G1_1", 6), Checks.line(": ZWEI (Monk) is now level 2"), Checks.zone("G1_4", 9));
    ok(roster.current().name().equals("ZWEI"), "Zweiter Charakter im ersten Akt");
    Checks.feed(roster, login, Checks.zone("HideoutFelled", 44));
    ok(roster.current().name().equals("EINS"), "Im Hideout: der Charakter, der schon Karten spielt");
    var campaign = new Roster(guide);
    Checks.feed(campaign, Checks.zone("G1_1", 5), Checks.line(": EINS (Ranger) is now level 40"), Checks.zone("G4_town", 1), Checks.zone("G4_2", 8), login, Checks.zone("HideoutShoreline", 44));
    ok(campaign.current().progress().zone.equals("G4_2") && !campaign.current().progress().isInTown(), "Ein Abstecher ins Hideout ändert in der Kampagne nichts");
    Checks.feed(campaign, Checks.zone("Sanctum_1_1", 45));
    ok(campaign.current().progress().act() == 4, "Orte ohne eigenen Akt zählen zum letzten");
    Checks.feed(campaign, Checks.zone("G4_town", 1));
    ok(campaign.current().name().equals("EINS") && campaign.named().size() == 1, "Hideout in der Kampagne: kein neuer Charakter");
    ok(campaign.current().progress().zone.equals("G4_town") && !campaign.current().progress().isInHideout(), "Und danach geht es normal weiter");
    ok(Atlas.isMap("MapHideoutFelled_Claimable") && !Atlas.isHideout("MapHideoutFelled_Claimable"), "Ein Hideout zum Freispielen ist eine Karte");
    ok(!guide.asks("stufe 5") && !guide.asks("gebiet G1_1"), "Eigene Signale sind keine Sätze des Spiels");
    ok(guide.nameOf("MapBonePit_2").equals("Bone Pit"), "Unbekannte Karten bekommen einen lesbaren Namen");
    ok(guide.atlas().tier("MapWillow", 64) == 0 && guide.atlas().tier("MapWillow", 65) == 1 && guide.atlas().tier("MapWillow", 82) == 16, "Stufen aus dem Gebietslevel");
    ok(List.of(1, 6, 7).equals(List.of(Guide.actOf("G1_1"), Guide.actOf("G6_town"), Guide.actOf("G_Endgame_Town"))), "Das Endgame zählt wie ein siebter Akt");
  }
}
