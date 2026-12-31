package vadem;

import java.awt.Color;
import java.awt.Font;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/** Das Hauptfenster: Kopfzeile, drei Reiter und was gerade aufgeklappt ist. Den Inhalt bauen die Reiter selbst. */
final class GuideWindow {
  private static final int WIDTH = 368;
  private static final double SCREEN_SHARE = 0.82;
  private static final Point START = new Point(8, 8);
  static final String AFFILIATION = "This product isn't affiliated with or endorsed by Grinding Gear Games in any way.";
  /** Die Seite zum kopierten Gegenstand. Sie gehört zum Reiter „Charakter“. */
  static final String ITEM = "gegenstand";
  static final String IMPORT = "einlesen";
  static final String BUILD = "build";
  static final String SEARCH = "suchtext";
  private static final Board.Control CLOSE = new Board.Control("zu", false, App::quit);
  enum Tab { NOW, HERO, LOOKUP }

  /** Was zu sehen ist, mit allem Aufgeklappten und der Lesestelle. Der Weg zurück besteht aus solchen Ansichten. */
  private record View(Tab tab, String page, String openRow, String details, Set<String> unfolded, int scroll) {
    View(Tab tab, String page) {
      this(tab, page, "", "", Set.of(), 0);
    }
  }

  private final App app;
  private final Board board;
  private final Overlay window;
  private final StepView steps;
  private final NowTab nowTab;
  private final HeroTab heroTab;
  private final BuildPage analysis;
  private final LookupTab lookupTab;
  private final ItemPage itemPage;
  private final ImportPage importPage;
  private final SettingsPage settingsPage;
  private Tab tab = Tab.NOW;
  private String page = "";
  /** Der Schlüssel der einen offenen Karte, leer wenn alle zu sind. */
  private String openRow = "";
  /** Welche der zugeklappten Listen gerade offen sind. */
  private final Set<String> unfolded = new HashSet<>();
  private final List<View> parents = new ArrayList<>();
  private Hero reader;
  /** So sah „Jetzt“ aus, als der Spieler es verließ. */
  private View now = new View(Tab.NOW, "");
  /** Seit „Jetzt“ zuletzt zu sehen war, ging es in ein anderes Gebiet. */
  private boolean news;
  private String shown = "";
  /** Die Lesestelle, an der die nächste Seite beginnt, oder -1, wenn sich daran nichts ändert. */
  private int start = -1;
  /** Die Lesestelle der Seite, über der gerade die Einstellungen liegen oder die verkleinert ist. */
  private int beneath;
  private boolean settings;
  private boolean showsResult;
  private boolean showHeroes;
  /** Was wartet, bis der Spieler gesagt hat, mit wem er spielt, sonst null. */
  private Runnable waiting;
  private GearCapture capture;
  private boolean wideHero;
  private boolean collapsed;
  private int parkedScroll = -1;

  void sizeLink() {
    board.link(wideHero ? "Schmale Ansicht" : "Großansicht", then(() -> wideHero = !wideHero));
  }

  private int width(Rectangle screen) {
    int wanted = WIDTH;
    if (app.panels().isParked()) wanted = 180;
    else if (!settings && !collapsed && tab == Tab.HERO) {
      if (BuildPage.isPage(page)) wanted = 780;
      else if (wideHero) wanted = 620;
    }
    return Math.min(Theme.px(wanted), screen.width - 16);
  }

  GuideWindow(App app) {
    this.app = app;
    board = new Board(p -> {
      if (!app.panels().isParked()) window().moveTo(p);
    }, () -> {
      if (!app.panels().isParked()) app.savePlace(place(), window());
    });
    window = new Overlay(App.NAME, board);
    steps = new StepView(app, board, this);
    nowTab = new NowTab(app, board, this, steps);
    heroTab = new HeroTab(app, board, this, steps);
    analysis = new BuildPage(app, this, board);
    lookupTab = new LookupTab(app, board, this, steps);
    itemPage = new ItemPage(app, board, this);
    importPage = new ImportPage(app, board, this);
    settingsPage = new SettingsPage(app, board, this);
  }

  Overlay window() {
    return window;
  }

  Board board() {
    return board;
  }

  /** Unter welchem Namen der Platz gemerkt ist, an dem das Fenster gerade steht. Es gibt zwei, und beide verschiebt man wie immer mit der Maus. */
  private String place() {
    return app.settings().get("platz", 1) == 2 ? "anleitung2" : "anleitung";
  }

  private void position(Point saved, Rectangle screen, boolean known) {
    if (board.moving()) return;
    var bounds = window.bounds();
    if (known) bounds.setLocation(saved);
    else {
      int x = place().equals("anleitung") ? START.x : screen.width - bounds.width - START.x;
      bounds.setLocation(screen.x + x, screen.y + START.y);
    }
    int x = app.panels().beside(bounds, screen, app.settings().itemSpace());
    window.place(new Point(x, bounds.y), screen);
  }

  /** Stellt das Fenster an den anderen gemerkten Platz, zum Beispiel weil das Inventar darunter liegt. */
  void swapPlace() {
    app.panels().restore();
    app.settings().set("platz", 3 - app.settings().get("platz", 1));
    app.refresh();
  }

  // ---------- Was gerade zu sehen ist ----------

  /**
   * Neues Gebiet. „Jetzt“ zeigt sofort, was dort dran ist. Liest der Spieler gerade etwas anderes, bleibt das offen, und
   * ein Punkt am Reiter meldet die Änderung. Ist das Fenster verkleinert oder weggeklickt, liest er nicht.
   */
  void enterZone(boolean on) {
    now = fresh(tab == Tab.NOW ? view() : now);
    if (on && !collapsed && tab != Tab.NOW) {
      parents.replaceAll(this::fresh);
      news = true;
      return;
    }
    parents.clear();
    set(now);
    beneath = 0;
    if (settings) start = -1;
    showHeroes = false;
    waiting = null;
  }

  /** Nach einem Gebietswechsel bleibt in „Jetzt“ nur offen, was dorthin gehört. In der Stadt ist man oft nur kurz, dort geht nichts verloren. */
  private View fresh(View view) {
    if (view.tab() != Tab.NOW) return view;
    boolean stays = !view.openRow().isEmpty() && (app.route().isInTown() || view.openRow().startsWith(app.progress().zone + "/"));
    return stays ? new View(Tab.NOW, "", view.openRow(), view.details().equals(view.openRow()) ? view.details() : "", view.unfolded(), 0) : new View(Tab.NOW, "");
  }

  private int readingPosition() {
    return parkedScroll >= 0 ? parkedScroll : board.scroll();
  }

  private View view() {
    return new View(tab, page, openRow, steps.details(), Set.copyOf(unfolded), settings || collapsed ? beneath : readingPosition());
  }

  private void set(View view) {
    tab = view.tab();
    page = view.page();
    if (!page.equals("erfassen")) capture = null;
    openRow = view.openRow();
    steps.open(view.details());
    unfolded.clear();
    unfolded.addAll(view.unfolded());
    start = view.scroll();
  }

  private void open(View view) {
    settings = false;
    showsResult = false;
    collapsed = false;
    showHeroes = false;
    waiting = null;
    app.messages().hint("");
    set(view);
    app.refresh();
  }

  private static boolean sameLevel(Tab tab, String a, String b) {
    if (a.equals(b)) return true;
    if (tab == Tab.HERO) return BuildPage.isPage(a) && BuildPage.isPage(b);
    if (tab != Tab.LOOKUP || a.isEmpty() || b.isEmpty()) return false;
    return a.split(" ", 2)[0].equals(b.split(" ", 2)[0]);
  }

  private View ancestor(Tab tab, String page) {
    for (int i = parents.size() - 1; i >= 0; i--) {
      var candidate = parents.get(i);
      if (candidate.tab() == tab && sameLevel(tab, candidate.page(), page)) {
        parents.subList(i, parents.size()).clear();
        return candidate.page().equals(page) ? candidate : new View(tab, page);
      }
    }
    return null;
  }

  void show(Tab tab, String page) {
    if (page.isEmpty()) {
      leave(tab, page);
      return;
    }
    if (this.tab == Tab.NOW) now = view();
    var previous = ancestor(tab, page);
    if (previous != null) {
      open(previous);
      return;
    }
    if (this.tab == tab && sameLevel(tab, this.page, page)) {
      open(this.page.equals(page) && !page.equals(ITEM) && !page.equals(IMPORT) ? view() : new View(tab, page));
      return;
    }
    if (tab == Tab.HERO && page.equals(ITEM) && (this.tab != Tab.HERO || !this.page.equals("teile"))) {
      parents.clear();
      parents.add(new View(Tab.HERO, "teile"));
    } else if (tab == Tab.HERO && this.tab == tab && !this.page.isEmpty()
        && !BuildPage.isPage(page) && !page.equals("baum") && !page.equals("erfassen") && !page.equals(SEARCH)) {
      parents.clear();
    } else {
      parents.add(view());
    }
    open(new View(tab, page));
  }

  /** Zeigt eine Seite aus Handbuch, Hilfe oder „Nach der Kampagne“ für sich allein. */
  void explain(String title) {
    show(Tab.LOOKUP, LookupTab.pageOf(app.guide(), title));
  }

  /** Ein kleiner Verweis auf die Seite, die mehr dazu sagt. */
  void more(String title) {
    if (!title.isEmpty()) board.link(title, () -> explain(title));
  }

  /** Blättert weiter, wenn die jetzige Seite erledigt ist und niemand mehr zu ihr zurückwill. */
  void leave(Tab tab, String page) {
    boolean same = this.tab == tab && this.page.equals(page);
    if (this.tab == Tab.NOW) now = view();
    if (page.isEmpty()) {
      parents.clear();
      open(tab == Tab.NOW && !same ? now : new View(tab, page));
      return;
    }
    var previous = ancestor(tab, page);
    if (previous == null && (tab != this.tab || !sameLevel(tab, this.page, page))) parents.clear();
    open(previous == null ? new View(tab, page) : previous);
  }

  private void back() {
    open(parents.isEmpty() ? new View(tab, parent()) : parents.removeLast());
  }

  /** Ein Code aus Path of Building, oder etwas anderes, das in der Zwischenablage lag. */
  void showCharacter(Copied code) {
    importPage.set(code);
    show(Tab.HERO, IMPORT);
  }

  void showBuildFile(java.nio.file.Path file) {
    if (file == null) return;
    importPage.read(file);
    show(Tab.HERO, IMPORT);
  }

  boolean isCapturing(GearCapture current) {
    return capture == current && !settings && !collapsed && !app.panels().isParked();
  }

  private void forCapture(Runnable change) {
    if (app.session().roster().isUnsure()) {
      waiting = change;
      app.refresh();
    } else change.run();
  }

  void startCapture() {
    forCapture(() -> {
      if (!app.settings().mayReadItems() || !app.canAssignCopy() || app.session().roster().isOpen()) {
        app.messages().hint("Bestätige zuerst deine Figur. Ohne Namen ist nur die Einzelprüfung möglich.");
        app.refresh();
        return;
      }
      capture = new GearCapture(app);
      show(Tab.HERO, "erfassen");
    });
  }

  void showItem(Copied copied) {
    if (capture != null && capture.valid() && !settings && !collapsed) {
      capture.add(copied);
      app.refresh();
      return;
    }
    itemPage.set(copied);
    show(Tab.HERO, ITEM);
  }

  /** Zum Suchtext für den Händler. Die Suche im Spiel vergleicht mit dem Text der Teile, und den kennt Vadem nur auf Englisch. */
  void searchLink() {
    if (!app.hero().isTranslated()) board.link("Suchtext für den Händler", () -> show(Tab.HERO, SEARCH));
  }

  boolean isOpen(String key) {
    return openRow.equals(key);
  }

  /** Ist eine Seite offen, deren Schritte man in einem anderen Programm macht, in Path of Building oder im Browser? Auch was danach übernommen wurde, soll dort noch zu sehen sein. */
  boolean isForOutside() {
    return tab == Tab.HERO && (showsResult || List.of(IMPORT, BUILD).contains(page) || BuildPage.isPage(page)) && !collapsed;
  }

  /** Gerade wurde ein Charakter übernommen. Das Ergebnis bleibt stehen, bis der Spieler weiterblättert oder zurück ins Spiel geht. */
  void showResult(boolean on) {
    showsResult = on;
  }

  /** Schlägt der Spieler gerade etwas nach, statt zu lesen, was jetzt dran ist? */
  boolean isLookup() {
    return tab == Tab.LOOKUP;
  }

  /** Klappt eine Karte auf und damit jede andere zu, oder sie selbst wieder zu. */
  void toggle(String key) {
    openRow = isOpen(key) ? "" : key;
    app.refresh();
  }

  void close() {
    openRow = "";
  }

  /** Zeigt „Jetzt“ in voller Größe, mit diesem Schritt aufgeklappt, wenn er hier zu tun ist. */
  void open(Guide.Step bonus) {
    leave(Tab.NOW, "");
    openRow = app.route().todo(bonus).key();
  }

  boolean isUnfolded(String list) {
    return unfolded.contains(list);
  }

  /** Klappt eine Liste auf oder wieder zu. */
  Runnable unfold(String list) {
    return then(() -> {
      if (!unfolded.remove(list)) unfolded.add(list);
    });
  }

  ItemPage.Comparison comparison() {
    return itemPage.comparison();
  }

  BuildPage analysis() {
    return analysis;
  }

  /** Die Einstellungen, zum Beispiel weil eine Taste fehlt. Danach geht es an derselben Stelle weiter. */
  void openSettings() {
    cover(() -> settings = true).run();
  }

  void foundItems() {
    itemPage.foundItems();
  }

  void showLastItem() {
    itemPage.showLast();
    show(Tab.HERO, ITEM);
  }

  /** Führt etwas aus und zeichnet danach neu. */
  Runnable then(Runnable change) {
    return () -> {
      change.run();
      app.refresh();
    };
  }

  /** Der aufgeklappte Schritt, wenn er hier zu tun ist, sonst der nächste. Danach richtet sich die Karte. Null, solange von einer Antwort abhängt, wohin es geht. */
  Guide.Step focus() {
    var lead = app.route().lead();
    return preview().orElse(lead == null || lead.isWayOpen() ? null : lead.step());
  }

  /** Aufgeklappt darf groß alles sein. Verfolgt der Spieler etwas, führen das verkleinerte Fenster und die Karte daneben trotzdem dorthin, denn das hat er gewählt. */
  private Optional<Guide.Step> preview() {
    return collapsed && app.progress().aim() != null ? Optional.empty() : opened();
  }

  /** Der Schritt aus diesem Gebiet, den der Spieler selbst aufgeklappt hat. */
  private Optional<Guide.Step> opened() {
    var route = app.route();
    return Stream.concat(route.here(true).stream(), route.here(false).stream()).filter(s -> isOpen(s.key())).findFirst();
  }

  // ---------- Aufbau ----------

  void render() {
    if (reader != app.hero()) {
      parents.clear();
      waiting = null;
      parkedScroll = -1;
      reader = app.hero();
      now = new View(Tab.NOW, "");
    }
    itemPage.checkOwner();
    analysis.checkOwner();
    double solid = app.settings().isAgreed() ? app.settings().get("anleitung.sichtbar", 88) / 100.0 : 1;
    if (capture != null && !capture.valid()) {
      capture = null;
      app.messages().hint("Vorschau verworfen. Prüfe den Charakter und die Freigabe für Gegenstände.");
    }
    var saved = new Point(app.settings().get(place() + ".x", -1), app.settings().get(place() + ".y", -1));
    var target = window.screenAt(saved);
    var screen = target != null ? target : window.screen();
    int height = (int) (screen.height * SCREEN_SHARE);
    board.begin(width(screen), solid, app.settings().isColored() ? app.names()::find : t -> List.of());
    if (app.panels().isParked()) {
      if (parkedScroll < 0) parkedScroll = board.scroll();
      board.buttons(List.of(new Board.Button("Weiterlesen", Board.Look.MAIN, then(() -> app.panels().park(false)))));
      window.fit(board.end(height, 0));
      position(saved, screen, target != null);
      return;
    }
    if (!app.settings().isAgreed()) welcome();
    else if (app.session().isReading()) reading();
    else if (collapsed) small();
    else {
      header();
      heroLine();
      board.gap(5);
      if (settings) {
        board.endHead(app.progress().zone);
        board.startScrolling();
        board.gap(3);
        settingsPage.build();
      } else content();
    }
    String what = settings + "/" + tab + "/" + page + (tab == Tab.NOW ? "/" + app.progress().zone : "");
    int scroll = readingPosition();
    parkedScroll = -1;
    window.fit(board.end(height, start >= 0 ? start : what.equals(shown) ? scroll : 0));
    position(saved, screen, target != null);
    shown = what;
    start = -1;
  }

  /** Legt die Einstellungen über die Seite oder verkleinert das Fenster. Danach geht es an derselben Stelle weiter. */
  private Runnable cover(Runnable change) {
    return then(() -> {
      boolean covered = settings || collapsed;
      if (!covered) beneath = board.scroll();
      change.run();
      if (covered && !settings && !collapsed) start = beneath;
    });
  }

  /**
   * Verkleinert steht nur da, was jetzt zu tun ist, und darüber, wofür: Hauptweg, dein Ziel oder ein Abstecher. Geht der Hauptweg in einem
   * anderen Gebiet weiter, gehören das Gebiet und was dort zu tun ist zusammen. Dazu kommt höchstens eine Zeile, und eine offene Frage geht
   * jedem Hinweis vor.
   */
  private void small() {
    var lead = app.route().lead();
    var own = preview().filter(s -> lead == null || !s.equals(lead.step())).orElse(null);
    String zone = app.progress().zone;
    String kind = zone.isEmpty() || lead == null && own == null ? "" : own != null ? own.isStory() ? "Hauptweg" : "freiwillig" : NowTab.label(app.route(), lead, true);
    header(zone.isEmpty() ? "Warte auf das Spiel" : app.route().placeName() + (kind.isEmpty() ? "" : "  ·  " + kind), Theme.bold(12), own == null && lead != null && lead.isMain() || kind.isEmpty() ? Theme.SOFT : Theme.GOLD);
    board.gap(3);
    board.endHead(zone);
    board.gap(3);
    if (zone.isEmpty()) return;
    if (own != null || lead != null) board.stop(own == null && isDetour(lead));
    if (own != null) board.text(app.route().headline(own), 14, true, Theme.TEXT);
    else if (lead != null) {
      board.text(app.route().briefTitle(lead) + (lead.kind() == Lead.Kind.AIM && lead.way() == Lead.Way.HERE && !lead.goal().gain().isEmpty() ? " · " + lead.goal().gain() : ""), 14, true, Theme.TEXT);
      String way = app.route().briefWay(lead);
      if (!way.isEmpty()) board.text(way, 12.5, false, Theme.SOFT);
    }
    nowTab.small(lead, own, steps.details());
  }

  /** Führt der Schritt gerade vom Hauptweg weg? */
  static boolean isDetour(Lead lead) {
    return !lead.isMain();
  }

  private void header() {
    header(app.progress().zone.isEmpty() ? "Warte auf das Spiel" : app.route().placeName(), Theme.title(23), Theme.TEXT);
  }

  private void header(String title, Font font, Color color) {
    board.header(title, font, color, List.of(
        new Board.Control("karte", app.settings().isMapOn(), app::toggleMap),
        new Board.Control("platz", false, this::swapPlace),
        new Board.Control("regler", settings, cover(() -> {
          settings = !settings;
          collapsed = false;
        })),
        new Board.Control(collapsed ? "gross" : "klein", false, cover(() -> collapsed = !collapsed)),
        CLOSE));
    var panels = app.panels();
    if (panels.isAside() || !collapsed && !settings && tab == Tab.HERO && (page.equals(ITEM) || capture != null)) {
      var actions = new ArrayList<Board.Button>();
      actions.add(new Board.Button("Anderer Rand", Board.Look.SECOND, then(() -> panels.otherEdge(window.bounds(), window.screen()))));
      actions.add(new Board.Button("Nur Leiste", Board.Look.SECOND, then(() -> panels.park(true))));
      if (panels.isAside()) actions.add(new Board.Button("Wie vorher", Board.Look.QUIET, then(panels::restore)));
      board.gap(3);
      board.buttons(actions);
      board.gap(3);
    }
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
      board.link("Ja, ich spiele " + hero.name(), then(() -> plays(hero)));
    }
    var others = app.session().roster().named().stream().filter(h -> h != hero).toList();
    board.gap(4);
    board.text(others.isEmpty() ? "Andere Charaktere erscheinen hier nach ihrem nächsten Levelaufstieg."
        : "Charakter wechseln:", 12.5, false, Theme.SOFT);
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

  void cancelQuestion() {
    waiting = null;
  }

  void askWhoPlays() {
    if (isAsking()) whoPlays(waiting);
  }

  void whoPlays(Runnable then) {
    int changes = app.session().characterChanges();
    var hero = app.hero();
    var buttons = new ArrayList<Board.Button>();
    for (var one : app.session().roster().named()) buttons.add(new Board.Button(one == hero ? "Ja" : "Nein, " + one.name(), one == hero ? Board.Look.MAIN : Board.Look.SECOND, () -> {
      app.tick();
      if (changes != app.session().characterChanges()) return;
      waiting = null;
      plays(one);
      if (app.hero() == one && !app.session().roster().isOpen()) then.run();
      app.refresh();
    }));
    board.gap(6);
    board.notice("Spielst du gerade " + hero.name() + "? Beim Einloggen nennt das Spiel keinen Namen.", Theme.TEXT, buttons);
  }

  /** Ein Name, den Vadem nicht kennt, ist aufgestiegen. Das kann der eigene Charakter sein oder ein Mitspieler. */
  private void unknownHero(Roster.Unknown unknown) {
    board.notice("Spielst du jetzt " + unknown.name() + "? " + unknown.name() + " ist gerade auf Level " + unknown.level() + " aufgestiegen. Vadem rechnet bisher mit " + app.hero().name() + ".", Theme.TEXT,
        List.of(new Board.Button("Ja", Board.Look.MAIN, then(app.session()::confirmUnknown)), new Board.Button("Nein, ein Mitspieler", Board.Look.SECOND, then(app.session()::denyUnknown))));
    board.gap(4);
  }

  /** Im Endgame die Stufe des Waystones, mit dem die Karte geöffnet wurde. */
  private String tier() {
    int tier = app.guide().atlas().tier(app.progress().zone, app.progress().zoneLevel);
    return tier == 0 ? "" : (app.guide().atlas().isKnown(app.progress().zone) ? ", Stufe " : ", vermutlich Stufe ") + tier;
  }

  private void content() {
    if (tab == Tab.NOW) news = false;
    board.tabs(List.of(new Board.Choice("Jetzt", tab == Tab.NOW, news, () -> show(Tab.NOW, "")),
        tab("Charakter", Tab.HERO), tab("Nachschlagen", Tab.LOOKUP)));
    board.endHead(app.progress().zone);
    // Der Rückweg rollt nicht mit, sonst müsste man auf langen Seiten erst wieder nach oben.
    if (!page.isEmpty()) {
      board.gap(5);
      board.back(this::back);
    }
    board.startScrolling();
    board.gap(4);
    if (!app.messages().problem().isEmpty()) {
      board.notice(app.messages().problem(), Theme.WARN, List.of());
      board.gap(4);
    }
    if (!app.messages().hint().isEmpty()) {
      board.notice(app.messages().hint(), Theme.WARN, List.of());
      board.gap(4);
    }
    if (!app.messages().done().isEmpty()) {
      board.gap(3);
      board.fact("gut", app.messages().done(), Theme.GOOD);
      board.gap(3);
    }
    var unknown = app.session().roster().unknown();
    if (unknown != null) unknownHero(unknown);
    if (tab == Tab.HERO && !app.builds().problem().isEmpty()) {
      board.notice(app.builds().problem(), Theme.WARN, List.of());
      board.gap(4);
    }
    if (tab == Tab.HERO && app.build() != null && !app.builds().fits(app.build())) {
      board.notice("Der Build „" + app.build().name() + "“ ist für " + app.build().type() + ", " + app.hero().name() + " ist " + app.hero().type() + ".", Theme.WARN,
          page.equals(BUILD) ? List.of() : List.of(new Board.Button("Build wechseln", Board.Look.SECOND, () -> show(Tab.HERO, BUILD))));
      board.gap(4);
    }
    switch (tab) {
      case NOW -> nowTab.build();
      case HERO -> {
        if (page.equals("erfassen") && capture != null) capture.draw(board, this);
        else if (BuildPage.isPage(page)) analysis.build(page);
        else if (page.equals(ITEM)) itemPage.build();
        else if (page.equals(IMPORT)) importPage.build();
        else heroTab.build(page.equals("erfassen") ? "teile" : page);
      }
      case LOOKUP -> lookupTab.build(page);
    }
  }

  private Board.Choice tab(String name, Tab target) {
    return new Board.Choice(name, tab == target, () -> show(target, ""));
  }

  private String parent() {
    return tab == Tab.LOOKUP ? lookupTab.parent(page) : page.equals(ITEM) || page.equals(SEARCH) || page.equals("erfassen") ? "teile" : "";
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
    for (int i = 0; i < tip.ways().size(); i++) {
      String label = switch (tip.topic()) {
        case UPGRADE, SKILLS -> "So geht’s";
        default -> "Woher";
      };
      board.part(i == 0 ? label : " ", tip.ways().get(i));
    }
    if (tip.step() != null) {
      steps.body(tip.step(), () -> { });
      return;
    }
    board.gap(4);
    more(tip.page());
    String target = switch (tip.topic()) {
      case TREE -> "baum";
      case SKILLS -> "skills";
      case GEAR, BOSS, UPGRADE, SHOW -> "teile";
      default -> "";
    };
    if (target.isEmpty()) return;
    board.gap(9);
    board.buttons(List.of(new Board.Button(switch (target) {
      case "baum" -> "Zum Passivbaum";
      case "skills" -> "Zu den Skills";
      default -> tip.topic() == Advice.Topic.SHOW ? "Anleitung" : "Zur Ausrüstung";
    }, Board.Look.SECOND, () -> show(Tab.HERO, target))));
  }

  // ---------- Erster Start ----------

  private void reading() {
    board.mark();
    board.header(App.NAME, Theme.title(26), Theme.TEXT, List.of(CLOSE));
    board.gap(5);
    board.endHead(App.NAME);
    board.gap(6);
    board.text("Vadem liest das Log von Path of Exile 2. Bei großen Dateien dauert das einen Moment.", 13.5, false, Theme.TEXT);
  }

  private void welcome() {
    board.mark();
    board.header(App.NAME, Theme.title(26), Theme.TEXT, List.of(CLOSE));
    board.gap(5);
    board.endHead(App.NAME);
    board.gap(6);
    board.text("Bevor es losgeht", 14.5, true, Theme.TEXT);
    board.part("Liest", "die Logdatei von Path of Exile 2 (Client.txt): Gebiete, Level, Quests, verteilte Punkte. Der Chat darin wird sofort verworfen.");
    board.part("Merkt", "sich das und deine Haken in einem eigenen Ordner auf deinem PC. Beim Deinstallieren lässt er sich mit löschen.");
    board.part("Sendet", "nichts über dich oder dein Spiel. Nach neuen Versionen sieht es nur mit deinem Ja. In das Spiel und seine Ordner schreibt es nichts.");
    board.gap(8);
    board.text(AFFILIATION, 12, false, Theme.SOFT);
    if (app.session().logFile() == null) {
      board.gap(6);
      board.text("Vadem hat die Logdatei nicht gefunden. Du kannst sie gleich selbst auswählen.", 12.5, false, Theme.WARN);
    }
    board.gap(10);
    board.buttons(List.of(new Board.Button("Einverstanden", Board.Look.MAIN, app::agree), new Board.Button("Beenden", Board.Look.QUIET, App::quit)));
  }
}
