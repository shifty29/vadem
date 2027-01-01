package vadem;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Der Reiter „Charakter“: was ihn stärker macht, dazu eigene Seiten für Passivbaum, Skills, Ausrüstung, Boni und Build. */
final class HeroTab {
  private static final int MOST_TIPS = 3;
  private static final int MOST_GOALS = 4;
  private static final int MOST_SOURCES = 3;
  /** So viele Level hält Ausrüstung in der Kampagne ungefähr. Danach fragt Vadem nach neuen Teilen. */
  private static final int GEAR_LASTS = 6;
  private static final String ALL_TIPS = "Alle Tipps";
  private static final String LATER = "Spätere Boni";

  private final App app;
  private final Belongings own;
  private final Board board;
  private final GuideWindow window;
  private final StepView steps;
  /** Was der Spieler im Suchtext für den Händler nicht haben will. */
  private final Set<String> unwanted = new HashSet<>();

  HeroTab(App app, Board board, GuideWindow window, StepView steps) {
    this.app = app;
    own = app.own();
    this.board = board;
    this.window = window;
    this.steps = steps;
  }

  void build(String page) {
    switch (page) {
      case "baum" -> {
        treePage();
        board.gap(6);
        window.more("Waffen-Sets und ihre Punkte");
      }
      case "skills" -> skillsPage();
      case "teile" -> gearPage();
      case GuideWindow.SEARCH -> searchPage();
      case "werte" -> valuesPage();
      case "boni" -> bonusPage();
      case GuideWindow.BUILD -> buildPage();
      default -> overview();
    }
  }

  private int level() {
    return Math.max(1, own.level());
  }

  // ---------- Übersicht ----------

  private void overview() {
    var tips = app.advice().tips();
    var show = tips.stream().filter(t -> t.topic() == Advice.Topic.SHOW).toList();
    var actions = tips.stream().filter(t -> t.topic() != Advice.Topic.SHOW).toList();
    int most = window.isUnfolded(ALL_TIPS) ? actions.size() : Math.min(actions.size(), MOST_TIPS);
    board.heading(actions.isEmpty() ? "Jetzt verbessern" : "Jetzt verbessern · " + most + (most < actions.size() ? " von " + actions.size() : ""));
    if (actions.isEmpty()) {
      board.text(show.isEmpty() ? "Gerade kein Tipp zu den bekannten Teilen."
          : app.advice().weaponChoice().ambiguous() ? "Prüfe den Waffensatz deines Skills."
          : app.advice().weaponChoice().weapon(own) == null ? "Für einen Tipp fehlt noch deine Waffe."
          : "Zu den bekannten Teilen gibt es gerade keinen Tipp.", 13, false, Theme.TEXT);
    } else board.highlight(() -> window.tips(actions.subList(0, most)));
    int more = actions.size() - most;
    if (more > 0) board.link(more == 1 ? "1 weiterer Tipp" : more + " weitere Tipps", window.unfold(ALL_TIPS));
    else if (actions.size() > MOST_TIPS) board.link("Weniger zeigen", window.unfold(ALL_TIPS));
    board.gap(4);
    board.heading("Dein Charakter");
    window.sizeLink();
    var build = app.build();
    if (build != null || !own.skills().isEmpty()) {
      var analysis = new BuildAnalysis(app);
      board.tiles(List.of(new Board.Tile("skill-gem", "Build-Analyse", analysis.focus.isEmpty() ? "Spielweise und Passivbaum" : analysis.focus + " · " + analysis.role(analysis.focus),
          Theme.GOLD, true, () -> window.show(GuideWindow.Tab.HERO, BuildPage.SKILLS))), 1);
    }
    int missing = app.advice().missing().size();
    int empty = app.advice().barePlaces().size();
    long worn = Stream.of(GearCheck.Place.values()).map(own::worn).filter(i -> i != null && app.gearCheck().bases().of(i) != null).count();
    link("teile", "Ausrüstung", worn == 0 && empty == 0 ? "Noch keine Teile erfasst"
        : worn + " getragen" + (empty > 0 ? " · " + empty + " leer" : "") + (missing > 0 ? " · " + missing + " unbekannt" : ""));
    if (!own.values().isEmpty()) link("werte", "Deine Werte", String.join(", ", valueLines().stream().filter(v -> v.name().equals("Leben") || v.name().equals("Energy Shield")).map(v -> v.name() + " " + v.text()).toList()));
    if (build != null) {
      var plan = build.skills().stream().filter(s -> s.isFor(level())).map(s -> app.gems().name(s.id())).distinct().toList();
      link("skills", "Skills", plan.isEmpty() ? "Keine Skills für dieses Level vorgegeben" : "Im Build · " + String.join(", ", plan));
      var tree = BuildAnalysis.Plan.of(app, build);
      link("baum", "Passivbaum", tree.goal().isEmpty() ? "Keine Punkte vorgegeben" : tree.progress(tree.goal()) + " im Gesamtziel");
    } else if (!own.skills().isEmpty()) link("skills", "Skills", "Eingelesene Stufen und Support Gems");
    var due = due();
    long got = due.stream().filter(app.progress()::isDone).count();
    int unclear = unclearBonuses(due).size();
    link("boni", "Dauerhafte Boni", due.isEmpty() ? "Bis hierher gab es noch keine" : unclear == 0 ? got + " von " + due.size() + " bis hierher geholt" : "Bis hierher " + got + " bestätigt, " + unclear + " unklar" + (due.size() - got - unclear > 0 ? ", " + (due.size() - got - unclear) + " offen" : ""));
    link(GuideWindow.BUILD, "Build", build != null ? build.name() : app.builds().all().isEmpty() ? "Keiner geladen" : "Noch keiner für diesen Charakter");
    board.heading("Daten aktualisieren");
    int taken = own.takenAt();
    if (taken > 0) board.text("Zuletzt auf Level " + taken + (level() > taken ? ", du bist jetzt " + level() : ""), 12.5, false, Theme.SOFT);
    refreshButtons();
    if (!show.isEmpty()) window.tips(show);
    else newPiece();
  }

  /** Die beiden Wege, Vadem etwas Neues zu zeigen, immer nebeneinander: der kurze für einen Fund und der gründliche für alles. */
  private void refreshButtons() {
    board.gap(4);
    board.buttons(List.of(new Board.Button("Ein Teil prüfen", Board.Look.SECOND, () -> window.show(GuideWindow.Tab.HERO, "teile")),
        new Board.Button("Charakter einlesen", Board.Look.SECOND, () -> window.show(GuideWindow.Tab.HERO, GuideWindow.IMPORT))));
    board.gap(2);
  }

  /** Kennt Vadem alles, geht es hier weiter: So kommt ein neues Teil dazu. Es zählt nicht als Tipp. */
  private void newPiece() {
    int shown = own.shownAt();
    boolean old = shown > 0 && level() - shown >= GEAR_LASTS;
    boolean open = window.isOpen("neues teil");
    board.card(new Board.Card("zweithand", old ? "Ausrüstung erneuern" : "Neues Teil vergleichen", old ? stale(shown) : "Strg+C im Spiel", "", "", Theme.GOLD), open, () -> window.toggle("neues teil"));
    if (open) {
      if (app.settings().mayReadItems()) {
        board.part("", app.keys().howTo() + "");
        board.part("Anziehen", "„Trage ich“ ersetzt das alte Teil. Alle Tipps rechnen dann mit dem neuen.");
      } else board.part("", "Lies deinen Charakter noch einmal ein, dann rechnen alle Tipps mit der neuen Ausrüstung.");
      board.gap(9);
      board.buttons(List.of(app.settings().mayReadItems() ? new Board.Button("Meine Ausrüstung", Board.Look.SECOND, () -> window.show(GuideWindow.Tab.HERO, "teile"))
          : new Board.Button("Charakter einlesen", Board.Look.SECOND, () -> window.show(GuideWindow.Tab.HERO, GuideWindow.IMPORT))));
      board.endPanel();
    }
    board.gap(5);
  }

  private String stale(int shown) {
    long count = own.shownBefore(level() - GEAR_LASTS);
    if (count == own.shownBefore(level())) return "Stand: Level " + shown;
    return count == 1 ? "1 Teil auf dem Stand von Level " + shown : count + " Teile auf dem Stand von etwa Level " + shown;
  }

  // ---------- Werte aus Path of Building ----------

  private record Line(String name, String text) {}

  /** Eine Zahl und wie sie sich seit dem Einlesen davor geändert hat. */
  private static String amount(Map<String, Integer> now, Map<String, Integer> before, String key, String unit) {
    int change = before.containsKey(key) ? now.get(key) - before.get(key) : 0;
    return whole(now.get(key)) + unit + (change == 0 ? "" : " (" + (change > 0 ? "+" : "−") + whole(Math.abs(change)) + ")");
  }

  private static String whole(int number) {
    return String.format(Locale.GERMANY, "%,d", number);
  }

  private boolean wrongTarget(Map<String, Integer> values) {
    return values.getOrDefault("Gegner", 0) > values.getOrDefault(Belongings.LEVEL, 0) + Advice.LEVELS_FINE;
  }

  private List<Line> valueLines() {
    var now = own.values();
    var before = own.valuesBefore();
    var out = new ArrayList<Line>();
    String damage = now.getOrDefault("CombinedDPS", 0) > 0 ? "CombinedDPS" : "TotalDPS";
    if (now.getOrDefault(damage, 0) > 0 && !wrongTarget(now) && !own.changedGear()) {
      String selected = Snapshot.selected(now);
      out.add(new Line(selected.isEmpty() ? "Schaden" : selected, whole(now.get(damage)) + " pro Sekunde"));
    }
    var names = new LinkedHashMap<String, String>();
    names.put("Life", "Leben");
    names.put("EnergyShield", "Energy Shield");
    names.put("Mana", "Mana");
    names.put("Armour", "Rüstung");
    names.put("Evasion", "Evasion");
    names.forEach((key, name) -> {
      if (now.getOrDefault(key, 0) > 0) out.add(new Line(name, amount(now, before, key, "")));
    });
    if (now.getOrDefault("Spirit", 0) > 0)
      out.add(new Line("Spirit", amount(now, before, "Spirit", "") + (now.containsKey("SpiritUnreserved") ? now.get("SpiritUnreserved") < 0 ? ", " + -now.get("SpiritUnreserved") + " zu wenig" : ", davon " + now.get("SpiritUnreserved") + " frei" : "")));
    for (String[] need : new String[][] {{"Str", "Stärke"}, {"Dex", "Geschick"}, {"Int", "Intelligenz"}}) if (now.containsKey(need[0])) {
      int wanted = now.getOrDefault("Req" + need[0], 0);
      out.add(new Line(need[1], amount(now, before, need[0], "") + (wanted > now.get(need[0]) ? ", gebraucht werden " + wanted : "")));
    }
    return out;
  }

  /** Was Path of Building ausgerechnet hat. Vadem rechnet das nicht nach. */
  private void valuesPage() {
    var before = own.valuesBefore();
    int level = own.values().getOrDefault(Belongings.LEVEL, 0);
    board.heading("Deine Werte");
    board.text("Berechnet von Path of Building auf Level " + level + "." + (before.isEmpty() ? "" : " In Klammern: Unterschied zu Level " + before.get(Belongings.LEVEL) + "."), 13, false, Theme.TEXT);
    board.gap(4);
    if (wrongTarget(own.values())) board.fact("pruefen", "PoB rechnet gegen Level " + own.values().get("Gegner") + ". Für deinen Schaden im Gebiet prüfe den benutzten Skill mit G.", Theme.WARN);
    if (own.changedGear()) board.fact("pruefen", "Der aktuelle Stand passt nicht sicher zur letzten Rechnung. Die Zahlen zeigen den PoB-Stand. Aktualisiere und speichere den Build in PoB, dann lies ihn erneut ein.", Theme.WARN);
    for (var line : valueLines()) board.part(line.name(), line.text());
    if (!own.changedGear() && !wrongTarget(own.values()) && own.values().keySet().stream().anyMatch(k -> k.startsWith("DPS:"))) {
      board.heading("Anteile aus PoB · Full DPS");
      own.values().forEach((key, dps) -> {
        if (key.startsWith("DPS:")) board.part(key.substring(4), whole(dps) + " pro Sekunde");
      });
      board.text("PoB zählt hier nur ausgewählte Beiträge. Den Hauptskill nicht noch einmal dazurechnen.", 12.5, false, Theme.SOFT);
    }
    board.gap(3);
    board.text((wrongTarget(own.values()) ? "Schaden für dieses Gegnerlevel ausgeblendet." : "PoB berechnet den gewählten Skill mit deinen Einstellungen. Wie oft du den Boss triffst, weiß Vadem nicht.") + (level() > level ? " Du bist jetzt Level " + level() + ", für aktuelle Zahlen neu einlesen." : ""), 12.5, false, Theme.SOFT);
    resistances();
    board.gap(6);
    board.buttons(List.of(new Board.Button("Charakter einlesen", Board.Look.SECOND, () -> window.show(GuideWindow.Tab.HERO, GuideWindow.IMPORT))));
  }

  private void link(String page, String title, String sub) {
    String icon = switch (page) {
      case "teile" -> "brust";
      case "werte" -> "leben";
      case "skills" -> "skill-gem";
      case "baum" -> "attribute";
      case "boni" -> "questgegenstand";
      default -> "juwel";
    };
    board.card(new Board.Card(icon, title, sub, "", "", Theme.GOLD), false, () -> window.show(GuideWindow.Tab.HERO, page));
    board.gap(5);
  }

  // ---------- Passivbaum ----------

  private void treePage() {
    var build = app.build();
    board.heading("Passivbaum");
    if (app.progress().arePointsUnclear()) {
      board.notice("Wie viele Punkte frei sind, ist unklar: Vadem hat nicht jeden Aufstieg gesehen. Im Spiel zeigt es Taste P. Nach dem Einlesen zählt Vadem wieder genau.", Theme.TEXT,
          List.of(new Board.Button("Alle verteilt", Board.Look.SECOND, window.then(() -> app.remember("verteilt"))), new Board.Button("Charakter einlesen", Board.Look.SECOND, () -> window.show(GuideWindow.Tab.HERO, GuideWindow.IMPORT))));
      board.gap(4);
    }
    if (build == null) {
      noBuild();
      return;
    }
    var target = BuildAnalysis.Plan.of(app, build);
    BuildPage.progress(board, target);
    board.link("Gesamten Baum ansehen", () -> window.show(GuideWindow.Tab.HERO, BuildPage.TREE));
    var planned = target.current();
    var owned = app.progress().passives();
    var tree = app.tree();
    var paths = tree.paths(owned, planned, Integer.MAX_VALUE);
    if (paths.isEmpty()) {
      board.text(planned.isEmpty() ? target.goal().isEmpty() ? "In diesem Build steht kein Passivbaum." : "Für dieses Level sind keine Punkte vorgegeben."
          : owned.containsAll(planned) ? "Für diese Stufe sind alle Punkte verteilt." : "Kein durchgehender Weg zu den offenen Punkten. Prüfe Klasse und Build-Stufe.", 13, false, Theme.TEXT);
      return;
    }
    var path = paths.stream().filter(p -> p.getLast().id().equals(own.goal())).findFirst().orElse(paths.getFirst());
    var goal = path.getLast();
    int free = app.progress().pointsToSpend();
    board.text("Als Nächstes: " + goal.name(), 13.5, true, Theme.TEXT);
    board.text((path.size() == 1 ? "Direkt neben deinen Punkten." : "Bis zu diesem Knoten noch " + path.size() + " Punkte.") + (free > 0 ? " " + free + " frei." : ""), 12.5, false, Theme.SOFT);
    board.gap(6);
    var view = new TreeView(tree, owned, planned, path, own::setGoal);
    board.picture(TreeView.HEIGHT, view);
    board.part("Bringt", goal.stats());
    board.part("Finden", view.directions());
    var sets = path.stream().filter(n -> planned.contains(n.id())).map(n -> build.setOf(n.id(), level())).distinct().toList();
    if (sets.size() == 1 && sets.getFirst() > 0) board.part("Waffensatz", "Im Build gilt das nur für Waffensatz " + sets.getFirst() + ". Nimm dafür die Punkte, die das Spiel eigens für einen Waffensatz gibt.");
    else if (build.setOf(goal.id(), level()) > 0) board.part("Waffensatz", "Im Build gilt „" + goal.name() + "“ nur für Waffensatz " + build.setOf(goal.id(), level()) + ".");
    pathParts(path);
    if (path.stream().anyMatch(n -> n.name().equals("Attribute")))
      board.part("Attribute", "Zur Wahl stehen Strength (Stärke), Dexterity (Geschick) und Intelligence (Intelligenz). Nimm, was deinen Skills oder deiner Waffe fehlt.");
    // Was erst eine spätere Stufe des Builds vorsieht, ist kein Fehler.
    var extra = owned.stream().filter(id -> !planned.contains(id) && tree.node(id) != null && build.passives().stream().noneMatch(e -> e.id().equals(id) && e.from() > level())).map(id -> tree.node(id).name()).distinct().toList();
    if (!extra.isEmpty()) {
      board.gap(6);
      board.text("Nicht aus deinem Build: " + String.join(", ", extra) + ". Zurücknehmen geht beim Hooded One in der Stadt, gegen Gold.", 12.5, false, Theme.SOFT);
      window.more("Vom Build abweichen");
    }
    var others = paths.stream().filter(p -> p != path).limit(MOST_GOALS).toList();
    if (others.isEmpty()) return;
    board.heading("Anderes Ziel wählen");
    for (var other : others) {
      board.card(new Board.Card(other.getLast().name(), other.size() + (other.size() == 1 ? " Punkt" : " Punkte"), Theme.GOLD), false, () -> own.setGoal(other.getLast().id()));
      board.gap(4);
    }
  }

  /** Die Punkte des Wegs vor dem Ziel. Gleiche hintereinander stehen in einer Zeile. */
  private void pathParts(List<Tree.Node> path) {
    int last = path.size() - 1;
    for (int from = 0, to; from < last; from = to) {
      var node = path.get(from);
      to = from + 1;
      while (to < last && path.get(to).name().equals(node.name()) && path.get(to).stats().equals(node.stats())) to++;
      board.part(to == from + 1 ? "Punkt " + to : (from + 1) + " bis " + to, node.name() + ": " + node.stats());
    }
  }

  // ---------- Skills ----------

  private void skillsPage() {
    if (!own.skillLevels().isEmpty()) {
      board.heading("Beim letzten Einlesen");
      own.skillLevels().forEach((name, gem) -> {
        var links = own.skills().getOrDefault(name, List.of());
        board.point(name + " · Stufe " + gem, links.isEmpty() ? "Keine aktiven Supports eingelesen." : String.join(", ", links));
      });
    }
    app.advice().conflicts().forEach((name, issues) -> issues.forEach(issue -> board.part(name, issue)));
    var tactics = app.gems().rules.tactics(own.skills());
    if (!tactics.isEmpty()) {
      board.heading("Am Einzelziel testen");
      for (String tip : tactics) board.part("", tip);
    }
    var step = app.advice().leitisStep();
    boolean wantsFive = own.skillLevels().getOrDefault("Armour Piercing Rounds", 5) < 5
        || app.build() != null && app.build().skills().stream().anyMatch(s -> s.isFor(level()) && app.gems().tier(s.id()) == 5
            && app.gems().type(s.id()).equals("Skill") && !own.skills().containsKey(app.gems().name(s.id())));
    if (step != null && app.route().act() == 1 && level() >= 14 && wantsFive) {
      board.heading("Uncut Skill Gem · Stufe 5");
      board.part("", app.advice().leitis(step));
      boolean done = app.progress().isTicked(step);
      if (done || !app.advice().waitingForLeitis(step)) board.link(done ? "Abholung zurücknehmen" : "Bei Leitis abgeholt", () -> window.forHero(() -> {
        app.remember((done ? "offen " : "haken ") + step.key());
        app.refresh();
      }));
      window.askWhoPlays();
    }
    var build = app.build();
    if (build == null) {
      board.heading("Skills");
      noBuild();
      return;
    }
    if (!app.builds().fits(build)) return;
    if (!own.skills().isEmpty()) {
      ownSkills(build);
      return;
    }
    var changes = build.changes(own.skillsSeen(), level());
    board.heading("Skills für Level " + level());
    for (var skill : build.skills()) {
      if (!skill.isFor(level())) continue;
      var change = changes.stream().filter(c -> c.id().equals(skill.id())).findFirst().orElse(null);
      var parts = new ArrayList<String>();
      if (change != null && change.isNew()) parts.add(origin(skill.id()));
      parts.add(supports(skill.supports().stream().filter(s -> s.isFor(level())).map(Build.Entry::id).toList(), "Support Gems: ", Math.max(app.progress().zoneLevel, level())));
      if (change != null && !change.less().isEmpty()) parts.add("Nimm heraus: " + names(change.less()) + ".");
      board.point(app.gems().name(skill.id()) + (change == null ? "" : change.isNew() ? app.advice().later(app.gems().name(skill.id())) ? " (später)" : " (neu)" : " (geändert)"), note(skill) + String.join(" ", parts));
    }
    for (var change : changes) if (change.isGone()) board.point(app.gems().name(change.id()) + " (fällt weg)", "Nicht mehr nötig.");
    if (!changes.isEmpty()) {
      board.gap(9);
      board.buttons(List.of(new Board.Button("Habe ich umgestellt", Board.Look.MAIN, () -> own.seeSkills(app.advice().gaps()))));
      permanent(changes.stream().filter(Build.Change::isNew).map(Build.Change::id).toList());
      gemSources(changes.stream().filter(c -> !c.isGone()).flatMap(c -> c.isNew() ? Stream.of(c.id()) : c.more().stream()).toList());
    }
    comingSkills(build);
  }

  /** Die eigenen Skills sind bekannt: bei jedem steht, ob er zum Build passt oder was noch fehlt. */
  private void ownSkills(Build build) {
    var gaps = app.advice().gaps();
    var planned = build.skills().stream().filter(s -> s.isFor(level())).toList();
    var names = planned.stream().map(s -> app.gems().name(s.id())).distinct().toList();
    board.heading("Skills für Level " + level());
    for (String name : names) {
      var gap = gaps.stream().filter(g -> g.skill().equals(name)).findFirst().orElse(null);
      var plan = planned.stream().filter(s -> app.gems().name(s.id()).equals(name)).findFirst().orElseThrow();
      String note = note(plan);
      if (gap == null) board.point(name, note + "Passt zu deinem Build.");
      else if (gap.isNew()) board.point(name + (app.advice().needsFive(name) ? " (im Build vorgesehen)" : " (fehlt dir)"), note + origin(plan.id()) + (gap.planned().isEmpty() ? "" : " Support Gems dazu: " + String.join(", ", gap.planned()) + "."));
      else board.point(name, note + "Es fehlt: " + String.join(", ", gap.more()) + "." + (gap.less().isEmpty() ? "" : " Raus kann: " + String.join(", ", gap.less()) + "."));
    }
    var extra = own.skills().keySet().stream().filter(n -> !names.contains(n)).toList();
    if (!extra.isEmpty()) {
      board.gap(7);
      board.text("Nicht aus deinem Build: " + String.join(", ", extra) + ".", 12.5, false, Theme.SOFT);
      window.more("Vom Build abweichen");
    }
    if (!gaps.isEmpty()) {
      board.gap(9);
      board.buttons(List.of(new Board.Button("Habe ich umgestellt", Board.Look.MAIN, () -> own.seeSkills(app.advice().gaps()))));
      permanent(planned.stream().map(Build.Entry::id).filter(id -> gaps.stream().anyMatch(g -> g.isNew() && g.skill().equals(app.gems().name(id)))).toList());
      gemSources(gaps.stream().flatMap(g -> planned.stream().filter(s -> app.gems().name(s.id()).equals(g.skill())).flatMap(s ->
          g.isNew() ? Stream.of(s.id()) : s.supports().stream().map(Build.Entry::id).filter(id -> g.more().contains(app.gems().name(id))))).toList());
    }
    comingSkills(build);
  }

  /**
   * Neue Skills, die dauerhaft laufen. Ihr Gem fällt am Anfang selten, deshalb steht da, wo es sicher eins gibt. Level, Attribute,
   * freier Spirit und das Einschalten sind verschiedene Dinge, und Vadem kennt davon nur das Level.
   */
  private void permanent(List<String> ids) {
    var spirits = ids.stream().filter(i -> app.gems().type(i).equals("Spirit")).distinct().toList();
    String together = spirits.isEmpty() ? "" : app.advice().spiritTogether();
    if (!together.isEmpty()) {
      board.heading("Spirit für alle zusammen");
      board.text(together, 13, false, Theme.TEXT);
    }
    for (String id : spirits) {
      var needs = app.gems().needs(id);
      String name = app.gems().name(id);
      board.heading(name + (needs == null ? "" : " · ab Level " + needs.level()));
      String from = app.advice().whereFrom(id);
      board.text(from.isEmpty() ? "Dafür brauchst du einen " + (spirits.getFirst().equals(id) ? "" : "weiteren ") + "Uncut Spirit Gem ab Level " + app.gems().tier(id) + ". Er fällt zufällig von Gegnern." : from, 13, false, Theme.TEXT);
      var source = app.advice().source(id);
      var buttons = new ArrayList<Board.Button>();
      if (source != null && !from.isEmpty() && !app.progress().isDone(source) && !app.route().unclearBonuses().contains(source)) buttons.add(steps.pursue(source));
      if (needs != null) buttons.add(new Board.Button(window.isUnfolded(name) ? "Weniger" : "Mehr dazu", Board.Look.SECOND, window.unfold(name)));
      board.gap(7);
      if (!buttons.isEmpty()) board.buttons(buttons);
      if (needs == null || !window.isUnfolded(name)) continue;
      board.point("Level", "Die erste Stufe verlangt Level " + needs.level() + "." + (own.level() == 0 ? "" : " Du bist Level " + own.level() + "."));
      if (!needs.attributes().isEmpty()) board.point("Attribute", inGerman(needs.attributes()) + ". Wie viel du hast, zeigt im Spiel die Taste C.");
      if (!needs.weapon().isEmpty()) board.point("Waffe", weapon(needs.weapon()));
      board.point("Freier Spirit", needs.spirit() + " müssen frei sein. Wie viel frei ist, zeigt das Skillfenster.");
      board.point("Einschalten", "Rechtsklick auf den Uncut Spirit Gem, " + name + " auswählen, einsetzen und im Skillfenster einschalten.");
      board.point("Andere Wege", "Jeder Uncut Spirit Gem ab Level " + app.gems().tier(id) + " passt.");
    }
  }

  /** Womit ein Skill nur geht. Die Arten heißen wie im Spiel, damit man sie dort wiederfindet. */
  static String weapon(String kind) {
    return switch (kind) {
      case "Martial Weapon" -> "Er braucht eine Angriffswaffe, im Spiel „Martial Weapon“. Das sind zum Beispiel Crossbow, Bow und Mace. Wand, Staff und Sceptre zählen nicht.";
      case "Melee Martial Weapon" -> "Er braucht eine Waffe für den Nahkampf, im Spiel „Melee Martial Weapon“. Bow, Crossbow, Wand, Staff und Sceptre zählen nicht.";
      default -> "Er geht nur mit " + kind.replaceFirst(", ([^,]+)$", " oder $1") + ". Ohne wirkt er nicht.";
    };
  }

  private static String inGerman(String attributes) {
    return attributes.replace("Str", "Stärke").replace("Dex", "Geschick").replace("Int", "Intelligenz").replace(", ", " und ");
  }

  private void comingSkills(Build build) {
    int next = build.nextChange(level());
    if (next == 0) return;
    board.heading("Das kommt ab Level " + next);
    for (var change : build.changes(level(), next)) {
      String name = app.gems().name(change.id());
      if (change.isGone()) board.point(name + " (fällt weg)", "Dann nicht mehr nötig.");
      else board.point(name + (change.isNew() ? " (neu)" : ""), (change.more().isEmpty() ? "" : supports(change.more(), change.isNew() ? "Support Gems: " : "Neue Support Gems: ", next))
          + (change.less().isEmpty() ? "" : " Dafür heraus: " + names(change.less()) + "."));
    }
  }

  /** Was der Build selbst zu diesem Skill schreibt, in einer eigenen Zeile. */
  private static String note(Build.Entry skill) {
    return skill.text().isEmpty() ? "" : skill.text() + "\n";
  }

  private String names(List<String> ids) {
    return ids.stream().map(app.gems()::name).collect(Collectors.joining(", "));
  }

  private String origin(String id) {
    int gemLevel = app.gems().tier(id);
    var advice = app.advice();
    String name = app.gems().name(id);
    if (advice.later(name)) return "Später im Questverlauf. Nur wenn du schon einen Uncut Skill Gem ab Stufe 5 besitzt, kannst du ihn jetzt dafür nutzen.";
    return (advice.needsFive(name) ? "Hast du eine freie Gemme? Dann " : "") + "Rechtsklick auf einen Uncut " + app.gems().type(id) + " Gem" + (gemLevel > 0 ? " mit Level " + gemLevel + " oder höher" : "") + ", dann " + app.gems().name(id) + " auswählen.";
  }

  /** Support Gems einer hohen Stufe fallen erst in späteren Gebieten. Das steht dann dabei, damit niemand danach sucht. */
  private String supports(List<String> ids, String start, int zone) {
    var now = ids.stream().filter(id -> app.tiers().supportLevel(app.gems().tier(id)) <= zone).toList();
    var out = new ArrayList<String>();
    if (!now.isEmpty()) out.add(start + names(now) + ".");
    for (String id : ids) {
      int from = app.tiers().supportLevel(app.gems().tier(id));
      if (from > zone) out.add(app.gems().name(id) + " gibt es erst in Gebieten ab Level " + from + ".");
    }
    return out.isEmpty() ? "Ohne Support Gems." : String.join(" ", out);
  }

  /** Offene Schritte in der Nähe, die sicher eins der gesuchten Gems geben: die richtige Sorte und hoch genug. Fehlt ein Skill noch ganz, geht es erst um ihn und nicht um seine Support Gems. */
  private void gemSources(List<String> wanted) {
    if (wanted.isEmpty()) return;
    var route = app.route();
    var found = app.guide().sections().stream().filter(s -> s.act() == route.act() && app.progress().wasVisited(s.id())).flatMap(s -> s.steps().stream())
        .filter(s -> !s.key().equals(Advice.LEITIS) && !s.isStory() && app.progress().isOpen(s) && wanted.stream().anyMatch(id -> s.givesGem(app.gems().type(id), app.gems().tier(id)))).distinct().limit(MOST_SOURCES).toList();
    board.heading("Fundorte für Gems");
    board.text("Uncut Gems lassen alle Gegner fallen. Je höher das Gebiet, desto höher ihr Level." + (found.isEmpty() ? "" : " Sicher gibt es welche hier:"), 13, false, Theme.TEXT);
    board.gap(5);
    steps.rows(found, true);
  }

  // ---------- Ausrüstung ----------

  private void gearPage() {
    board.heading("Ausrüstung");
    window.sizeLink();
    boolean canCopy = app.settings().mayReadItems();
    var worn = Stream.of(GearCheck.Place.values()).filter(p -> own.worn(p) != null && app.gearCheck().bases().of(own.worn(p)) != null).toList();
    if (own.canUndoCapture() && app.canAssignCopy() && !app.session().roster().isOpen()) {
      var owner = app.hero();
      int changes = app.session().characterChanges();
      board.link("Letzte Erfassung zurücknehmen", window.then(() -> {
        app.tick();
        if (app.hero() != owner || app.session().characterChanges() != changes || !app.canAssignCopy()) return;
        if (own.undoCapture()) app.messages().done("Erfassung zurückgenommen. Spätere Änderungen bleiben erhalten.");
        else app.messages().hint("Rücknahme nicht möglich. Prüfe die Hände, den Gürtel und die Speicherhinweise.");
      }));
    }
    if (!canCopy && own.takenAt() == 0 && worn.isEmpty()) {
      gearQuestion();
      board.link("Charakter einlesen", () -> window.show(GuideWindow.Tab.HERO, GuideWindow.IMPORT));
      return;
    }
    if (canCopy) {
      board.link("Mehrere Teile erfassen", window::startCapture);
      window.askWhoPlays();
      if (worn.isEmpty()) copyHelp();
    }
    var missing = app.advice().missing();
    var bare = app.advice().barePlaces();
    int charms = own.charmLimit();
    var slots = Stream.of(GearCheck.Place.values()).filter(p -> worn.contains(p) || bare.contains(p) || missing.contains(p)
        || GearCheck.Place.CHARMS.contains(p) && GearCheck.Place.CHARMS.indexOf(p) < charms
        || p.isOffhand() && own.isBare(p) && own.worn(p.otherHand()) != null && own.leavesHandFree(own.worn(p.otherHand()))).toList();
    board.text("Wähle einen Platz für den Vergleich.", 13, false, Theme.TEXT);
    board.gap(5);
    board.slots(slots.stream().map(this::slot).toList());
    var selected = slots.stream().filter(p -> window.isOpen(p.name())).findFirst().orElse(null);
    var preferred = app.advice().weaponChoice().place();
    if (selected == null && preferred != null && worn.contains(preferred)) wornCard(preferred);
    else if (selected != null) {
      if (worn.contains(selected)) wornCard(selected);
      else emptyCard(selected);
    }
    window.foundItems();
    if (!own.skills().isEmpty()) {
      var gaps = app.advice().gaps().stream().filter(g -> !g.isNew() || !app.advice().later(g.skill())).toList();
      var issues = app.advice().conflicts();
      board.heading("Skills und Waffen");
      if (!gaps.isEmpty()) board.part("Im Build", "Prüfe " + String.join(", ", gaps.stream().map(Advice.Gap::skill).toList()) + " und die zugehörigen Support Gems.");
      if (!issues.isEmpty()) {
        var first = issues.entrySet().iterator().next();
        board.fact("pruefen", first.getKey() + " · " + first.getValue().getFirst(), Theme.WARN);
      }
      board.link(app.gems().rules.tactics(own.skills()).isEmpty() ? "Deine Skills ansehen" : "Was am Einzelziel hilft", () -> window.show(GuideWindow.Tab.HERO, "skills"));
    }
    if (!worn.isEmpty()) resistances();
    board.heading("Ziele für neue Funde");
    var build = app.build();
    var wishes = build == null ? List.<Build.Entry>of() : build.gear().stream().filter(g -> g.isFor(level()) && !g.text().isEmpty()).toList();
    if (!wishes.isEmpty()) section("wünsche", "Wünsche aus deinem Build", () -> {
      for (var slot : wishes) board.part(slotName(slot.id()), slot.text());
    });
    section("achten", "Worauf es ankommt", this::shoppingRules);
    window.searchLink();
    board.heading("Ausrüstung aktualisieren");
    board.link("Alles auf einmal einlesen", () -> window.show(GuideWindow.Tab.HERO, GuideWindow.IMPORT));
    if (!canCopy) section("kopieren", "Einzelne Teile aus dem Spiel kopieren", this::gearQuestion);
    else if (!worn.isEmpty()) copyHelp();
  }

  private void copyHelp() {
    board.text(app.keys().howTo(), 13, false, Theme.TEXT);
    String trouble = app.keys().trouble("gegenstand");
    if (!trouble.isEmpty()) {
      board.gap(4);
      board.notice(trouble, Theme.WARN, List.of(new Board.Button("Taste wählen", Board.Look.MAIN, window::openSettings)));
    }
    board.gap(3);
  }

  /** Alles, was dem Charakter fehlt, in einem Text für das Suchfeld beim Händler. */
  private void searchPage() {
    board.heading("Suchtext für den Händler");
    board.text("Kopieren, beim Händler unten ins Suchfeld klicken, Strg+V. Umrandet wird alles, was wenigstens eins davon hat.", 13, false, Theme.TEXT);
    board.gap(6);
    var wishes = app.advice().wishes();
    for (var wish : wishes) {
      board.toggle(wish.name(), !unwanted.contains(wish.name()), window.then(() -> {
        if (!unwanted.remove(wish.name())) unwanted.add(wish.name());
      }));
      board.gap(3);
    }
    String text = Advice.search(wishes.stream().filter(w -> !unwanted.contains(w.name())).toList());
    if (text.isEmpty()) return;
    board.gap(3);
    board.text(text, 12, false, Theme.SOFT);
    board.gap(6);
    board.buttons(List.of(new Board.Button("Kopieren", Board.Look.MAIN, () -> app.copySearch(text))));
  }

  private void section(String key, String title, Runnable body) {
    boolean open = window.isOpen(key);
    board.card(new Board.Card(title, "", Theme.GOLD), open, () -> window.toggle(key));
    if (open) {
      body.run();
      board.endPanel();
    }
    board.gap(5);
  }

  private void gearQuestion() {
    board.text("Vadem prüft, ob deine Ausrüstung zu deinem Level passt, was besser wäre und woher du es bekommst.", 13, false, Theme.TEXT);
    board.part("Ablauf", app.keys().howTo() + " Nur bei diesem Tastendruck sieht Vadem einmal in die Zwischenablage.");
    board.part("Speichern", "Vadem speichert nur bestätigte Teile auf deinem PC. Das letzte Teil und bis zu drei markierte Funde bleiben für diese Sitzung sichtbar. Beim Figurenwechsel wird die Liste geleert.");
    board.gap(8);
    board.buttons(List.of(new Board.Button("Einschalten", Board.Look.MAIN, () -> app.allowItems(true))));
  }

  private Board.Slot slot(GearCheck.Place place) {
    Item item = own.worn(place);
    var base = item == null ? null : app.gearCheck().bases().of(item);
    var result = base == null ? null : app.gearCheck().check(item, base, own.level());
    String status = result == null ? own.isBare(place) ? "Leer" : "Unbekannt" : switch (result.verdict()) {
      case GOOD -> "Gut";
      case CHECK -> "Prüfen";
      case BAD -> "Schwach";
    };
    Color tone = result == null ? own.isBare(place) ? Theme.GOLD : Theme.SOFT : color(result.verdict());
    return new Board.Slot(item == null ? "" : item.name(), place.icon, place.title, status, tone,
        window.isOpen(place.name()), () -> window.toggle(place.name()));
  }

  private void emptyCard(GearCheck.Place place) {
    boolean empty = own.isBare(place);
    board.part(place.title, empty ? "Du hast diesen Platz als leer bestätigt." : "Für diesen Platz fehlt der Vergleich. Zeige das getragene Teil oder bestätige, dass der Platz leer ist.");
    if (empty) {
      String aim = switch (place) {
        case WEAPON -> own.weapon().isEmpty() ? "Prüfe mit G, welche Waffe der Hauptskill braucht." : app.tiers().weapon(own.weapon(), level());
        case OFFHAND -> "Prüfe, was zur Hauptwaffe passt. Zum Bogen passt ein Köcher, für eine freie Hand kommt ein Schild infrage.";
        case BOOTS -> app.tiers().boots(level());
        case LIFE_FLASK, MANA_FLASK -> app.tiers().flask(level());
        case CHARM, CHARM2, CHARM3, CHARM4, CHARM5, CHARM6 -> "Prüfe die Charm-Plätze am Gürtel. Ein passender Charm schützt bei bestimmten Zuständen.";
        default -> "Prüfe zuerst Beute und Truhe auf Leben und Resistenzen. " + app.tiers().act(app.route().act()).resistance();
      };
      board.part("Gesucht", aim);
    }
    if (app.settings().mayReadItems()) board.part("", app.keys().howTo() + " Danach „Trage ich“ wählen.");
    board.link(empty ? "Wieder als unbekannt markieren" : "Hier trage ich nichts", () -> window.forHero(() -> {
      if (empty) own.wear(place, null);
      else {
        var parts = java.util.Collections.<GearCheck.Place, Item>singletonMap(place, null);
        if (own.plan(parts).conflicts().isEmpty()) own.wearAll(parts);
        else {
          app.messages().hint("Prüfe die betroffenen Plätze unter „Mehrere Teile erfassen“.");
          app.refresh();
        }
      }
    }));
    window.askWhoPlays();
  }

  private void wornCard(GearCheck.Place place) {
    var item = own.worn(place);
    var base = app.gearCheck().bases().of(item);
    var result = app.gearCheck().check(item, base, own.level());
    boolean open = window.isOpen(place.name());
    var reference = place.isWeapon() && !item.isUnidentified() && item.damage() > 0 && own.level() > 0
        && !List.of("Sceptre", "Staff", "Wand").contains(base.kind()) ? app.gearCheck().bases().best(base, own.level()) : null;
    String detail = reference == null ? result.summary() : switch (result.verdict()) {
      case GOOD -> "Für dein Level gut";
      case CHECK -> "Beim nächsten Fund vergleichen";
      case BAD -> "Schwach für dein Level";
    };
    String name = place.title + (item.name().contains(base.name()) ? "" : " · " + base.name());
    board.card(new Board.Card(place.icon, item.name(), name + " · " + detail, "", sign(result.verdict()), color(result.verdict())), open, () -> window.toggle(place.name()));
    if (reference != null) {
      double max = Math.max(item.damage(), reference.value());
      board.gap(6);
      board.weaponBar("Deine Waffe", item.damage(), max, color(result.verdict()));
      board.weaponBar(reference.name() + " ohne Zusätze", reference.value(), max, Theme.SOFT);
      board.text("Waffen-DPS vergleichen nur die Waffen. Die zweite Zahl gilt für den stärksten Grundtyp dieser Art bis Level " + own.level() + ". Mit G siehst du den Schaden deines Skills. Vergleiche dort denselben Skill vor und nach dem Tausch.", 12.5, false, Theme.SOFT);
    }
    if (open) {
      String suggestion = app.advice().recommendation(place, item, result);
      if (!suggestion.isEmpty()) board.part("Tausch", suggestion);
      String quality = app.advice().armourQuality(place, item);
      if (!quality.isEmpty()) board.part("Qualität", quality);
      if (place.isWeapon() && result.verdict() == GearCheck.Verdict.GOOD)
        for (String way : app.advice().upgrades(item, base, false)) board.part("", way);
      for (var finding : result.findings()) {
        if (reference != null && finding.icon().equals("schaden")) continue;
        board.fact(finding.icon(), finding.text(), finding.verdict() == GearCheck.Verdict.BAD ? Theme.WARN : Theme.TEXT);
      }
      board.gap(9);
      board.buttons(List.of(new Board.Button("Trage ich nicht mehr", Board.Look.SECOND, () -> window.forHero(() -> {
        if (own.plan(java.util.Collections.singletonMap(place, null)).conflicts().isEmpty()) own.wear(place, null);
        else {
          app.messages().hint("Prüfe die betroffenen Plätze unter „Mehrere Teile erfassen“.");
          app.refresh();
        }
      }))));
      window.askWhoPlays();
      board.endPanel();
    }
    board.gap(4);
  }

  private void resistances() {
    board.heading("Deine Resistenzen");
    if (!app.advice().hasAnyPiece()) {
      board.text("Noch unbekannt, bis Vadem Rüstung oder Schmuck kennt. Im Spiel zeigt sie Taste C.", 13, false, Theme.TEXT);
      return;
    }
    var values = new ArrayList<Board.Value>();
    for (String[] element : GearCheck.ELEMENTS) if (!element[1].equals("Chaos")) {
      int value = app.advice().resistance(element);
      // Mehr zählt das Spiel nicht, und an der Grenze ist jede größere Zahl nur geraten.
      boolean full = value >= Advice.MOST_RESISTANCE;
      values.add(new Board.Value(element[2], full ? "voll, " + Advice.MOST_RESISTANCE + " %" : "etwa " + value + " %", element[1], full ? Theme.GOOD : Theme.TEXT));
    }
    board.values(values);
    board.gap(2);
    board.text(own.rest("Fire") == null ? "Geschätzt aus gezeigten Teilen, Passivbaum und Boni. Den genauen Wert zeigt Taste C."
        : "Berechnet aus dem letzten Einlesen und allem, was sich seitdem geändert hat.", 12.5, false, Theme.SOFT);
  }

  /** Was ein Teil auf diesem Level können sollte. */
  private void shoppingRules() {
    var tiers = app.tiers();
    var act = tiers.act(app.route().act());
    var kind = app.advice().weaponKind();
    if (!kind.isEmpty()) {
      board.gap(5);
      board.stepper("Deine Waffe", kind, () -> own.changeWeapon(-1, kind), () -> own.changeWeapon(1, kind));
      board.part("Waffe", "Bei Angriffen zählt der Schaden pro Sekunde, bei Zaubern „+ Level aller Skills“ und Zauberschaden. " + tiers.weapon(kind, level()));
    }
    board.part("Flaschen", tiers.flask(level()));
    board.part("Stiefel", tiers.boots(level()));
    board.part("Resistenz", act.resistance());
    board.part("Sonst", "Leben auf jedem Teil, dazu Resistenz gegen Feuer, Kälte und Blitz.");
    board.part("Händler", act.smith() + " für Waffen und Rüstung, " + act.mage() + " für Flaschen und Schmuck. Beide haben nach jedem Levelaufstieg neue Ware.");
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

  static String sign(GearCheck.Verdict verdict) {
    return switch (verdict) {
      case GOOD -> "gut";
      case CHECK -> "besser";
      case BAD -> "schlecht";
    };
  }

  static Color color(GearCheck.Verdict verdict) {
    return switch (verdict) {
      case GOOD -> Theme.GOOD;
      case CHECK -> Theme.GOLD;
      case BAD -> Theme.WARN;
    };
  }

  // ---------- Boni ----------

  /** Boni aus Gebieten, die schon dran waren, und alle geholten. */
  private List<Guide.Step> due() {
    var progress = app.progress();
    return app.route().bonuses().stream().filter(s -> progress.isDone(s) || progress.wasVisited(app.guide().placeOf(s).id()) || app.guide().placeOf(s).index() <= progress.reached()).toList();
  }

  private List<Guide.Step> unclearBonuses(List<Guide.Step> due) {
    var unclear = new ArrayList<>(app.route().unclearBonuses());
    for (var step : due) if (step.isBench() && !app.progress().isDone(step) && !app.progress().isDenied(step) && !unclear.contains(step)) unclear.add(step);
    return unclear;
  }

  private void bonusPage() {
    var due = due();
    var got = due.stream().filter(app.progress()::isDone).toList();
    var unclear = unclearBonuses(due);
    var open = due.stream().filter(s -> !app.progress().isDone(s) && !unclear.contains(s)).toList();
    board.heading("Dauerhafte Boni");
    board.text(unclear.isEmpty() ? got.size() + " von " + due.size() + " bis hierher geholt."
        : "Bis hierher " + got.size() + " bestätigt. Bei " + unclear.size() + " weiß Vadem nicht, ob du sie hast." + (open.isEmpty() ? "" : " " + open.size() + (open.size() == 1 ? " ist noch offen." : " sind noch offen.")), 13, false, Theme.TEXT);
    board.bar(got.size(), due.size());
    board.text("„Verfolgen“ in der aufgeklappten Zeile führt dich hin.", 12.5, false, Theme.SOFT);
    if (!unclear.isEmpty()) {
      board.heading("Hast du die schon?");
      board.text("Das Spiel hat diese Boni nicht bestätigt. Prüfe sie, bevor du zurückläufst.", 12.5, false, Theme.SOFT);
      if (!app.route().earlierBonuses().isEmpty()) {
        board.text("Was dein Charakter vorher gemacht hat, steht nicht im Log.", 12.5, false, Theme.SOFT);
        board.gap(3);
      }
      boolean ring = unclear.stream().anyMatch(s -> !s.marks().isEmpty());
      boolean map = unclear.stream().anyMatch(s -> s.marks().isEmpty() && s.get("nachsehen").isEmpty() && !app.progress().isUndecided(s));
      int books = app.progress().undecidedBooks();
      if (books > 0) {
        board.text(books == 1 ? "Ein Buch mit 2 Punkten hast du nicht am Fundort gelesen. Welches es war, erkennst du an den Hinweisen in den Zeilen."
            : books + " Bücher mit je 2 Punkten hast du nicht am Fundort gelesen. Welche es waren, erkennst du an den Hinweisen in den Zeilen.", 12.5, false, Theme.SOFT);
        board.gap(3);
      }
      if (ring || map) board.text("Nachsehen:", 12.5, false, Theme.SOFT);
      if (ring) board.part("Ring", Route.IN_RING + "Die Maus darauf zeigt den Namen.");
      if (map) board.part(ring ? "Punkte" : "Karte", (ring ? "Punkte im Passivbaum haben dort kein Symbol. " : "") + Route.ON_MAP + "Ist es grau, hast du ihn.");
      board.gap(3);
      board.link("Stattdessen den Charakter einlesen", () -> window.show(GuideWindow.Tab.HERO, GuideWindow.IMPORT));
      board.gap(5);
      bonusRows(unclear);
      if (unclear.size() > 1) {
        board.gap(3);
        board.buttons(List.of(new Board.Button("Ich habe alle " + unclear.size(), Board.Look.SECOND, window.then(() -> unclear.forEach(s -> app.remember(s.isBench() ? "werkbank" : "haken " + s.key()))))));
        board.gap(3);
      }
    }
    int strange = app.progress().strangeBooks();
    if (strange > 0) board.text("Dazu " + (strange == 1 ? "ein Buch" : strange + " Bücher") + " mit 2 Punkten aus unbekannter Quelle.", 12.5, false, Theme.SOFT);
    if (!open.isEmpty()) {
      board.heading("Fehlt noch");
      board.text("Alle lassen sich nachholen, auch aus früheren Akten.", 12.5, false, Theme.SOFT);
      board.gap(5);
      bonusRows(open);
    }
    if (!got.isEmpty()) {
      board.heading("Hast du");
      board.text("Vom Spiel gemeldet oder von dir abgehakt.", 12.5, false, Theme.SOFT);
      board.gap(5);
      bonusRows(got);
    }
    var later = app.route().bonuses().stream().filter(s -> !due.contains(s)).toList();
    if (later.isEmpty()) return;
    boolean unfolded = window.isUnfolded(LATER);
    board.link("Spätere Gebiete: " + later.size() + (unfolded ? " ausblenden" : ""), window.unfold(LATER));
    if (!unfolded) return;
    board.gap(4);
    bonusRows(later);
  }

  private void bonusRows(List<Guide.Step> list) {
    var unclear = app.route().unclearBonuses();
    for (var step : list) {
      boolean open = window.isOpen(step.key());
      boolean done = app.progress().isTicked(step) || step.isBench() && app.progress().hasBench();
      var todo = unclear.contains(step) ? step : app.route().todo(step);
      // Zwei verschiedene Bücher im selben Akt geben dasselbe. Erst der Name dahinter unterscheidet sie.
      boolean isTwice = app.route().bonuses().stream().anyMatch(s -> !s.equals(step) && s.section().act() == step.section().act() && s.get("lohn").equals(step.get("lohn")));
      String name = app.guide().nameOf(step);
      board.card(new Board.Card("", step.get("lohn").isEmpty() ? step.title() : step.get("lohn") + (isTwice ? " · " + name : ""), step.isBench() ? done ? "Werkbank nutzbar" : "Zuerst bei Renly ausprobieren" : app.route().headline(todo) + ", " + todo.section().name(), "", done ? "gut" : "", done ? Theme.SOFT : Theme.GOOD), open, () -> window.toggle(step.key()));
      if (open) {
        steps.body(todo, () -> { });
        board.endPanel();
      }
      board.gap(5);
    }
  }

  // ---------- Build ----------

  private void noBuild() {
    board.text("Mit einem Build steht hier, welcher Punkt und welcher Skill als Nächstes kommt.", 13, false, Theme.TEXT);
    board.gap(8);
    board.buttons(List.of(new Board.Button("Build laden", Board.Look.MAIN, () -> window.show(GuideWindow.Tab.HERO, GuideWindow.BUILD))));
  }

  /** Die Stufen eines Builds, die gerade gültige zuerst erkennbar. Vadem wechselt nach dem Level, der Spieler darf es früher oder später tun. */
  private void stages(Build build) {
    if (build.stages() == null) return;
    int now = app.builds().stage();
    board.heading("Stufen");
    board.text("Vadem wechselt nach deinem Level. Bist du schneller oder langsamer, klick deine Stufe an.", 12.5, false, Theme.SOFT);
    board.gap(5);
    var all = build.stages().all();
    for (int i = 0; i < all.size(); i++) {
      var stage = all.get(i);
      int chosen = i;
      String note = stage.from() == 0 ? "Wechsle selbst, wenn du so weit bist" : "Ab Level " + stage.from();
      if (i == now) board.point(stage.name(), "Gilt gerade.");
      else board.card(new Board.Card("", stage.name(), note, "", "", Theme.GOLD), false, () -> app.builds().chooseStage(chosen));
      board.gap(5);
    }
  }

  private void buildPage() {
    var build = app.build();
    board.heading("Build");
    board.buttons(List.of(new Board.Button("Build-Analyse", Board.Look.MAIN, () -> window.show(GuideWindow.Tab.HERO, BuildPage.SKILLS)),
        new Board.Button("Schaden vergleichen", Board.Look.SECOND, () -> window.show(GuideWindow.Tab.HERO, BuildPage.DAMAGE))));
    var older = app.builds().older();
    if (older != null) {
      board.notice("Einen Build „" + older.name() + "“ gibt es schon. Ist das hier eine neuere Fassung davon?", Theme.TEXT, List.of(new Board.Button("Ja, alten ersetzen", Board.Look.MAIN, app.builds()::replaceOlder),
          new Board.Button("Nein, beide behalten", Board.Look.SECOND, app.builds()::keepBoth)));
      board.gap(4);
    }
    if (build != null) {
      board.text(build.name(), 14, true, Theme.TEXT);
      if (!app.builds().fileOf(build).isEmpty()) board.text("Datei: " + app.builds().fileOf(build), 12.5, false, Theme.SOFT);
      if (!build.author().isEmpty()) board.text("Von " + build.author(), 12.5, false, Theme.SOFT);
      if (!build.description().isEmpty()) {
        board.gap(6);
        section("beschreibung", "Beschreibung", () -> board.part("", build.description()));
      }
      if (!build.link().isEmpty()) board.link("Seite zum Build öffnen (" + build.site() + ")", () -> app.opener().page(build.link()));
      stages(build);
    } else board.text(app.builds().all().isEmpty() ? "Noch keiner geladen." : "Für " + (app.hero().type().isEmpty() ? "diesen Charakter" : app.hero().type()) + " ist noch keiner geladen.", 13, false, Theme.TEXT);
    var others = app.builds().all().stream().filter(b -> build == null || !b.file().equals(build.file()) && !(build.stages() != null && b.stages() == null && Stages.belong(b, build.stages().all().getFirst().build()))).toList();
    if (!others.isEmpty()) {
      board.heading("Zu einem anderen wechseln");
      board.text("Gilt nur für den Charakter, den du gerade spielst.", 12.5, false, Theme.SOFT);
      board.gap(5);
      for (var other : others) {
        String file = app.builds().fileOf(other);
        board.card(new Board.Card("", other.name(), (other.type().isEmpty() ? "" : "Für " + other.type()) + (file.isEmpty() ? "" : (other.type().isEmpty() ? "" : ", ") + file), "", "", app.builds().fits(other) ? Theme.GOLD : Theme.SOFT), false, () -> app.builds().use(other));
        board.gap(5);
      }
    }
    board.heading(build == null ? "Build laden" : "Neuen Build laden");
    board.part("1", "Eine Datei mit der Endung .build herunterladen, auf mobalytics.gg über „Build Planner Export“. Ein ZIP mit mehreren Stufen geht auch, ohne es zu entpacken.");
    board.part("2", "Hier auswählen.");
    board.gap(6);
    board.buttons(List.of(new Board.Button("Datei auswählen", Board.Look.MAIN, app::chooseBuild)));
    board.heading("Auch im Spiel anzeigen");
    board.part("1", build != null && build.file().toString().toLowerCase().endsWith(".zip") ? "Das ZIP entpacken und die Dateien daraus in den Ordner des Spiels legen." : "Dieselbe Datei in den Ordner des Spiels legen.");
    board.gap(6);
    board.buttons(List.of(new Board.Button("Ordner öffnen", Board.Look.SECOND, app.opener()::gameBuilds)));
    board.part("2", "Im Spiel Taste P, oben links das blaue Symbol anklicken und den Build wählen.");
  }
}
