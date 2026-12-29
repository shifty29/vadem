package vadem;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

/** Zeigt Schritte der Anleitung: den aktuellen groß, alle anderen als Karten zum Aufklappen. */
final class StepView {
  private static final List<String> REASONS = List.of("Ist schon erledigt", "Weg stimmt nicht", "Reihenfolge stimmt nicht", "Text ist unklar", "Karte passt nicht");

  private static final int MOST_LINES = 2;
  /** Davor, woran man das Ende erkennt. */
  private static final String FINISH = "Fertig";

  /**
   * Der Knopf zum Abhaken. Er fehlt, wenn darüber schon eine Frage mit ihren Antworten steht. isDue heißt, der Schritt ist gerade
   * dran. Sonst geht es bei einem Bonus darum, ob man ihn irgendwann schon geholt hat. isLast stellt ihn unauffällig ans Ende, wenn oben
   * erst einmal der Weg steht.
   */
  private record Tick(String name, boolean isShown, boolean isDue, boolean isLast) {
    static final Tick USUAL = new Tick("", true, false, false);
    static final Tick DUE = new Tick("", true, true, false);
    static final Tick NONE = new Tick("", false, false, false);

    /** Bei einem Buch sagt der Knopf, was der Klick festhält. „Erledigt“ klingt nach dem Kampf, und die Punkte gibt es erst mit dem Buch. */
    String nameFor(Guide.Step step) {
      return !name.isEmpty() ? name : step.isBook() ? "Buch benutzt" : "Erledigt";
    }
  }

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
    board.focus(app.route().headline(step), false);
    body(step, before, isElsewhere(step));
    board.endPanel();
    board.gap(5);
  }

  /**
   * Der Schritt, der groß dasteht, mit allem, was dazugehört. Muss man für sein Ziel erst in ein anderes Gebiet, reicht der Weg
   * dorthin und was dort zu tun ist. Die Einzelheiten kommen, wenn man da ist, oder unter „Mehr dazu“.
   */
  void lead(Lead lead, Runnable before) {
    var step = lead.step();
    if (lead.isMain()) {
      focus(step, before);
      return;
    }
    board.focus(lead.title(), GuideWindow.isDetour(lead));
    if (lead.way() == Lead.Way.HERE) {
      body(step, before, false, true);
    } else if (lead.way() == Lead.Way.CHECK) {
      board.part("", "Du hast ein Buch mit 2 Punkten gelesen. Ob es dieses war, steht nicht im Log.");
      board.part("Prüfen", lead.note());
      board.gap(10);
      buttons(step, true, Tick.USUAL);
    } else if (lead.way() == Lead.Way.ASK) ask(lead);
    else if (lead.way() == Lead.Way.WAYPOINT) waypoint(lead);
    else away(lead);
    board.endPanel();
    board.gap(5);
  }

  /** Hier gibt es kein „Erledigt“, denn abgehakt wäre damit das Ziel und nicht der Wegpunkt. */
  private void waypoint(Lead lead) {
    board.part("", "Er liegt gleich hinter dem Eingang. Nah herangehen genügt.");
    board.part("Danach", lead.note() + " " + app.route().travel(lead.step().section()));
    board.gap(10);
    board.buttons(List.of(new Board.Button("Habe ich", Board.Look.MAIN, () -> answer("wegpunkt " + app.progress().zone)), pursue(lead.goal())));
  }

  /** Erst die Antwort, dann der Weg. Hat er das Fundstück schon, wäre der Weg zum Fundort umsonst, deshalb steht er nur unter „Mehr dazu“. */
  private void ask(Lead lead) {
    var step = lead.step();
    var goal = lead.goal();
    board.part("", app.route().standing(goal));
    if (goal.isBench()) board.part("", "Werkbank schon nutzbar? Dann spar dir den Rückweg. Der Queststatus bleibt offen.");
    // Mit „Nein“ ginge es zurück zum Fundort. Wer das Stück schon abgegeben hat, braucht nur noch die Belohnung.
    if (!goal.isBench() && Route.isCarried(goal)) board.part("", "Wenn du es schon abgegeben hast, klick auch auf „Ja“.");
    board.gap(10);
    board.buttons(List.of(new Board.Button("Ja", Board.Look.MAIN, () -> answer("haken " + app.guide().findOf(goal).key())), new Board.Button("Nein", Board.Look.SECOND, () -> answer("fehlt " + goal.key()))));
    if (goal.isBench()) board.link("Werkbank schon nutzbar", () -> answer("werkbank"));
    if (details.equals(step.key())) {
      board.part("Hin", app.route().travel(step.section()));
      there(step, false);
    }
    board.gap(10);
    buttons(step, true, Tick.NONE);
  }

  private void there(Guide.Step step, boolean isNamed) {
    // Unterwegs reicht, worum es dort geht. Wie es geht, steht da, sobald man dort ist, und vorher unter „Mehr dazu“.
    boolean open = details.equals(step.key());
    board.part("Dort", isNamed ? step.get("tun") : app.route().headline(step) + "." + (open ? " " + step.get("tun") : ""));
    if (!open) return;
    board.part("Weg", step.get("weg"));
    boss(step);
    details(step);
  }

  private void away(Lead lead) {
    var step = lead.step();
    var goal = lead.goal();
    boolean isNamed = lead.title().equals(app.route().headline(step));
    board.part("Hin", app.route().travel(step.section()));
    there(step, isNamed);
    board.gap(10);
    // Oben steht der Weg. Ein bloßes „Erledigt“ klänge, als wäre man wieder da, und hakte dabei das Ziel ab.
    buttons(step, true, new Tick(isNamed ? "" : !step.equals(goal) ? "Habe ich schon" : step.isBook() ? "Buch schon benutzt" : app.guide().nameOf(goal) + " ist erledigt", true, true, !isNamed));
  }

  /** Karten zum Aufklappen. Unter dem Titel steht, was es bringt, oder das Gebiet. */
  void rows(List<Guide.Step> steps, boolean withZone) {
    rows(steps, step -> !step.section().isPlace() ? "" : withZone && !step.place().isEmpty() ? step.place() : isTold(step) ? "" : step.get("lohn"));
  }

  /** Steht die Belohnung schon oben, weil der Schritt zum selben Ziel oder Abstecher gehört? */
  private boolean isTold(Guide.Step step) {
    var lead = app.route().lead();
    return lead != null && !lead.isMain() && lead.goal() != null && lead.goal().equals(app.guide().goalOf(step));
  }

  void rows(List<Guide.Step> steps, Function<Guide.Step, String> below) {
    for (var step : steps) {
      boolean open = window.isOpen(step.key());
      String sub = below.apply(step);
      if (app.progress().isHalfway(step)) sub = step.then();
      else if (app.progress().isLastOfGroup(step)) sub = step.get("rest");
      int tier = app.progress().isDone(step) ? 0 : Route.neededTier(step);
      if (tier > 1) sub += (sub.isEmpty() ? "" : ". ") + "Braucht Waystone ab Stufe " + tier;
      board.card(new Board.Card("", app.route().titleOf(step), sub, "", "", step.section().isPlace() ? Theme.kind(step.kind()) : Theme.GOLD), open, () -> {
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

  private void body(Guide.Step step, Runnable before, boolean brief) {
    body(step, before, brief, false);
  }

  /**
   * Was zu tun ist, wo es ist und was der Boss macht. Alles Weitere steht unter „Mehr dazu“. isDue heißt, der Schritt ist gerade
   * dran.
   */
  private void body(Guide.Step step, Runnable before, boolean brief, boolean isDue) {
    var section = step.section();
    boolean page = List.of(Guide.HELP, Guide.MANUAL).contains(section.id());
    boolean forge = step.isBench() || step.get("quest").equals("Finding the Forge");
    if (forge && app.progress().hasBench()) {
      board.part("", "Die Salvage Bench ist nutzbar. Du musst dafür nichts mehr holen. Den Stand von „Finding the Forge“ prüfst du in der Questliste.");
      board.gap(6);
      var goal = step.isBench() ? step : app.guide().deliveryOf(step);
      if (goal != null) buttons(goal, brief, Tick.USUAL);
      return;
    }
    if (forge && !step.isBench() && isElsewhere(step) && app.route().isInTown() && !details.equals(step.key())) {
      board.part("Zuerst", "Öffne bei Renly die Salvage Bench. Funktioniert sie, bestätige das unten. Dann kannst du hierbleiben.");
      board.part("Gesperrt", "Hast du die Smithing Tools im Inventar, gib sie Renly. Sonst hol sie in der Werkstatt in Ogham Village. Die Truhe brauchst du dafür nicht.");
      buttons(step, brief, Tick.USUAL);
      return;
    }
    if (isElsewhere(step) && !Route.isAnywhere(step)) board.part("Hin", app.route().travel(section));
    if (isElsewhere(step) && step.isChoice()) board.part("Stand", app.route().standing(step));
    boolean halfway = app.progress().isHalfway(step);
    board.part("", halfway ? step.then() : step.get("tun"));
    if (!isDue && app.progress().isSeen(step)) board.part("Stand", "Ob du das schon gemacht hast, meldet das Spiel nicht.");
    if (app.progress().isLastOfGroup(step)) board.part("", step.get("rest"));
    var find = app.route().todo(step);
    if (!find.equals(step)) board.part(step.isBench() ? "Falls es fehlt" : "Sonst", find.title() + ", " + find.section().name() + ".");
    // In der Prüfung selbst ist der Weg dorthin schon geschafft.
    if (!halfway && !app.route().isTrialHere(step)) board.part(page ? "" : "Weg", step.get("weg"));
    boolean open = details.equals(step.key());
    boolean place = section.isPlace();
    // In einer Aufstiegsprüfung braucht man die Regeln gleich.
    boolean rules = !place || app.route().isTrialHere(step);
    if (rules) points(step, "punkt");
    counter(step);
    tries(step);
    if (!halfway && (!brief || open)) boss(step);
    if (!place) {
      board.part(page ? "" : FINISH, step.get("ende"));
      board.part("Tipp", step.get("tipp"));
      board.part("Warum", step.get("warum"));
      if (page) return;
    }
    if (!halfway && showsEnd(step)) board.part(FINISH, step.get("ende"));
    before.run();
    if (!isDue && app.route().unclearBonuses().contains(step)) board.part("Prüfen", step.marks().isEmpty() ? app.route().lookUp(step) : "Such im Ring nach " + String.join(", ", step.marks().stream().map(m -> "„" + m.name() + "“").toList()) + ".");
    if (open) details(step);
    board.gap(10);
    buttons(step, brief, isDue ? Tick.DUE : Tick.USUAL);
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
    if (!app.progress().isHalfway(step)) {
      if (!app.route().isTrialHere(step)) points(step, "punkt");
      if (!showsEnd(step)) board.part(FINISH, app.route().finish(step));
    }
    if (step.isChoice()) board.part("Nötig", app.route().must(step));
    board.part("Tipp", step.get("tipp"));
    if (!step.get("versuche").isEmpty() && !app.guide().atlas().chart(app.progress().zone).isSingleTry()) board.part("Versuche", step.get("versuche"));
    board.part("Warum", step.get("warum"));
    if (showsEnd(step) || !app.route().finish(step).contains("„" + step.get("quest") + "“")) board.part("Quest", step.get("quest"));
    points(step, "genau");
    if (!app.progress().lastWords(step).isEmpty()) board.part("Tod", "Welcher Treffer dich getötet hat, meldet das Spiel nicht. Vadem kennt nur den letzten Satz davor.");
    if (step.cues().isEmpty()) return;
    board.part("Ansagen", "Er kündigt viele Angriffe mit einem Satz an. Das bedeuten sie:");
    for (var cue : step.cues()) board.point("„" + String.join("“, „", cue.lines().stream().limit(MOST_LINES).toList()) + "“", Character.toUpperCase(cue.name().charAt(0)) + cue.name().substring(1) + ". " + cue.advice());
  }

  private void points(Guide.Step step, String field) {
    for (String line : step.get(field).split("\n")) if (!line.isEmpty()) {
      String[] parts = line.split("\\|", 2);
      board.point(parts[0].strip(), parts[1].strip());
    }
  }

  /** Woran man das Ende erkennt, muss gleich dastehen, wenn der Spieler selbst abhaken soll. Merkt Vadem es, reicht es unter „Mehr dazu“. */
  private static boolean showsEnd(Guide.Step step) {
    return step.section().isPlace() && step.get("fertig").isEmpty() && !step.get("ende").isEmpty();
  }

  private void counter(Guide.Step step) {
    if (step.get("zaehler").isEmpty()) return;
    int count = app.progress().count(step, step.get("zaehler"));
    if (count > 0) board.part("Bisher", "Mindestens " + count + ". Das Spiel meldet nicht jeden.");
  }

  private void buttons(Guide.Step step, boolean brief, Tick kind) {
    boolean done = app.progress().isDone(step);
    var buttons = new ArrayList<Board.Button>();
    boolean unclear = !kind.isDue() && app.route().unclearBonuses().contains(step);
    // Beim Nachschlagen in einem späteren Gebiet hakt sonst ein Fehlgriff etwas ab, das noch kommt.
    boolean preview = window.isLookup() && app.route().isAhead(step);
    if (!done && !step.isBench() && (step.get("quest").equals("Finding the Forge") || step.get("ziel").equals("Salvage Bench")))
      buttons.add(new Board.Button("Werkbank schon nutzbar", Board.Look.SECOND, () -> answer("werkbank")));
    var tick = new Board.Button(done ? "Wieder öffnen" : step.isBench() ? "Werkbank nutzbar" : step.get("quest").equals("Finding the Forge") ? "Werkzeug dabei" : unclear ? "Habe ich" : kind.nameFor(step), done ? Board.Look.SECOND : preview || kind.isLast() ? Board.Look.QUIET : Board.Look.MAIN, () -> answer(!done && step.isBench() ? "werkbank" : (done ? "offen " : "haken ") + step.key()));
    if (!preview && kind.isShown() && !kind.isLast()) buttons.add(tick);
    if (unclear) buttons.add(new Board.Button("Fehlt noch", Board.Look.SECOND, () -> answer("fehlt " + step.key())));
    boolean more = step.section().isPlace() && (step.isChoice() || Stream.of("tipp", "versuche", "warum", "quest", "ansage", "punkt", "genau").anyMatch(k -> !step.get(k).isEmpty())
        || !showsEnd(step) && !app.route().finish(step).isEmpty() || brief && !step.get("boss").isEmpty() || !app.progress().lastWords(step).isEmpty());
    // Was selten gebraucht wird, steht mit unter „Mehr dazu“: ein anderes Ziel wählen und einen Fehler melden.
    boolean rare = !more || details.equals(step.key());
    if (more) buttons.add(new Board.Button(details.equals(step.key()) ? "Weniger" : "Mehr dazu", Board.Look.SECOND, () -> {
      details = details.equals(step.key()) ? "" : step.key();
      app.refresh();
    }));
    // Führt der Schritt gerade zum gewählten Ziel, geht es auf dem Knopf um dieses, auch wenn er noch zu etwas anderem gehört.
    var aim = app.progress().aim();
    var goal = aim != null && app.guide().chain(aim).contains(step) ? aim : app.guide().goalOf(step);
    if (step.isChoice() && !done && (goal.equals(aim) || !unclear && (aim == null || rare))) buttons.add(pursue(goal));
    boolean reported = app.progress().isReported(step);
    if (rare || reported) buttons.add(new Board.Button(reported ? "Vorgemerkt" : "Fehler melden", Board.Look.QUIET, () -> {
      if (reported) window.show(GuideWindow.Tab.LOOKUP, "meldungen");
      else {
        reporting = reporting.equals(step.key()) ? "" : step.key();
        app.refresh();
      }
    }));
    if (preview || kind.isShown() && kind.isLast()) buttons.add(tick);
    board.buttons(buttons);
  }

  /** Eins nach dem anderen: Ein neues Ziel ersetzt das alte, und das steht auf dem Knopf. Lösen ändert nur die Anleitung, die Aufgabe bleibt offen. */
  Board.Button pursue(Guide.Step goal) {
    var aim = app.progress().aim();
    boolean isAim = goal.equals(aim);
    return new Board.Button(isAim ? "Ziel lösen" : aim == null ? "Verfolgen" : "Statt " + app.guide().nameOf(aim) + " verfolgen", Board.Look.SECOND, () -> {
      if (!isAim) window.leave(GuideWindow.Tab.NOW, "");
      answer(isAim ? "verfolgen-aus" : "verfolgen " + goal.key());
    });
  }

  private void answer(String command) {
    reset();
    window.close();
    app.remember(command);
    app.refresh();
  }

  private void report(Guide.Step step) {
    board.gap(6);
    board.part("", "Was ist falsch?");
    board.gap(6);
    board.buttons(REASONS.stream().map(reason -> new Board.Button(reason, Board.Look.SECOND, () -> {
      app.session().report(step, reason);
      app.messages().done("Lokal vorgemerkt. Noch nichts verschickt.");
      reporting = "";
      if (reason.equals(REASONS.getFirst())) app.remember("haken " + step.key());
      app.refresh();
    })).toList());
  }
}
