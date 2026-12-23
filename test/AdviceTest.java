package vadem;

import java.awt.EventQueue;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.List;

/** Boss-Check, Hilfe beim Festhängen, Einkaufszettel und Umbau der Skills: erst die Regeln, dann das Fenster. */
public class AdviceTest {
  private static final String SHIRT = "Item Class: Body Armours\nRarity: Rare\nDoom Shell\nLeather Vest\n--------\nEvasion Rating: 30\n--------\nItem Level: 12\n--------\n+30 to maximum Life\n+12% to Cold Resistance\n+9% to Fire Resistance\n";
  private static final String BUILD = """
      {"name": "Probe", "skills": [
        {"id": "Metadata/Items/Gem/SkillGemFragmentationRounds", "level_interval": [1, 19], "support_skills": ["Metadata/Items/Gems/SupportGemInspiration"]},
        {"id": "Metadata/Items/Gem/SkillGemRapidShot", "level_interval": [14, 19], "support_skills": ["Metadata/Items/Gems/SupportGemScattershot", "Metadata/Items/Gems/SupportGemFireInfusion"]},
        {"id": "Metadata/Items/Gem/SkillGemRapidShot", "level_interval": [20, 100], "support_skills": ["Metadata/Items/Gems/SupportGemScattershotTwo", "Metadata/Items/Gem/SupportGemFreshClip"]},
        {"id": "Metadata/Items/Gems/SkillGemHeraldOfAsh", "level_interval": [16, 100]}]}
      """;

  private static void same(Object wanted, Object is, String what) {
    Checks.check(wanted.equals(is), what + ": " + is);
  }

  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    var guide = Guide.load(Path.of("programm/anleitung"));
    var elements = List.of(GearCheck.ELEMENTS).stream().map(e -> e[1]).toList();
    var bosses = guide.sections().stream().flatMap(s -> s.steps().stream()).filter(s -> !s.get("check").isEmpty()).toList();
    same(6, bosses.size(), "Ein Boss-Check je Akt");
    for (var boss : bosses) Checks.check0(boss.isStory() && boss.section().level() > 0 && elements.containsAll(List.of(boss.get("check").split(", "))), "Boss-Check unvollständig: " + boss.key());
    builds();
    EventQueue.invokeAndWait(() -> {
      try {
        window();
      } catch (Exception e) {
        throw new IllegalStateException(e);
      }
    });
    System.exit(0);
  }

  // ---------- Build ----------

  private static void builds() throws Exception {
    var build = Build.load(Files.writeString(Files.createTempFile("probe", ".build"), BUILD));
    Checks.check(build.changes(14, 19).size() == 1 && build.changes(14, 19).getFirst().isNew(), "Level 14 bis 19: nur Herald neu");
    var later = build.changes(19, 20);
    Checks.check(later.size() == 2 && later.get(0).isGone() && later.get(1).more().size() == 2 && later.get(1).less().size() == 2, "Level 20: einer weg, einer umgebaut " + later);
    Checks.check(build.changes(20, 60).isEmpty() && build.changes(5, 5).isEmpty(), "Danach bleibt es gleich");
    same(List.of(14, 16, 20, 0), List.of(build.nextChange(1), build.nextChange(14), build.nextChange(16), build.nextChange(20)), "Nächster Umbau");
  }

  // ---------- Fenster ----------

  private static Rig rig(Path folder, String name) throws Exception {
    var log = folder.resolve(name + ".txt");
    Rig.sample(log, LocalDateTime.now().minusMinutes(10));
    var rig = new Rig(folder.resolve(name), log, true);
    rig.click("Nein");
    return rig;
  }

  private static void die(Rig rig) throws Exception {
    rig.line(": Talvi has been slain.");
  }

  private static void window() throws Exception {
    var folder = Files.createTempDirectory("vadem");
    var rig = rig(folder, "a");
    var app = rig.app;

    // Festhängen: erst beim zweiten Mal, auch in der Stadt noch, weg nach dem Ausblenden
    rig.line(": Talvi (Ranger) is now level 14");
    rig.zone("G1_15", 15, 5);
    die(rig);
    rig.has(false, "Hier hängt es gerade");
    rig.line(": Korben has been slain.");
    rig.has(false, "Hier hängt es gerade");
    die(rig);
    rig.has(true, "Schon 2-mal hier gestorben");
    rig.has(true, "Zeig mir im Reiter „Ausrüstung“, was du trägst");
    Checks.check(app.advice().help(app.route().stuck()).size() == 3, "Höchstens drei Ratschläge");
    Shots.save(Shots.shot(app, true), "hilfe");
    rig.zone("G1_town", 15, 1);
    rig.has(true, "Hilfe für Ogham Manor");
    rig.has(true, "Durch zwei Stockwerke nach unten");
    rig.has(false, "Mit dem Hooded One reden und abreisen");
    Shots.save(Shots.shot(app, false), "hilfe-stadt");
    rig.zone("G1_14", 14, 7);
    rig.has(false, "Hilfe für");
    rig.zone("G1_town", 15, 1);
    rig.has(false, "Hilfe für");
    rig.zone("G1_15", 15, 5);
    rig.has(true, "Schon 2-mal hier gestorben");
    rig.click("Hinweis ausblenden");
    rig.has(false, "Hier hängt es gerade");
    die(rig);
    die(rig);
    rig.has(true, "Schon 2-mal hier gestorben");
    // Ein geschaffter Schritt zählt neu
    rig.line("Count Geonor: No noose this time. I'll remove your head myself!");
    rig.has(false, "Hier hängt es gerade");

    // Boss-Check: erst fast alles unbekannt, dann gezeigt
    rig.has(true, "Boss-Check erst noch nachhelfen");
    for (int i = 0; i < 5; i++) rig.line("Successfully allocated passive skill id: probe" + i + ", name: Attribute");
    rig.has(true, "Boss-Check geht, aber sieh hin");
    rig.has(true, "Waffe Hast du mir noch nicht gezeigt");
    rig.has(true, "Einschalten kannst du das");
    rig.click("Boss-Check");
    rig.has(false, "Waffe Hast du mir");
    rig.click("Boss-Check");
    app.allowItems(true);
    app.wear(GearCheck.Place.WEAPON, new Item(GearTest.OLD_CROSSBOW));
    app.wear(GearCheck.Place.MANA_FLASK, new Item(GearTest.FLASK));
    app.wear(GearCheck.Place.BODY, new Item(SHIRT));
    rig.has(true, "Boss-Check erst noch nachhelfen");
    rig.has(true, "20 Schaden/s. Eine weiße Sturdy Crossbow hat");
    rig.has(true, "Etwa 12 % gegen Kälte, soweit ich deine Teile kenne. Gut sind hier 25 %.");
    Shots.save(Shots.shot(app, false), "boss-check");
    var boss = app.route().next();
    same("Count Geonor töten", boss.title(), "Nächster Schritt");
    app.remember("haken G1_2/" + app.guide().pages("G1_2").stream().filter(s -> s.get("lohn").contains("Kälte-Resistenz")).findFirst().orElseThrow().title());
    app.refresh();
    rig.has(true, "Etwa 22 % gegen Kälte");
    for (var place : List.of(GearCheck.Place.RING, GearCheck.Place.RING2)) app.wear(place, new Item(GearTest.RING));
    app.wear(GearCheck.Place.WEAPON, new Item(GearTest.CROSSBOW));
    rig.has(true, "Etwa 64 % gegen Kälte");
    var points = app.advice().bossCheck(boss);
    same(6, points.size(), "Sechs Punkte vor Geonor");

    // Einkaufszettel: das Wichtigste zuerst, höchstens drei, in der Stadt und im Reiter Ausrüstung
    app.wear(GearCheck.Place.WEAPON, new Item(GearTest.OLD_CROSSBOW));
    app.wear(GearCheck.Place.BOOTS, new Item(GearTest.BARE_BOOTS));
    var list = app.advice().shopping();
    same(List.of("Crossbow", "Stiefel", "Mana Flask"), list.stream().map(Advice.Purchase::title).toList(), "Einkaufszettel");
    same(List.of("Renly", "Renly", "Una"), list.stream().map(Advice.Purchase::from).toList(), "Händler");
    rig.zone("G1_town", 15, 1);
    rig.has(true, "Einkaufszettel");
    rig.has(true, "Bei Renly.");
    Shots.save(Shots.shot(app, false), "einkaufszettel");
    rig.click("Eingekauft, ausblenden");
    rig.has(false, "Einkaufszettel");
    rig.click("Ausrüstung");
    rig.has(true, "Einkaufszettel");
    Shots.save(Shots.shot(app, false), "einkaufszettel-reiter");
    rig.click("Story");
    rig.line(": Talvi (Ranger) is now level 15");
    rig.has(true, "Einkaufszettel");
    app.wear(GearCheck.Place.WEAPON, new Item(GearTest.CROSSBOW));
    app.wear(GearCheck.Place.BOOTS, new Item(GearTest.BOOTS));
    app.wear(GearCheck.Place.MANA_FLASK, new Item(GearTest.FLASK.replace("Medium", "Greater")));
    app.wear(GearCheck.Place.RING2, new Item(GearTest.RING));
    Checks.check(app.advice().shopping().isEmpty(), "Alles gut, kein Zettel: " + app.advice().shopping());

    rig.has(false, "Er bringt dich nach Akt 2");
    rig.line("The Hooded One: Allow me to clear your mind.");
    rig.has(true, "Er bringt dich nach Akt 2");

    // Umbau der Skills
    var other = rig(folder, "b");
    var own = folder.resolve("b").resolve("Builds");
    Files.createDirectories(own);
    Files.writeString(own.resolve("Probe.build"), BUILD);
    var third = new Rig(copy(folder, "b", "c"), other.log, true);
    Checks.check(third.app.build() != null && third.app.build().name().equals("Probe"), "Build geladen");
    third.has(false, "Dein Build ändert sich");
    third.line(": Talvi (Ranger) is now level 14");
    third.has(true, "Dein Build ändert sich");
    third.has(true, "Rapid Shot Neu, aus einem Uncut Skill Gem (ab Level 5). Support: Multishot I (ab Level 1), Fire Attunement (ab Level 1).");
    Shots.save(Shots.shot(third.app, true), "skillwechsel");
    third.click("Umgebaut, ausblenden");
    third.has(false, "Dein Build ändert sich");
    third.line(": Talvi (Ranger) is now level 15");
    third.has(false, "Dein Build ändert sich");
    third.line(": Talvi (Ranger) is now level 21");
    third.has(true, "Herald of Ash Neu, aus einem Uncut Spirit Gem (ab Level 4).");
    third.has(true, "Rapid Shot Dazu: Multishot II (ab Level 2), Fresh Clip (ab Level 2). Raus: Multishot I, Fire Attunement.");
    third.has(true, "Fragmentation Rounds Brauchst du nicht mehr.");
    third.click("Umgebaut, ausblenden");
    third.click("Build");
    third.has(false, "Nächster Umbau der Skills");
  }

  private static Path copy(Path folder, String from, String to) throws Exception {
    Files.createDirectories(folder.resolve(to).resolve("Builds"));
    for (String file : List.of("einstellungen.txt", "verlauf.txt", "Builds/Probe.build")) Files.copy(folder.resolve(from).resolve(file), folder.resolve(to).resolve(file));
    return folder.resolve(to);
  }
}
