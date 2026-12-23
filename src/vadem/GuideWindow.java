package vadem;

import java.awt.Color;
import java.awt.Point;
import java.io.IOException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Das Fenster mit der Anleitung. */
final class GuideWindow {
  private static final int WIDTH = 368;
  private static final double SCREEN_SHARE = 0.82;
  private static final Point START = new Point(8, 8);
  private static final List<String> REASONS = List.of("Ist schon erledigt", "Weg stimmt nicht", "Reihenfolge stimmt nicht", "Text ist unklar", "Karte passt nicht");
  static final String AFFILIATION = "This product isn't affiliated with or endorsed by Grinding Gear Games in any way.";

  enum Tab { STORY, OPTIONAL, BUILD, GEAR, MORE }

  private final App app;
  private final Board board;
  private final Overlay window;
  private Tab tab = Tab.STORY;
  private String page = "";
  private String openRow;
  private String shown = "";
  private String reporting = "";
  private boolean settings;
  private boolean details;
  private boolean checkOpen = true;
  private boolean showDone;
  private boolean showMissed;
  private boolean showHeroes;
  private boolean collapsed;
  private String copied;

  GuideWindow(App app) {
    this.app = app;
    this.board = new Board(p -> window().moveTo(p), () -> app.savePlace("anleitung", window()));
    this.window = new Overlay(App.NAME, board);
    placeAtStart();
  }

  Overlay window() {
    return window;
  }

  Board board() {
    return board;
  }

  void placeAtStart() {
    window.place(app.setting("anleitung.x", -1), app.setting("anleitung.y", -1), START);
  }

  /** Neues Gebiet: wieder den passenden Reiter zeigen. */
  void enterZone() {
    var route = app.route();
    tab = route.here(true).isEmpty() && !route.here(false).isEmpty() ? Tab.OPTIONAL : Tab.STORY;
    settings = false;
    reset();
  }

  private void reset() {
    page = "";
    openRow = null;
    reporting = "";
    details = false;
    showDone = false;
    showMissed = false;
    showHeroes = false;
    copied = null;
  }

  /** Der aufgeklappte Schritt, wenn er hier zu tun ist, sonst der nächste. Danach richtet sich die Karte. */
  Guide.Step focus() {
    var route = app.route();
    return Stream.concat(route.here(true).stream(), route.here(false).stream()).filter(s -> s.key().equals(openRow)).findFirst().orElse(route.next());
  }

  void show(Tab tab, String page) {
    settings = false;
    this.tab = tab;
    reset();
    this.page = page;
    app.refresh();
  }

  private Runnable then(Runnable change) {
    return () -> {
      change.run();
      app.refresh();
    };
  }

  // ---------- Aufbau ----------

  void render() {
    double solid = app.isAgreed() ? app.setting("anleitung.sichtbar", 88) / 100.0 : 1;
    board.begin(Theme.px(WIDTH), solid, app.isColored() ? app.names()::find : t -> List.of());
    if (!app.isAgreed()) welcome();
    else if (app.isReading()) reading();
    else if (collapsed) header();
    else {
      header();
      heroLine();
      board.gap(3);
      board.divider();
      board.gap(4);
      if (settings) settings();
      else body();
    }
    String now = settings + "/" + tab + "/" + page + "/" + app.progress().zone;
    window.fit(board.end((int) (window.screenHeight() * SCREEN_SHARE), now.equals(shown)));
    shown = now;
  }

  private void header() {
    var route = app.route();
    var next = route.next();
    String zone = app.progress().zone;
    String title = zone.isEmpty() ? "Warte auf das Spiel" : app.guide().nameOf(zone);
    if (collapsed && next != null) title = next.title();
    board.header(title, collapsed ? Theme.bold(13.5) : Theme.title(20), collapsed ? Theme.TEXT : Theme.GOLD, List.of(
        new Board.Control("karte", app.isMapOn(), app::toggleMap),
        new Board.Control("regler", settings, then(() -> {
          settings = !settings;
          collapsed = false;
        })),
        new Board.Control(collapsed ? "gross" : "klein", false, then(() -> collapsed = !collapsed)),
        new Board.Control("zu", false, App::quit)));
  }

  /** Mit wem gespielt wird. Ein Klick zeigt die anderen Charaktere. */
  private void heroLine() {
    var hero = app.hero();
    String line = hero.name().isEmpty() ? "Charakter noch ohne Namen" : hero.name();
    if (hero.level() > 0) line += "  ·  Level " + hero.level();
    if (!app.progress().zone.isEmpty() && !app.route().isInTown()) line += "  ·  Gebiet " + app.progress().zoneLevel;
    int free = app.progress().freePoints();
    board.pair(line, then(() -> showHeroes = !showHeroes), free > 0 ? free + (free == 1 ? " Punkt" : " Punkte") + " frei (P)" : "", Theme.GOLD, () -> show(Tab.BUILD, ""));
    if (!showHeroes) return;
    var others = app.roster().named().stream().filter(h -> h != hero).toList();
    board.gap(4);
    board.text(others.isEmpty() ? "Andere Charaktere erscheinen hier, sobald sie ein Level aufsteigen."
        : "Falscher Charakter? Den richtigen anklicken.", 12.5, false, Theme.SOFT);
    for (var other : others) {
      board.gap(4);
      board.row(other.name() + ", " + app.guide().nameOf(other.progress().zone), "Level " + other.level(), false, Theme.SOFT, then(() -> {
        app.remember("charakter " + other.name());
        showHeroes = false;
      }));
    }
  }

  private void body() {
    var route = app.route();
    var story = route.here(true);
    var elsewhere = route.elsewhere();
    var optional = route.here(false);
    int missed = (int) route.bonuses().stream().filter(app.progress()::isDone).count();
    board.tabs(List.of(
        tab("Story " + (story.size() + elsewhere.size()), Tab.STORY),
        tab("Optional " + optional.size(), Tab.OPTIONAL),
        tab("Build", Tab.BUILD),
        tab("Ausrüstung", Tab.GEAR),
        tab("Mehr", Tab.MORE)));
    board.gap(8);
    board.startScrolling();
    if (!app.problem().isEmpty()) {
      board.notice(app.problem(), Theme.WARN, null);
      board.gap(6);
    }
    if (tab == Tab.STORY) update();
    if (tab == Tab.STORY || tab == Tab.OPTIONAL) hints();
    switch (tab) {
      case STORY -> storyTab(story, elsewhere);
      case OPTIONAL -> optionalTab(optional, route.missedBonuses());
      case BUILD -> buildTab();
      case GEAR -> gearTab();
      case MORE -> moreTab(missed);
    }
  }

  private Board.Choice tab(String name, Tab target) {
    return new Board.Choice(name, tab == target, () -> show(target, ""));
  }

  private void update() {
    String version = app.newVersion();
    if (!version.isEmpty()) {
      board.notice("Vadem " + version + " ist da. Du hast " + App.VERSION + ". Dein Stand bleibt beim Aktualisieren erhalten.", Theme.TEXT, null);
      board.gap(5);
      board.buttons(0, List.of(new Board.Button("Seite zum Laden öffnen", Board.Look.MAIN, () -> app.openPage(Updates.LATEST)),
          new Board.Button("Später", Board.Look.QUIET, () -> app.offerUpdate(""))));
      board.gap(8);
    } else if (app.isUpdateQuestionOpen()) {
      board.notice("Soll ich beim Start nachsehen, ob es eine neue Version gibt? Dafür frage ich GitHub. Über dich und dein Spiel schicke ich nichts mit, deine IP-Adresse sieht GitHub wie bei jedem Seitenaufruf.", Theme.TEXT, null);
      board.gap(5);
      board.buttons(0, List.of(new Board.Button("Ja, nachsehen", Board.Look.MAIN, () -> app.allowUpdates(true)),
          new Board.Button("Nein", Board.Look.QUIET, () -> app.allowUpdates(false))));
      board.gap(8);
    }
  }

  private void hints() {
    var route = app.route();
    int behind = route.levelsBehind();
    if (behind > 0 && route.stuck() == null) {
      board.notice("Du bist " + behind + " Level unter dem Gebiet. Töte unterwegs mehr Gegner oder hol erst Optionales nach.", Theme.GOLD, null);
      board.gap(6);
    }
    if (app.hero().isForeign() && app.setting("sprachhinweis", 1) == 1) {
      board.notice("Ich sehe dein Level nicht. Läuft das Spiel auf Deutsch? Level, Punkte und Bosse erkenne ich nur in der englischen Fassung. Gebiete gehen immer.",
          Theme.TEXT, then(() -> app.set("sprachhinweis", 0)));
      board.gap(6);
    }
    stuck(route);
    if (route.isInTown() && !app.hero().isListClosed()) shoppingList(app.advice().shopping());
    skillChange();
  }

  /** Nach mehreren Toden an derselben Stelle: was am meisten hilft. */
  private void stuck(Route route) {
    var place = route.stuck();
    if (place == null) return;
    int times = app.progress().deaths();
    board.heading(route.isInTown() ? "Hilfe für " + place.name() : "Hier hängt es gerade");
    board.text("Schon " + times + "-mal" + (route.isInTown() ? "" : " hier") + " gestorben. Das hilft jetzt am meisten:", 13, false, Theme.TEXT);
    points(app.advice().help(place));
    board.gap(6);
    board.text("Hinweis ausblenden", 12.5, false, Theme.SOFT, then(() -> app.remember("hilfe-aus " + place.id())));
    board.gap(6);
  }

  /** Was noch unbekannt ist, steht blasser da und ohne Zeichen. */
  private void points(List<Advice.Point> points) {
    for (var point : points) board.check(point.icon(), point.title(), point.text(), point.verdict() == null ? Theme.SOFT : Theme.TEXT, sign(point.verdict()));
  }

  private void shoppingList(List<Advice.Purchase> list) {
    if (list.isEmpty()) return;
    board.heading("Einkaufszettel");
    purchases(list);
    board.gap(6);
    board.text("Eingekauft, ausblenden", 12.5, false, Theme.SOFT, then(() -> app.remember("eingekauft")));
    board.gap(6);
  }

  private void purchases(List<Advice.Purchase> list) {
    for (var purchase : list) board.check(purchase.icon(), purchase.title(), purchase.text() + " Bei " + purchase.from() + ".", Theme.TEXT, "");
  }

  /** Der Build sieht auf diesem Level andere Skills oder Supports vor als beim letzten Mal. */
  private void skillChange() {
    var build = app.build();
    int level = app.hero().level();
    if (build == null || level == 0) return;
    var changes = build.changes(app.skillsSeen(), level);
    if (changes.isEmpty()) return;
    board.heading("Dein Build ändert sich");
    changes(changes);
    board.gap(6);
    board.text("Umgebaut, ausblenden", 12.5, false, Theme.SOFT, app::seeSkills);
    board.gap(6);
  }

  private void changes(List<Build.Change> changes) {
    for (var change : changes) {
      String name = app.gem(change.id());
      if (change.isGone()) board.check("skill-gem", name, "Brauchst du nicht mehr.", Theme.SOFT, "");
      else {
        var parts = new ArrayList<String>();
        if (change.isNew()) parts.add("Neu, aus einem Uncut " + app.gemType(change.id()) + " Gem" + tier(change.id()) + ".");
        if (!change.more().isEmpty()) parts.add((change.isNew() ? "Support: " : "Dazu: ") + change.more().stream().map(id -> app.gem(id) + tier(id)).collect(Collectors.joining(", ")) + ".");
        if (!change.less().isEmpty()) parts.add("Raus: " + change.less().stream().map(app::gem).collect(Collectors.joining(", ")) + ".");
        board.check("skill-gem", name, String.join(" ", parts), Theme.TEXT, "");
      }
    }
  }

  private String tier(String id) {
    int tier = app.gemTier(id);
    return tier > 0 ? " (ab Level " + tier + ")" : "";
  }

  // ---------- Story ----------

  private void storyTab(List<Guide.Step> story, List<Guide.Step> elsewhere) {
    var route = app.route();
    if (app.progress().zone.isEmpty()) {
      if (app.logFile() == null) {
        board.text("Ich finde Path of Exile 2 nicht. Zeig mir die Datei „Client.txt“ im Ordner „logs“ des Spiels.", 13.5, false, Theme.TEXT);
        board.gap(8);
        board.buttons(0, List.of(new Board.Button("Client.txt auswählen", Board.Look.MAIN, app::chooseLog)));
      } else board.text("Starte Path of Exile 2 und lade deinen Charakter. Danach geht es hier von selbst los.", 13.5, false, Theme.TEXT);
      return;
    }
    var next = route.next();
    comeback();
    if (next == null) {
      board.text("Die Hauptquest ist geschafft. So geht es danach weiter:", 13.5, false, Theme.TEXT);
      board.gap(6);
      stepRows(app.guide().pages(Guide.ENDGAME).stream().filter(s -> !app.progress().isDone(s)).toList(), true);
      mapLine();
      return;
    }
    if (openRow == null || !showDone && isGone(Stream.concat(story.stream(), elsewhere.stream()))) openRow = next.key();
    stepRows(story, false);
    if (!elsewhere.isEmpty()) {
      board.heading(story.isEmpty() ? "Hier geht die Hauptquest weiter" : "Noch offen? Sonst abhaken");
      stepRows(elsewhere, false);
    }
    var all = new ArrayList<>(story);
    all.addAll(elsewhere);
    var parent = route.sideParent();
    var after = parent == null ? route.after(all) : null;
    if (parent != null) afterwards("zurück nach " + parent.name());
    else if (after != null) afterwards(after.title() + (after.section().id().equals(app.progress().zone) ? "" : " (" + after.section().name() + ")"));
    doneRows(route.doneHere(true));
    mapLine();
  }

  /** Der aufgeklappte Schritt hat sich gerade selbst abgehakt. Dann klappt der nächste auf. Selbst Zugeklapptes bleibt zu. */
  private boolean isGone(Stream<Guide.Step> open) {
    return !openRow.isEmpty() && open.noneMatch(s -> s.key().equals(openRow));
  }

  private void afterwards(String text) {
    board.gap(2);
    board.text("Danach: " + text, 12.5, false, Theme.SOFT);
  }

  /** Nach einer längeren Pause: wo war ich. Der nächste Schritt steht direkt darunter. */
  private void comeback() {
    String since = app.hero().pauseSince(LocalDateTime.now());
    if (since.isEmpty()) return;
    var last = app.route().lastDone();
    var text = new StringBuilder("Willkommen zurück. Zuletzt: " + when(Hero.time(since)) + ".\n");
    if (last != null) text.append("Geschafft hast du: ").append(last.title()).append(" (").append(last.section().name()).append(").\n");
    board.notice(text.toString().strip(), Theme.TEXT, then(() -> app.remember("weiter")));
    board.gap(6);
  }

  static String when(LocalDateTime time) {
    long days = Duration.between(time.toLocalDate().atStartOfDay(), LocalDate.now().atStartOfDay()).toDays();
    String clock = time.format(DateTimeFormatter.ofPattern("HH:mm")) + " Uhr";
    if (days == 0) return "heute, " + clock;
    if (days == 1) return "gestern, " + clock;
    return days < 14 ? "vor " + days + " Tagen" : "am " + time.format(DateTimeFormatter.ofPattern("d.M.yyyy"));
  }

  /** Andere Fassung der Karte wählen, oder ein Hinweis, wenn es keine gibt. */
  private void mapLine() {
    var progress = app.progress();
    if (!app.isMapOn() || app.route().isInTown() || progress.zone.isEmpty()) return;
    int count = app.maps().of(progress.zone).size();
    if (count == 0 && progress.markersOf(progress.zone).isEmpty() && !app.mapWindow().isEditing()) {
      board.gap(6);
      board.text("Noch keine Kartenskizze für dieses Gebiet. Eigene anlegen", 12.5, false, Theme.SOFT, then(() -> app.mapWindow().setEditing(true)));
    }
    if (count < 2) return;
    int now = Math.min(progress.mapChoice(progress.zone), count - 1);
    board.gap(6);
    board.text("Karte passt nicht? Fassung " + (now + 1) + " von " + count + ". Nächste zeigen", 12.5, false, Theme.SOFT,
        then(() -> app.remember("karte " + progress.zone + " " + (now + 1) % count)));
  }

  // ---------- Optional ----------

  private void optionalTab(List<Guide.Step> optional, List<Guide.Step> missed) {
    if (optional.isEmpty()) board.text("Hier gibt es nichts Optionales mehr.", 13.5, false, Theme.SOFT);
    else if (openRow == null || !showDone && !showMissed && isGone(optional.stream())) openRow = optional.getFirst().key();
    for (var kind : List.of(Guide.Kind.LOHNT, Guide.Kind.KANN, Guide.Kind.LIGA)) {
      var steps = optional.stream().filter(s -> s.kind() == kind).toList();
      if (steps.isEmpty()) continue;
      board.heading(switch (kind) {
        case LOHNT -> "Lohnt sich";
        case KANN -> "Kann weg";
        default -> "Liga, kann weg";
      });
      stepRows(steps, false);
    }
    if (!missed.isEmpty()) {
      board.gap(4);
      board.row("Boni aus anderen Gebieten prüfen", "" + missed.size(), showMissed, Theme.SOFT, then(() -> showMissed = !showMissed));
      if (showMissed) {
        board.gap(5);
        board.text("Schon geholt? Dann abhaken. Das Spiel meldet mir nicht jeden Bonus.", 12.5, false, Theme.SOFT);
        board.gap(5);
        stepRows(missed, true);
      }
    }
    doneRows(app.route().doneHere(false));
    mapLine();
  }

  // ---------- Schritte ----------

  private void stepRows(List<Guide.Step> steps, boolean withZone) {
    for (var step : steps) {
      boolean open = step.key().equals(openRow);
      String zone = withZone && step.section().isPlace() ? step.section().name() : "";
      board.row(step.title(), RichText.clip(zone, Theme.text(12), Theme.px(120)), open, Theme.kind(step.kind()), then(() -> {
        openRow = open ? "" : step.key();
        reporting = "";
        details = false;
      }));
      if (open) stepBody(step);
      board.gap(5);
    }
  }

  private void stepBody(Guide.Step step) {
    var section = step.section();
    var route = app.route();
    var progress = app.progress();
    boolean page = section.id().equals(Guide.HELP) || section.id().equals(Guide.MANUAL);
    if (section.isPlace() && !section.id().equals(progress.zone)) board.part("Hin", route.travel(section));
    board.part("Gibt", step.get("lohn"));
    board.part("", step.get("tun"));
    board.part(page ? "" : "Weg", step.get("weg"));
    for (String line : step.get("punkt").split("\n")) if (!line.isEmpty()) {
      String[] parts = line.split("\\|", 2);
      board.point(parts[0].strip(), parts[1].strip());
    }
    if (!step.get("zaehler").isEmpty()) {
      int count = progress.count(step, step.get("zaehler"));
      if (count > 0) board.part("Gemeldet", count + ". Das Spiel meldet aber nicht jeden, zähl selbst mit.");
    }
    board.part("Boss", step.get("boss"));
    if (!step.get("check").isEmpty() && !progress.isDone(step)) bossCheck(step);
    if (!page) board.part("Fertig", route.finish(step));
    boolean stuckHere = route.stuck() != null && route.stuck().id().equals(section.id());
    if (page || details || stuckHere || !section.isPlace()) {
      board.part("Tipp", step.get("tipp"));
      board.part("Warum", step.get("warum"));
      board.part("Quest", step.get("quest"));
    }
    board.gap(8);
    if (page) return;
    boolean more = section.isPlace() && List.of("tipp", "warum", "quest").stream().anyMatch(k -> !step.get(k).isEmpty());
    boolean done = progress.isDone(step);
    var buttons = new ArrayList<Board.Button>();
    buttons.add(new Board.Button(done ? "Doch offen" : "Erledigt", done ? Board.Look.SECOND : Board.Look.MAIN, then(() -> {
      app.remember((done ? "offen " : "haken ") + step.key());
      openRow = null;
      details = false;
    })));
    if (more) buttons.add(new Board.Button(details ? "Weniger" : "Mehr dazu", Board.Look.SECOND, then(() -> details = !details)));
    if (progress.isReported(step)) buttons.add(new Board.Button("Gemeldet, danke", Board.Look.QUIET, then(() -> show(Tab.MORE, "meldungen"))));
    else buttons.add(new Board.Button("Stimmt nicht", Board.Look.QUIET, then(() -> reporting = reporting.equals(step.key()) ? "" : step.key())));
    board.buttons(12, buttons);
    if (reporting.equals(step.key())) {
      board.gap(7);
      board.part("", "Was passt nicht?");
      board.gap(6);
      board.buttons(12, REASONS.stream().map(reason -> new Board.Button(reason, Board.Look.SECOND, then(() -> {
        app.report(step, reason);
        reporting = "";
        if (reason.equals(REASONS.getFirst())) app.remember("haken " + step.key());
      }))).toList());
    }
    board.gap(6);
  }

  /** Vor einem Endboss: ist der Charakter so weit? */
  private void bossCheck(Guide.Step step) {
    var points = app.advice().bossCheck(step);
    var verdict = Advice.overall(points);
    board.gap(8);
    board.item(sign(verdict), "Boss-Check", switch (verdict) {
      case GOOD -> "du bist bereit";
      case CHECK -> "geht, aber sieh hin";
      case BAD -> "erst noch nachhelfen";
    }, "", checkOpen, color(verdict), then(() -> checkOpen = !checkOpen));
    if (!checkOpen) return;
    points(points);
    if (points.stream().anyMatch(p -> p.verdict() == null)) board.part("", app.mayReadItems() ? "Zeigen geht im Spiel: Maus auf das Teil, Strg+C, dann F" + app.key("gegenstand") + "." : "Einschalten kannst du das im Reiter „Ausrüstung“.");
    board.gap(3);
  }

  /** Schon abgehakte Schritte dieses Gebiets lassen sich wieder öffnen. */
  private void doneRows(List<Guide.Step> done) {
    if (done.isEmpty()) return;
    board.gap(6);
    board.text(showDone ? "Erledigtes ausblenden" : "Erledigt: " + done.size() + ". Anzeigen", 12.5, false, Theme.SOFT, then(() -> showDone = !showDone));
    if (!showDone) return;
    board.gap(5);
    stepRows(done, false);
  }

  // ---------- Build ----------

  private void buildTab() {
    var build = app.build();
    int level = Math.max(1, app.hero().level());
    if (openRow == null) openRow = build == null ? "import" : "baum";
    if (!app.buildProblem().isEmpty()) {
      board.notice(app.buildProblem(), Theme.WARN, null);
      board.gap(6);
    }
    if (build != null) {
      board.text(build.name(), 14.5, true, Theme.TEXT);
      board.gap(6);
      var planned = build.planned(level).stream().filter(id -> app.tree().isPoint(id)).collect(Collectors.toSet());
      long have = planned.stream().filter(app.progress().passives()::contains).count();
      section("baum", "Passivbaum", have + " von " + planned.size(), () -> treeBody(planned));
      var skills = build.skills().stream().filter(s -> s.isFor(level)).toList();
      if (!skills.isEmpty()) section("skills", "Skills für Level " + level, "" + skills.size(), () -> {
        for (var skill : skills) {
          board.part("", app.gem(skill.id()));
          board.part("Support", skill.supports().stream().filter(s -> s.isFor(level)).map(s -> app.gem(s.id())).collect(Collectors.joining(", ")));
        }
      });
      int next = build.nextChange(level);
      if (next > 0) section("wechsel", "Nächster Umbau der Skills", "ab Level " + next, () -> changes(build.changes(level, next)));
      var gear = build.gear().stream().filter(g -> g.isFor(level) && !g.text().isEmpty()).toList();
      if (!gear.isEmpty()) section("gear", "Ausrüstung aus dem Build", "" + gear.size(), () -> {
        for (var slot : gear) board.part(slotName(slot.id()), slot.text());
      });
    }
    section("tipps", "Worauf du bei Ausrüstung achtest", "Level " + level, () -> gearBody(level));
    section("import", build == null ? "Build importieren" : "Anderen Build importieren", "", this::importBody);
    if (app.buildCount() > 1) {
      board.gap(3);
      board.buttons(0, List.of(new Board.Button("Nächster Build (" + app.buildCount() + " gespeichert)", Board.Look.QUIET, then(() -> {
        try {
          app.nextBuild();
        } catch (IOException e) {
          throw new java.io.UncheckedIOException(e);
        }
      }))));
    }
  }

  private void section(String key, String title, String right, Runnable body) {
    boolean open = key.equals(openRow);
    board.row(title, right, open, Theme.GOOD, then(() -> openRow = open ? "" : key));
    if (open) {
      body.run();
      board.gap(5);
    }
    board.gap(5);
  }

  /** Was ein Teil auf diesem Level können sollte. */
  private void gearBody(int level) {
    var tiers = app.tiers();
    var act = tiers.act(app.route().act());
    if (!app.weapon().isEmpty()) {
      board.gap(5);
      board.stepper("Deine Waffe", app.weapon(), () -> app.changeWeapon(-1), () -> app.changeWeapon(1));
      board.part("Waffe", tiers.weapon(app.weapon(), level));
    }
    board.part("", "Bei Angriffen zählt der Schaden auf der Waffe am meisten, bei Zaubern „+ Level aller Skills“ und Zauberschaden.");
    board.part("Flaschen", tiers.flask(level));
    board.part("Stiefel", tiers.boots(level));
    board.part("Resistenz", act.resistance());
    board.part("Rest", "Leben auf jedem Teil, dazu Feuer, Kälte und Blitz.");
    board.part("Kaufen", "Waffen und Rüstung bei " + act.smith() + ", Flaschen und Schmuck bei " + act.mage() + ".");
  }

  private void treeBody(Set<String> planned) {
    var owned = app.progress().passives();
    var tree = app.tree();
    var paths = tree.paths(owned, planned, Integer.MAX_VALUE);
    int free = app.progress().freePoints();
    if (paths.isEmpty()) {
      board.part("", planned.isEmpty() ? "In diesem Build steht kein Passivbaum."
          : "Alle geplanten Punkte sind verteilt oder hängen nicht an deinem Baum. Prüf im Spiel, ob der Build zu deiner Klasse passt.");
      return;
    }
    var path = paths.stream().filter(p -> p.getLast().id().equals(app.goal())).findFirst().orElse(paths.getFirst());
    var goal = path.getLast();
    var view = new TreeView(tree, owned, planned, path, app::setGoal);
    board.gap(6);
    board.picture(TreeView.HEIGHT, view);
    board.part("Ziel", goal.name() + (path.size() == 1 ? ", direkt daneben" : ", " + path.size() + " Punkte entfernt"));
    board.part("Bringt", goal.stats());
    board.part("Hin", view.directions());
    if (free > 0) board.part("Frei", (free == 1 ? "1 Punkt" : free + " Punkte") + (free >= path.size() ? ", das reicht bis zum Ziel." : ", damit kommst du bis zur " + free + "."));
    pathParts(path);
    if (path.stream().anyMatch(n -> n.name().equals("Attribute")))
      board.part("", "Bei „Attribute“ wählst du Strength (Stärke), Dexterity (Geschick) oder Intelligence (Intelligenz). Nimm, was deinen Skills oder Waffen fehlt.");
    var extra = owned.stream().filter(id -> !planned.contains(id) && tree.node(id) != null).map(id -> tree.node(id).name()).toList();
    if (!extra.isEmpty()) board.part("Anders", "Nicht im Build: " + String.join(", ", extra) + ". Der Hooded One in der Stadt nimmt solche Punkte gegen Gold zurück.");
    var others = paths.stream().filter(p -> p != path).limit(4).toList();
    if (others.isEmpty()) return;
    board.gap(8);
    board.text("Lieber ein anderes Ziel? Anklicken, auch oben im Bild.", 12.5, false, Theme.SOFT);
    for (var other : others) {
      board.gap(4);
      board.row(other.getLast().name(), other.size() + (other.size() == 1 ? " Punkt" : " Punkte"), false, Theme.GOLD, () -> app.setGoal(other.getLast().id()));
    }
  }

  /** Die Punkte des Wegs vor dem Ziel. Gleiche hintereinander stehen in einer Zeile. */
  private void pathParts(List<Tree.Node> path) {
    int last = path.size() - 1;
    for (int from = 0, to; from < last; from = to) {
      var node = path.get(from);
      to = from + 1;
      while (to < last && path.get(to).name().equals(node.name()) && path.get(to).stats().equals(node.stats())) to++;
      board.part(to == from + 1 ? "" + to : (from + 1) + " bis " + to, node.name() + ": " + node.stats());
    }
  }

  private void importBody() {
    board.part("1", "Such dir einen Build mit „Build Planner Export“, zum Beispiel auf mobalytics.gg, und lade die Datei mit der Endung .build herunter.");
    board.part("2", "Wähl sie hier aus. Dann siehst du dein nächstes Ziel im Baum, die Skills und die Ausrüstung.");
    board.gap(6);
    board.buttons(12, List.of(new Board.Button("Datei auswählen", Board.Look.MAIN, app::chooseBuild)));
    board.part("3", "Damit auch das Spiel den Weg zeigt, legst du dieselbe Datei in seinen Ordner. Drück dann im Spiel P, klick oben links auf das blaue Symbol und wähl den Build.");
    board.gap(6);
    board.buttons(12, List.of(new Board.Button("Ordner des Spiels öffnen", Board.Look.SECOND, app::openGameBuilds)));
  }

  private static String slotName(String id) {
    return switch (id.replaceAll("\\d+$", "")) {
      case "Weapon" -> "Waffe";
      case "Offhand" -> "Zweithand";
      case "BodyArmour" -> "Brust";
      case "Helm" -> "Helm";
      case "Gloves" -> "Hände";
      case "Boots" -> "Stiefel";
      case "Belt" -> "Gürtel";
      case "Ring" -> "Ring";
      case "Amulet" -> "Amulett";
      default -> id;
    };
  }

  // ---------- Ausrüstung ----------

  /** Kommt von der Taste im Spiel. Leer heißt, in der Zwischenablage lag kein Gegenstand. */
  void showItem(String text) {
    collapsed = false;
    show(Tab.GEAR, "");
    copied = text;
    app.refresh();
  }

  private void gearTab() {
    if (!app.mayReadItems()) {
      gearQuestion();
      return;
    }
    int number = app.key("gegenstand");
    if (copied != null) {
      copiedBody();
      return;
    }
    board.text(number == 0 ? "Wähl in den Einstellungen eine Taste, um Gegenstände zu prüfen."
        : "Im Spiel: Maus auf einen Gegenstand, Strg+C, dann F" + number + ". Dann sage ich dir, was er taugt.", 13, false, Theme.TEXT);
    int level = Math.max(1, app.hero().level());
    var weapon = app.worn(GearCheck.Place.WEAPON);
    var weaponBase = weapon == null ? null : app.gearCheck().bases().of(weapon);
    int life = 0;
    int mana = 0;
    int[] resistances = new int[GearCheck.ELEMENTS.length];
    var missing = new ArrayList<Board.Value>();
    var worn = new ArrayList<GearCheck.Place>();
    for (var place : GearCheck.Place.values()) {
      if (place == GearCheck.Place.OFFHAND && weaponBase != null && GearCheck.isTwoHanded(weaponBase)) continue;
      var item = app.worn(place);
      if (item == null || app.gearCheck().bases().of(item) == null) {
        missing.add(new Board.Value(place.icon, place.title, "Fehlt", Theme.SOFT));
        continue;
      }
      worn.add(place);
      life += item.life();
      mana += item.mana();
      for (int i = 0; i < resistances.length; i++) resistances[i] += item.resistance(GearCheck.ELEMENTS[i][0]);
    }
    var list = app.advice().shopping();
    if (!list.isEmpty()) {
      board.heading("Einkaufszettel");
      purchases(list);
    }
    if (!worn.isEmpty()) board.heading("Was du trägst");
    for (var place : worn) wornRow(place, level);
    if (!missing.isEmpty()) {
      board.heading(worn.isEmpty() ? "Zeig mir der Reihe nach, was du trägst" : "Noch nicht gezeigt");
      board.values(missing);
    }
    if (worn.isEmpty()) return;
    board.heading("Zusammen von der Ausrüstung");
    var values = new ArrayList<Board.Value>();
    values.add(new Board.Value("leben", "+" + life, "Leben", Theme.TEXT));
    values.add(new Board.Value("mana", "+" + mana, "Mana", Theme.TEXT));
    for (int i = 0; i < resistances.length; i++) if (i < 3 || resistances[i] != 0) values.add(new Board.Value(GearCheck.ELEMENTS[i][2], resistances[i] + " %", GearCheck.ELEMENTS[i][1], Theme.TEXT));
    board.values(values);
    board.gap(3);
    board.text("Dazu kommen Passivbaum und Boni. Nach jedem Akt zieht das Spiel 10 % Resistenz ab. Den Endwert zeigt es mit Taste C.", 12.5, false, Theme.SOFT);
  }

  private void gearQuestion() {
    board.text("Ich kann dir sagen, was ein Gegenstand macht und ob deine Ausrüstung noch zu deinem Level passt.", 13.5, false, Theme.TEXT);
    board.part("Ablauf", "Du kopierst einen Gegenstand im Spiel mit Strg+C und drückst dann meine Taste. Erst dann sehe ich einmal in die Zwischenablage.");
    board.part("Liest", "nur bei diesem Tastendruck. Liegt dort etwas anderes als ein Gegenstand, vergesse ich es sofort.");
    board.part("Merkt", "sich nur Teile, bei denen du auf „Trage ich“ klickst, und nur auf deinem PC.");
    board.gap(8);
    board.buttons(0, List.of(new Board.Button("Einschalten", Board.Look.MAIN, () -> app.allowItems(true))));
  }

  private void wornRow(GearCheck.Place place, int level) {
    var item = app.worn(place);
    var base = app.gearCheck().bases().of(item);
    var result = app.gearCheck().check(item, base, level);
    boolean open = place.name().equals(openRow);
    board.item(place.icon, base.name(), result.summary(), sign(result.verdict()), open, color(result.verdict()), then(() -> openRow = open ? "" : place.name()));
    if (open) {
      board.part("Platz", place.title);
      findings(result);
      board.gap(7);
      board.buttons(12, List.of(new Board.Button("Trage ich nicht mehr", Board.Look.QUIET, () -> app.wear(place, null))));
      board.gap(4);
    }
    board.gap(4);
  }

  private void findings(GearCheck.Result result) {
    for (var finding : result.findings()) board.fact(finding.icon(), finding.text(), finding.verdict() == GearCheck.Verdict.BAD ? Theme.WARN : Theme.TEXT);
  }

  private void copiedBody() {
    if (copied.isEmpty()) {
      board.notice("In der Zwischenablage liegt kein Gegenstand. Halte im Spiel die Maus auf einen, drück Strg+C und dann F" + app.key("gegenstand") + ".", Theme.WARN, then(() -> copied = null));
      return;
    }
    if (Item.isForeign(copied)) {
      board.notice("Gegenstände verstehe ich nur, wenn das Spiel auf Englisch läuft.", Theme.WARN, then(() -> copied = null));
      return;
    }
    var item = new Item(copied);
    var base = app.gearCheck().bases().of(item);
    if (base == null) thingBody(item);
    else pieceBody(item, base);
  }

  /** Ein Ausrüstungsteil: Urteil, Vergleich mit dem getragenen und die Frage, ob es jetzt getragen wird. */
  private void pieceBody(Item item, Bases.Base base) {
    int level = Math.max(1, app.hero().level());
    var result = app.gearCheck().check(item, base, level);
    var places = GearCheck.places(base);
    board.item(base.place(), item.name(), result.summary(), sign(result.verdict()), true, color(result.verdict()), null);
    findings(result);
    for (var place : places) {
      var now = app.worn(place);
      if (now == null) continue;
      if (now.text().equals(item.text())) {
        board.part("", "Das trägst du gerade" + (places.size() > 1 ? " (" + place.title + ")." : "."));
        continue;
      }
      var changes = GearCheck.compare(now, item);
      long better = changes.stream().filter(GearCheck.Change::better).count();
      board.gap(3);
      board.part("", (places.size() > 1 ? place.title + ": " : "") + (changes.isEmpty() ? "Bei den Werten, die ich kenne, genauso gut wie dein jetziges Teil."
          : better == changes.size() ? "Besser als dein jetziges Teil:" : better == 0 ? "Schlechter als dein jetziges Teil:" : "Mal besser, mal schlechter als dein jetziges Teil:"));
      for (var change : changes) board.fact(change.icon(), change.text(), change.better() ? Theme.GOOD : Theme.WARN);
    }
    board.gap(8);
    var buttons = new ArrayList<Board.Button>();
    for (var place : places)
      buttons.add(new Board.Button(places.size() == 1 ? "Trage ich" : "Trage ich, " + place.title.toLowerCase().replace("ring ", ""), Board.Look.MAIN, () -> {
        copied = null;
        app.wear(place, item);
      }));
    buttons.add(new Board.Button("Schließen", Board.Look.QUIET, then(() -> copied = null)));
    board.buttons(12, buttons);
    board.gap(4);
  }

  /** Währung, Gems und alles andere. */
  private void thingBody(Item item) {
    var thing = app.gearCheck().bases().thing(item);
    board.item(thing == null ? item.rarity().equals("Gem") ? "skill-gem" : "questgegenstand" : thing.icon(), item.name(), "", "", true, Theme.GOLD, null);
    if (thing == null) {
      board.part("", item.rarity().equals("Gem") ? "Ein fertiger Skill oder Support. Zieh ihn im Skillfenster in einen Platz."
          : "Dazu habe ich noch keine Erklärung.");
      String own = item.description();
      if (!own.isEmpty()) board.part("Im Spiel", own);
    } else {
      board.part("Macht", thing.does());
      board.part("Jetzt", thing.now());
      board.part("Nicht", thing.never());
      if (thing.name().equals("Uncut Skill Gem")) skillAdvice(item.gemLevel());
    }
    board.gap(8);
    board.buttons(12, List.of(new Board.Button("Schließen", Board.Look.QUIET, then(() -> copied = null))));
    board.gap(4);
  }

  /** Welche Skills der Build gerade vorsieht. Auf die gehört ein gutes Gem zuerst. */
  private void skillAdvice(int gemLevel) {
    var build = app.build();
    if (gemLevel > 0) board.part("Level", "Dieses hier geht bis Level " + gemLevel + ". Es lohnt sich für Skills, die darunter liegen.");
    if (build == null) return;
    int level = Math.max(1, app.hero().level());
    String planned = build.skills().stream().filter(s -> s.isFor(level)).map(s -> app.gem(s.id())).distinct().collect(Collectors.joining(", "));
    if (!planned.isEmpty()) board.part("Dein Build", planned + ". In dieser Reihenfolge zuerst.");
  }

  /** Das Zeichen zum Urteil, leer solange es keins gibt. */
  private static String sign(GearCheck.Verdict verdict) {
    if (verdict == null) return "";
    return switch (verdict) {
      case GOOD -> "gut";
      case CHECK -> "pruefen";
      case BAD -> "schlecht";
    };
  }

  private static Color color(GearCheck.Verdict verdict) {
    return switch (verdict) {
      case GOOD -> Theme.GOOD;
      case CHECK -> Theme.GOLD;
      case BAD -> Theme.WARN;
    };
  }

  // ---------- Mehr ----------

  private void moreTab(int bonusesDone) {
    var bonuses = app.route().bonuses();
    if (page.isEmpty()) {
      link("gebiete", "Alle Gebiete", "Akt 1 bis 6");
      link("boni", "Dauerhafte Boni", bonusesDone + " von " + bonuses.size());
      link("handbuch", "Handbuch", "Händler, Währung, Skills");
      link("endgame", "Nach der Kampagne", "erste Schritte");
      link("hilfe", "Hilfe", "wenn es hakt");
      link("meldungen", "Gemeldete Fehler", "" + app.reports().size());
      link("ueber", "Über das Programm", "Regeln, Daten");
      return;
    }
    String[] parts = page.split(" ");
    board.text("‹ Zurück", 12.5, true, Theme.GOLD, () -> show(Tab.MORE, switch (parts[0]) {
      case "akt" -> "gebiete";
      case "gebiet" -> "akt " + app.guide().sections().get(Integer.parseInt(parts[1])).act();
      default -> "";
    }));
    board.gap(2);
    switch (parts[0]) {
      case "gebiete" -> actsPage();
      case "akt" -> actPage(Integer.parseInt(parts[1]));
      case "gebiet" -> zonePage(app.guide().sections().get(Integer.parseInt(parts[1])));
      case "boni" -> bonusPage(bonuses, bonusesDone);
      case "handbuch" -> steps("Handbuch", Guide.MANUAL);
      case "endgame" -> steps("Nach der Kampagne", Guide.ENDGAME);
      case "hilfe" -> {
        steps("Hilfe", Guide.HELP);
        board.heading("Zeichen auf der Karte");
        for (var sign : MapWindow.SIGNS) board.legend(sign.type(), sign.meaning());
      }
      case "meldungen" -> reportsPage();
      default -> aboutPage();
    }
  }

  private void link(String target, String title, String right) {
    board.row(title, right, false, Theme.GOLD, () -> show(Tab.MORE, target));
    board.gap(5);
  }

  private void steps(String title, String id) {
    board.heading(title);
    stepRows(app.guide().pages(id), false);
  }

  private void actsPage() {
    board.heading("Alle Gebiete");
    for (int act = 1; act <= 6; act++) {
      int number = act;
      var story = app.guide().sections().stream().filter(s -> s.act() == number).flatMap(s -> s.steps().stream()).filter(Guide.Step::isStory).toList();
      long done = story.stream().filter(app.progress()::isDone).count();
      link("akt " + act, "Akt " + act, done + " von " + story.size() + " erledigt");
    }
  }

  /** Ein Gebiet steht hier nur einmal, auch wenn die Story mehrmals hindurchführt. */
  private void actPage(int act) {
    board.heading("Akt " + act);
    var seen = new HashSet<String>();
    for (var section : app.guide().sections()) {
      if (section.act() != act || !seen.add(section.id())) continue;
      var steps = app.guide().pages(section.id());
      long open = steps.stream().filter(s -> !app.progress().isDone(s)).count();
      String right = (section.level() > 0 ? "Level " + section.level() + "  ·  " : "") + (open == 0 ? "fertig" : open + " offen");
      board.row(section.name(), right, false, steps.stream().anyMatch(Guide.Step::isStory) ? Theme.GOLD : Theme.GOOD, () -> show(Tab.MORE, "gebiet " + section.index()));
      board.gap(5);
    }
  }

  private void zonePage(Guide.Section section) {
    board.heading(section.name());
    if (section.level() > 0) {
      board.text("Gebietslevel " + section.level(), 12.5, false, Theme.SOFT);
      board.gap(5);
    }
    stepRows(app.guide().pages(section.id()), false);
  }

  private void bonusPage(List<Guide.Step> bonuses, int done) {
    board.heading("Dauerhafte Boni");
    board.text(done + " von " + bonuses.size() + " geholt", 13, false, Theme.TEXT);
    board.bar(done, bonuses.size());
    board.text("Das Spiel meldet mir nicht jeden. Schon geholt? Dann aufklappen und abhaken.", 12.5, false, Theme.SOFT);
    int act = 0;
    for (var step : bonuses) {
      if (step.section().act() != act) {
        act = step.section().act();
        board.heading("Akt " + act);
      }
      boolean open = step.key().equals(openRow);
      boolean got = app.progress().isDone(step);
      board.row(step.get("lohn").isEmpty() ? step.title() : step.get("lohn"), got ? "geholt" : RichText.clip(step.section().name(), Theme.text(12), Theme.px(120)), open,
          got ? Theme.SOFT : Theme.GOOD, then(() -> openRow = open ? "" : step.key()));
      if (open) {
        board.gap(3);
        board.part("", step.title());
        stepBody(step);
      }
      board.gap(5);
    }
  }

  private void reportsPage() {
    board.heading("Gemeldete Fehler");
    var reports = app.reports();
    if (reports.isEmpty()) {
      board.text("Noch nichts gemeldet. Bei jedem Schritt gibt es dafür „Stimmt nicht“.", 13, false, Theme.TEXT);
      return;
    }
    board.text("Die Liste liegt nur auf deinem PC. Damit ein Fehler für alle berichtigt wird, trag ihn auf GitHub ein.", 12.5, false, Theme.SOFT);
    board.gap(4);
    for (String report : reports.reversed()) {
      String[] parts = report.split(" \\| ");
      if (parts.length > 2) board.part("", parts[1] + ": " + parts[2].replace("/", ", "));
    }
    board.gap(8);
    board.buttons(0, List.of(new Board.Button("Auf GitHub eintragen", Board.Look.MAIN, () -> app.openPage(App.REPORTS)),
        new Board.Button("Ordner öffnen", Board.Look.SECOND, app::openOwnFolder)));
  }

  private void aboutPage() {
    board.heading(App.NAME + " " + App.VERSION);
    board.text(AFFILIATION, 13, true, Theme.TEXT);
    board.part("Liest", "die Logdatei des Spiels (Client.txt), Build-Dateien, die du auswählst, und auf Wunsch einen kopierten Gegenstand aus der Zwischenablage, einmal pro Tastendruck. Sonst nichts. Chat wird sofort verworfen.");
    board.part("Merkt", "sich Gebiete, Level, Quests, deine Haken und Teile, die du trägst, in einem eigenen Ordner.");
    board.part("Niemals", "etwas ins Spiel oder in seine Ordner schreiben, Speicher lesen, Bildschirm auslesen, Tasten oder Klicks senden, Daten über dich oder dein Spiel verschicken.");
    board.part("Internet", "nur für die Frage nach einer neuen Version bei GitHub, und nur wenn du sie in den Einstellungen erlaubst.");
    board.part("Stand", "Path of Exile 2 1.0, " + App.DATE + ".");
    board.part("Quellen", "Wege nach poe2-leveling von domistae (MIT) und Guides zu 1.0, in eigenen Worten. Kartenskizzen aus Qutm (Apache 2.0, geändert). "
        + "Spieldaten aus Path of Building (MIT). Fakten zum Handbuch aus dem PoE2-Wiki. Alle Zeichen und Bilder sind selbst gestaltet, nichts stammt aus dem Spiel.");
    board.gap(8);
    board.buttons(0, List.of(new Board.Button("Meine Daten", Board.Look.SECOND, app::openOwnFolder),
        new Board.Button("Website", Board.Look.SECOND, () -> app.openPage(App.WEBSITE)),
        new Board.Button("Lizenzen", Board.Look.QUIET, app::openLicenses)));
  }

  // ---------- Einstellungen ----------

  private void settings() {
    board.startScrolling();
    board.heading("Sichtbarkeit der Anleitung");
    percent("Hintergrund", "anleitung.sichtbar", 88, 0, 100);
    board.slider("Schriftgröße", app.setting("schrift", 100) + " %", app.setting("schrift", 100), 80, 150, v -> {
      int step = Math.round(v / 5f) * 5;
      if (step == app.setting("schrift", 100)) return;
      app.setScale(step);
      app.refresh();
    });
    board.stepper("Schriftdicke", Theme.weightName(app.setting("schriftdicke", 0)), () -> app.changeWeight(-1), () -> app.changeWeight(1));
    board.toggle("Namen farbig markieren", app.isColored(), () -> app.toggle("farben"));
    board.heading("Sichtbarkeit der Karte");
    board.toggle("Karte anzeigen", app.isMapOn(), app::toggleMap);
    percent("Hintergrund", "karte.sichtbar", 45, 0, 100);
    percent("Linien, Zeichen", "karte.zeichen", 100, 20, 100);
    board.slider("Größe", app.setting("karte.groesse", 260) + "", app.setting("karte.groesse", 260), MapWindow.SMALLEST, 480, v -> {
      app.set("karte.groesse", Math.round(v / 10f) * 10);
      app.refresh();
    });
    board.gap(3);
    board.text("Klicks gehen durch die Karte hindurch ins Spiel. Zum Verschieben und Eintragen:", 12.5, false, Theme.SOFT);
    board.gap(5);
    boolean editing = app.mapWindow().isEditing();
    board.buttons(0, List.of(new Board.Button(editing ? "Fertig" : "Karte bearbeiten", editing ? Board.Look.MAIN : Board.Look.SECOND, then(() -> app.mapWindow().setEditing(!editing)))));
    board.heading("Tasten im Spiel");
    key("Karte ein oder aus", "karte");
    key("Anleitung ein oder aus", "anleitung");
    if (app.mayReadItems()) key("Gegenstand prüfen", "gegenstand");
    board.gap(3);
    board.text(app.areKeysRefused() ? "Windows gibt eine der Tasten nicht frei. Nimm eine andere."
        : "Gelten nur, solange das Spiel vorn ist. Belegt das Spiel die Taste schon, nimm eine andere.", 12.5, false, app.areKeysRefused() ? Theme.WARN : Theme.SOFT);
    board.heading("Programm");
    board.toggle("Gegenstände auf Tastendruck prüfen", app.mayReadItems(), () -> app.allowItems(!app.mayReadItems()));
    board.gap(3);
    board.toggle("Beim Start nach Updates sehen", app.mayLookForUpdates(), () -> app.allowUpdates(!app.mayLookForUpdates()));
    board.gap(3);
    board.toggle("Nur zeigen, wenn das Spiel vorn ist", app.isOnlyInGame(), () -> app.toggle("nurimspiel"));
    board.gap(4);
    board.text("Log: " + (app.logFile() == null ? "nicht gefunden" : app.logFile()), 12, false, Theme.SOFT);
    board.gap(6);
    board.buttons(0, List.of(new Board.Button("Fenster zurücksetzen", Board.Look.SECOND, app::resetWindows),
        new Board.Button("Andere Logdatei", Board.Look.QUIET, app::chooseLog)));
  }

  private void percent(String name, String key, int standard, int min, int max) {
    int value = app.setting(key, standard);
    board.slider(name, value + " %", value, min, max, v -> {
      app.set(key, v);
      app.refresh();
    });
  }

  private void key(String name, String action) {
    int key = app.key(action);
    board.stepper(name, key == 0 ? "keine" : "F" + key, () -> app.changeKey(action, -1), () -> app.changeKey(action, 1));
    board.gap(3);
  }

  // ---------- Erster Start ----------

  private void reading() {
    board.mark();
    board.header(App.NAME, Theme.title(22), Theme.TEXT, List.of(new Board.Control("zu", false, App::quit)));
    board.divider();
    board.gap(6);
    board.text("Ich lese das Log von Path of Exile 2. Es ist groß, deshalb dauert das einen Moment.", 13.5, false, Theme.TEXT);
  }

  private void welcome() {
    board.mark();
    board.header(App.NAME, Theme.title(22), Theme.TEXT, List.of(new Board.Control("zu", false, App::quit)));
    board.divider();
    board.gap(6);
    board.text("Bevor es losgeht", 14.5, true, Theme.TEXT);
    board.part("Liest", "die Logdatei von Path of Exile 2 (Client.txt). Darin steht, welches Gebiet du betrittst, dein Level, Quests und verteilte Punkte. Auch Chat steht darin, der wird sofort verworfen.");
    board.part("Merkt", "sich diese Meldungen und deine Haken in einem eigenen Ordner auf deinem PC. Beim Deinstallieren kannst du ihn mit löschen.");
    board.part("Sendet", "nichts über dich oder dein Spiel. Ob es nach neuen Versionen sehen darf, fragt es dich gleich. Ins Spiel oder in seine Ordner schreibt es nichts.");
    board.gap(8);
    board.text(AFFILIATION, 12, false, Theme.SOFT);
    if (app.logFile() == null) {
      board.gap(6);
      board.text("Die Logdatei habe ich nicht gefunden. Du kannst sie gleich selbst auswählen.", 12.5, false, Theme.WARN);
    }
    board.gap(10);
    board.buttons(0, List.of(new Board.Button("Einverstanden", Board.Look.MAIN, app::agree), new Board.Button("Beenden", Board.Look.QUIET, App::quit)));
  }
}
