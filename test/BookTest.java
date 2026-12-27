package vadem;

import java.awt.EventQueue;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.TreeSet;

/** Bücher mit Punkten: Die Meldung nennt nicht, welches gelesen wurde. Vadem hakt nur ab, was sicher ist, und fragt sonst einmal. */
public class BookTest {
  private static final String TWO = ": You have received 2 Passive Skill Points.";
  private static final String SETS = ": You have received 2 Weapon Set Passive Skill Points.";
  private static final String ASK = "Du hast gerade 2 Punkte bekommen. Woher war das Buch?";
  private static final String CROWBELL = "The Crowbell töten";
  private static final String UNA = "Una die Laute geben";
  private static final String KABALA = "Kabala, Constrictor Queen töten";
  private static Path folder;
  private static int rigs;
  /** So viele Bücher stehen im Log dieses Laufs. */
  private static int read;

  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    Files.createDirectories(Shots.OUT);
    folder = Files.createTempDirectory("buecher");
    EventQueue.invokeAndWait(() -> {
      try {
        places();
        carried();
        asked();
        unsure();
        restart();
        clicks();
        whichOne();
        nowhere();
        last();
        older();
        random();
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });
    System.out.println("Alles stimmt");
    System.exit(0);
  }

  private static Rig rig(String... zones) throws Exception {
    String name = "rig" + ++rigs;
    var rig = new Rig(folder.resolve(name), folder.resolve(name + ".txt"), true);
    rig.app.allowUpdates(false);
    read = 0;
    rig.zone("G1_1", 1, 5);
    rig.rise("Alba", "Ranger", 2, 4);
    for (String zone : zones) rig.zone(zone, 20, 6);
    return rig;
  }

  /** Beendet und neu gestartet, mit einer Kopie der Daten. Ohne Log bleibt nur der eigene Verlauf. */
  private static Rig again(Rig rig, boolean withLog, boolean isOlder) throws Exception {
    var at = Files.createDirectories(folder.resolve("rig" + ++rigs));
    for (String file : List.of("verlauf.txt", "einstellungen.txt")) if (Files.exists(rig.data.resolve(file)))
      Files.write(at.resolve(file), Files.readAllLines(rig.data.resolve(file)).stream().filter(l -> !isOlder || !l.startsWith("buecher-seit")).toList());
    var log = folder.resolve("rig" + rigs + ".txt");
    if (withLog) Files.copy(rig.log, log);
    return new Rig(at, log, true);
  }

  private static void book(Rig rig) throws Exception {
    rig.line(TWO);
    rig.line(SETS);
    read++;
    balanced(rig);
  }

  private static TreeSet<String> done(Rig rig) {
    var out = new TreeSet<String>();
    rig.app.guide().books().filter(rig.app.progress()::isDone).forEach(b -> out.add(b.title()));
    return out;
  }

  /** Abgehakte und ungeklärte Bücher zusammen sind immer so viele, wie gelesen wurden. */
  private static void balanced(Rig rig) {
    var progress = rig.app.progress();
    int known = (int) rig.app.guide().books().filter(b -> progress.isDone(b) && !progress.isTicked(b)).count();
    int told = (int) rig.app.guide().books().filter(progress::isTicked).count();
    int all = known + told + progress.undecidedBooks() + progress.strangeBooks();
    Checks.check0(all == read, all + " statt " + read + " Bücher: " + done(rig) + ", ungeklärt " + progress.undecidedBooks() + ", fremd " + progress.strangeBooks());
    for (var book : rig.app.guide().books().toList()) Checks.check0(!progress.isUndecided(book) || !progress.isMissing(book) && !progress.isDone(book), "Ungeklärt und trotzdem sicher: " + book);
  }

  private static Guide.Step step(Rig rig, String title) {
    return rig.app.guide().sections().stream().flatMap(s -> s.steps().stream()).filter(s -> s.title().equals(title)).findFirst().orElseThrow();
  }

  private static void state(Rig rig, String title, String wanted) {
    var step = step(rig, title);
    var progress = rig.app.progress();
    String is = progress.isDone(step) ? "geholt" : progress.isUndecided(step) ? "ungeklärt" : progress.isMissing(step) ? "fehlt" : "offen";
    Checks.check(is.equals(wanted), title + ": " + is);
  }

  /** Jedes Buch eines Bosses einmal am Fundort und einmal erst in der Stadt, ohne eins davor geholt zu haben. */
  private static void places() throws Exception {
    System.out.println("-- Jedes Buch am Fundort und in der Stadt");
    String[][] cases = {{"G1_11", "G1_town"}, {"G2_4_1", "G2_town"}, {"G3_3", "G3_town"}, {"G3_16", "G3_town"}, {"G4_4_3", "G4_town"}, {"G5_4", "G5_town"}, {"G6_5", "G_Endgame_Town"}};
    for (var c : cases) for (boolean there : new boolean[] {true, false}) {
      var rig = rig();
      var book = rig.app.guide().books().filter(b -> b.section().id().equals(c[0])).findFirst().orElseThrow();
      var before = new ArrayList<Guide.Step>();
      for (var section : rig.app.guide().sections()) if (section.index() <= book.section().index() && section.isPlace()) {
        rig.zone(section.id(), 40, section.index() + 5);
        rig.app.guide().books().filter(b -> rig.app.guide().placeOf(b).equals(section) && (b.section().isTown() || b.section().equals(section))).forEach(before::add);
      }
      if (!there) rig.zone(c[1], 40, 1);
      if (c[1].equals("G_Endgame_Town") && !there) before.add(step(rig, "Mit Doryani reden und Buch benutzen"));
      book(rig);
      String what = book.origin() + (there ? " am Fundort" : " in " + rig.app.guide().nameOf(c[1]));
      if (there || before.size() == 1) Checks.check(done(rig).equals(new TreeSet<>(List.of(book.title()))), what + ": " + done(rig));
      else Checks.check(done(rig).isEmpty() && new TreeSet<>(rig.app.progress().bookQuestion().stream().map(Guide.Step::key).toList()).equals(new TreeSet<>(before.stream().map(Guide.Step::key).toList())), what + ": gefragt zwischen " + rig.app.progress().bookQuestion().stream().map(Guide.Step::origin).toList());
      for (var other : before) Checks.check0(there ? other.equals(book) || rig.app.progress().isMissing(other) || !other.get("frage").isEmpty() : !rig.app.progress().isMissing(other), "Falsch eingeordnet: " + other);
    }
  }

  /** Ein mitgenommenes Buch, das nur eins sein kann. */
  private static void carried() throws Exception {
    System.out.println("-- Mitgenommen, aber eindeutig");
    var rig = rig("G2_town", "G3_1", "G3_town", "G3_3", "G3_2_1");
    book(rig);
    state(rig, "Mighty Silverfist töten", "geholt");
    rig.has(false, "Woher war das Buch?");
    rig = rig("G1_town", "G1_11", "G1_town");
    book(rig);
    state(rig, CROWBELL, "geholt");
    Checks.check(!rig.app.progress().isDone(step(rig, UNA)), "Die Laute ist noch nicht abgegeben");
    rig.zone("G1_13_1", 14, 8);
    rig.zone("G1_town", 15, 1);
    rig.has(true, "Hast du Unas Laute dabei?");
    book(rig);
    state(rig, UNA, "geholt");
    Checks.check(rig.app.progress().isDone(step(rig, "Una's Lute holen")), "Mit dem Buch ist auch die Laute abgegeben");
  }

  private static Rig between() throws Exception {
    var rig = rig("G1_town", "G1_11", "G1_13_1", "G1_town");
    book(rig);
    return rig;
  }

  /** Mehrere kommen infrage: Der Spieler sagt es, im großen und im kleinen Fenster. */
  private static void asked() throws Exception {
    System.out.println("-- Eine Frage, groß und klein");
    for (boolean small : new boolean[] {false, true}) for (var answer : List.of("The Crowbell", "Una, für die Laute")) {
      var rig = between();
      if (small) rig.click("klein");
      rig.has(true, ASK);
      state(rig, CROWBELL, "ungeklärt");
      state(rig, UNA, "ungeklärt");
      Shots.save0(rig.app, small ? "buch-frage-klein" : "buch-frage");
      rig.click(answer);
      balanced(rig);
      rig.has(false, "Woher war das Buch?");
      state(rig, CROWBELL, answer.startsWith("The") ? "geholt" : "fehlt");
      state(rig, UNA, answer.startsWith("The") ? "fehlt" : "geholt");
      // Das andere Buch ist danach das einzige, das noch infrage kommt.
      book(rig);
      Checks.check(done(rig).size() == 2, "Beide geholt: " + done(rig));
      rig.has(false, "Woher war das Buch?");
    }
    var rig = between();
    rig.zone("G1_11", 14, 8);
    rig.has(true, "In Clearfell Encampment hast du 2 Punkte bekommen. Woher war das Buch?");
    book(rig);
    Checks.check(done(rig).size() == 2, "Das zweite Buch am Fundort klärt auch das erste: " + done(rig));
  }

  /** „Weiß ich nicht“: keine zweite Frage, nichts fehlt sicher, und auf der Seite der Boni steht, wie man nachsieht. */
  private static void unsure() throws Exception {
    System.out.println("-- Weiß ich nicht");
    var rig = between();
    rig.click("Weiß ich nicht");
    balanced(rig);
    rig.has(false, "Woher war das Buch?");
    state(rig, CROWBELL, "ungeklärt");
    state(rig, UNA, "ungeklärt");
    rig.app.guideWindow().show(GuideWindow.Tab.HERO, "boni");
    rig.has(true, "Du hast ein Buch mit 2 Punkten gelesen, aber nicht am Fundort.");
    rig.clickBelow("Hast du die schon?", "+2 Punkte im Passivbaum");
    rig.has(true, "Bietet sie The Lost Lute noch an");
    Shots.save0(rig.app, "buch-ungeklaert");
    String text = String.join("\n", rig.texts());
    Checks.check(!text.contains("Fehlt noch\nAlle") || text.indexOf("The Crowbell") < text.indexOf("Alle lassen sich nachholen"), "Unter „Fehlt noch“ steht keins der beiden");
    book(rig);
    Checks.check(done(rig).size() == 2 && rig.app.progress().undecidedBooks() == 0, "Nach dem zweiten Buch stehen beide fest: " + done(rig));
  }

  /** Mitten in der Frage beendet: Danach steht alles wieder so da. */
  private static void restart() throws Exception {
    System.out.println("-- Neustart");
    var rig = between();
    var again = again(rig, true, false);
    balanced(again);
    again.has(true, "Woher war das Buch?");
    again.click("The Crowbell");
    again = again(again, true, false);
    balanced(again);
    state(again, CROWBELL, "geholt");
    state(again, UNA, "fehlt");
    again.has(false, "Woher war das Buch?");
    // Das Spiel hat sein Log geleert.
    rig = between();
    again = again(rig, false, false);
    balanced(again);
    again.has(true, "Woher war das Buch?");
    again.click("Weiß ich nicht");
    again = again(again, false, false);
    balanced(again);
    again.has(false, "Woher war das Buch?");
    state(again, UNA, "ungeklärt");
  }

  /** Eigene Klicks gewinnen: abhaken, wieder öffnen, „Fehlt noch“. */
  private static void clicks() throws Exception {
    System.out.println("-- Eigene Klicks");
    var rig = between();
    rig.app.remember("haken G1_11/" + CROWBELL);
    state(rig, UNA, "fehlt");
    Checks.check(rig.app.progress().bookQuestion().isEmpty(), "Selbst abgehakt ist auch eine Antwort");
    rig.app.remember("offen G1_11/" + CROWBELL);
    state(rig, CROWBELL, "ungeklärt");
    state(rig, UNA, "ungeklärt");
    rig.app.remember("fehlt G1_11/" + CROWBELL);
    state(rig, CROWBELL, "fehlt");
    state(rig, UNA, "geholt");
    rig = rig("G1_town", "G1_11");
    book(rig);
    state(rig, CROWBELL, "geholt");
    rig.app.remember("offen G1_11/" + CROWBELL);
    state(rig, CROWBELL, "fehlt");
    Checks.check(rig.app.progress().strangeBooks() == 1, "Dann ist offen, woher das Buch kam");
    rig = between();
    rig.app.remember("haken G1_11/" + CROWBELL);
    rig.app.remember("haken G1_town/" + UNA);
    Checks.check(done(rig).size() == 2 && rig.app.progress().undecidedBooks() == 0 && rig.app.progress().strangeBooks() == 0, "Beide selbst abgehakt");
  }

  /** Zwei Fragen sind offen. Das erste Buch kann The Crowbell oder Una sein, das zweite auch Kabala. Gefragt wird nach dem zweiten. */
  private static Rig two() throws Exception {
    var rig = between();
    rig.zone("G2_4_1", 20, 9);
    rig.zone("G2_town", 21, 1);
    book(rig);
    rig.has(true, ASK);
    return rig;
  }

  /** Die Antwort gilt für das Buch, nach dem gefragt wurde, auch nach einem Neustart. */
  private static void whichOne() throws Exception {
    System.out.println("-- Zwei offene Bücher");
    var rig = two();
    rig.click("Una, für die Laute");
    for (int run = 0; run < 3; run++) {
      balanced(rig);
      state(rig, UNA, "geholt");
      state(rig, CROWBELL, "geholt");
      state(rig, KABALA, "fehlt");
      rig.has(false, "Woher war das Buch?");
      rig = again(rig, run == 0, false);
    }
    // Als zweite Antwort Kabala: Danach geht es um das erste Buch, und Kabala steht nicht mehr zur Wahl.
    rig = two();
    rig.click("Kabala");
    balanced(rig);
    state(rig, KABALA, "geholt");
    rig.has(true, "In Clearfell Encampment hast du 2 Punkte bekommen. Woher war das Buch?");
    Checks.check(rig.app.progress().bookQuestion().stream().map(Guide.Step::title).toList().equals(List.of(CROWBELL, UNA)), "Zur Wahl: " + rig.app.progress().bookQuestion());
    rig = again(rig, true, false);
    rig.click("Una, für die Laute");
    state(rig, UNA, "geholt");
    state(rig, CROWBELL, "fehlt");
    // „Weiß ich nicht“ gilt auch nur für dieses Buch.
    rig = two();
    rig.click("Weiß ich nicht");
    rig.has(true, "In Clearfell Encampment hast du 2 Punkte bekommen. Woher war das Buch?");
    rig = again(rig, false, false);
    rig.click("The Crowbell");
    balanced(rig);
    state(rig, CROWBELL, "geholt");
    state(rig, UNA, "ungeklärt");
    state(rig, KABALA, "ungeklärt");
    // Zurückgenommen: Das zweite Buch ist wieder offen, das erste bleibt.
    rig = two();
    rig.click("Una, für die Laute");
    rig.app.remember("offen G1_town/" + UNA);
    rig.app.refresh();
    balanced(rig);
    state(rig, CROWBELL, "geholt");
    state(rig, UNA, "ungeklärt");
    state(rig, KABALA, "ungeklärt");
    // Ein Haken im Nachschlagewerk oder aus einer älteren Fassung sagt nicht, welches der beiden es war. Vadem fragt dann weiter und behauptet nichts über das andere.
    rig = two();
    rig.app.remember("haken G1_town/" + UNA);
    rig.app.refresh();
    for (int run = 0; run < 2; run++) {
      balanced(rig);
      state(rig, UNA, "geholt");
      state(rig, CROWBELL, "ungeklärt");
      state(rig, KABALA, "ungeklärt");
      Checks.check(rig.app.progress().undecidedBooks() == 1, "Eins ist noch ungeklärt");
      rig = again(rig, true, false);
    }
    rig.click("Kabala");
    balanced(rig);
    Checks.check(done(rig).equals(new TreeSet<>(List.of(UNA, KABALA))), "Dann war das erste die Laute: " + done(rig));
    // Beide Bücher in derselben Sekunde gelesen: Die Antwort trifft trotzdem das richtige.
    rig = two();
    String asked = rig.app.progress().askedBook();
    book(rig);
    rig.app.remember("buch " + asked + " G2_4_1/" + KABALA);
    rig = again(rig, true, false);
    Checks.check(done(rig).size() == 3, "Drei Bücher, alle drei geholt: " + done(rig));
    // Eine Antwort auf ein Buch, das der Verlauf nicht mehr kennt, bleibt ein Haken.
    rig = rig("G1_town", "G1_11");
    rig.app.remember("buch 2020/01/01_10:00:00#1 G1_11/" + CROWBELL);
    rig.app.remember("buch kaputt");
    Checks.check(done(rig).size() == 1 && rig.app.progress().strangeBooks() == 0, "Ohne das Buch bleibt der Haken");
  }

  /** Kein Buch kommt infrage: gemerkt, aber nichts abgehakt. */
  private static void nowhere() throws Exception {
    System.out.println("-- Quelle unbekannt");
    var rig = rig("G1_town", "G1_2");
    book(rig);
    Checks.check(done(rig).isEmpty() && rig.app.progress().strangeBooks() == 1, "Nichts abgehakt");
    rig.has(false, "Woher war das Buch?");
    rig.app.guideWindow().show(GuideWindow.Tab.HERO, "boni");
    rig.has(true, "Dazu ein Buch mit 2 Punkten aus unbekannter Quelle.");
  }

  /** Orianas Buch erst bei Doryani gelesen. Sein Buch bleibt der nächste Schritt. */
  private static void last() throws Exception {
    System.out.println("-- Oriana und Doryani");
    var rig = rig("G6_5", "G6_6_1", "G6_6_2", "G_Endgame_Town");
    if (rig.app.route().unsure() != null) rig.app.remember("haken G6_6_2/The Beast töten");
    rig.app.refresh();
    book(rig);
    state(rig, "Mit Doryani reden und Buch benutzen", "ungeklärt");
    Checks.check(rig.app.route().next().title().equals("Mit Doryani reden und Buch benutzen"), "Als Nächstes: " + rig.app.route().next());
    rig.has(true, "Woher war das Buch?");
    rig.click("Oriana");
    state(rig, "Buch von Oriana benutzen", "geholt");
    Checks.check(rig.app.route().next().title().equals("Mit Doryani reden und Buch benutzen"), "Sein Buch steht noch da");
    book(rig);
    state(rig, "Mit Doryani reden und Buch benutzen", "geholt");
  }

  /** Eine ältere Fassung hat Una abgehakt, obwohl es das Buch von The Crowbell war. Daraus wird eine Frage. */
  private static void older() throws Exception {
    System.out.println("-- Stand einer älteren Fassung");
    var rig = rig("G1_town", "G1_11", "G1_town");
    book(rig);
    Thread.sleep(1100);
    var again = again(rig, true, true);
    balanced(again);
    again.has(true, "Ein Buch mit 2 Punkten hat Vadem früher vielleicht falsch abgehakt. Woher war das Buch?");
    state(again, CROWBELL, "ungeklärt");
    state(again, UNA, "ungeklärt");
    again.click("The Crowbell");
    state(again, CROWBELL, "geholt");
    state(again, UNA, "fehlt");
    again.zone("G1_13_1", 14, 8);
    again.zone("G1_town", 15, 1);
    book(again);
    state(again, UNA, "geholt");
    // Wo die alte und die neue Regel dasselbe sagen, wird nicht gefragt.
    rig = rig("G1_town", "G1_11");
    book(rig);
    rig.zone("G1_13_1", 14, 8);
    rig.zone("G1_town", 15, 1);
    book(rig);
    Thread.sleep(1100);
    again = again(rig, true, true);
    balanced(again);
    Checks.check(done(again).size() == 2, "Beide weiter abgehakt");
    again.has(false, "Woher war das Buch?");
  }

  /** Beliebige Reihenfolge: Es wird nie mehr abgehakt als gelesen, und nie eins, dessen Gebiet noch nicht dran war. */
  private static void random() throws Exception {
    System.out.println("-- Beliebige Wege");
    var random = new Random(12);
    int books = 0;
    for (int run = 0; run < 25; run++) {
      var rig = rig();
      var places = rig.app.guide().sections().stream().filter(s -> s.isPlace() && !s.isAnyMap() && !Atlas.isMap(s.id())).toList();
      for (int at = 0; at < places.size(); at += 1 + random.nextInt(4)) {
        rig.zone(places.get(at).id(), 40, 7 + at);
        if (random.nextInt(6) > 0) continue;
        if (read < 12) book(rig);
        books++;
        for (var book : rig.app.guide().books().toList()) {
          var place = book.section().isTown() ? rig.app.guide().placeOf(book) : book.section();
          Checks.check0(!rig.app.progress().isDone(book) || rig.app.progress().wasVisited(place.id()), "Abgehakt, ohne dort gewesen zu sein: " + book);
        }
      }
    }
    Checks.check(books > 100, books + " Bücher auf 25 Wegen, die Rechnung geht immer auf");
  }
}
