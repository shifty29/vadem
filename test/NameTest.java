package vadem;

import java.awt.EventQueue;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Boni mit einem Namen: Solange die eigene Figur keinen hat, gehören sie niemandem. Und kein Name kommt in eine Datei, die man weitergibt. */
public class NameTest {
  private static final String COLD = " has received +10% to [Resistances|Cold Resistance].";
  private static final String BEIRA = "Beira töten und ihren Kopf benutzen";
  private static final List<String> NAMES = List.of("Alba", "Gast", "Berit", "Mira");
  private static Path folder;
  private static int rigs;

  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    Files.createDirectories(Shots.OUT);
    folder = Files.createTempDirectory("namen");
    EventQueue.invokeAndWait(() -> {
      try {
        foreign();
        own();
        unnamed();
        older();
        reports();
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });
    System.out.println("Alles stimmt");
    System.exit(0);
  }

  /** Eine Figur in Clearfell, die noch kein Level aufgestiegen ist. */
  private static Rig rig() throws Exception {
    String name = "rig" + ++rigs;
    var rig = new Rig(folder.resolve(name), folder.resolve(name + ".txt"), true);
    rig.app.allowUpdates(false);
    for (String zone : List.of("G1_1", "G1_town", "G1_2")) rig.zone(zone, 2, zone.endsWith("_town") ? 1 : 5);
    return rig;
  }

  private static Rig again(Rig rig, boolean withLog) throws Exception {
    var at = Files.createDirectories(folder.resolve("rig" + ++rigs));
    for (String file : List.of("verlauf.txt", "einstellungen.txt", "stimmt-nicht.txt")) if (Files.exists(rig.data.resolve(file))) Files.copy(rig.data.resolve(file), at.resolve(file));
    var log = folder.resolve("rig" + rigs + ".txt");
    if (withLog) Files.copy(rig.log, log);
    return new Rig(at, log, true);
  }

  private static Guide.Step step(Rig rig) {
    return rig.app.guide().section("G1_2").steps().stream().filter(s -> s.title().equals(BEIRA)).findFirst().orElseThrow();
  }

  /** Geholt oder offen. Offen heißt: Vadem behauptet nicht, dass er fehlt, denn die Zeile kommt auf 1.0 vielleicht gar nicht mehr. */
  private static void state(Rig rig, boolean done, String when) {
    var progress = rig.app.progress();
    Checks.check(progress.isDone(step(rig)) == done && !progress.isMissing(step(rig)), when + ": " + (progress.isDone(step(rig)) ? "geholt" : progress.isMissing(step(rig)) ? "fehlt" : "offen"));
  }

  private static void foreign() throws Exception {
    System.out.println("-- Der Bonus eines Mitspielers, bevor der eigene Name feststeht");
    var rig = rig();
    rig.line(": Gast" + COLD);
    state(rig, false, "Name noch unbekannt");
    Checks.check(!Files.readString(rig.data.resolve("verlauf.txt")).contains("Gast"), "Der fremde Name steht nicht im Verlauf");
    rig.rise("Alba", "Ranger", 2, 2);
    state(rig, false, "Alba steigt auf");
    state(again(rig, true), false, "Neustart");
    state(again(rig, false), false, "Neustart ohne Log");
    Checks.check(!Files.readString(rig.data.resolve("verlauf.txt")).contains("Gast"), "Auch danach nicht");
    rig.line(": Gast" + COLD);
    state(rig, false, "Alba ist bekannt");
  }

  private static void own() throws Exception {
    System.out.println("-- Der eigene Bonus, bevor der Name feststeht");
    var rig = rig();
    rig.line(": Gast" + COLD);
    rig.line(": Alba" + COLD);
    state(rig, false, "Zwei Namen, keiner davon sicher");
    rig.rise("Alba", "Ranger", 2, 2);
    state(rig, true, "Alba steigt auf");
    state(again(rig, true), true, "Neustart");
    state(again(rig, false), true, "Neustart ohne Log");
    // Dieselbe Figur, aber Alba ist ein Mitspieler: Erst steht sie als eigene da, dann verlässt sie das Gebiet.
    rig = rig();
    rig.line(": Alba" + COLD);
    rig.rise("Alba", "Ranger", 2, 2);
    rig.line(": Alba has left the area.");
    state(rig, false, "Alba war ein Mitspieler");
    // Eigene Haken bleiben.
    rig = rig();
    rig.app.remember("haken G1_2/" + BEIRA);
    rig.line(": Gast" + COLD);
    rig.rise("Alba", "Ranger", 2, 2);
    state(rig, true, "Selbst abgehakt");
  }

  private static void unnamed() throws Exception {
    System.out.println("-- Punkte ohne Namen gehören immer der eigenen Figur");
    var rig = rig();
    rig.zone("G1_11", 14, 5);
    rig.line(": You have received 2 Passive Skill Points.");
    Checks.check(rig.app.guide().books().filter(rig.app.progress()::isDone).count() == 1, "Buch gezählt, auch ohne Namen");
    rig.rise("Alba", "Ranger", 2, 2);
    Checks.check(rig.app.guide().books().filter(rig.app.progress()::isDone).count() == 1, "Und nur einmal");
  }

  /** Der Verlauf aus 1.12.0 nennt den Mitspieler noch. Der falsche Haken verschwindet, die eigenen Zeilen bleiben. */
  private static void older() throws Exception {
    System.out.println("-- Verlauf aus 1.12.0");
    var at = Files.createDirectories(folder.resolve("rig" + ++rigs));
    Files.write(at.resolve("einstellungen.txt"), List.of("einverstanden=ja", "buecher-seit=0"));
    Files.write(at.resolve("verlauf.txt"), List.of("2026/01/01 10:00:00\tGenerating level 1 area \"G1_1\" with seed 5", "2026/01/01 10:01:00\tGenerating level 2 area \"G1_2\" with seed 5",
        "2026/01/01 10:02:00\t: Gast" + COLD, "2026/01/01 10:03:00\t: Alba (Ranger) is now level 2"));
    var log = folder.resolve("rig" + rigs + ".txt");
    Files.writeString(log, "");
    var rig = new Rig(at, log, true);
    state(rig, false, "Alba hat ihn nicht");
    String left = Files.readString(at.resolve("verlauf.txt"));
    Checks.check(!left.contains("Gast") && left.lines().count() == 3, "Nur die fremde Zeile ist weg");
  }

  private static void reports() throws Exception {
    System.out.println("-- Kein Name in „stimmt-nicht.txt“");
    // unbekannt, bekannt, vermutet und gewechselt
    for (String who : List.of("unbekannt", "bekannt", "vermutet", "gewechselt")) {
      var rig = rig();
      if (!who.equals("unbekannt")) rig.rise("Alba", "Ranger", 2, 3);
      if (who.equals("vermutet") || who.equals("gewechselt")) {
        rig.line("Async connecting to login.pathofexile.com");
        rig.zone("G1_2", 2, 77);
      }
      rig.line(": Gast" + COLD);
      rig.line(": Alba" + COLD);
      rig.line("Mira: We will finish this, but not today.");
      rig.line(": Berit has been slain.");
      if (who.equals("gewechselt")) {
        rig.rise("Berit", "Witch", 2, 2);
        rig.app.session().confirmUnknown();
        Checks.check(rig.app.hero().name().equals("Berit"), "Jetzt spielt Berit");
      }
      rig.app.session().report(step(rig), "Text ist unklar");
      String text = Files.readString(rig.data.resolve("stimmt-nicht.txt"));
      Checks.check(NAMES.stream().noneMatch(text::contains) && text.contains("Text ist unklar | G1_2/" + BEIRA) && text.contains("Gebiet G1_2") && text.contains("@G1_2"), who + ": " + text.lines().toList().getLast());
      Checks.check(rig.app.session().reports().size() == 1 && !rig.app.session().hasOldReports(), "Eine Meldung, nichts durchzusehen");
      rig.app.guideWindow().show(GuideWindow.Tab.LOOKUP, "meldungen");
      rig.has(false, "können Namen von Figuren enthalten");
    }
    // Was eine ältere Version schrieb, bleibt stehen, und Vadem sagt dazu, dass man es durchsehen soll.
    var rig = rig();
    String old = "2026/12/27 10:00:00 | Text ist unklar | G1_2/" + BEIRA + " | zuletzt: : Gast" + COLD;
    Files.write(rig.data.resolve("stimmt-nicht.txt"), List.of(old));
    rig.app.session().report(step(rig), "Weg stimmt nicht");
    var lines = Files.readAllLines(rig.data.resolve("stimmt-nicht.txt"));
    Checks.check(lines.size() == 3 && lines.getFirst().equals(old) && lines.get(1).startsWith("#") && lines.get(1).contains("Sieh sie durch"), "Alte Zeile, Hinweis, neue Zeile");
    Checks.check(rig.app.session().reports().size() == 2, "Zwei Meldungen");
    rig.app.guideWindow().show(GuideWindow.Tab.LOOKUP, "meldungen");
    rig.has(true, "können Namen von Figuren enthalten");
  }
}
