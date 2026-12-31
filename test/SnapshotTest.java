package vadem;

import java.awt.EventQueue;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.zip.DeflaterOutputStream;

/** Der Charakter aus Path of Building: lesen, zeigen, übernehmen. Dazu die Ansagen der Bosse und der erste Name. */
public class SnapshotTest {
  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    Files.createDirectories(Shots.OUT);
    var folder = Files.createTempDirectory("snapshot");
    EventQueue.invokeAndWait(() -> {
      try {
        reading();
        broken();
        damaged();
        taking(folder);
        older(folder);
        words(folder);
        nameless(folder);
        skills(folder);
        beside(folder);
        values(folder);
        sets(folder);
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });
    System.out.println("Alles stimmt");
    System.exit(0);
  }

  private static String code() throws Exception {
    return pack(Files.readString(Path.of("test/charakter.xml")));
  }

  private static String pack(String xml) throws Exception {
    var out = new ByteArrayOutputStream();
    try (var zip = new DeflaterOutputStream(out)) {
      zip.write(xml.getBytes(StandardCharsets.UTF_8));
    }
    return Base64.getUrlEncoder().encodeToString(out.toByteArray());
  }

  /** Derselbe Charakter, wie ihn Path of Building mit seinen Zahlen schreibt. */
  private static String computed(int level, int life, int fire, String config) throws Exception {
    var stats = new StringBuilder();
    for (String stat : List.of("Life=" + life, "TotalDPS=412.5678", "CombinedDPS=412.5678", "Mana=96", "Spirit=30", "SpiritUnreserved=-5", "Evasion=147", "Str=11", "Dex=61", "Int=12", "ReqStr=18", "ReqDex=40",
        "FireResist=" + fire, "ColdResist=-41", "LightningResist=75", "ChaosResist=0", "TotalEHP=inf")) stats.append("<PlayerStat stat=\"").append(stat.replace("=", "\" value=\"")).append("\"/>\n");
    return Files.readString(Path.of("test/charakter.xml")).replace("level=\"14\"", "level=\"" + level + "\"").replaceFirst("\\t</Build>", java.util.regex.Matcher.quoteReplacement(stats + "\t</Build>")).replace("<Config/>", config);
  }

  /** Path of Building schreibt mit, was es ausgerechnet hat. Vadem zeigt es und rechnet damit weiter. */
  private static void values(Path folder) throws Exception {
    System.out.println("-- Von Path of Building gerechnet");
    var bases = bases();
    Checks.check(Snapshot.read(code(), bases).values().isEmpty(), "Ohne Zahlen im Code gibt es keine");
    var one = Snapshot.parse(computed(14, 205, -20, "<Config/>"), bases).values();
    same(205, one.get("Life"), "Leben");
    same("Rapid Shot", Snapshot.selected(one), "PoB nennt den gewählten Skill");
    String raw = computed(14, 205, -20, "<Config/>").replace("</Build>", """
        <FullDPSSkill stat="Rapid Shot" value="259.55"/>
        <FullDPSSkill stat="Rapid Shot" value="12"/>
        <FullDPSSkill stat="Other" value="inf"/>
        </Build>""");
    var xml = folder.resolve("Beispiel.xml");
    Files.writeString(xml, raw);
    var file = Snapshot.file(xml);
    same(Copied.Kind.CODE, Copied.of(raw).kind(), "Gespeicherter Build auch per Zwischenablage lesbar");
    var stats = Snapshot.read(file.text(), bases).values();
    same(272, stats.get("DPS:Rapid Shot"), "Mehrere Anteile eines Skills");
    same(Snapshot.read(pack(raw), bases).values(), stats, "Datei und Export liefern dieselben Werte");
    Checks.check(!stats.containsKey("DPS:Other"), "Keine unendlichen Beiträge");
    Files.writeString(xml, raw.replace("</PathOfBuilding2>", ""));
    try {
      Snapshot.file(xml);
      throw new AssertionError("Abgebrochene Datei angenommen");
    } catch (java.io.IOException expected) {
      Checks.check(true, "Abgebrochene Speicherung abgelehnt");
    }
    Checks.check(!Snapshot.isCode(raw.replace("<PathOfBuilding2>", "<!DOCTYPE x><PathOfBuilding2>")), "Keine DTD aus der Zwischenablage");
    String config = "<Config activeConfigSet='1'><ConfigSet id='1'><Placeholder name='enemyLevel' number='82'/></ConfigSet></Config>".replace((char)39, '"');
    same(82, Snapshot.parse(computed(14, 205, -20, config), bases).values().get("Gegner"), "PoB-Vorgabe für das Gegnerlevel");
    same(14, Snapshot.parse(computed(14, 205, -20, config.replace("</ConfigSet>", "<Input name=\"enemyLevel\" number=\"14\"/></ConfigSet>")), bases).values().get("Gegner"), "Explizites Gegnerlevel geht vor");
    var before = new java.util.LinkedHashMap<>(Snapshot.parse(computed(14, 205, -20, config.replace("82", "14")), bases).values());
    before.put(Belongings.LEVEL, 14);
    String higher = computed(14, 205, -20, config.replace("82", "14")).replace("412.5678", "520");
    Checks.check(Snapshot.parse(higher, bases).damageChange(before).contains("520 statt 413"), "Gleicher Skill und gleiche Konfiguration vergleichbar");
    same("", Snapshot.parse(higher.replace("mainSocketGroup=\"1\"", "mainSocketGroup=\"2\""), bases).damageChange(before), "Kein Vergleich verschiedener Skills");
    same("", Snapshot.parse(higher.replace("</ConfigSet>", "<Input name=\"enemyIsBoss\" string=\"Boss\"/></ConfigSet>"), bases).damageChange(before), "Kein Vergleich verschiedener Konfigurationen");
    same(413, one.get("TotalDPS"), "Gerundet");
    same(60, one.get(Snapshot.PENALTY), "Ohne Angabe zieht Path of Building ab wie im Endgame");
    Checks.check(!one.containsKey("TotalEHP"), "Unendlich ist keine Zahl");
    same(10, Snapshot.parse(computed(14, 205, -20, "<Config activeConfigSet=\"2\"><ConfigSet id=\"1\"><Input name=\"resistancePenalty\" number=\"-30\"/></ConfigSet><ConfigSet id=\"2\"><Input number=\"-10\" name=\"resistancePenalty\"/></ConfigSet></Config>"), bases).values().get(Snapshot.PENALTY), "Sonst gilt der gewählte Satz");
    var rig = new Rig(folder.resolve("werte"), folder.resolve("werte.txt"), true);
    rig.app.allowUpdates(false);
    rig.zone("G1_4", 5, 5);
    rig.line(": Talvi (Ranger) is now level 14");
    rig.click("Charakter");
    rig.has(false, "Deine Werte");
    take(rig, computed(14, 205, -20, "<Config/>"));
    rig.has(true, "Deine Werte Leben 205");
    rig.has(false, "413 pro Sekunde");
    String[] fire = GearCheck.ELEMENTS[0];
    same(5, rig.app.own().skillLevels().get("Rapid Shot"), "Gem-Stufe der Figur gespeichert");
    same(40, rig.app.advice().resistance(fire), "Im ersten Akt zieht das Spiel nichts ab: 40 statt -20");
    Checks.check(rig.app.advice().resistance(GearCheck.ELEMENTS[2]) >= 75, "An der Grenze weiß man nur, dass es wenigstens so viel ist");
    rig.click("Deine Werte");
    for (String text : List.of("Spirit 30, 5 zu wenig", "Stärke 11, gebraucht werden 18", "Geschick 61", "Berechnet von Path of Building auf Level 14")) rig.has(true, text);
    rig.has(false, "In Klammern");
    rig.has(true, "413 pro Sekunde");
    var target = new Rig(folder.resolve("gegner"), folder.resolve("gegner.txt"), true);
    target.app.allowUpdates(false);
    target.zone("G1_4", 5, 6);
    target.line(": Tilda (Ranger) is now level 14");
    target.app.importer().take(target.app.importer().plan(Snapshot.parse(computed(14, 205, -20, config), bases), true), "");
    target.app.guideWindow().show(GuideWindow.Tab.HERO, "werte");
    target.has(true, "PoB rechnet gegen Level 82");
    target.has(false, "413 pro Sekunde");
    var fileRig = new Rig(folder.resolve("datei"), folder.resolve("datei.txt"), true);
    fileRig.app.allowUpdates(false);
    fileRig.zone("G1_4", 5, 6);
    fileRig.line(": Talvi (Ranger) is now level 14");
    Files.writeString(xml, raw);
    fileRig.app.guideWindow().showBuildFile(xml);
    fileRig.has(true, "Gespeicherte PoB-Datei");
    Checks.check(!fileRig.app.own().knowsAnyPiece(), "Vorschau verändert keine Ausrüstung");
    fileRig.click("Für Talvi übernehmen");
    fileRig.app.guideWindow().show(GuideWindow.Tab.HERO, GuideWindow.IMPORT);
    fileRig.click("Dieselbe Datei neu lesen");
    fileRig.has(true, "Unveränderte Datei");
    fileRig.click("Verwerfen");
    Files.writeString(xml, raw.replace("412.5678", "512"));
    fileRig.click("Dieselbe Datei neu lesen");
    fileRig.has(false, "Unveränderte Datei");
    fileRig.click("Verwerfen");
    same(413, fileRig.app.own().values().get("TotalDPS"), "Verwerfen behält den letzten bestätigten Stand");
    Files.writeString(xml, "<PathOfBuilding2>");
    fileRig.click("Dieselbe Datei neu lesen");
    fileRig.has(true, "Wähle einen lokal gespeicherten PoB2-Build");
    fileRig.app.guideWindow().show(GuideWindow.Tab.HERO, "werte");
    fileRig.has(true, "272 pro Sekunde");
    fileRig.app.own().wear(GearCheck.Place.WEAPON, new Item(GearTest.BOW));
    fileRig.has(true, "passt nicht sicher zur letzten Rechnung");
    fileRig.has(false, "272 pro Sekunde");
    fileRig.has(false, "413 pro Sekunde");
    Checks.check(fileRig.app.advice().conflicts().containsKey("Rapid Shot"), "Crossbow-Skill an Bow erkannt");
    fileRig.app.own().wear(GearCheck.Place.WEAPON2, new Item(GearTest.CROSSBOW));
    Checks.check(fileRig.app.advice().conflicts().containsKey("Rapid Shot") && new BuildAnalysis(fileRig.app).hand(fileRig.app) == null,
        "Der gesperrte zweite Satz reicht für Rapid Shot nicht aus");
    fileRig.app.own().wear(GearCheck.Place.WEAPON3, new Item(GearTest.CROSSBOW));
    Checks.check(fileRig.app.advice().conflicts().isEmpty() && new BuildAnalysis(fileRig.app).hand(fileRig.app) == GearCheck.Place.WEAPON3,
        "Die freigegebene Reserve verhindert einen falschen Alarm");
    rig.app.own().wear(GearCheck.Place.RING, new Item("Item Class: Rings\nRarity: Magic\nRuby Ring\n--------\n+20% to Fire Resistance\n"));
    int with = rig.app.advice().resistance(fire);
    rig.app.own().wear(GearCheck.Place.RING, new Item("Item Class: Rings\nRarity: Magic\nRuby Ring\n--------\n+30% to Fire Resistance\n"));
    same(with + 10, rig.app.advice().resistance(fire), "Ein neuer Ring zählt gleich mit");
    rig.app.allowItems(true);
    rig.app.showItem(Copied.of(GearTest.BOOTS));
    rig.has(true, "Du hast 61 Geschick.");
    rig.has(false, "Requires: Level 0");
    rig.app.showItem(Copied.of(GearTest.CROSSBOW));
    rig.has(true, "Deine Werte zeigt Taste C.");
    rig.line(": Talvi (Ranger) is now level 16");
    take(rig, computed(16, 1260, 10, "<Config/>"));
    rig.click("Deine Werte");
    rig.has(true, "1.260 (+1.055)");
    rig.has(true, "Unterschied zu Level 14");
    rig.has(true, "voll, 75 %");
    Shots.save(Shots.shot(rig.app, false), "werte");
    rig.app.importer().undo();
    same(205, rig.app.own().values().get("Life"), "Zurücknehmen bringt auch die alten Zahlen wieder");
  }

  /** Seit 1.0 gibt es drei Waffensätze, manche Figuren haben einen dritten Ring, und ein Belt kann drei Charms tragen. */
  private static void sets(Path folder) throws Exception {
    var bases = bases();
    String xml = Files.readString(Path.of("test/charakter.xml"));
    String id = java.util.regex.Pattern.compile("<Slot\\b[^>]*name=\"Weapon 1\"[^>]*>").matcher(xml).results().findFirst().orElseThrow().group().replaceAll("(?s).*itemId=\"(\\d+)\".*", "$1");
    String slot = "<Slot name=\"%s\" itemId=\"%s\"/>";
    for (String other : List.of("Weapon 1 Swap", "Weapon 1 Set 3")) {
      var moved = Snapshot.parse(xml.replaceAll("<Slot\\b[^>]*name=\"Weapon 1\"[^>]*/>", slot.formatted("Weapon 1", 0) + slot.formatted(other, id)), bases);
      var physical = Snapshot.SLOTS.get(other);
      Checks.check(moved.gear().get(physical) != null && !moved.empty().contains(physical)
          && moved.empty().contains(GearCheck.Place.WEAPON) && !moved.gear().containsKey(GearCheck.Place.WEAPON),
          "Die einzige Waffe bleibt in „" + other + "“ und der erste Satz leer");
    }
    String staff = "<Item id=\"901\">\nRarity: RARE\nLong Reach\nWrapped Quarterstaff\nItem Level: 12\nQuality: 0\nImplicits: 0\n</Item><Item id=\"902\">\nRarity: RARE\nOdd Loop\nIron Ring\nItem Level: 12\nImplicits: 0\n+31% to Fire Resistance\n</Item>";
    String more = xml.replaceFirst("<Item id=", java.util.regex.Matcher.quoteReplacement(staff) + "<Item id=").replaceFirst("(<Slot\\b)", java.util.regex.Matcher.quoteReplacement(slot.formatted("Weapon 1 Swap", 901) + slot.formatted("Ring 3", 902)) + "$1");
    var both = Snapshot.parse(more, bases);
    same("Long Reach", both.gear().get(GearCheck.Place.WEAPON2).name(), "Waffe im zweiten Satz");
    var rig = start(folder, "saetze");
    var app = rig.app;
    int before = app.advice().resistance(GearCheck.ELEMENTS[0]);
    app.importer().take(app.importer().plan(both, true), "");
    same("Odd Loop", app.own().worn(GearCheck.Place.RING3).name(), "Dritter Ring");
    app.importer().undo();
    app.importer().take(app.importer().plan(Snapshot.parse(xml, bases), true), "");
    int without = app.advice().resistance(GearCheck.ELEMENTS[0]);
    app.importer().take(app.importer().plan(both, true), "");
    same(31, app.advice().resistance(GearCheck.ELEMENTS[0]) - without, "Er zählt bei den Resistenzen mit");
    same(List.of(), app.advice().barePlaces().stream().filter(p -> !p.isUsual()).toList(), "Plätze, die nicht jeder hat, gelten nie als leer");
    app.allowItems(true);
    app.showItem(Copied.of("Item Class: Quarterstaves\nRarity: Magic\nWrapped Quarterstaff\n--------\nPhysical Damage: 90-90\nAttacks per Second: 1.40\n--------\nItem Level: 14\n"));
    rig.has(false, "Andere Waffenart");
    rig.has(true, "Trage ich");
    rig.click("Trage ich");
    same(90 * 1.4, app.own().worn(GearCheck.Place.WEAPON2).damage(), "Ein neuer Quarterstaff kommt in den zweiten Satz");
    Checks.check(app.own().worn(GearCheck.Place.WEAPON).name().contains("Crossbow") || app.own().worn(GearCheck.Place.WEAPON).baseLine().contains("Crossbow"), "Die Armbrust bleibt");
    rig.click("Charakter");
    rig.click("Ausrüstung");
    rig.has(true, "Waffe in Satz II");
    app.importer().take(app.importer().plan(Snapshot.parse(xml, bases), true), "");
    rig.has(false, "Waffe in Satz II");
    try {
      Snapshot.parse("<PathOfBuilding><Build level=\"90\"/></PathOfBuilding>", bases);
      throw new AssertionError("PoE1 angenommen");
    } catch (IllegalArgumentException e) {
      same("Dieser Code stammt aus Path of Building für PoE1", e.getMessage(), "Absage");
    }
  }

  private static void take(Rig rig, String xml) throws Exception {
    rig.app.showItem(Copied.of(pack(xml)));
    rig.texts().stream().filter(t -> t.startsWith("Für ") && t.endsWith(" übernehmen")).findFirst().ifPresentOrElse(rig::click, () -> { throw new AssertionError(rig.texts().toString()); });
  }

  private static Bases bases() throws Exception {
    return new Bases(Path.of("programm/daten/basen.txt"), Path.of("programm/daten/gegenstaende.txt"));
  }

  private static void same(Object wanted, Object found, String what) {
    Checks.check(wanted.equals(found), what + ": " + found);
  }

  private static void reading() throws Exception {
    var bases = bases();
    Checks.check(Snapshot.isCode(code()) && !Snapshot.isCode("Item Class: Boots") && !Snapshot.isCode(null), "Code wird erkannt");
    var one = Snapshot.read(code(), bases);
    same("Ranger", one.type(), "Klasse");
    same(14, one.level(), "Level");
    same("", one.ascendancy(), "Noch keine Aufstiegsklasse");
    same(18, one.nodes().size(), "15 Punkte, 2 Boni und der Klassenstart");
    Checks.check(one.nodes().contains(34570), "Der Wolfskopf ist dabei");
    same(List.of("Rapid Shot", "Permafrost Bolts"), List.copyOf(one.skills().keySet()), "Skills ohne Standardangriff");
    same(List.of("Fire Attunement", "Multishot I"), one.skills().get("Rapid Shot"), "Support Gems");
    same(9, one.gear().size(), "Teile");
    same(5, one.levels().get("Rapid Shot"), "Gem-Stufe");
    same(6, one.gear().get(GearCheck.Place.BOOTS).quality(), "Qualität bleibt erhalten");
    same(false, one.gear().get(GearCheck.Place.GLOVES).hasFreeSocket(), "Belegte Rune");
    var weapon = one.gear().get(GearCheck.Place.WEAPON);
    Checks.check(Math.abs(weapon.damage() - 43) < 1.5, "Schaden wie im Spiel, etwa 43: " + weapon.damage());
    same("Tense Crossbow", bases.of(weapon).name(), "Grundtyp");
    var ring = one.gear().get(GearCheck.Place.RING);
    same(25, ring.resistance("Cold"), "Kälte am Ring");
    same("Rare", ring.rarity(), "Seltenheit");
    var gloves = one.gear().get(GearCheck.Place.GLOVES);
    same(15, gloves.life(), "Wert zwischen zwei Grenzen");
    same(10, gloves.resistance("Cold"), "Kälte aus der Rune");
    Checks.check(!gloves.hasFreeSocket() && one.gear().get(GearCheck.Place.BODY).hasFreeSocket(), "Belegte und freie Runen-Plätze");
    same(148.0, one.gear().get(GearCheck.Place.BODY).defence(), "Ausweichen");
    same(9, one.gear().get(GearCheck.Place.BOOTS).speed(), "Lauftempo");
    var saved = new Item(weapon.text());
    Checks.check(Math.abs(saved.damage() - weapon.damage()) < 0.01, "Gespeichert und wieder gelesen bleibt es gleich");
  }

  private static void broken() throws Exception {
    var bases = bases();
    String good = code();
    for (String bad : List.of(good.substring(0, good.length() / 2), "A".repeat(300), good.substring(0, 400) + "xyz" + good.substring(403), "_".repeat(500))) {
      try {
        Snapshot.read(bad, bases);
        throw new AssertionError("Kaputter Code angenommen");
      } catch (IllegalArgumentException e) {
        System.out.println("ok  abgelehnt: " + e.getMessage());
      }
    }
    var empty = Snapshot.parse("<PathOfBuilding2><Build level=\"x\"/><Items/></PathOfBuilding2>", bases);
    Checks.check(empty.level() == 0 && empty.gear().isEmpty() && empty.nodes().isEmpty(), "Leere Datei ergibt nichts, aber keinen Absturz");
  }

  /** Zufällig beschädigte Dateien: Entweder lässt sich etwas lesen, oder es gibt eine verständliche Absage. Nie einen Absturz. */
  private static void damaged() throws Exception {
    var bases = bases();
    String good = Files.readString(Path.of("test/charakter.xml"));
    var random = new java.util.Random(7);
    int refused = 0;
    for (int i = 0; i < 4000; i++) {
      var text = new StringBuilder(good);
      for (int n = 1 + random.nextInt(6); n > 0; n--) {
        int at = random.nextInt(text.length() - 60);
        switch (random.nextInt(4)) {
          case 0 -> text.delete(at, at + 1 + random.nextInt(50));
          case 1 -> text.insert(at, "\"<>{}():-\n0.".charAt(random.nextInt(12)));
          case 2 -> text.insert(at, text.substring(at, at + 40));
          default -> text.setCharAt(at, (char) (32 + random.nextInt(95)));
        }
      }
      try {
        var one = Snapshot.parse(text.toString(), bases);
        for (var item : one.gear().values()) item.damage();
      } catch (IllegalArgumentException e) {
        refused++;
      }
    }
    System.out.println("ok  4000 beschädigte Dateien ohne Absturz, davon abgelehnt: " + refused);
  }

  /** Path of Building vor Version 0.27 nennt keine Boni. Dann darf nichts als fehlend gelten. */
  private static void older(Path folder) throws Exception {
    var rig = start(folder, "alt");
    var app = rig.app;
    var beira = app.route().bonuses().stream().filter(s -> s.title().contains("Beira")).findFirst().orElseThrow();
    app.remember("haken " + beira.key());
    var old = Snapshot.parse(Files.readString(Path.of("test/charakter.xml")).replace(",34570,", ",").replace(",46213,", ","), bases());
    same(0, app.importer().bonuses(old).size(), "Keine Boni im Code");
    var unclear = app.route().unclearBonuses().stream().map(Guide.Step::title).toList();
    app.importer().take(app.importer().plan(old, true), "");
    Checks.check(app.progress().isDone(beira), "Der Haken beim Wolfskopf bleibt");
    same(unclear, app.route().unclearBonuses().stream().map(Guide.Step::title).toList(), "Was offen war, bleibt eine Frage");
  }

  private static Rig start(Path folder, String name) throws Exception {
    var log = folder.resolve(name + ".txt");
    var rig = new Rig(folder.resolve(name), log, true);
    rig.zone("G1_1", 1, 77);
    rig.line(": Talvi (Ranger) is now level 14");
    for (String zone : List.of("G1_town 1", "G1_2 2", "G1_4 4", "G1_12 11", "G1_13_2 13", "G1_15 15")) rig.zone(zone.split(" ")[0], Integer.parseInt(zone.split(" ")[1]), 5 + zone.length());
    return rig;
  }

  private static void taking(Path folder) throws Exception {
    var rig = start(folder, "ganz");
    rig.click("Charakter");
    rig.click("Dauerhafte Boni");
    rig.click("Salvage Bench");
    rig.has(true, "Prüfen Geh zu Renly");
    rig.click("Jetzt");
    rig.click("Offene Frage");
    rig.has(true, "Hast du den Wolfskopf von Beira");
    rig.click("Weiß ich nicht");
    rig.has(true, "Findest du „Head of the Winter Wolf“, hast du ihn.");
    rig.click("Stattdessen den Charakter einlesen");
    rig.has(true, "Nur Ausrüstung");
    rig.click("Im Browser");
    rig.has(true, "Login with Path of Exile");
    rig.has(true, "pob.awx.at im Browser öffnen");
    rig.has(true, "Import Build");
    rig.has(true, "niemals ein Login-Token");
    Shots.save0(rig.app, "einlesen");
    if (!rig.app.settings().mayReadItems()) {
      rig.click("Gegenstände einschalten");
      rig.has(true, "Mehrere Teile erfassen");
      rig.app.allowItems(false);
    }
    rig.click("Auf deinem PC");
    rig.has(false, "Login with Path of Exile");
    rig.has(true, "Hier „Einfügen“.");
    var link = Copied.of("https://maxroll.gg/poe2/pob/example");
    same("", link.text(), "Die Adresse bleibt nicht gespeichert");
    rig.app.guideWindow().showCharacter(link);
    rig.has(true, "Das ist ein Link.");
    same(Copied.OTHER, Copied.of("A".repeat(300)), "Ein langer Schlüssel ist kein Build-Code");
    rig.app.guideWindow().showCharacter(Copied.of(""));
    rig.has(true, "liegt kein Code aus Path of Building");
    rig.app.guideWindow().showCharacter(Copied.of(code().substring(0, 300)));
    rig.has(true, "Der Code lässt sich nicht lesen.");
    rig.app.guideWindow().showCharacter(Copied.of(code()));
    rig.has(true, "Gefunden: Ranger, Level 14");
    rig.has(true, "Neu 9 Teile deiner Ausrüstung");
    rig.has(true, "Skills: Rapid Shot, Permafrost Bolts");
    rig.has(true, "Passivbaum: 15 Punkte");
    rig.has(true, "Boni: +10 % Kälte-Resistenz (Beira töten und ihren Kopf benutzen), +30 Spirit (Gembloom Skull benutzen)");
    rig.has(false, "Ist es der richtige Charakter?");
    Shots.save0(rig.app, "einlesen-gefunden");
    rig.click("Für Talvi übernehmen");
    Shots.save0(rig.app, "einlesen-danach");
    var app = rig.app;
    same(15, app.progress().passives().size(), "Punkte im Passivbaum");
    same(35, app.advice().resistance(GearCheck.ELEMENTS[1]) - 10, "Kälte: Ring 25, Rune 10, dazu der Wolfskopf mit 10");
    Checks.check(app.route().openQuestion() == null || !app.route().openQuestion().title().contains("Beira"), "Der Wolfskopf ist geklärt");
    Checks.check(app.own().isBare(GearCheck.Place.AMULET) && app.own().worn(GearCheck.Place.AMULET) == null, "Kein Amulett angelegt");
    rig.has(true, "Leere Plätze füllen");
    rig.has(false, "Die restlichen Teile zeigen");
    rig.has(true, "Zuletzt auf Level 14");
    same(14, app.own().shownAt(), "Eingelesen zählt wie gezeigt");
    rig.has(true, "Neues Teil vergleichen");
    rig.click("Ausrüstung");
    rig.has(true, "Amulett Leer");
    rig.has(false, "Zweithand");
    rig.click("Jetzt");
    rig.has(false, "Wolfskopf");

    // Nach dem Neustart steht alles noch da
    var again = new Rig(AdviceTest.copy(folder, "ganz", "ganz2"), rig.log, true);
    same(15, again.app.progress().passives().size(), "Nach dem Neustart noch alle Punkte");
    same(app.own().skills(), again.app.own().skills(), "Nach dem Neustart dieselben Skills");

    // Ein fremder Charakter fällt auf
    var other = start(folder, "fremd");
    other.line(": Talvi (Ranger) is now level 13");
    other.app.guideWindow().showCharacter(Copied.of(code()));
    other.has(true, "Der Code ist von Level 14, Talvi ist Level 13.");
  }

  /** Was der Boss kurz vor dem Tod ruft, verrät den Angriff. */
  private static void words(Path folder) throws Exception {
    var rig = start(folder, "worte");
    rig.line("Count Geonor: Yes! More! Don't stop! The beast hungers!");
    rig.line("Geonor, the Putrid Wolf: Requiem on high.");
    rig.line(": Talvi has been slain.");
    rig.zone("G1_15", 15, 13);
    rig.has(true, "Kurz vor deinem Tod rief er „Requiem on high“. Das ist: Strahlen von oben.");
    Shots.save0(rig.app, "ansage");
    rig.click("Mehr dazu");
    rig.has(true, "„First Ones' ire“, „Easy prey“");
    Shots.save0(rig.app, "ansagen");
    rig.line(": Talvi has been slain.");
    rig.zone("G1_15", 15, 13);
    rig.has(false, "Kurz vor deinem Tod");
    // Zitiert wird der Satz, der wirklich fiel, nicht der erste der Gruppe
    rig.line("Geonor, the Putrid Wolf: Death waited at the door...");
    rig.line(": Talvi has been slain.");
    rig.zone("G1_15", 15, 13);
    rig.has(true, "Kurz vor deinem Tod rief er „Death waited at the door“. Das ist: der Nebel.");
  }

  /** Vor dem ersten Levelaufstieg nennt das Spiel keinen Namen. Was bis dahin gezeigt wurde, geht danach nicht verloren. */
  private static void nameless(Path folder) throws Exception {
    var rig = new Rig(folder.resolve("neu"), folder.resolve("neu.txt"), true);
    rig.zone("G1_1", 1, 42);
    rig.app.own().wear(GearCheck.Place.RING, new Item(GearTest.RING));
    rig.line(": Neuling (Witch) is now level 2");
    same("Neuling", rig.app.hero().name(), "Name erkannt");
    Checks.check(rig.app.own().worn(GearCheck.Place.RING) != null, "Der Ring ist noch da");
    rig.app.own().changeWeapon(1);
    String chosen = rig.app.own().weapon();
    rig.app.own().wear(GearCheck.Place.WEAPON, Snapshot.read(code(), bases()).gear().get(GearCheck.Place.WEAPON));
    same("Crossbow", rig.app.own().weapon(), "Eine neue Waffe zählt mehr als die alte Wahl " + chosen);
  }

  /** Wer in Path of Building klickt, hat das Spiel nicht mehr vorn. Die Anleitung dazu muss trotzdem stehen bleiben. */
  private static void beside(Path folder) throws Exception {
    var rig = new Rig(folder.resolve("daneben"), folder.resolve("daneben.txt"), true);
    rig.app.allowUpdates(false);
    var window = rig.app.guideWindow().window();
    rig.zone("G1_2", 2, 5);
    rig.app.onFocus(false);
    rig.app.refresh();
    Checks.check(!window.isVisible(), "Sonst blendet sich Vadem neben anderen Programmen aus");
    rig.app.onFocus(true);
    rig.app.guideWindow().show(GuideWindow.Tab.HERO, GuideWindow.IMPORT);
    rig.app.onFocus(false);
    rig.app.refresh();
    Checks.check(window.isVisible(), "Beim Einlesen bleibt die Anleitung stehen");
    rig.app.guideWindow().show(GuideWindow.Tab.NOW, "");
    Checks.check(!window.isVisible(), "Danach gilt wieder das Übliche");
    rig.app.guideWindow().show(GuideWindow.Tab.HERO, GuideWindow.BUILD);
    Checks.check(window.isVisible(), "Beim Laden eines Builds bleibt sie auch stehen");
    rig.app.guideWindow().showCharacter(Copied.of(code()));
    rig.click("Für deinen Charakter übernehmen");
    Checks.check(window.isVisible(), "Nach dem Übernehmen ist das Ergebnis noch zu sehen");
    rig.app.onFocus(true);
    rig.app.onFocus(false);
    rig.app.refresh();
    Checks.check(!window.isVisible(), "Nach dem nächsten Blick ins Spiel nicht mehr");
  }

  /** Mit eingelesenen Skills sagt der Tipp genau, was fehlt. */
  private static void skills(Path folder) throws Exception {
    var builds = Files.createDirectories(folder.resolve("bau").resolve("Builds"));
    Files.writeString(builds.resolve("Probe.build"), AdviceTest.BUILD);
    var rig = start(folder, "bau");
    var app = rig.app;
    app.guideWindow().showCharacter(Copied.of(code()));
    rig.click("Für Talvi übernehmen");
    var gaps = app.advice().gaps();
    same(List.of("Fragmentation Rounds"), gaps.stream().map(Advice.Gap::skill).toList(), "Rapid Shot passt schon, der andere Skill fehlt");
    AdviceTest.expand(rig);
    rig.has(true, "Fragmentation Rounds einbauen");
    rig.click("Skills");
    rig.has(true, "Rapid Shot Passt zu deinem Build.");
    rig.has(true, "Fragmentation Rounds (fehlt dir)");
    rig.has(true, "Nicht aus deinem Build: Permafrost Bolts.");
    Shots.save0(app, "skills-eigene");
    rig.click("Habe ich umgestellt");
    Checks.check(app.advice().gaps().isEmpty(), "Danach fehlt nichts mehr");
    // Dieser Skill braucht nur Level 1. Dafür reicht jede Quelle, in deren Gebiet man schon war.
    Files.writeString(Files.createDirectories(folder.resolve("nah").resolve("Builds")).resolve("Probe.build"), """
        {"name": "Nah", "ascendancy": "Ranger1", "passives": [], "skills": [{"id": "Metadata/Items/Gem/SkillGemFragmentationRounds", "level_interval": [13, 100], "support_skills": []}]}""");
    var near = start(folder, "nah");
    near.zone("G1_4", 4, 71);
    near.app.guideWindow().show(GuideWindow.Tab.HERO, "skills");
    near.has(true, "Fundorte für Gems");
    near.has(true, "Sicher gibt es welche hier:");
  }
}
