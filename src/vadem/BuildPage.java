package vadem;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import vadem.GearCheck.Place;

/** Eigener Arbeitsbereich für den geladenen Guide und die Figur. Kein zweites Spielprofil. */
final class BuildPage {
  static final String SKILLS = "analyse-skills", TREE = "analyse-baum", DAMAGE = "analyse-schaden";
  private final App app;
  private final GuideWindow window;
  private final Board board;
  private Hero owner;
  private String node = "";
  private PoBPair.Sample first, second;
  private String trouble = "";

  BuildPage(App app, GuideWindow window, Board board) {
    this.app = app;
    this.window = window;
    this.board = board;
  }

  static boolean isPage(String page) {
    return SKILLS.equals(page) || TREE.equals(page) || DAMAGE.equals(page);
  }

  void checkOwner() {
    if (owner == app.hero()) return;
    owner = app.hero();
    node = "";
    clear();
  }

  private void clear() {
    first = second = null;
    trouble = "";
  }

  private void go(String page) {
    window.show(GuideWindow.Tab.HERO, page);
  }

  void build(String page) {
    checkOwner();
    var guide = app.build();
    var analysis = new BuildAnalysis(app);
    board.heading(guide == null ? "Build-Analyse · Eigene Figur" : guide.name());
    var about = new ArrayList<String>();
    if (guide != null && !guide.type().isBlank()) about.add(guide.type());
    else if (!app.hero().type().isBlank()) about.add(app.hero().type());
    if (app.own().level() > 0) about.add("Level " + app.own().level());
    if (guide != null && guide.stages() != null && app.builds().stage() >= 0)
      about.add(guide.stages().all().get(app.builds().stage()).name());
    if (guide != null && !guide.author().isBlank()) about.add("von " + guide.author());
    if (!about.isEmpty()) board.text(String.join(" · ", about), 13, false, Theme.SOFT);
    board.gap(7);
    board.tabs(List.of(new Board.Choice("Spielweise", page.equals(SKILLS), () -> go(SKILLS)),
        new Board.Choice("Passivbaum", page.equals(TREE), () -> go(TREE)),
        new Board.Choice("Schaden", page.equals(DAMAGE), () -> go(DAMAGE))));
    board.gap(8);
    if (page.equals(TREE)) tree(guide);
    else if (page.equals(DAMAGE)) damage(analysis);
    else skills(guide, analysis);
    board.gap(9);
    board.buttons(List.of(new Board.Button(guide == null ? "Build laden" : "Build verwalten", Board.Look.SECOND, () -> go(GuideWindow.BUILD)),
        new Board.Button("Charakter einlesen", Board.Look.SECOND, () -> go(GuideWindow.IMPORT)),
        new Board.Button("Ausrüstung", Board.Look.SECOND, () -> go("teile"))));
  }

  private void picker(BuildAnalysis a) {
    if (a.focus.isEmpty()) return;
    board.text(a.source + " · " + a.style(), 13.5, true, Theme.GOLD);
    board.gap(6);
    var levels = app.own().skillLevels();
    board.tiles(a.names.stream().map(s -> {
      boolean planned = a.planned.containsKey(s), mine = a.actual.containsKey(s);
      String note = mine ? planned ? "Figur und Build" : "Figur" : "Build";
      if (levels.containsKey(s)) note += " · St. " + levels.get(s);
      return new Board.Tile("skill-gem", s, note, mine ? planned ? Theme.GOOD : Theme.LEAGUE : Theme.GOLD,
          s.equals(a.focus), () -> app.own().focus(s));
    }).toList(), 4);
    if (app.own().focus().equals(a.focus)) board.link("Auswahl zurücksetzen", () -> app.own().focus(""));
  }

  private Board.Tile step(BuildAnalysis a, String number, String skill) {
    boolean present = a.actual.containsKey(skill);
    return new Board.Tile("skill-gem", number + " · " + skill, present ? "Eingelesen" : "Nur im Guide",
        present ? Theme.GOOD : Theme.GOLD, a.focus.equals(skill), () -> app.own().focus(skill));
  }

  private void skills(Build guide, BuildAnalysis a) {
    if (a.focus.isEmpty()) {
      board.text(guide == null ? "Lade einen Guide oder lies deine Figur ein, um ihre Skills zu sehen." : "Für diese Stufe sind keine Skills bekannt. Der Passivbaum lässt sich unabhängig davon ansehen.", 14, false, Theme.TEXT);
    } else {
      picker(a);
      var diagram = new SkillLinks(a);
      board.picture(diagram.height(), diagram);
      board.gap(7);
      var combo = a.combo();
      if (combo == null) board.text(a.explain(), 14, false, Theme.TEXT);
      else {
        boolean ready = a.actual.containsKey(combo.first()) && a.actual.containsKey(combo.second());
        board.heading(ready ? "Zusammenspiel" : "Mögliche Kombination · noch nicht vollständig eingelesen");
        board.tiles(List.of(step(a, "1", combo.first()), step(a, "2", combo.second())), 2);
        board.text(combo.how(), 14, false, Theme.TEXT);
      }
      if (a.actual.isEmpty()) board.part("Quelle", "Die Gems stammen aus dem Guide. Lies deine Figur ein, um die Verknüpfungen zu prüfen.");
      else if (!a.actual.containsKey(a.focus)) board.part("Quelle", "Dieser Skill steht im Guide. Seine Verwendung ist für deine Figur noch nicht bestätigt.");
      if (guide != null && a.planned.containsKey(a.focus)) {
        guide.skills().stream().filter(e -> e.isFor(Math.max(1, app.own().level())) && app.gems().name(e.id()).equals(a.focus) && !e.text().isBlank())
            .findFirst().ifPresent(e -> board.part("Guide", e.text()));
        if (app.advice().later(a.focus)) board.fact("skill-gem", "Die Gemme von Leitis kommt erst später auf deinem Weg.", Theme.GOLD);
      }
      var issues = app.advice().conflicts().getOrDefault(a.focus, List.of());
      for (String issue : issues) board.fact("pruefen", issue, Theme.WARN);
      var rules = app.gems().rules;
      if (a.actual.containsKey(a.focus)) {
        var links = a.actual.get(a.focus);
        for (String note : rules.tactics(java.util.Map.of(a.focus, links))) board.fact("support-gem", note, Theme.TEXT);
      }
      if (!a.actual.isEmpty()) board.link("Alle Skills und Änderungen", () -> go("skills"));
    }
    if (guide != null) {
      var plan = BuildAnalysis.Plan.of(app, guide);
      if (!plan.goal().isEmpty()) {
        board.heading("Passivbaum · Gesamtziel");
        progress(board, plan);
        board.link("Gesamten Baum ansehen", () -> go(TREE));
      }
      if (!guide.description().isBlank()) {
        boolean open = window.isOpen("guide-notizen");
        board.card(new Board.Card("Notizen aus dem Guide", "", Theme.GOLD), open, () -> window.toggle("guide-notizen"));
        if (open) {
          board.text(guide.description(), 13, false, Theme.TEXT);
          board.endPanel();
        }
      }
    }
  }

  static void progress(Board board, BuildAnalysis.Plan plan) {
    int total = plan.goal().size();
    if (total > 0) {
      long count = plan.done(plan.goal());
      board.measure("Endziel" + (plan.last().isBlank() ? "" : " · " + plan.last()), plan.progress(plan.goal()), (double) count/total, Theme.GOOD);
    }
    if (!plan.current().isEmpty() && !plan.current().equals(plan.goal()))
      board.measure("Aktuelles Level", plan.progress(plan.current()), (double) plan.done(plan.current())/plan.current().size(), Theme.GOLD);
    if (plan.unknown() > 0) board.fact("pruefen", "Unbekannte Knoten im Guide · " + plan.unknown() + ". Sie fehlen im Vergleich.", Theme.WARN);
  }

  private void tree(Build guide) {
    var plan = BuildAnalysis.Plan.of(app, guide);
    progress(board, plan);
    if (plan.current().isEmpty() && plan.goal().isEmpty() && plan.owned().isEmpty()) {
      board.text("Noch kein Baum verfügbar. Lade einen Guide mit Passivpunkten oder lies deine Figur ein.", 14, false, Theme.TEXT);
      return;
    }
    int now = (int) plan.current().stream().filter(i -> !plan.owned().contains(i)).count();
    int later = (int) plan.goal().stream().filter(i -> !plan.owned().contains(i) && !plan.current().contains(i)).count();
    board.values(List.of(new Board.Value("gut", "" + plan.owned().size(), "Verteilt", Theme.GOOD),
        new Board.Value("attribute", "" + now, "Jetzt offen", Theme.GOLD), new Board.Value("juwel", "" + later, "Später", Theme.LEAGUE)));
    var map = new BuildMap(app.tree(), plan, node, id -> { node = id; app.refresh(); });
    board.picture(330, map);
    board.gap(6);
    var selected = app.tree().node(node);
    if (selected == null || !(plan.goal().contains(node) || plan.current().contains(node) || plan.owned().contains(node)))
      board.text("Wähle einen Knoten für seine Werte. Große Kreise markieren wichtige Ziele.", 13, false, Theme.SOFT);
    else {
      board.text(selected.name() + " · " + map.state(node), 14, true, map.color(node));
      if (!selected.stats().isBlank()) board.text(selected.stats(), 13, false, Theme.TEXT);
      if (!plan.owned().contains(node) && plan.current().contains(node) && selected.isBig()
          && app.tree().paths(plan.owned(), plan.current(), Integer.MAX_VALUE).stream().anyMatch(path -> path.getLast().id().equals(node)))
        board.link("Als nächstes Ziel wählen", () -> { app.own().setGoal(node); go("baum"); });
    }
    if (!plan.current().isEmpty()) board.link("Weg zum nächsten Knoten", () -> go("baum"));
  }

  private void damage(BuildAnalysis a) {
    var fund = window.comparison();
    if (fund != null && fund.row() != null) {
      var row = fund.row();
      board.heading((fund.latest() ? "Letzter Fund" : "Gemerkter Fund") + " · " + row.title());
      board.text(fund.item().name() + " · " + row.summary(), 13, true, Theme.TEXT);
      var delta = row.delta();
      if (delta != null) {
        board.gap(5);
        board.text(row.skill().focus + " · Stufe " + row.skill().level + " · Grundtreffer", 13, true, Theme.GOLD);
        board.gap(4);
        bars(board, row.worn().name(), fund.item().name(), delta.before().result(), delta.after().result(), "pro Treffer");
        board.text("Ohne Tempo, Nachladen und weitere Boni. Der Hauptskill bleibt unverändert.", 12.5, false, Theme.SOFT);
      } else {
        String why = row.skill() == null ? a.focus + " ist hier deaktiviert. Für diesen Satz fehlt ein eigener berechenbarer Angriff."
            : "Kein sicher berechenbarer Unterschied pro Treffer für diesen Platz.";
        board.text(why, 13, false, Theme.SOFT);
      }
      board.gap(8);
      board.heading("Dein Hauptskill");
    }
    picker(a);
    var hand = a.hand(app);
    if (hand != null) {
      var hit = a.hit(app, hand, null, null);
      var weapon = app.own().worn(hand);
      var bases = app.gearCheck().bases();
      var reference = bases.best(bases.of(weapon), app.own().level());
      board.heading(a.focus + " · " + BuildAnalysis.set(hand) + " · " + hit.weapon());
      board.text("Vergleiche unter G denselben Skill im selben Satz vor und nach dem Tausch.", 13.5, true, Theme.TEXT);
      board.gap(5);
      if (weapon.attacksPerSecond() > 0) {
        String comparison = reference == null ? "" : " · " + reference.name() + " ohne Zusätze " + number(reference.value()) + " Waffen-DPS";
        board.text(number(hit.base()) + " × " + number(weapon.attacksPerSecond()) + " Angriffe/s = " + number(weapon.damage()) + " Waffen-DPS" + comparison, 13, true, Theme.GOLD);
        board.text("Das ist ein Waffenvergleich. Die Anzeige unter G gilt für den Skill.", 13, false, Theme.SOFT);
      } else board.text("Für die Waffen-DPS fehlt das Angriffstempo.", 13, false, Theme.SOFT);
      board.gap(7);
      board.tiles(List.of(new Board.Tile("waffe", number(hit.base()), "Waffentreffer", Theme.TEXT, false, null),
          new Board.Tile("ring", "+" + number(hit.extra()), "Auf Ausrüstung", Theme.TEXT, false, null),
          new Board.Tile("skill-gem", number(hit.factor() * 100) + " %", "Gem-Stufe " + a.level, Theme.GOLD, false, null),
          new Board.Tile("schaden", number(hit.result()), "Grundtreffer", Theme.GOLD, true, null)), 4);
      String support = hit.less() == 0 ? "" : " × " + (100 - hit.less()) + " % (" + hit.support() + ")";
      board.text("(" + number(hit.base()) + " + " + number(hit.extra()) + ") × " + number(hit.factor() * 100)
          + " %" + support + " = " + number(hit.result()) + " pro Treffer", 13, true, Theme.TEXT);
      String missing = a.focus.equals("Rapid Shot") ? "Starte bei gleicher Hitze. Miss je eine ganze Ladung samt Nachladen. Zusätzliche Projektile treffen den Boss nicht automatisch."
          : "Tempo, weitere Treffer und Nachladen können den Vergleich verändern.";
      board.text("Teilrechnung ohne weitere Supports, passive Boni und Gegner. " + missing, 13, false, Theme.SOFT);
      savedDamage(a, hand);
      if (fund != null && fund.row() == null) {
        for (var place : fund.slots()) {
          var delta = a.swap(app, place, fund.item());
          if (delta != null) {
            board.heading((fund.latest() ? "Letzter Fund" : "Gemerkter Fund") + " · " + place.title);
            bars(board, app.own().worn(place).name(), fund.item().name(), delta.before().result(), delta.after().result(), "pro Treffer");
          }
        }
      }
    } else if (a.weaponChoice(app).ambiguous()) {
      board.fact("pruefen", "Mehrere Waffensätze passen zu " + a.focus + ". Wähle den Satz beim Speichern der Figur und lies sie erneut ein.", Theme.WARN);
    } else if (!a.focus.isEmpty()) {
      var problems = app.advice().conflicts().getOrDefault(a.focus, List.of());
      String reason = a.level == 0 ? "Für die Trefferrechnung fehlt die eingelesene Gem-Stufe."
          : !problems.isEmpty() ? problems.getFirst() : "Für diesen Skill oder Waffensatz lässt sich der Waffentreffer nicht sicher berechnen. Nutze die beiden PoB-Rechnungen.";
      board.fact("pruefen", reason, Theme.WARN);
    }
    board.heading("Skill-DPS · Vorher und nachher");
    board.text("Speichere in PoB A mit Hauptskill und Gegnerlevel. Tausche genau ein Teil im selben Satz und speichere B. Deine Figur bleibt unverändert.", 13, false, Theme.TEXT);
    board.gap(7);
    board.tiles(List.of(sample("A", first, false), sample("B", second, true)), 2);
    if (!trouble.isEmpty()) board.fact("pruefen", trouble, Theme.WARN);
    else if (first != null && second != null) {
      var result = PoBPair.compare(first, second);
      if (!result.problem().isEmpty()) board.fact("pruefen", result.problem(), Theme.WARN);
      else if (a.names.contains(first.skill()) && !first.skill().equals(a.focus))
        board.fact("pruefen", "In beiden Dateien ist " + first.skill() + " ausgewählt. Wähle diesen Skill oben oder speichere beide Dateien mit " + a.focus + " als Hauptskill.", Theme.WARN);
      else {
        if (!a.focus.isEmpty() && !a.names.contains(first.skill()))
          board.fact("pruefen", "Die Dateien gehören zu einem anderen Skill als die Auswahl oben. Die Balken gelten nur für " + first.skill() + ".", Theme.WARN);
        String metric = first.metric().equals("TotalDPS") ? "Treffer-DPS" : "Kombinierte DPS";
        board.text(result.slot() + " · " + first.skill() + " · " + BuildAnalysis.set(first.hand()) + " · Gegnerlevel " + first.enemy(), 13, true, Theme.GOLD);
        board.text(metric + " aus PoB (" + first.metric() + ")", 13, false, Theme.SOFT);
        board.gap(5);
        bars(board, "A · " + result.oldItem(), "B · " + result.newItem(), first.dps(), second.dps(), "DPS");
        if (app.gems().rules.has(first.skill(), "CrossbowAmmoSkill")) {
          timing("A", first.rates());
          timing("B", second.rates());
          if (first.rates().containsKey("Speed") || second.rates().containsKey("Speed"))
            board.text("Die mittlere Rate aus PoB berücksichtigt das Nachladen bereits.", 12.5, false, Theme.SOFT);
        }
        board.text("Im Kampf zählen auch Trefferchance, Gegner und die Zeit, in der du angreifen kannst.", 12.5, false, Theme.SOFT);
      }
    }
    if (first != null || second != null || !trouble.isEmpty()) board.link("Vergleich löschen", window.then(this::clear));
  }

  private void timing(String label, Map<String, Double> rates) {
    var parts = new ArrayList<String>();
    if (rates.containsKey("FiringRate")) parts.add(number(rates.get("FiringRate")) + " Schüsse/s");
    if (rates.containsKey("ReloadTime")) parts.add(number(rates.get("ReloadTime")) + " s Nachladezeit");
    if (rates.containsKey("Speed")) parts.add("im Mittel " + number(rates.get("Speed")) + "/s");
    if (!parts.isEmpty()) board.text(label + " · " + String.join(" · ", parts), 13, false, Theme.TEXT);
  }

  private void savedDamage(BuildAnalysis a, Place hand) {
    var own = app.own();
    var values = own.values();
    if (first != null || second != null || !a.focus.equals(Snapshot.selected(values))) return;
    if (own.changedGear() || !own.isExact() || own.level() != values.getOrDefault(Belongings.LEVEL, 0)
        || WeaponChoice.number(hand) != values.getOrDefault("Waffensatz", 0)) {
      board.fact("pruefen", "Für aktuelle Skill-DPS speichere den passenden Waffensatz in PoB und lies die Figur neu ein.", Theme.WARN);
      return;
    }
    int enemy = values.getOrDefault("Gegner", 0);
    if (enemy < 1 || enemy > own.level() + Advice.LEVELS_FINE) {
      board.text("Prüfe in PoB unter Configuration das Gegnerlevel für dein Gebiet.", 13, false, Theme.SOFT);
      return;
    }
    boolean combined = values.getOrDefault("CombinedDPS", 0) > 0;
    int dps = values.getOrDefault(combined ? "CombinedDPS" : "TotalDPS", 0);
    if (dps <= 0) return;
    board.gap(6);
    board.text("Eingelesen aus PoB · Gegnerlevel " + enemy + " · " + dps
        + (combined ? " kombinierte DPS" : " Treffer-DPS"), 13, true, Theme.LEAGUE);
    if (app.gems().rules.has(a.focus, "CrossbowAmmoSkill")) {
      var rates = Snapshot.rates(values);
      timing("PoB", rates);
      if (!rates.containsKey("ReloadTime")) board.text("Die Nachladezeit fehlt in dieser Datei.", 12.5, false, Theme.SOFT);
    }
  }

  private Board.Tile sample(String letter, PoBPair.Sample sample, boolean after) {
    return new Board.Tile("juwel", letter + " · " + (sample == null ? "PoB-Datei wählen" : sample.skill()),
        sample == null ? (after ? "Mit neuem Teil" : "Vor dem Tausch") : "Level " + sample.level() + " · Datei wechseln",
        sample == null ? Theme.GOLD : Theme.GOOD, false, () -> read(Opener.choose("PoB " + letter, "*.xml", null), after));
  }

  void read(Path path, boolean after) {
    if (path == null) return;
    checkOwner();
    trouble = "";
    try {
      var data = PoBPair.load(Snapshot.file(path).text(), app);
      if (after) second = data;
      else first = data;
    } catch (IOException | IllegalArgumentException e) {
      if (after) second = null;
      else first = null;
      trouble = e instanceof IOException ? "Wähle eine lokal gespeicherte PoB2-Datei im XML-Format." : e.getMessage();
    }
    app.refresh();
  }

  static String number(double value) {
    return String.format(Locale.GERMANY, "%,.2f", value).replaceFirst(",00$", "");
  }

  static void bars(Board board, String old, String next, double before, double after, String unit) {
    double max = Math.max(before, after);
    boolean close = number(before).equals(number(after)) || Math.abs(after - before) < 0.005;
    var color = close ? Theme.TEXT : after > before ? Theme.GOOD : Theme.WARN;
    board.measure(old, number(before) + " " + unit, before / max, Theme.SOFT);
    board.measure(next, number(after) + " " + unit, after / max, color);
    double change = after - before;
    if (close) {
      board.text(change == 0 ? "Kein Unterschied." : "Der Unterschied liegt unter 0,01 " + unit + ".", 13.5, true, color);
      return;
    }
    String sign = change > 0 ? "+" : "";
    double percent = change / before * 100;
    String relative = Math.abs(percent) < .005 ? "" : "  (" + sign + number(percent) + " %)";
    board.text(sign + number(change) + " " + unit + relative, 13.5, true, color);
  }
}
