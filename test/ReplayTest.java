package vadem;

import java.awt.EventQueue;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Spielt erfundene Verläufe aus test/wiedergabe.txt durch die echte Einlesestrecke: Datei, LogTail, Session, Fenster.
 * Jeder Fall läuft als fertige Datei, als laufender Strom, in Stücken und mit einem Neustart nach jeder Zeile.
 */
public class ReplayTest {
  private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss");
  private static final String TOWER = "Hast du im Precursor Tower den Beacon aktiviert?";
  private static final String BOSS = "Steht rechts in der Questliste jetzt „Speak to Doryani“?";

  private record Line(int second, String text) {}

  private static final Map<String, List<Line>> CASES = new LinkedHashMap<>();
  private static Path folder;
  private static int rigs;

  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    folder = Files.createTempDirectory("wiedergabe");
    load();
    EventQueue.invokeAndWait(() -> {
      try {
        large();
        for (String id : CASES.keySet()) {
          sameEverywhere(id);
          for (var window : java.awt.Window.getWindows()) window.dispose();
        }
        campaign();
        acts();
        atlas();
        bosses();
        heroes();
        focus();
        tail();
        replaced();
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });
    System.out.println("Alles stimmt");
    System.exit(0);
  }

  private static void load() throws Exception {
    List<Line> now = null;
    for (String line : Files.readAllLines(Path.of("test/wiedergabe.txt"))) {
      if (line.startsWith("== ")) CASES.put(line.split(" ")[1], now = new ArrayList<>());
      else if (!line.isBlank() && !line.startsWith("#")) {
        String[] parts = line.split(" ", 2);
        String[] zone = parts[1].split(" ");
        boolean moves = zone.length == 3 && zone[0].matches("(G|Map|Hideout)\\w+") && zone[1].matches("\\d+");
        now.add(new Line(Integer.parseInt(parts[0]), moves ? "Generating level " + zone[1] + " area \"" + zone[0] + "\" with seed " + zone[2] : parts[1]));
      }
    }
    // Nur die Gebietswechsel der ganzen Kampagne, ohne jede Bestätigung
    var route = new ArrayList<Line>();
    for (String line : Files.readAllLines(Path.of("test/route.txt"))) if (line.matches("G\\w+")) route.add(new Line(route.size() * 60, "Generating level " + (line.endsWith("town") ? 1 : 10) + " area \"" + line + "\" with seed " + (line.endsWith("town") ? 1 : 100 + route.size())));
    CASES.put("R24", route);
    Checks.check(CASES.size() == 27 && route.size() == 138, "27 Fälle, der letzte mit " + route.size() + " Gebietswechseln");
  }

  // ---------- Werkzeug ----------

  private static List<String> raw(String id) {
    var lines = CASES.get(id);
    var start = LocalDateTime.now().minusSeconds(lines.getLast().second());
    return lines.stream().map(l -> start.plusSeconds(l.second()).format(TIME) + " 1 abc [" + (l.text().startsWith("Gen") ? "DEBUG" : "INFO") + " Client 1] " + l.text() + "\r\n").toList();
  }

  private static Rig empty() throws Exception {
    var at = Files.createDirectories(folder.resolve("p" + ++rigs));
    return open(at.resolve("daten"), at.resolve("Client.txt"));
  }

  private static Rig open(Path data, Path log) throws Exception {
    var rig = new Rig(data, log, true);
    rig.app.allowUpdates(false);
    return rig;
  }

  private static Rig history(List<String> lines) throws Exception {
    var at = Files.createDirectories(folder.resolve("p" + ++rigs));
    Files.writeString(at.resolve("Client.txt"), String.join("", lines));
    return open(at.resolve("daten"), at.resolve("Client.txt"));
  }

  private static void add(Rig rig, String text) throws Exception {
    Files.writeString(rig.log, text, StandardOpenOption.APPEND);
    rig.app.tick();
  }

  /** Schließt das Programm und startet es mit denselben Dateien neu. */
  private static Rig again(Rig rig) throws Exception {
    var at = Files.createDirectories(folder.resolve("p" + ++rigs));
    Files.createDirectories(at.resolve("daten"));
    for (String file : List.of("verlauf.txt", "einstellungen.txt")) if (Files.exists(rig.data.resolve(file))) Files.copy(rig.data.resolve(file), at.resolve("daten").resolve(file));
    Files.copy(rig.log, at.resolve("Client.txt"));
    return open(at.resolve("daten"), at.resolve("Client.txt"));
  }

  private static Rig live(String id) throws Exception {
    return play(empty(), raw(id), 0);
  }

  private static Rig play(Rig rig, List<String> lines, int from) throws Exception {
    for (String line : lines.subList(from, lines.size())) add(rig, line);
    return rig;
  }

  /** Alles, was am Ende gleich sein muss, egal, auf welchem Weg das Log gelesen wurde. */
  private static String state(Rig rig) {
    var app = rig.app;
    var progress = app.progress();
    app.refresh();
    var done = app.guide().sections().stream().flatMap(s -> s.steps().stream()).filter(progress::isDone).map(Guide.Step::key).toList();
    var next = app.route().next();
    var question = app.route().openQuestion();
    return String.join("\n", app.hero().name() + " " + app.hero().type() + " " + app.hero().level(), progress.zone, "Punkte " + progress.freePoints(), "Karten " + progress.mapsOpened() + " beste " + progress.bestTier(), "Tode " + progress.deaths(),
        "Fertig " + done, "Dran " + (next == null ? "" : next.key()), "Frage " + (question == null ? "" : question.key()), String.join(" / ", rig.texts()).replaceAll("Zuletzt gespielt[^/]*/ ", ""));
  }

  private static void same(Object wanted, Object found, String what) {
    if (wanted.equals(found)) return;
    System.out.println("--- soll\n" + wanted + "\n--- ist\n" + found);
    throw new AssertionError(what);
  }

  /** Der Fall, davor aber der Anfang der Figur. Erst damit kennt Vadem die Zahl ihrer Punkte: einer je Level, dazu die aus Quests. */
  private static int questPoints(String id) throws Exception {
    var rig = empty();
    rig.pass(-86_400);
    rig.zone("G1_1", 1, 5);
    rig.line(": Talvi (Ranger) is now level 2");
    play(rig, raw(id), 0);
    return rig.app.progress().freePoints() - rig.app.hero().level() + 1;
  }

  private static String next(Rig rig) {
    var step = rig.app.route().next();
    return step == null ? "" : step.title();
  }

  private static Guide.Step step(Rig rig, String title) {
    return rig.app.guide().sections().stream().flatMap(s -> s.steps().stream()).filter(s -> s.title().equals(title)).findFirst().orElseThrow();
  }

  private static boolean isDone(Rig rig, String title) {
    return rig.app.progress().isDone(step(rig, title));
  }

  // ---------- Jeder Fall auf jedem Weg ----------

  private static void sameEverywhere(String id) throws Exception {
    var lines = raw(id);
    var full = history(lines);
    String wanted = state(full);
    var stream = play(empty(), lines, 0);
    same(wanted, state(stream), id + ": Laufender Strom gegen fertige Datei");
    for (int i = 0; i < 3; i++) full.app.tick();
    same(wanted, state(full), id + ": Noch einmal nachsehen ändert nichts");
    same(wanted, state(again(again(full))), id + ": Zweimal neu gestartet");
    int step = Math.max(1, lines.size() / 12);
    for (int stop = 1; stop < lines.size(); stop += step) same(wanted, state(play(again(history(lines.subList(0, stop))), lines, stop)), id + ": Neustart nach Zeile " + stop);
    if (lines.size() < 20) {
      // In Stücken von sieben Bytes: Das trennt \r von \n und Zeichen mitten in ihren Bytes.
      byte[] bytes = String.join("", lines).getBytes(StandardCharsets.UTF_8);
      var pieces = empty();
      for (int at = 0; at < bytes.length; at += 7) {
        Files.write(pieces.log, Arrays.copyOfRange(bytes, at, Math.min(bytes.length, at + 7)), StandardOpenOption.APPEND);
        pieces.app.tick();
      }
      same(wanted, state(pieces), id + ": In Stücken geschrieben");
    }
    System.out.println("ok  " + id + ": Datei, Strom, Stücke und Neustart ergeben dasselbe");
  }

  // ---------- Was jeder Fall bedeutet und was nicht ----------

  private static void campaign() throws Exception {
    System.out.println("-- Kampagne ohne Bestätigungen");
    var burrow = live("O01");
    Checks.check(burrow.app.progress().zone.equals("G1_3") && !burrow.texts().toString().matches(".*\\d+ Punkte? frei.*"), "Große Seed-Zahl: Gebiet erkannt, kein Punkt erfunden: " + burrow.app.progress().zone + " " + burrow.app.progress().freePoints());
    var all = live("R24");
    Checks.check(all.app.progress().zone.equals("G_Endgame_Town"), "Nach allen Wechseln in der Stadt am Ende");
    var claimed = all.app.guide().sections().stream().flatMap(s -> s.steps().stream()).filter(s -> s.isBonus() && all.app.progress().isDone(s)).map(Guide.Step::key).toList();
    Checks.check(claimed.isEmpty(), "Aus Wechseln allein gilt kein dauerhafter Bonus als geholt: " + claimed);
    Checks.check(all.app.hero().level() == 0 || all.app.hero().name().isEmpty(), "Eine Figur ohne Levelaufstieg bleibt ohne Namen");
  }

  private static void acts() throws Exception {
    System.out.println("-- Akt 1 bis 6");
    var lute = live("R01");
    Checks.check(!isDone(lute, "Una's Lute holen") && !isDone(lute, "Una die Laute geben"), "R01: Durchlaufen ist weder Fund noch Abgabe");
    lute.has(true, "Hast du Unas Laute dabei?");
    var early = play(empty(), raw("R01").subList(0, 2), 0);
    early.click("karte");
    early.click("klein");
    early.has(true, "Freiwillig hier: Unas Laute · +2 Punkte");
    Checks.check(questPoints("R02") == 2, "R02: Zwei Punkte, auch nach der Rückkehr");
    var valley = live("R03");
    var choice = valley.app.guide().sections().stream().filter(s -> s.id().equals("G2_6")).flatMap(s -> s.steps().stream()).filter(Guide.Step::isBonus).toList();
    Checks.check(!choice.isEmpty() && choice.stream().noneMatch(valley.app.progress()::isDone), "R03: Welche Belohnung gewählt wurde, behauptet Vadem nicht");
    var without = live("R04");
    var with = live("R05");
    var bonuses = without.app.guide().sections().stream().filter(s -> s.id().equals("G3_7")).flatMap(s -> s.steps().stream()).filter(Guide.Step::isBonus).toList();
    Checks.check(!bonuses.isEmpty() && bonuses.stream().noneMatch(without.app.progress()::isDone), "R04: Ohne Meldung gilt der Bonus nicht als geholt");
    Checks.check(bonuses.stream().noneMatch(b -> without.app.route().missedBonuses().contains(b)) && without.app.route().unclearBonuses().containsAll(bonuses), "R04: Und auch nicht als verpasst");
    // Vadem kennt diese Figur erst ab hier. Dann fragt es einmal nach allem, was sie bis dahin holen konnte.
    Checks.check(without.app.route().earlierBonuses().containsAll(bonuses), "R04: Vadem fragt danach, statt zu raten");
    without.has(true, "Vadem kennt deinen Charakter erst, seit er weiter war.");
    Checks.check(bonuses.stream().anyMatch(with.app.progress()::isDone), "R05: Mit der Meldung gilt er");
    Checks.check(with.app.route().earlierBonuses().stream().noneMatch(bonuses::contains), "R05: Und nach ihm fragt niemand mehr");
    var stranger = empty();
    for (String line : raw("R05")) add(stranger, line.replace(": Talvi has received", ": Mira has received"));
    Checks.check(bonuses.stream().noneMatch(stranger.app.progress()::isDone), "R05: Der Bonus eines Mitspielers zählt nicht");
    Checks.check(questPoints("R06") == 4 && questPoints("R09") == 4, "R06, R09: Zwei Meldungen, vier Punkte");
    var harbor = live("R07");
    for (String id : List.of("G4_5_1", "G4_3_2")) Checks.check(harbor.app.guide().sections().stream().filter(s -> s.id().equals(id)).flatMap(s -> s.steps().stream()).filter(s -> s.isBonus()).noneMatch(harbor.app.progress()::isDone), "R07: Aus " + id + " zurück heißt nicht erledigt");
    Checks.check(harbor.app.route().elsewhere().size() > 1, "R07: Mehrere Wege bleiben offen: " + harbor.app.route().elsewhere().stream().map(Guide.Step::title).toList());
    Checks.check(questPoints("R08") == 2, "R08: Punkte zählen unabhängig von der Wahl");
    var back = live("R10");
    Checks.check(back.app.progress().zone.equals("G5_town") && !next(back).isEmpty() && back.app.route().next().section().act() == 6, "R10: Zurück in Akt 5 geht es weiter mit Akt 6: " + next(back));
    Checks.check(questPoints("R11") == 2, "R11: Punkte gezählt, mehr nicht");
  }

  private static void atlas() throws Exception {
    System.out.println("-- Nach der Kampagne");
    var old = live("O02");
    Checks.check(old.app.progress().zone.equals("MapLostTowers") && !old.texts().toString().contains("besiegt"), "O02: Kartenname erkannt, kein Sieg");
    var town = live("O03");
    Checks.check(town.app.hero().level() == 0 && !isDone(town, "Mit Doryani reden und Buch benutzen"), "O03: Level und Buch bleiben unbekannt");
    Checks.check(!isDone(live("R12"), "Mit Doryani reden und Buch benutzen"), "R12: Eine Karte zu öffnen belegt das Buch nicht");
    var dead = live("R13");
    Checks.check(!isDone(dead, "Die erste Karte schaffen") && dead.app.progress().mapsOpened() == 1, "R13: Kein Sieg, und durch dasselbe Portal keine zweite Karte");
    for (String answer : List.of("Ja", "Noch nicht", "Unsicher")) {
      var rig = live("R14");
      rig.has(true, BOSS);
      rig.click(answer);
      if (answer.equals("Unsicher")) {
        rig.has(true, "So siehst du nach");
        rig.click("Später");
      }
      rig.has(false, BOSS);
      Checks.check(isDone(rig, "Die erste Karte schaffen") == answer.equals("Ja") && !isDone(rig, "Mit Doryani und Farrow reden"), "R14 " + answer + ": nur das Gesagte gilt, das Gespräch bleibt offen");
      var later = again(rig);
      Checks.check(isDone(later, "Die erste Karte schaffen") == answer.equals("Ja"), "R14 " + answer + ": auch nach dem Neustart");
    }
    var twice = live("R15");
    Checks.check(twice.app.progress().mapsOpened() == 2 && !isDone(twice, "Die erste Karte schaffen"), "R15: Neue Seed-Zahl, zweite Karte, trotzdem kein Sieg");
    twice.has(false, TOWER);
    var unknown = play(empty(), raw("R16").subList(0, 2), 0);
    unknown.has(true, "Diese Karte kennt Vadem noch nicht");
    Checks.check(unknown.app.progress().bestTier() == 0, "R16: Eine unbekannte Kennung setzt keinen Bestwert");
  }

  private static void bosses() throws Exception {
    System.out.println("-- Ansagen vor dem Tod");
    String twice = "Vor deinen letzten beiden Toden hat er dasselbe angekündigt";
    for (String id : List.of("R17", "R18", "R19")) {
      var rig = live(id);
      var boss = rig.app.guide().pages("G1_13_2").stream().filter(s -> s.isAbout("The Executioner")).findFirst().orElseThrow();
      if (!rig.app.guideWindow().focus().equals(boss)) rig.click(boss.title());
      if (rig.texts().contains("Mehr dazu")) rig.click("Mehr dazu");
      String text = String.join(" ", rig.texts());
      Checks.check(text.contains(twice) == id.equals("R18"), id + ": " + (id.equals("R18") ? "zwei Rufe, zwei Tode" : "ein alter Ruf erklärt keinen zweiten Tod"));
      Checks.check(!text.contains("Schon 2-mal"), id + ": Keine doppelte Zuordnung");
    }
  }

  private static void heroes() throws Exception {
    System.out.println("-- Zwei Figuren");
    var lines = raw("R20");
    for (boolean restart : new boolean[] {false, true}) {
      var rig = play(empty(), lines.subList(0, 5), 0);
      rig.app.own().wear(GearCheck.Place.BOOTS, new Item(GearTest.BOOTS));
      if (restart) rig = again(rig);
      add(rig, lines.getLast());
      // Den Namen kennt Vadem nicht, also fragt es.
      rig.has(true, "Spielst du jetzt Brakk?");
      rig.click("Ja");
      Checks.check(rig.app.hero().name().equals("Brakk") && rig.app.own().worn(GearCheck.Place.BOOTS) != null, "R20: Die Stiefel aus dieser Sitzung gehören der neuen Figur" + (restart ? ", auch nach dem Neustart" : ""));
      rig.app.remember("charakter Talvi");
      Checks.check(rig.app.own().worn(GearCheck.Place.BOOTS) == null && rig.app.hero().level() == 5, "R20: Die alte Figur behält nur ihr Eigenes");
    }
  }

  /** Nur das Spiel selbst meldet, ob sein Fenster vorn ist. Der Chat kann dieselben Worte enthalten. */
  private static void focus() throws Exception {
    System.out.println("-- Fenster vorn oder hinten");
    var rig = empty();
    var window = rig.app.guideWindow().window();
    var lines = raw("R21");
    for (int i = 0; i < 5; i++) {
      add(rig, lines.get(i));
      Checks.check(window.isVisible(), "R21: Zeile " + (i + 1) + " blendet nichts aus");
    }
    for (String chat : List.of("Mira: [WINDOW] Lost focus", "%Mira: [WINDOW] Lost focus", "$Mira: x] Closing game gracefully", "&Gilde Mira: [WINDOW] Lost focus", "Mira: [INFO Client 1] [WINDOW] Lost focus")) {
      rig.line(chat);
      Checks.check(window.isVisible(), "Chat bleibt wirkungslos: " + chat);
    }
    add(rig, lines.get(5));
    Checks.check(!window.isVisible(), "R21: Die technische Zeile blendet aus");
    rig.line("Mira: [WINDOW] Gained focus");
    Checks.check(!window.isVisible(), "Und Chat holt es nicht zurück");
    add(rig, lines.get(6));
    Checks.check(window.isVisible(), "R21: Die technische Zeile holt es zurück");
    rig.line("Closing game gracefully");
    Checks.check(!window.isVisible(), "Das Spiel ist zu");
    Checks.check(rig.app.progress().deaths() == 0 && !Files.readString(rig.data.resolve("verlauf.txt")).contains("Mira"), "Kein fremder Tod, kein Chat im Verlauf");
  }

  // ---------- Dateigrenzen ----------

  private static final String AT = "2026/12/20 12:00:0";

  private static String zone(int second, String id) {
    return AT + second + " 1 abc [INFO Client 1] Generating level 1 area \"" + id + "\" with seed 5";
  }

  private static void tail() throws Exception {
    System.out.println("-- Zeilen, Stücke und lange Zeilen");
    var file = folder.resolve("tail.txt");
    Files.writeString(file, "");
    var log = new LogTail(file);
    Checks.check(log.readNewLines().isEmpty(), "Leere Datei");
    append(file, zone(1, "G1_1"));
    for (int i = 0; i < 3; i++) Checks.check0(log.readNewLines().isEmpty(), "Ohne Zeilenumbruch geliefert");
    append(file, "\r");
    Checks.check(log.readNewLines().isEmpty(), "Ohne \\n ist keine Zeile fertig, auch nicht nach \\r");
    append(file, "\n");
    Checks.check(log.readNewLines().equals(List.of(zone(1, "G1_1"))) && log.readNewLines().isEmpty(), "Dann kommt sie genau einmal");
    append(file, zone(2, "G1_2") + "\n" + zone(3, "G1_4") + "\r\n" + zone(3, "G1_4") + "\r\n");
    Checks.check(log.readNewLines().size() == 3, "LF und CRLF, und zweimal dasselbe in einer Sekunde zählt zweimal");
    var word = "2026/12/20 12:00:04 1 abc [INFO Client 1] [SCENE] Set Source [Пробное место, 試し]\r\n";
    var out = new ByteArrayOutputStream();
    for (byte b : word.getBytes(StandardCharsets.UTF_8)) {
      out.reset();
      out.write(b);
      Files.write(file, out.toByteArray(), StandardOpenOption.APPEND);
      if (b != '\n') Checks.check0(log.readNewLines().isEmpty(), "Mitten im Zeichen geliefert");
    }
    Checks.check(log.readNewLines().equals(List.of(word.strip())), "Byte für Byte geschrieben bleibt jede Schrift heil");
    append(file, "2026/12/20 12:00:05 1 abc [INFO Client 1] #Mira: hallo\r" + zone(5, "G3_7") + "\r\n");
    var one = log.readNewLines();
    Checks.check(one.size() == 1 && Entry.fromLog(one.getFirst()) == null, "Ein einzelnes \\r macht aus Chat keine zweite Meldung");

    for (int length : new int[] {1 << 20, (1 << 20) + 1, 3 << 20}) {
      append(file, "x".repeat(length - 60));
      Checks.check0(log.readNewLines().isEmpty(), "Überlange Zeile geliefert");
      append(file, "x".repeat(60));
      Checks.check0(log.readNewLines().isEmpty(), "Überlange Zeile geliefert");
      // Der Rest sieht aus wie eine echte Meldung. Er gehört noch zur langen Zeile.
      append(file, zone(6, "G3_7") + "\n" + zone(7, "G1_5") + "\n");
      Checks.check(log.readNewLines().equals(List.of(zone(7, "G1_5"))), "Zeile mit " + length + " Zeichen: ganz weg, auch ihr Ende, die nächste gilt");
    }
    append(file, zone(7, "G1_6") + "\n" + "y".repeat(2 << 20) + "\n" + zone(8, "G1_7") + "\n");
    var both = new ArrayList<String>();
    for (var lines = log.readNewLines(); !lines.isEmpty(); lines = log.readNewLines()) both.addAll(lines);
    Checks.check(both.equals(List.of(zone(7, "G1_6"), zone(8, "G1_7"))), "Alles auf einmal: davor und danach bleibt");

    // Eine unmögliche Zeit darf nach dem Kürzen nicht alles Spätere verdecken.
    append(file, "2026/99/99 99:99:99 1 abc [INFO Client 1] kaputt\n");
    log.readNewLines();
    Files.writeString(file, "");
    Checks.check(log.readNewLines().isEmpty(), "Geleert");
    append(file, zone(8, "G1_7") + "\n" + zone(9, "G1_8") + "\n");
    Checks.check(log.readNewLines().equals(List.of(zone(9, "G1_8"))), "Danach zählt nur, was neu ist, auch nach einer unmöglichen Zeit");
  }

  private static void append(Path file, String text) throws Exception {
    Files.writeString(file, text, StandardOpenOption.APPEND);
  }

  /** Eine andere Datei an derselben Stelle: Es gilt, was auch nach einem Neustart gelten würde. */
  private static void replaced() throws Exception {
    System.out.println("-- Ausgetauschte Datei");
    for (String case_ : List.of("gleich lang", "länger", "kürzer", "umbenannt", "gelöscht")) {
      var lines = raw("R23");
      var rig = play(empty(), lines, 0);
      Checks.check0(rig.app.progress().zone.equals("G1_4"), "Anfang");
      String text = String.join("", lines);
      switch (case_) {
        case "gleich lang" -> Files.writeString(rig.log, text.replace("G1_4", "G1_5"));
        case "länger" -> Files.writeString(rig.log, text.replace("G1_4", "G1_5") + lines.getLast().replace("level 4", "level 5"));
        case "kürzer" -> Files.writeString(rig.log, lines.getLast().replace(": Talvi (Ranger) is now level 4", "Generating level 5 area \"G1_5\" with seed 8"));
        case "umbenannt" -> {
          Files.move(rig.log, rig.log.resolveSibling("alt.txt"));
          rig.app.tick();
          Files.writeString(rig.log, lines.getLast().replace(": Talvi (Ranger) is now level 4", "Generating level 5 area \"G1_5\" with seed 8"));
        }
        default -> {
          Files.delete(rig.log);
          for (int i = 0; i < 3; i++) rig.app.tick();
          Files.writeString(rig.log, text.replace("G1_4", "G1_5"));
        }
      }
      for (int i = 0; i < 20; i++) rig.app.tick();
      Checks.check(rig.app.progress().zone.equals("G1_5"), "Datei " + case_ + ": gelesen wird die neue: " + rig.app.progress().zone);
      Checks.check(rig.app.progress().zone.equals(again(rig).app.progress().zone), "Datei " + case_ + ": wie nach einem Neustart");
      Checks.check(rig.app.hero().name().equals("Talvi"), "Datei " + case_ + ": Die Figur bleibt");
      rig.zone("G1_6", 5, 12);
      Checks.check(rig.app.progress().zone.equals("G1_6"), "Datei " + case_ + ": Danach geht es normal weiter");
    }
    // Dieselbe Datei wird neu geschrieben, zum Beispiel aus einer Sicherung: nichts zählt doppelt.
    var rig = live("R02");
    String before = state(rig);
    String text = Files.readString(rig.log);
    Files.writeString(rig.log, "");
    rig.app.tick();
    for (int at = 0; at < text.length(); at += 90) append(rig.log, text.substring(at, Math.min(text.length(), at + 90)));
    for (int i = 0; i < 20; i++) rig.app.tick();
    same(before, state(rig), "Geleert und mit demselben Inhalt neu geschrieben");
    System.out.println("ok  Geleert und mit demselben Inhalt neu geschrieben zählt nichts doppelt");
  }

  /** Ein großes Log kostet beim Warten nichts, und Neues kommt sofort. */
  private static void large() throws Exception {
    System.out.println("-- Großes Log");
    var file = folder.resolve("gross.txt");
    try (var out = Files.newBufferedWriter(file)) {
      for (int i = 0; i < 400_000; i++) out.write(LocalDateTime.of(2026, 1, 1, 0, 0).plusSeconds(i).format(TIME) + " 1 abc [INFO Client 1] #Mira: Zeile " + i + " ohne Bedeutung\r\n");
    }
    var log = new LogTail(file);
    int count = 0;
    long start = System.nanoTime();
    for (var lines = log.readNewLines(); !lines.isEmpty(); lines = log.readNewLines()) count += lines.size();
    long read = (System.nanoTime() - start) / 1_000_000;
    Checks.check(count == 400_000, Files.size(file) / 1_000_000 + " MB gelesen in " + read + " ms");
    start = System.nanoTime();
    for (int i = 0; i < 1000; i++) Checks.check0(log.readNewLines().isEmpty(), "Doppelt gelesen");
    long idle = (System.nanoTime() - start) / 1_000_000;
    Checks.check(idle < 2000, "1000-mal nachsehen ohne Neues: " + idle + " ms");
    append(file, zone(1, "G1_1") + "\n");
    Checks.check(log.readNewLines().size() == 1, "Und eine neue Zeile kommt sofort");
  }
}
