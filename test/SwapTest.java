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
        rings(new Rig(folder.resolve("daten3"), folder.resolve("Client3.txt"), true));
        blocked(new Rig(folder.resolve("daten4"), folder.resolve("Client4.txt"), true));
        chain(new Rig(folder.resolve("folge"), folder.resolve("folge.txt"), true));
        shields(new Rig(folder.resolve("schild"), folder.resolve("schild.txt"), true));
        contradictions(folder);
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
    same("Waffen-DPS 18 statt 15 (+20 %)", GearCheck.compare(swords, great).getFirst().text(), "Zwei Waffen schlagen abwechselnd zu");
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
    same(List.of("! Danach hast du 39 Geschick. Waffe „Gale Arch“ braucht 40 und wirkt dann nicht mehr. Ein Skill oder Support Gem braucht sogar 58."), effects(rig, GearCheck.Place.BODY, strong), "Für die Waffe reicht ein Punkt, für den Skill nicht");
    values(rig, "Level=20;Dex=75;ReqDex=58");
    same(List.of("! Danach hast du 53 Geschick. Ein Skill oder Support Gem braucht 58 und fällt dann aus. Ausgleichen kannst du das mit einem Attribute-Punkt im Passivbaum."), effects(rig, GearCheck.Place.BODY, strong), "Der höchste Bedarf steckt in keinem Teil");
    values(rig, "Level=20;Dex=30;ReqDex=40");
    same(List.of("! Ohne das alte Teil hast du 8 Geschick. Das neue Teil braucht 21, Waffe „Gale Arch“ 40. Hol dir zuerst 32 Geschick."), effects(rig, GearCheck.Place.BODY, strong), "Schon vorher zu wenig, und das neue Teil geht auch nicht");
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
    rig.has(true, "Ring rechts tauschen.");
    rig.has(true, "Ring links: Feuer-Resistenz danach");
    rig.has(false, "Ring rechts: Feuer-Resistenz danach");
  }

  private static Rig start(Rig rig, String values) throws Exception {
    rig.app.allowUpdates(false);
    rig.app.allowItems(true);
    rig.zone("G1_1", 1, 5);
    rig.line(": Talvi (Ranger) is now level 20");
    rig.app.own().wear(GearCheck.Place.WEAPON, new Item(BOW));
    if (!values.isEmpty()) values(rig, values);
    return rig;
  }

  private static String ring(String name, String... lines) {
    return part("Rings", name, "Iron Ring", "", lines);
  }

  private static List<String> shown(Rig rig, String text) {
    rig.app.showItem(Copied.of(text));
    return rig.texts().stream().filter(t -> t.contains("Danach hast du") || t.contains("tauschen.") || t.contains("ist frei.")).toList();
  }

  // ---------- Zwei Plätze für dasselbe Teil ----------

  private static void rings(Rig rig) throws Exception {
    System.out.println("-- Ringe: Die Folge gehört zu ihrem Platz");
    start(rig, "");
    var own = rig.app.own();
    String deft = ring("Deft Loop", "+22 to Dexterity");
    String calm = ring("Calm Loop", "+15 to maximum Life");
    String fresh = ring("New Loop", "+60 to maximum Life");
    String fails = "Danach hast du 39 Geschick. Waffe „Gale Arch“ braucht 40 und wirkt dann nicht mehr.";
    String remedy = " Ausgleichen kannst du das mit einem Attribute-Punkt im Passivbaum.";
    own.wear(GearCheck.Place.RING, new Item(deft));
    own.wear(GearCheck.Place.RING2, new Item(calm));
    values(rig, "Level=20;Dex=61;ReqDex=40");
    same(List.of("Ring rechts tauschen.", "Ring links: " + fails), shown(rig, fresh), "Links fiele der Bogen aus");
    rig.has(true, "Trage ich, links");
    rig.has(true, "Trage ich, rechts");
    Shots.save(Shots.shot(rig.app, false), "ring-seite");
    own.wear(GearCheck.Place.RING, new Item(calm));
    own.wear(GearCheck.Place.RING2, new Item(deft));
    values(rig, "Level=20;Dex=61;ReqDex=40");
    same(List.of("Ring links tauschen.", "Ring rechts: " + fails), shown(rig, fresh), "Und umgekehrt");
    rig.app.settings().set("teil.Talvi.ring", "nichts");
    same(List.of("Ring links ist frei.", "Ring rechts: " + fails), shown(rig, fresh), "Links trägt er nichts");
    own.wear(GearCheck.Place.RING, null);
    values(rig, "Level=20;Dex=61;ReqDex=40");
    same(List.of("Ring rechts: " + fails + remedy), shown(rig, fresh), "Was links steckt, weiß Vadem nicht. Dann rät es dort auch nicht dazu");
    own.wear(GearCheck.Place.RING, new Item(deft));
    values(rig, "Level=20;Dex=61;ReqDex=40");
    same(List.of(fails + remedy), shown(rig, fresh), "An beiden dasselbe: einmal sagen");
    own.wear(GearCheck.Place.RING, new Item(deft.replace("22", "25")));
    values(rig, "Level=20;Dex=61;ReqDex=40");
    same(2, shown(rig, fresh).size(), "An beiden verschieden: jeder Platz für sich");
    own.wear(GearCheck.Place.RING, new Item(calm));
    own.wear(GearCheck.Place.RING2, new Item(calm.replace("Calm", "Other")));
    values(rig, "Level=20;Dex=61;ReqDex=40");
    same(List.of(), shown(rig, fresh), "An beiden ungefährlich: nichts davon");
    own.wear(GearCheck.Place.RING3, new Item(deft));
    values(rig, "Level=20;Dex=61;ReqDex=40");
    same(List.of("Dritter Ring: " + fails + remedy), shown(rig, fresh), "Der dritte Ring, zwei andere gehen");
    own.wear(GearCheck.Place.RING2, new Item(deft));
    values(rig, "Level=20;Dex=61;ReqDex=40");
    same(List.of("Ring links tauschen.", "Ring rechts: " + fails, "Dritter Ring: " + fails), shown(rig, fresh), "Nur einer geht");
    rig.click("Trage ich, rechts");
    same("New Loop", own.worn(GearCheck.Place.RING2).name(), "Wer trotzdem rechts tauscht, kann das festhalten");
    same(39, own.now("Dex"), "Und Vadem rechnet damit weiter");
  }

  // ---------- Das neue Teil selbst ist noch nicht tragbar ----------

  private static void blocked(Rig rig) throws Exception {
    System.out.println("-- Neue Brust und Bogen brauchen beide mehr, als ohne die alte da ist");
    start(rig, "");
    rig.app.own().wear(GearCheck.Place.BODY, new Item(chest("Old Coat", "+22 to Dexterity")));
    String next = chest("New Coat", "+22 to Strength", "+60 to maximum Life").replace("21 Dex", "40 Dex").replace("Requires", "Sockets: S \n--------\nRequires");
    values(rig, "Level=20;Str=30;Dex=61;Int=15;ReqDex=40");
    same(List.of("! Ohne das alte Teil hast du 39 Geschick. Das neue Teil braucht 40, Waffe „Gale Arch“ auch. Hol dir zuerst 1 Geschick, zum Beispiel mit einem Attribute-Punkt im Passivbaum."), effects(rig, GearCheck.Place.BODY, next), "Eine Warnung für beides, ohne Rune im neuen Teil");
    rig.app.showItem(Copied.of(next));
    rig.has(false, "Adept Rune");
    rig.has(true, "Vor dem Tausch hast du 61 Geschick.");
    Shots.save(Shots.shot(rig.app, false), "brust-zuerst");
    // Ein anderes Teil mit freiem Platz trägt er schon. Dort hilft die Rune sofort.
    rig.app.own().wear(GearCheck.Place.GLOVES, new Item(part("Gloves", "Plain Grip", "Suede Bracers", "Evasion Rating: 20\n--------\nSockets: S \n--------", "+10 to maximum Life")));
    values(rig, "Level=20;Str=30;Dex=61;Int=15;ReqDex=40");
    same("! Ohne das alte Teil hast du 39 Geschick. Das neue Teil braucht 40, Waffe „Gale Arch“ auch. Hol dir zuerst 1 Geschick, zum Beispiel mit einem Attribute-Punkt im Passivbaum oder einer Lesser Adept Rune im freien Platz (Handschuhe).", effects(rig, GearCheck.Place.BODY, next).getFirst(), "In den Handschuhen schon");
    rig.app.own().wear(GearCheck.Place.GLOVES, null);
    values(rig, "Level=20;Str=30;Dex=61;Int=15;ReqDex=52");
    same("! Ohne das alte Teil hast du 39 Geschick. Das neue Teil braucht 40, ein Skill oder Support Gem 52. Hol dir zuerst 13 Geschick, zum Beispiel mit 3 Attribute-Punkten im Passivbaum.", effects(rig, GearCheck.Place.BODY, next).getFirst(), "Es zählt, was für alles reicht");
    // Fehlt dem neuen Teil etwas ganz anderes, hilft die Rune darin auch noch nicht.
    values(rig, "Level=20;Str=30;Dex=61;Int=15;ReqDex=40");
    for (String no : List.of(next.replace("40 Dex", "21 Dex, 35 (unmet) Str"), next.replace("Level 11, 40 Dex", "Level 30, 21 Dex"))) {
      var all = String.join(" ", effects(rig, GearCheck.Place.BODY, no));
      Checks.check(all.contains("Danach hast du 39 Geschick.") && !all.contains("Rune"), "Noch nicht tragbar, keine Rune darin: " + all);
    }
    Checks.check(effects(rig, GearCheck.Place.BODY, next.replace("40 Dex", "21 Dex")).getFirst().endsWith("oder einer Lesser Adept Rune im neuen Teil."), "Ab 21 Geschick ist sie tragbar, und die Rune darin hilft dem Bogen");
  }

  // ---------- Werte und Teile passen nicht zusammen ----------

  private static void contradictions(Path folder) throws Exception {
    System.out.println("-- Der eingelesene Wert ist kleiner als das, was ein Teil davon gibt");
    String clash = "Was Vadem sich von deinen Werten und Teilen gemerkt hat, passt nicht zusammen.";
    String next = chest("New Coat", "+20 to maximum Life").replace("21 Dex", "10 Dex");
    for (boolean other : List.of(false, true)) for (String slots : List.of("", "Fehlt", "Alles")) {
      String fall = (other ? "mit" : "ohne") + " Bogen, Ausrüstung im Code: " + (slots.isEmpty() ? "gar nicht" : slots.equals("Fehlt") ? "ohne Brust" : "vollständig");
      var rig = new Rig(Files.createTempDirectory("stand"), Files.createTempDirectory("log").resolve("Client.txt"), true);
      rig.app.allowUpdates(false);
      rig.app.allowItems(true);
      rig.zone("G1_1", 1, 5);
      rig.line(": Talvi (Ranger) is now level 20");
      if (other) rig.app.own().wear(GearCheck.Place.WEAPON, new Item(BOW));
      rig.app.own().wear(GearCheck.Place.BODY, new Item(chest("Old Coat", "+22 to Dexterity")));
      boolean isWhole = slots.equals("Alles");
      String items = slots.isEmpty() ? "" : "<Items activeItemSet=\"1\"><Item id=\"1\">" + chest(isWhole ? "Own Coat" : "Unused Coat", isWhole ? "+12 to Dexterity" : "+9 to maximum Life") + "</Item><ItemSet id=\"1\">" + (isWhole ? "<Slot name=\"Body Armour\" itemId=\"1\"/>" : "") + "</ItemSet></Items>";
      var code = Snapshot.parse("<PathOfBuilding2><Build className=\"Ranger\" level=\"20\"><PlayerStat stat=\"Dex\" value=\"15\"/><PlayerStat stat=\"FireResist\" value=\"0\"/><PlayerStat stat=\"ColdResist\" value=\"0\"/><PlayerStat stat=\"LightningResist\" value=\"0\"/></Build>" + items + "</PathOfBuilding2>", rig.app.gearCheck().bases());
      var importer = rig.app.importer();
      importer.take(importer.plan(code, true), "Probe");
      same(isWhole ? "Own Coat" : "Old Coat", rig.app.own().worn(GearCheck.Place.BODY).name(), "Gemerkt bleibt, " + fall);
      rig.app.showItem(Copied.of(next));
      rig.has(!isWhole, clash);
      Checks.check(rig.texts().stream().noneMatch(t -> t.contains("-7") || t.contains("−7") || t.contains("braucht 0") || t.contains("Du hast 15") || t.contains("Vor dem Tausch hast du")) || isWhole, "Keine erfundene Zahl, " + fall);
      rig.has(true, "Trage ich");
      rig.app.showItem(Copied.of(chest("Third Coat", "+30 to maximum Life")));
      rig.has(true, "Third Coat");
      rig.click("Trage ich");
      same("Third Coat", rig.app.own().worn(GearCheck.Place.BODY).name(), "Und es geht weiter, " + fall);
    }
  }

  private static void chain(Rig rig) throws Exception {
    start(rig, "");
    var own = rig.app.own();
    var vest = new Item(chest("Relay", "+18 to Strength", "+30 to Spirit", "+70% to Fire Resistance").replace("21 Dex", "40 Dex"));
    own.wear(GearCheck.Place.WEAPON, new Item(BOW.replace("40 Dex", "40 Str")));
    own.wear(GearCheck.Place.BODY, vest);
    own.wear(GearCheck.Place.RING, new Item(ring("Deft Loop", "+22 to Dexterity")));
    own.wear(GearCheck.Place.RING2, new Item(ring("Quiet Loop", "+15 to maximum Life")));
    rig.app.settings().set("gems.Talvi", "Lightning Arrow>");
    String values = "Level=20;Dex=61;Str=50;Spirit=60;SpiritUnreserved=10;ReqStr=45";
    values(rig, values);
    String fresh = ring("New Loop", "+60 to maximum Life");
    var left = effects(rig, GearCheck.Place.RING, fresh);
    Checks.check(left.getFirst().contains("Relay") && left.get(1).contains("Gale Arch") && left.get(1).contains("32 statt 40 Stärke"), "Die erste fehlende Voraussetzung steht vor ihren Folgen: " + left);
    for (String part : List.of("20 Spirit", "70 Prozentpunkte Feuer", "Lightning Arrow braucht Bow", "braucht 45 Stärke", "Beute und Truhe"))
      same(1L, left.stream().filter(s -> s.contains(part)).count(), "Einmal je Ausfall: " + part);
    same(List.of(), effects(rig, GearCheck.Place.RING2, fresh), "Am anderen Finger bleibt alles aktiv");
    same(List.of(), effects(rig, GearCheck.Place.RING, fresh + "+1 to Dexterity\n"), "Genau an der Schwelle");
    same(50, own.now("Str"), "Vorschau verändert keine Werte");
    String dependent = ring("Heavy Loop", "+30 to Spirit", "+70% to Fire Resistance").replace("Item Level", "Requires: Level 10, 40 Str\n--------\nItem Level");
    var broken = effects(rig, GearCheck.Place.RING, dependent);
    Checks.check(broken.stream().anyMatch(s -> s.contains("Fund selbst fehlen dann 8 Stärke")) && broken.stream().anyMatch(s -> s.contains("20 Spirit"))
        && broken.stream().anyMatch(s -> s.contains("70 Prozentpunkte Feuer")), "Ein ausgefallener Fund rettet weder Spirit noch Resistenz: " + broken);
    rig.app.showItem(Copied.of(fresh));
    rig.has(true, "Ring rechts tauschen.");
    rig.has(true, "Gale Arch");
    rig.has(true, "20 Spirit");
    rig.has(false, "Beute und Truhe");
    Shots.save(Shots.shot(rig.app, false), "ring-folgen");
    rig.click("Weitere Folgen und Alternativen");
    rig.has(true, "Beute und Truhe");
    rig.has(true, "Lightning Arrow braucht Bow");
    rig.has(true, "70 Prozentpunkte Feuer");
    rig.click("Weniger anzeigen");
    rig.has(false, "Beute und Truhe");
    own.wear(GearCheck.Place.RING2, new Item(ring("Life Loop", "+120 to maximum Life")));
    values(rig, values);
    rig.app.showItem(Copied.of(fresh));
    rig.has(false, "Ring rechts tauschen.");
    rig.has(true, "Behalte dein jetziges Teil.");
    own.wear(GearCheck.Place.WEAPON2, new Item(BOW));
    values(rig, values);
    Checks.check(effects(rig, GearCheck.Place.RING, fresh).stream().noneMatch(s -> s.contains("Lightning Arrow")), "Die freigegebene Reserve bleibt verfügbar");
    values(rig, values.replace("Str=50", "Str=5"));
    var unsure = effects(rig, GearCheck.Place.RING, fresh);
    Checks.check(unsure.stream().noneMatch(s -> s.contains("Gale Arch") || s.contains("-13")) && unsure.stream().anyMatch(s -> s.contains("weitere 18 Stärke")), "Keine Rechnung aus einem widersprüchlichen Folgewert");
    var advice = rig.app.advice();
    String armour = advice.armourQuality(GearCheck.Place.BODY, vest);
    Checks.check(armour.contains("Armourer’s Scrap") && armour.contains("verloren") && armour.contains("Smithing Tools"), "Material, Verbrauch und Zugang");
    for (String change : List.of("Corrupted", "Mirrored", "Quality: +20%"))
      same("", advice.armourQuality(GearCheck.Place.BODY, new Item(vest.text() + "\n" + change + "\n")), "Kein Qualitätstipp bei " + change);
    rig.app.remember("werkbank");
    Checks.check(!advice.armourQuality(GearCheck.Place.BODY, vest).contains("Smithing Tools"), "Kein Umweg, wenn die Werkbank schon funktioniert");
  }

  private static void shields(Rig rig) throws Exception {
    start(rig, "");
    var own = rig.app.own();
    String maul = part("Two Hand Maces", "Heavy Swing", "Felled Greatclub", "Physical Damage: 10-20\nAttacks per Second: 1.10\n--------");
    for (var hand : List.of(GearCheck.Place.WEAPON, GearCheck.Place.WEAPON2, GearCheck.Place.WEAPON3)) {
      own.wear(hand, new Item(GearTest.CLUB));
      own.wear(hand.otherHand(), new Item(GearTest.SHIELD));
      same(1L, effects(rig, hand, maul).stream().filter(s -> s.contains("18 Prozentpunkte Feuer")).count(), "Verdrängter Schild in " + hand.title);
    }
    rig.line("Successfully allocated passive skill id: passive_keystone_giants_blood, name: Giant's Blood");
    for (var hand : List.of(GearCheck.Place.WEAPON, GearCheck.Place.WEAPON2, GearCheck.Place.WEAPON3))
      same(List.of(), effects(rig, hand, maul), "Der Schild bleibt in " + hand.title);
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
    rig.has(true, "Waffen-DPS 15 statt 20 (-25 %)");
    rig.has(true, "Waffen-DPS 15 statt 10 (+50 %)");
    rig.has(true, "Trage ich, erste Hand");
    rig.click("Trage ich, zweite Hand");
    same("Third Fang", own.worn(GearCheck.Place.OFFHAND).name(), "Der bessere Dolch ersetzt den schwächeren");
    same("First Fang", own.worn(GearCheck.Place.WEAPON).name(), "Der andere bleibt");
    rig.app.showItem(Copied.of(part("Quarterstaves", "Long Reach", "Wrapped Quarterstaff", "Physical Damage: 40-40\nAttacks per Second: 1.00\n--------")));
    rig.has(true, "Deine Waffe fällt weg: Third Fang.");
    rig.has(false, "eine Hand frei");
  }
}
