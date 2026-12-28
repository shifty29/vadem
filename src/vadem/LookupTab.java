package vadem;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/** Der Reiter „Nachschlagen“: alle Gebiete, Handbuch, Hilfe und Angaben zum Programm. */
final class LookupTab {
  private final App app;
  private final Board board;
  private final GuideWindow window;
  private final StepView steps;

  LookupTab(App app, Board board, GuideWindow window, StepView steps) {
    this.app = app;
    this.board = board;
    this.window = window;
    this.steps = steps;
  }

  void build(String page) {
    String[] parts = page.split(" ");
    switch (parts[0]) {
      case "" -> {
        link("wozu", "Personen und Quests", "Wer ein Ausrufezeichen hat und ob du hin musst");
        link("begriffe", "Begriffe von A bis Z", "Währung, Händler, Werte");
        link("gebiete", "Alle Gebiete", "Jeder Schritt von Akt 1 bis 6");
        link("handbuch", "Handbuch", "Händler, Währung, Skills, Resistenzen");
        link("endgame", "Nach der Kampagne", "Hauptquest, Waystones, Mechaniken");
        link("hilfe", "Hilfe", "Aufbau von Vadem, Farben, Zeichen auf der Karte");
        link("ueber", "Über Vadem", "Version, Regeln, Quellen, gemeldete Fehler");
      }
      case "wozu" -> purposes(parts.length > 1 ? Integer.parseInt(parts[1]) : Math.clamp(app.route().act(), 1, Purpose.ACTS));
      case "wer" -> purpose(app.purpose().all(Integer.parseInt(parts[1])).get(Integer.parseInt(parts[2])));
      case "gebiete" -> acts();
      case "akt" -> act(Integer.parseInt(parts[1]));
      case "gebiet" -> zone(app.guide().sections().get(Integer.parseInt(parts[1])));
      case "handbuch" -> pages("Handbuch", Guide.MANUAL);
      case "endgame" -> endgame();
      case "quest" -> quest();
      case "karten" -> charts();
      case "karte" -> chart(app.guide().atlas().named().get(Integer.parseInt(parts[1])));
      case "hilfe" -> {
        pages("Hilfe", Guide.HELP);
        signs();
      }
      case "zeichen" -> signs();
      case "begriffe" -> terms();
      case "begriff" -> term(app.terms().all().get(Integer.parseInt(parts[1])));
      case "seite" -> single(app.guide().allPages().get(Integer.parseInt(parts[1])));
      case "meldungen" -> reports();
      default -> about();
    }
  }

  /** Wohin „Zurück“ führt. */
  String parent(String page) {
    String[] parts = page.split(" ");
    return switch (parts[0]) {
      case "akt" -> "gebiete";
      case "wer" -> "wozu " + parts[1];
      case "gebiet" -> "akt " + app.guide().sections().get(Integer.parseInt(parts[1])).act();
      case "quest", "karten" -> "endgame";
      case "karte" -> "karten";
      case "zeichen" -> "hilfe";
      case "begriff" -> "begriffe";
      case "seite" -> switch (app.guide().allPages().get(Integer.parseInt(parts[1])).section().id()) {
        case Guide.HELP -> "hilfe";
        case Guide.ENDGAME -> "endgame";
        default -> "handbuch";
      };
      case "meldungen" -> "ueber";
      default -> "";
    };
  }

  private void link(String target, String title, String sub) {
    board.card(new Board.Card("", title, sub, "", "", Theme.GOLD), false, () -> window.show(GuideWindow.Tab.LOOKUP, target));
    board.gap(5);
  }

  /** Wo die Seite mit diesem Titel steht. */
  static String pageOf(Guide guide, String title) {
    return "seite " + guide.allPages().stream().map(Guide.Step::title).toList().indexOf(title);
  }

  /** Eine Seite für sich, wenn ein Verweis genau zu ihr führt. */
  private void single(Guide.Step step) {
    board.gap(5);
    board.card(new Board.Card("", step.title(), "", "", "", Theme.kind(step.kind())), true, null);
    steps.body(step, () -> { });
    board.endPanel();
  }

  private void signs() {
    board.heading("Zeichen auf der Karte");
    for (var sign : MapWindow.SIGNS) board.legend(sign.type(), sign.meaning());
    for (var sign : MapWindow.MARKS) board.legend(sign.type(), sign.meaning());
  }

  // ---------- Begriffe ----------

  private void terms() {
    board.heading("Begriffe von A bis Z");
    var all = app.terms().all();
    for (String letter : app.terms().letters())
      board.index(letter, all.stream().filter(t -> t.letter().equals(letter)).map(t -> new Board.Choice(t.name(), false, () -> window.show(GuideWindow.Tab.LOOKUP, "begriff " + all.indexOf(t)))).toList());
  }

  private void term(Terms.Term term) {
    var thing = term.thing();
    board.gap(5);
    board.card(new Board.Card(thing == null ? "" : thing.icon(), term.name(), "", "", "", Theme.GOLD), true, null);
    board.part("", term.text());
    if (thing != null) {
      board.part("Benutzen", app.route().isEndgame() && !thing.maps().isEmpty() ? thing.maps() : thing.now());
      board.part("Nicht", thing.never());
    }
    if (!term.page().isEmpty()) {
      board.gap(5);
      window.more(term.page());
    }
    board.endPanel();
  }

  // ---------- Personen und Quests ----------

  /** Wer nur den Namen über dem Ausrufezeichen kennt, findet hier die Antwort. */
  private void purposes(int act) {
    board.heading("Personen und Quests");
    board.text("Nach Person oder nach dem Namen der Quest, wie er rechts im Spiel steht.", 13, false, Theme.TEXT);
    board.gap(6);
    var acts = new ArrayList<Board.Choice>();
    for (int i = 1; i <= Purpose.ACTS; i++) {
      int number = i;
      acts.add(new Board.Choice("Akt " + i, i == act, window.then(() -> window.leave(GuideWindow.Tab.LOOKUP, "wozu " + number))));
    }
    board.tabs(acts);
    var all = app.purpose().all(act);
    for (boolean person : new boolean[] {true, false}) {
      board.heading(person ? "Personen" : "Quests");
      board.index("", all.stream().filter(t -> t.isPerson() == person).map(t -> new Board.Choice(t.name(), false, () -> window.show(GuideWindow.Tab.LOOKUP, "wer " + act + " " + all.indexOf(t)))).toList());
    }
    league();
  }

  /** Erst die kurze Antwort, dann jede Aufgabe einzeln, denn dieselbe Person kann für beides zuständig sein. */
  private void purpose(Purpose.Topic topic) {
    board.heading(topic.name());
    if (!topic.text().isEmpty()) {
      board.text(topic.text(), 13, false, Theme.TEXT);
      board.gap(4);
    }
    var open = topic.steps().stream().filter(s -> !app.progress().isDone(s)).toList();
    steps.rows(open, app.purpose()::label);
    group("Schon geschafft", topic.steps().stream().filter(app.progress()::isDone).toList());
    if (topic.steps().stream().anyMatch(s -> s.kind() == Guide.Kind.LIGA)) league();
  }

  /** Gilt nur für diese Figur und nur für Empfehlungen. */
  private void league() {
    boolean hidden = app.progress().isLeagueHidden();
    board.gap(4);
    board.toggle("Hinweise zur Liga zeigen", !hidden, window.then(() -> app.remember(hidden ? "liga-an" : "liga-aus")));
    board.text("Gilt für diese Figur und nur unter „Jetzt“." + (app.guide().league().isEmpty() ? "" : " Die Liga heißt „" + app.guide().league() + "“, Stand Path of Exile 2 1.0. In welcher Liga du spielst, weiß Vadem nicht."), 12.5, false, Theme.SOFT);
  }

  private void pages(String title, String id) {
    board.heading(title);
    steps.rows(app.guide().pages(id), false);
  }

  private void endgame() {
    var progress = app.progress();
    board.heading("Nach der Kampagne");
    int maps = progress.mapsOpened();
    if (maps > 0) {
      board.text((maps == 1 ? "Bisher eine Karte" : "Bisher " + maps + " Karten") + (progress.bestTier() > 0 ? ", höchste Stufe " + progress.bestTier() : "") + ".", 13, false, Theme.TEXT);
      board.gap(5);
    }
    var story = app.route().questSteps().toList();
    long done = story.stream().filter(progress::isDone).count();
    link("quest", "Hauptquest", done == story.size() ? "Geschafft" : done == 0 ? "Vom ersten Waystone bis zum Arbiter of Divinity" : done + " von " + story.size() + " Schritten geschafft");
    link("karten", "Alle Karten von A bis Z", "Boss und Versuche, bevor du einen Waystone einsetzt");
    board.gap(3);
    pages("Gut zu wissen", Guide.ENDGAME);
  }

  private void charts() {
    board.heading("Alle Karten von A bis Z");
    board.text("Nach einem Tod sofort verloren: " + String.join(", ", app.guide().atlas().singleTries()) + ".", 13, false, Theme.TEXT);
    var all = app.guide().atlas().named();
    for (String letter : all.stream().map(c -> letter(c.name())).distinct().toList())
      board.index(letter, all.stream().filter(c -> letter(c.name()).equals(letter)).map(c -> new Board.Choice(c.name(), false, () -> window.show(GuideWindow.Tab.LOOKUP, "karte " + all.indexOf(c)))).toList());
  }

  private static String letter(String name) {
    return name.substring(0, 1);
  }

  /** Eine Karte, bevor man sie öffnet. */
  private void chart(Atlas.Chart chart) {
    board.gap(5);
    board.card(new Board.Card("", chart.name(), "", "", "", Theme.GOLD), true, null);
    board.part("Boss", chart.bosses().isEmpty() ? "Kennt Vadem nicht." : String.join(" / ", chart.bosses()));
    if (!chart.needsWaystone()) board.part("Öffnen", "Dafür brauchst du keinen Waystone.");
    else if (chart.isSingleTry()) board.part("Versuche", chart.tries());
    else board.part("Versuche", "So viele, wie auf dem Waystone unter „Revives Available“ stehen, und einer dazu.");
    if (chart.hasBeacon()) board.part("Danach", "Precursor Beacon aktivieren, er deckt ein Stück vom Atlas auf.");
    board.gap(5);
    window.more("Waystones: Stufe, Zeilen und Versuche");
    board.endPanel();
  }

  private void quest() {
    board.heading("Hauptquest im Endgame");
    var story = app.route().questSteps().toList();
    steps.rows(story.stream().filter(s -> !app.progress().isDone(s)).toList(), true);
    group("Schon geschafft", story.stream().filter(app.progress()::isDone).toList());
  }

  private void acts() {
    board.heading("Alle Gebiete");
    for (int act = 1; act <= 6; act++) {
      int number = act;
      var story = app.guide().sections().stream().filter(s -> s.act() == number).flatMap(s -> s.steps().stream()).filter(Guide.Step::isStory).toList();
      long done = story.stream().filter(app.progress()::isDone).count();
      link("akt " + act, "Akt " + act, done == story.size() ? "Hauptquest geschafft" : done == 0 ? "Noch nichts geschafft" : done + " von " + story.size() + " Schritten der Hauptquest geschafft");
    }
  }

  /** Ein Gebiet steht hier nur einmal, auch wenn die Story mehrmals hindurchführt. */
  private void act(int act) {
    board.heading("Akt " + act);
    var seen = new HashSet<String>();
    for (var section : app.guide().sections()) {
      if (section.act() != act || !seen.add(section.id())) continue;
      var all = app.guide().pages(section.id());
      String sub = (section.level() > 0 ? section.levelText() + ", " : "") + (all.stream().anyMatch(Guide.Step::isStory) ? "" : "freiwillig, ") + left(all);
      link("gebiet " + section.index(), section.name(), sub);
    }
  }

  /** Was in einem Gebiet noch zu tun ist. Schritte, die erst später dazukommen, zählen nicht als offen. */
  private String left(List<Guide.Step> steps) {
    long open = steps.stream().filter(app.progress()::isOpen).count();
    long later = steps.stream().filter(this::comesLater).count();
    if (open + later == 0) return "alles geschafft";
    String now = open == 0 ? "" : open == 1 ? "1 Schritt offen" : open + " Schritte offen";
    return now + (later == 0 ? "" : (now.isEmpty() ? "" : ", ") + later + " später");
  }

  private boolean comesLater(Guide.Step step) {
    return !app.progress().isVisible(step) && !app.progress().isDone(step);
  }

  private void zone(Guide.Section section) {
    board.heading(section.name());
    // Beginnt das Log mitten in der Kampagne, weiß Vadem nicht, wo man schon überall war.
    if (app.route().isAhead(section)) board.text(section.act() == app.route().act() ? app.progress().isFromStart() ? "Vorschau, hier warst du noch nicht." : "Vorschau, einen Besuch hier kennt Vadem nicht." : "Vorschau, du bist in Akt " + app.route().act() + ".", 12.5, true, Theme.GOLD);
    if (section.level() > 0) {
      board.text("Gebiet " + section.levelText() + (section.get("steigt").equals("ja") ? ". Es wird schwerer, je mehr der anderen Wege du hier schon geschafft hast." : ""), 12.5, false, Theme.SOFT);
      board.gap(5);
    }
    var all = app.guide().pages(section.id());
    steps.rows(all.stream().filter(app.progress()::isOpen).toList(), false);
    group("Kommt später", all.stream().filter(this::comesLater).toList());
    group("Schon geschafft", all.stream().filter(app.progress()::isDone).toList());
  }

  private void group(String title, List<Guide.Step> list) {
    if (list.isEmpty()) return;
    board.heading(title);
    steps.rows(list, false);
  }

  private void reports() {
    board.heading("Vorgemerkte Fehler");
    var reports = app.session().reports();
    if (reports.isEmpty()) {
      board.text("Noch keine. Bei jedem Schritt geht das unter „Mehr dazu“.", 13, false, Theme.TEXT);
      return;
    }
    board.text("Diese Liste liegt nur auf deinem PC, verschickt ist noch nichts. Berichtigt wird ein Fehler, wenn du ihn weitergibst.", 12.5, false, Theme.SOFT);
    board.gap(4);
    for (String report : reports.reversed()) {
      String[] parts = report.split(" \\| ");
      if (parts.length > 2) board.part("", readable(parts));
    }
    if (app.session().hasOldReports()) {
      board.gap(6);
      board.notice("Ältere Einträge in der Datei „stimmt-nicht.txt“ können Namen von Figuren enthalten. Sieh sie durch, bevor du die Datei weitergibst.", Theme.TEXT, List.of());
    }
    board.heading("Weitergeben");
    board.part("1", "Die Liste kopieren. Es geht nur mit, was hier steht, und kein Name einer Figur.");
    board.gap(6);
    board.buttons(List.of(new Board.Button("Liste kopieren", Board.Look.MAIN, () -> app.copy(String.join("\n", reports.reversed().stream().map(r -> r.split(" \\| ")).filter(p -> p.length > 2).map(LookupTab::readable).toList()),
        "Kopiert. Verschickt ist noch nichts."))));
    board.part("2", "Mit Strg+V einfügen: privat in das Formular auf der Website oder öffentlich auf GitHub.");
    board.gap(6);
    board.buttons(List.of(new Board.Button("Privates Formular", Board.Look.SECOND, () -> app.opener().page(App.CONTACT)),
        new Board.Button("GitHub", Board.Look.SECOND, () -> app.opener().page(App.REPORTS)), new Board.Button("Ordner öffnen", Board.Look.QUIET, app.opener()::ownFolder)));
  }

  /** Eine Meldung in einem Satz: was falsch ist, bei welchem Schritt und in welcher Lage. */
  private static String readable(String[] parts) {
    return parts[1] + ": " + parts[2].replace("/", ", ") + (parts.length > 5 ? ". " + parts[3] + ", " + parts[4] + ", " + parts[5] : "") + ".";
  }

  private void about() {
    board.heading(App.NAME + " " + App.VERSION);
    board.text(GuideWindow.AFFILIATION, 13, true, Theme.TEXT);
    board.part("Liest", "die Logdatei des Spiels (Client.txt), Build-Dateien, die du auswählst, und auf Wunsch aus der Zwischenablage einen kopierten Gegenstand oder deinen Charakter als Code aus Path of Building, einmal pro Tastendruck oder Klick. Sonst nichts. Chat wird sofort verworfen.");
    board.part("Tasten", "Erlaubst du es, sieht Vadem nach, ob du im Spiel gerade die Taste für Inventar, Charakter, Skills, Passivbaum oder Weltkarte drückst, dazu Strg, Alt, Enter und Esc. Nur solange das Spiel vorn ist, und gemerkt wird davon nichts.");
    board.part("Merkt", "sich Gebiete, Level, Quests, Sätze von Bossen, deine Haken und, was du ihm von deinem Charakter zeigst, in einem eigenen Ordner.");
    board.part("Niemals", "schreibt es ins Spiel oder in seine Ordner, liest den Speicher oder Bildschirm aus, drückt Tasten für dich oder verschickt Daten über dich und dein Spiel.");
    board.part("Internet", "nur für die Frage nach einer neuen Version bei GitHub, und nur wenn du sie in den Einstellungen erlaubst. Klickst du dann auf „Aktualisieren“, lädt Vadem sie auch von dort.");
    board.part("Stand", "Path of Exile 2 1.0, " + App.DATE + ".");
    board.part("Quellen", "Wege nach poe2-leveling von domistae (MIT) und Guides zu 1.0, in eigenen Worten. Kartenskizzen aus Qutm (Apache 2.0, geändert). "
        + "Spieldaten aus Path of Building (MIT). Fakten zum Handbuch aus dem PoE2-Wiki. Alle Zeichen und Bilder sind selbst gestaltet, nichts stammt aus dem Spiel.");
    board.gap(8);
    link("meldungen", "Vorgemerkte Fehler", app.session().reports().isEmpty() ? "Noch keine" : "" + app.session().reports().size());
    board.gap(3);
    board.buttons(List.of(new Board.Button("Meine Daten", Board.Look.SECOND, app.opener()::ownFolder),
        new Board.Button("Website", Board.Look.SECOND, () -> app.opener().page(App.WEBSITE)),
        new Board.Button("Lizenzen", Board.Look.QUIET, app.opener()::licenses)));
  }
}
