package vadem;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Zeigt Schritte der Anleitung: den aktuellen groß, alle anderen als Karten zum Aufklappen. */
final class StepView {
  private static final List<String> REASONS = List.of("Ist schon erledigt", "Weg stimmt nicht", "Reihenfolge stimmt nicht", "Text ist unklar", "Karte passt nicht");

  private static final int MOST_LINES = 2;
  /** Davor, woran man das Ende erkennt. Mit Fragezeichen, damit es nicht klingt, als wäre der Schritt schon getan. */
  private static final String FINISH = "Fertig?";

  private final App app;
  private final Board board;
  private final GuideWindow window;
  /** Der Schritt, bei dem „Mehr dazu“ offen ist, leer wenn keiner. */
  private String details = "";
  private String reporting = "";

  StepView(App app, Board board, GuideWindow window) {
    this.app = app;
    this.board = board;
    this.window = window;
  }

  /** Bei welchem Schritt „Mehr dazu“ offen ist, leer wenn bei keinem. */
  String details() {
    return details;
  }

  void open(String details) {
    this.details = details;
    reporting = "";
  }

  void reset() {
    open("");
  }

  /**
   * Der Schritt, der gerade dran ist. before steht noch vor den Knöpfen. Liegt er woanders, reicht erst einmal der
   * Weg dorthin. Was der Boss macht, steht da, sobald man bei ihm ist, und vorher unter „Mehr dazu“.
   */
  void focus(Guide.Step step, Runnable before) {
    board.focus(app.route().headline(step));
    body(step, before, isElsewhere(step));
    board.endPanel();
    board.gap(5);
  }

  /** Karten zum Aufklappen. Unter dem Titel steht, was es bringt, oder das Gebiet. */
  void rows(List<Guide.Step> steps, boolean withZone) {
    for (var step : steps) {
      boolean open = window.isOpen(step.key());
      String sub = !step.section().isPlace() ? "" : withZone && !step.place().isEmpty() ? step.place() : step.get("lohn");
      if (app.progress().isHalfway(step)) sub = step.then();
      else if (app.progress().isLastOfGroup(step)) sub = step.get("rest");
      int tier = app.progress().isDone(step) ? 0 : Route.neededTier(step);
      if (tier > 1) sub += (sub.isEmpty() ? "" : ". ") + "Braucht Waystone ab Stufe " + tier;
      board.card(new Board.Card("", app.route().titleOf(step), sub, "", "", Theme.kind(step.kind())), open, () -> {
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

  private boolean isElsewhere(Guide.Step step) {
    return step.section().isPlace() && !step.section().isAnyMap() && !app.route().isHere(step);
  }

  void body(Guide.Step step, Runnable before) {
    body(step, before, false);
  }

  /** Was zu tun ist, wo es ist und was der Boss macht. Alles Weitere steht unter „Mehr dazu“. */
  private void body(Guide.Step step, Runnable before, boolean brief) {
    var section = step.section();
    boolean page = List.of(Guide.HELP, Guide.MANUAL).contains(section.id());
    if (isElsewhere(step)) board.part("Hin", app.route().travel(section));
    boolean halfway = app.progress().isHalfway(step);
    board.part("", halfway ? step.then() : step.get("tun"));
    if (app.progress().isLastOfGroup(step)) board.part("", step.get("rest"));
    var find = app.route().todo(step);
    if (!find.equals(step)) board.part("Sonst", find.title() + ", " + find.section().name() + ".");
    // In der Prüfung selbst ist der Weg dorthin schon geschafft.
    if (!halfway && !app.route().isTrialHere(step)) board.part(page ? "" : "Weg", step.get("weg"));
    if (!halfway) for (String line : step.get("punkt").split("\n")) if (!line.isEmpty()) {
      String[] parts = line.split("\\|", 2);
      board.point(parts[0].strip(), parts[1].strip());
    }
    counter(step);
    tries(step);
    boolean open = details.equals(step.key());
    if (!halfway && (!brief || open)) boss(step);
    if (page || !section.isPlace()) {
      board.part(page ? "" : FINISH, step.get("ende"));
      board.part("Tipp", step.get("tipp"));
      board.part("Warum", step.get("warum"));
      if (page) return;
    }
    if (!halfway && section.isPlace() && step.get("fertig").isEmpty()) finish(step);
    before.run();
    if (app.route().unclearBonuses().contains(step)) board.part("Prüfen", step.marks().isEmpty() ? app.route().lookUp(step) : "Such im Ring nach " + String.join(", ", step.marks().stream().map(m -> "„" + m.name() + "“").toList()) + ".");
    if (open && section.isPlace()) details(step);
    board.gap(10);
    buttons(step, brief);
    if (reporting.equals(step.key())) report(step);
  }

  /** Ist die Karte nach dem ersten Tod verloren, steht das da, bevor jemand einen Waystone dafür hergibt. */
  private void tries(Guide.Step step) {
    var atlas = app.guide().atlas();
    String here = app.progress().zone;
    String once = step.section().isAnyMap() ? app.route().isInTown() ? "" : atlas.chart(here).tries() : atlas.chart(step.section().id()).tries();
    if (!once.isEmpty() && !app.progress().isDone(step)) board.part("Versuche", once);
  }

  /** Was der Boss macht und was kurz vor dem letzten Tod zu hören war. */
  private void boss(Guide.Step step) {
    board.part("Boss", step.get("boss"));
    lastDeath(step);
  }

  /**
   * Was vor dem letzten Tod zu hören war und was dagegen hilft. Kam zweimal derselbe Angriff, steht das zuerst da. Zu
   * manchen Sätzen kennt die Anleitung keine Bedeutung, dann behauptet Vadem auch keine.
   */
  void lastDeath(Guide.Step step) {
    var progress = app.progress();
    String last = progress.lastWords(step);
    if (last.isEmpty()) return;
    var cue = progress.lastCue(step);
    var again = progress.sameAgain(step);
    int often = progress.timesHeard(step);
    if (!again.isEmpty()) board.part("Zuletzt", "Vor deinen letzten beiden Toden hat er dasselbe angekündigt: " + cue.name() + ", mit „" + String.join("“ und „", again) + "“. " + cue.advice());
    else if (cue != null) board.part("Zuletzt", "Kurz vor deinem Tod rief er „" + cue.spoken(last) + "“. Das ist: " + cue.name() + ". " + cue.advice());
    else if (often > 1) board.part("Zuletzt", "Schon " + often + "-mal war kurz vor deinem Tod „" + last + "“ zu hören. Hörst du das wieder, hör auf anzugreifen und weich aus.");
    else board.part("Zuletzt", "Kurz vor deinem Tod war „" + last + "“ zu hören. Vielleicht kündigt das einen Angriff an. Achte beim nächsten Versuch darauf, was danach kommt.");
  }

  /** Was unter „Mehr dazu“ steht. */
  private void details(Guide.Step step) {
    if (!step.get("fertig").isEmpty()) finish(step);
    board.part("Tipp", step.get("tipp"));
    if (!step.get("versuche").isEmpty() && !app.guide().atlas().chart(app.progress().zone).isSingleTry()) board.part("Versuche", step.get("versuche"));
    board.part("Warum", step.get("warum"));
    board.part("Quest", step.get("quest"));
    if (!app.progress().lastWords(step).isEmpty()) board.part("Tod", "Welcher Treffer dich getötet hat, meldet das Spiel nicht. Vadem kennt nur den letzten Satz davor.");
    if (step.cues().isEmpty()) return;
    board.part("Ansagen", "Er kündigt viele Angriffe mit einem Satz an. Das bedeuten sie:");
    for (var cue : step.cues()) board.point("„" + String.join("“, „", cue.lines().stream().limit(MOST_LINES).toList()) + "“", Character.toUpperCase(cue.name().charAt(0)) + cue.name().substring(1) + ". " + cue.advice());
  }

  private void finish(Guide.Step step) {
    board.part(FINISH, app.route().finish(step));
  }

  private void counter(Guide.Step step) {
    if (step.get("zaehler").isEmpty()) return;
    int count = app.progress().count(step, step.get("zaehler"));
    if (count > 0) board.part("Bisher", count + " gemeldet. Das Spiel meldet nicht jeden, zähl selbst mit.");
  }

  private void buttons(Guide.Step step, boolean brief) {
    boolean done = app.progress().isDone(step);
    var buttons = new ArrayList<Board.Button>();
    boolean unclear = app.route().unclearBonuses().contains(step);
    // Beim Nachschlagen in einem späteren Gebiet hakt sonst ein Fehlgriff etwas ab, das noch kommt.
    boolean preview = window.isLookup() && app.route().isAhead(step);
    var tick = new Board.Button(done ? "Wieder öffnen" : unclear ? "Habe ich" : "Erledigt", done ? Board.Look.SECOND : preview ? Board.Look.QUIET : Board.Look.MAIN, () -> answer((done ? "offen " : "haken ") + step.key()));
    if (!preview) buttons.add(tick);
    if (unclear) buttons.add(new Board.Button("Fehlt noch", Board.Look.SECOND, () -> answer("fehlt " + step.key())));
    // Woran man das Ende erkennt, steht nur dann erst unter „Mehr dazu“, wenn Vadem es selbst merkt.
    boolean more = Stream.of("tipp", "versuche", "warum", "quest", "ansage").anyMatch(k -> !step.get(k).isEmpty()) || !step.get("ende").isEmpty() && !step.get("fertig").isEmpty()
        || brief && !step.get("boss").isEmpty() || !app.progress().lastWords(step).isEmpty();
    if (more && step.section().isPlace()) buttons.add(new Board.Button(details.equals(step.key()) ? "Weniger" : "Mehr dazu", Board.Look.SECOND, () -> {
      details = details.equals(step.key()) ? "" : step.key();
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
    if (preview) buttons.add(tick);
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
      app.session().report(step, reason);
      reporting = "";
      if (reason.equals(REASONS.getFirst())) app.remember("haken " + step.key());
      app.refresh();
    })).toList());
  }
}
