package vadem;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Der Reiter „Jetzt“: was jetzt zu tun ist und wofür, darunter Hilfe, der Rest des Gebiets und Freiwilliges. */
final class NowTab {
  private static final int MOST_TIPS = 3;
  /** Bis zu diesem Gebiet, The Red Vale, stehen die Hinweise zur Bedienung unten im Fenster. */
  private static final String LEARNED = "G1_5";

  private final App app;
  private final Board board;
  private final GuideWindow window;
  private final StepView steps;
  /** Der Spieler weiß es nicht mehr: Die Anleitung zum Nachsehen steht dabei. */
  private boolean unsure;
  /** Der Spieler will nach Boni, die zusammengehören, einzeln gefragt werden. */
  private boolean singly;
  /** Bis zum nächsten Programmstart nicht mehr fragen. Die offenen Boni stehen weiter unter „Charakter“. */
  private boolean askLater;

  /** Der Schritt, bei dem der Spieler „Unsicher“ gesagt hat, sonst leer. */
  private String checking = "";
  /** Nach so vielen Kartenbesuchen hat er „Später“ gesagt. Bis zur nächsten Karte fragt Vadem dann nicht mehr. */
  private int later = -1;

  NowTab(App app, Board board, GuideWindow window, StepView steps) {
    this.app = app;
    this.board = board;
    this.window = window;
    this.steps = steps;
  }

  void build() {
    wrongFile();
    if (app.progress().zone.isEmpty()) {
      waiting();
      return;
    }
    news();
    lastPlayed();
    String hint = app.guide().areas().hint(app.progress().zone);
    if (!hint.isEmpty()) ask(hint);
    var route = app.route();
    var story = route.here(true);
    var next = route.next();
    var fight = route.unsure();
    var left = leftMap();
    if (left != null) cameFrom(left);
    else if (fight != null) howDidItGo(fight);
    else whichBook();
    if (route.isInOrdinaryMap()) thisMap();
    var lead = route.lead();
    arrived();
    if (lead == null) finished(route);
    else lead(lead, next);
    boolean isMain = lead == null || lead.isMain();
    // Wer ein eigenes Ziel verfolgt oder auf einem Abstecher ist, hat den Hauptweg in einer Zeile. Mehr davon lenkt nur ab.
    var rest = isMain || !lead.isChosen() ? story.stream().filter(s -> !s.equals(next)).toList() : List.<Guide.Step>of();
    if (!rest.isEmpty()) {
      board.gap(4);
      board.then();
      board.heading("Danach in diesem Gebiet");
      steps.rows(rest, false);
    }
    if (next != null && isMain && rest.isEmpty()) afterwards(route, story, next);
    leftBehind(route);
    beaten(route, next);
    var buys = route.isInTown() && !app.hero().isListClosed() ? app.advice().shopping().stream().limit(MOST_TIPS).toList() : List.<Advice.Tip>of();
    if (!buys.isEmpty()) shopping(buys);
    stuck(route, buys);
    if (isAsking() && isResting(route) && fight == null && left == null) {
      board.heading("Offene Frage");
      question();
    }
    var undone = next == null || !isMain && lead.isChosen() ? List.<Guide.Step>of() : elsewhere(route.elsewhere().stream().filter(s -> !s.equals(next)).toList(), next);
    if (!undone.isEmpty() && isResting(route)) {
      board.heading("Noch nicht abgehakt");
      unticked(undone);
    }
    optional(route.here(false).stream().filter(s -> lead == null || !s.equals(lead.step()) && !(lead.isChosen() && s.equals(lead.goal()) && !route.todo(s).equals(s))).toList());
    var waiting = isResting(route) ? route.toDeliver().stream().filter(s -> lead == null || !s.equals(lead.step()) && !s.equals(lead.goal())).toList() : List.<Guide.Step>of();
    if (!waiting.isEmpty()) {
      board.heading("Noch abzugeben");
      steps.rows(waiting, true);
    }
    beside(route);
    footer(route, undone);
  }

  // ---------- Was groß dasteht ----------

  /** Womit die Überschrift beginnt, damit niemand etwas Freiwilliges für Pflicht hält. In der kleinen Ansicht ohne den Namen des Ziels, denn der steht im Titel. */
  static String label(Route route, Lead lead, boolean brief) {
    return switch (lead.kind()) {
      case MAIN -> route.isEndgame() ? "Hauptquest" : "Hauptweg";
      case AIM -> "Dein Ziel" + (brief ? "" : aim(route, lead));
      case SIDE, DETOUR -> lead.goal() == null ? "Abstecher" : "Abstecher für " + lead.goal().gain();
    };
  }

  /** Den Namen nur, wenn ihn nicht schon der Titel darunter nennt. */
  private static String aim(Route route, Lead lead) {
    String name = route.guide().nameOf(lead.goal());
    return (lead.title().contains(name) ? "" : ": " + name) + (lead.goal().gain().isEmpty() ? "" : ", " + lead.goal().gain());
  }

  /** Der eine Schritt, der jetzt dran ist. Darunter steht, was man hier mitnehmen kann, und immer der Hauptweg. */
  private void lead(Lead lead, Guide.Step next) {
    var progress = app.progress();
    board.heading(label(app.route(), lead, false));
    steps.lead(lead, () -> {
      if (lead.isMain()) readiness(lead.step());
    });
    // Was der Hauptweg macht und worauf man beim Boss achtet, steht hier schon an seinem Platz. Nur das andere braucht noch eine Zeile.
    String note = lead.kind() == Lead.Kind.DETOUR ? "" : lead.offer() != null ? app.route().opportunity(lead.offer()) : lead.isMain() ? lead.note() : "";
    if (!note.isEmpty()) board.text(note, 12.5, false, Theme.SOFT);
    if (lead.offer() != null) board.link("Zuerst mitnehmen, dann zurück zu " + app.guide().nameOf(progress.aim()), window.then(() -> app.remember("abstecher " + lead.offer().key())));
    if (lead.kind() == Lead.Kind.DETOUR && progress.detour() != null) board.link("Zurück zu " + app.guide().nameOf(progress.aim()), window.then(() -> app.remember("abstecher-aus")));
    if (lead.isMain() && lead.goal() != null) board.link("Ziel lösen", window.then(() -> app.remember("verfolgen-aus")));
    if (!lead.isMain() && next != null && !next.equals(lead.step())) mainWay(next);
  }

  /** Das Ziel ist geschafft. Das steht einmal da, bis zum nächsten Gebiet, denn ab jetzt führt Vadem wieder auf dem Hauptweg. */
  private void arrived() {
    var goal = app.progress().arrived();
    if (goal == null) return;
    board.gap(3);
    board.fact("gut", "Ziel erreicht: " + app.guide().nameOf(goal) + ". Weiter auf dem Hauptweg.", Theme.TEXT);
    board.gap(3);
  }

  /** Steht gerade etwas anderes groß da, bleibt der Hauptweg in einer Zeile darunter, mit einem Klick auch ganz. */
  private void mainWay(Guide.Step next) {
    board.then();
    board.link("Hauptweg: " + app.route().headline(next), window.unfold("Hauptweg"));
    if (window.isUnfolded("Hauptweg")) {
      board.gap(4);
      steps.focus(next, () -> { });
    }
    board.gap(3);
  }

  /** In der Stadt oder nach mehreren Toden ist Zeit für Fragen und Liegengebliebenes. Unterwegs steht dafür nur eine Zeile ganz unten. */
  private static boolean isResting(Route route) {
    return route.isInTown() || route.stuck() != null;
  }

  /** Die ausgewählte Datei hat mit dem Spiel nichts zu tun. Eine leere ist in Ordnung, das Spiel schreibt sie erst noch voll. */
  private void wrongFile() {
    var kind = app.session().kind();
    if (!isWrong(kind)) return;
    String name = "„" + app.session().logFile().getFileName() + "“";
    ask((kind == LogTail.Kind.FIRST_GAME ? "Die ausgewählte Datei " + name + " gehört zu Path of Exile 1." : "In der ausgewählten Datei " + name + " steht nichts von Path of Exile 2.")
        + " Richtig ist die Datei „Client.txt“ im Ordner von Path of Exile 2, dort unter „logs“.", new Board.Button("Andere Datei auswählen", Board.Look.MAIN, app::chooseLog));
  }

  private static boolean isWrong(LogTail.Kind kind) {
    return kind == LogTail.Kind.FIRST_GAME || kind == LogTail.Kind.OTHER;
  }

  /** Bevor das Spiel läuft. */
  private void waiting() {
    if (isWrong(app.session().kind())) return;
    if (app.session().logFile() == null) {
      board.text("Vadem findet Path of Exile 2 nicht. Wähl die Datei „Client.txt“ aus. Sie liegt im Ordner des Spiels unter „logs“.", 13.5, false, Theme.TEXT);
      board.gap(8);
      board.buttons(List.of(new Board.Button("Client.txt auswählen", Board.Look.MAIN, app::chooseLog)));
    } else board.text("Starte Path of Exile 2 und lade deinen Charakter. Danach geht es hier los.", 13.5, false, Theme.TEXT);
  }

  private void finished(Route route) {
    board.heading(route.isEndgame() ? "Die Hauptquest ist geschafft" : "Die Kampagne ist geschafft");
    board.text(route.isEndgame() ? "Ab hier ist alles freiwillig:" : "So geht es weiter:", 13, false, Theme.TEXT);
    board.gap(6);
    steps.rows(app.guide().pages(Guide.ENDGAME).stream().filter(s -> !app.progress().isDone(s)).toList(), false);
  }

  /** Kurz vor dem letzten Tod hier sprach ein anderer Boss als der im großen Schritt, meist ein freiwilliger. Was dagegen hilft, steht gleich da. */
  private void beaten(Route route, Guide.Step next) {
    Stream.concat(route.here(true).stream(), route.here(false).stream()).filter(s -> !s.equals(next) && !app.progress().lastWords(s).isEmpty() && !window.isOpen(s.key())).findFirst().ifPresent(s -> {
      board.heading(app.guide().boss(s));
      steps.lastDeath(s);
      board.gap(5);
    });
  }

  // ---------- Endgame ----------

  /** Die Karte, in der man gerade steht. */
  private void thisMap() {
    var progress = app.progress();
    var chart = app.guide().atlas().chart(progress.zone);
    board.heading("Diese Karte");
    board.part("Boss", chart.bosses().isEmpty() ? "" : String.join(" / ", chart.bosses()));
    if (chart.hasBeacon()) board.part("Danach", "Precursor Beacon aktivieren, er deckt ein Stück vom Atlas auf.");
    if (chart.isSingleTry()) board.part("Achtung", chart.tries());
    if (!app.guide().atlas().isKnown(progress.zone)) board.part("Neu", "Diese Karte kennt Vadem noch nicht. Die Stufe ist aus dem Gebietslevel abgeleitet und zählt nicht für die Hauptquest. Reicht sie dort, hak den Schritt selbst ab.");
    if (progress.deathsInMap() > 0) board.part("Tode", progress.deathsInMap() == 1 ? "Einer in dieser Karte." : progress.deathsInMap() + " in dieser Karte.");
    board.gap(4);
  }

  /**
   * Nach einer Karte, in der es um die Hauptquest ging: Das Spiel meldet nicht, ob sie geschafft ist, also fragt Vadem. Wer es
   * nicht weiß, erfährt, woran man es sieht. „Später“ gilt bis zur nächsten Karte.
   */
  private void cameFrom(Guide.Step step) {
    var progress = app.progress();
    String field = progress.lastField();
    boolean lost = progress.hasLost(field) && (step.section().isAnyMap() || step.section().id().equals(field));
    boolean open = checking.equals(step.key());
    ask((lost ? "In " + app.guide().nameOf(field) + " bist du zuletzt gestorben. " : "") + asked(step) + (open ? "\n\nNachsehen: " + (step.get("nachsehen").isEmpty() ? app.route().finish(step) : step.get("nachsehen")) : ""),
        yes(step), notYet(step),
        open ? new Board.Button("Später", Board.Look.QUIET, window.then(() -> {
          checking = "";
          later = progress.mapVisits();
        })) : new Board.Button("Unsicher", Board.Look.SECOND, window.then(() -> checking = step.key())));
  }

  /**
   * Nach einem Kampf der Kampagne, dessen Ausgang das Spiel nicht meldet. „Ja, weiter“ gilt für ihn und alles davor im
   * selben Gebiet, nicht für das, was dort danach kommt. „Noch nicht“ gilt, bis man das Gebiet wieder betritt. Ist der Kampf
   * schon gewonnen, geht es nur noch um das, was danach offen ist.
   */
  private void howDidItGo(Guide.Step fight) {
    boolean isWon = app.progress().isHalfway(fight);
    ask(app.route().question(fight) + (isWon ? "" : (app.route().finish(fight).isEmpty() ? "" : "\nErkennbar daran: " + app.route().finish(fight))),
        new Board.Button("Ja, weiter", Board.Look.MAIN, won(fight).click()), notYet(fight));
  }

  /**
   * Verkleinert steht unter dem Schritt höchstens noch eins: eine Frage, die den nächsten Schritt bestimmt, sonst ein Hinweis.
   * Nach einem Buch fragt Vadem auch hier, denn nur jetzt weiß es der Spieler noch. own ist ein Schritt, den er selbst aufgeklappt
   * hat, oder null, details der, bei dem er auch „Mehr dazu“ offen hat.
   */
  void small(Lead lead, Guide.Step own, String details) {
    var route = app.route();
    var left = leftMap();
    var fight = route.unsure();
    // Steht die Frage nach dem Fundstück schon groß da, gehören ihre Antworten direkt darunter, sonst gälten sie für eine andere.
    if (lead != null && lead.way() == Lead.Way.ASK) {
      board.question(lead.note(), hasFind(lead.goal()), hasNot(lead.goal()));
      if (lead.goal().isBench()) board.link("Werkbank schon nutzbar", window.then(() -> app.remember("werkbank")));
    }
    else if (left != null) board.question(asked(left), yes(left), notYet(left));
    else if (fight != null) board.question(route.question(fight), won(fight), notYet(fight));
    else if (!app.progress().bookQuestion().isEmpty()) whichBook();
    else if (own != null) board.text(own.get("weg").replaceFirst("(?<=[.?!]) .*", ""), 12.5, false, Theme.SOFT);
    else if (lead == null) return;
    else if (lead.isChosen() && route.asksForFind(lead.goal())) board.question(lead.goal().get("dabei"), hasFind(lead.goal()), hasNot(lead.goal()));
    else if (lead.isChosen() && Route.isAnywhere(lead.step()) && !route.isHere(lead.step()) && !route.question(lead.step()).isEmpty()) board.question(route.question(lead.step()), yes(lead.step()), notYet(lead.step()));
    // Wer sich den Weg aufgeklappt hat, sucht ihn gerade. Das geht einem Hinweis zum Hauptweg vor.
    else if (lead.isChosen() && lead.way() == Lead.Way.HERE && details.equals(lead.step().key()) && !lead.step().get("weg").isEmpty()) board.text(lead.step().get("weg"), 12.5, false, Theme.SOFT);
    else if (lead.offer() != null && lead.note().equals(route.opportunity(lead.offer()))) board.link("Abstecher: " + lead.note(), window.then(() -> app.remember("abstecher " + lead.offer().key())));
    else if (!lead.note().isEmpty()) board.text(lead.note(), 12.5, false, Theme.SOFT);
    else nearby(lead);
  }

  /** Ist auf dem Hauptweg im selben Gebiet noch ein dauerhafter Bonus offen, steht da, welcher. Das gilt auch für einen Fund, den man erst woanders abgibt. */
  private void nearby(Lead lead) {
    var near = lead.isMain() && lead.goal() == null ? app.route().nearby(lead) : List.<Guide.Step>of();
    if (!near.isEmpty()) board.star("Freiwillig hier: " + String.join(", ", near.stream().map(b -> b.gain().contains(app.guide().nameOf(b)) ? b.gain() : app.guide().nameOf(b) + " · " + b.gain()).toList()), window.then(() -> window.open(near.getFirst())));
  }

  private Board.Button hasFind(Guide.Step goal) {
    return new Board.Button("Ja", Board.Look.MAIN, window.then(() -> app.remember("haken " + app.guide().findOf(goal).key())));
  }

  private Board.Button hasNot(Guide.Step goal) {
    return new Board.Button("Nein", Board.Look.SECOND, window.then(() -> app.remember("fehlt " + goal.key())));
  }

  /** Die Karte der Hauptquest, aus der man gerade kommt, wenn der Spieler nicht „Später“ gesagt hat, sonst null. */
  private Guide.Step leftMap() {
    return later == app.progress().mapVisits() ? null : app.route().justLeft();
  }

  private static String asked(Guide.Step step) {
    return step.get("frage").isEmpty() ? "Hast du „" + step.title() + "“ geschafft?" : step.get("frage");
  }

  private Board.Button yes(Guide.Step step) {
    return new Board.Button("Ja", Board.Look.MAIN, window.then(() -> app.remember(step.isBench() ? "werkbank" : "haken " + step.key())));
  }

  private Board.Button notYet(Guide.Step step) {
    return new Board.Button("Noch nicht", Board.Look.SECOND, window.then(() -> app.remember("fehlt " + step.key())));
  }

  /**
   * Gewonnen: Das gilt auch für alles, was im selben Gebiet davor kommt, nicht für das danach. Gehört zu dem Schritt noch etwas
   * nach dem Kampf, ist mit diesem „Ja“ nur der Kampf gemeint, und Vadem fragt nach dem Rest einzeln.
   */
  private Board.Button won(Guide.Step fight) {
    var steps = fight.section().steps();
    var won = steps.subList(0, steps.indexOf(fight) + 1).stream().filter(s -> s.isStory() && app.progress().isOpen(s)).toList();
    boolean isRestOpen = fight.isWonFirst() && !app.progress().isHalfway(fight);
    return new Board.Button("Ja", Board.Look.MAIN, window.then(() -> won.forEach(s -> app.remember((isRestOpen && s.equals(fight) ? "gewonnen " : "haken ") + s.key()))));
  }

  /**
   * Ein Buch mit Punkten, das nicht am Fundort gelesen wurde. Kommen mehrere infrage, sagt der Spieler, welches es war.
   * Weiß er es nicht, bleiben alle ungeklärt, und Vadem fragt nicht noch einmal.
   */
  private void whichBook() {
    var progress = app.progress();
    var from = progress.bookQuestion();
    if (from.isEmpty()) return;
    // Bis zum Klick kann ein weiteres Buch gelesen sein. Die Antwort gilt trotzdem für das, nach dem hier gefragt wurde.
    String asked = progress.askedBook();
    var answers = new ArrayList<Board.Button>();
    for (var book : from) answers.add(new Board.Button(book.origin(), Board.Look.SECOND, window.then(() -> app.remember("buch " + asked + " " + book.key()))));
    answers.add(new Board.Button("Weiß ich nicht", Board.Look.QUIET, window.then(() -> app.remember("buch-unklar " + asked))));
    ask(progress.bookOccasion() + " Woher war das Buch?", answers.toArray(Board.Button[]::new));
  }

  /** Zwischen Kampagne und erster Karte drängt nichts mehr: Was sicher liegen blieb, lässt sich jetzt gut holen. */
  private void leftBehind(Route route) {
    int missed = route.missedBonuses().size();
    if (missed == 0 || !route.isEndgame() || !route.isInTown() || app.progress().mapsOpened() > 0) return;
    board.link(missed == 1 ? "1 dauerhafter Bonus aus der Kampagne fehlt noch" : missed + " dauerhafte Boni aus der Kampagne fehlen noch", () -> window.show(GuideWindow.Tab.HERO, "boni"));
    board.gap(3);
  }

  private void beside(Route route) {
    var open = route.besideQuest();
    if (open.isEmpty()) return;
    var good = open.stream().filter(s -> s.kind() == Guide.Kind.LOHNT).toList();
    var minor = open.stream().filter(s -> s.kind() != Guide.Kind.LOHNT).toList();
    if (route.isInTown() && !good.isEmpty()) {
      board.heading("Lohnt sich nebenbei");
      steps.rows(good, true);
    } else if (!good.isEmpty()) fold("Lohnt sich nebenbei", good.size(), () -> steps.rows(good, true));
    if (!minor.isEmpty()) fold("Kann warten", minor.size(), () -> steps.rows(minor, true));
  }

  // ---------- Hinweise und Fragen, immer nur eine auf einmal ----------

  /** Hinweise zum Programm. */
  private void news() {
    String version = app.newVersion();
    if (!version.isEmpty()) {
      if (app.isUpdating()) ask("Vadem " + version + " wird geladen. Danach öffnet sich das Installationsprogramm.");
      else ask("Vadem " + version + " ist verfügbar (installiert: " + App.VERSION + "). Dein Stand bleibt erhalten.",
          new Board.Button("Aktualisieren", Board.Look.MAIN, app::update), new Board.Button("Neuigkeiten", Board.Look.SECOND, () -> app.opener().page(Updates.LATEST)), new Board.Button("Später", Board.Look.QUIET, () -> app.offerUpdate("")));
    } else if (app.settings().isUpdateQuestionOpen()) {
      ask("Darf Vadem beim Start bei GitHub nachsehen, ob es eine neue Version gibt? Über dich und dein Spiel wird nichts verschickt. GitHub sieht deine IP-Adresse, wie jede Website.",
          new Board.Button("Ja", Board.Look.MAIN, () -> app.allowUpdates(true)), new Board.Button("Nein", Board.Look.SECOND, () -> app.allowUpdates(false)));
    } else if (app.hero().isForeign() && app.settings().get("sprachhinweis", 1) == 1) {
      ask(app.hero().isTranslated() ? "Dein Spiel läuft nicht auf Englisch. Gebiete, Level und Tode erkennt Vadem trotzdem, nach Quests und Bossen fragt es dich."
              : app.hero().isSurelyForeign() ? "Dein Spiel läuft nicht auf Englisch. Gebiete erkennt Vadem trotzdem, nach Level, Quests und Bossen fragt es dich."
              : "Dein Level stand noch nicht im Log. Läuft dein Spiel auf Englisch, kommt es mit dem nächsten Aufstieg von selbst.",
          new Board.Button("Verstanden", Board.Look.SECOND, window.then(() -> app.settings().set("sprachhinweis", 0))));
    } else if (app.settings().isKeyQuestionOpen() && app.hero().level() > 1 && app.route().isInTown()) {
      ask("Vadem kann zur Seite rücken, wenn du im Spiel Inventar oder Skills öffnest, und ein Teil gleich nach Strg+C zeigen. Dafür prüft es, ob du gerade " + letters()
              + ", Strg, Alt, Enter oder Esc drückst, nur solange das Spiel vorn ist. Gespeichert wird davon nichts.",
          new Board.Button("Einschalten", Board.Look.MAIN, () -> app.allowKeys(true)), new Board.Button("Lieber nicht", Board.Look.SECOND, () -> app.allowKeys(false)));
    }
  }

  private String letters() {
    return Panels.ALL.stream().map(app.keys()::letter).filter(c -> c != 0).map(c -> "" + (char) c.intValue()).collect(Collectors.joining(", "));
  }

  /**
   * Manche Boni meldet das Spiel nicht. Statt zu raten, fragt Vadem einmal nach. Wer es nicht mehr weiß, erfährt, wo
   * man im Spiel nachsieht. Das bleibt dann bei allen weiteren Fragen stehen, denn der Blick lohnt sich für alle auf einmal.
   */
  private boolean isAsking() {
    return !askLater && (app.route().openQuestion() != null || !app.route().earlierBonuses().isEmpty());
  }

  /** Beginnt das Log mitten in der Kampagne, fragt Vadem nur einmal nach allem, was davor lag. */
  private void earlier(List<Guide.Step> bonuses) {
    String first = "„" + app.route().todo(bonuses.getFirst()).title() + "“";
    ask("Was dein Charakter vorher gemacht hat, steht nicht im Log. Hast du bis dahin alle dauerhaften Boni geholt? Es geht um " + (bonuses.size() == 1 ? first : bonuses.size() + ", zum Beispiel " + first) + ".",
        new Board.Button("Ja, alle", Board.Look.MAIN, window.then(() -> bonuses.forEach(s -> app.remember(s.isBench() ? "werkbank" : "haken " + s.key())))),
        new Board.Button("Einzeln durchgehen", Board.Look.SECOND, () -> window.show(GuideWindow.Tab.HERO, "boni")),
        new Board.Button("Später", Board.Look.QUIET, window.then(() -> askLater = true)));
    board.link("Stattdessen den Charakter einlesen", () -> window.show(GuideWindow.Tab.HERO, GuideWindow.IMPORT));
  }

  private void question() {
    var earlier = app.route().earlierBonuses();
    if (!earlier.isEmpty()) {
      earlier(earlier);
      return;
    }
    var step = app.route().openQuestion();
    var together = app.route().askedTogether(step);
    if (!singly && together.size() > 1) {
      ask(step.get("zusammen") + (unsure ? "\n\nNachsehen: " + app.route().lookUp(together) : ""),
          new Board.Button("Ja, alle", Board.Look.MAIN, window.then(() -> together.forEach(s -> app.remember(s.isBench() ? "werkbank" : "haken " + s.key())))),
          new Board.Button("Einzeln", Board.Look.SECOND, window.then(() -> singly = true)),
          unsure ? new Board.Button("Später", Board.Look.QUIET, window.then(() -> askLater = true))
              : new Board.Button("Weiß ich nicht", Board.Look.SECOND, window.then(() -> unsure = true)));
      return;
    }
    String gain = step.get("lohn");
    ask(app.route().question(step) + (gain.isEmpty() ? "" : "\nBelohnung: " + gain + ".") + (unsure ? "\n\nNachsehen: " + app.route().lookUp(step) : ""),
        new Board.Button("Ja", Board.Look.MAIN, window.then(() -> app.remember(step.isBench() ? "werkbank" : "haken " + step.key()))),
        new Board.Button("Nein", Board.Look.SECOND, window.then(() -> app.remember("fehlt " + step.key()))),
        unsure ? new Board.Button("Später", Board.Look.QUIET, window.then(() -> askLater = true))
            : new Board.Button("Weiß ich nicht", Board.Look.SECOND, window.then(() -> unsure = true)));
    if (unsure) board.link("Stattdessen den Charakter einlesen", () -> window.show(GuideWindow.Tab.HERO, GuideWindow.IMPORT));
  }

  private void ask(String text, Board.Button... answers) {
    board.notice(text, Theme.TEXT, List.of(answers));
    board.gap(4);
  }

  /** Nach einer längeren Pause steht da, wann zuletzt gespielt wurde und was geschafft war. */
  private void lastPlayed() {
    String since = app.hero().pauseSince(LocalDateTime.now());
    if (since.isEmpty()) return;
    var last = app.route().lastDone();
    board.gap(3);
    board.text("Zuletzt gespielt " + when(Hero.time(since)) + "." + (last == null ? "" : " Geschafft war: " + last.title() + "."), 12.5, false, Theme.SOFT);
  }

  static String when(LocalDateTime time) {
    long days = Duration.between(time.toLocalDate().atStartOfDay(), LocalDate.now().atStartOfDay()).toDays();
    String clock = " um " + time.format(DateTimeFormatter.ofPattern("HH:mm")) + " Uhr";
    if (days == 0) return "heute" + clock;
    if (days == 1) return "gestern" + clock;
    return days < 14 ? "vor " + days + " Tagen" : "am " + time.format(DateTimeFormatter.ofPattern("d.M.yyyy"));
  }

  // ---------- Hilfe ----------

  /** Vor einem Endboss: fehlt noch etwas? Die Tipps selbst stehen unter „Charakter“. */
  private void readiness(Guide.Step step) {
    var advice = app.advice();
    boolean stuck = app.route().stuck() != null;
    if (step.get("check").isEmpty() || app.progress().isHalfway(step) || stuck && advice.knowsResistances()) return;
    int count = advice.beforeBoss().size();
    var elements = List.of(step.get("check").split(", "));
    board.gap(7);
    if (!advice.knowsResistances()) {
      String icon = Stream.of(GearCheck.ELEMENTS).filter(e -> e[1].equals(elements.getFirst())).map(e -> e[2]).findFirst().orElse("pruefen");
      board.fact(icon, (elements.size() > 1 ? "Je " : "") + advice.wantedResistance() + " % Resistenz gegen " + together(elements) + " sollten es sein. Deine zeigt Taste C.", Theme.TEXT);
    } else if (count == 0) {
      var open = advice.unknownForFight();
      if (open.isEmpty()) board.fact("gut", "Deine Ausrüstung reicht für diesen Kampf, soweit Vadem sie kennt.", Theme.TEXT);
      else board.fact("pruefen", "Deine " + (elements.size() == 1 ? elements.getFirst() + "-Resistenz reicht" : "Resistenzen gegen " + together(elements) + " reichen") + ". " + together(open) + " kennt Vadem noch nicht.", Theme.TEXT);
    }
    // Nach mehreren Toden stehen dieselben Tipps gleich darunter.
    if (count == 0 || stuck) return;
    if (!advice.knowsResistances()) board.gap(3);
    // Dieselbe Zahl steht schon oben am Reiter.
    if (count == advice.tips().stream().filter(t -> t.topic() != Advice.Topic.SHOW).count()) return;
    board.link(count == 1 ? "1 Tipp für diesen Kampf" : count + " Tipps für diesen Kampf", () -> window.show(GuideWindow.Tab.HERO, ""));
  }

  private static String together(List<String> names) {
    int last = names.size() - 1;
    return last == 0 ? names.getFirst() : String.join(", ", names.subList(0, last)) + " und " + names.get(last);
  }

  /** Nach mehreren Toden an derselben Stelle: was am meisten hilft und woher man es bekommt. */
  private void stuck(Route route, List<Advice.Tip> shown) {
    var place = route.stuck();
    if (place == null) return;
    var tips = app.advice().help(place).stream().filter(t -> !shown.contains(t)).toList();
    if (tips.isEmpty()) return;
    board.heading(app.progress().deaths() + "-mal gestorben" + (route.isInTown() ? " in " + place.name() : "") + ": Das hilft");
    window.tips(tips.stream().limit(MOST_TIPS).toList());
    var links = new ArrayList<Board.Choice>();
    if (tips.size() > MOST_TIPS) links.add(new Board.Choice("Alle Tipps", false, () -> window.show(GuideWindow.Tab.HERO, "")));
    links.add(new Board.Choice("Hilfe ausblenden", false, window.then(() -> app.remember("hilfe-aus " + place.id()))));
    board.links(links);
    board.gap(3);
  }

  private void shopping(List<Advice.Tip> list) {
    board.heading("Hier einkaufen");
    window.tips(list);
    window.searchLink();
    board.link("Schon eingekauft", window.then(() -> app.remember("eingekauft")));
    board.gap(3);
  }

  // ---------- Listen ----------

  /** Offene Schritte der Hauptquest woanders: im selben Gebiet wie der nächste oder in freier Reihenfolge. Gibt zurück, was liegen geblieben ist. */
  private List<Guide.Step> elsewhere(List<Guide.Step> open, Guide.Step next) {
    var section = next.section();
    String group = section.get("gruppe");
    var together = open.stream().filter(s -> s.section().equals(section)).toList();
    var free = open.stream().filter(s -> !group.isEmpty() && s.section().get("gruppe").equals(group) && !together.contains(s)).toList();
    var left = open.stream().filter(s -> !together.contains(s) && !free.contains(s) && app.progress().wasIn(s.section())).toList();
    if (!together.isEmpty()) {
      board.heading("Danach in " + section.name());
      steps.rows(together, false);
    }
    if (!free.isEmpty()) {
      board.heading("Geht auch zuerst");
      steps.rows(free, true);
    }
    return left;
  }

  private void unticked(List<Guide.Step> left) {
    board.text("Schon geschafft: aufklappen, dann „Erledigt“.", 12.5, false, Theme.SOFT);
    board.gap(5);
    steps.rows(left, true);
  }

  /** Vorn steht, was sich lohnt und in der Stadt noch nicht dran war. Was dort schon einmal dastand, wartet darunter in einer Zeile, bis der Spieler es abhakt. */
  private void optional(List<Guide.Step> open) {
    var good = open.stream().filter(s -> s.kind() == Guide.Kind.LOHNT && !app.progress().isSeen(s)).toList();
    boolean hidden = app.progress().isLeagueHidden();
    var minor = open.stream().filter(s -> !good.contains(s) && !(hidden && s.kind() == Guide.Kind.LIGA)).toList();
    // Wer hier mehrmals gestorben ist, braucht erst Hilfe beim Kampf. Der Rest bleibt mit einem Klick erreichbar.
    if (app.route().stuck() != null && good.size() > 1) {
      board.gap(4);
      fold("Lohnt sich hier", good.size(), () -> steps.rows(good, false));
      board.gap(4);
    } else if (!good.isEmpty()) {
      board.heading("Lohnt sich hier");
      steps.rows(good, false);
    }
    if (minor.isEmpty()) return;
    if (good.isEmpty()) board.gap(4);
    fold("Kann warten", minor.size(), () -> {
      steps.rows(minor, step -> step.kind() == Guide.Kind.LIGA ? "Liga" + (step.get("lohn").isEmpty() ? "" : ", " + step.get("lohn")) : step.get("lohn"));
      if (minor.stream().anyMatch(s -> s.kind() == Guide.Kind.LIGA)) board.link("Ligahinweise ausblenden", window.then(() -> app.remember("liga-aus")));
    });
  }

  /** Eine Zeile für alles, was gerade nicht dran ist. Ein Klick zeigt es darunter. */
  private void fold(String name, int count, Runnable body) {
    boolean open = window.isUnfolded(name);
    board.link(name + ": " + count + (open ? " ausblenden" : ""), window.unfold(name));
    if (!open) return;
    board.gap(4);
    body.run();
  }

  private void afterwards(Route route, List<Guide.Step> story, Guide.Step next) {
    var parent = route.sideParent();
    var all = Stream.concat(story.stream(), route.elsewhere().stream()).toList();
    var after = parent == null ? route.after(all) : null;
    if (parent == null && after == null) return;
    board.then();
    board.text("Danach: " + (parent != null ? "zurück nach " + parent.name() : route.headline(after) + (after.place().isEmpty() || after.section().id().equals(next.section().id()) && !route.isTrialHere(next) ? "" : " (" + after.place() + ")")), 12.5, false, Theme.SOFT);
  }

  // ---------- Unten ----------

  private void footer(Route route, List<Guide.Step> left) {
    var done = Stream.of(route.tickedBefore(), route.doneHere(true), route.doneHere(false)).flatMap(List::stream).toList();
    board.gap(4);
    if (!isResting(route)) {
      if (!left.isEmpty()) fold("Noch nicht abgehakt", left.size(), () -> unticked(left));
      if (isAsking()) fold("Offene Frage", 1, this::question);
    }
    if (!done.isEmpty()) fold("Erledigt", done.size(), () -> steps.rows(done, false));
    if (route.isInTown() && !route.isEndgame()) board.link("Personen und Quests", () -> window.show(GuideWindow.Tab.LOOKUP, "wozu"));
    map();
    if (isNew()) keys();
  }

  /** Wer gerade anfängt, sieht noch, wie Vadem bedient wird. Danach steht das nur in den Einstellungen und in der Hilfe. */
  private boolean isNew() {
    return app.progress().highestAct() == 1 && !app.progress().wasVisited(LEARNED);
  }

  /** Mit welchen Tasten man beide Fenster aus dem Weg räumt. Man braucht sie genau dann, wenn eins gerade im Weg ist. */
  private void keys() {
    var out = new ArrayList<String>();
    if (app.keys().number("anleitung") > 0) out.add(app.keys().name("anleitung") + " blendet dieses Fenster aus und ein");
    if (app.keys().number("karte") > 0) out.add(app.keys().name("karte") + " die Karte");
    if (out.isEmpty()) return;
    board.gap(3);
    board.text((out.size() == 1 && app.keys().number("anleitung") == 0 ? app.keys().name("karte") + " blendet die Karte aus und ein" : String.join(", ", out)) + ".", 12, false, Theme.SOFT);
  }

  /** Andere Fassung der Karte wählen, oder ein Hinweis, wenn es keine gibt. */
  private void map() {
    var progress = app.progress();
    if (!app.settings().isMapOn() || app.route().isInTown()) return;
    int count = app.maps().of(progress.zone).size();
    if (count == 0 && !Atlas.isMap(progress.zone) && progress.markersOf(progress.zone).isEmpty() && !app.mapWindow().isEditing())
      board.link("Eigene Karte anlegen", window.then(() -> app.mapWindow().setEditing(true)));
    if (count == 0) return;
    int now = Math.min(progress.mapChoice(progress.zone), count - 1);
    String note = app.maps().of(progress.zone).get(now).note();
    if (!note.isEmpty()) board.text("Karte: " + note, 12.5, false, Theme.SOFT);
    var links = new ArrayList<Board.Choice>();
    if (count > 1) links.add(new Board.Choice("Andere Skizze zeigen (" + (now + 1) + " von " + count + ")", false, window.then(() -> app.remember("karte " + progress.zone + " " + (now + 1) % count))));
    if (isNew()) links.add(new Board.Choice("Zeichen auf der Karte erklären", false, () -> window.show(GuideWindow.Tab.LOOKUP, "zeichen")));
    if (!links.isEmpty()) board.links(links);
  }
}
