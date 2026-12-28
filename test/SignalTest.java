package vadem;

import java.awt.EventQueue;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Schlusssätze: Es zählt nur der richtige Sprecher im richtigen Gebiet. Fehlt der Satz, fragt auch das kleine Fenster. */
public class SignalTest {
  private static final List<List<String>> DREAMS = List.of(List.of("Asala", "G6_2", "Good. You made it in time.", "I shall free her. Stand back."),
      List.of("Doryani", "G6_3", "The Thaumaturge endures...", "I will untether him. Stand back."), List.of("Tavakai", "G6_4", "He still lives.", "I will free him. Stand back."));
  private static final List<List<String>> TESTS = List.of(List.of("Tawhoa", "The cycle of life continues. The lone traveller journeys on."),
      List.of("Tasalio", "The sea holds many secrets for those who seek."), List.of("Ngamahu", "The warrior emerges from the caldera, born anew."));
  private static final int[][] ORDERS = {{0, 1, 2}, {0, 2, 1}, {1, 0, 2}, {1, 2, 0}, {2, 0, 1}, {2, 1, 0}};
  /** Was nach dem Sieg über The Beast noch offen ist. */
  private static final String REST = "The Beast's Loot öffnen und mit Doryani reden";
  private static Path folder;
  private static int rigs;

  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    Files.createDirectories(Shots.OUT);
    folder = Files.createTempDirectory("saetze");
    EventQueue.invokeAndWait(() -> {
      try {
        ends();
        halves();
        parts();
        dreams();
        silent();
        king();
        tests();
        older();
        heart();
        beast();
        gates();
        side();
        tangle();
        skull();
        report();
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });
    System.out.println("Alles stimmt");
    System.exit(0);
  }

  /** Sätze, die in zwei echten Mitschnitten nach dem Sieg fielen: Gebiet, Titel des Schritts, was dort zu hören ist. */
  private static final List<String[]> ENDS = List.of(
      new String[] {"G2_10_2", "Risu im Käfig ansprechen, dann in die Stadt", "Risu, Faridun Defector: Winds praise you!"},
      new String[] {"G2_12", "Jamanra, the Abomination töten", "Sekhema Asala: It is done."},
      new String[] {"G3_12", "Ketzuli ganz oben töten", "Alva: These runes... I can make out symbols for 'blood' and 'offering'..."},
      new String[] {"G3_17", "Doryani töten", "Alva: Best you start talking then. My friend here isn't exactly the peacemaking type..."},
      new String[] {"G4_3_2", "Diamora, Song of Death töten", "Diamora, the Song of Death: We could have been... so much more."},
      new String[] {"G4_5_2", "The Prisoner töten", "The Prisoner: Ah, yes!", "The Prisoner: You cannot wound me... I cannot die..."},
      new String[] {"G4_7", "Scourge of the Skies töten", "Matiki: Now I'm getting out of this bloody nest! Over here, will you?"},
      new String[] {"G4_10", "Benedictus töten", "Tavakai: I will fix this... The Karui way!"},
      new String[] {"G2_10_2", "Rudja, the Dread Engineer töten", "Risu: Winds praise you!"},
      new String[] {"G4_3_2", "Diamora, Song of Death töten", "Matiki: Good work!"},
      new String[] {"G4_3_2", "Diamora, Song of Death töten", "The Hooded One: Now, we must find the others."},
      new String[] {"G4_5_2", "The Prisoner töten", "The Hooded One: Look for the last piece."},
      new String[] {"G4_7", "Scourge of the Skies töten", "The Hooded One: This is the final piece. We have succeeded."},
      new String[] {"G5_1", "Odyg, the Watch Sergeant töten", "Cedrus: It could've been different, Odyg... but you made your choice."},
      new String[] {"G5_14", "Nero, Pontifex of Utopia töten", "Nero, Pontifex of Utopia: Ugh! No! <i>{Noo!} I will not yield!"},
      new String[] {"G5_16", "Lumerius, the Saviour töten", "Lumerius: Ugh! I have failed you... mother."});

  /** Gebiet, Titel, der Satz zum Sieg, was danach groß dasteht, und was den Rest beendet: ein Satz oder ein Gebiet. */
  private static final List<String[]> HALVES = List.of(
      new String[] {"G4_1_2", "Krutog töten und Matiki befreien", "Matiki: Open this bloody cage!", "Matiki aus dem Käfig befreien", "G4_4_1"},
      new String[] {"G5_6", "Thrax töten, Veronica mitnehmen", "Thrax: Ugh... no... Thrax...", "Figur Veronica aufheben", ""},
      new String[] {"G5_13", "Zeremonie ansehen, Paulius töten", "Essie: You can't die! You're supposed to protect me!", "Sarkophag untersuchen, mit Innocence reden", "Innocence: You... are the best of us, brother."},
      new String[] {"G5_15", "Magnus töten, Hebel ziehen", "Cedrus: Now... let's drop that bloody thing.", "Hebel am Sea Gate ziehen", "Cedrus: Time to join our allies. To war!"});

  /** Der Sieg ist gemeldet, der Rest nicht: Vadem nennt nur noch den Rest und hakt nichts voreilig ab. */
  private static void halves() throws Exception {
    System.out.println("-- Sieg und Rest getrennt");
    for (var one : HALVES) {
      var rig = rig(one[0]);
      var step = step(rig, one[1]);
      rig.line("Mira: " + one[2]);
      Checks.check0(!rig.app.progress().isHalfway(step), one[1] + ": Sagt ein Spieler den Satz, zählt er nicht");
      rig.line(one[2]);
      Checks.check(rig.app.progress().isHalfway(step) && !rig.app.progress().isDone(step) && step.left().equals(one[3]), one[1] + ": offen ist nur noch „" + step.left() + "“");
      Checks.check0(again(rig).app.progress().isHalfway(step), one[1] + ": auch nach einem Neustart");
      if (!one[4].isEmpty()) {
        if (one[4].contains(": ")) rig.line(one[4]);
        else go(rig, one[4]);
        Checks.check0(rig.app.progress().isDone(step), one[1] + ": Der Rest ist auch geschafft");
      }
      for (var window : java.awt.Window.getWindows()) window.dispose();
    }
  }

  private static void ends() throws Exception {
    System.out.println("-- Bosse, bei denen Vadem nicht mehr fragen muss");
    for (var end : ENDS) {
      var rig = rig(end[0]);
      var step = step(rig, end[1]);
      for (int i = 2; i < end.length; i++) rig.line("Mira: " + end[i]);
      Checks.check(!rig.app.progress().isDone(step), end[1] + ": Sagt ein Spieler den Satz, zählt er nicht");
      var other = rig("G1_2");
      for (int i = 2; i < end.length; i++) other.line(end[i]);
      Checks.check(!other.app.progress().isDone(step(other, end[1])), end[1] + ": In einem anderen Gebiet auch nicht");
      for (int i = 2; i < end.length; i++) rig.line(end[i]);
      Checks.check(rig.app.progress().isDone(step), end[1] + ": Nach dem Satz ist er geschafft");
      Checks.check(again(rig).app.progress().isDone(step), end[1] + ": auch nach einem Neustart");
      for (var window : java.awt.Window.getWindows()) window.dispose();
    }
  }

  /** Sätze, die mit demselben Wortlaut beginnen und etwas anderes meinen, und Werte, die es im Endgame noch einmal gibt. */
  private static void parts() throws Exception {
    System.out.println("-- Nur der ganze Satz zählt");
    var rig = rig("G5_16", "G6_town", "G6_1", "G6_3");
    var step = step(rig, "Doryani töten, Kokon öffnen");
    rig.line("The Hooded One: The Thaumaturge endures within...");
    Checks.check(!rig.app.progress().isDone(step), "Der Satz am Eingang von Doryani's Dream ist kein Sieg");
    rig.app.refresh();
    Checks.check(rig.lead().equals("Doryani töten, Kokon öffnen"), "Der Kampf steht weiter vorn: " + rig.lead());
    rig.line("The Hooded One: The Thaumaturge endures...");
    Checks.check(rig.app.progress().isHalfway(step) && !rig.app.progress().isDone(step), "Der Satz nach dem Kampf ist der Sieg, Kokon und Gespräch bleiben offen");
    String one = "The Hooded One: He still lives";
    Checks.check(Guide.says(one + ".", one) && Guide.says(one + "...", one) && Guide.says(one, one) && Guide.says("The Hooded One: Good. He still lives.", one), "Satzzeichen und ein Satz davor stören nicht");
    Checks.check(!Guide.says(one + " within.", one) && !Guide.says(one + "!s", one + "s") && !Guide.says("The Hooded One: Maybe He still lives.", one) && !Guide.says("Alva: He still lives.", one), "Mehr Worte, andere Worte und andere Sprecher schon");
    var guide = rig.app.guide();
    for (String signal : guide.signals()) Checks.check0(signal.contains(": ") || signal.endsWith(":") || signal.matches("(You have received|has received|to \\[|increased |Recovery |FRGem|#).*"), "Ein Satz ohne Sprecher: " + signal);
    // Medved's Boon aus der Expedition gibt dieselben Werte wie der Trank von Elwynian und das Eye of Hinekora.
    for (String[] twin : new String[][] {{"G5_town", "Trank von Elwynian trinken", "5% increased maximum Life"}, {"G4_4_1", "In The Silent Hall beten", "5% increased maximum Mana"}}) {
      rig = rig(twin[0], "G_Endgame_Town");
      rig.line(": Alba has received " + twin[2] + ".");
      Checks.check(!done(rig, twin[1]), "Im Endgame ist „" + twin[2] + "“ nicht: " + twin[1]);
      rig = rig(twin[0]);
      rig.line(": Alba has received " + twin[2] + ".");
      Checks.check(done(rig, twin[1]), "In der Kampagne schon");
    }
  }

  private static Rig rig(String... zones) throws Exception {
    String name = "rig" + ++rigs;
    var rig = new Rig(folder.resolve(name), folder.resolve(name + ".txt"), true);
    rig.app.allowUpdates(false);
    rig.zone("G1_1", 1, 5);
    rig.rise("Alba", "Ranger", 2, 4);
    for (String zone : zones) go(rig, zone);
    return rig;
  }

  private static void go(Rig rig, String zone) throws Exception {
    rig.pass(120);
    rig.zone(zone, 20, zone.endsWith("_town") ? 1 : 6);
  }

  /** Neu gestartet mit einer Kopie der Daten und demselben Log. */
  private static Rig again(Rig rig) throws Exception {
    var at = Files.createDirectories(folder.resolve("rig" + ++rigs));
    for (String file : List.of("verlauf.txt", "einstellungen.txt")) Files.copy(rig.data.resolve(file), at.resolve(file));
    var log = folder.resolve("rig" + rigs + ".txt");
    Files.copy(rig.log, log);
    var fresh = new Rig(at, log, true);
    fresh.app.allowUpdates(false);
    return fresh;
  }

  private static Guide.Step step(Rig rig, String title) {
    return rig.app.guide().sections().stream().flatMap(s -> s.steps().stream()).filter(s -> s.title().equals(title)).findFirst().orElseThrow();
  }

  private static boolean done(Rig rig, String title) {
    return rig.app.progress().isDone(step(rig, title));
  }

  /** Der nächste Schritt, so wie er im großen und im kleinen Fenster steht. */
  private static void next(Rig rig, String wanted) {
    next(rig, wanted, wanted);
  }

  /** Geht es in einem anderen Gebiet weiter, steht klein zuerst das Gebiet und darunter, was dort zu tun ist. */
  private static void next(Rig rig, String wanted, String brief) {
    rig.app.refresh();
    String found = rig.lead();
    rig.click("klein");
    String small = rig.brief();
    boolean isNamed = brief.equals(wanted) || rig.texts().contains("Dort: " + wanted);
    rig.click("gross");
    Checks.check(found.equals(wanted) && small.equals(brief) && isNamed, "Groß und klein: " + found + (small.equals(found) ? "" : ", klein aber " + small));
  }

  private static void dreams() throws Exception {
    System.out.println("-- Drei Träume in jeder Reihenfolge, mit dem Satz des Hooded One");
    for (int second = 2; second < 4; second++) for (var order : ORDERS) {
      var rig = rig("G5_16", "G6_town", "G6_1");
      rig.app.remember("haken G6_town/Mit dem Hooded One reden");
      for (int i = 0; i < 3; i++) {
        var dream = DREAMS.get(order[i]);
        go(rig, dream.get(1));
        String title = dream.get(0) + " töten, Kokon öffnen";
        rig.pass(120);
        // Derselbe Satz von jemand anderem oder über einen anderen Traum sagt nichts.
        rig.line("Alva: " + dream.get(second));
        rig.line("Hooded: " + dream.get(second));
        rig.line("The Hooded One: " + DREAMS.get((order[i] + 1) % 3).get(second));
        Checks.check0(!done(rig, title), "Der falsche Satz zählt: " + title);
        rig.line("The Hooded One: " + dream.get(second));
        Checks.check0(rig.app.progress().isHalfway(step(rig, title)) && !done(rig, title), "Der Satz zählt nicht als Sieg: " + title);
        next(rig, "Kokon öffnen, mit " + dream.get(0) + " reden");
        rig.has(false, "Boss");
        // Nach dem Gespräch sagt der Hooded One noch etwas. Wer es überspringt, ist mit der Rückkehr fertig, ohne Klick.
        if (i == 1) {
          rig.line("The Hooded One: Press on. You must find the others.");
          Checks.check0(done(rig, title), "Das Ende des Gesprächs zählt nicht: " + title);
        }
        String wanted = i == 2 ? "Nach allen drei Träumen: Oriana's Dream" : DREAMS.get(java.util.stream.IntStream.range(i + 1, 3).map(k -> order[k]).min().orElseThrow()).get(0) + "'s Dream machen";
        if (i == 1) next(rig, wanted, "Zurück nach Corrupted Expanse");
        go(rig, "G6_1");
        Checks.check0(done(rig, title), "Nach der Rückkehr noch offen: " + title);
        next(rig, wanted);
        Checks.check0(rig.app.route().unsure() == null, "Fragt trotzdem noch: " + rig.app.route().unsure());
      }
    }
  }

  private static void silent() throws Exception {
    System.out.println("-- Ohne die Sätze fragt das kleine Fenster");
    var rig = rig("G5_16", "G6_town", "G6_1");
    rig.app.remember("haken G6_town/Mit dem Hooded One reden");
    rig.app.refresh();
    rig.click("klein");
    for (var dream : DREAMS) {
      go(rig, dream.get(1));
      rig.has(false, "Noch nicht");
      go(rig, "G6_1");
      rig.has(true, "Ist " + dream.get(0) + " frei?");
      Shots.save0(rig.app, "klein-frage");
      if (dream == DREAMS.getFirst()) {
        rig.click("Noch nicht");
        rig.has(false, "Ist Asala frei?");
        Checks.check(rig.brief().equals("Asala's Dream machen"), "Nach „Noch nicht“ bleibt der Traum dran");
        go(rig, dream.get(1));
        go(rig, "G6_1");
      }
      rig.click("Ja");
      rig.has(false, "Ist " + dream.get(0) + " frei?");
    }
    Checks.check(rig.brief().equals("Nach allen drei Träumen: Oriana's Dream"), "Danach klein: " + rig.brief());
    // Eine lange Frage steht über ihren Knöpfen, eine nach einem Bonus gibt es klein nicht.
    rig = rig("G1_town", "G1_2", "G1_4", "G1_town");
    rig.click("klein");
    rig.has(false, "?");
    // Endgame: Auch hier hängt der nächste Schritt an der Antwort.
    rig = rig("G6_6_2", "G_Endgame_Town");
    rig.app.remember("haken G6_6_2/The Beast töten");
    rig.app.remember("haken G_Endgame_Town/Mit Doryani reden und Buch benutzen");
    rig.pass(120);
    rig.zone("MapHeadland", 65, 7);
    go(rig, "G_Endgame_Town");
    rig.app.refresh();
    rig.click("klein");
    rig.has(true, "Steht rechts in der Questliste jetzt „Speak to Doryani“?");
    Shots.save0(rig.app, "klein-frage-karte");
    rig.click("Ja");
    Checks.check(done(rig, "Die erste Karte schaffen"), "Die erste Karte ist geschafft");
  }

  private static void king() throws Exception {
    System.out.println("-- The King in the Mists");
    String title = "The King in the Mists töten";
    for (String words : List.of("We will meet again...", "So long as you know me, I will always exist...", "This is not the end...")) {
      var rig = rig("G1_town", "G1_12");
      for (String lost : List.of("Begone!", "Oblivion awaits!")) {
        rig.line("The King in the Mists: " + lost);
        rig.line(": Alba has been slain.");
        go(rig, "G1_12");
        Checks.check0(!done(rig, title), lost + " zählt als Sieg");
      }
      rig.line("Una: " + words);
      Checks.check0(!done(rig, title), "Falscher Sprecher");
      rig.line("The King in the Mists: " + words);
      Checks.check(done(rig, title), words);
      go(rig, "G1_town");
      rig.has(true, "Belohnung bei Finn holen");
      rig = rig("G1_town", "G1_12", "G1_town");
      rig.line("The King in the Mists: " + words);
      Checks.check0(!done(rig, title), "Falsches Gebiet");
    }
  }

  private static String test(String name) {
    return name + "'s Test schaffen, Tattoo wählen";
  }

  private static void tests() throws Exception {
    System.out.println("-- Drei Tests in den Halls of the Dead");
    for (var order : ORDERS) {
      var rig = rig("G4_town", "G4_4_1", "G4_4_2");
      for (int i = 0; i < 3; i++) {
        String name = TESTS.get(order[i]).get(0);
        String words = TESTS.get(order[i]).get(1);
        rig.line(name + ": " + words);
        Checks.check0(!rig.app.progress().isHalfway(step(rig, test(name))), "Es sagt nicht " + name + ", sondern Hinekora");
        rig.line("Hinekora: " + words);
        Checks.check0(rig.app.progress().isHalfway(step(rig, test(name))) && !done(rig, test(name)), "Bestanden ist noch nicht bestätigt: " + name);
        rig.app.refresh();
        String text = String.join("\n", rig.texts());
        Checks.check0(text.split("'s Test ist geschafft. Zur Wahl stehen", -1).length - 1 == i + 1, "So viele stehen als geschafft da, erwartet " + (i + 1) + ": " + text);
        Checks.check0(text.contains("Tattoo von " + name + " wählen") && !text.contains(test(name)), "Offen ist nur noch das Tattoo von " + name + ": " + text);
        if (i == 1) {
          String last = TESTS.get(order[2]).get(0);
          Checks.check(rig.lead().equals(test(last)) && text.contains("Von den drei Tests fehlt nur noch dieser."), "Es fehlt noch: " + last);
          if (order == ORDERS[0]) Shots.save0(rig.app, "drei-tests");
        }
      }
      if (!rig.lead().equals("Tattoo von Tasalio wählen")) rig.click("Tattoo von Tasalio wählen");
      rig.clickBelow("Tattoo von Tasalio wählen", "Erledigt");
      Checks.check0(done(rig, test("Tasalio")) && !done(rig, test("Tawhoa")), "Bestätigt gilt nur für diesen");
      go(rig, "G4_town");
      rig.has(true, "Hast du dort auch dein Tattoo gewählt?");
    }
    // Ein anderes Spiel als Englisch: Kein Satz kommt an. Dann reicht eine Frage für alle drei.
    var rig = rig("G4_town", "G4_4_1", "G4_4_2", "G4_town");
    rig.app.remember("haken G4_4_1/In The Silent Hall beten");
    while (rig.app.route().openQuestion() != null && rig.app.route().askedTogether(rig.app.route().openQuestion()).isEmpty()) rig.app.remember("haken " + rig.app.route().openQuestion().key());
    rig.app.refresh();
    rig.has(true, "Hast du alle drei Tests in den Halls of the Dead geschafft und je ein Tattoo gewählt?");
    rig.click("Ja, alle");
    for (var one : TESTS) Checks.check0(done(rig, test(one.get(0))), "Nach „Ja, alle“ offen: " + one.get(0));
    rig.has(false, "Halls of the Dead geschafft");
  }

  /** Ein Haken aus einer Fassung, in der die drei Tests noch ein Schritt waren. */
  private static void older() throws Exception {
    var rig = rig("G4_town", "G4_4_2", "G4_town");
    rig.app.remember("haken G4_4_2/Drei Tests für Tattoos");
    for (var one : TESTS) Checks.check(done(rig, test(one.get(0))), "Der alte Haken gilt auch für " + one.get(0));
  }

  /** In einem Nebengebiet mit offenem Bonus steht der oben, danach wieder der Hauptweg. In Hauptgebieten ändert sich nichts. */
  private static void side() throws Exception {
    System.out.println("-- Nebengebiete");
    String[][] places = {{"G1_12", "Drei kleine Altäre erledigen"}, {"G3_4", "Schlangengift holen (Corpse-snake Venom)"}, {"G3_7", "Ignagduk, the Bog Witch töten"}, {"G3_9", "Mektul, the Forgemaster töten"},
        {"G4_2_2", "Captain Hartlin töten, Verisium nehmen"}, {"G4_4_2", "Tawhoa's Test schaffen, Tattoo wählen"}, {"G4_4_3", "Silver Coin zu Navali"},
        {"G5_6", "Thrax töten, Veronica mitnehmen"}, {"G5_8_2", "Heart of the Blight zerstören"}, {"G5_4", "Armando, the Showman töten"}};
    for (var place : places) {
      var rig = rig();
      var app = rig.app;
      int at = app.guide().section(place[0]).index();
      for (var section : app.guide().sections()) if (section.index() < at && section.isPlace()) rig.zone(section.id(), 20, 6);
      go(rig, place[0]);
      app.refresh();
      var big = rig.texts();
      String main = app.route().next().title();
      Checks.check(rig.lead().equals(place[1]) && big.contains("Hauptweg: " + main), place[0] + ": " + rig.lead() + ", Hauptweg: " + main);
      rig.click("klein");
      Checks.check0(rig.brief().equals(place[1]) && rig.texts().stream().anyMatch(t -> t.endsWith("Hauptweg: " + main)), "Klein: " + rig.texts());
      if (place[0].equals("G5_6") || place[0].equals("G1_12")) Shots.save0(app, "nebengebiet-klein-" + place[0]);
      rig.click("gross");
      if (place[0].equals("G5_6")) Shots.save0(app, "nebengebiet");
      rig.click("Hauptweg: " + main);
      Checks.check0(java.util.Collections.frequency(rig.texts(), main) == 1, "Der Hauptweg klappt nicht auf");
      for (var step : app.guide().section(place[0]).steps()) if (app.route().bonusOf(step) != null) app.remember("haken " + step.key());
      app.refresh();
      big = rig.texts();
      Checks.check0(app.route().side() == null && rig.lead().equals(main), "Nach dem Bonus steht nicht der Hauptweg da: " + big);
    }
    var rig = rig();
    int main = 0;
    for (var section : rig.app.guide().sections()) if (section.isPlace() && section.act() < Atlas.ACT && rig.app.guide().sections().stream().anyMatch(s -> s.id().equals(section.id()) && s.hasStory())) {
      rig.zone(section.id(), 20, 6);
      Checks.check0(rig.app.route().side() == null, "Hier gilt die Regel nicht: " + section.name());
      main++;
    }
    Checks.check(main > 60, main + " Abschnitte der Hauptquest bleiben, wie sie waren");
  }

  private static void big(Rig rig, String wanted, String where) {
    rig.app.refresh();
    String found = rig.lead();
    Checks.check(found.equals(wanted), where + ": " + found);
  }

  /** The Grim Tangle zu früh betreten, auch mehrmals, ist kein Beweis. Die erste Folge stammt aus einem echten Lauf. */
  private static void tangle() throws Exception {
    System.out.println("-- The Grim Tangle");
    var rig = rig("G1_town", "G1_2", "G1_4");
    big(rig, "Eingang zu The Red Vale finden", "The Grelwood");
    go(rig, "G1_6");
    big(rig, "Eingang zu The Red Vale finden", "zu früh in The Grim Tangle");
    go(rig, "G1_4");
    go(rig, "G1_5");
    big(rig, "Drei Obelisks of Rust erledigen", "The Red Vale");
    rig.line("The Rust King: Rust and ruin.");
    big(rig, "The Rust King töten, dann in die Stadt", "Der Boss ist da");
    go(rig, "G1_town");
    big(rig, "Runen zu Renly bringen", "Clearfell Encampment");
    go(rig, "G1_4");
    big(rig, "Drei Siegel am Tree of Souls zerstören", "zurück in The Grelwood");
    rig.line("Una: Good. Now the others!");
    big(rig, "Drei Siegel am Tree of Souls zerstören", "erstes Siegel");
    go(rig, "G1_6");
    big(rig, "Una rufen, damit sie die Wurzeln wegräumt", "The Grim Tangle");
    rig.line("Una: The old magicks still thrive!");
    big(rig, "Ausgang zum Friedhof finden", "nach Unas Satz");
    go(rig, "G1_7");
    big(rig, "Wegpunkt holen und mit Lachlann reden", "Cemetery of the Eternals");
    rig = rig("G1_town", "G1_2", "G1_4", "G1_6", "G1_town", "G1_6", "G1_4", "G1_6");
    big(rig, "Eingang zu The Red Vale finden", "dritter Besuch ohne The Red Vale");
    // Ohne Unas Sätze reicht der Besuch, sobald The Red Vale davor lag.
    rig = rig("G1_town", "G1_2", "G1_4", "G1_5", "G1_town", "G1_4", "G1_6");
    Checks.check(rig.app.progress().isVisible(step(rig, "Una rufen, damit sie die Wurzeln wegräumt")), "Ohne die Sätze zählt der Besuch nach The Red Vale");
  }

  /** Derselbe Bonus kommt in Akt 3 noch einmal. Der Schädel aus Freythorn gilt damit nicht als benutzt. */
  private static void skull() throws Exception {
    System.out.println("-- Gembloom Skull");
    var rig = rig("G1_town", "G1_12", "G2_town", "G3_town", "G3_7");
    rig.line(": Alba has received +30 to [Spirit|Spirit].");
    Checks.check(!done(rig, "Gembloom Skull benutzen") && done(rig, "Ignagduk, the Bog Witch töten"), "+30 Spirit im Azak Bog gehört zu Ignagduk");
    rig = rig("G1_town", "G1_12");
    rig.line(": Alba has received +30 to [Spirit|Spirit].");
    Checks.check(done(rig, "Gembloom Skull benutzen"), "In Freythorn ist es der Schädel");
  }

  /** Was man weitergibt, wenn etwas nicht stimmt, nennt die Figur nicht beim Namen. */
  private static void report() throws Exception {
    System.out.println("-- Fehler melden");
    var rig = rig("G1_town", "G1_2");
    rig.line(": Alba has received +10% to [Resistances|Cold Resistance].");
    rig.click("Fehler melden");
    rig.click("Text ist unklar");
    rig.has(true, "Lokal vorgemerkt. Noch nichts verschickt.");
    String text = Files.readString(rig.data.resolve("stimmt-nicht.txt"));
    Checks.check(!text.contains("Alba") && text.contains("Figur Level 4") && text.contains("Cold Resistance"), text.strip());
  }

  private static void heart() throws Exception {
    System.out.println("-- Heart of the Blight");
    var rig = rig("G5_town", "G5_8_1", "G5_8_2");
    var step = step(rig, "Heart of the Blight zerstören");
    rig.line("Cedrus: Nice work!");
    Checks.check(!rig.app.progress().isHalfway(step), "Es muss Elwynian sein");
    rig.line("Elwynian: Nice work!");
    Checks.check(rig.app.progress().isHalfway(step) && !rig.app.progress().isDone(step), "Der Kampf ist gewonnen, der Schädel noch offen");
    next(rig, "Gemcrust Skull benutzen");
    rig.has(false, "Heart of the Blight zerstören");
    go(rig, "G5_town");
    rig.has(true, "Hast du auch den Gemcrust Skull mit rechts angeklickt?");
    rig = rig("G5_town");
    rig.line("Elwynian: Nice work!");
    Checks.check(!rig.app.progress().isHalfway(step(rig, "Heart of the Blight zerstören")), "In der Stadt sagt derselbe Satz nichts");
  }

  /** Jamanra am Tor: Sein Satz zählt nur von ihm und nur dort. Kommt er nicht oder von jemand anderem, fragt Vadem in der Stadt. */
  private static void gates() throws Exception {
    System.out.println("-- Jamanra in The Halani Gates");
    String words = "We will finish this, but not today.";
    String gate = "Asala rufen und drei Tore öffnen";
    String fight = "Jamanra, the Risen King besiegen";
    for (String who : List.of("Jamanra", "Jamanra, the Risen King")) {
      var rig = rig("G2_1", "G2_town", "G2_10_1", "G2_10_2", "G2_town", "G2_2", "G2_3");
      rig.line(who + ": " + words);
      Checks.check(done(rig, gate) && done(rig, fight), "Von ihm selbst gesagt: " + who);
      go(rig, "G2_town");
      rig.has(false, "Ist Jamanra am Tor");
    }
    for (String line : List.of("Alva: " + words, "Asala: " + words, "", ": Alba has been slain.")) {
      var rig = rig("G2_1", "G2_town", "G2_10_1", "G2_10_2", "G2_town", "G2_2", "G2_3");
      if (!line.isEmpty()) rig.line(line);
      Checks.check(!done(rig, gate) && !done(rig, fight), "Kein Sieg nach „" + line + "“");
      go(rig, "G2_town");
      rig.has(true, "Ist Jamanra am Tor in den Sandsturm geflohen?");
      if (line.isEmpty()) {
        rig.click("Ja, weiter");
        Checks.check(done(rig, gate) && done(rig, fight), "Ja schließt Tore und Kampf ab");
        next(rig, "Zarka und Asala ansprechen");
      } else {
        rig.click("Noch nicht");
        next(rig, gate, "Zurück nach The Halani Gates");
      }
    }
    var rig = rig("G2_1", "G2_town", "G2_2");
    rig.line("Jamanra, the Risen King: " + words);
    Checks.check(!done(rig, fight), "Woanders sagt derselbe Satz nichts");
  }

  private static void beast() throws Exception {
    System.out.println("-- The Beast");
    var rig = rig("G6_town", "G6_6_1", "G6_6_2");
    var step = step(rig, "The Beast töten");
    rig.line("Doryani: And so at last... it is done!");
    rig.line("The Hooded One: Good. You made it in time.");
    Checks.check(!rig.app.progress().isHalfway(step), "Anderer Sprecher, anderer Satz");
    rig.line("The Hooded One: And so at last... it is done!");
    Checks.check(rig.app.progress().isHalfway(step) && !rig.app.progress().isDone(step), "Der Kampf ist gewonnen, Beute und Doryani sind noch offen");
    next(rig, REST);
    rig.has(false, "The Beast töten");
    rig.has(false, "Es zieht dich an");
    // Zurück in der Stadt, bevor die Beute geholt ist: Nach dem Sieg fragt Vadem nicht noch einmal.
    go(rig, "G6_town");
    rig.has(false, "Ist The Beast besiegt?");
    rig.has(true, "Hast du The Beast's Loot geöffnet und mit Doryani geredet?");
    Shots.save0(rig.app, "beast-rest");
    rig.click("Noch nicht");
    next(rig, REST, "Zurück nach Nexus of Nightmare");
    rig.has(true, "Nexus of Nightmare");
    go(rig, "G6_6_2");
    next(rig, REST);
    go(rig, "G6_town");
    rig.click("klein");
    rig.has(true, "Hast du The Beast's Loot geöffnet und mit Doryani geredet?");
    rig.click("Ja");
    Checks.check(rig.app.progress().isDone(step), "Erst dieses Ja schließt den ganzen Schritt");
    rig.click("gross");
    // Ohne den Satz: Ein Ja zum Sieg sagt nichts über Beute und Gespräch, auch nicht nach einem Neustart.
    for (boolean small : new boolean[] {false, true}) {
      rig = rig("G6_town", "G6_6_1", "G6_6_2");
      go(rig, "G6_town");
      if (small) rig.click("klein");
      rig.has(true, "Ist The Beast besiegt?");
      rig.click(small ? "Ja" : "Ja, weiter");
      Checks.check(rig.app.progress().isHalfway(step) && !rig.app.progress().isDone(step), "Nur der Kampf ist gewonnen");
      rig.has(false, "Ist The Beast besiegt?");
      rig.has(true, "Hast du The Beast's Loot geöffnet und mit Doryani geredet?");
      rig.click("Noch nicht");
      if (small) rig.click("gross");
      next(rig, REST, "Zurück nach Nexus of Nightmare");
      // Im Test geht die Uhr des Spiels vor. Beim Neustart liegt die Antwort deshalb vor dem Betreten der Stadt, und die Frage ist wieder offen. Dann steht auch klein noch kein Weg.
      rig = again(rig);
      next(rig, REST);
      rig.has(true, "Hast du The Beast's Loot geöffnet und mit Doryani geredet?");
      Checks.check(rig.app.progress().isHalfway(step), "Auch nach dem Neustart");
    }
    // Weiter ins Endgame ist der Beweis für alles davor.
    rig = rig("G6_town", "G6_6_1", "G6_6_2");
    rig.line("The Hooded One: And so at last... it is done!");
    go(rig, "G_Endgame_Town");
    Checks.check(!rig.app.route().next().title().contains("The Beast töten"), "In der Endgame-Stadt ist es vorbei wie bisher");
    // Der Sieg fehlt noch: Dann bleibt es beim Kampf.
    rig = rig("G6_town", "G6_6_1", "G6_6_2");
    next(rig, "The Beast töten");
    go(rig, "G6_town");
    rig.click("Noch nicht");
    next(rig, "The Beast töten", "Zurück nach Nexus of Nightmare");
    rig = rig("G6_town");
    rig.line("The Hooded One: And so at last... it is done!");
    Checks.check(!rig.app.progress().isHalfway(step(rig, "The Beast töten")), "Woanders sagt derselbe Satz nichts");
  }
}
