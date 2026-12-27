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

  private static List<String> titles(List<Advice.Tip> tips) {
    return tips.stream().map(Advice.Tip::title).toList();
  }

  private static void window() throws Exception {
    var folder = Files.createTempDirectory("vadem");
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
    rig.has(true, before + " Tipps machen diesen Kampf leichter");
    rig.click(before + " Tipps machen");
    rig.has(true, "Bringt am meisten");
    rig.has(true, "Ausrüstung vervollständigen");
    rig.has(false, "Vor dem nächsten Boss");
    rig.has(true, "Deine Ausrüstung zeigen");
    app.allowItems(true);
    app.own().wear(GearCheck.Place.WEAPON, new Item(GearTest.OLD_CROSSBOW));
    app.own().wear(GearCheck.Place.MANA_FLASK, new Item(GearTest.FLASK));
    app.own().wear(GearCheck.Place.BODY, new Item(SHIRT));
    rig.click("Crossbow ersetzen");
    rig.has(true, "Deine macht 20 Schaden pro Sekunde. Eine einfache Sturdy Crossbow ohne Zusätze schafft schon 26.");
    rig.has(true, "Woher Renly (Clearfell Encampment): Nach jedem Levelaufstieg gibt es neue Ware.");
    rig.has(true, "Greater Mana Flask holen Una (Clearfell Encampment)");
    rig.click("Kälte-Resistenz erhöhen");
    rig.has(true, "Count Geonor macht viel Kälteschaden. Nach den bisher gezeigten Teilen hast du etwa 12 %, gut sind 25 %.");
    rig.has(true, "Woher Clearfell: Beira töten und ihren Kopf benutzen, gibt +10 % für immer.");
    rig.has(true, "Una (Clearfell Encampment): Sapphire Ring, hat immer 20 bis 30 %.");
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
    for (var tip : app.advice().tips()) Checks.check0(!tip.where().isEmpty() && !tip.why().isEmpty(), "Tipp ohne Ort oder Grund: " + tip.title());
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
    groups(folder);
  }

  /** Die drei Gruppen auf der Seite des Charakters, und wie es weitergeht, wenn alle Teile bekannt sind. */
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
    order(rig, "Vor dem nächsten Boss", "Kälte-Resistenz erhöhen", "Bringt am meisten", "Crossbow ersetzen", "Ausrüstung vervollständigen", "Die restlichen Teile zeigen", "Dein Charakter");
    // Mit dem Tipp zum Boss sind es fünf, dahinter steht, wie viele fehlen
    int others = app.advice().beforeBoss().size() - 1;
    Checks.check(others > 4, "Genug Tipps für die Probe: " + titles(app.advice().tips()));
    rig.has(true, (others - 4) + " weitere anzeigen");
    rig.has(false, app.advice().beforeBoss().getLast().title());
    rig.click("1 weitere anzeigen");
    rig.has(true, app.advice().beforeBoss().getLast().title());
    rig.has(false, "weitere anzeigen");
    rig.has(false, "Neues Teil gefunden?");

    // Alles bekannt: Statt der fehlenden Teile steht dort, wie ein neues dazukommt. Als Tipp zählt das nicht.
    int before = app.advice().tips().size();
    for (var place : GearCheck.Place.values()) if (app.own().worn(place) == null) app.settings().set("teil.Talvi." + place.name().toLowerCase(), "nichts");
    app.refresh();
    Checks.check(app.advice().missing().isEmpty(), "Nichts unbekannt: " + app.advice().missing());
    order(rig, "Bringt am meisten", "Ausrüstung aktuell halten", "Neues Teil gefunden?", "Dein Charakter");
    rig.has(false, "Ausrüstung vervollständigen");
    rig.has(true, "Mit deinem vergleichen");
    Checks.check(app.advice().tips().stream().noneMatch(t -> t.topic() == Advice.Topic.SHOW) && before > 0, "Kein Tipp zum Zeigen mehr");
    rig.click("Neues Teil gefunden?");
    rig.has(true, "Anziehen Klick auf „Trage ich“.");
    Shots.save(Shots.shot(app, false), "gruppen-alles-bekannt");

    // Ein paar Level später fragt Vadem nach. Ein neues Teil macht die anderen nicht neuer, erst wenn alle neu sind, ist Ruhe.
    rig.line(": Talvi (Ranger) is now level 19");
    rig.click("Charakter");
    rig.has(false, "Trägst du inzwischen etwas Neues?");
    rig.line(": Talvi (Ranger) is now level 20");
    rig.has(true, "Trägst du inzwischen etwas Neues? Vadem rechnet noch mit deinen Teilen von Level 14");
    app.own().wear(GearCheck.Place.BOOTS, new Item(GearTest.BOOTS));
    rig.has(true, "Trägst du inzwischen etwas Neues?");
    rig.has(false, "Vadem rechnet noch mit deinen Teilen");
    rig.has(true, " Teile kennt Vadem noch von Level 14");
    for (var place : GearCheck.Place.values()) if (app.own().worn(place) != null) app.own().wear(place, app.own().worn(place));
    rig.has(false, "Trägst du inzwischen etwas Neues?");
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
    rig.click("Neues Teil gefunden?");
    rig.has(true, "Lies deinen Charakter noch einmal ein.");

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
    rig.click("Kurze Frage");
    rig.has(true, "Hast du den Wolfskopf von Beira");
    Checks.check(!app.route().missedBonuses().contains(beira), "Ohne Antwort gilt nichts als vergessen");
    rig.has(false, "Kälte-Resistenz nachholen");
    Shots.save0(rig.app, "frage");
    rig.click("Weiß ich nicht");
    rig.has(true, "So siehst du nach: Drück im Spiel P.");
    Shots.save0(rig.app, "frage-unsicher");
    rig.click("Später");
    rig.has(false, "Kurze Frage");
    rig.click("Charakter");
    rig.click("Dauerhafte Boni");
    rig.has(true, "Hast du die schon?");
    rig.has(true, "Halte die Maus darauf, dann steht da der Name.");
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
    rig.has(true, "Neuen Skill einbauen Rapid Shot, aus einem Uncut Skill Gem");
    rig.click("Skills Fragmentation Rounds, Rapid Shot");
    rig.has(true, "Rapid Shot (neu) Rechtsklick auf einen Uncut Skill Gem mit Level 5 oder höher, dann Rapid Shot auswählen. Support Gems: Multishot I, Fire Attunement.");
    rig.has(true, "Woher bekommst du Gems?");
    rig.has(true, "Das kommt ab Level 16");
    Shots.save(Shots.shot(rig.app, true), "skills");
    rig.click("Habe ich umgestellt");
    rig.has(false, "(neu) Rechtsklick");
    rig.click("Charakter");
    rig.has(false, "Neuen Skill einbauen");
    rig.line(": Talvi (Ranger) is now level 15");
    rig.has(false, "Neuen Skill einbauen");
    rig.line(": Talvi (Ranger) is now level 21");
    rig.has(true, "Neuen Skill einbauen Herald of Ash, aus einem Uncut Spirit Gem");
    rig.click("Skills Rapid Shot");
    rig.has(true, "Rapid Shot (geändert) Support Gems: Multishot II, Fresh Clip. Nimm heraus: Multishot I, Fire Attunement.");
    rig.has(true, "Fragmentation Rounds (fällt weg) Brauchst du nicht mehr.");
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

  static Path copy(Path folder, String from, String to) throws Exception {
    Files.createDirectories(folder.resolve(to).resolve("Builds"));
    for (String file : List.of("einstellungen.txt", "verlauf.txt", "Builds/Probe.build")) if (Files.exists(folder.resolve(from).resolve(file))) Files.copy(folder.resolve(from).resolve(file), folder.resolve(to).resolve(file));
    return folder.resolve(to);
  }
}
