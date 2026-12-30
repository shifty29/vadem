package vadem;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import static vadem.Checks.check;

/** Bleibt Teil des Tests für mehrstufige Builds. Die Figur und beide PoB-Rechnungen sind Testdaten. */
final class BuildAnalysisTest {
  private static String sample() throws Exception {
    return Files.readString(Path.of("test/charakter.xml"))
        .replace("level=\"5\" nameSpec=\"Rapid Shot\"", "level=\"4\" nameSpec=\"Armour Piercing Rounds\"")
        .replace("RapidShot", "ArmourPiercingBolts")
        .replace("Fire Attunement", "Armour Explosion")
        .replace("SupportAddedFireDamagePlayer", "SupportArmourExplosionPlayer")
        .replace("<Config/>", "<Config><Input name=\"enemyLevel\" number=\"14\"/></Config>")
        .replace("</Build>", """
            <PlayerStat stat="FireResist" value="15"/>
            <PlayerStat stat="ColdResist" value="35"/>
            <PlayerStat stat="LightningResist" value="10"/>
            <PlayerStat stat="CombinedDPS" value="80"/>
            </Build>""");
  }

  private static String guide(Tree tree) {
    var ids = new LinkedHashSet<String>();
    var path = new ArrayList<Tree.Node>();
    var root = tree.nodes().stream().filter(n -> n.type().equals("S") && n.name().equals("RANGER")).findFirst().orElseThrow();
    path.add(root);
    for (int i = 0; i < path.size() && ids.size() < 60; i++) {
      for (int n : path.get(i).neighbours()) {
        var node = tree.nodes().get(n);
        if (tree.isPoint(node.id()) && ids.add(node.id())) path.add(node);
      }
    }
    var entries = new ArrayList<String>();
    int i = 0;
    for (String id : ids) entries.add("{\"id\":\"" + id + "\",\"level_interval\":[" + (++i <= 24 ? 1 : 25) + ",100]}");
    entries.add(entries.getFirst());
    entries.add("{\"id\":\"" + root.id() + "\"}");
    entries.add("{\"id\":\"dexterity97\",\"level_interval\":[1,9]}");
    return """
        {"name":"Armbrust · Rüstungsbruch","ascendancy":"Ranger1","skills":[
        {"id":"SkillGemArmourPiercingRounds","support_skills":["SupportGemScattershot","SupportGemArmourExplosion"]},
        {"id":"SkillGemFragmentationRounds"},{"id":"SkillGemHeraldOfAsh"}],"passives":[%s]}
        """.formatted(String.join(",", entries));
  }

  static void run() throws Exception {
    Path dir = Files.createTempDirectory("analyse");
    var rig = new Rig(dir.resolve("daten"), dir.resolve("Client.txt"), true);
    var app = rig.app;
    var window = app.guideWindow();
    app.allowUpdates(false);
    app.allowKeys(false);
    app.allowItems(true);
    rig.zone("G1_1", 1, 1);
    rig.rise("Talvi", "Ranger", 13, 14);
    rig.zone("G1_13_2", 13, 2);
    app.builds().add(Files.writeString(dir.resolve("Armbrust.build"), guide(app.tree())));
    String a = sample(), b = a.replace("Rampart Raptor", "Testarmbrust B").replace("58% increased Physical Damage", "92% increased Physical Damage").replace("value=\"80\"", "value=\"100\"");
    var bases = app.gearCheck().bases();
    var before = PoBPair.load(a, bases);
    var after = PoBPair.load(b, bases);
    check(PoBPair.compare(before, after).slot().equals("Waffe"), "Genau ein Waffenwechsel");
    check(PoBPair.compare(before, PoBPair.load(b.replace("viewMode=\"TREE\"", "viewMode=\"ITEMS\""), bases)).problem().isBlank(), "Der offene PoB-Tab spielt keine Rolle");
    check(before.skill().equals("Armour Piercing Rounds"), "Hauptskill ist eindeutig");
    var spellA = PoBPair.load(a.replace("Armour Piercing Rounds", "Fireball"), bases);
    var spellB = PoBPair.load(b.replace("Armour Piercing Rounds", "Fireball"), bases);
    check(PoBPair.compare(spellA, spellB).problem().isEmpty(), "Der Dateivergleich geht auch mit einem Zauber");
    for (String changed : List.of(a, b.replace("number=\"14\"", "number=\"17\""),
        b.replace("mainSocketGroup=\"1\"", "mainSocketGroup=\"2\""), b.replace("nodes=\"4313,", "nodes=\""),
        b.replace("level=\"4\" nameSpec", "level=\"5\" nameSpec"), b.replace("Foxshade", "Foxshade II"),
        b.replace("weaponSet=\"1\"", "weaponSet=\"2\""), b.replace("</Build>", "<Spectre id=\"Test\"/></Build>"),
        b.replace("quality=\"0\"", "quality=\"10\""), b.replace("</Config>", "<Input name=\"enemyIsBoss\" string=\"Boss\"/></Config>"))) {
      check(!PoBPair.compare(before, PoBPair.load(changed, bases)).problem().isBlank(), "Andere Einflüsse blockieren den Einzelvergleich");
    }

    var fileA = Files.writeString(dir.resolve("A.xml"), a);
    window.showBuildFile(fileA);
    rig.click("Für Talvi übernehmen");
    var status = BuildAnalysis.Plan.of(app, app.build());
    check(status.current().size() == 24 && status.goal().size() >= 60 && status.goal().size() < 65, "Gesamtziel, aktuelles Level und Duplikate");
    check(!status.goal().contains("ranger596"), "Klassenstart kostet keinen Punkt");
    var model = new BuildAnalysis(app);
    check(model.focus.equals("Armour Piercing Rounds") && model.level == 4, "PoB-Hauptskill und Stufe");
    var own = app.own();
    var weapon = own.worn(GearCheck.Place.WEAPON);
    var hit = model.hit(app, GearCheck.Place.WEAPON, null, null);
    check(hit != null && hit.factor() == .33 && Math.abs(hit.result() - (weapon.hit() + hit.extra()) * .33 * .65) < .001, "Pro Treffer, mit Multishot I, ohne pauschale Verdreifachung");
    check(model.swap(app, GearCheck.Place.WEAPON, new Item(GearTest.BOW)) == null, "Falsche Waffenart");
    check(model.swap(app, GearCheck.Place.WEAPON, new Item(GearTest.CROSSBOW.replace("Level 11", "Level 50"))) == null, "Level zu niedrig");
    var testRing = new Item(GearTest.RING);
    check(testRing.attackBonus() == 2.5, "Flacher Ringbonus");
    var delta = model.swap(app, GearCheck.Place.WEAPON, new Item(GearTest.CROSSBOW));
    check(delta != null && delta.after().result() > delta.before().result(), "Schaden beim Waffentausch");
    rig.click("Charakter");
    rig.has(true, status.progress(status.goal()) + " im Gesamtziel");
    int width = window.window().bounds().width;
    rig.click("Build-Analyse");
    check(window.window().bounds().width > width, "Analyse mit eigener Breite");
    rig.has(true, "In PoB ausgewählt");
    rig.has(true, "Armbrustmunition");
    Shots.save0(app, "build-spielweise");
    rig.click("Fragmentation Rounds");
    check(new BuildAnalysis(app).focus.equals("Fragmentation Rounds"), "Fokus frei gewählt");
    check(new BuildAnalysis(app).hand(app) == null, "Kein Treffer für einen nur geplanten Skill");
    rig.has(true, "Nur im Guide");
    rig.has(true, "Friere das Ziel ein");
    rig.click("1 · Permafrost Bolts");
    check(new BuildAnalysis(app).focus.equals("Permafrost Bolts"), "Die erste Karte wählt die Vorbereitung");
    rig.click("2 · Fragmentation Rounds");
    Shots.save0(app, "build-kombination");
    rig.click("Auswahl zurücksetzen");
    rig.click("Passivbaum");
    rig.has(true, status.progress(status.goal()));
    rig.has(true, status.progress(status.current()));
    Shots.save0(app, "build-passivbaum");
    var map = new BuildMap(app.tree(), status, "", id -> {});
    check(map.spots(720, 330).size() == java.util.stream.Stream.of(status.owned(), status.goal(), status.current())
        .flatMap(java.util.Collection::stream).distinct().count(), "Jeder dargestellte Punkt ist anklickbar");
    rig.click("Weg zum nächsten Knoten");
    rig.has(true, status.progress(status.goal()));
    rig.click("‹ Zurück");
    rig.click("Schaden");
    window.analysis().read(fileA, false);
    window.analysis().read(Files.writeString(dir.resolve("B.xml"), b), true);
    rig.has(true, "+20 DPS  (+25 %)");
    check(own.worn(GearCheck.Place.WEAPON).text().equals(weapon.text()), "PoB-Vergleich ändert die Ausrüstung nicht");
    Shots.save0(app, "build-schaden");
    rig.click("Fragmentation Rounds");
    rig.has(false, "+20 DPS");
    rig.click("Auswahl zurücksetzen");
    rig.has(true, "+20 DPS");
    window.analysis().read(Files.writeString(dir.resolve("B.xml"), "kein Build"), true);
    rig.has(false, "+20 DPS");
    rig.click("Vergleich löschen");
    rig.click("Charakter");
    check(window.window().bounds().width == width, "Zurück im schmalen Overlay");
    app.showItem(Copied.of(GearTest.CROSSBOW));
    rig.has(true, "Armour Piercing Rounds · Stufe 4");
    rig.has(true, "pro Treffer");
    rig.click("Skill-Schaden vergleichen");
    rig.has(true, "Letzter Fund");
    own.focus("Permafrost Bolts");
    rig.line("Async connecting to fra.login.pathofexile2.com:21267");
    rig.zone("G1_1", 1, 22);
    rig.line(": EineAndere (Witch) is now level 2");
    check(app.own().focus().isEmpty(), "Die Skillwahl bleibt bei der Figur");
  }
}
