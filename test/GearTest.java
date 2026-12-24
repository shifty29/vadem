package vadem;

import java.awt.EventQueue;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.List;

/** Prüft den Ausrüstungs-Check: erfundene Gegenstände im Format des Spiels, Urteile, Vergleich und das Fenster. */
public class GearTest {
  static final String CROSSBOW = """
      Item Class: Crossbows
      Rarity: Magic
      Heavy Sturdy Crossbow of Skill
      --------
      Physical Damage: 21-46 (augmented)
      Critical Hit Chance: 5.00%
      Attacks per Second: 1.52 (augmented)
      Reload Time: 0.72 (augmented)
      --------
      Requires: Level 11, 16 Str, 16 Dex
      --------
      Sockets: S
      --------
      Item Level: 13
      --------
      { Prefix Modifier "Heavy" (Tier: 7) — Damage, Physical, Attack }
      42(40-49)% increased Physical Damage
      { Suffix Modifier "of Skill" (Tier: 8) — Attack, Speed }
      5(5-7)% increased Attack Speed
      """;
  static final String OLD_CROSSBOW = "Item Class: Crossbows\nRarity: Normal\nTense Crossbow\n--------\nPhysical Damage: 9-16\nCritical Hit Chance: 5.00%\nAttacks per Second: 1.60\n--------\nRequires: Level 5\n--------\nItem Level: 6\n";
  static final String BOOTS = "Item Class: Boots\r\nRarity: Rare\r\nGale Track\r\nLaced Boots\r\n--------\r\nEvasion Rating: 47\r\n--------\r\nRequires: Level 11, 13 Dex\r\n--------\r\nItem Level: 14\r\n--------\r\n10% increased Movement Speed\r\n+22 to maximum Life\r\n+14% to Cold Resistance\r\n";
  static final String BARE_BOOTS = "Item Class: Boots\nRarity: Normal\nSuperior Laced Boots\n--------\nQuality: +5% (augmented)\nEvasion Rating: 49 (augmented)\n--------\nRequires: Level 11\n--------\nItem Level: 12\n";
  static final String RING = "Item Class: Rings\nRarity: Rare\nRune Loop\nIron Ring\n--------\nItem Level: 12\n--------\nAdds 1 to 4 Physical Damage to Attacks (implicit)\n--------\n+18 to maximum Life\n+9% to all Elemental Resistances\n+12% to Fire and Cold Resistances\n+17 to maximum Mana\n";
  static final String FLASK = "Item Class: Mana Flasks\nRarity: Magic\nMedium Mana Flask of the Foliage\n--------\nRecovers 90 Mana over 3 Seconds\nConsumes 10 of 65 Charges on use\nCurrently has 65 Charges\n--------\nRequires: Level 4\n--------\nItem Level: 8\n";
  static final String AUGMENTATION = "Item Class: Stackable Currency\nRarity: Currency\nOrb of Augmentation\n--------\nStack Size: 4/30\n--------\nAugments a Magic item with a new random modifier\n--------\nRight click this item then left click a magic item to apply it.\n";
  static final String GEM = "Item Class: Uncut Skill Gems\nRarity: Currency\nUncut Skill Gem (Level 5)\n--------\nCreates a Skill Gem or Level an existing gem to level 5\n--------\nRight Click to engrave a Skill Gem.\n";
  static final String QUEST = "Item Class: Quest Items\nRarity: Quest\nLachlann's Ring\n--------\nA simple ring. Someone will want it back.\n";
  static final String WAND = "Item Class: Wands\nRarity: Magic\nWithered Wand of Force\n--------\nRequires: Level 1\n--------\nItem Level: 5\n--------\nGrants Skill: Level 1 Chaos Bolt\n--------\n+1 to Level of all Chaos Spell Skills\n";

  private static void same(Object wanted, Object is, String what) {
    Checks.check(wanted.equals(is), what + ": " + is);
  }

  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    var bases = new Bases(Path.of("programm/daten/basen.txt"), Path.of("programm/daten/gegenstaende.txt"));
    var check = new GearCheck(bases, new Tiers(Path.of("programm/daten/stufen.txt")));

    // ---------- Daten ----------
    for (var base : bases.all()) Checks.check0(Files.exists(Path.of("programm/bilder/" + base.place() + ".png")) || base.place().equals("juwel"), "Bild fehlt: " + base.place());
    for (var thing : bases.things()) {
      Checks.check0(Files.exists(Path.of("programm/bilder/" + thing.icon() + ".png")), "Bild fehlt: " + thing.name());
      Checks.check0(!thing.does().isEmpty() && !thing.now().isEmpty(), "Text fehlt: " + thing.name());
    }
    for (var place : GearCheck.Place.values()) Checks.check0(bases.all().stream().anyMatch(b -> b.place().equals(place.icon)), "Kein Grundtyp für " + place);
    System.out.println("ok  " + bases.all().size() + " Grundtypen, " + bases.things().size() + " Erklärungen, alle Bilder da");

    // ---------- Lesen ----------
    var crossbow = new Item(CROSSBOW);
    same("Sturdy Crossbow", bases.of(crossbow).name(), "Grundtyp im blauen Namen gefunden");
    same(51L, Math.round(crossbow.damage()), "Schaden pro Sekunde");
    same(11, crossbow.level(), "Benötigtes Level");
    Checks.check(crossbow.hasFreeSocket(), "Freier Runen-Platz erkannt");
    var boots = new Item(BOOTS);
    same("Laced Boots", bases.of(boots).name(), "Grundtyp mit Windows-Zeilenenden");
    same(List.of(10, 22, 14, 0), List.of(boots.speed(), boots.life(), boots.resistance("Cold"), boots.resistance("Fire")), "Tempo, Leben, Kälte, Feuer");
    var ring = new Item(RING);
    same("Iron Ring", bases.of(ring).name(), "Ring heißt Rune Loop, ist aber ein Iron Ring");
    same(List.of(21, 21, 9, 0), List.of(ring.resistance("Fire"), ring.resistance("Cold"), ring.resistance("Lightning"), ring.resistance("Chaos")), "Kombinierte Resistenzen");
    same("Laced Boots", bases.of(new Item(BARE_BOOTS)).name(), "Superior stört nicht");
    Checks.check(bases.of(new Item(QUEST)) == null && bases.of(new Item(AUGMENTATION)) == null, "Questring und Währung sind keine Ausrüstung");
    same("Orb of Augmentation", bases.thing(new Item(AUGMENTATION)).name(), "Währung erklärt");
    same(5, new Item(GEM).gemLevel(), "Level des Gems");
    same("Uncut Skill Gem", bases.thing(new Item(GEM)).name(), "Gem erklärt");
    same("Exalted Orb", bases.thing(new Item(AUGMENTATION.replace("Orb of Augmentation", "Greater Exalted Orb"))).name(), "Größere Fassung zählt mit");
    same("Lesser Jeweller's Orb", bases.thing(new Item(AUGMENTATION.replace("Orb of Augmentation", "Lesser Jeweller's Orb"))).name(), "Längster Name gewinnt");

    // ---------- Urteil ----------
    same(GearCheck.Verdict.GOOD, check.check(crossbow, bases.of(crossbow), 14).verdict(), "Gute Armbrust auf Level 14");
    same(GearCheck.Verdict.BAD, check.check(crossbow, bases.of(crossbow), 45).verdict(), "Dieselbe auf Level 45");
    var old = new Item(OLD_CROSSBOW);
    same(GearCheck.Verdict.BAD, check.check(old, bases.of(old), 14).verdict(), "Weiße Armbrust von Level 5 auf Level 14");
    same(GearCheck.Verdict.CHECK, check.check(old, bases.of(old), 5).verdict(), "Dieselbe auf Level 5");
    same(GearCheck.Verdict.GOOD, check.check(boots, bases.of(boots), 14).verdict(), "Gute Stiefel");
    same(GearCheck.Verdict.BAD, check.check(new Item(BARE_BOOTS), bases.of(new Item(BARE_BOOTS)), 14).verdict(), "Stiefel ohne alles");
    same(GearCheck.Verdict.GOOD, check.check(ring, bases.of(ring), 14).verdict(), "Guter Ring");
    var flask = new Item(FLASK);
    same(GearCheck.Verdict.GOOD, check.check(flask, bases.of(flask), 9).verdict(), "Medium Mana Flask auf Level 9");
    same(GearCheck.Verdict.CHECK, check.check(flask, bases.of(flask), 14).verdict(), "Medium Mana Flask auf Level 14");
    same(GearCheck.Verdict.BAD, check.check(flask, bases.of(flask), 16).verdict(), "Medium Mana Flask auf Level 16");
    var wand = new Item(WAND);
    same(GearCheck.Verdict.GOOD, check.check(wand, bases.of(wand), 3).verdict(), "Zauberwaffe");
    var unknown = new Item(OLD_CROSSBOW.replace("--------\nItem Level: 6", "--------\nUnidentified"));
    same("noch nicht identifiziert", check.check(unknown, bases.of(unknown), 5).summary(), "Unidentifiziert");
    for (int level = 1; level <= 100; level++) for (var base : bases.all()) check.check(old, base, level);
    System.out.println("ok  Jeder Grundtyp auf jedem Level ohne Absturz");

    // ---------- Vergleich ----------
    var changes = GearCheck.compare(old, crossbow);
    Checks.check(changes.getFirst().better() && changes.getFirst().text().startsWith("Schaden 51 statt 20"), "Vergleich: " + changes);
    Checks.check(GearCheck.compare(crossbow, crossbow).isEmpty(), "Gleiches Teil, kein Unterschied");

    // ---------- Unsinn ----------
    for (String odd : List.of("", "mein geheimes Passwort", "Item Class", "http://example.org", "x".repeat(20000))) Checks.check0(!Item.isItem(odd), "Kein Gegenstand: " + odd);
    Checks.check0(!Item.isItem(null) && !Item.isItem("Item Class: Rings\n" + "x".repeat(7000)), "Zu lang");
    for (String broken : List.of("Item Class: ", "Rarity: ", "Item Class: Rings\nRarity: Rare", "Rarity: Rare\n--------\n--------", "Item Class: Bows\nRarity: Rare\nX\nCrude Bow\n--------\nPhysical Damage: -\nAttacks per Second: \n")) {
      var item = new Item(broken);
      var base = bases.of(item);
      if (base != null) check.check(item, base, 10);
      bases.thing(item);
      item.description();
    }
    System.out.println("ok  Fremdes wird abgelehnt, Kaputtes stört nicht");

    window();
    System.exit(0);
  }

  // ---------- Fenster ----------

  private static void window() throws Exception {
    var folder = Files.createTempDirectory("vadem");
    var log = folder.resolve("Client.txt");
    Rig.sample(log, LocalDateTime.now().minusMinutes(10));
    EventQueue.invokeAndWait(() -> {
      try {
        var rig = new Rig(folder.resolve("daten"), log, true);
        var app = rig.app;
        rig.click("Nein");
        rig.click("Charakter");
        rig.click("Ausrüstung");
        rig.has(true, "Nur bei diesem Tastendruck sieht Vadem einmal in die Zwischenablage");
        Shots.save(Shots.shot(app, false), "ausruestung-frage");
        Checks.check(!app.settings().mayReadItems(), "Ohne Zustimmung aus");
        rig.click("Einschalten");
        rig.has(true, "Strg+C, dann F6");
        app.showItem("");
        rig.has(true, "liegt kein Gegenstand");
        app.showItem("Gegenstandsklasse: Ringe\nSeltenheit: Selten\n");
        rig.has(true, "auf Englisch");
        app.showItem(OLD_CROSSBOW);
        rig.has(true, "Eine neue Waffe hilft dir gerade am meisten");
        rig.click("Trage ich");
        rig.has(true, "Tense Crossbow");
        rig.has(true, "Kennt Vadem noch nicht\nHelm");
        rig.has(false, "Zweithand");
        app.showItem(CROSSBOW);
        rig.has(true, "Besser als dein jetziges Teil");
        Shots.save(Shots.shot(app, false), "ausruestung-vergleich");
        rig.click("Trage ich");
        for (String text : List.of(BOOTS, FLASK, RING)) {
          app.showItem(text);
          rig.click("Trage ich");
        }
        app.showItem(RING);
        rig.has(true, "Das trägst du gerade (Ring links)");
        rig.click("Trage ich, rechts");
        rig.has(true, "Feuer etwa 42 %");
        app.showItem(OLD_CROSSBOW);
        rig.has(true, "Schlechter als dein jetziges Teil");
        rig.click("‹ Zurück");
        Shots.save(Shots.shot(app, false), "ausruestung-liste");
        rig.click("Laced Boots");
        rig.has(true, "Lauftempo, möglich sind");
        Shots.save(Shots.shot(app, false), "ausruestung-offen");
        app.showItem(AUGMENTATION);
        rig.has(true, "Gibt einem blauen Teil");
        Shots.save(Shots.shot(app, false), "ausruestung-waehrung");
        app.showItem(GEM);
        rig.has(true, "Dieses geht bis Level 5");
        app.showItem(QUEST);
        rig.has(true, "Dazu gibt es hier noch keine Erklärung");
        rig.click("‹ Zurück");
        app.own().wear(GearCheck.Place.WEAPON, new Item(OLD_CROSSBOW));
        rig.zone("G1_town", 15, 1);
        rig.click("Crossbow ersetzen");
        rig.has(true, "Deine macht 20 Schaden pro Sekunde.");
        var again = new Rig(folder.resolve("daten2"), log, true);
        Checks.check(again.app.own().worn(GearCheck.Place.WEAPON) == null, "Neuer Datenordner ist leer");
        Files.createDirectories(folder.resolve("daten3"));
        for (String file : List.of("einstellungen.txt", "verlauf.txt")) Files.copy(folder.resolve("daten").resolve(file), folder.resolve("daten3").resolve(file));
        var saved = new App(Path.of("programm").toAbsolutePath(), new Storage(folder.resolve("daten3")), log);
        Checks.check(new Item(OLD_CROSSBOW).text().equals(saved.own().worn(GearCheck.Place.WEAPON).text()), "Nach dem Neustart noch da, Zeile für Zeile gleich");
      } catch (Exception e) {
        throw new IllegalStateException(e);
      }
    });
  }
}
