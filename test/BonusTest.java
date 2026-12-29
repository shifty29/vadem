package vadem;

import java.awt.EventQueue;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Dauerhafte Boni: Ein Fund ist noch keine Abgabe, eine Lücke im Log ist kein fehlender Bonus, und erinnert wird, bis er wirklich da ist. */
public class BonusTest {
  private static Path folder;
  private static int rigs;

  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    Files.createDirectories(Shots.OUT);
    folder = Files.createTempDirectory("boni");
    EventQueue.invokeAndWait(() -> {
      try {
        lute();
        pairs();
        late();
        skipped();
        forge();
        answered();
        trial();
        inside();
        ascent();
        failed();
        checking();
        after();
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });
    System.out.println("Alles stimmt");
    System.exit(0);
  }

  private static void same(Object wanted, Object found, String what) {
    Checks.check(wanted.equals(found), what + ": " + found);
  }

  private static Rig rig(String... zones) throws Exception {
    String name = "rig" + ++rigs;
    var rig = new Rig(folder.resolve(name), folder.resolve(name + ".txt"), true);
    rig.app.allowUpdates(false);
    for (String zone : zones) {
      go(rig, zone);
      if (zone.equals("G1_1")) rig.rise("Talvi", "Ranger", 2, 5);
    }
    return rig;
  }

  private static void go(Rig rig, String zone) throws Exception {
    var section = rig.app.guide().section(zone);
    rig.pass(90);
    rig.zone(zone, section == null ? 22 : Math.max(1, section.level()), section != null && section.isTown() ? 1 : 100 + zone.hashCode() % 90);
  }

  private static List<String> missed(Rig rig) {
    return rig.app.route().missedBonuses().stream().map(s -> rig.app.route().todo(s).title()).toList();
  }

  private static Guide.Step step(Rig rig, String title) {
    return rig.app.guide().sections().stream().flatMap(s -> s.steps().stream()).filter(s -> s.title().equals(title)).findFirst().orElseThrow();
  }

  /** Vom Haus in den Ogham Farmlands bis zum Buch, mit dem Umweg über Akt 2. */
  private static void lute() throws Exception {
    System.out.println("-- Una's Lute: gefunden, vergessen, abgegeben");
    var rig = rig("G1_1", "G1_town", "G1_2");
    rig.line(": Talvi has received +10% to [Resistances|Cold Resistance].");
    go(rig, "G1_11");
    rig.line(": You have received 2 Passive Skill Points.");
    go(rig, "G1_13_1");
    rig.has(true, "Una's Lute holen\ndanach +2 Punkte im Passivbaum".replace("\n", " "));
    go(rig, "G1_town");
    rig.has(true, "Hast du Unas Laute dabei?");
    rig.click("Hast du Unas Laute dabei?");
    rig.has(true, "Sonst Una's Lute holen, Ogham Farmlands.");
    Shots.save(Shots.shot(rig.app, false), "laute-frage");
    go(rig, "G1_13_1");
    rig.click("Una's Lute holen");
    rig.clickBelow("Una's Lute holen", "Erledigt");
    same(List.of("The King in the Mists töten"), missed(rig), "Gefunden und noch im selben Gebiet drängt niemand, nur Freythorn ist ausgelassen");
    go(rig, "G1_town");
    rig.has(true, "Una die Laute geben");
    rig.has(false, "Hast du Unas Laute dabei?");
    for (String zone : List.of("G1_12", "G1_13_2", "G1_14", "G1_15")) go(rig, zone);
    Checks.check(missed(rig).contains("The King in the Mists töten"), "Ein ausgelassener Boss mit eigener Siegmeldung fehlt sicher, ohne Frage: " + missed(rig));
    rig.app.remember("haken " + step(rig, "The King in the Mists töten").key());
    Checks.check(!missed(rig).contains("Gembloom Skull benutzen") && rig.app.route().unclearBonuses().contains(step(rig, "Gembloom Skull benutzen")), "Danach ist offen, ob der Skull benutzt ist");
    rig.line("The Hooded One: Allow me to clear your mind.");
    go(rig, "G2_1");
    go(rig, "G2_town");
    Checks.check(missed(rig).contains("Una die Laute geben"), "In Akt 2 noch offen: " + missed(rig));
    rig.has(true, "Noch abzugeben");
    rig.has(true, "Una die Laute geben Clearfell Encampment");
    Shots.save(Shots.shot(rig.app, false), "laute-erinnerung");
    rig.click("Charakter");
    rig.has(true, "+2 Punkte im Passivbaum nachholen Una die Laute geben, Clearfell Encampment");
    rig.click("Dauerhafte Boni");
    order(rig, "Fehlt noch", "+2 Punkte im Passivbaum · Unas Laute Una die Laute geben, Clearfell Encampment", "Hast du", "+2 Punkte im Passivbaum · Crowbell The Crowbell töten, Hunting Grounds");
    rig.has(true, "Alle lassen sich nachholen, auch aus früheren Akten");
    go(rig, "G1_town");
    rig.click("Jetzt");
    rig.has(true, "Una die Laute geben");
    rig.has(false, "Noch abzugeben");
    rig.line(": You have received 2 Passive Skill Points.");
    rig.has(false, "Una die Laute geben");
    go(rig, "G2_town");
    Checks.check(!missed(rig).contains("Una die Laute geben"), "Danach fehlt er nicht mehr");
    rig.click("Charakter");
    rig.click("Dauerhafte Boni");
    order(rig, "Hast du", "+2 Punkte im Passivbaum · Unas Laute Una die Laute geben, Clearfell Encampment");
    Shots.save(Shots.shot(rig.app, false), "laute-danach");
  }

  private static void order(Rig rig, String... wanted) {
    int at = -1;
    for (String text : wanted) {
      int found = rig.texts().subList(at + 1, rig.texts().size()).indexOf(text);
      Checks.check(found >= 0, "Danach steht da: " + text + (found < 0 ? " fehlt in " + rig.texts() : ""));
      at += found + 1;
    }
  }

  /** Für jedes Paar: Der Fund allein ist kein Bonus, die Abgabe schließt beides ab. */
  private static void pairs() throws Exception {
    System.out.println("-- Jeder Fund mit seiner Abgabe");
    var guide = rig().app.guide();
    for (var pair : guide.finds().entrySet()) {
      var delivery = pair.getKey();
      var find = pair.getValue();
      var rig = rig("G1_1", "G1_town", find.section().id());
      var app = rig.app;
      Checks.check0(app.route().titleOf(delivery).equals(delivery.get("dabei")), "Vor dem Fund: " + app.route().titleOf(delivery));
      app.remember("haken " + find.key());
      Checks.check0(!app.progress().isDone(delivery) && app.route().titleOf(delivery).equals(delivery.title()), "Der Fund zählt schon als Bonus: " + delivery.key());
      if (!delivery.section().id().equals(rig.app.progress().zone)) go(rig, delivery.section().id());
      Checks.check0(app.route().here(false).contains(delivery), "Bei der Abgabe steht sie nicht da: " + delivery.key());
      go(rig, "G1_2");
      Checks.check0(!app.progress().isDone(delivery), "Einmal dort gewesen reicht nicht: " + delivery.key());
      app.remember("haken " + delivery.key());
      Checks.check0(app.progress().isDone(delivery) && app.progress().isDone(find), "Abgegeben: " + delivery.key());
      var straight = rig("G1_1", "G1_town", find.section().id());
      straight.app.remember("haken " + delivery.key());
      Checks.check0(straight.app.progress().isDone(find), "Wer abgibt, hatte es auch: " + find.key());
    }
    System.out.println("ok  " + guide.finds().size() + " Paare aus Fund und Abgabe");
  }

  private static void late() throws Exception {
    System.out.println("-- Das Log beginnt in Akt 3");
    var rig = rig("G3_town", "G3_2_1");
    rig.line(": Talvi (Deadeye) is now level 36");
    go(rig, "G3_town");
    same(List.of(), missed(rig), "Nichts gilt als fehlend");
    int before = rig.app.route().earlierBonuses().size();
    Checks.check(before > 10, "Aber alles davor als offen: " + before);
    rig.has(true, "Hast du bis dahin alle dauerhaften Boni geholt? Es geht um " + before);
    Shots.save(Shots.shot(rig.app, false), "boni-frueher");
    rig.click("Einzeln durchgehen");
    rig.has(true, "Was dein Charakter vorher gemacht hat, steht nicht im Log.");
    rig.click("Jetzt");
    rig.click("Ja, alle");
    same(0, rig.app.route().earlierBonuses().size(), "Nach einer Antwort noch offen");
    rig.has(false, "Offene Frage");
    // Was danach kommt, kennt Vadem genau.
    go(rig, "G3_5");
    go(rig, "G3_10_Airlock");
    go(rig, "G3_6_1");
    go(rig, "G3_6_2");
    go(rig, "G3_7");
    go(rig, "G3_town");
    Checks.check(rig.app.route().nearBoss() == null, "Von G3_7 aus liegt der Endboss noch zu weit weg");
    same("Zweite Aufstiegsprüfung: Trial of Chaos", rig.app.route().openQuestion().title(), "Noch keine Bevorzugung der Bossresistenz");
    rig.click("Ja");
    same("Blackjaw, the Remnant töten", rig.app.route().openQuestion().title(), "Die Frage zum eigenen Bonus bleibt erhalten");
  }

  private static void forge() throws Exception {
    var rig = rig();
    // Die Logzeilen müssen zeitlich vor dem eigenen Klick liegen, auch bei erneutem Einlesen.
    rig.pass(-1200);
    go(rig, "G1_12");
    rig.rise("Test", "Mercenary", 11, 12);
    rig.zone("G1_town", 15, 1);
    for (String id : List.of("G1_13_1", "G1_13_2", "G1_13_2", "G1_13_2")) go(rig, id);
    rig.zone("G1_town", 15, 1);
    rig.line("Varric: A word, if you have a moment");
    var goal = step(rig, "Renly das Werkzeug geben");
    var find = step(rig, "Smithing Tools für Renly holen");
    var p = rig.app.progress();
    Checks.check(!p.hasBench() && !p.isDone(goal) && !p.isDone(find), "Rückweg und beiläufiger NPC-Dialog belegen weder Fund noch Abgabe");
    rig.app.guideWindow().show(GuideWindow.Tab.HERO, "boni");
    rig.click("Salvage Bench");
    rig.has(true, "Die Truhe brauchst du dafür nicht");
    Shots.save0(rig.app, "werkbank");
    rig.click("Werkbank schon nutzbar");
    Checks.check(p.hasBench() && p.isDone(goal) && p.isDone(find), "Nutzbare Werkbank beendet den Umweg");
    Checks.check(!p.isTicked(goal) && !p.isTicked(find), "Keine erfundene Abgabe oder Abholung");
    rig.has(true, "Werkbank nutzbar");
    var again = new Rig(AdviceTest.copy(folder, "rig" + rigs, "nochmal"), rig.log, true);
    Checks.check(again.app.progress().hasBench(), "Werkbank auch nach Neustart gemerkt");
    rig.app.remember("offen " + goal.key());
    Checks.check(!p.hasBench() && !p.isDone(goal) && !p.isDone(find), "Antwort lässt sich zurücknehmen");
  }

  private static void skipped() throws Exception {
    System.out.println("-- Von Anfang an dabei und etwas ausgelassen");
    var rig = rig("G1_1", "G1_town", "G1_2", "G1_4", "G1_11", "G1_13_1", "G1_13_2", "G1_town");
    Checks.check(missed(rig).contains("The Crowbell töten"), "The Crowbell fehlt sicher: " + missed(rig));
    rig.has(false, "Hast du den Wolfskopf von Beira");
    rig.click("Ja, weiter");
    rig.has(true, "Hast du den Wolfskopf von Beira");
    rig.has(false, "Was dein Charakter vorher gemacht hat");
    rig.has(true, "Hast du Renlys Werkzeug dabei?");
    rig.click("Weiß ich nicht");
    rig.has(true, "Head of the Winter Wolf");
    rig.click("Nein");
    Checks.check(missed(rig).contains("Beira töten und ihren Kopf benutzen"), "Nach „Nein“ steht es bei den Tipps");
    // Meldet das Spiel den Bonus, kommt die Frage nicht noch einmal.
    go(rig, "G1_2");
    rig.line(": Talvi has received +10% to [Resistances|Cold Resistance].");
    go(rig, "G1_town");
    rig.has(false, "Wolfskopf");
    // Die Abgabe bei Renly meldet das Spiel nicht. Gefragt wird erst, wenn man weiter ist.
    go(rig, "G1_14");
    go(rig, "G1_15");
    rig.line("The Hooded One: Allow me to clear your mind.");
    go(rig, "G2_1");
    go(rig, "G2_town");
    var asked = rig.app.route().openQuestion();
    same("Renly das Werkzeug geben", asked.title(), "In Akt 2 fragt Vadem danach");
    rig.click("Nein");
    Checks.check(missed(rig).contains("Smithing Tools für Renly holen"), "Nach „Nein“ geht es beim Fundort los: " + missed(rig));
    go(rig, "G1_town");
    go(rig, "G2_town");
    Checks.check(missed(rig).contains("Smithing Tools für Renly holen"), "Ein Besuch in der Stadt ändert daran nichts");
    go(rig, "G1_13_2");
    go(rig, "G2_town");
    Checks.check(rig.app.route().openQuestion() == null || !rig.app.route().openQuestion().title().equals("Renly das Werkzeug geben"), "Wer am Fundort nur durchläuft, wird nicht wieder gefragt");
    go(rig, "G1_13_2");
    rig.pass(400);
    go(rig, "G2_town");
    same("Renly das Werkzeug geben", rig.app.route().openQuestion().title(), "Wer lange dort war, wird noch einmal gefragt");
    rig.click("Nein");
    go(rig, "G1_13_2");
    rig.pass(400);
    go(rig, "G2_town");
    Checks.check(missed(rig).contains("Smithing Tools für Renly holen"), "Nach dem zweiten Nein ist Ruhe");
  }

  /** Beira: Das Nein gilt beim Durchlaufen weiter. Ein neuer Kampf, eine Meldung oder der Spieler selbst ändern es. */
  private static void answered() throws Exception {
    System.out.println("-- Ein Nein bleibt ein Nein");
    String question = "Hast du den Wolfskopf von Beira";
    var bonus = "Beira töten und ihren Kopf benutzen";
    var rig = rig("G1_1", "G1_2", "G1_town");
    rig.has(true, question);
    rig.click("Nein");
    for (int i = 0; i < 3; i++) {
      go(rig, "G1_2");
      rig.pass(90);
      go(rig, "G1_town");
      rig.has(false, question);
    }
    Checks.check(missed(rig).contains(bonus), "Es steht weiter bei dem, was fehlt");
    // Beira spricht: Das ist ein neuer Kampf, danach lohnt die Frage.
    go(rig, "G1_2");
    rig.line("Beira of the Rotten Pack: Feast!");
    go(rig, "G1_town");
    rig.has(true, question);
    rig.click("Nein");
    go(rig, "G1_2");
    go(rig, "G1_town");
    rig.has(false, question);
    // Der Spieler kann seine Antwort jederzeit ändern.
    rig.click("Charakter");
    rig.click("Dauerhafte Boni");
    rig.click("+10 % Kälte-Resistenz");
    rig.clickBelow("+10 % Kälte-Resistenz", "Erledigt");
    Checks.check(missed(rig).stream().noneMatch(bonus::equals), "Von Hand berichtigt");
    // Mitspieler, die zufällig so heißen, sind kein Kampf.
    var other = rig("G1_1", "G1_2", "G1_town");
    other.click("Nein");
    go(other, "G1_4");
    other.line("Beira: hallo");
    go(other, "G1_town");
    other.has(false, question);
    // „Ja“ und „Später“ bleiben, wie sie waren.
    var yes = rig("G1_1", "G1_2", "G1_town");
    yes.click("Ja");
    go(yes, "G1_2");
    go(yes, "G1_town");
    yes.has(false, question);
  }

  /** Wer in einer Aufstiegsprüfung steht, braucht die Regeln dort und nicht den nächsten Schritt der Hauptquest. */
  private static void inside() throws Exception {
    System.out.println("-- In der Aufstiegsprüfung");
    var rig = rig("G1_1", "G1_town", "G2_1", "G2_town", "G2_10_2", "G2_town", "G2_2", "G2_3", "G2_town");
    String quest = rig.app.route().next().title();
    rig.has(true, "Aufstiegsprüfung: Trial of the Sekhemas Aufstiegsklasse und 2 Punkte");
    for (String zone : List.of("G2_13", "Sanctum_1_Foyer_1", "Sanctum_1")) {
      go(rig, zone);
      same("Aufstiegsprüfung: Trial of the Sekhemas", rig.app.route().next().title(), "In " + zone + " ist sie dran");
    }
    rig.has(true, "Treffer kosten Honour");
    rig.has(true, "so oft du willst");
    rig.has(false, "Hin ");
    Shots.save(Shots.shot(rig.app, false), "in-der-pruefung");
    rig.click("klein");
    same("Aufstiegsprüfung: Trial of the Sekhemas", rig.brief(), "Klein steht dasselbe");
    rig.click("gross");
    rig.line("Successfully allocated passive skill id: AscendancyRanger1Start, name: Deadeye");
    same(quest, rig.app.route().next().title(), "Mit gewählter Klasse geht es wieder mit der Hauptquest weiter");

    var chaos = rig("G1_1", "G3_3", "G3_5", "G3_10_Airlock", "G3_10");
    same("Zweite Aufstiegsprüfung: Trial of Chaos", chaos.app.route().next().title(), "In der zweiten Prüfung ebenso");
    chaos.has(true, "die Versuche sind nicht begrenzt");
    chaos.has(false, "Habe ich");
  }

  /** Eine ausgelassene Aufstiegsklasse ist der größte Mangel und steht deshalb vor den anderen Boni. */
  private static void ascent() throws Exception {
    System.out.println("-- Ohne Aufstiegsklasse");
    var rig = rig("G1_1", "G1_town", "G2_1", "G2_town", "G2_10_2", "G2_town", "G2_2", "G2_3", "G2_town", "G2_5_1", "G2_town");
    Checks.check(tips(rig).stream().noneMatch(t -> t.contains("Aufstiegsklasse")), "In Akt 2 ist noch Zeit");
    for (String zone : List.of("G3_town", "G3_3", "G3_5", "G3_6_1", "G3_town")) go(rig, zone);
    var tips = tips(rig).stream().filter(t -> !t.contains("Passivbaum verteilen")).toList();
    same("Aufstiegsklasse holen", tips.getFirst(), "Ab Akt 3 steht sie oben");
    go(rig, "G2_town");
    go(rig, "G2_13");
    go(rig, "G3_town");
    Checks.check(!tips(rig).contains("Aufstiegsklasse holen") && rig.app.route().unclearBonuses().stream().anyMatch(s -> s.title().equals("Aufstiegsprüfung: Trial of the Sekhemas")), "Wer dort war, wird gefragt statt erinnert");
    rig.line("Successfully allocated passive skill id: AscendancyRanger1Start, name: Deadeye");
    Checks.check(rig.app.route().unclearBonuses().stream().noneMatch(s -> s.title().startsWith("Aufstiegsprüfung")), "Mit der Klasse ist auch das geklärt");
  }

  /** Eine Prüfung zählt als ein Ort, auch wenn ihre Etagen verschiedene Gebiete sind. */
  private static void failed() throws Exception {
    System.out.println("-- In der Prüfung gescheitert");
    var rig = rig("G1_1", "G1_town", "G2_1", "G2_town", "G2_2", "G2_3", "G2_town", "Sanctum_1_Foyer_1", "Sanctum_1");
    rig.line(": Talvi has been slain.");
    rig.has(false, "-mal gestorben");
    go(rig, "Sanctum_1_Foyer_1");
    go(rig, "Sanctum_1");
    rig.line(": Talvi has been slain.");
    rig.has(true, "2-mal gestorben: Das hilft");
    rig.has(true, "Mit ein paar Leveln mehr wiederkommen");
    go(rig, "Sanctum_1_Foyer_1");
    go(rig, "G2_town");
    rig.has(true, "2-mal gestorben in Trial of the Sekhemas");
    // Nennt das Spiel danach noch die Grundklasse, ist sicher, dass die Prüfung nicht geschafft ist.
    go(rig, "G3_town");
    Checks.check(!tips(rig).contains("Aufstiegsklasse holen"), "Wer dort war, hat sie vielleicht");
    rig.line(": Talvi (Ranger) is now level 6");
    Checks.check(tips(rig).contains("Aufstiegsklasse holen"), "Heißt er beim Aufstieg noch Ranger, fehlt sie sicher");
  }

  /** Der Rat zum Nachsehen passt zum Bonus: Punkte haben im Ring kein Symbol. */
  private static void checking() throws Exception {
    System.out.println("-- Wo man nachsieht");
    var rig = rig("G3_3");
    rig.rise("Talvi", "Ranger", 35, 36);
    go(rig, "G3_town");
    rig.app.guideWindow().show(GuideWindow.Tab.HERO, "boni");
    rig.has(false, "eins für jeden Bonus");
    rig.has(true, "Punkte im Passivbaum haben dort kein Symbol.");
    rig.click("+10 % Kälte-Resistenz");
    rig.has(true, "Such im Ring nach „Head of the Winter Wolf“");
    for (var step : rig.app.route().unclearBonuses()) {
      String text = rig.app.route().lookUp(step);
      Checks.check0(!text.contains("Findest du ,") && (step.marks().isEmpty() ? !text.startsWith(Route.IN_RING) : text.startsWith(Route.IN_RING) || !step.get("nachsehen").isEmpty()), step.title() + ": " + text);
    }
    var bell = step(rig, "The Crowbell töten");
    Checks.check(rig.app.route().lookUp(bell).endsWith("Ist das bei Hunting Grounds grau, hast du ihn."), "Bei Punkten die Weltkarte: " + rig.app.route().lookUp(bell));
  }

  /** Zwischen Kampagne und erster Karte steht einmal da, was liegen blieb. */
  private static void after() throws Exception {
    System.out.println("-- Nach der Kampagne");
    var rig = rig("G1_1", "G1_town", "G2_town", "G3_town", "G4_town", "G5_town", "G6_town", "G6_6_2", "G_Endgame_Town");
    int missed = rig.app.route().missedBonuses().size();
    rig.click(missed + " dauerhafte Boni aus der Kampagne fehlen noch");
    rig.has(true, "Alle lassen sich nachholen");
    rig.click("Jetzt");
    rig.zone("MapAugury", 65, 77);
    rig.zone("G_Endgame_Town", 65, 1);
    rig.has(false, "aus der Kampagne fehlen noch");
    var full = rig("G1_1", "G6_town", "G6_6_2", "G_Endgame_Town");
    for (var step : full.app.route().bonuses()) full.app.remember("haken " + step.key());
    full.app.refresh();
    full.has(false, "aus der Kampagne");
  }

  private static List<String> tips(Rig rig) {
    return rig.app.advice().tips().stream().map(Advice.Tip::title).toList();
  }

  private static void trial() throws Exception {
    System.out.println("-- Zweite Aufstiegsprüfung");
    var rig = rig("G1_1", "G3_3", "G3_5");
    rig.has(true, "The Temple of Chaos: Wegpunkt holen Zugang zur Trial of Chaos");
    go(rig, "G3_10_Airlock");
    rig.has(true, "Abstecher für +2 Punkte in der Aufstiegsklasse\nZweite Aufstiegsprüfung: Trial of Chaos");
    rig.has(false, "Das gibt: ");
    rig.click("Mehr dazu");
    rig.has(true, "Ob der Schlüssel neue Punkte bringt, steht an ihm selbst.");
    Shots.save(Shots.shot(rig.app, false), "trial-of-chaos");
    var trial = step(rig, "Zweite Aufstiegsprüfung: Trial of Chaos");
    for (String id : List.of("AscendancyRanger1Start", "AscendancyRanger1Small1", "AscendancyRanger1Notable1", "AscendancyRanger1Notable1Option")) rig.line("Successfully allocated passive skill id: " + id + ", name: X");
    Checks.check(rig.app.progress().isOpen(trial), "Zwei Punkte aus Akt 2 beweisen nichts, auch wenn einer davon eine Auswahl mitbringt");
    rig.line("Successfully allocated passive skill id: AscendancyRanger1Small2, name: X");
    Checks.check(rig.app.progress().isDone(trial), "Ein vierter Punkt kommt erst aus der zweiten Prüfung");
    rig.line("Successfully unallocated passive skill id: AscendancyRanger1Small2, name: X");
    Checks.check(rig.app.progress().isDone(trial), "Zurückgenommen bleibt sie geschafft");

    var later = rig("G1_1", "G3_3", "G3_5", "G3_6_1", "G3_6_2", "G3_7", "G4_town");
    Checks.check(missed(later).contains(trial.title()), "Wer nie dort war, wird daran erinnert");
    later.click("Charakter");
    later.app.guideWindow().show(GuideWindow.Tab.HERO, "boni");
    later.has(true, "+2 Punkte in der Aufstiegsklasse Zweite Aufstiegsprüfung: Trial of Chaos, The Temple of Chaos");
  }
}
