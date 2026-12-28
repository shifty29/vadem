package vadem;

import java.awt.EventQueue;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Prüft, was ein Tausch auslöst: Attribute, Spirit, Resistenzen, beide Hände, und was das Spiel selbst dazu sagt. Alle Teile sind erfunden. */
public class SwapTest {
  private static String part(String kind, String name, String base, String head, String... lines) {
    return "Item Class: " + kind + "\nRarity: Rare\n" + name + "\n" + base + "\n--------\n" + head + "\nItem Level: 40\n--------\n" + String.join("\n", lines) + "\n";
  }

  private static String chest(String name, String... lines) {
    return part("Body Armours", name, "Studded Vest", "Evasion Rating: 148\n--------\nRequires: Level 11, 21 Dex\n--------", lines);
  }

  private static final String BOW = part("Bows", "Gale Arch", "Warden Bow", "Physical Damage: 20-40\nAttacks per Second: 1.20\n--------\nRequires: Level 16, 40 Dex\n--------", "+5 to Accuracy Rating");

  private static void same(Object wanted, Object is, String what) {
    Checks.check(wanted.equals(is), what + ": " + is);
  }

  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    reading();
    var folder = Files.createTempDirectory("tausch");
    EventQueue.invokeAndWait(() -> {
      try {
        swaps(new Rig(folder.resolve("daten"), folder.resolve("Client.txt"), true));
        hands(new Rig(folder.resolve("daten2"), folder.resolve("Client2.txt"), true));
      } catch (Exception e) {
        throw new IllegalStateException(e);
      }
    });
    System.exit(0);
  }

  // ---------- Was im kopierten Text steht ----------

  private static void reading() throws Exception {
    var bases = new Bases(Path.of("programm/daten/basen.txt"), Path.of("programm/daten/gegenstaende.txt"));
    var needy = new Item(chest("Dusk Coat", "+60 to maximum Life").replace("21 Dex", "21 (unmet) Dex, 89 (augmented) Str"));
    same(Map.of("Dex", 21, "Str", 89), needy.needs(), "Anforderungen auch mit Vermerk");
    same(java.util.Set.of("Dex"), needy.lacks(), "Was laut Spiel fehlt");
    Checks.check(!needy.text().contains("unmet"), "Der Vermerk gilt nur für jetzt und wird nicht gemerkt");
    same(Map.of("Int", 78), new Item("Item Class: Wands\nRarity: Magic\nVolatile Wand\n--------\nRequires: 78 (unmet) Intelligence\n--------\nItem Level: 80\n").needs(), "Nur ein Wert, ausgeschrieben");
    same(java.util.Set.of("Level"), new Item(chest("Dusk Coat").replace("Level 11", "Level 90 (unmet)")).lacks(), "Level fehlt");
    var useless = new Item(chest("Dusk Coat", "+60 to maximum Life").replace("Rarity: Rare\n", "Rarity: Rare\nYou cannot use this item. Its stats will be ignored\n--------\n"));
    same("Dusk Coat", useless.name(), "Der Satz davor ist nicht der Name");
    same("Studded Vest", bases.of(useless).name(), "Und der Grundtyp bleibt erkannt");
    Checks.check(useless.isIgnored() && !needy.isIgnored(), "Angelegt, aber ohne Wirkung");
    same(15, new Item(part("Rings", "Rune Loop", "Iron Ring", "", "+15(-20-+30)% to Cold Resistance")).resistance("Cold"), "Grenzen mit Vorzeichen");
    var both = new Item(part("Rings", "Rune Loop", "Iron Ring", "", "+12 to Strength and Dexterity", "+5 to all Attributes", "+3 to Intelligence"));
    same(List.of(17, 17, 8, 42), List.of(both.attribute("Str"), both.attribute("Dex"), both.attribute("Int"), both.attributes()), "Zeilen für zwei und für alle Attribute");
    for (String kind : List.of("Quarterstaff", "Trap", "Staff", "Talisman", "Crossbow", "Two Hand Sword")) Checks.check0(bases.all().stream().filter(b -> b.group().startsWith(kind)).allMatch(GearCheck::isTwoHanded), kind + " braucht beide Hände");
    for (String kind : List.of("Dagger", "Claw", "Flail", "Spear", "One Hand Sword", "Wand", "Sceptre")) Checks.check0(bases.all().stream().filter(b -> b.group().startsWith(kind)).noneMatch(GearCheck::isTwoHanded), kind + " braucht eine Hand");
    System.out.println("ok  Eine oder zwei Hände bei jeder Waffenart");
    var one = new Item(part("Quivers", "Sharp Nock", "Broadhead Quiver", "", "+1 to Level of all Projectile Skills", "Adds 1 to 4 Fire Damage to Attacks"));
    var two = new Item(part("Quivers", "Keen Nock", "Broadhead Quiver", "", "+2 to Level of all Projectile Skills", "Adds 3 to 9 Fire Damage to Attacks"));
    same(List.of("+2 to Level of all Projectile Skills statt +1", "Adds 3 to 9 Fire Damage to Attacks statt 1 to 4"), GearCheck.compare(one, two).stream().filter(GearCheck.Change::better).map(GearCheck.Change::text).toList(), "Zeilen derselben Art werden verglichen");
    same(List.of(), GearCheck.open(List.of(one), two, false), "Und stehen nicht noch einmal als offen da");
    var runed = new Item(chest("Dusk Coat", "+12% to Fire Resistance (rune)", "+60 to maximum Life").replace("Item Level", "Quality: +20%\nSockets: S \nItem Level"));
    var fresh = new Item(chest("Pale Coat", "+60 to maximum Life").replace("Item Level", "Sockets: S S \nItem Level"));
    var open = String.join(" ", GearCheck.open(List.of(runed), fresh, false));
    Checks.check(open.contains("steckt durch Runen: +12% to Fire Resistance. Das neue hat 2 freie Plätze dafür.") && open.contains("Deins hat 20 % Qualität, das neue 0 %."), "Runen und Qualität lassen sich nachholen: " + open);
    Checks.check(runed.isSamePiece(new Item(runed.text().replace("+12% to Fire Resistance (rune)", "+12% to Cold Resistance (rune)"))) && !runed.isSamePiece(fresh), "Dasselbe Teil mit anderer Rune wird erkannt");
    var swords = List.of(new Item(part("One Hand Swords", "A Edge", "Shortsword", "Physical Damage: 10-10\nAttacks per Second: 1.00\n--------")), new Item(part("One Hand Swords", "B Edge", "Shortsword", "Physical Damage: 20-20\nAttacks per Second: 1.00\n--------")));
    var great = new Item(part("Two Hand Swords", "C Edge", "Greatsword", "Physical Damage: 18-18\nAttacks per Second: 1.00\n--------"));
    same("Schaden 18 statt 15 (+20 %)", GearCheck.compare(swords, great).getFirst().text(), "Zwei Waffen schlagen abwechselnd zu");
  }

  // ---------- Folgen ----------

  private static List<String> effects(Rig rig, GearCheck.Place place, String text) {
    var out = new ArrayList<String>();
    for (var effect : Swap.of(rig.app, place, new Item(text))) out.add((effect.stops() ? "! " : "") + effect.text());
    return out;
  }

  private static void values(Rig rig, String values) {
    rig.app.settings().set("werte.Talvi", values);
    rig.app.settings().forget("seit.Talvi");
  }

  private static void swaps(Rig rig) throws Exception {
    rig.app.allowUpdates(false);
    rig.app.allowItems(true);
    rig.zone("G1_1", 1, 5);
    rig.line(": Talvi (Ranger) is now level 20");
    rig.zone("G2_town", 32, 1);
    var own = rig.app.own();
    own.wear(GearCheck.Place.WEAPON, new Item(BOW));
    own.wear(GearCheck.Place.BODY, new Item(chest("Old Coat", "+22 to Dexterity")));
    String strong = chest("New Coat", "+22 to Strength", "+60 to maximum Life").replace("148", "160");
    String quick = chest("Quick Coat", "+22 to Dexterity", "+60 to maximum Life").replace("148", "160");

    values(rig, "Level=20;Str=30;Dex=61;Int=15;ReqDex=40;Spirit=60;SpiritUnreserved=10");
    same(List.of("! Danach hast du 39 Geschick. Waffe „Gale Arch“ braucht 40 und wirkt dann nicht mehr. Ausgleichen kannst du das mit einem Attribute-Punkt im Passivbaum."), effects(rig, GearCheck.Place.BODY, strong), "Der Tausch nimmt der Waffe das Geschick");
    // Ein freier Platz für eine Rune gleicht es auch aus, im neuen Teil aber erst, wenn es angelegt ist.
    String open = strong.replace("Requires", "Sockets: S \n--------\nRequires");
    same(List.of("! Danach hast du 39 Geschick. Waffe „Gale Arch“ braucht 40 und wirkt dann nicht mehr. Ausgleichen kannst du das mit einem Attribute-Punkt im Passivbaum oder einer Lesser Adept Rune im neuen Teil."), effects(rig, GearCheck.Place.BODY, open), "Oder mit einer Rune");
    same(List.of("! Zum Tragen brauchst du 40 Geschick. Ohne das alte Teil hast du 39. Ausgleichen kannst du das mit einem Attribute-Punkt im Passivbaum."), effects(rig, GearCheck.Place.BODY, quick.replace("21 Dex", "40 Dex").replace("Requires", "Sockets: S \n--------\nRequires")), "Im neuen Teil hilft sie noch nicht");
    same(List.of(), effects(rig, GearCheck.Place.BODY, quick), "Gleich viel Geschick: keine Warnung");
    rig.app.showItem(Copied.of(strong));
    rig.has(true, "Danach hast du 39 Geschick.");
    rig.has(true, "Teils besser, teils schlechter als dein jetziges Teil:");
    rig.has(true, "Geschick 0 statt 22");
    rig.app.showItem(Copied.of(quick));
    rig.has(true, "Besser als dein jetziges Teil:");
    rig.has(false, "Danach hast du");

    same(List.of("! Zum Tragen brauchst du 40 Geschick. Ohne das alte Teil hast du 39. Ausgleichen kannst du das mit einem Attribute-Punkt im Passivbaum."), effects(rig, GearCheck.Place.BODY, quick.replace("21 Dex", "40 Dex")), "Das alte Teil zählt nicht mehr, das neue noch nicht");
    same(List.of("! Zum Tragen brauchst du 70 Stärke. So viel hast du laut Spiel gerade nicht."), effects(rig, GearCheck.Place.BODY, quick.replace("21 Dex", "21 Dex, 70 (unmet) Str")), "Das Spiel weiß es am besten");
    values(rig, "Level=20;Dex=61;ReqDex=58");
    same(List.of("! Danach hast du 39 Geschick. Waffe „Gale Arch“ braucht 40 und wirkt dann nicht mehr. Ausgleichen kannst du das mit einem Attribute-Punkt im Passivbaum."), effects(rig, GearCheck.Place.BODY, strong), "Ein Teil geht vor dem Skill");
    values(rig, "Level=20;Dex=75;ReqDex=58");
    same(List.of("! Danach hast du 53 Geschick. Ein Skill oder Support Gem braucht 58 und fällt dann aus. Ausgleichen kannst du das mit einem Attribute-Punkt im Passivbaum."), effects(rig, GearCheck.Place.BODY, strong), "Der höchste Bedarf steckt in keinem Teil");
    values(rig, "Level=20;Dex=30;ReqDex=40");
    same("! Danach hast du 8 Geschick, noch weniger als jetzt. Waffe „Gale Arch“ braucht 40.", effects(rig, GearCheck.Place.BODY, strong).getLast(), "Schon vorher zu wenig");
    values(rig, "Level=12;Dex=61;ReqDex=40");
    same("! Danach hast du etwa 39 Geschick. Waffe „Gale Arch“ braucht 40 und wirkt dann nicht mehr. Ausgleichen kannst du das mit einem Attribute-Punkt im Passivbaum.", effects(rig, GearCheck.Place.BODY, strong).getFirst(), "Eingelesen vor acht Leveln: nur etwa");
    rig.app.settings().forget("werte.Talvi");
    same(List.of("22 Geschick weniger. Waffe „Gale Arch“ braucht 40. Ob es noch reicht, zeigt Taste C."), effects(rig, GearCheck.Place.BODY, strong).stream().filter(t -> !t.startsWith("Zum Tragen")).toList(), "Ohne Zahlen: kein Urteil");

    // Was nach dem Einlesen angelegt wird, zählt mit.
    values(rig, "Level=20;Str=30;Dex=61;ReqDex=40;Spirit=60;SpiritUnreserved=10");
    own.wear(GearCheck.Place.GLOVES, new Item(part("Gloves", "Deft Grip", "Suede Bracers", "Evasion Rating: 20\n--------", "+10 to Dexterity")));
    same(71, own.now("Dex"), "Neue Handschuhe mit 10 Geschick");
    Checks.check(!own.isExact(), "Was vorher dort war, wusste Vadem nicht: ab jetzt nur etwa");
    same(List.of(), effects(rig, GearCheck.Place.BODY, strong), "Damit reicht es");

    // Spirit
    String calm = part("Amulets", "Calm Charm", "Azure Amulet", "", "+30 to Spirit");
    String plain = part("Amulets", "Plain Charm", "Azure Amulet", "", "+30 to maximum Life");
    own.wear(GearCheck.Place.AMULET, new Item(calm));
    values(rig, "Level=20;Dex=61;Spirit=60;SpiritUnreserved=10");
    same(List.of("! Danach fehlen dir 20 Spirit. Ein dauerhafter Skill geht dann aus."), effects(rig, GearCheck.Place.AMULET, plain), "Spirit reicht nicht mehr");
    values(rig, "Level=20;Dex=61;Spirit=60;SpiritUnreserved=30");
    same(List.of(), effects(rig, GearCheck.Place.AMULET, plain), "Es war genug frei");
    rig.app.settings().forget("werte.Talvi");
    same(List.of("30 Spirit weniger. Braucht ein dauerhafter Skill davon etwas, geht er aus."), effects(rig, GearCheck.Place.AMULET, plain), "Unbekannt ist nicht null");

    // Level, Charms
    same("! Ab Level 45 tragbar, du bist 20.", effects(rig, GearCheck.Place.AMULET, calm.replace("Item Level", "Requires: Level 45\n--------\nItem Level")).getFirst(), "Noch nicht tragbar steht vorn");
    own.wear(GearCheck.Place.BELT, new Item(part("Belts", "Wide Strap", "Rawhide Belt", "", "Has 3 Charm Slots (implicit)")));
    same(List.of("1 Platz für Charms statt 3."), effects(rig, GearCheck.Place.BELT, part("Belts", "Thin Strap", "Rawhide Belt", "", "Has 1 Charm Slot (implicit)", "+80 to maximum Life")), "Weniger Plätze für Charms");

    // Angelegt, aber ohne Wirkung
    rig.app.showItem(Copied.of(BOW.replace("Rarity: Rare\n", "Rarity: Rare\nYou cannot use this item. Its stats will be ignored\n--------\n").replace("40 Dex", "40 (unmet) Dex")));
    rig.has(true, "Du trägst es, aber es wirkt gerade nicht. Es fehlt: Geschick.");
    rig.has(true, "Das trägst du gerade.");
    rig.has(false, "Grundtyp");

    // Resistenzen: nur, wenn etwas unter das Nötige fällt
    for (var place : List.of(GearCheck.Place.HELMET, GearCheck.Place.BOOTS, GearCheck.Place.OFFHAND)) rig.app.settings().set("teil.Talvi." + place.name().toLowerCase(), "nichts");
    own.wear(GearCheck.Place.RING, new Item(part("Rings", "Ember Loop", "Ruby Ring", "", "+70% to Fire Resistance")));
    own.wear(GearCheck.Place.RING2, new Item(part("Rings", "Frost Loop", "Sapphire Ring", "", "+70% to Cold Resistance")));
    int wanted = rig.app.advice().wantedResistance();
    var fire = effects(rig, GearCheck.Place.RING, part("Rings", "Life Loop", "Iron Ring", "", "+50 to maximum Life"));
    Checks.check(fire.size() == 1 && fire.getFirst().startsWith("Feuer-Resistenz danach etwa ") && fire.getFirst().endsWith("Gut sind hier " + wanted + " %."), "Feuer fällt unter das Nötige: " + fire);
    rig.app.showItem(Copied.of(part("Rings", "Better Frost", "Sapphire Ring", "", "+70% to Cold Resistance", "+50 to maximum Life")));
    rig.has(false, "-Resistenz danach");
  }

  // ---------- Zwei Waffen ----------

  private static void hands(Rig rig) throws Exception {
    rig.app.allowUpdates(false);
    rig.app.allowItems(true);
    rig.zone("G1_1", 1, 5);
    rig.line(": Talvi (Ranger) is now level 20");
    var own = rig.app.own();
    String first = part("Daggers", "First Fang", "Glass Shank", "Physical Damage: 20-20\nAttacks per Second: 1.00\n--------");
    own.wear(GearCheck.Place.WEAPON, new Item(first));
    own.wear(GearCheck.Place.OFFHAND, new Item(first.replace("First", "Second").replace("20-20", "10-10")));
    rig.app.showItem(Copied.of(first.replace("First", "Third").replace("20-20", "15-15")));
    rig.has(true, "Schaden 15 statt 20 (-25 %)");
    rig.has(true, "Schaden 15 statt 10 (+50 %)");
    rig.has(true, "Trage ich, erste Hand");
    rig.click("Trage ich, zweite Hand");
    same("Third Fang", own.worn(GearCheck.Place.OFFHAND).name(), "Der bessere Dolch ersetzt den schwächeren");
    same("First Fang", own.worn(GearCheck.Place.WEAPON).name(), "Der andere bleibt");
    rig.app.showItem(Copied.of(part("Quarterstaves", "Long Reach", "Wrapped Quarterstaff", "Physical Damage: 40-40\nAttacks per Second: 1.00\n--------")));
    rig.has(true, "Deine Waffe fällt weg: Third Fang.");
    rig.has(false, "eine Hand frei");
  }
}
