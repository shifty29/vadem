package vadem;

import java.awt.EventQueue;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Jeder Charakter mit eigenem Build, Sätze unbekannter Bosse vor einem Tod und Kleinigkeiten an Gegenständen. */
public class BuildTest {
  private static final String FILE = """
      {"name": "%s", "ascendancy": "%s", "description": "%s", "link": "%s",
       "passives": [{"id": "%s"}],
       "skills": [{"id": "Metadata/Items/Gems/SkillGemRapidShot", "additional_text": "Gedrückt halten"}]}""";

  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    EventQueue.invokeAndWait(() -> {
      try {
        twoCharacters();
        sameFileName();
        newVersion();
        shared();
        broken();
        links();
        words();
        nameless();
        items();
        levels();
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });
    System.out.println("Alles stimmt");
    System.exit(0);
  }

  private static Path build(Path folder, String name, String type, String node) throws Exception {
    return Files.writeString(Files.createDirectories(folder).resolve(name + ".build"), FILE.formatted(name, type, "Erst Schaden, dann Leben.", "https://mobalytics.gg/poe-2/builds/probe", node));
  }

  private static void is(Rig rig, String wanted, String what) {
    String found = rig.app.build() == null ? "keiner" : rig.app.build().name();
    Checks.check(found.equals(wanted), what + ": " + found);
  }

  private static void twoCharacters() throws Exception {
    var from = Files.createTempDirectory("quelle");
    var data = Files.createTempDirectory("stand");
    var log = Files.createTempDirectory("log").resolve("Client.txt");
    var rig = new Rig(data, log, true);
    rig.app.allowUpdates(false);
    rig.zone("G1_1", 1, 11);
    rig.line(": Talvi (Ranger) is now level 2");
    rig.app.builds().keep(build(from, "Bogen", "Ranger1", "dexterity97"));
    rig.app.refresh();
    is(rig, "Bogen", "Der erste Build gilt für Talvi");
    rig.app.builds().keep(build(from, "Zweihand", "Duelist1", "strength97"));
    rig.app.builds().keep(build(from, "Schwert", "Duelist1", "strength97"));
    rig.app.refresh();
    is(rig, "Bogen", "Ein Build für eine andere Klasse ändert bei Talvi nichts");
    rig.has(true, "ist gespeichert, aber für Duelist");
    rig.line("Async connecting to fra.login.pathofexile2.com:21267");
    rig.zone("G1_1", 1, 22);
    rig.line(": Borin (Duelist) is now level 2");
    is(rig, "Schwert", "Ein neuer Duelist bekommt den zuletzt geladenen von selbst");
    rig.app.builds().keep(build(from, "Axt", "Duelist2", "strength97"));
    is(rig, "Axt", "Borin wechselt");
    rig.app.guideWindow().show(GuideWindow.Tab.HERO, "build");
    rig.has(true, "Für Ranger");
    rig.has(true, "Seite zum Build öffnen (mobalytics.gg)");
    rig.click("Beschreibung");
    rig.has(true, "Erst Schaden, dann Leben.");
    rig.app.guideWindow().show(GuideWindow.Tab.HERO, "skills");
    rig.has(true, "Gedrückt halten\n");
    rig.line("Async connecting to fra.login.pathofexile2.com:21267");
    rig.zone("G1_1", 1, 11);
    is(rig, "Bogen", "Zurück bei Talvi");
    rig.click("Charakter");
    rig.has(false, "ist für");
    rig.app.guideWindow().show(GuideWindow.Tab.HERO, "build");
    rig.click("Axt");
    is(rig, "Axt", "Von Hand geht auch ein fremder Build");
    rig.has(true, "Der Build „Axt“ ist für Duelist, Talvi ist Ranger.");
    rig.click("Bogen");
    var again = new Rig(copy(data), log, true);
    is(again, "Bogen", "Nach dem Neustart noch da");
    again.line("Async connecting to fra.login.pathofexile2.com:21267");
    again.zone("G1_1", 1, 22);
    is(again, "Axt", "Auch bei Borin");
    again.line(": Borin (Knight) is now level 3");
    is(again, "Axt", "Mit Aufstiegsklasse bleibt es dabei");

    var old = Files.createTempDirectory("alt");
    build(old.resolve("Builds"), "Alt", "Ranger1", "dexterity97");
    build(old.resolve("Builds"), "Neuer", "Ranger2", "dexterity97");
    Files.writeString(old.resolve("einstellungen.txt"), "build=Alt.build\neinverstanden=ja\nupdates=0\n");
    var before = new Rig(old, Files.createTempDirectory("log").resolve("Client.txt"), true);
    is(before, "Alt", "Die Wahl aus einer älteren Version gilt weiter");
    before.app.allowUpdates(false);
    before.zone("G1_1", 1, 11);
    before.line(": Talvi (Ranger) is now level 2");
    is(before, "Alt", "Auch sobald der Charakter einen Namen hat");
    before.line("Async connecting to fra.login.pathofexile2.com:21267");
    before.zone("G1_1", 1, 22);
    before.line(": Xeno (Ranger) is now level 2");
    before.app.builds().keep(build(from, "Zweiter", "Ranger1", "dexterity97"));
    is(before, "Zweiter", "Ein zweiter Ranger lädt seinen eigenen");
    before.line("Async connecting to fra.login.pathofexile2.com:21267");
    before.zone("G1_1", 1, 11);
    is(before, "Alt", "Der erste behält seinen");
  }

  /** Zwei verschiedene Pläne in Dateien, die gleich heißen, einmal für verschiedene Klassen und einmal für dieselbe. */
  private static void sameFileName() throws Exception {
    for (String second : List.of("Monk1", "Ranger2")) {
      var data = Files.createTempDirectory("stand");
      var log = Files.createTempDirectory("log").resolve("Client.txt");
      var alpha = guide("Alpha", "Ranger1");
      var beta = guide("BetaPlan", second);
      String before = Files.readString(alpha) + Files.readString(beta);
      var rig = new Rig(data, log, true);
      rig.app.allowUpdates(false);
      rig.zone("G1_1", 1, 11);
      rig.line(": Alba (Ranger) is now level 5");
      rig.app.builds().add(alpha);
      rig.line("Async connecting to fra.login.pathofexile2.com:21267");
      rig.zone("G1_1", 1, 22);
      rig.line(": Beta (" + second.replaceAll("\\d", "") + ") is now level 5");
      rig.app.builds().add(beta);
      is(rig, "BetaPlan", "Beta spielt nach dem eigenen Plan");
      for (var one : List.of(rig, new Rig(copy(data), log, true))) {
        plays(one, "Alba");
        is(one, "Alpha", "Alba behält ihren, " + second);
        one.has(false, "ist für");
        plays(one, "Beta");
        is(one, "BetaPlan", "Beta auch");
      }
      Checks.check(before.equals(Files.readString(alpha) + Files.readString(beta)), "Die Dateien des Spielers bleiben, wie sie sind");
      rig.app.builds().add(beta);
      Checks.check(rig.app.builds().all().size() == 2 && rig.app.builds().older() == null, "Dieselbe Datei noch einmal zu laden legt nichts doppelt an");
    }
  }

  /** Derselbe Plan in einer neueren Fassung: Ersetzt wird erst, wenn der Spieler es sagt, und nie der Plan eines anderen. */
  private static void newVersion() throws Exception {
    for (String answer : List.of("Ja, alten ersetzen", "Nein, beide behalten")) {
      var data = Files.createTempDirectory("stand");
      var log = Files.createTempDirectory("log").resolve("Client.txt");
      var rig = new Rig(data, log, true);
      rig.app.allowUpdates(false);
      rig.zone("G1_1", 1, 11);
      rig.line(": Alba (Ranger) is now level 5");
      rig.app.builds().add(guide("Alpha", "Ranger1"));
      rig.app.guideWindow().show(GuideWindow.Tab.HERO, "build");
      rig.has(false, "Ist der neue nur eine neuere Fassung davon?");
      rig.app.builds().add(build(Files.createTempDirectory("plan"), "Guide", "Ranger1", "dexterity98", "Alpha"));
      rig.has(true, "Ist der neue nur eine neuere Fassung davon?");
      Checks.check(rig.app.builds().all().size() == 2, "Bis zur Antwort liegen beide da");
      rig.click(answer);
      rig.has(false, "Ist der neue nur eine neuere Fassung davon?");
      boolean replaced = answer.startsWith("Ja");
      for (var one : List.of(rig, new Rig(copy(data), log, true))) {
        Checks.check(one.app.builds().all().size() == (replaced ? 1 : 2) && one.app.build().planned(5).contains("dexterity98"), answer + ": Alba spielt nach der neuen Fassung");
      }
      if (!replaced) rig.has(true, "Guide.build");
      // Ein Zweiter spielt nach derselben Datei. Lädt Alba wieder eine neue Fassung, behält er seine.
      rig.line("Async connecting to fra.login.pathofexile2.com:21267");
      rig.zone("G1_1", 1, 22);
      rig.line(": Beta (Ranger) is now level 5");
      rig.app.builds().use(rig.app.builds().all().stream().filter(b -> b.planned(5).contains("dexterity98")).findFirst().orElseThrow());
      plays(rig, "Alba");
      rig.app.builds().add(build(Files.createTempDirectory("plan"), "Guide", "Ranger1", "dexterity99", "Alpha"));
      rig.app.guideWindow().show(GuideWindow.Tab.HERO, "build");
      rig.click("Ja, alten ersetzen");
      Checks.check(rig.app.build().planned(5).contains("dexterity99"), "Alba hat die dritte Fassung");
      plays(rig, "Beta");
      Checks.check(rig.app.build().planned(5).contains("dexterity98"), "Beta spielt weiter nach der zweiten");
    }
  }

  /** Beta spielt schon nach der neuen Fassung, dann ersetzt Alba damit ihre alte. Beta behält ihre, auch wenn Alba später noch eine lädt. */
  private static void shared() throws Exception {
    var data = Files.createTempDirectory("stand");
    var log = Files.createTempDirectory("log").resolve("Client.txt");
    var rig = new Rig(data, log, true);
    rig.app.allowUpdates(false);
    rig.zone("G1_1", 1, 11);
    rig.line(": Alba (Ranger) is now level 5");
    rig.app.builds().add(guide("Bogen", "Ranger1"));
    rig.line("Async connecting to fra.login.pathofexile2.com:21267");
    rig.zone("G1_1", 1, 22);
    rig.line(": Beta (Ranger) is now level 5");
    var fresh = build(Files.createTempDirectory("plan"), "Guide", "Ranger1", "dexterity98", "Bogen");
    rig.app.builds().add(fresh);
    rig.app.guideWindow().show(GuideWindow.Tab.HERO, "build");
    if (rig.app.builds().older() != null) rig.click("Nein, beide behalten");
    plays(rig, "Alba");
    rig.app.builds().add(fresh);
    rig.app.guideWindow().show(GuideWindow.Tab.HERO, "build");
    rig.click("Ja, alten ersetzen");
    Checks.check(rig.app.builds().all().size() == 1 && rig.app.build().planned(5).contains("dexterity98"), "Alba hat die neue Fassung, die alte ist weg");
    rig.app.builds().add(build(Files.createTempDirectory("plan"), "Guide", "Ranger1", "dexterity99", "Bogen"));
    rig.app.guideWindow().show(GuideWindow.Tab.HERO, "build");
    rig.click("Nein, beide behalten");
    for (var one : List.of(rig, new Rig(copy(data), log, true))) {
      plays(one, "Beta");
      Checks.check(one.app.build().planned(5).contains("dexterity98"), "Beta behält ihren Build nach Albas drittem Import");
      plays(one, "Alba");
      Checks.check(one.app.build().planned(5).contains("dexterity99"), "Alba hat den dritten");
    }
  }

  private static void plays(Rig rig, String name) throws Exception {
    rig.line("Async connecting to fra.login.pathofexile2.com:21267");
    rig.zone("G1_town", 15, 1);
    rig.app.remember("charakter " + name);
    rig.app.refresh();
  }

  private static Path guide(String name, String type) throws Exception {
    return build(Files.createTempDirectory("plan"), "Guide", type, "dexterity97", name);
  }

  private static Path build(Path folder, String file, String type, String node, String name) throws Exception {
    return Files.writeString(folder.resolve(file + ".build"), FILE.formatted(name, type, "", "", node));
  }

  /** Der erste Rig hält den Ordner noch gesperrt, deshalb arbeitet der Neustart mit einer Kopie. */
  private static Path copy(Path data) throws Exception {
    var to = Files.createTempDirectory("kopie");
    try (var files = Files.walk(data)) {
      for (var file : files.filter(Files::isRegularFile).toList()) {
        var target = to.resolve(data.relativize(file));
        Files.createDirectories(target.getParent());
        Files.copy(file, target);
      }
    }
    return to;
  }

  private static void broken() throws Exception {
    var data = Files.createTempDirectory("stand");
    build(data.resolve("Builds"), "Gut", "Ranger1", "dexterity97");
    Files.writeString(data.resolve("Builds").resolve("Kaputt.build"), "{\"name\": ");
    var rig = new Rig(data, Files.createTempDirectory("log").resolve("Client.txt"), true);
    is(rig, "Gut", "Eine kaputte Datei stört die anderen nicht");
    Checks.check(rig.app.builds().problem().startsWith("Kaputt.build"), "Und wird genannt: " + rig.app.builds().problem());
  }

  private static void links() throws Exception {
    var folder = Files.createTempDirectory("links");
    for (String bad : List.of("http://mobalytics.gg/x", "file:///C:/Windows/notepad.exe", "javascript:alert(1)", "https://", "kein link", "https://gg@boese.example/x", "https://boese.example/%zz"))
      Checks.check(Build.load(Files.writeString(folder.resolve("a.build"), FILE.formatted("a", "", "", bad, "x"))).link().isEmpty(), "Kein Link: " + bad);
    Checks.check(Build.load(build(folder, "b", "Witch3b", "x")).type().equals("Witch"), "Klasse aus der Kennung");
  }

  private static void words() throws Exception {
    var data = Files.createTempDirectory("stand");
    var log = Files.createTempDirectory("log").resolve("Client.txt");
    var rig = new Rig(data, log, true);
    rig.app.allowUpdates(false);
    rig.zone("G1_1", 1, 11);
    rig.line(": Talvi (Ranger) is now level 13");
    rig.zone("G1_13_2", 13, 5);
    rig.line("The Executioner: Ashes and dust!");
    rig.has(false, "Kurz vor deinem Tod");
    rig.line(": Talvi has been slain.");
    show(rig);
    rig.has(true, "Kurz vor deinem Tod war „Ashes and dust!“ zu hören.");
    rig.line("Viperfan: Ashes and dust! lol");
    rig.line(": Talvi has been slain.");
    show(rig);
    rig.has(false, "Schon 2-mal");
    rig.line("The Executioner: Ashes and dust!");
    rig.line(": Talvi has been slain.");
    show(rig);
    rig.has(true, "Schon 2-mal war kurz vor deinem Tod „Ashes and dust!“ zu hören.");
    rig.line("The Executioner: <i>{Ashen} oath!");
    rig.line(": Brakk has been slain.");
    show(rig);
    rig.has(false, "Ashen oath");
    rig.line(": Talvi has been slain.");
    show(rig);
    rig.has(true, "Kurz vor deinem Tod war „Ashen oath!“ zu hören.");
    var saved = Files.readString(data.resolve("verlauf.txt"));
    Checks.check(saved.contains("The Executioner: Ashes and dust!") && !saved.contains("Viperfan"), "Gemerkt werden nur Sätze von Bossen, kein Chat");
    var again = new Rig(copy(data), Files.createTempDirectory("log").resolve("leer.txt"), true);
    show(again);
    again.has(true, "Kurz vor deinem Tod war „Ashen oath!“ zu hören.");
  }

  private static void show(Rig rig) {
    var step = rig.app.guide().pages("G1_13_2").stream().filter(s -> s.isAbout("The Executioner")).findFirst().orElseThrow();
    rig.app.guideWindow().show(GuideWindow.Tab.NOW, "");
    if (!rig.app.guideWindow().focus().equals(step)) rig.click(step.title());
  }

  /** Der erste Levelaufstieg passiert, während Vadem aus ist. */
  private static void nameless() throws Exception {
    var data = Files.createTempDirectory("stand");
    var log = Files.createTempDirectory("log").resolve("Client.txt");
    var rig = new Rig(data, log, true);
    rig.zone("G1_1", 1, 11);
    rig.app.own().wear(GearCheck.Place.RING, new Item("Item Class: Rings\nRarity: Normal\nIron Ring\n--------\nItem Level: 1"));
    Files.writeString(log, Files.readAllLines(log).getLast().substring(0, 19) + " 1 abc [INFO Client 1] : Talvi (Ranger) is now level 2\r\n", java.nio.file.StandardOpenOption.APPEND);
    var again = new Rig(copy(data), log, true);
    Checks.check(again.app.hero().name().equals("Talvi") && again.app.own().worn(GearCheck.Place.RING) != null, "Gezeigte Teile gehören jetzt Talvi");
  }

  private static void items() {
    var item = new Item("Item Class: Boots\nRarity: Rare\nDoom Track\nStraw Sandals\n--------\n30% increased Movement Speed (fractured)\n+2% to Maximum Fire Resistance\n+20% to Fire and Cold Resistances (desecrated)");
    Checks.check(item.speed() == 30, "Lauftempo mit Vermerk dahinter: " + item.speed());
    Checks.check(item.resistance("Fire") == 20 && item.resistance("Cold") == 20, "Die Obergrenze zählt nicht als Resistenz: " + item.resistance("Fire"));
  }

  private static void levels() throws Exception {
    var guide = Guide.load(Path.of("programm/anleitung"));
    var keth = guide.sections().stream().filter(s -> s.id().equals("G2_4_1")).findFirst().orElseThrow();
    Checks.check(keth.levelText().equals("ab Level 21"), "Keth: " + keth.levelText());
    Checks.check(guide.speaker("Geonor, the Putrid Wolf: Desolation.").equals("Geonor") && guide.speaker("Beira of the Rotten Pack: Be still!").equals("Beira")
        && guide.speaker("Finn: Trust me.").isEmpty() && guide.speaker("Beirafan: hi").isEmpty() && guide.speaker("Sekhema Asala: Hold them back!").isEmpty() && guide.speaker("Doryani, Royal Thaumaturge: Die!").equals("Doryani"), "Bosse werden an ihrem kurzen Namen erkannt, andere nicht");
  }
}
