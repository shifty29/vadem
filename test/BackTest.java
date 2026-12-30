package vadem;

import java.awt.EventQueue;
import java.awt.event.MouseWheelEvent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Nachlesen und zurück: Was offen ist, bleibt offen, „Zurück“ führt an dieselbe Stelle, und jeder Begriff ist mit zwei Klicks da. */
public class BackTest {
  private static final String MACE = "Item Class: Two Hand Maces\nRarity: Rare\nGale Song\nForge Maul\n--------\nPhysical Damage: 70-120\nCritical Hit Chance: 5.00%\nAttacks per Second: 1.10\n--------\nRequires: Level 11, 25 Str\n--------\nItem Level: 16\n--------\n61% increased Physical Damage\n";
  private static final String RING = "Item Class: Rings\nRarity: Rare\nRune Loop\nSapphire Ring\n--------\nItem Level: 14\n--------\n+25% to Cold Resistance (implicit)\n--------\n+20 to maximum Life\n";
  private static Path folder;
  private static int rigs;

  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    Files.createDirectories(Shots.OUT);
    folder = Files.createTempDirectory("zurueck");
    EventQueue.invokeAndWait(() -> {
      try {
        hierarchy();
        reading();
        nothingOpen();
        step();
        small();
        compared();
        terms();
        areas();
        ahead();
        legend();
        ways();
        more();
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

  private static Rig rig(int level, String... zones) throws Exception {
    String name = "rig" + ++rigs;
    var rig = new Rig(folder.resolve(name), folder.resolve(name + ".txt"), true);
    rig.app.allowUpdates(false);
    rig.app.allowItems(true);
    go(rig, "G1_1");
    rig.rise("Talvi", "Ranger", 2, level);
    for (String zone : zones) go(rig, zone);
    return rig;
  }

  private static void go(Rig rig, String zone) throws Exception {
    var section = rig.app.guide().sections().stream().filter(s -> s.id().equals(zone)).findFirst().orElse(null);
    rig.pass(40);
    rig.zone(zone, section == null ? 20 : Math.max(1, section.level()), section != null && section.isTown() ? 1 : 100 + Math.abs(zone.hashCode() % 90));
  }

  private static int scroll(Rig rig) {
    return rig.app.guideWindow().board().scroll();
  }

  private static void wheel(Rig rig, int turns) {
    var board = rig.app.guideWindow().board();
    board.dispatchEvent(new MouseWheelEvent(board, MouseWheelEvent.MOUSE_WHEEL, 0, 0, 50, 300, 0, false, MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, turns));
  }

  private static void picture(Rig rig, String name) throws Exception {
    Shots.save(Shots.shot(rig.app, false), "zurueck-" + name);
  }

  private static void hierarchy() throws Exception {
    var rig = rig(14, "G1_town", "G1_11");
    var window = rig.app.guideWindow();
    rig.click("Nachschlagen");
    rig.click("Handbuch");
    rig.click("Währung");
    rig.click("Charakter");
    rig.has(false, "‹ Zurück");
    rig.click("Nachschlagen");
    rig.has(false, "‹ Zurück");
    rig.click("Charakter");
    window.show(GuideWindow.Tab.HERO, BuildPage.SKILLS);
    for (int i = 0; i < 4; i++) {
      rig.click("Passivbaum");
      rig.click("Schaden");
      rig.click("Spielweise");
    }
    rig.click("‹ Zurück");
    rig.has(false, "‹ Zurück");
    rig.has(true, "Ausrüstung");
    rig.click("Ausrüstung");
    window.show(GuideWindow.Tab.HERO, BuildPage.TREE);
    rig.click("Schaden");
    rig.click("Ausrüstung");
    rig.has(true, "Mehrere Teile erfassen");
    rig.click("‹ Zurück");
    rig.has(false, "‹ Zurück");
    rig.click("Ausrüstung");
    rig.app.showItem(Copied.of(RING));
    rig.click("Trage ich, links");
    rig.click("‹ Zurück");
    rig.has(false, "‹ Zurück");
    rig.has(false, "Trage ich, links");
    rig.click("Jetzt");
    rig.has(false, "‹ Zurück");
  }

  private static void reading() throws Exception {
    System.out.println("-- Im Ladebildschirm im Handbuch lesen");
    var rig = rig(14, "G1_town", "G1_11");
    rig.click("Nachschlagen");
    rig.click("Handbuch");
    rig.click("Währung");
    wheel(rig, 4);
    int place = scroll(rig);
    Checks.check(place > 0, "Die Seite lässt sich rollen: " + place);
    go(rig, "G1_13_1");
    rig.has(true, "Macht aus weiß blau.");
    same(place, scroll(rig), "An derselben Stelle");
    rig.has(true, "Jetzt neu");
    picture(rig, "gelesen");
    rig.click("regler");
    rig.has(false, "Macht aus weiß blau.");
    rig.click("regler");
    rig.has(true, "Macht aus weiß blau.");
    same(place, scroll(rig), "Nach den Einstellungen auch");
    rig.click("klein");
    rig.click("gross");
    same(place, scroll(rig), "Nach dem Verkleinern auch");
    rig.click("‹ Zurück");
    rig.has(true, "Handbuch Händler, Währung, Skills, Resistenzen");
    rig.click("Jetzt");
    rig.has(false, "‹ Zurück");
    rig.has(false, "Jetzt neu");
    rig.has(true, "Hauptweg");
    rig.has(true, "Ogham Farmlands");
    same(0, scroll(rig), "Der neue Schritt steht oben");
    picture(rig, "jetzt");
    go(rig, "G1_town");
    rig.click("Jetzt");
    rig.has(false, "‹ Zurück");
  }

  private static void nothingOpen() throws Exception {
    System.out.println("-- Nichts geöffnet");
    var rig = rig(14, "G1_town", "G1_11");
    wheel(rig, 2);
    go(rig, "G1_13_1");
    same("G1_13_1", rig.app.route().next().section().id(), "Der neue Schritt ist sofort da");
    same(0, scroll(rig), "Von oben");
    rig.has(false, "‹ Zurück");
    rig.has(false, "Jetzt neu");
  }

  private static void step() throws Exception {
    System.out.println("-- Ein aufgeklappter Schritt");
    var rig = rig(12, "G1_town", "G1_2", "G1_4", "G1_5", "G1_6", "G1_7", "G1_8", "G1_9", "G1_11");
    rig.click("The Crowbell töten");
    rig.has(true, "Schwingtür");
    rig.click("Nachschlagen");
    rig.click("Handbuch");
    rig.click("Jetzt");
    rig.has(true, "Schwingtür");
    go(rig, "G1_town");
    go(rig, "G1_11");
    rig.has(true, "Schwingtür");
    same("The Crowbell töten", rig.app.guideWindow().focus().title(), "Karte und kleine Ansicht zeigen denselben Schritt");
    rig.click("Eingang zu Freythorn finden");
    rig.has(false, "Schwingtür");
    go(rig, "G1_13_1");
    go(rig, "G1_11");
    rig.has(false, "Heuschrecken");
  }

  private static void small() throws Exception {
    System.out.println("-- Verkleinert oder weggeklickt liest niemand");
    var rig = rig(14, "G1_town", "G1_11");
    rig.click("Nachschlagen");
    rig.click("Handbuch");
    rig.click("klein");
    go(rig, "G1_13_1");
    rig.click("gross");
    rig.has(true, "Hauptweg");
    rig.has(false, "‹ Zurück");
    var narrow = rig(30, "G1_town", "G1_11");
    narrow.click("klein");
    same("Ausgang zu Ogham Farmlands finden", narrow.brief(), "Klein steht der Schritt da");
    picture(narrow, "klein-kurz");
    // Verglichen wird nur der Schritt selbst, ohne eine Zeile zu einem Bonus darunter.
    go(narrow, "G1_14");
    same(List.of(narrow.app.route().next().title()), narrow.texts().subList(6, narrow.texts().size()), "Hier steht klein nur der Schritt");
    int one = Shots.shot(narrow.app, false).getHeight();
    // Der Schritt hat klein die ganze Breite. Dieser hier ist der längste der Kampagne und passt trotzdem nicht in eine Zeile.
    String longest = narrow.app.guide().sections().stream().filter(s -> s.act() < Atlas.ACT).flatMap(s -> s.steps().stream()).filter(Guide.Step::isStory).map(Guide.Step::title).max(java.util.Comparator.comparingInt(String::length)).orElseThrow();
    for (var section : narrow.app.guide().sections()) if (section.act() == 4 && !narrow.brief().equals(longest)) {
      go(narrow, section.id());
      for (var step : section.steps()) if (step.isStory() && !step.title().equals(longest)) narrow.app.remember("haken " + step.key());
      narrow.app.refresh();
    }
    same(longest, narrow.brief(), "Danach dieser");
    int two = Shots.shot(narrow.app, false).getHeight();
    Checks.check(two > one, "Ein langer Schritt bekommt klein eine zweite Zeile: " + one + ", " + two);
    picture(narrow, "klein-lang");
  }

  private static void compared() throws Exception {
    System.out.println("-- Der letzte Vergleich");
    var rig = rig(20, "G1_town", "G1_11");
    var app = rig.app;
    app.showItem(Copied.of(MACE));
    rig.has(true, "Gale Song");
    go(rig, "G1_13_1");
    rig.has(true, "Gale Song");
    rig.click("Jetzt");
    go(rig, "G1_town");
    rig.click("Charakter");
    rig.click("Ausrüstung");
    rig.has(true, "Zuletzt gezeigt Gale Song");
    picture(rig, "zuletzt");
    rig.click("Zuletzt gezeigt");
    rig.click("Wann Waffenschaden zählt");
    rig.has(true, "Falsche Waffenart");
    picture(rig, "waffenschaden");
    rig.click("‹ Zurück");
    rig.has(true, "Gale Song");
    rig.click("‹ Zurück");
    rig.has(true, "Zuletzt gezeigt Gale Song");
    app.showItem(Copied.of(RING));
    rig.click("Trage ich, links");
    rig.has(true, "Zuletzt gezeigt Rune Loop");
    rig.has(true, "Rune Loop Ring links Prüfen");
    rig.click("Rune Loop Ring links");
    rig.has(true, "Rune Loop Ring links · Sapphire Ring · ");
    rig.click("‹ Zurück");
    rig.has(false, "Trage ich, links");
    app.showItem(Copied.of(""));
    rig.click("‹ Zurück");
    // Ein Druck, bei dem nichts dort lag, nimmt den letzten Vergleich nicht weg. So steht es auch unter „Ausrüstung“: bis man ein anderes kopiert.
    rig.has(true, "Zuletzt gezeigt Rune Loop");
    app.showItem(Copied.of(MACE));
    rig.click("‹ Zurück");
    rig.has(false, "Zuletzt gezeigt Rune Loop");
    var saved = Files.readString(rig.data.resolve("einstellungen.txt")) + Files.readString(rig.data.resolve("verlauf.txt"));
    Checks.check(!saved.contains("Gale Song"), "Gespeichert wird der bloß angesehene Gegenstand nicht");
  }

  private static void terms() throws Exception {
    System.out.println("-- Begriffe von A bis Z");
    var rig = rig(14, "G1_town", "G1_11");
    rig.click("Nachschlagen");
    picture(rig, "nachschlagen");
    rig.click("Begriffe von A bis Z");
    picture(rig, "begriffe");
    wheel(rig, 6);
    int place = scroll(rig);
    rig.click("Rüstung");
    rig.has(true, "Macht körperliche Treffer kleiner");
    picture(rig, "begriff");
    rig.click("Rüstung, Ausweichen und Energieschild");
    rig.has(true, "Ein Teil der Treffer geht ganz daneben.");
    picture(rig, "ruestung");
    rig.click("‹ Zurück");
    rig.click("‹ Zurück");
    same(place, scroll(rig), "Zurück an derselben Stelle der Liste");
    rig.click("Regal Orb");
    rig.has(true, "Macht aus einem blauen Teil ein gelbes");
    var all = rig.app.terms().all();
    for (int i = 0; i < all.size(); i++) {
      rig.app.guideWindow().show(GuideWindow.Tab.LOOKUP, "begriff " + i);
      Checks.check0(rig.texts().contains(all.get(i).name()) && rig.texts().contains(all.get(i).text()), "Begriff ohne Erklärung: " + all.get(i).name());
      if (!all.get(i).page().isEmpty()) {
        rig.click(all.get(i).page());
        Checks.check0(rig.texts().contains(all.get(i).page()) && !rig.texts().contains(all.get(i).name()), "Seite zu " + all.get(i).name());
      }
    }
    System.out.println("ok  " + all.size() + " Begriffe von " + all.getFirst().name() + " bis " + all.getLast().name());
    // Karten vor dem Einsetzen nachschlagen: Boss, Versuche, und zurück an dieselbe Stelle
    var charts = rig(66, "G_Endgame_Town");
    charts.click("Nachschlagen");
    charts.click("Nach der Kampagne");
    charts.click("Alle Karten von A bis Z");
    charts.click("Alpine Ridge");
    charts.has(true, "Revives Available");
    charts.has(false, "nur einen Versuch");
    charts.click("‹ Zurück");
    wheel(charts, 3);
    int at = scroll(charts);
    charts.click("Sacred Reservoir");
    charts.has(true, "Du hast nur einen Versuch. Stirbst du dort");
    picture(charts, "atlaskarte");
    charts.click("‹ Zurück");
    same(at, scroll(charts), "Zurück an derselben Stelle der Kartenliste");
    picture(charts, "atlaskarten");
    System.out.println("   Von einem Tipp zur Erklärung und zurück zum aufgeklappten Tipp");
    var behind = rig(5, "G1_town", "G1_11");
    behind.click("Charakter");
    behind.click("Ein oder zwei Level aufsteigen");
    behind.click("Gebietslevel und dein Level");
    behind.has(true, "Sind zwei Level stärker als ihr Gebiet.");
    behind.click("‹ Zurück");
    behind.has(true, "Du bist Level 5, das Gebiet hat Level 10.");
  }

  private static void areas() throws Exception {
    System.out.println("-- Gebiete ohne eigene Schritte");
    var rig = rig(20, "G1_town");
    int count = 0;
    for (String line : Files.readAllLines(Path.of("programm/daten/gebiete.txt"))) {
      if (line.isBlank() || line.startsWith("#")) continue;
      String[] parts = line.split(" \\| ");
      go(rig, parts[0]);
      Checks.check0(rig.texts().getFirst().equals(parts[1]), parts[0] + " heißt " + rig.texts().getFirst());
      count++;
    }
    System.out.println("ok  " + count + " Gebiete mit Namen");
    System.out.println("   Am geschlossenen Tor vor Traitor's Passage");
    var gates = rig(18, "G2_1", "G2_town", "G2_10_1", "G2_10_2");
    gates.pass(90);
    go(gates, "G2_town");
    gates.click("Ja, weiter");
    same("Risu und Asala ansprechen", gates.app.route().next().title(), "Vorher");
    go(gates, "G2_3a");
    same("The Halani Gates", gates.texts().getFirst(), "Überschrift");
    gates.has(true, "Das Tor ist beim ersten Besuch zu, das gehört so.");
    same("Risu und Asala ansprechen", gates.app.route().next().title(), "Das Tor zählt nicht als Weg hinein");
    picture(gates, "tor");
    go(gates, "G2_town");
    same("Risu und Asala ansprechen", gates.app.route().next().title(), "Zurück in der Stadt");
    go(gates, "G2_2");
    same("Ausgang zu The Halani Gates finden", gates.app.route().next().title(), "In Traitor's Passage");
    go(gates, "G2_3");
    same("Asala rufen und drei Tore öffnen", gates.app.route().next().title(), "Oben auf dem Tor");
  }

  private static void ahead() throws Exception {
    System.out.println("-- Ein späteres Gebiet ansehen");
    var rig = rig(12, "G1_town", "G1_2", "G1_4", "G1_11");
    String before = rig.app.route().next().key();
    rig.app.guideWindow().show(GuideWindow.Tab.LOOKUP, "akt 3");
    rig.click("Utzaal");
    rig.has(true, "Vorschau, du bist in Akt 1.");
    rig.click("Viper Napuatzi töten");
    picture(rig, "vorschau");
    same(before, rig.app.route().next().key(), "Der nächste Schritt bleibt");
    rig.app.guideWindow().show(GuideWindow.Tab.LOOKUP, "akt 1");
    rig.click("Ogham Village");
    rig.has(true, "Vorschau, hier warst du noch nicht.");
    rig.app.guideWindow().show(GuideWindow.Tab.LOOKUP, "akt 1");
    rig.click("Hunting Grounds");
    rig.has(false, "Vorschau");
  }

  /** Wer „Mehr dazu“ anklickt, bekommt auch mehr zu lesen, bei jedem Schritt der Kampagne und des Endgames. */
  private static void more() throws Exception {
    System.out.println("-- Hinter jedem „Mehr dazu“ steht etwas");
    var rig = rig(12, "G1_town");
    var window = rig.app.guideWindow();
    var empty = new ArrayList<String>();
    int opened = 0;
    for (var section : rig.app.guide().sections()) if (section.isPlace()) for (var step : section.steps()) {
      window.show(GuideWindow.Tab.LOOKUP, "gebiet " + section.index());
      if (!window.isOpen(step.key())) window.toggle(step.key());
      var before = window.board().texts();
      if (!before.contains("Mehr dazu")) continue;
      rig.click("Mehr dazu");
      opened++;
      if (window.board().texts().size() <= before.size()) empty.add(step.key());
      rig.click("Weniger");
    }
    Checks.check(opened > 100 && empty.isEmpty(), opened + " Schritte mit „Mehr dazu“" + (empty.isEmpty() ? "" : ", leer: " + empty));
  }

  /** Zwei ganze Wege: klein, Erklärung und zurück, und einmal über Nachschlagen eine vertane Antwort berichtigen. */
  private static void ways() throws Exception {
    System.out.println("-- Wege in Akt 5 und 6");
    var rig = rig(58, "G5_town", "G5_2");
    rig.click("klein");
    rig.has(true, "Abstieg zu The Cisterns finden");
    rig.click("gross");
    rig.has(true, "Am Rand entlang, am Waisenhaus");
    rig.has(false, "Kleiner Keller");
    rig.click("Mehr dazu");
    rig.has(true, "Kleiner Keller");
    rig.click("klein");
    rig.has(false, "Kleiner Keller");
    rig.has(true, "Abstieg zu The Cisterns finden");
    // Der zweite Eingang zum Den of Pleasure steht nur da, solange man noch nicht dort war.
    var late = rig(58, "G5_10", "G5_11", "G5_12");
    late.has(true, "Geheimer Eingang zum Den of Pleasure");
    late.click("Geheimer Eingang zum Den of Pleasure");
    late.click("Mehr dazu");
    late.has(true, "Keine Platte da");
    go(late, "G5_4");
    late.has(true, "Abstecher für +2 Punkte\nArmando, the Showman töten");
    late.click("Mehr dazu");
    late.has(true, "Zurück zur Story");
    go(late, "G5_12");
    late.has(false, "Geheimer Eingang zum Den of Pleasure");
    late.has(true, "Ausgang zu Cradle of the Nine finden");
    // War man in allen drei Träumen, steht vor dem Eingang, was hilft, wenn er zubleibt. Der Weg darunter ist genau dieser.
    var gate = rig(61, "G6_1", "G6_2", "G6_1", "G6_3", "G6_1", "G6_4", "G6_1");
    for (String done : List.of("G6_2/Asala töten, Kokon öffnen", "G6_3/Doryani töten, Kokon öffnen", "G6_4/Tavakai töten, Kokon öffnen")) gate.app.remember("haken " + done);
    gate.app.refresh();
    gate.has(true, "Nach allen drei Träumen: Oriana's Dream");
    if (gate.texts().stream().noneMatch(t -> t.contains("Eingang bleibt zu"))) gate.click("Mehr dazu");
    gate.has(true, "In Vadem öffnest du ihn unter „Nachschlagen“ › „Alle Gebiete“ › „Akt 6“ wieder.");
    // Vertan: Tavakai ist noch gar nicht frei. Unter „Nachschlagen“ wieder öffnen, dann ist er wieder dran.
    var dream = rig(61, "G6_1", "G6_4", "G6_1");
    for (String done : List.of("Asala's Dream", "Doryani's Dream")) dream.app.remember("haken G6_1/" + done + " machen");
    dream.app.remember("haken G6_4/Tavakai töten, Kokon öffnen");
    dream.app.refresh();
    dream.has(false, "Tavakai's Dream machen");
    dream.click("Nachschlagen");
    dream.click("Alle Gebiete");
    dream.click("Akt 6");
    dream.click("Tavakai's Dream");
    dream.click("Tavakai töten, Kokon öffnen");
    dream.click("Wieder öffnen");
    dream.click("Jetzt");
    dream.has(true, "Tavakai's Dream machen");
  }

  private static void legend() throws Exception {
    System.out.println("-- Von der Karte zur Legende und zurück");
    var rig = rig(15, "G1_town", "G1_14", "G1_15");
    rig.has(true, "Karte: Drei Stockwerke hintereinander gezeichnet.");
    rig.click("Zeichen auf der Karte erklären");
    rig.has(true, "Treppe zum nächsten Stockwerk");
    rig.has(true, "Gestrichelte Linie: So hängen die Orte ungefähr zusammen.");
    picture(rig, "legende");
    rig.click("‹ Zurück");
    rig.has(true, "Hauptweg");
    Shots.save(Shots.shot(rig.app, true), "zurueck-karte");
  }
}
