package vadem;

import java.awt.EventQueue;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.zip.DeflaterOutputStream;

/** Was Vadem weiß und was nicht: Unbekanntes darf nie als leer, passend oder geschafft dastehen. */
public class KnownTest {
  private static final String WAND = "Item Class: Wands\nRarity: Normal\nWithered Wand\n--------\nItem Level: 5\n--------\nGrants Skill: Level 1 Chaos Bolt\n";
  private static final String FOCUS = "Item Class: Foci\nRarity: Magic\nTwig Focus\n--------\nEnergy Shield: 10\n--------\nItem Level: 5\n--------\n+10% to Cold Resistance\n";
  private static final String[] COLD = GearCheck.ELEMENTS[1];
  private static final List<String> FAILED = new ArrayList<>();

  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    Files.createDirectories(Shots.OUT);
    var folder = Files.createTempDirectory("known");
    EventQueue.invokeAndWait(() -> {
      part("Halber Import", () -> halfImport(folder));
      part("Zweite Hand", () -> hands(folder));
      part("Ziele auf der Karte", () -> targets(folder));
      part("Bereit für den Boss", () -> ready(folder));
      part("Kleines Fenster", () -> small(folder));
      part("Mehr dazu", () -> more(folder));
      part("Level vom Einlesen", () -> level(folder));
      part("Noch ohne Namen", () -> nameless(folder));
      part("Spätere Schritte", () -> later(folder));
      part("Keine Taste", () -> noKey(folder));
      part("Log erst später da", () -> lateLog(folder));
      part("Ruhe unterwegs", () -> quiet(folder));
    });
    System.out.println(FAILED.isEmpty() ? "Alles stimmt" : "FEHLER in: " + String.join(", ", FAILED));
    System.exit(FAILED.isEmpty() ? 0 : 1);
  }

  private interface Part {
    void run() throws Exception;
  }

  /** Läuft auch nach einem Fehler weiter, damit ein Lauf alles zeigt, was nicht stimmt. */
  private static void part(String name, Part part) {
    System.out.println("-- " + name);
    try {
      part.run();
    } catch (Exception | AssertionError e) {
      String text = String.valueOf(e.getMessage());
      System.out.println("FEHLER " + text.substring(0, Math.min(400, text.length())));
      FAILED.add(name);
    }
  }

  private static void same(Object wanted, Object found, String what) {
    Checks.check(wanted.equals(found), what + ": " + found);
  }

  private static String code(boolean tree, boolean gear) throws Exception {
    String xml = Files.readString(Path.of("test/charakter.xml"));
    if (!tree) xml = xml.replaceAll("nodes=\"[^\"]*\"", "nodes=\"\"");
    if (!gear) xml = xml.replaceAll("(?s)<Items\\b.*</Items>", "<Items/>").replaceAll("(?s)<Skills\\b.*</Skills>", "<Skills/>");
    var out = new ByteArrayOutputStream();
    try (var zip = new DeflaterOutputStream(out)) {
      zip.write(xml.getBytes(StandardCharsets.UTF_8));
    }
    return Base64.getUrlEncoder().encodeToString(out.toByteArray());
  }

  private static Rig rig(Path folder, String name) throws Exception {
    var rig = new Rig(folder.resolve(name), folder.resolve(name + ".txt"), true);
    rig.app.allowUpdates(false);
    return rig;
  }

  private static void name(Rig rig, int level) throws Exception {
    rig.line(": Talvi (Ranger) is now level " + level);
  }

  private static void halfImport(Path folder) throws Exception {
    var rig = rig(folder, "halb");
    var app = rig.app;
    rig.zone("G1_4", 5, 1);
    name(rig, 14);
    app.guideWindow().showCharacter(Copied.of(code(true, true)));
    rig.click("Für Talvi übernehmen");
    var boots = app.own().worn(GearCheck.Place.BOOTS).text();
    var skills = app.own().skills();
    int points = app.progress().passives().size();
    Checks.check(!skills.isEmpty() && points > 10, "Erst ist alles da: " + skills.size() + " Skills, " + points + " Punkte");
    app.guideWindow().showCharacter(Copied.of(code(true, false)));
    rig.has(true, "Items and Skills");
    rig.has(true, "bleiben");
    rig.click("Für Talvi übernehmen");
    Checks.check(app.own().worn(GearCheck.Place.BOOTS) != null && app.own().worn(GearCheck.Place.BOOTS).text().equals(boots), "Nur der Baum im Code: Die Stiefel sind noch da");
    same(skills, app.own().skills(), "und die Skills auch");
    app.guideWindow().showCharacter(Copied.of(code(false, true)));
    rig.has(true, "Passive Tree and Jewels");
    rig.click("Für Talvi übernehmen");
    same(points, app.progress().passives().size(), "Nur die Teile im Code: Der Baum bleibt");
    var fresh = rig(folder, "nurbaum");
    fresh.zone("G1_4", 5, 1);
    name(fresh, 14);
    fresh.app.guideWindow().showCharacter(Copied.of(code(true, false)));
    fresh.click("Für Talvi übernehmen");
    same(GearCheck.Place.USUAL.size(), fresh.app.advice().missing().size(), "Ohne Teile im Code bleibt jeder Platz unbekannt");
    same(0, fresh.app.advice().barePlaces().size(), "und keiner gilt als leer");
  }

  private static void hands(Path folder) throws Exception {
    var rig = rig(folder, "hand");
    var app = rig.app;
    rig.zone("G1_4", 5, 1);
    name(rig, 14);
    app.own().wear(GearCheck.Place.WEAPON, new Item(WAND));
    app.own().wear(GearCheck.Place.OFFHAND, new Item(FOCUS));
    app.own().wear(GearCheck.Place.RING, new Item(GearTest.RING));
    same(31, app.advice().resistance(COLD), "Ring und Focus zählen");
    app.own().wear(GearCheck.Place.WEAPON, new Item(GearTest.CROSSBOW));
    same(21, app.advice().resistance(COLD), "Mit einer Crossbow zählt nur noch der Ring");
    rig.app.guideWindow().show(GuideWindow.Tab.HERO, "teile");
    rig.has(false, "Zweithand");
    app.own().wear(GearCheck.Place.WEAPON, new Item(WAND));
    Checks.check(app.own().worn(GearCheck.Place.OFFHAND) == null && app.advice().missing().contains(GearCheck.Place.OFFHAND), "Danach ist die zweite Hand unbekannt, nicht wieder der alte Focus");
    app.own().wear(GearCheck.Place.WEAPON, new Item(GearTest.CROSSBOW));
    app.own().wear(GearCheck.Place.OFFHAND, new Item(FOCUS));
    Checks.check(app.own().worn(GearCheck.Place.OFFHAND) != null && app.own().worn(GearCheck.Place.WEAPON) == null, "Wer einen Focus zeigt, hält keine Crossbow mehr");
    var check = app.gearCheck();
    var maul = new Item("Item Class: Two Hand Maces\nRarity: Normal\nFelled Greatclub\n--------\nPhysical Damage: 10-20\nAttacks per Second: 1.10\n--------\nItem Level: 5\n");
    var bow = new Item("Item Class: Bows\nRarity: Normal\nCrude Bow\n--------\nPhysical Damage: 6-9\nAttacks per Second: 1.20\n--------\nItem Level: 5\n");
    var quiver = new Item("Item Class: Quivers\nRarity: Normal\nBroadhead Quiver\n--------\nItem Level: 5\n");
    var focus = new Item(FOCUS);
    Checks.check(check.bases().of(maul) != null && check.bases().of(bow) != null && check.bases().of(quiver) != null, "Die Teile sind bekannt");
    Checks.check(!check.fits(maul, focus, List.of()) && check.fits(maul, focus, List.of("passive_keystone_giants_blood")), "Große Keule: zweite Hand nur mit Giant's Blood frei");
    Checks.check(!check.fits(new Item(GearTest.CROSSBOW), focus, List.of("passive_keystone_giants_blood")), "Eine Crossbow braucht immer beide");
    Checks.check(check.fits(bow, quiver, List.of()) && !check.fits(bow, focus, List.of()) && !check.fits(new Item(WAND), quiver, List.of()), "Quiver nur zum Bogen");
    var base = "Item Class: %s\nRarity: Normal\n%s\n--------\nItem Level: 40\n";
    var staff = new Item(base.formatted("Staves", "Ashen Staff"));
    var talisman = new Item(base.formatted("Talismans", "Changeling Talisman"));
    var sceptre = new Item(base.formatted("Sceptres", "Rattling Sceptre"));
    Checks.check(!check.fits(staff, focus, List.of()) && check.fits(staff, focus, List.of("AscendancySorceress3Notable5_")) && !check.fits(maul, focus, List.of("AscendancySorceress3Notable5_")), "Focus neben einem Staff nur mit Instruments of Power");
    Checks.check(!check.fits(talisman, sceptre, List.of()) && check.fits(talisman, sceptre, List.of("passive_keystone_lord_of_the_wilds")) && !check.fits(talisman, focus, List.of("passive_keystone_lord_of_the_wilds")), "Sceptre neben einem Talisman nur mit Lord of the Wilds");
    Checks.check(!check.fits(bow, new Item(WAND), List.of()) && check.fits(bow, new Item(WAND), List.of("passive_keystone_arcane_archery")), "Wand neben einem Bow nur mit Arcane Archery");
    Checks.check(check.fits(null, focus, List.of()), "Ohne bekannte Waffe gilt, was der Spieler gezeigt hat");
    // So lag es in älteren Ständen: beides gemerkt.
    app.settings().set("teil.Talvi.weapon", GearTest.CROSSBOW.replace("\n", " ¶ "));
    same(21, app.advice().resistance(COLD), "Auch ein alter Stand zählt nur, was zusammen geht");
  }

  private static void targets(Path folder) throws Exception {
    var rig = rig(folder, "karte");
    var app = rig.app;
    for (var section : app.guide().sections()) for (var sketch : app.maps().of(section.id())) for (var step : section.steps()) {
      if (!step.get("karte").isEmpty() && !step.get("karte").equals("-")) Checks.check0(!app.route().targets(step, sketch).isEmpty(), "Kein Ziel auf der Karte: " + step.title());
    }
    rig.zone("G1_13_2", 13, 1);
    var sketch = app.maps().of("G1_13_2").getFirst();
    same("The Executioner", goal(app, sketch), "Erst der Henker");
    rig.click("Erledigt");
    same("Hebel ziehen und Leitis befreien", app.route().next().title(), "Dann Leitis");
    same("The Executioner", goal(app, sketch), "Sie steht beim Henker, nicht am Ausgang");
    rig.click("Erledigt");
    same("The Manor Ramparts", goal(app, sketch), "Erst danach der Ausgang");
    rig.zone("G2_1", 16, 2);
    for (var one : app.maps().of("G2_1")) {
      var last = app.guide().sections().stream().filter(s -> s.id().equals("G2_1")).flatMap(s -> s.steps().stream()).filter(s -> s.title().contains("Zarka")).findFirst().orElseThrow();
      Checks.check(app.route().targets(last, one).stream().allMatch(p -> p.name().equals("The Ardura Caravan")) && !app.route().targets(last, one).isEmpty(), "Zarka steht bei der Karawane");
    }
  }

  private static String goal(App app, Maps.Sketch sketch) {
    return String.join(", ", app.route().targets(app.guideWindow().focus(), sketch).stream().map(Maps.Place::name).sorted().toList());
  }

  private static void ready(Path folder) throws Exception {
    var rig = rig(folder, "bereit");
    var app = rig.app;
    rig.zone("G1_15", 15, 1);
    name(rig, 15);
    for (var step : app.route().here(true)) if (step.get("check").isEmpty()) app.remember("haken " + step.key());
    app.refresh();
    same("Kälte", app.route().next().get("check"), "Vor dem Endboss");
    rig.has(false, "reicht für diesen Kampf");
    rig.has(true, "% Resistenz gegen Kälte sollten es sein. Deine zeigt Taste C.");
    Shots.save(Shots.shot(app, false), "wissen-endboss");
    app.guideWindow().showCharacter(Copied.of(code(true, true)));
    rig.click("Für Talvi übernehmen");
    rig.click("Jetzt");
    rig.has(false, "kennt Vadem noch nicht");
    rig.has(false, "reicht für diesen Kampf");
    for (var step : app.route().missedBonuses()) app.remember("haken " + step.key());
    app.own().wear(GearCheck.Place.WEAPON, new Item(GearTest.CROSSBOW));
    app.own().wear(GearCheck.Place.RING2, new Item(GearTest.RING));
    app.own().wear(GearCheck.Place.MANA_FLASK, new Item(GearTest.FLASK.replace("Medium", "Greater")));
    app.own().wear(GearCheck.Place.LIFE_FLASK, new Item(GearTest.FLASK.replace("Medium", "Greater").replace("Mana", "Life")));
    app.own().wear(GearCheck.Place.AMULET, new Item("Item Class: Amulets\nRarity: Rare\nGrim Locket\nAmber Amulet\n--------\nItem Level: 15\n--------\n+30 to maximum Life\n+20% to Cold Resistance\n+20% to Fire Resistance\n"));
    rig.click("Jetzt");
    Checks.check(app.advice().tips().stream().anyMatch(t -> t.topic() == Advice.Topic.UPGRADE), "Die Verbesserung der guten Waffe bleibt optional");
    same(List.of(), app.advice().beforeBoss().stream().map(Advice.Tip::title).toList(), "Nichts mehr offen");
    rig.has(true, "Deine Ausrüstung reicht für diesen Kampf, soweit Vadem sie kennt.");
    app.own().wear(GearCheck.Place.WEAPON, new Item(GearTest.CROSSBOW.replaceAll("[A-Za-z]+ Crossbow", "Unheard Contraption")));
    app.refresh();
    Checks.check(app.advice().missing().contains(GearCheck.Place.WEAPON), "Den Grundtyp dieser Waffe kennt Vadem nicht");
    rig.has(false, "reicht für diesen Kampf");
    same(List.of("Waffe"), app.advice().unknownForFight(), "Vor dem Kampf zählt sie als unbekannt");
    bought(folder);
  }

  /** Von einem Einkauf spricht Vadem nur, wenn es davon weiß. */
  private static void bought(Path folder) throws Exception {
    var rig = rig(folder, "einkauf");
    rig.zone("G3_3", 34, 5);
    rig.line(": Talvi (Ranger) is now level 36");
    var fresh = rig.app.advice().shopping().stream().map(Advice.Tip::why).toList();
    Checks.check(rig.app.advice().tips().stream().noneMatch(t -> t.topic() == Advice.Topic.GEAR), "Neue Grundtypen ohne Vergleich sind keine festgestellten Schwachstellen");
    Checks.check(fresh.stream().noneMatch(w -> w.contains("Seit deinem letzten")) && fresh.stream().anyMatch(w -> w.contains("für dein Level")), "Ohne einen Besuch beim Händler: " + fresh);
    rig.zone("G3_town", 34, 1);
    rig.zone("G3_3", 34, 6);
    rig.line(": Talvi (Ranger) is now level 40");
    Checks.check(rig.app.advice().shopping().stream().anyMatch(t -> t.why().startsWith("Seit deinem letzten Besuch in der Stadt")), "Nach einem Besuch in der Stadt");
    rig.app.remember("eingekauft");
    rig.line(": Talvi (Ranger) is now level 50");
    Checks.check(rig.app.advice().shopping().stream().anyMatch(t -> t.why().startsWith("Seit deinem letzten Einkauf")), "Nach einem Einkauf");
  }

  private static void small(Path folder) throws Exception {
    var rig = rig(folder, "klein");
    var app = rig.app;
    rig.zone("G1_13_1", 12, 1);
    rig.click("Una's Lute holen");
    var sketch = app.maps().of("G1_13_1").getFirst();
    same("Una's Lute", goal(app, sketch), "Die Karte zeigt die aufgeklappte Aufgabe");
    rig.click("klein");
    same("Una's Lute holen", rig.brief(), "Das kleine Fenster nennt dieselbe");
    rig.click("gross");
    rig.click("Una's Lute holen");
    rig.click("klein");
    same(app.route().next().title(), rig.brief(), "Zugeklappt gilt wieder die Hauptquest");
  }

  private static void more(Path folder) throws Exception {
    var rig = rig(folder, "mehr");
    rig.zone("G1_13_1", 12, 1);
    rig.click("Una's Lute holen");
    rig.clickBelow("Una's Lute holen", "Mehr dazu");
    same(1L, rig.texts().stream().filter("Weniger"::equals).count(), "Nur eine Aufgabe ist aufgeklappt");
    rig.has(false, "Sackgasse ");
  }

  private static void level(Path folder) throws Exception {
    var rig = rig(folder, "level");
    var app = rig.app;
    rig.zone("G1_13_1", 12, 1);
    app.guideWindow().showCharacter(Copied.of(code(true, true)));
    rig.click("Für deinen Charakter übernehmen");
    same(0, app.hero().level(), "Das Log kennt kein Level");
    rig.has(true, "Level 14 beim Einlesen");
    app.allowItems(true);
    app.showItem(Copied.of(GearTest.CROSSBOW));
    rig.has(false, "Erst ab Level");
    name(rig, 16);
    rig.has(false, "beim Einlesen");
    rig.has(true, "Talvi, Level 16");
  }

  /** Vor dem ersten Levelaufstieg kennt Vadem keinen Namen, aber schon das Level 1. */
  private static void nameless(Path folder) throws Exception {
    var rig = rig(folder, "namenlos");
    rig.zone("G1_1", 1, 1);
    rig.app.guideWindow().showCharacter(Copied.of(code(true, true)));
    rig.has(true, "Der Code ist von Level 14, dein Charakter ist Level 1.");
  }

  private static void later(Path folder) throws Exception {
    var rig = rig(folder, "spaeter");
    rig.zone("G1_1", 1, 1);
    rig.zone("G1_town", 1, 1);
    rig.click("Nachschlagen");
    rig.click("Alle Gebiete");
    rig.click("Akt 1");
    String line = rig.texts().stream().filter(t -> t.startsWith("Clearfell Encampment") && t.contains("Schritt")).findFirst().orElse("");
    Checks.check(line.contains("später"), "Spätere Schritte zählen nicht als offen: " + line);
    Shots.save(Shots.shot(rig.app, false), "wissen-akt");
    rig.click("Clearfell Encampment");
    rig.has(true, "Kommt später");
    Shots.save(Shots.shot(rig.app, false), "wissen-gebiet");
  }

  private static void noKey(Path folder) throws Exception {
    var rig = rig(folder, "taste");
    var app = rig.app;
    app.allowItems(true);
    while (app.keys().number("gegenstand") != 0) app.keys().change("gegenstand", -1);
    app.guideWindow().show(GuideWindow.Tab.HERO, "teile");
    rig.has(false, "F0");
    app.allowItems(false);
    rig.has(false, "F0");
    app.showItem(Copied.of(""));
    rig.has(false, "F0");
  }

  /** Der gemerkte Ort ist beim Start leer, zum Beispiel weil die Platte mit dem Spiel noch fehlt. */
  private static void lateLog(Path folder) throws Exception {
    var log = folder.resolve("spiel/logs/Client.txt");
    var storage = new Storage(folder.resolve("spaet"));
    storage.set("logdatei", log);
    var app = new App(Path.of("programm").toAbsolutePath(), storage, null);
    app.agree();
    app.allowUpdates(false);
    Checks.check(app.session().logFile() == null && app.guideWindow().board().texts().toString().contains("findet Path of Exile 2 nicht"), "Beim Start ist kein Log da");
    Files.createDirectories(log.getParent());
    Rig.sample(log, LocalDateTime.now().minusMinutes(5));
    for (int i = 0; i < 200; i++) app.tick();
    Checks.check(log.equals(app.session().logFile()), "Später findet Vadem es von selbst");
    Checks.check(app.guideWindow().board().texts().toString().contains("Ogham Farmlands"), "und liest es");
  }

  private static void quiet(Path folder) throws Exception {
    var log = folder.resolve("ruhe.txt");
    Rig.sample(log, LocalDateTime.now().minusMinutes(5));
    var rig = new Rig(folder.resolve("ruhe"), log, true);
    rig.app.allowUpdates(false);
    rig.has(false, "Una den Ring");
    rig.click("Noch nicht abgehakt");
    rig.has(true, "Una den Ring");
    rig.zone("G1_town", 15, 1);
    rig.has(true, "Una den Ring");
    boss(folder);
  }

  /** In der Stadt reicht der Weg zum Boss. Was er macht, steht da, sobald man bei ihm ist. */
  private static void boss(Path folder) throws Exception {
    var rig = rig(folder, "boss");
    rig.zone("G1_15", 15, 1);
    name(rig, 15);
    for (var step : rig.app.route().here(true)) if (step.get("check").isEmpty()) rig.app.remember("haken " + step.key());
    rig.app.refresh();
    rig.has(true, "Boss Bei halbem Leben");
    rig.zone("G1_town", 1, 1);
    rig.has(true, "Count Geonor töten");
    rig.has(false, "Boss Bei halbem Leben");
    rig.click("Mehr dazu");
    rig.has(true, "Boss Bei halbem Leben");
    rig.zone("G1_15", 15, 1);
    rig.has(true, "Boss Bei halbem Leben");
  }
}
