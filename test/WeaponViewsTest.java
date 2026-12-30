package vadem;

import java.awt.EventQueue;
import java.nio.file.Files;
import java.nio.file.Path;
import vadem.GearCheck.Place;
import static vadem.Checks.check;

public class WeaponViewsTest {
  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    Files.createDirectories(Shots.OUT);
    EventQueue.invokeAndWait(() -> {
      try {
        run();
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });
    System.out.println("Alles stimmt");
    System.exit(0);
  }

  private static String crossbow(String name, int damage) {
    return "Item Class: Crossbows\nRarity: Rare\n" + name + "\nSturdy Crossbow\n--------\nPhysical Damage: " + damage + "-" + damage + "\nAttacks per Second: 1.00\n--------\nRequires: Level 9\n--------\nItem Level: 14\n";
  }

  private static WeaponViews views(App app, String text, Place slot) {
    var item = new Item(text);
    var base = app.gearCheck().bases().of(item);
    return WeaponViews.of(app, item, base, WeaponViews.slots(app, base), slot);
  }

  private static Rig start() throws Exception {
    var dir = Files.createTempDirectory("waffensaetze");
    var rig = new Rig(dir.resolve("daten"), dir.resolve("Client.txt"), true);
    rig.app.allowUpdates(false);
    rig.app.allowKeys(false);
    rig.app.allowItems(true);
    rig.zone("G1_1", 1, 1);
    rig.rise("Talvi", "Ranger", 13, 14);
    rig.zone("G1_13_2", 13, 2);
    rig.click("Charakter");
    return rig;
  }

  private static void load(App app, String xml) {
    var code = Snapshot.parse(xml, app.gearCheck().bases());
    app.importer().take(app.importer().plan(code, true), "Probe");
    app.own().wear(Place.WEAPON, new Item(crossbow("Strong Bolt", 60)));
    app.own().wear(Place.WEAPON2, new Item(crossbow("Weak Bolt", 20)));
  }

  static void run() throws Exception {
    var rig = start();
    var app = rig.app;
    var own = app.own();
    var xml = Files.readString(Path.of("test/charakter.xml"));
    String find = crossbow("Bright Bolt", 45);
    load(app, xml.replace("set2=\"false\"", "set2=\"true\""));
    var view = views(app, find, null);
    check(view.selected().slot() == Place.WEAPON && view.tip() != null && view.tip().slot() == Place.WEAPON2,
        "Der Hauptskill öffnet den ersten Satz, der Zuwachs ist im zweiten größer");
    check(view.rows().getFirst().gain() == -15 && view.rows().getLast().gain() == 25, "Zwei verschiedene Vergleichswerte");
    var first = view.selected().delta();
    var second = view.tip().delta();
    check(first != null && second != null && first.before().base() == 60 && second.before().base() == 20
        && first.after().result() == second.after().result(), "Getrennte Grundtreffer");
    var sets = own.weaponSets();
    var before = own.focus();
    app.showItem(Copied.of(find));
    rig.has(true, "Satz I -15 Waffen-DPS");
    rig.has(true, "Satz II +25 Waffen-DPS");
    rig.has(true, "Getragen · Strong Bolt");
    rig.has(false, "Getragen · Weak Bolt");
    rig.click("Satz II");
    rig.has(true, "Getragen · Weak Bolt");
    rig.has(false, "Getragen · Strong Bolt");
    rig.has(true, "Rapid Shot · Stufe 5 · Satz II");
    Shots.save0(app, "fund-saetze");
    rig.click("Für diese Sitzung merken");
    app.showItem(Copied.of(crossbow("Latest Bolt", 22)));
    rig.has(true, "Getragen · Strong Bolt");
    rig.click("Charakter");
    rig.click("Ausrüstung");
    rig.has(true, "Satz II · +25 Waffen-DPS");
    rig.click("Bright Bolt");
    rig.has(true, "Getragen · Weak Bolt");
    rig.click("Skill-Schaden vergleichen");
    rig.has(true, "Gemerkter Fund · Satz II");
    rig.has(true, "Bright Bolt");
    rig.has(false, "Latest Bolt");
    rig.has(false, "Letzter Fund");
    rig.click("Passivbaum");
    rig.click("Spielweise");
    rig.click("Schaden");
    check(own.focus().equals(before) && own.weaponSets().equals(sets) && own.worn(Place.WEAPON).damage() == 60
        && own.worn(Place.WEAPON2).damage() == 20, "Vorschau verändert weder Waffensätze noch Skill");
    rig.click("‹ Zurück");
    rig.has(true, "Getragen · Weak Bolt");
    rig.click("Trage ich · Satz II");
    check(own.worn(Place.WEAPON2).damage() == 45 && own.worn(Place.WEAPON).damage() == 60, "Nur der angeklickte Platz wird ersetzt");
    rig.click("Charakter");
    rig.click("Ausrüstung");
    rig.has(true, "Satz II · Angelegt");
    check(views(app, find, Place.WEAPON).tip() == null, "Kein neuer DPS-Tipp für dasselbe angelegte Teil");
    rig.click("Zuletzt gezeigt");
    rig.has(true, "Latest Bolt");
    rig.has(true, "Getragen · Strong Bolt");
    load(app, xml);
    check(Swap.of(app, Place.WEAPON, new Item(GearTest.BOW)).stream().anyMatch(e -> e.text().contains("Rapid Shot braucht Crossbow")),
        "Eine deaktivierte Reserve reicht nicht für den Hauptskill");
    check(Swap.of(app, Place.WEAPON2, new Item(GearTest.BOW)).stream().noneMatch(e -> e.text().contains("Rapid Shot")),
        "Ein Tausch im unbeteiligten Satz sperrt den Hauptskill nicht");
    view = views(app, find, Place.WEAPON2);
    check(view.tip() == null && view.selected().skill() == null && view.selected().delta() == null, "Kein ausgedachter Angriff bei ausgeschaltetem Hauptskill");
    app.showItem(Copied.of(find));
    rig.click("Satz II");
    rig.has(true, "Rapid Shot ist hier deaktiviert");
    rig.has(false, "pro Treffer");
    String extra = "<Skill enabled=\"true\" set1=\"false\" set2=\"true\" set3=\"false\"><Gem level=\"4\" nameSpec=\"Armour Piercing Rounds\" skillId=\"ArmourPiercingBolts\"/></Skill>";
    load(app, xml.replace("</SkillSet>", extra + "</SkillSet>"));
    view = views(app, find, Place.WEAPON2);
    check(view.selected().delta() != null && view.selected().skill().focus.equals("Armour Piercing Rounds"), "Eigener Angriff in Satz II");
    app.showItem(Copied.of(find));
    rig.click("Satz II");
    rig.has(true, "Armour Piercing Rounds · Stufe 4 · Satz II");
    rig.click("Skill-Schaden vergleichen");
    rig.has(true, "Armour Piercing Rounds · Stufe 4 · Grundtreffer");
    check(new BuildAnalysis(app).focus.equals("Rapid Shot"), "Der Hauptskill bleibt bei Rapid Shot");
    load(app, xml.replace("weaponSet=\"1\"", "weaponSet=\"2\"").replace("set2=\"false\"", "set2=\"true\""));
    own.wear(Place.WEAPON, new Item(crossbow("First Bolt", 20)));
    view = views(app, find, null);
    check(view.selected().slot() == Place.WEAPON2 && view.tip().slot() == Place.WEAPON2, "Gleichstand bevorzugt den eingelesenen Satz");
    check(views(app, find.replace("Level 9", "Level 50"), null).tip() == null, "Kein Tipp vor dem nötigen Level");
    check(views(app, find.replace("Rare", "Unique"), null).tip() == null, "Keine pauschale Empfehlung für Uniques");
    check(views(app, find.replace("45-45", "15-15").replace("1.00", "3.00"), null).tip() == null, "Mehr DPS, aber weniger pro Treffer");
    check(views(app, find + "--------\n10% increased Rarity of Items found\n", null).tip() == null, "Offene Eigenschaften bleiben offen");
    own.wear(Place.WEAPON3, own.worn(Place.WEAPON));
    own.wear(Place.WEAPON2, null);
    view = views(app, find, Place.WEAPON2);
    check(!view.rows().get(1).available() && view.selected().slot() != Place.WEAPON2, "Ein verschwundener Satz bleibt nicht ausgewählt");
    app.showItem(Copied.of(find));
    rig.click("Satz III");
    rig.has(true, "Trage ich · Satz III · Haupthand");
    rig.click("Trage ich · Satz III");
    check(own.worn(Place.WEAPON3).damage() == 45 && own.worn(Place.WEAPON).damage() == 20, "Dritter Satz bleibt eigenständig");
    own.wear(Place.WEAPON2, new Item(GearTest.CLUB));
    own.wear(Place.OFFHAND2, new Item(GearTest.SHIELD));
    app.showItem(Copied.of(find));
    rig.click("Satz II");
    rig.has(true, "Dein Schild fällt weg");
    rig.click("Satz I ");
    rig.has(false, "Dein Schild fällt weg");
    app.showItem(Copied.of(GearTest.SHIELD.replace("Doom Ward", "Iron Ward").replace("Level 16", "Level 9")));
    rig.has(true, "Getragen · Doom Ward");
    rig.has(true, "Trage ich · Satz II · Zweithand");
    own.wear(Place.OFFHAND2, new Item(GearTest.CLUB.replace("Iron Song", "Second Song")));
    app.showItem(Copied.of(GearTest.CLUB.replace("Iron Song", "New Song")));
    rig.click("Satz II · Zweithand");
    rig.has(true, "Getragen · Second Song");
    rig.click("Trage ich · Satz II · Zweithand");
    check(own.worn(Place.OFFHAND2).name().equals("New Song") && own.worn(Place.WEAPON2).name().equals("Iron Song"), "Zweithand getrennt ersetzen");
    var stats = "<PlayerStat stat=\"Str\" value=\"40\"/><PlayerStat stat=\"FireResist\" value=\"0\"/>"
        + "<PlayerStat stat=\"ColdResist\" value=\"0\"/><PlayerStat stat=\"LightningResist\" value=\"0\"/>";
    var secondBow = "<Item id=\"901\">\nRarity: RARE\nSecond Bolt\nSturdy Crossbow\nItem Level: 14\nQuality: 0\nImplicits: 0\n</Item>";
    load(app, xml.replace("</Build>", stats + "</Build>").replace("weaponSet=\"1\"", "weaponSet=\"2\"")
        .replace("set2=\"false\"", "set2=\"true\"").replace("<ItemSet id=", secondBow + "<ItemSet id=")
        .replace("itemId=\"0\" itemPbURL=\"\" name=\"Weapon 1 Swap\"", "itemId=\"901\" name=\"Weapon 1 Swap\""));
    check(own.applies(Place.WEAPON2) && !own.applies(Place.WEAPON), "Die eingelesenen Werte gehören zum zweiten Satz");
    own.wear(Place.WEAPON2, new Item(crossbow("Strong Second", 18) + "--------\n+4 to Strength\n+11% to Fire Resistance\n"));
    int strength = own.now("Str");
    int fire = app.advice().resistance(GearCheck.ELEMENTS[0]);
    own.wear(Place.WEAPON, new Item(crossbow("Other Set", 23) + "--------\n+9 to Strength\n+21% to Fire Resistance\n"));
    check(own.now("Str") == strength, "Der andere Satz verändert die eingelesene Stärke nicht");
    check(app.advice().resistance(GearCheck.ELEMENTS[0]) == fire, "Der andere Satz verändert die Feuerresistenz des Hauptskills nicht");
    check(app.advice().resistance(GearCheck.ELEMENTS[0], Place.WEAPON) == fire + 10, "Die Vorschau zählt nur die gewählte Hand");
    own.wear(Place.WEAPON2, new Item(find));
    check(own.now("Str") == strength - 4, "Der Tausch im berechneten Satz zieht den verlorenen Bonus ab");
    app.allowItems(false);
    check(app.guideWindow().comparison() == null, "Nach Abschalten ist der Fund vergessen");
  }
}
