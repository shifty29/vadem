package vadem;

import java.nio.file.*;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Startet das echte Programm mit eigenem Log und Datenordner und bedient es wie ein Spieler. */
final class Rig {
  private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss");
  final App app;
  final Path data;
  final Path log;
  /** So viele Sekunden geht die Uhr im Spiel vor. Damit vergeht im Test Zeit, ohne dass jemand wartet. */
  private long ahead;

  /** Schreibt das Beispiel-Log so um, dass sein letzter Eintrag zu diesem Zeitpunkt passiert ist. */
  static void sample(Path target, LocalDateTime end) throws Exception {
    var lines = Files.readAllLines(Path.of("test/beispiel-log.txt"));
    var shift = Duration.between(Hero.time(lines.getLast().substring(0, 19)), end);
    Files.write(target, lines.stream().map(l -> Hero.time(l.substring(0, 19)).plus(shift).format(TIME) + l.substring(19)).toList());
  }

  Rig(Path data, Path log, boolean agreed) throws Exception {
    this(Path.of("programm"), data, log, agreed);
  }

  /** Mit einer anderen Fassung der Anleitung, zum Beispiel einer Übersetzung. */
  Rig(Path program, Path data, Path log, boolean agreed) throws Exception {
    this.data = data;
    this.log = log;
    if (!Files.exists(log)) Files.writeString(log, "");
    app = new App(program.toAbsolutePath(), new Storage(data), log);
    if (agreed && !app.settings().isAgreed()) app.agree();
    app.refresh();
  }

  /** Eine Kopie des Datenordners. Damit startet dasselbe Profil noch einmal, während das erste Programm im Test noch läuft. */
  static Path copy(Path data) throws Exception {
    var out = Files.createTempDirectory("kopie");
    try (var all = Files.walk(data)) {
      for (var file : all.toList()) if (Files.isRegularFile(file) && !file.toString().matches(".*(?:lock|sperre).*")) {
        var to = out.resolve(data.relativize(file).toString());
        Files.createDirectories(to.getParent());
        Files.copy(file, to);
      }
    }
    return out;
  }

  void pass(int seconds) {
    ahead += seconds;
  }

  void line(String text) throws Exception {
    write(text);
    app.tick();
  }

  /** Das Spiel hat die Zeile geschrieben, Vadem hat noch nicht nachgesehen. */
  void write(String text) throws Exception {
    Files.writeString(log, LocalDateTime.now().plusSeconds(ahead).format(TIME) + " 1 abc [INFO Client 1] " + text + "\r\n", StandardOpenOption.APPEND);
  }

  void zone(String id, int level, int seed) throws Exception {
    line("Generating level " + level + " area \"" + id + "\" with seed " + seed);
  }

  /** Steigt Level für Level bis zu diesem auf, so wie es im Log steht. */
  void rise(String name, String type, int from, int to) throws Exception {
    for (int level = from; level <= to; level++) line(": " + name + " (" + type + ") is now level " + level);
  }

  /** Klickt wie ein Spieler. Was selten gebraucht wird, liegt unter „Mehr dazu“, das klappt er dafür erst auf. */
  void click(String name) {
    var board = app.guideWindow().board();
    if (board.find(name) == null && (name.equals("Fehler melden") || name.startsWith("Statt ")) && board.find("Mehr dazu") != null) Shots.tap(app, "Mehr dazu");
    Shots.tap(app, name);
  }

  /** Klickt auf etwas unterhalb einer bestimmten Zeile, zum Beispiel auf den Knopf in einer offenen Karte. */
  void clickBelow(String row, String name) {
    var spot = app.guideWindow().board().find(row, name);
    if (spot == null) throw new AssertionError("Nicht da: " + name + " unter " + row);
    Shots.click(app.guideWindow().board(), spot);
  }

  List<String> texts() {
    return app.guideWindow().board().texts();
  }

  /** Der Schritt, der groß dasteht. Die Überschrift darüber sagt, wofür: Hauptweg, dein Ziel oder ein Abstecher. */
  String lead() {
    var lead = app.route().lead();
    return lead == null ? "" : texts().get(texts().indexOf(NowTab.label(app.route(), lead, false)) + 1);
  }

  /** Derselbe Schritt in der kleinen Ansicht. Davor stehen dort der Ort, das Wofür und die Zeichen zum Bedienen. */
  String brief() {
    return texts().stream().filter(t -> !java.util.List.of("karte", "platz", "regler", "gross", "zu", "").contains(t)).skip(1).findFirst().orElse("");
  }

  void has(boolean wanted, String text) {
    boolean is = String.join("\n", texts()).contains(text);
    System.out.println((is == wanted ? "ok  " : "FEHLER ") + (wanted ? "da: " : "weg: ") + text);
    if (is != wanted) throw new AssertionError(texts().toString());
  }
}
