package vadem;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Zeigt Schritte der Anleitung: den aktuellen groß, alle anderen als Karten zum Aufklappen. */
final class StepView {
  private static final List<String> REASONS = List.of("Ist schon erledigt", "Weg stimmt nicht", "Reihenfolge stimmt nicht", "Text ist unklar", "Karte passt nicht");

  private static final int MOST_LINES = 2;

  private final App app;
  private final Board board;
  private final GuideWindow window;
  private boolean details;
  private String reporting = "";

  StepView(App app, Board board, GuideWindow window) {
    this.app = app;
    this.board = board;
    this.window = window;
  }

  void reset() {
    details = false;
    reporting = "";
  }

  /** Der Schritt, der gerade dran ist. before steht noch vor den Knöpfen. */
  void focus(Guide.Step step, Runnable before) {
    board.focus(step.title());
    body(step, before);
    board.endPanel();
    board.gap(5);
  }

  /** Karten zum Aufklappen. Unter dem Titel steht, was es bringt, oder das Gebiet. */
  void rows(List<Guide.Step> steps, boolean withZone) {
    for (var step : steps) {
      boolean open = window.isOpen(step.key());
      boolean manual = !step.section().isPlace() || step.section().id().equals(Guide.ENDGAME);
      String sub = withZone && step.section().isPlace() ? step.section().name() : manual ? "" : step.get("lohn");
      board.card(new Board.Card("", step.title(), sub, "", "", Theme.kind(step.kind())), open, () -> {
        reset();
        window.toggle(step.key());
      });
      if (open) {
        body(step, () -> { });
        board.endPanel();
      }
      board.gap(5);
    }
  }

  /** Was zu tun ist, wo es ist und was der Boss macht. Alles Weitere steht unter „Mehr dazu“. */
  void body(Guide.Step step, Runnable before) {
    var section = step.section();
    boolean page = List.of(Guide.HELP, Guide.MANUAL).contains(section.id());
    if (section.isPlace() && !section.id().equals(app.progress().zone)) board.part("Hin", app.route().travel(section));
    board.part("", step.get("tun"));
    board.part(page ? "" : "Weg", step.get("weg"));
    for (String line : step.get("punkt").split("\n")) if (!line.isEmpty()) {
      String[] parts = line.split("\\|", 2);
      board.point(parts[0].strip(), parts[1].strip());
    }
    counter(step);
    board.part("Boss", step.get("boss"));
    var cue = app.progress().lastCue(step);
    if (cue != null) board.part("Zuletzt", "Kurz vor deinem Tod rief er „" + cue.spoken(app.progress().wordsBeforeDeath()) + "“. Das ist: " + cue.name() + ". " + cue.advice());
    if (page || !section.isPlace()) {
      board.part(page ? "" : "Geschafft", step.get("ende"));
      board.part("Tipp", step.get("tipp"));
      board.part("Warum", step.get("warum"));
      if (page) return;
    }
    if (section.isPlace() && step.get("fertig").isEmpty()) finish(step);
    before.run();
    if (app.route().unclearBonuses().contains(step)) board.part("Prüfen", step.marks().isEmpty() ? step.get("nachsehen") : "Such im Ring nach " + String.join(", ", step.marks().stream().map(m -> "„" + m.name() + "“").toList()) + ".");
    if (details && section.isPlace()) details(step);
    board.gap(10);
    buttons(step);
    if (reporting.equals(step.key())) report(step);
  }

  /** Der ganze Text, ohne Knöpfe. Für die Liste der Boni. */
  private void details(Guide.Step step) {
    if (!step.get("fertig").isEmpty()) finish(step);
    board.part("Tipp", step.get("tipp"));
    board.part("Warum", step.get("warum"));
    board.part("Quest", step.get("quest"));
    if (step.cues().isEmpty()) return;
    board.part("Ansagen", "Er kündigt viele Angriffe mit einem Satz an. Das bedeuten sie:");
    for (var cue : step.cues()) board.point("„" + String.join("“, „", cue.lines().stream().limit(MOST_LINES).toList()) + "“", Character.toUpperCase(cue.name().charAt(0)) + cue.name().substring(1) + ". " + cue.advice());
  }

  private void finish(Guide.Step step) {
    board.part("Geschafft", app.route().finish(step));
  }

  private void counter(Guide.Step step) {
    if (step.get("zaehler").isEmpty()) return;
    int count = app.progress().count(step, step.get("zaehler"));
    if (count > 0) board.part("Bisher", count + " gemeldet. Das Spiel meldet nicht jeden, zähl selbst mit.");
  }

  private void buttons(Guide.Step step) {
    boolean done = app.progress().isDone(step);
    var buttons = new ArrayList<Board.Button>();
    boolean unclear = app.route().unclearBonuses().contains(step);
    buttons.add(new Board.Button(done ? "Wieder öffnen" : unclear ? "Habe ich" : "Erledigt", done ? Board.Look.SECOND : Board.Look.MAIN, () -> answer((done ? "offen " : "haken ") + step.key())));
    if (unclear) buttons.add(new Board.Button("Fehlt noch", Board.Look.SECOND, () -> answer("fehlt " + step.key())));
    boolean more = Stream.of("tipp", "warum", "quest", "ende", "ansage").anyMatch(k -> !step.get(k).isEmpty());
    if (more && step.section().isPlace()) buttons.add(new Board.Button(details ? "Weniger" : "Mehr dazu", Board.Look.SECOND, () -> {
      details = !details;
      app.refresh();
    }));
    boolean reported = app.progress().isReported(step);
    buttons.add(new Board.Button(reported ? "Gemeldet" : "Stimmt nicht?", Board.Look.QUIET, () -> {
      if (reported) window.show(GuideWindow.Tab.LOOKUP, "meldungen");
      else {
        reporting = reporting.equals(step.key()) ? "" : step.key();
        app.refresh();
      }
    }));
    board.buttons(12, buttons);
  }

  private void answer(String command) {
    reset();
    window.close();
    app.remember(command);
    app.refresh();
  }

  private void report(Guide.Step step) {
    board.gap(6);
    board.part("", "Was stimmt hier nicht?");
    board.gap(6);
    board.buttons(12, REASONS.stream().map(reason -> new Board.Button(reason, Board.Look.SECOND, () -> {
      app.report(step, reason);
      reporting = "";
      if (reason.equals(REASONS.getFirst())) app.remember("haken " + step.key());
      app.refresh();
    })).toList());
  }
}
