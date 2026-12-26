package vadem;

import java.awt.Point;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Das Hauptfenster: Kopfzeile, drei Reiter und was gerade aufgeklappt ist. Den Inhalt bauen die Reiter selbst. */
final class GuideWindow {
  private static final int WIDTH = 368;
  private static final double SCREEN_SHARE = 0.82;
  private static final Point START = new Point(8, 8);
  static final String AFFILIATION = "This product isn't affiliated with or endorsed by Grinding Gear Games in any way.";
  /** Die Seite zum kopierten Gegenstand. Sie gehört zum Reiter „Charakter“. */
  private static final String ITEM = "gegenstand";
  static final String IMPORT = "einlesen";

  enum Tab { NOW, HERO, LOOKUP }

  private final App app;
  private final Board board;
  private final Overlay window;
  private final StepView steps;
  private final NowTab nowTab;
  private final HeroTab heroTab;
  private final LookupTab lookupTab;
  private final ItemPage itemPage;
  private final ImportPage importPage;
  private final SettingsPage settingsPage;
  private Tab tab = Tab.NOW;
  private String page = "";
  /** Der Schlüssel der einen offenen Karte, leer wenn alle zu sind. */
  private String openRow = "";
  private String shown = "";
  private boolean settings;
  private boolean showHeroes;
  /** Was wartet, bis der Spieler gesagt hat, mit wem er spielt, sonst null. */
  private Runnable waiting;
  private boolean collapsed;

  GuideWindow(App app) {
    this.app = app;
    board = new Board(p -> window().moveTo(p), () -> app.savePlace("anleitung", window()));
    window = new Overlay(App.NAME, board);
    steps = new StepView(app, board, this);
    nowTab = new NowTab(app, board, this, steps);
    heroTab = new HeroTab(app, board, this, steps);
    lookupTab = new LookupTab(app, board, this, steps);
    itemPage = new ItemPage(app, board, this);
    importPage = new ImportPage(app, board, this);
    settingsPage = new SettingsPage(app, board, this);
    placeAtStart();
  }

  Overlay window() {
    return window;
  }

  Board board() {
    return board;
  }

  void placeAtStart() {
    window.place(app.settings().get("anleitung.x", -1), app.settings().get("anleitung.y", -1), START);
  }

  // ---------- Was gerade zu sehen ist ----------

  /** Neues Gebiet: wieder zeigen, was jetzt dran ist. */
  void enterZone() {
    tab = Tab.NOW;
    page = "";
    settings = false;
    reset();
  }

  private void reset() {
    openRow = "";
    showHeroes = false;
    waiting = null;
    steps.reset();
    nowTab.reset();
    heroTab.reset();
  }

  void show(Tab tab, String page) {
    settings = false;
    collapsed = false;
    this.tab = tab;
    this.page = page;
    app.messages().hint("");
    reset();
    app.refresh();
  }

  /** Ein Code aus Path of Building, leer wenn in der Zwischenablage keiner lag. */
  void showCharacter(String code) {
    importPage.set(code);
    show(Tab.HERO, IMPORT);
  }

  /** Kommt von der Taste im Spiel. Leer heißt, in der Zwischenablage lag kein Gegenstand. */
  void showItem(String text) {
    itemPage.set(text);
    show(Tab.HERO, ITEM);
  }

  boolean isOpen(String key) {
    return openRow.equals(key);
  }

  /** Klappt eine Karte auf und damit jede andere zu, oder sie selbst wieder zu. */
  void toggle(String key) {
    openRow = isOpen(key) ? "" : key;
    app.refresh();
  }

  void close() {
    openRow = "";
  }

  /** Führt etwas aus und zeichnet danach neu. */
  Runnable then(Runnable change) {
    return () -> {
      change.run();
      app.refresh();
    };
  }

  /** Der aufgeklappte Schritt, wenn er hier zu tun ist, sonst der nächste. Danach richten sich die Karte und das verkleinerte Fenster. */
  Guide.Step focus() {
    var route = app.route();
    return Stream.concat(route.here(true).stream(), route.here(false).stream()).filter(s -> isOpen(s.key())).findFirst().orElse(route.next());
  }

  // ---------- Aufbau ----------

  void render() {
    double solid = app.settings().isAgreed() ? app.settings().get("anleitung.sichtbar", 88) / 100.0 : 1;
    board.begin(Theme.px(WIDTH), solid, app.settings().isColored() ? app.names()::find : t -> List.of());
    if (!app.settings().isAgreed()) welcome();
    else if (app.session().isReading()) reading();
    else if (collapsed) header();
    else {
      header();
      heroLine();
      board.gap(3);
      board.divider();
      board.gap(4);
      if (settings) {
        board.startScrolling();
        settingsPage.build();
      } else content();
    }
    String now = settings + "/" + tab + "/" + page + "/" + app.progress().zone;
    window.fit(board.end((int) (window.screenHeight() * SCREEN_SHARE), now.equals(shown)));
    shown = now;
  }

  private void header() {
    var step = focus();
    String zone = app.progress().zone;
    String title = zone.isEmpty() ? "Warte auf das Spiel" : app.route().placeName();
    if (collapsed && step != null) title = step.title();
    board.header(title, collapsed ? Theme.bold(13.5) : Theme.title(20), collapsed ? Theme.TEXT : Theme.GOLD, List.of(
        new Board.Control("karte", app.settings().isMapOn(), app::toggleMap),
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
    boolean guess = app.session().roster().isGuess();
    String line = hero.name().isEmpty() ? "Charakter noch unbekannt" : (guess ? "Vermutlich " : "") + hero.name();
    if (app.own().level() > 0) line += ", Level " + app.own().level() + (hero.level() > 0 ? "" : " beim Einlesen");
    if (!app.progress().zone.isEmpty() && !app.route().isInTown()) line += "  ·  Gebietslevel " + app.progress().zoneLevel + tier();
    int free = app.progress().pointsToSpend();
    boolean unclear = app.progress().arePointsUnclear();
    board.pair(line, then(() -> showHeroes = !showHeroes), unclear ? "Punkte unklar" : free > 0 ? free + (free == 1 ? " Punkt frei" : " Punkte frei") : "", unclear ? Theme.SOFT : Theme.GOLD, () -> show(Tab.HERO, "baum"));
    if (!showHeroes) return;
    if (guess) {
      board.gap(4);
      board.link("Ja, ich spiele " + hero.name(), 0, then(() -> plays(hero)));
    }
    var others = app.session().roster().named().stream().filter(h -> h != hero).toList();
    board.gap(4);
    board.text(others.isEmpty() ? "Andere Charaktere erscheinen hier, sobald sie ein Level aufsteigen."
        : "Falscher Charakter? Klick auf den richtigen.", 12.5, false, Theme.SOFT);
    for (var other : others) {
      board.gap(4);
      board.card(new Board.Card("", other.name() + ", Level " + other.level(), app.guide().nameOf(other.progress().zone), "", "", Theme.SOFT), false, then(() -> plays(other)));
    }
  }

  private void plays(Hero hero) {
    app.remember("charakter " + hero.name());
    showHeroes = false;
  }

  /** Führt etwas aus, das für den gezeigten Charakter gespeichert wird. Ist er nur vermutet, fragt Vadem vorher. */
  void forHero(Runnable change) {
    if (!app.session().roster().isGuess()) change.run();
    else {
      waiting = change;
      app.refresh();
    }
  }

  /** Wartet gerade etwas auf die Antwort, wer spielt? */
  boolean isAsking() {
    return waiting != null;
  }

  void askWhoPlays() {
    if (isAsking()) whoPlays(waiting);
  }

  void whoPlays(Runnable then) {
    var hero = app.hero();
    var buttons = new ArrayList<Board.Button>();
    for (var one : app.session().roster().named()) buttons.add(new Board.Button(one == hero ? "Ja" : "Nein, " + one.name(), one == hero ? Board.Look.MAIN : Board.Look.SECOND, () -> {
      waiting = null;
      plays(one);
      then.run();
      app.refresh();
    }));
    board.gap(6);
    board.notice("Spielst du gerade " + hero.name() + "? Das Spiel nennt beim Einloggen keinen Namen, deshalb vermutet Vadem es nur.", Theme.TEXT, buttons);
  }

  /** Ein Name, den Vadem nicht kennt, ist aufgestiegen. Das kann der eigene Charakter sein oder ein Mitspieler. */
  private void unknownHero(Roster.Unknown unknown) {
    board.notice("Spielst du jetzt " + unknown.name() + "? " + unknown.name() + " ist gerade auf Level " + unknown.level() + " aufgestiegen. Vadem kennt den Namen noch nicht und rechnet mit " + app.hero().name() + ".", Theme.TEXT,
        List.of(new Board.Button("Ja", Board.Look.MAIN, then(app.session()::confirmUnknown)), new Board.Button("Nein, ein Mitspieler", Board.Look.SECOND, then(app.session()::denyUnknown))));
    board.gap(4);
  }

  /** Im Endgame die Stufe des Waystones, mit dem die Karte geöffnet wurde. */
  private String tier() {
    int tier = app.guide().atlas().tier(app.progress().zone, app.progress().zoneLevel);
    return tier == 0 ? "" : ", Stufe " + tier;
  }

  private void content() {
    long tips = app.advice().tips().stream().filter(t -> t.topic() != Advice.Topic.SHOW).count();
    board.tabs(List.of(tab("Jetzt", Tab.NOW), tab("Charakter" + (tips > 0 ? " " + tips : ""), Tab.HERO), tab("Nachschlagen", Tab.LOOKUP)));
    board.gap(6);
    board.startScrolling();
    if (!app.messages().problem().isEmpty()) {
      board.notice(app.messages().problem(), Theme.WARN, List.of());
      board.gap(4);
    }
    if (!app.messages().hint().isEmpty()) {
      board.notice(app.messages().hint(), Theme.WARN, List.of());
      board.gap(4);
    }
    var unknown = app.session().roster().unknown();
    if (unknown != null) unknownHero(unknown);
    if (tab == Tab.HERO && !app.builds().problem().isEmpty()) {
      board.notice(app.builds().problem(), Theme.WARN, List.of());
      board.gap(4);
    }
    if (tab == Tab.HERO && app.build() != null && !app.builds().fits(app.build())) {
      board.notice("Der Build „" + app.build().name() + "“ ist für " + app.build().type() + ", " + app.hero().name() + " ist " + app.hero().type() + ".", Theme.WARN,
          page.equals("build") ? List.of() : List.of(new Board.Button("Build wechseln", Board.Look.SECOND, () -> show(Tab.HERO, "build"))));
      board.gap(4);
    }
    if (!page.isEmpty()) board.back(() -> show(tab, parent()));
    switch (tab) {
      case NOW -> nowTab.build();
      case HERO -> {
        if (page.equals(ITEM)) itemPage.build();
        else if (page.equals(IMPORT)) importPage.build();
        else heroTab.build(page);
      }
      case LOOKUP -> lookupTab.build(page);
    }
  }

  private Board.Choice tab(String name, Tab target) {
    return new Board.Choice(name, tab == target, () -> show(target, ""));
  }

  private String parent() {
    return tab == Tab.LOOKUP ? lookupTab.parent(page) : page.equals(ITEM) ? "teile" : "";
  }

  // ---------- Tipps ----------

  /** Tipps als Karten: was zu tun ist und wo. Aufgeklappt steht da, warum und woher genau. */
  void tips(List<Advice.Tip> tips) {
    for (var tip : tips) {
      // Bei Boni kann der Titel zweimal vorkommen. Der Fundort ändert sich beim Spielen und taugt nicht als Schlüssel.
      String key = "tipp " + tip.title() + (tip.step() == null ? "" : " " + tip.step().key());
      boolean open = isOpen(key);
      board.card(new Board.Card(tip.icon(), tip.title(), tip.where(), "", "", Theme.GOLD), open, () -> {
        steps.reset();
        toggle(key);
      });
      if (open) {
        tipBody(tip);
        board.endPanel();
      }
      board.gap(5);
    }
  }

  private void tipBody(Advice.Tip tip) {
    board.part("", tip.why());
    for (int i = 0; i < tip.ways().size(); i++) board.part(i == 0 ? "Woher" : " ", tip.ways().get(i));
    if (tip.step() != null) {
      steps.body(tip.step(), () -> { });
      return;
    }
    String target = switch (tip.topic()) {
      case TREE -> "baum";
      case SKILLS -> "skills";
      case GEAR, BOSS, SHOW -> "teile";
      default -> "";
    };
    if (target.isEmpty()) return;
    board.gap(9);
    board.buttons(12, List.of(new Board.Button(switch (target) {
      case "baum" -> "Welcher Punkt?";
      case "skills" -> "Was genau?";
      default -> tip.topic() == Advice.Topic.SHOW ? "So geht das" : "Meine Ausrüstung";
    }, Board.Look.SECOND, () -> show(Tab.HERO, target))));
  }

  // ---------- Erster Start ----------

  private void reading() {
    board.mark();
    board.header(App.NAME, Theme.title(22), Theme.TEXT, List.of(new Board.Control("zu", false, App::quit)));
    board.divider();
    board.gap(6);
    board.text("Vadem liest das Log von Path of Exile 2. Es ist groß, deshalb dauert das einen Moment.", 13.5, false, Theme.TEXT);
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
    if (app.session().logFile() == null) {
      board.gap(6);
      board.text("Vadem hat die Logdatei nicht gefunden. Du kannst sie gleich selbst auswählen.", 12.5, false, Theme.WARN);
    }
    board.gap(10);
    board.buttons(0, List.of(new Board.Button("Einverstanden", Board.Look.MAIN, app::agree), new Board.Button("Beenden", Board.Look.QUIET, App::quit)));
  }
}
