package vadem;

import java.awt.EventQueue;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Builds in mehreren Stufen, als ZIP oder als einzelne Dateien. Alle Namen und Inhalte sind erfunden, nur die Art der Benennung ist echt. */
public class StagesTest {
  private static final String FILE = """
      {"name": "%s", "ascendancy": "Ranger1", "link": "%s",
       "passives": [%s],
       "skills": [{"id": "Metadata/Items/Gems/%s", "level_interval": [1, 100]}]}""";
  private static final String LINK = "https://mobalytics.gg/poe-2/builds/probe";
  private static final List<String> GEMS = List.of("SkillGemFragmentationRounds", "SkillGemRapidShot", "SkillGemHeraldOfAsh");

  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    Files.createDirectories(Shots.OUT);
    names();
    packs();
    EventQueue.invokeAndWait(() -> {
      try {
        plays();
        files();
        mixed();
        BuildAnalysisTest.run();
        WeaponViewsTest.run();
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });
    System.out.println("Alles stimmt");
    System.exit(0);
  }

  private static void same(Object wanted, Object is, String what) {
    Checks.check(wanted.equals(is), what + ": " + is);
  }

  private static void names() {
    System.out.println("-- Ab wann eine Stufe gilt, steht in ihrem Namen");
    Object[][] all = {{"Level 1-14 (Act 1) - Probe", 1}, {"Level 29-58+ (Act 3+)", 29}, {"Lvl 31 (Ice Switch) - Probe", 31}, {"END GAME SWAP (Level 92+) - Probe", 92}, {"ACT 3 - [1.0] Probe", 29}, {"Acts 1-3", 1},
        {"Interludes - Probe", 55}, {"Early Endgame", 65}, {"31-65 - Probe", 31}, {"23+ Unarmed - Probe", 23}, {"Probe_L15-28", 15}, {"Uber Endgame", 0}, {"0.5 Fastest Probe", 0}, {"Contact 2 Probe", 0}, {"Impact 3", 0}, {"Probe", 0}};
    for (var one : all) same(one[1], Stages.from((String) one[0]), (String) one[0]);
  }

  private static String part(String name, String link, int gem, String... nodes) {
    return FILE.formatted(name, link, String.join(", ", Arrays.stream(nodes).map(n -> "{\"id\": \"" + n + "\"}").toList()), GEMS.get(gem));
  }

  private static byte[] zip(Map<String, String> files) throws Exception {
    var out = new ByteArrayOutputStream();
    try (var zip = new ZipOutputStream(out)) {
      for (var file : files.entrySet()) {
        zip.putNextEntry(new ZipEntry(file.getKey()));
        zip.write(file.getValue().getBytes(StandardCharsets.UTF_8));
      }
    }
    return out.toByteArray();
  }

  private static Map<String, String> pack() {
    var files = new LinkedHashMap<String, String>();
    files.put("Endgame.build", part("Endgame - Probe Ranger", LINK, 2, "dexterity97", "dexterity98"));
    files.put("ordner/Level 15-28 (Act 2).build", part("Level 15-28 (Act 2) - Probe Ranger", LINK, 1, "dexterity97"));
    files.put("Level 1-14 (Act 1).build", part("Level 1-14 (Act 1) - Probe Ranger", LINK, 0, "dexterity96"));
    files.put("Lies mich.txt", "Danke fürs Laden");
    files.put("kaputt.build", "{\"name\": ");
    return files;
  }

  private static void packs() throws Exception {
    System.out.println("-- Ein ZIP mit mehreren Stufen");
    var folder = Files.createTempDirectory("stufen");
    var build = Build.load(Files.write(folder.resolve("Probe.zip"), zip(pack())));
    same(List.of("Level 1-14 (Act 1)", "Level 15-28 (Act 2)", "Endgame"), build.stages().all().stream().map(Stages.Stage::name).toList(), "In der Reihenfolge, in der man sie spielt");
    same("Probe Ranger", build.name(), "Der Name ohne die Stufe");
    same(Set.of("dexterity96"), build.planned(14), "Level 14: Punkte der ersten Stufe");
    same(Set.of("dexterity97"), build.planned(15), "Level 15: Punkte der zweiten");
    same(Set.of("dexterity97"), build.planned(100), "Ohne Level im Namen gilt eine Stufe nie von selbst");
    var change = build.changes(14, 15);
    Checks.check(change.size() == 2 && change.stream().anyMatch(Build.Change::isNew) && change.stream().anyMatch(Build.Change::isGone), "Der Wechsel der Stufe ist ein Wechsel der Skills");
    same(15, build.nextChange(3), "Und er ist angekündigt");
    var chosen = build.stages().merged(build.file(), build.name(), new Stages.Choice(2, 40));
    Checks.check(chosen.planned(39).equals(Set.of("dexterity97")) && chosen.planned(40).size() == 2 && chosen.planned(100).size() == 2, "Selbst gewechselt gilt ab diesem Level");
    var early = build.stages().merged(build.file(), build.name(), new Stages.Choice(1, 10));
    Checks.check(early.planned(9).equals(Set.of("dexterity96")) && early.planned(10).equals(Set.of("dexterity97")) && early.planned(20).equals(Set.of("dexterity97")), "Auch früher als vorgesehen");
    var late = build.stages().merged(build.file(), build.name(), new Stages.Choice(0, 17));
    Checks.check(late.planned(16).equals(Set.of("dexterity97")) && late.planned(17).equals(Set.of("dexterity96")), "Und wieder zurück");
    // Zwei Stufen ab Level 1: Die zweite folgt auf die erste.
    var twice = new LinkedHashMap<String, String>();
    twice.put("a.build", part("Level 1-21 (Act 1-2) - Probe", LINK, 1, "dexterity97"));
    twice.put("b.build", part("Level 1-13 (Start) - Probe", LINK, 0, "dexterity96"));
    same(List.of(1, 14), Build.load(Files.write(folder.resolve("zwei.zip"), zip(twice))).stages().all().stream().map(Stages.Stage::from).toList(), "Beginnen beide mit Level 1, folgt die längere auf die kürzere");
    // Der Name in der Datei sagt nichts, der Name der Datei schon.
    var silent = new LinkedHashMap<String, String>();
    silent.put("Act 2.build", part("Probe", LINK, 1, "dexterity97"));
    silent.put("Act 1.build", part("Probe", LINK, 0, "dexterity96"));
    same(List.of("Act 1", "Act 2"), Build.load(Files.write(folder.resolve("stumm.zip"), zip(silent))).stages().all().stream().map(Stages.Stage::name).toList(), "Sonst zählt der Name der Datei");
    same(null + "", Build.load(Files.write(folder.resolve("eins.zip"), zip(Map.of("x.build", part("Probe", LINK, 0, "dexterity96"))))).stages() + "", "Eine einzige Datei bleibt ein gewöhnlicher Build");
    for (var bad : List.of(zip(Map.of("foto.png", "x")), "PK kein ZIP".getBytes(StandardCharsets.UTF_8), zip(Map.of("groß.build", " ".repeat(5_100_000))))) try {
      Build.load(Files.write(folder.resolve("schlecht.zip"), bad));
      throw new AssertionError("Angenommen");
    } catch (IllegalArgumentException e) {
      System.out.println("ok  Abgelehnt: " + e.getMessage());
    }
    var sets = Build.load(Files.writeString(folder.resolve("saetze.build"), """
        {"name": "Probe", "passives": [{"id": "a", "weapon_set": 1}, {"id": "b", "weapon_set": 2}, {"id": "b"}, {"id": "c", "weapon_set": 1}, {"id": "c", "weapon_set": 2}, {"id": "d", "weapon_set": 0}]}"""));
    same(List.of(1, 0, 0, 0), List.of("a", "b", "c", "d").stream().map(id -> sets.setOf(id, 5)).toList(), "Ein Punkt gilt nur dann für einen Waffensatz, wenn er in keinem anderen steht");
  }

  private static Rig rig() throws Exception {
    var rig = new Rig(Files.createTempDirectory("stand"), Files.createTempDirectory("log").resolve("Client.txt"), true);
    rig.app.allowUpdates(false);
    rig.zone("G1_1", 1, 5);
    rig.rise("Talvi", "Ranger", 2, 12);
    return rig;
  }

  private static void plays() throws Exception {
    System.out.println("-- Vadem wechselt die Stufe mit dem Level");
    var rig = rig();
    var files = pack();
    // Für den Fortschritt zählt Vadem nur Knoten, die es im ausgelieferten Baum gibt.
    files.replaceAll((key, value) -> value.replace("dexterity96", "dexterity79")
        .replace("dexterity97", "dexterity13").replace("dexterity98", "dexterity29"));
    var chosen = Files.write(Files.createTempDirectory("laden").resolve("Guide.zip"), zip(files));
    rig.app.builds().add(chosen);
    Checks.check(rig.app.builds().problem().isEmpty() && rig.app.build() != null && rig.app.builds().stage() == 0, "Das ZIP lässt sich laden: " + rig.app.builds().problem());
    rig.click("Charakter");
    var target = BuildAnalysis.Plan.of(rig.app, rig.app.build());
    same(Set.of("dexterity79"), target.current(), "Jetzt zählt die erste Stufe");
    same(Set.of("dexterity13", "dexterity29"), target.goal(), "Endziel zählt auch die manuelle Stufe, ohne ersetzten Punkt");
    rig.click("Skills Im Build · Fragmentation Rounds");
    rig.has(true, "Das kommt ab Level 15");
    rig.click("Charakter");
    rig.rise("Talvi", "Ranger", 13, 15);
    same(1, rig.app.builds().stage(), "Ab Level 15 gilt die zweite, ohne Klick");
    rig.has(false, "Gem für Rapid Shot prüfen");
    rig.zone("G1_14", 14, 6);
    AdviceTest.expand(rig);
    rig.has(true, "Gem für Rapid Shot prüfen");
    rig.click("Build Probe Ranger");
    rig.has(true, "Level 15-28 (Act 2) Gilt gerade.");
    Shots.save(Shots.shot(rig.app, true), "stufen");
    // Ein Punkt, den erst eine spätere Stufe vorsieht, ist keine Abweichung.
    rig.app.remember("punkte dexterity13 dexterity29");
    Checks.check(rig.app.build().passives().stream().noneMatch(e -> e.id().equals("dexterity29") && e.from() <= 15), "Den zweiten Punkt sieht erst das Endgame vor");
    rig.click("Endgame");
    same(2, rig.app.builds().stage(), "Ein Klick wechselt früher");
    rig.has(true, "Endgame Gilt gerade.");
    rig.click("Level 1-14 (Act 1)");
    same(0, rig.app.builds().stage(), "Und zurück");
    rig.has(true, "Das ZIP entpacken und die Dateien daraus in den Ordner des Spiels legen.");
  }

  private static String of(String type, String name, String link, int gem, String node) {
    return part(name, link, gem, node).replace("Ranger1", type);
  }

  private static Path packed(String... files) throws Exception {
    var all = new LinkedHashMap<String, String>();
    for (int i = 0; i < files.length; i++) all.put("Teil " + (i + 1) + ".build", files[i]);
    return Files.write(Files.createTempDirectory("laden").resolve("Reise.zip"), zip(all));
  }

  /** Was in einem ZIP liegt, muss zusammengehören. Sonst wechselt der Plan mitten im Spiel zu einer anderen Klasse. */
  private static void mixed() throws Exception {
    System.out.println("-- Ein ZIP mit fremden Builds");
    String early = of("Ranger1", "Level 1-14 - Probe", LINK, 0, "dexterity96");
    String late = of("Ranger1", "Level 15-28 - Probe", LINK, 1, "dexterity97");
    var rig = rig();
    rig.app.builds().add(packed(early, late));
    var kept = rig.app.build().file();
    Object[][] wrong = {{"Klasse", "verschiedene Klassen: Ranger, Warrior", of("Warrior1", "Level 15-28 - Probe", LINK, 1, "dexterity97")}, {"Guide", "2 verschiedenen Guides", of("Ranger1", "Level 15-28 - Probe", "https://mobalytics.gg/poe-2/builds/anderer", 1, "dexterity97")},
        {"Guide, eine ohne Klasse", "2 verschiedenen Guides", of("", "Level 15-28 - Probe", "https://maxroll.gg/poe2/anderer", 1, "dexterity97")}};
    for (var one : wrong) {
      rig.app.builds().add(packed(early, (String) one[2]));
      Checks.check(rig.app.builds().problem().contains((String) one[1]) && rig.app.builds().problem().contains("Entpack das ZIP"), "Abgelehnt, " + one[0] + ": " + rig.app.builds().problem());
      Checks.check(rig.app.build().file().equals(kept) && rig.app.build().planned(15).equals(Set.of("dexterity97")) && rig.app.builds().all().size() == 1, "Der bisherige Build gilt weiter");
    }
    rig.click("Charakter");
    rig.has(true, "Entpack das ZIP und wähl nur die Dateien aus");
    rig.app.settings().set("problem", "");
    for (var fine : List.of(of("", "Level 15-28 - Probe", LINK, 1, "dexterity97"), of("Ranger1", "Level 15-28 - Probe", "", 1, "dexterity97"), of("Ranger1", "Level 15-28 - Probe", LINK.replace("https://", "https://www.") + "/?ref=x", 1, "dexterity97"))) {
      var build = Build.load(packed(early, fine));
      Checks.check(build.stages().all().size() == 2 && build.type().equals("Ranger") && build.planned(15).equals(Set.of("dexterity97")), "Fehlt nur eine Angabe oder ist der Link anders geschrieben, gehört es zusammen");
    }
    rig.app.builds().add(packed(early, "{\"name\": ", late));
    Checks.check(rig.app.build().stages().all().size() == 2 && rig.app.builds().problem().isEmpty(), "Eine kaputte Stufe nimmt den anderen nichts");
    rig.has(true, "In Reise.zip lässt sich nicht lesen: Teil 2.");
    var twins = Build.load(packed(early, early.replace("Level 1-14 - Probe", "Level 1-14 - Probe neu").replace("dexterity96", "dexterity95"), late));
    same(List.of("Level 1-14", "Level 1-14 - Probe neu", "Level 15-28"), twins.stages().all().stream().map(Stages.Stage::name).toList(), "Zwei Fassungen desselben Abschnitts lassen sich unterscheiden");
    same(List.of(Set.of("dexterity96"), Set.of("dexterity96"), Set.of("dexterity97")), java.util.stream.Stream.of(1, 14, 15).map(twins::planned).toList(), "Und nur die erste gilt ohne Klick");
    choices(rig());
  }

  /** Eigene Wahl vor und nach der Grenze, bis zur nächsten, auch nach einem Neustart. */
  private static void choices(Rig rig) throws Exception {
    String[] parts = {of("Ranger1", "Level 1-14 - Probe", LINK, 0, "dexterity96"), of("Ranger1", "Level 15-28 - Probe", LINK, 1, "dexterity97"), of("Ranger1", "Level 29-45 - Probe", LINK, 2, "dexterity98")};
    var stages = Build.load(packed(parts)).stages();
    for (var choice : List.of(new Stages.Choice(1, 10), new Stages.Choice(0, 17))) {
      var build = stages.merged(Path.of("x"), "", choice);
      for (int level = 1; level <= 100; level++) {
        int wanted = level >= 29 ? 2 : level >= choice.level() ? choice.stage() : level >= 15 ? 1 : 0;
        Checks.check0(build.planned(level).equals(Set.of("dexterity" + (96 + wanted))) && stages.at(level, choice) == wanted, choice + ", Level " + level);
      }
      System.out.println("ok  Stufe " + (choice.stage() + 1) + " ab Level " + choice.level() + " gewählt: stimmt auf allen 100 Leveln");
    }
    rig.app.builds().add(packed(parts));
    rig.rise("Talvi", "Ranger", 13, 17);
    rig.app.builds().chooseStage(0);
    var again = new Rig(Rig.copy(rig.data), rig.log, true);
    same(0, again.app.builds().stage(), "Die Wahl gilt nach einem Neustart weiter");
    again.rise("Talvi", "Ranger", 18, 28);
    same(0, again.app.builds().stage(), "Bis Level 28");
    again.rise("Talvi", "Ranger", 29, 29);
    same(2, again.app.builds().stage(), "Ab 29 gilt die dritte");
  }

  private static void files() throws Exception {
    System.out.println("-- Einzelne Dateien vom selben Guide");
    var rig = rig();
    var folder = Files.createTempDirectory("laden");
    rig.app.builds().add(Files.writeString(folder.resolve("a.build"), part("Act 2 - Probe", LINK, 1, "dexterity97")));
    same(-1, rig.app.builds().stage(), "Eine allein hat keine Stufen");
    rig.app.builds().add(Files.writeString(folder.resolve("b.build"), part("Act 1 - Probe", LINK, 0, "dexterity96")));
    same(0, rig.app.builds().stage(), "Kommt eine zweite dazu, gehören sie zusammen");
    same(Set.of("dexterity96"), rig.app.build().planned(12), "Auf Level 12 gilt Akt 1");
    rig.app.builds().add(Files.writeString(folder.resolve("c.build"), part("Act 1 - Anderer", "https://mobalytics.gg/poe-2/builds/anderer", 0, "dexterity98")));
    same(-1, rig.app.builds().stage(), "Ein anderer Guide bleibt für sich");
    rig.click("Charakter");
    rig.click("Build Act 1 - Anderer");
    rig.has(true, "Act 1 - Probe");
    rig.has(true, "Act 2 - Probe");
  }
}
