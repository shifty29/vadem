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
    mistaken(bases);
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
    Checks.check(changes.getFirst().better() && changes.getFirst().text().startsWith("Waffen-DPS 51 statt 20"), "Vergleich: " + changes);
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

    // ---------- Beide Hände, Waffenart, Anforderungen ----------
    var hammer = new Item(HAMMER);
    same("Mace", bases.of(hammer).kind(), "Waffenart ohne Hände");
    same("Quarterstaff", bases.all().stream().filter(b -> b.group().equals("Quarterstaff")).findFirst().orElseThrow().kind(), "Quarterstaff ist eine eigene Waffenart");
    same(java.util.Map.of("Str", 60), hammer.needs(), "Stärke zum Tragen");
    same(java.util.Map.of("Str", 16, "Dex", 16), crossbow.needs(), "Zwei Attribute");
    var both = GearCheck.compare(List.of(new Item(CLUB), new Item(SHIELD)), hammer).stream().map(GearCheck.Change::text).toList();
    Checks.check(both.contains("Feuer 0 % statt 18 %") && both.contains("Blockchance 0 % statt 26 %") && both.getFirst().startsWith("Waffen-DPS 105 statt 38"), "Beide Hände gegen den Zweihänder: " + both);
    var sceptre = new Item(SCEPTRE);
    same(GearCheck.Verdict.CHECK, check.check(sceptre, bases.of(sceptre), 14).verdict(), "Einfaches Sceptre");
    same(GearCheck.Verdict.GOOD, check.check(new Item(SCEPTRE + "--------\nMinions deal 20% increased Damage\n"), bases.of(sceptre), 60).verdict(), "Sceptre für Begleiter, auch auf Level 60");
    same(100, new Item(SCEPTRE + "--------\n+20 to Spirit\n").spirit(), "Die Zeile Spirit enthält den Zusatz schon");
    for (String line : List.of("Unidentified", "Unidentified (Tier 4)")) Checks.check0(new Item(RING + "--------\n" + line + "\n").isUnidentified(), line);
    Checks.check(!ring.isUnidentified(), "Unidentifiziert mit und ohne Stufe");
    var waystone = new Item(WAYSTONE);
    same(List.of(14, 2), List.of(waystone.tier(), waystone.revives()), "Stufe und Wiederbelebungen");
    same(-1, ring.revives(), "Steht nicht da");

    flasks();
    window();
    hands();
    search();
    beginner();
    System.exit(0);
  }

  static final String CLUB = "Item Class: One Hand Maces\nRarity: Rare\nIron Song\nPlated Mace\n--------\nPhysical Damage: 20-32\nAttacks per Second: 1.45\n--------\nRequires: Level 11, 40 Str\n--------\nItem Level: 24\n--------\n+10 to maximum Life\n";
  static final String HAMMER = "Item Class: Two Hand Maces\nRarity: Rare\nGale Song\nForge Maul\n--------\nPhysical Damage: 70-120\nAttacks per Second: 1.10\n--------\nRequires: Level 11, 60 Str\n--------\nItem Level: 24\n--------\n61% increased Physical Damage\n";
  static final String SHIELD = "Item Class: Shields\nRarity: Rare\nDoom Ward\nEffigial Tower Shield\n--------\nBlock chance: 26%\nArmour: 90\n--------\nRequires: Level 16, 20 Str\n--------\nItem Level: 18\n--------\n+18% to Fire Resistance\n+30 to maximum Life\n";
  static final String BOW = "Item Class: Bows\nRarity: Rare\nStorm Wing\nShortbow\n--------\nPhysical Damage: 20-32\nAttacks per Second: 1.25\n--------\nRequires: Level 5, 15 Dex\n--------\nItem Level: 8\n";
  static final String SCEPTRE = "Item Class: Sceptres\nRarity: Normal\nRattling Sceptre\n--------\nSpirit: 100\n--------\nRequires: Level 1\n--------\nItem Level: 12\n--------\nGrants Skill: Level 3 Skeletal Warrior Minion\n";
  static final String WAYSTONE = "Item Class: Waystones\nRarity: Rare\nGrim Vector\nWaystone (Tier 14)\n--------\nRevives Available: 2\n--------\nItem Level: 82\n--------\n20% more Monster Life\n--------\nCan be used in a Map Device, allowing you to enter a Map.\n";

  private static String flask(String kind, int amount, double seconds, int cost, int charges, String more) {
    return "Item Class: " + kind + " Flasks\nRarity: Magic\nMedium " + kind + " Flask\n--------\nRecovers " + amount + " " + kind + " over " + seconds + " Seconds\nConsumes " + cost + " of " + charges + " Charges on use\n--------\nRequires: Level 4\n--------\nItem Level: 8\n" + (more.isEmpty() ? "" : "--------\n" + more + "\n");
  }

  /** Menge, Tempo und Kosten einer Flasche sind drei verschiedene Dinge, und was Vadem nicht liest, nennt es. */
  private static void flasks() {
    var now = new Item(flask("Life", 100, 4, 10, 60, ""));
    same(List.of("Füllt pro Schluck 150 Leben auf statt 100", "Tempo: 15 Leben pro Sekunde statt 25", "Ein Schluck kostet 20 Ladungen statt 10", "Voll reicht sie für 3 Schlucke statt 6"),
        texts(now, flask("Life", 150, 10, 20, 60, "")), "Mehr, aber langsamer und teurer");
    same(List.of(true, false, false, false), GearCheck.compare(now, new Item(flask("Life", 150, 10, 20, 60, ""))).stream().map(GearCheck.Change::better).toList(), "Drei Nachteile zählen als Nachteile");
    same(List.of(), texts(now, flask("Life", 100, 4, 10, 60, "")), "Gleiche Flasche, kein Unterschied");
    same(List.of(), GearCheck.open(List.of(now), new Item(flask("Life", 100, 4, 10, 60, "")), true), "Und nichts offen");
    same(List.of(), texts(now, flask("Mana", 900, 1, 1, 60, "")), "Leben gegen Mana wird nicht verglichen");
    var bare = new Item("Item Class: Life Flasks\nRarity: Normal\nMedium Life Flask\n--------\nItem Level: 8\n");
    same(List.of(), GearCheck.compare(now, bare).stream().map(GearCheck.Change::text).toList(), "Fehlen Menge und Dauer, wird nichts erfunden");
    Checks.check(GearCheck.open(List.of(now), bare, true).getFirst().startsWith("Erholung nicht verglichen: Auf dieser Flasche"), "Sondern gesagt, was fehlt");
    Checks.check(GearCheck.open(List.of(bare), now, true).getFirst().contains("Bei deiner jetzigen"), "Auch, wenn es an der eigenen liegt");
    var instant = new Item(flask("Life", 100, 4, 10, 60, "50% of Recovery applied Instantly"));
    same(List.of("Neu dabei wäre: „50% of Recovery applied Instantly“."), GearCheck.open(List.of(now), instant, true), "Eine Zeile, die Vadem nicht bewertet, steht da");
    same(List.of("Weg wäre: „50% of Recovery applied Instantly“."), GearCheck.open(List.of(instant), now, true), "Und beim Rückweg auch");
  }

  private static List<String> texts(Item now, String next) {
    return GearCheck.compare(now, new Item(next)).stream().map(GearCheck.Change::text).toList();
  }

  /** Ganz am Anfang und beim späten Einstieg: Vadem behauptet nicht, alles passe, solange es nichts weiß. */
  private static void beginner() throws Exception {
    var folder = Files.createTempDirectory("anfang");
    EventQueue.invokeAndWait(() -> {
      try {
        var rig = new Rig(folder.resolve("daten"), folder.resolve("Client.txt"), true);
        rig.app.allowUpdates(false);
        rig.app.allowItems(true);
        rig.zone("G1_1", 1, 5);
        rig.line(": Talvi (Warrior) is now level 2");
        rig.app.remember("verteilt");
        rig.click("Charakter");
        rig.has(false, "Gerade kein Tipp");
        rig.has(true, "Für einen Tipp fehlt noch deine Waffe");
        Shots.save(Shots.shot(rig.app, false), "charakter-anfang");
        rig.app.own().wear(GearCheck.Place.WEAPON, new Item("Item Class: One Hand Maces\nRarity: Normal\nWooden Club\n--------\nPhysical Damage: 6-10\nAttacks per Second: 1.45\n--------\nItem Level: 1\n"));
        rig.app.refresh();
        rig.has(false, "Gerade kein Tipp");
        rig.has(true, "Die restlichen Teile zeigen");
        // Mitten in der Kampagne dazugekommen: Boni aus früheren Gebieten sind unklar, nicht verpasst.
        var late = new Rig(folder.resolve("spaet"), folder.resolve("Spaet.txt"), true);
        late.app.allowUpdates(false);
        late.zone("G1_11", 10, 5);
        late.line(": Talvi (Warrior) is now level 11");
        late.click("Charakter");
        Checks.check(late.texts().stream().anyMatch(t -> t.matches("(?s).*Bis hierher 0 bestätigt, \\d+ unklar.*")), "Später Einstieg: bestätigt und unklar getrennt");
        late.has(false, "0 von ");
        Shots.save(Shots.shot(late.app, false), "charakter-spaet");
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });
  }

  /** So sucht das Spiel: Groß und klein ist gleich, was in Anführungszeichen steht, ist ein Muster, und es zählt jede Zeile. */
  private static boolean finds(String search, String item) {
    var pattern = java.util.regex.Pattern.compile(search.substring(1, search.length() - 1), java.util.regex.Pattern.CASE_INSENSITIVE);
    return item.lines().anyMatch(l -> pattern.matcher(l).find());
  }

  /** Der Suchtext für den Händler: nur was fehlt, höchstens so lang, wie das Spiel erlaubt, und er findet genau das. */
  private static void search() throws Exception {
    var folder = Files.createTempDirectory("suche");
    EventQueue.invokeAndWait(() -> {
      try {
        var rig = new Rig(folder.resolve("daten"), folder.resolve("Client.txt"), true);
        rig.app.allowUpdates(false);
        rig.app.allowItems(true);
        rig.zone("G1_1", 1, 5);
        rig.line(": Talvi (Mercenary) is now level 20");
        rig.zone("G2_town", 32, 1);
        var names = rig.app.advice().wishes().stream().map(Advice.Wish::name).toList();
        same(List.of("Stiefel mit Lauftempo", "Leben"), names, "Ohne gezeigte Teile sucht es nur, was jedem hilft");
        rig.app.own().wear(GearCheck.Place.WEAPON, new Item(OLD_CROSSBOW));
        rig.app.own().wear(GearCheck.Place.BOOTS, new Item(BOOTS));
        var wishes = rig.app.advice().wishes();
        String search = Advice.search(wishes);
        System.out.println("    " + search);
        Checks.check(wishes.getFirst().name().endsWith("Crossbow"), "Die Waffe zuerst: " + wishes.getFirst().name());
        Checks.check(wishes.stream().anyMatch(w -> w.name().equals("Feuer-Resistenz")) && wishes.stream().noneMatch(w -> w.name().startsWith("Chaos")), "Fehlende Resistenzen sind dabei, Chaos nicht");
        Checks.check(search.length() <= 250, "Es passt ins Suchfeld: " + search.length());
        Checks.check(finds(search, RING) && !finds(search, WAND) && !finds(search, FLASK) && !finds(search, OLD_CROSSBOW), "Es findet den Ring mit Resistenzen, aber keinen Wand, keine Flasche und nicht die alte Waffe");
        Checks.check(!finds("\"" + wishes.stream().filter(w -> w.name().startsWith("Stiefel")).findFirst().orElseThrow().find() + "\"", BOOTS), "Stiefel mit demselben Tempo wie die eigenen findet es nicht");
        Checks.check(finds(search, "15% increased Movement Speed"), "Schnellere schon");
        Checks.check(finds(search, "+12% to Fire and Lightning Resistances"), "Zwei Resistenzen in einer Zeile auch");
        var many = java.util.stream.IntStream.range(0, 20).mapToObj(i -> new Advice.Wish("w" + i, "ein ziemlich langer Text " + i)).toList();
        Checks.check(Advice.search(many).length() <= 250 && Advice.search(many).startsWith("\"ein ziemlich langer Text 0|"), "Zu viele Wünsche: Das Wichtigste bleibt");
        same("", Advice.search(List.of()), "Kein Wunsch, kein Suchtext");
        rig.click("Charakter");
        rig.click("Ausrüstung");
        rig.click("Suchtext für den Händler");
        rig.has(true, search);
        rig.click("Leben");
        rig.has(false, search);
        rig.click("Leben");
        Shots.save(Shots.shot(rig.app, false), "suchtext");
        rig.click("Kopieren");
        same(search, java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().getData(java.awt.datatransfer.DataFlavor.stringFlavor), "Nach dem Klick liegt er in der Zwischenablage");
        rig.has(true, "Suchtext kopiert");
        copies(rig);
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });
  }

  /** Der Zusatz eines magischen Teils ergibt mit dem Grundtyp manchmal den Namen eines ganz anderen. Die Zeile darüber sagt, was es ist. */
  private static void mistaken(Bases bases) {
    for (String[] one : new String[][] {{"One Hand Maces", "Heavy Crown Mace of the Bear", "Crown Mace"}, {"Belts", "Heavy Plate Belt", "Plate Belt"}, {"Flails", "Sapphire Ring Flail", "Ring Flail"}, {"Two Hand Swords", "Sapphire Khanda of Needling", "Khanda"},
        {"Gloves", "Abyssal Signet Cuffs", "Signet Cuffs"}, {"Jewels", "Sapphire Diamond", "Diamond"}, {"Helmets", "Heavy Crown", "Heavy Crown"}, {"Rings", "Sapphire Ring of the Fox", "Sapphire Ring"}}) {
      var base = bases.of(new Item("Item Class: " + one[0] + "\nRarity: Magic\n" + one[1] + "\n--------\nItem Level: 40\n--------\n+20 to maximum Life\n"));
      same(one[2], base == null ? "nichts" : base.name(), one[1]);
    }
  }

  /** Strg+C gilt nur, solange der Spieler im Spiel bleibt. Danach kann in der Zwischenablage stehen, was niemanden etwas angeht. */
  private static void copies(Rig rig) throws Exception {
    var press = new Keys.Press(java.awt.event.KeyEvent.VK_C, true);
    var clipboard = java.awt.Toolkit.getDefaultToolkit().getSystemClipboard();
    rig.app.allowKeys(true);
    rig.app.onPress(press);
    Checks.check(!rig.app.isCopying(), "Ist das Spiel nicht vorn, wartet kein Blick in die Zwischenablage");
    rig.line("[WINDOW] Gained focus");
    rig.app.onPress(press);
    Checks.check(rig.app.isCopying(), "Im Spiel schon");
    rig.app.copied();
    rig.has(false, "Kein Gegenstand erkannt");
    clipboard.setContents(new java.awt.datatransfer.StringSelection(RING), null);
    String sees = "Ring erkannt";
    rig.app.onPress(press);
    rig.line("[WINDOW] Lost focus");
    Checks.check(!rig.app.isCopying(), "Wer das Spiel verlässt, nimmt den Auftrag zurück");
    rig.app.copied();
    Checks.check0(rig.texts().stream().noneMatch(t -> t.contains(sees)), "Gelesen, obwohl das Spiel nicht mehr vorn ist");
    rig.line("[WINDOW] Gained focus");
    Checks.check(!rig.app.isCopying(), "Zurück im Spiel lebt der alte Auftrag nicht wieder auf");
    // Das Spiel hat schon gemeldet, dass es nicht mehr vorn ist, Vadem hat die Zeile aber noch nicht gelesen.
    for (String quick : List.of("[WINDOW] Lost focus", "[WINDOW] Lost focus\n[WINDOW] Gained focus")) {
      rig.app.onPress(press);
      for (String line : quick.split("\n")) rig.write(line);
      rig.app.copied();
      Checks.check(rig.texts().stream().noneMatch(t -> t.contains(sees)), "Vor dem Lesen kommt das Log: " + quick.replace("\n", ", "));
      rig.line("[WINDOW] Gained focus");
    }
    unsure(rig, press, sees);
    rig.app.onPress(press);
    rig.app.toggleKeys("kopiertes");
    rig.app.toggleKeys("kopiertes");
    Checks.check(!rig.app.isCopying(), "Aus und wieder an: Der alte Auftrag gilt nicht mehr");
    rig.app.onPress(press);
    rig.app.allowItems(false);
    rig.app.copied();
    Checks.check(!rig.app.isCopying() && rig.texts().stream().noneMatch(t -> t.contains(sees)), "Ohne Erlaubnis liest es nicht");
    rig.app.allowItems(true);
    rig.app.copied();
    rig.has(false, sees);
    rig.app.onPress(press);
    rig.app.copied();
    rig.has(true, sees);
    clipboard.setContents(new java.awt.datatransfer.StringSelection(CLUB), null);
    rig.app.copied();
    rig.has(false, "Iron Song");
    rig.app.onPress(press);
    rig.write("[WINDOW] Lost focus");
    rig.app.onKey("gegenstand");
    rig.has(false, "Iron Song");
    rig.line("[WINDOW] Gained focus");
    rig.app.onPress(press);
    rig.app.allowItems(false);
    rig.app.allowItems(true);
    rig.app.copied();
    rig.has(false, "Iron Song");
    rig.app.onPress(press);
    rig.app.onKey("gegenstand");
    rig.has(true, "Iron Song");
    Checks.check(!rig.app.isCopying(), "Die eigene Prüftaste erledigt den Auftrag sofort");
    clipboard.setContents(new java.awt.datatransfer.StringSelection(RING), null);
    var capture = new GearCapture(rig.app);
    rig.app.onPress(press);
    Checks.check(rig.app.isCopying(), "Vor der Anmeldung wartet die Kopie");
    rig.write("Async connecting to fra.login.pathofexile2.com:21267");
    rig.write("Generating level 2 area \"G1_2\" with seed 37");
    rig.app.copied();
    rig.has(false, sees);
    Checks.check(!capture.valid(), "Die Sammelvorschau endet auch bei einer Anmeldung im selben Logblock");
    rig.app.onPress(press);
    rig.write("Async connecting to fra.login.pathofexile2.com:21267");
    rig.app.copied();
    rig.app.onPress(press);
    Checks.check(!rig.app.isCopying(), "Beim Anmelden wartet keine alte oder neue Kopie");
    rig.has(false, sees);
  }

  /** Fehlt das Log, liegt dort ein anderes oder fängt es von vorn an, weiß Vadem nicht mehr, ob das Spiel vorn ist. Der Auftrag von davor verfällt, und ein neuer zählt erst, wenn das Spiel sich wieder meldet. */
  private static void unsure(Rig rig, Keys.Press press, String sees) throws Exception {
    var aside = rig.log.resolveSibling("beiseite.txt");
    for (String fall : List.of("fehlt", "ersetzt, darin verlassen", "ersetzt, darin noch vorn", "gekürzt", "gekürzt und weitergeschrieben", "fehlt kurz")) {
      // Gleiche Zeilen aus derselben Sekunde gelten nach dem Kürzen als bekannt. Im Spiel vergeht dazwischen Zeit.
      rig.pass(2);
      rig.app.onPress(press);
      Checks.check0(rig.app.isCopying(), "Auftrag wartet: " + fall);
      String before = Files.readString(rig.log);
      switch (fall) {
        case "fehlt", "fehlt kurz" -> Files.move(rig.log, aside);
        case "gekürzt" -> Files.writeString(rig.log, "");
        case "gekürzt und weitergeschrieben" -> {
          Files.writeString(rig.log, "");
          rig.write("Neu begonnen");
        }
        default -> {
          Files.writeString(rig.log, before.replace("1 abc", "2 xyz"));
          for (int i = 0; i < 5; i++) rig.write("Andere Zeile " + i);
          rig.write(fall.endsWith("verlassen") ? "[WINDOW] Lost focus" : "[WINDOW] Gained focus");
        }
      }
      if (fall.equals("fehlt kurz")) {
        rig.app.tick();
        Files.move(aside, rig.log);
      }
      rig.app.copied();
      Checks.check(!rig.app.isCopying() && rig.texts().stream().noneMatch(t -> t.contains(sees)), "Log " + fall + ": Der Auftrag verfällt");
      if (fall.equals("fehlt")) Files.move(aside, rig.log);
      rig.app.tick();
      rig.app.copied();
      rig.app.onPress(press);
      Checks.check(!rig.app.isCopying() && rig.texts().stream().noneMatch(t -> t.contains(sees)), "Danach holt Vadem nichts nach, und eine neue Taste zählt noch nicht");
      rig.pass(2);
      rig.line("[WINDOW] Gained focus");
      Checks.check(!rig.app.isCopying(), "Meldet sich das Spiel, lebt der alte Auftrag nicht wieder auf");
      rig.app.onPress(press);
      Checks.check0(rig.app.isCopying(), "Ein neuer zählt wieder: " + fall);
      rig.app.copied();
      rig.has(true, sees);
      rig.click("‹ Zurück");
    }
  }

  /** Was eine Waffe kostet: der Schild in der anderen Hand, eine andere Waffenart, zu wenig Stärke. */
  private static void hands() throws Exception {
    var folder = Files.createTempDirectory("hands");
    EventQueue.invokeAndWait(() -> {
      try {
        var rig = new Rig(folder.resolve("daten"), folder.resolve("Client.txt"), true);
        rig.app.allowUpdates(false);
        rig.app.allowItems(true);
        rig.zone("G1_1", 1, 5);
        rig.line(": Talvi (Warrior) is now level 20");
        rig.zone("G2_town", 32, 1);
        var own = rig.app.own();
        rig.app.showItem(Copied.of(HAMMER));
        rig.has(false, "statt");
        rig.has(true, "Dafür brauchst du beide Hände. Trägst du dort gerade etwas anderes, zum Beispiel einen Schild, fällt es weg. Vadem kennt deine zweite Hand noch nicht.");
        rig.app.showItem(Copied.of(BOW));
        rig.has(true, "In die zweite Hand passt daneben nur ein Quiver.");
        rig.app.showItem(Copied.of(CLUB));
        rig.has(false, "zweite Hand");
        own.wear(GearCheck.Place.WEAPON, new Item(CLUB));
        rig.app.showItem(Copied.of(HAMMER));
        rig.has(true, "Was du mit der zweiten Hand verlierst, zum Beispiel mit einem Schild, ist noch offen");
        own.wear(GearCheck.Place.OFFHAND, new Item(SHIELD));
        rig.app.showItem(Copied.of(HAMMER));
        rig.has(true, "Dein Schild fällt weg: Doom Ward. Damit verlierst du 90 Rüstung, 26 % Blockchance, 30 Leben und 18 % Feuer-Resistenz.");
        rig.has(true, "Braucht Level 11 und 60 Stärke (Str)");
        rig.has(false, "Waffenart");
        Checks.check(own.worn(GearCheck.Place.OFFHAND) != null, "Ansehen ändert nichts");
        own.wear(GearCheck.Place.RING, new Item(RING));
        rig.app.showItem(Copied.of("Item Class: Rings\nRarity: Rare\nSapphire Ring\n--------\nItem Level: 24\n--------\n+23% to Cold Resistance (implicit)\n--------\nUnidentified\n"));
        rig.has(true, "noch nicht identifiziert");
        rig.has(false, "Schlechter als");
        rig.has(false, "Trage ich");
        rig.app.showItem(Copied.of(HAMMER));
        rig.click("Trage ich");
        Checks.check(own.worn(GearCheck.Place.OFFHAND) == null, "Nach „Trage ich“ ist der Schild weg");
        rig.app.showItem(Copied.of(SHIELD));
        rig.has(true, "Deine Waffe fällt weg: Gale Song. Damit verlierst du 105 Schaden pro Sekunde.");
        rig.app.showItem(Copied.of(CLUB));
        rig.has(true, "Danach hast du eine Hand frei");
        rig.app.showItem(Copied.of(BOW));
        rig.has(true, "Andere Waffenart: Bow statt Mace.");
        rig.has(true, "In die zweite Hand passt dann ein Quiver.");
        rig.has(false, "Besser als");
        rig.click("Mehr dazu");
        rig.has(true, "Zauber bringen ihren eigenen Schaden mit");
        own.wear(GearCheck.Place.WEAPON, new Item(SCEPTRE));
        Checks.check(rig.app.advice().tips().stream().anyMatch(t -> t.title().equals("Sceptre für Begleiter suchen")), "Ein einfaches Sceptre bekommt einen passenden Tipp");
        rig.app.showItem(Copied.of(WAYSTONE));
        rig.has(true, "Aufheben und in die Truhe legen");
        rig.zone("G_Endgame_Town", 65, 1);
        rig.app.showItem(Copied.of(WAYSTONE));
        rig.has(true, "Öffnet eine Karte der Stufe 14, das ist Gebietslevel 78.");
        rig.has(true, "Du kannst dich dort 2-mal wiederbeleben.");
        rig.has(false, "in die Truhe legen");
      } catch (Exception e) {
        throw new IllegalStateException(e);
      }
    });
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
        rig.has(true, "Maus im Spiel aufs Teil halten › Strg+C › Tasten loslassen › F6.");
        app.showItem(Copied.of(""));
        rig.has(true, "Kein Gegenstand erkannt.");
        app.showItem(Copied.of("Gegenstandsklasse: Ringe\nSeltenheit: Selten\n"));
        rig.has(true, "auf Englisch");
        app.showItem(Copied.of(OLD_CROSSBOW));
        rig.has(true, "Tense Crossbow erreicht 20 Waffen-DPS.");
        rig.click("Trage ich");
        rig.has(true, "Tense Crossbow");
        rig.has(true, "Helm Unbekannt");
        rig.click("Helm Unbekannt");
        rig.click("Hier trage ich nichts");
        rig.has(true, "Helm Leer");
        rig.click("Wieder als unbekannt markieren");
        rig.has(true, "Helm Unbekannt");
        rig.click("Helm Unbekannt");
        rig.has(false, "Zweithand");
        app.showItem(Copied.of(CROSSBOW));
        rig.has(true, "Besser als dein jetziges Teil");
        rig.has(true, "Teste den Fund statt „Tense Crossbow“.");
        rig.has(true, "Waffen-DPS 51 statt 20");
        Shots.save(Shots.shot(app, false), "ausruestung-vergleich");
        rig.click("Für diese Sitzung merken");
        rig.has(true, "Aus Merkliste entfernen");
        app.showItem(Copied.of(BOOTS));
        app.guideWindow().show(GuideWindow.Tab.HERO, "teile");
        rig.has(true, "Gemerkte Funde");
        rig.has(true, "51 statt 20");
        rig.click("Heavy Sturdy Crossbow");
        rig.has(true, "Besser als dein jetziges Teil");
        rig.click("Trage ich");
        rig.has(true, "Waffe · angelegt");
        rig.click("Funde aus Liste entfernen");
        rig.has(false, "Gemerkte Funde");
        for (String text : List.of(BOOTS, FLASK, RING)) {
          app.showItem(Copied.of(text));
          rig.click("Trage ich");
        }
        app.showItem(Copied.of(RING));
        rig.has(true, "Das trägst du gerade (Ring links)");
        rig.click("Trage ich, rechts");
        rig.has(true, "Feuer etwa 42 %");
        app.showItem(Copied.of(OLD_CROSSBOW));
        rig.has(true, "Schlechter als dein jetziges Teil");
        rig.click("‹ Zurück");
        Shots.save(Shots.shot(app, false), "ausruestung-liste");
        rig.click("Gale Track");
        rig.has(true, "Lauftempo, möglich sind");
        Shots.save(Shots.shot(app, false), "ausruestung-offen");
        app.showItem(Copied.of(AUGMENTATION));
        rig.has(true, "Gibt einem blauen Teil");
        Shots.save(Shots.shot(app, false), "ausruestung-waehrung");
        app.showItem(Copied.of(GEM));
        rig.has(true, "Dieses geht bis Level 5");
        app.showItem(Copied.of(QUEST));
        rig.has(true, "Dazu gibt es hier noch keine Erklärung");
        rig.click("‹ Zurück");
        app.own().wear(GearCheck.Place.WEAPON, new Item(OLD_CROSSBOW));
        rig.zone("G1_town", 15, 1);
        rig.has(true, "Ausrüstung");
        rig.click("Jetzt");
        rig.click("Crossbow ersetzen");
        rig.has(true, "Tense Crossbow erreicht 20 Waffen-DPS.");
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
