package vadem;

import java.awt.EventQueue;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.List;

/** Tipps mit Bezugsquelle, Hilfe beim Festhängen, Einkauf, Fragen zu Boni und neue Skills: erst die Regeln, dann das Fenster. */
public class AdviceTest {
  private static final String SHIRT = "Item Class: Body Armours\nRarity: Rare\nDoom Shell\nLeather Vest\n--------\nEvasion Rating: 30\n--------\nItem Level: 12\n--------\n+30 to maximum Life\n+12% to Cold Resistance\n+9% to Fire Resistance\n";
  static final String BUILD = """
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
    same(6L, bosses.stream().filter(s -> s.section().act() <= 6).map(s -> s.section().act()).distinct().count(), "Ein Endboss je Akt");
    same(8, bosses.size(), "Und zwei im Endgame");
    for (var boss : bosses) Checks.check0(boss.isStory() && boss.section().level() > 0 && elements.containsAll(List.of(boss.get("check").split(", "))), "Endboss unvollständig: " + boss.key());
    builds();
    rules();
    EventQueue.invokeAndWait(() -> {
      try {
        window();
        GearCaptureTest.run();
      } catch (Exception e) {
        throw new IllegalStateException(e);
      }
    });
    System.exit(0);
  }

  private static void rules() throws Exception {
    var rules = new SkillRules(Path.of("programm/daten/skillregeln.txt"));
    String rounds = "Armour Piercing Rounds";
    same("Crossbow", rules.requires(rounds), "Waffenbindung");
    var links = List.of("Armour Explosion", "Multishot I");
    Checks.check(rules.problems(rounds, links).isEmpty(), "Multishot passt zum Geschoss, auch wenn die Munition selbst kein Projektil ist");
    same(1, rules.problems(rounds, List.of("Controlled Destruction")).size(), "Angriff ist kein Zauber");
    same(1, rules.problems(rounds, List.of("Multishot I", "Multishot II")).size(), "Zwei Stufen derselben Familie");
    same(0, rules.problems("Künftiger Skill", links).size(), "Keine Vermutungen zu unbekannten Skills");
    same(0, rules.problems("Explosive Grenade", List.of("Magnified Area I", "Fire Attunement")).size(), "Granate mit Flächeneffekt und Treffern");
    same(3, rules.tactics(java.util.Map.of(rounds, links, "Fragmentation Rounds", List.of())).size(), "Hinweise zum Einzelziel aus der tatsächlichen Kombination");
    for (String line : Files.readAllLines(Path.of("programm/daten/skillregeln.txt"))) if (!line.startsWith("#")) {
      String[] parts = line.split("\\|", -1);
      for (int i = 3; i <= 4; i++) if (!parts[i].isEmpty()) SkillRules.matches(parts[i], java.util.Set.of());
    }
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

  private static List<String> titles(List<Advice.Tip> tips) {
    return tips.stream().map(Advice.Tip::title).toList();
  }

  private static void window() throws Exception {
    var folder = Files.createTempDirectory("vadem");
    manager(folder);
    var rig = rig(folder, "a");
    var app = rig.app;

    // Festhängen: erst beim zweiten Mal, in der Stadt noch weiter, weg nach dem Ausblenden
    rig.rise("Talvi", "Ranger", 13, 14);
    rig.zone("G1_15", 15, 5);
    die(rig);
    rig.has(false, "-mal gestorben");
    rig.line(": Korben has been slain.");
    rig.has(false, "-mal gestorben");
    die(rig);
    rig.has(true, "2-mal gestorben: Das hilft");
    rig.has(true, "Punkte im Passivbaum verteilen");
    Shots.save(Shots.shot(app, true), "hilfe");
    rig.zone("G1_town", 15, 1);
    rig.has(true, "2-mal gestorben in Ogham Manor");
    rig.has(true, "Durch zwei Stockwerke nach unten");
    rig.has(false, "Er bringt dich nach Akt 2");
    Shots.save(Shots.shot(app, false), "hilfe-stadt");
    rig.zone("G1_14", 14, 7);
    rig.has(false, "-mal gestorben");
    rig.zone("G1_town", 15, 1);
    rig.has(false, "-mal gestorben");
    rig.zone("G1_15", 15, 5);
    rig.click("Hilfe ausblenden");
    rig.has(false, "-mal gestorben");
    die(rig);
    die(rig);
    rig.has(true, "2-mal gestorben");
    // Ein geschaffter Schritt zählt neu
    rig.line("Count Geonor: No noose this time. I'll remove your head myself!");
    rig.has(false, "-mal gestorben");
    same("Count Geonor töten", app.route().next().title(), "Nächster Schritt");

    questions(rig);

    // Vor dem Endboss: Hinweis auf die Tipps, Unbekanntes zählt nicht mit
    for (int i = 0; i < 5; i++) rig.line("Successfully allocated passive skill id: probe" + i + ", name: Attribute");
    int before = app.advice().beforeBoss().size();
    // Die Zahl gehört nur zum markierten Bereich auf der Charakterseite.
    Checks.check(before > 0, "Konkrete Tipps für den Kampf");
    rig.has(true, "Vor dem Kampf den Charakter prüfen");
    rig.has(false, "Charakter: " + before + " Tipps");
    rig.click("Charakter");
    rig.has(true, "Jetzt verbessern · " + Math.min(before, 3));
    rig.has(false, "Life und Mana Flask holen");
    rig.has(true, "Dein Charakter");
    rig.has(false, "Vor dem nächsten Boss");
    rig.has(true, "Deine Ausrüstung zeigen");
    app.allowItems(true);
    app.own().wear(GearCheck.Place.WEAPON, new Item(GearTest.OLD_CROSSBOW));
    app.own().wear(GearCheck.Place.MANA_FLASK, new Item(GearTest.FLASK));
    app.own().wear(GearCheck.Place.BODY, new Item(SHIRT));
    rig.click("Crossbow ersetzen");
    rig.has(true, "Tense Crossbow erreicht 20 Waffen-DPS. Sturdy Crossbow ohne Zusätze erreicht 26 Waffen-DPS.");
    rig.has(true, "Woher Prüfe Beute und Truhe auf eine Sturdy Crossbow.");
    rig.has(true, "Renly (Clearfell Encampment) hat nach dem Levelaufstieg neue Ware.");
    expand(rig);
    rig.has(true, "Greater Mana Flask holen Getragen · Medium Mana Flask");
    rig.click("Kälte-Resistenz erhöhen");
    rig.has(true, "Count Geonor macht viel Kälteschaden. Nach den bisher gezeigten Teilen hast du etwa 12 %, gut sind 25 %.");
    rig.has(true, "Woher Clearfell: Beira töten und ihren Kopf benutzen, gibt +10 % für immer.");
    rig.has(true, "Una (Clearfell Encampment): Sapphire Ring, falls angeboten. Grundwert 20 bis 30 %.");
    Shots.save(Shots.shot(app, false), "tipps");
    var beira = bonus(app, "Kälte-Resistenz");
    app.remember("haken " + beira.key());
    app.refresh();
    rig.has(true, "hast du etwa 22 %");
    rig.has(false, "Woher Clearfell");
    // Haken aus einer Fassung, in der der Schritt noch anders hieß
    var devourer = app.guide().sections().stream().flatMap(x -> x.steps().stream()).filter(x -> x.title().startsWith("The Devourer")).findFirst().orElseThrow();
    app.remember("haken G1_2/Mud Burrow mit The Devourer");
    same(true, app.progress().isDone(devourer), "Alter Haken gilt für den umbenannten Schritt");
    for (var place : List.of(GearCheck.Place.RING, GearCheck.Place.RING2)) app.own().wear(place, new Item(GearTest.RING));
    rig.has(false, "Kälte-Resistenz erhöhen");
    same(64, app.advice().resistance(GearCheck.ELEMENTS[1]), "Kälte aus Teilen und Boni");

    // Das Wichtigste zuerst, und beim Händler nur, was es dort gibt
    app.own().wear(GearCheck.Place.BOOTS, new Item(GearTest.BARE_BOOTS));
    same(List.of("Crossbow ersetzen", "Stiefel mit Lauftempo holen", "Greater Mana Flask holen"), titles(app.advice().shopping()), "Einkauf");
    var weights = app.advice().tips().stream().map(Advice.Tip::weight).toList();
    same(weights.stream().sorted(java.util.Comparator.reverseOrder()).toList(), weights, "Reihenfolge der Tipps");
    for (var tip : app.advice().tips()) Checks.check0(!tip.where().isEmpty() && (tip.step() != null || tip.topic() == Advice.Topic.TREE || !tip.why().isEmpty()), "Tipp ohne Ort oder Grund: " + tip.title());
    rig.zone("G1_town", 15, 1);
    rig.click("Jetzt");
    rig.has(true, "Hier einkaufen");
    Shots.save(Shots.shot(app, false), "einkaufen");
    rig.click("Schon eingekauft");
    rig.has(false, "Hier einkaufen");
    rig.click("Charakter");
    rig.has(true, "Crossbow ersetzen");
    rig.click("Jetzt");
    rig.line(": Talvi (Ranger) is now level 15");
    rig.has(true, "Hier einkaufen");
    app.own().wear(GearCheck.Place.WEAPON, new Item(GearTest.CROSSBOW));
    app.own().wear(GearCheck.Place.BOOTS, new Item(GearTest.BOOTS));
    app.own().wear(GearCheck.Place.MANA_FLASK, new Item(GearTest.FLASK.replace("Medium", "Greater")));
    Checks.check(app.advice().shopping().isEmpty(), "Alles gut, nichts zu kaufen: " + titles(app.advice().shopping()));

    rig.has(false, "Er bringt dich nach Akt 2");
    rig.line("The Hooded One: Allow me to clear your mind.");
    rig.has(true, "Er bringt dich nach Akt 2");
    skills(folder);
    spirit(folder);
    groups(folder);
  }

  /** Die drei Gruppen auf der Seite des Charakters, und wie es weitergeht, wenn alle Teile bekannt sind. */
  static void expand(Rig rig) {
    rig.texts().stream().filter(t -> t.matches("[0-9]+ weitere(r Tipp| Tipps)")).findFirst().ifPresent(rig::click);
  }

  private static void manager(Path folder) throws Exception {
    Files.writeString(Files.createDirectories(folder.resolve("manager/Builds")).resolve("Probe.build"), BUILD);
    var rig = new Rig(folder.resolve("manager"), folder.resolve("manager.txt"), true);
    var app = rig.app;
    app.allowUpdates(false);
    rig.zone("G1_13_1", 12, 1);
    rig.rise("Test", "Mercenary", 13, 14);
    app.own().wear(GearCheck.Place.BODY, new Item(SHIRT));
    var source = app.advice().source("SkillGemRapidShot");
    Checks.check(source != null && source.key().equals(Advice.LEITIS), "Leitis gibt die passende Gemme");
    Checks.check(app.advice().leitis(source).contains("erst nach dem Henker"), "Vor dem Dorf kommt die Belohnung erst später");
    Checks.check(app.advice().tips().stream().noneMatch(t -> t.title().contains("Rapid Shot") || t.where().contains("Rapid Shot")), "Ohne Quelle noch keine Aufforderung zum Umbau");
    rig.zone("G1_13_2", 13, 2);
    Checks.check(app.advice().tips().stream().noneMatch(t -> t.topic() == Advice.Topic.BOSS), "Level 14 beim Henker löst keine Geonor-Warnung aus");
    app.guideWindow().show(GuideWindow.Tab.HERO, "skills");
    rig.has(true, "Rapid Shot (später)");
    rig.has(false, "Bei Leitis abgeholt");
    rig.has(false, "dann Rapid Shot auswählen");
    rig.zone("G1_14", 14, 3);
    rig.zone("G1_town", 14, 4);
    Checks.check(app.advice().leitis(source).contains("unbestätigt"), "Stadtbesuch ist kein Beleg");
    Checks.check(app.advice().tips().stream().anyMatch(t -> t.topic() == Advice.Topic.BOSS), "In der Stadt vor dem Schloss ist der Schutz relevant");
    var next = new Item(SHIRT.replace("+12% to Cold Resistance", "+20 to Armour"));
    Checks.check(Swap.of(app, GearCheck.Place.BODY, next).stream().anyMatch(e -> e.text().contains("12 Prozentpunkte Kälte")), "Rüstungsgewinn kostet Schutz vor Geonor");
    var window = app.guideWindow();
    window.show(GuideWindow.Tab.HERO, "skills");
    rig.click("Bei Leitis abgeholt");
    rig.has(true, "als abgeholt markiert");
    rig.click("Abholung zurücknehmen");
    rig.has(true, "Abholung unbestätigt");
    app.allowItems(true);
    window.show(GuideWindow.Tab.HERO, "teile");
    int narrow = window.window().bounds().width;
    rig.click("Großansicht");
    Checks.check(window.window().bounds().width > narrow, "Großansicht im selben Fenster");
    rig.click("Mehrere Teile erfassen");
    app.showItem(Copied.of(GearTest.CROSSBOW));
    app.showItem(Copied.of(GearTest.OLD_CROSSBOW));
    rig.has(true, "Waffe ist schon belegt");
    app.showItem(Copied.of(GearTest.RING));
    app.showItem(Copied.of(GearTest.RING));
    rig.has(true, "Schon erfasst");
    rig.has(true, "Vorschau · 2");
    Checks.check(app.own().worn(GearCheck.Place.WEAPON) == null, "Keine Änderung vor Bestätigung");
    rig.click("Verwerfen");
    Checks.check(app.own().worn(GearCheck.Place.RING) == null, "Abbruch übernimmt keinen Ring");
    rig.click("Mehrere Teile erfassen");
    app.showItem(Copied.of(GearTest.CROSSBOW));
    app.showItem(Copied.of(GearTest.RING));
    app.showItem(Copied.of(GearTest.BOOTS));
    rig.click("Ring rechts ist leer");
    Checks.check(!app.own().isBare(GearCheck.Place.RING2), "Unbekannt bleibt bis zur Bestätigung unbekannt");
    Shots.save0(app, "sammeln");
    rig.click("Alle übernehmen");
    Checks.check(app.own().isBare(GearCheck.Place.RING2), "Explizit leerer Ringplatz übernommen");
    rig.has(true, "Für dein Level gut");
    rig.has(true, "Deine Waffe 51 Waffen-DPS");
    rig.has(true, "Sturdy Crossbow ohne Zusätze 26 Waffen-DPS");
    rig.has(false, "Woran liegt es?");
    rig.has(false, "Deutlich mehr als");
    rig.has(true, "Mit G siehst du den Schaden deines Skills.");
    Checks.check(app.own().worn(GearCheck.Place.BODY).life() == 30 && app.own().worn(GearCheck.Place.RING) != null && app.own().worn(GearCheck.Place.BOOTS) != null, "Nur bestätigte Plätze ändern sich");
    rig.click("Heavy Sturdy Crossbow");
    rig.has(true, "Whetstone");
    rig.has(true, "Smithing Tools");
    Shots.save0(app, "ausruestungsmanager");
    rig.click("Schmale Ansicht");
    same(narrow, window.window().bounds().width, "Breite wiederhergestellt");
    rig.click("Charakter");
    Shots.save0(app, "charakter-manager");
    window.show(GuideWindow.Tab.HERO, "teile");
    rig.click("Mehrere Teile erfassen");
    app.showItem(Copied.of(GearTest.OLD_CROSSBOW));
    app.allowItems(false);
    app.allowItems(true);
    rig.has(false, "Alle übernehmen");
    Checks.check(app.own().worn(GearCheck.Place.WEAPON).damage() > 50, "Entzug der Erlaubnis verwirft die Vorschau");
    window.startCapture();
    app.showItem(Copied.of(GearTest.OLD_CROSSBOW));
    rig.line("Async connecting to fra.login.pathofexile2.com:21267");
    rig.zone("G1_4", 5, 6);
    rig.line(": Nova (Ranger) is now level 7");
    rig.click("Ja");
    rig.has(false, "Alle übernehmen");
    Checks.check(app.own().worn(GearCheck.Place.WEAPON) == null, "Kein Übertrag beim Charakterwechsel");
  }

  private static void groups(Path folder) throws Exception {
    var rig = rig(folder, "gruppen");
    var app = rig.app;
    app.allowItems(true);
    rig.rise("Talvi", "Ranger", 13, 14);
    rig.zone("G1_15", 15, 5);
    app.own().wear(GearCheck.Place.WEAPON, new Item(GearTest.OLD_CROSSBOW));
    app.own().wear(GearCheck.Place.MANA_FLASK, new Item(GearTest.FLASK));
    app.own().wear(GearCheck.Place.BODY, new Item(SHIRT));
    app.own().wear(GearCheck.Place.BOOTS, new Item(GearTest.BARE_BOOTS));
    rig.click("Charakter");
    order(rig, "Jetzt verbessern", "Crossbow ersetzen", "5 Punkte im Passivbaum verteilen", "Stiefel mit Lauftempo holen", "Dein Charakter", "Die restlichen Teile zeigen");
    int others = app.advice().beforeBoss().size() - 3;
    Checks.check(others >= 2, "Genug Tipps für die Probe: " + titles(app.advice().tips()));
    rig.has(true, "Jetzt verbessern · 3 von " + (others + 3));
    rig.has(true, others + " weitere");
    rig.has(false, app.advice().beforeBoss().getLast().title());
    rig.click(others + " weitere");
    order(rig, "Jetzt verbessern", "Crossbow ersetzen", "Kälte-Resistenz erhöhen", "Greater Mana Flask holen", "Dein Charakter");
    rig.has(true, app.advice().beforeBoss().getLast().title());
    rig.has(false, "weitere");
    rig.has(false, "Neues Teil vergleichen");

    // Alles bekannt: Statt der fehlenden Teile steht dort, wie ein neues dazukommt. Als Tipp zählt das nicht.
    int before = app.advice().tips().size();
    for (var place : GearCheck.Place.values()) if (app.own().worn(place) == null) app.settings().set("teil.Talvi." + place.name().toLowerCase(), "nichts");
    app.refresh();
    Checks.check(app.advice().missing().isEmpty(), "Nichts unbekannt: " + app.advice().missing());
    order(rig, "Jetzt verbessern", "Dein Charakter", "Neues Teil vergleichen");
    rig.has(false, "Ausrüstung vervollständigen");
    rig.has(true, "Strg+C im Spiel");
    Checks.check(app.advice().tips().stream().noneMatch(t -> t.topic() == Advice.Topic.SHOW) && before > 0, "Kein Tipp zum Zeigen mehr");
    rig.click("Neues Teil vergleichen");
    rig.has(true, "Anziehen „Trage ich“ ersetzt das alte Teil.");
    Shots.save(Shots.shot(app, false), "gruppen-alles-bekannt");

    // Ein paar Level später fragt Vadem nach. Ein neues Teil macht die anderen nicht neuer, erst wenn alle neu sind, ist Ruhe.
    rig.line(": Talvi (Ranger) is now level 19");
    rig.click("Charakter");
    rig.has(false, "Ausrüstung erneuern");
    rig.line(": Talvi (Ranger) is now level 20");
    rig.has(true, "Ausrüstung erneuern Stand: Level 14");
    app.own().wear(GearCheck.Place.BOOTS, new Item(GearTest.BOOTS));
    rig.has(true, "Ausrüstung erneuern");
    rig.has(false, "Stand: Level ");
    rig.has(true, " Teile auf dem Stand von etwa Level 14");
    for (var place : GearCheck.Place.values()) if (app.own().worn(place) != null) app.own().wear(place, app.own().worn(place));
    rig.has(false, "Ausrüstung erneuern");
    rig.line(": Talvi (Ranger) is now level 21");
    app.own().wear(GearCheck.Place.BOOTS, null);
    same(20, app.own().shownAt(), "Ablegen zählt nicht als neues Teil");
    // Was zu einem Charakter gehört, zieht mit um, sobald sein Name bekannt ist
    var kinds = java.util.regex.Pattern.compile("\"([a-zäöüß]+\\.)\" \\+ name\\(\\)").matcher(Files.readString(Path.of("src/vadem/Belongings.java"))).results().map(m -> m.group(1)).distinct().toList();
    Checks.check(kinds.size() > 5 && Belongings.KINDS.containsAll(kinds), "Zieht alles mit um: " + kinds);

    // Wer nichts prüfen lassen will, liest den Charakter neu ein
    app.own().wear(GearCheck.Place.BOOTS, new Item(GearTest.BOOTS));
    app.allowItems(false);
    rig.click("Charakter");
    rig.click("Neues Teil vergleichen");
    rig.has(true, "Lies deinen Charakter noch einmal ein,");

    // In den Karten sind Resistenzen immer Thema, nicht nur vor einem Boss
    rig.zone("MapHideoutFelled", 65, 1);
    rig.zone("MapAugury", 65, 5);
    rig.click("Charakter");
    Checks.check(app.route().isEndgame() && titles(app.advice().tips()).contains("Kälte-Resistenz erhöhen"), "Resistenzen im Endgame: " + titles(app.advice().tips()));
    rig.has(false, "Vor dem nächsten Boss");
  }

  private static void order(Rig rig, String... wanted) {
    String all = String.join("\n", rig.texts());
    int at = -1;
    for (String text : wanted) {
      int next = all.indexOf(text, at + 1);
      Checks.check0(next > at, "Nicht da oder falsche Reihenfolge: " + text + "\n" + all);
      at = next;
    }
    System.out.println("ok  Reihenfolge: " + String.join(", ", wanted));
  }

  private static Guide.Step bonus(App app, String gain) {
    return app.route().bonuses().stream().filter(s -> s.get("lohn").contains(gain)).findFirst().orElseThrow();
  }

  /** Meldet das Spiel einen Bonus nicht, behauptet das Programm nichts, sondern fragt genau einmal. */
  private static void questions(Rig rig) {
    var app = rig.app;
    var beira = bonus(app, "Kälte-Resistenz");
    rig.has(false, "Hast du den Wolfskopf von Beira");
    rig.click("Offene Frage");
    rig.has(true, "Hast du den Wolfskopf von Beira");
    Checks.check(!app.route().missedBonuses().contains(beira), "Ohne Antwort gilt nichts als vergessen");
    rig.has(false, "Kälte-Resistenz nachholen");
    Shots.save0(rig.app, "frage");
    rig.click("Weiß ich nicht");
    rig.has(true, "Nachsehen: Drück im Spiel P.");
    Shots.save0(rig.app, "frage-unsicher");
    rig.click("Später");
    rig.has(false, "Offene Frage");
    rig.click("Charakter");
    rig.click("Dauerhafte Boni");
    rig.has(true, "Hast du die schon?");
    rig.has(true, "Die Maus darauf zeigt den Namen.");
    Shots.save0(rig.app, "boni-unklar");
    rig.click("+10 % Kälte-Resistenz");
    rig.has(true, "Prüfen Such im Ring nach „Head of the Winter Wolf“.");
    rig.has(true, "Habe ich");
    rig.click("Fehlt noch");
    Checks.check(app.route().missedBonuses().contains(beira), "Nach „Nein“ fehlt er");
    int open = app.route().unclearBonuses().size();
    if (open > 1) rig.click("Ich habe alle " + open);
    else while (app.route().openQuestion() != null) app.remember("haken " + app.route().openQuestion().key());
    Checks.check(app.route().openQuestion() == null && app.route().missedBonuses().contains(beira), "Danach ist Ruhe, vorher offen: " + open);
    rig.click("Jetzt");
    for (var step : app.route().bonuses()) {
      String signals = step.get("fertig");
      boolean told = !signals.isEmpty() && !signals.startsWith("#") && !signals.contains("gebiet ") && !signals.contains("has received") && !signals.contains("increased ") && !signals.contains(" to [") && !signals.contains("Recovery");
      Checks.check0(told || !step.get("frage").isEmpty(), "Weder Meldung noch Frage: " + step.key());
      Checks.check0(step.get("frage").isEmpty() || step.get("frage").endsWith("?"), "Keine Frage: " + step.key());
    }
  }

  // ---------- Neue Skills ----------

  private static void skills(Path folder) throws Exception {
    var other = rig(folder, "b");
    var own = folder.resolve("b").resolve("Builds");
    Files.createDirectories(own);
    Files.writeString(own.resolve("Probe.build"), BUILD);
    var rig = new Rig(copy(folder, "b", "c"), other.log, true);
    Checks.check(rig.app.build() != null && rig.app.build().name().equals("Probe"), "Build geladen");
    rig.click("Charakter");
    rig.has(false, "Neuen Skill einbauen");
    rig.line(": Talvi (Ranger) is now level 14");
    rig.has(false, "Gem für Rapid Shot prüfen");
    rig.zone("G1_13_2", 13, 61);
    rig.has(false, "Gem für Rapid Shot prüfen");
    rig.zone("G1_14", 14, 62);
    expand(rig);
    rig.has(true, "Gem für Rapid Shot prüfen Stufe 5 · Abholung bei Leitis prüfen");
    rig.click("Skills Im Build · Fragmentation Rounds, Rapid Shot");
    rig.has(true, "Rapid Shot (neu)");
    rig.has(true, "Rechtsklick auf einen Uncut Skill Gem mit Level 5 oder höher, dann Rapid Shot auswählen. Support Gems: Multishot I, Fire Attunement.");
    rig.has(true, "Fundorte für Gems");
    rig.has(true, "Das kommt ab Level 16");
    Shots.save(Shots.shot(rig.app, true), "skills");
    rig.click("Habe ich umgestellt");
    rig.has(false, "(neu) Rechtsklick");
    rig.click("Charakter");
    rig.has(false, "Neuen Skill einbauen");
    rig.line(": Talvi (Ranger) is now level 15");
    rig.has(false, "Neuen Skill einbauen");
    rig.line(": Talvi (Ranger) is now level 21");
    expand(rig);
    rig.has(true, "Neuen Skill einbauen Herald of Ash, aus einem Uncut Spirit Gem");
    rig.click("Skills Im Build · Rapid Shot");
    rig.has(true, "Rapid Shot (geändert) Support Gems: Multishot II, Fresh Clip. Nimm heraus: Multishot I, Fire Attunement.");
    rig.has(true, "Fragmentation Rounds (fällt weg) Nicht mehr nötig.");
    rig.click("Habe ich umgestellt");
    rig.has(false, "Das kommt ab Level");
    // Support Gems, die es im jetzigen Gebiet noch nicht gibt
    Files.writeString(own.resolve("Probe.build"), BUILD.replace("SupportGemScattershot\"", "SupportGemFreshClipTwo\""));
    var early = new Rig(copy(folder, "b", "d"), other.log, true);
    early.line(": Talvi (Ranger) is now level 14");
    early.click("Charakter");
    early.click("Skills");
    early.has(true, "Support Gems: Fire Attunement. Rapid Clip gibt es erst in Gebieten ab Level 45.");
  }

  /** Mehrere dauerhafte Skills: Das eine sichere Gem ist nur für einen davon, und der Spirit zählt zusammen. */
  private static void spirit(Path folder) throws Exception {
    var rig = rig(folder, "spirit");
    var own = Files.createDirectories(folder.resolve("spirit").resolve("Builds"));
    Files.writeString(own.resolve("Probe.build"), """
        {"name": "Probe", "skills": [
          {"id": "Metadata/Items/Gem/SkillGemFragmentationRounds", "level_interval": [1, 100]},
          {"id": "Metadata/Items/Gems/SkillGemHeraldOfAsh", "level_interval": [16, 100]},
          {"id": "Metadata/Items/Gems/SkillGemArcaneParry", "level_interval": [18, 100]},
          {"id": "Metadata/Items/Gems/SkillGemAttrition", "level_interval": [30, 100]}]}
        """);
    rig = new Rig(copy(folder, "spirit", "spirit2"), rig.log, true);
    rig.zone("G1_4", 5, 9);
    rig.line(": Talvi (Ranger) is now level 11");
    Checks.check(rig.app.advice().tips().stream().noneMatch(t -> t.title().equals("Hier nur durchlaufen")), "Sechs Level darüber: noch kein Rat");
    rig.line(": Talvi (Ranger) is now level 18");
    Checks.check(rig.app.advice().tips().stream().anyMatch(t -> t.title().equals("Hier nur durchlaufen")), "13 Level darüber lohnt sich das Gebiet nicht mehr");
    var advice = rig.app.advice();
    same(2, advice.permanent().size(), "Zwei laufen dauerhaft auf Level 18");
    String ash = "Metadata/Items/Gems/SkillGemHeraldOfAsh";
    String parry = "Metadata/Items/Gems/SkillGemArcaneParry";
    Checks.check(advice.whereFrom(ash).contains("Spirit Gem (Level 4)") && advice.whereFrom(parry).isEmpty(), "Nur der erste bekommt das sichere Gem: " + advice.whereFrom(ash));
    rig.click("Charakter");
    rig.click("Skills Im Build · Fragmentation Rounds, Herald of Ash, Arcane Parry");
    rig.has(true, "belegen zusammen mindestens 60 Spirit");
    rig.has(true, "Aus der Quest hast du bisher 0");
    rig.has(true, "Dafür brauchst du einen weiteren Uncut Spirit Gem ab Level 4.");
    Shots.save(Shots.shot(rig.app, true), "spirit-zusammen");
    rig.click("Habe ich umgestellt");
    rig.app.remember("haken G1_12/Gembloom Skull benutzen");
    rig.line(": Talvi (Ranger) is now level 30");
    same(3, advice.permanent().size(), "Auf Level 30 drei");
    Checks.check(advice.whereFrom("Metadata/Items/Gems/SkillGemAttrition").isEmpty(), "Das Gem aus Freythorn steckt schon in einem anderen Skill");
    Checks.check(advice.spiritTogether().contains("mindestens 90 Spirit") && advice.spiritTogether().contains("bisher 30"), advice.spiritTogether());
  }

  static Path copy(Path folder, String from, String to) throws Exception {
    Files.createDirectories(folder.resolve(to).resolve("Builds"));
    for (String file : List.of("einstellungen.txt", "verlauf.txt", "Builds/Probe.build")) if (Files.exists(folder.resolve(from).resolve(file))) Files.copy(folder.resolve(from).resolve(file), folder.resolve(to).resolve(file));
    return folder.resolve(to);
  }
}
