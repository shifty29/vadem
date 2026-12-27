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
  private static final int MOST_TIPS = 5;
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
        window.more("Waffen-Sets und ihre Punkte", 0);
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
    refreshButtons();
    var tips = app.advice().tips();
    var boss = tips.stream().filter(t -> t.topic() == Advice.Topic.BOSS).toList();
    var show = tips.stream().filter(t -> t.topic() == Advice.Topic.SHOW).toList();
    var rest = tips.stream().filter(t -> !boss.contains(t) && !show.contains(t)).toList();
    if (!boss.isEmpty()) {
      board.heading("Vor dem nächsten Boss");
      window.tips(boss);
    }
    // Die Tipps zum Boss zählen mit, sonst wird die Seite gerade dann lang, wenn es eilig ist.
    int most = window.isUnfolded(ALL_TIPS) ? rest.size() : Math.min(rest.size(), MOST_TIPS - boss.size());
    if (!rest.isEmpty() || boss.isEmpty()) board.heading("Bringt am meisten");
    if (rest.isEmpty() && boss.isEmpty()) {
      board.text(show.isEmpty() ? "Gerade passt alles. Nach dem nächsten Levelaufstieg lohnt es sich, wieder hier hineinzusehen."
          : own.worn(GearCheck.Place.WEAPON) == null ? "Noch kein sicherer Tipp, dafür weiß Vadem zu wenig. Zeig als Erstes deine Waffe, sie macht am meisten aus."
          : "Zu dem, was Vadem kennt, gibt es gerade keinen Tipp. Über die übrigen Teile weiß es nichts.", 13, false, Theme.TEXT);
      board.gap(5);
    }
    window.tips(rest.subList(0, most));
    if (most < rest.size()) board.link((rest.size() - most) + " weitere anzeigen", 0, window.unfold(ALL_TIPS));
    board.gap(2);
    board.heading(show.isEmpty() ? "Ausrüstung aktuell halten" : "Ausrüstung vervollständigen");
    window.tips(show);
    if (show.isEmpty()) newPiece();
    board.gap(2);
    board.heading("Dein Charakter");
    var build = app.build();
    if (build != null) {
      var planned = planned(build);
      link("baum", "Passivbaum", planned.stream().filter(app.progress().passives()::contains).count() + " von " + planned.size() + " Punkten aus dem Build");
      link("skills", "Skills", String.join(", ", build.skills().stream().filter(s -> s.isFor(level())).map(s -> app.gems().name(s.id())).distinct().toList()));
    }
    int places = GearCheck.Place.values().length;
    int missing = app.advice().missing().size();
    int taken = own.takenAt();
    link(GuideWindow.IMPORT, "Charakter einlesen", taken == 0 ? "Alles auf einmal aus Path of Building" : "Zuletzt auf Level " + taken + (level() > taken ? ", du bist jetzt " + level() : ""));
    if (!own.values().isEmpty()) link("werte", "Deine Werte", String.join(", ", valueLines().stream().filter(v -> v.name().equals("Leben") || v.name().equals("Schaden")).map(v -> v.name() + " " + v.text()).toList()));
    link("teile", "Ausrüstung", missing == places ? "Noch nichts gezeigt" : missing == 0 ? "Alles bekannt" : missing == 1 ? "1 Teil kennt Vadem noch nicht" : missing + " Teile kennt Vadem noch nicht");
    var due = due();
    long got = due.stream().filter(app.progress()::isDone).count();
    int unclear = app.route().unclearBonuses().size();
    link("boni", "Dauerhafte Boni", due.isEmpty() ? "Bis hierher gab es noch keine" : unclear == 0 ? got + " von " + due.size() + " bis hierher geholt" : "Bis hierher " + got + " bestätigt, " + unclear + " unklar" + (due.size() - got - unclear > 0 ? ", " + (due.size() - got - unclear) + " offen" : ""));
    link(GuideWindow.BUILD, "Build", build != null ? build.name() : app.builds().all().isEmpty() ? "Keiner geladen" : "Noch keiner für diesen Charakter");
  }

  /** Die beiden Wege, Vadem etwas Neues zu zeigen, immer nebeneinander: der kurze für einen Fund und der gründliche für alles. */
  private void refreshButtons() {
    board.gap(4);
    board.buttons(0, List.of(new Board.Button("Ein Teil prüfen", Board.Look.SECOND, () -> window.show(GuideWindow.Tab.HERO, "teile")),
        new Board.Button("Ganzen Charakter aktualisieren", Board.Look.SECOND, () -> window.show(GuideWindow.Tab.HERO, GuideWindow.IMPORT))));
    board.gap(2);
  }

  /** Kennt Vadem alles, geht es hier weiter: So kommt ein neues Teil dazu. Es zählt nicht als Tipp. */
  private void newPiece() {
    int shown = own.shownAt();
    boolean old = shown > 0 && level() - shown >= GEAR_LASTS;
    boolean open = window.isOpen("neues teil");
    board.card(new Board.Card("zweithand", old ? "Trägst du inzwischen etwas Neues?" : "Neues Teil gefunden?", old ? stale(shown) : "Mit deinem vergleichen", "", "", Theme.GOLD), open, () -> window.toggle("neues teil"));
    if (open) {
      if (app.settings().mayReadItems()) {
        board.part("", app.keys().howTo() + " Vadem zeigt, was besser und was schlechter wird.");
        board.part("Anziehen", "Klick auf „Trage ich“. Das neue Teil ersetzt das alte, und alle Tipps rechnen sofort damit.");
      } else board.part("", "Lies deinen Charakter noch einmal ein. Danach rechnen alle Tipps mit der neuen Ausrüstung.");
      board.gap(9);
      board.buttons(12, List.of(app.settings().mayReadItems() ? new Board.Button("Meine Ausrüstung", Board.Look.SECOND, () -> window.show(GuideWindow.Tab.HERO, "teile"))
          : new Board.Button("Charakter einlesen", Board.Look.SECOND, () -> window.show(GuideWindow.Tab.HERO, GuideWindow.IMPORT))));
      board.endPanel();
    }
    board.gap(5);
  }

  private String stale(int shown) {
    long count = own.shownBefore(level() - GEAR_LASTS);
    if (count == own.shownBefore(level())) return "Vadem rechnet noch mit deinen Teilen von Level " + shown;
    return count == 1 ? "1 Teil kennt Vadem noch von Level " + shown : count + " Teile kennt Vadem noch von Level " + shown + " oder kurz danach";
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

  private List<Line> valueLines() {
    var now = own.values();
    var before = own.valuesBefore();
    var out = new ArrayList<Line>();
    String damage = now.getOrDefault("CombinedDPS", 0) > 0 ? "CombinedDPS" : "TotalDPS";
    if (now.getOrDefault(damage, 0) > 0) out.add(new Line("Schaden", amount(now, before, damage, " pro Sekunde")));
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
    board.text("So hat Path of Building deinen Charakter auf Level " + level + " gerechnet." + (before.isEmpty() ? "" : " In Klammern steht der Unterschied zu Level " + before.get(Belongings.LEVEL) + "."), 13, false, Theme.TEXT);
    board.gap(4);
    for (var line : valueLines()) board.part(line.name(), line.text());
    board.gap(3);
    board.text("Der Schaden gilt für den Skill, der in Path of Building ausgewählt war." + (level() > level ? " Du bist jetzt Level " + level() + ". Lies deinen Charakter neu ein, dann stimmen die Zahlen wieder." : ""), 12.5, false, Theme.SOFT);
    resistances();
    board.gap(6);
    board.buttons(0, List.of(new Board.Button("Charakter einlesen", Board.Look.SECOND, () -> window.show(GuideWindow.Tab.HERO, GuideWindow.IMPORT))));
  }

  private void link(String page, String title, String sub) {
    board.card(new Board.Card("", title, sub, "", "", Theme.GOLD), false, () -> window.show(GuideWindow.Tab.HERO, page));
    board.gap(5);
  }

  // ---------- Passivbaum ----------

  private Set<String> planned(Build build) {
    return build.planned(level()).stream().filter(id -> app.tree().isPoint(id)).collect(Collectors.toSet());
  }

  private void treePage() {
    var build = app.build();
    board.heading("Passivbaum");
    if (app.progress().arePointsUnclear()) {
      board.notice("Wie viele Punkte frei sind, ist unklar: Vadem hat nicht jeden deiner Aufstiege gesehen. Im Spiel zeigt es dir die Taste P. Nach dem Einlesen aus Path of Building zählt Vadem wieder genau.", Theme.TEXT,
          List.of(new Board.Button("Alle verteilt", Board.Look.SECOND, window.then(() -> app.remember("verteilt"))), new Board.Button("Charakter einlesen", Board.Look.SECOND, () -> window.show(GuideWindow.Tab.HERO, GuideWindow.IMPORT))));
      board.gap(4);
    }
    if (build == null) {
      noBuild();
      return;
    }
    var planned = planned(build);
    var owned = app.progress().passives();
    var tree = app.tree();
    var paths = tree.paths(owned, planned, Integer.MAX_VALUE);
    if (paths.isEmpty()) {
      board.text(planned.isEmpty() ? "In diesem Build steht kein Passivbaum."
          : "Alle Punkte aus dem Build sind verteilt. Oder der Build gehört zu einer anderen Klasse, dann hängt keiner davon an deinem Baum.", 13, false, Theme.TEXT);
      return;
    }
    var path = paths.stream().filter(p -> p.getLast().id().equals(own.goal())).findFirst().orElse(paths.getFirst());
    var goal = path.getLast();
    int free = app.progress().pointsToSpend();
    board.text("Dein nächstes Ziel: " + goal.name(), 13.5, true, Theme.TEXT);
    board.text((path.size() == 1 ? "Es liegt direkt neben deinen Punkten." : "Bis dahin sind es " + path.size() + " Punkte.") + (free > 0 ? " Du hast gerade " + free + " frei." : ""), 12.5, false, Theme.SOFT);
    board.gap(6);
    var view = new TreeView(tree, owned, planned, path, own::setGoal);
    board.picture(TreeView.HEIGHT, view);
    board.part("Bringt", goal.stats());
    board.part("Finden", view.directions());
    pathParts(path);
    if (path.stream().anyMatch(n -> n.name().equals("Attribute")))
      board.part("Attribute", "Hier wählst du Strength (Stärke), Dexterity (Geschick) oder Intelligence (Intelligenz). Nimm, was deinen Skills oder deiner Waffe fehlt.");
    var extra = owned.stream().filter(id -> !planned.contains(id) && tree.node(id) != null).map(id -> tree.node(id).name()).distinct().toList();
    if (!extra.isEmpty()) {
      board.gap(6);
      board.text("Nicht aus deinem Build: " + String.join(", ", extra) + ". Der Hooded One in der Stadt nimmt solche Punkte gegen Gold zurück.", 12.5, false, Theme.SOFT);
      window.more("Wann darf ich vom Build abweichen?", 0);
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
    var build = app.build();
    if (build == null) {
      board.heading("Skills");
      noBuild();
      return;
    }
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
      board.point(app.gems().name(skill.id()) + (change == null ? "" : change.isNew() ? " (neu)" : " (geändert)"), note(skill) + String.join(" ", parts));
    }
    for (var change : changes) if (change.isGone()) board.point(app.gems().name(change.id()) + " (fällt weg)", "Brauchst du nicht mehr.");
    if (!changes.isEmpty()) {
      board.gap(9);
      board.buttons(12, List.of(new Board.Button("Habe ich umgestellt", Board.Look.MAIN, () -> own.seeSkills(app.advice().gaps()))));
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
      else if (gap.isNew()) board.point(name + " (fehlt dir)", note + origin(plan.id()) + (gap.planned().isEmpty() ? "" : " Support Gems dazu: " + String.join(", ", gap.planned()) + "."));
      else board.point(name, note + "Es fehlt: " + String.join(", ", gap.more()) + "." + (gap.less().isEmpty() ? "" : " Raus kann: " + String.join(", ", gap.less()) + "."));
    }
    var extra = own.skills().keySet().stream().filter(n -> !names.contains(n)).toList();
    if (!extra.isEmpty()) {
      board.gap(7);
      board.text("Nicht aus deinem Build: " + String.join(", ", extra) + ".", 12.5, false, Theme.SOFT);
      window.more("Wann darf ich vom Build abweichen?", 0);
    }
    if (!gaps.isEmpty()) {
      board.gap(9);
      board.buttons(12, List.of(new Board.Button("Habe ich umgestellt", Board.Look.MAIN, () -> own.seeSkills(app.advice().gaps()))));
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
    for (String id : ids.stream().filter(i -> app.gems().type(i).equals("Spirit")).distinct().toList()) {
      var needs = app.gems().needs(id);
      String name = app.gems().name(id);
      board.heading(name + (needs == null ? "" : " · ab Level " + needs.level()));
      String from = app.advice().whereFrom(id);
      board.text(from.isEmpty() ? "Dafür brauchst du einen Uncut Spirit Gem." : from, 13, false, Theme.TEXT);
      var source = app.advice().source(id);
      var buttons = new ArrayList<Board.Button>();
      if (source != null && !app.progress().isDone(source) && !app.route().unclearBonuses().contains(source)) buttons.add(steps.pursue(source));
      if (needs != null) buttons.add(new Board.Button(window.isUnfolded(name) ? "Weniger" : "Mehr dazu", Board.Look.SECOND, window.unfold(name)));
      board.gap(7);
      if (!buttons.isEmpty()) board.buttons(0, buttons);
      if (needs == null || !window.isUnfolded(name)) continue;
      board.point("Level", "Die erste Stufe verlangt Level " + needs.level() + "." + (own.level() == 0 ? "" : " Du bist Level " + own.level() + "."));
      if (!needs.attributes().isEmpty()) board.point("Attribute", inGerman(needs.attributes()) + ". Wie viel du hast, zeigt im Spiel die Taste C.");
      if (!needs.weapon().isEmpty()) board.point("Waffe", weapon(needs.weapon()));
      board.point("Freier Spirit", "Er belegt " + needs.spirit() + " Spirit. Was andere Skills schon belegen, zählt nicht mit. Wie viel frei ist, steht im Spiel im Skillfenster.");
      board.point("Einschalten", "Den Gem nur zu haben reicht nicht: Rechtsklick auf den Uncut Spirit Gem, " + name + " auswählen, einsetzen und im Skillfenster einschalten.");
      board.point("Andere Wege", "Jeder Uncut Spirit Gem ab Level " + app.gems().tier(id) + " passt. Hast du schon einen, brauchst du dafür nirgends hin.");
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
      if (change.isGone()) board.point(name + " (fällt weg)", "Brauchst du dann nicht mehr.");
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
    return "Rechtsklick auf einen Uncut " + app.gems().type(id) + " Gem" + (gemLevel > 0 ? " mit Level " + gemLevel + " oder höher" : "") + ", dann " + app.gems().name(id) + " auswählen.";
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
        .filter(s -> !s.isStory() && app.progress().isOpen(s) && wanted.stream().anyMatch(id -> s.givesGem(app.gems().type(id), app.gems().tier(id)))).distinct().limit(MOST_SOURCES).toList();
    board.heading("Woher bekommst du Gems?");
    board.text("Uncut Gems lassen alle Gegner fallen. Je höher das Gebiet, desto höher ihr Level." + (found.isEmpty() ? "" : " Sicher gibt es welche hier:"), 13, false, Theme.TEXT);
    board.gap(5);
    steps.rows(found, true);
  }

  // ---------- Ausrüstung ----------

  private void gearPage() {
    board.heading("Ausrüstung");
    if (!app.settings().mayReadItems()) {
      gearQuestion();
      if (own.takenAt() == 0) return;
    } else {
      board.text("Ein Teil prüfen", 13, true, Theme.TEXT);
      board.text(app.keys().howTo(), 13, false, Theme.TEXT);
      board.text("Anklicken musst du das Teil dafür nicht. Gespeichert wird erst, wenn du nach dem Vergleich auf „Trage ich“ klickst.", 12.5, false, Theme.SOFT);
      String trouble = app.keys().trouble("gegenstand");
      if (!trouble.isEmpty()) {
        board.gap(4);
        board.notice(trouble, Theme.WARN, List.of(new Board.Button("Taste wählen", Board.Look.MAIN, window::openSettings)));
      }
      board.gap(3);
      board.link("Ganzen Charakter aktualisieren", 0, () -> window.show(GuideWindow.Tab.HERO, GuideWindow.IMPORT));
    }
    if (app.settings().mayReadItems() && !window.lastItem().isEmpty()) {
      board.gap(5);
      board.card(new Board.Card("", "Zuletzt gezeigt", new Item(window.lastItem()).name(), "", "", Theme.GOLD), false, window::showLastItem);
      board.gap(5);
    }
    var worn = List.of(GearCheck.Place.values()).stream().filter(p -> own.worn(p) != null && app.gearCheck().bases().of(own.worn(p)) != null).toList();
    if (!worn.isEmpty()) board.heading("Das trägst du");
    for (var place : worn) wornCard(place);
    var missing = app.advice().missing();
    if (!missing.isEmpty()) {
      board.heading(worn.isEmpty() ? "Zeig der Reihe nach" : "Kennt Vadem noch nicht");
      board.values(missing.stream().map(p -> new Board.Value(p.icon, p.title, "", Theme.SOFT)).toList());
    }
    var bare = app.advice().barePlaces();
    if (!bare.isEmpty()) {
      board.heading("Dort trägst du nichts");
      board.values(bare.stream().map(p -> new Board.Value(p.icon, p.title, "", Theme.SOFT)).toList());
    }
    if (!worn.isEmpty()) resistances();
    board.heading("Beim Einkaufen");
    var build = app.build();
    var wishes = build == null ? List.<Build.Entry>of() : build.gear().stream().filter(g -> g.isFor(level()) && !g.text().isEmpty()).toList();
    if (!wishes.isEmpty()) section("wünsche", "Was dein Build sich wünscht", () -> {
      for (var slot : wishes) board.part(slotName(slot.id()), slot.text());
    });
    section("achten", "Worauf du achten solltest", this::shoppingRules);
    window.searchLink();
  }

  /** Alles, was dem Charakter fehlt, in einem Text für das Suchfeld beim Händler. */
  private void searchPage() {
    board.heading("Suchtext für den Händler");
    board.text("Kopier ihn, klick beim Händler unten in das Suchfeld und drück Strg+V. Umrandet ist dann alles, was wenigstens eins davon hat.", 13, false, Theme.TEXT);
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
    board.buttons(0, List.of(new Board.Button("Kopieren", Board.Look.MAIN, () -> app.copySearch(text))));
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
    board.text("Vadem kann dir sagen, ob deine Ausrüstung noch zu deinem Level passt, was besser wäre und woher du es bekommst.", 13, false, Theme.TEXT);
    board.part("Ablauf", app.keys().howTo() + " Nur bei diesem Tastendruck sieht Vadem einmal in die Zwischenablage.");
    board.part("Merkt", "sich nur Teile, bei denen du auf „Trage ich“ klickst, und nur auf deinem PC. Das zuletzt kopierte Teil kannst du noch einmal ansehen, bis du ein anderes kopierst oder Vadem beendest.");
    board.gap(8);
    board.buttons(0, List.of(new Board.Button("Einschalten", Board.Look.MAIN, () -> app.allowItems(true))));
  }

  private void wornCard(GearCheck.Place place) {
    var item = own.worn(place);
    var base = app.gearCheck().bases().of(item);
    var result = app.gearCheck().check(item, base, own.level());
    boolean open = window.isOpen(place.name());
    board.card(new Board.Card(place.icon, item.name(), place.title + (item.name().contains(base.name()) ? "" : ", " + base.name()) + ": " + result.summary(), "", sign(result.verdict()), color(result.verdict())), open, () -> window.toggle(place.name()));
    if (open) {
      findings(result);
      board.gap(9);
      board.buttons(12, List.of(new Board.Button("Trage ich nicht mehr", Board.Look.SECOND, () -> own.wear(place, null))));
      board.endPanel();
    }
    board.gap(4);
  }

  private void findings(GearCheck.Result result) {
    for (var finding : result.findings()) board.fact(finding.icon(), finding.text(), finding.verdict() == GearCheck.Verdict.BAD ? Theme.WARN : Theme.TEXT);
  }

  private void resistances() {
    board.heading("Deine Resistenzen");
    if (!app.advice().hasAnyPiece()) {
      board.text("Noch unbekannt. Im Spiel zeigt Taste C den Wert. Hier steht er, sobald Vadem Rüstung oder Schmuck kennt.", 13, false, Theme.TEXT);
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
    board.text(own.rest("Fire") == null ? "Geschätzt aus den gezeigten Teilen, dem Passivbaum und deinen Boni. Den genauen Wert zeigt das Spiel mit Taste C."
        : "Berechnet aus dem letzten Einlesen und allem, was sich seitdem geändert hat.", 12.5, false, Theme.SOFT);
  }

  /** Was ein Teil auf diesem Level können sollte. */
  private void shoppingRules() {
    var tiers = app.tiers();
    var act = tiers.act(app.route().act());
    if (!own.weapon().isEmpty()) {
      board.gap(5);
      board.stepper("Deine Waffe", own.weapon(), 12, () -> own.changeWeapon(-1), () -> own.changeWeapon(1));
      board.part("Waffe", "Bei Angriffen zählt der Schaden pro Sekunde, bei Zaubern „+ Level aller Skills“ und Zauberschaden. " + tiers.weapon(own.weapon(), level()));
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

  private void bonusPage() {
    var due = due();
    var got = due.stream().filter(app.progress()::isDone).toList();
    var unclear = app.route().unclearBonuses();
    var open = due.stream().filter(s -> !app.progress().isDone(s) && !unclear.contains(s)).toList();
    board.heading("Dauerhafte Boni");
    board.text(unclear.isEmpty() ? got.size() + " von " + due.size() + " bis hierher geholt."
        : "Bis hierher " + got.size() + " bestätigt. Bei " + unclear.size() + " weiß Vadem nicht, ob du sie hast." + (open.isEmpty() ? "" : " " + open.size() + (open.size() == 1 ? " fehlt" : " fehlen") + " sicher."), 13, false, Theme.TEXT);
    board.bar(got.size(), due.size());
    board.text("Hier siehst du alles, was für immer bleibt. Klapp eine Zeile auf und klick auf „Verfolgen“, dann führt Vadem dich hin.", 12.5, false, Theme.SOFT);
    if (!unclear.isEmpty()) {
      board.heading("Hast du die schon?");
      board.text("Unklar: Du warst in der Nähe, aber das Spiel hat dazu nichts gemeldet.", 12.5, false, Theme.SOFT);
      if (!app.route().earlierBonuses().isEmpty()) {
        board.text("Vadem kennt deinen Charakter erst, seit er weiter war. Was davor war, steht nicht im Log.", 12.5, false, Theme.SOFT);
        board.gap(3);
      }
      boolean ring = unclear.stream().anyMatch(s -> !s.marks().isEmpty());
      boolean map = unclear.stream().anyMatch(s -> s.marks().isEmpty() && s.get("nachsehen").isEmpty() && !app.progress().isUndecided(s));
      int books = app.progress().undecidedBooks();
      if (books > 0) {
        board.text(books == 1 ? "Du hast ein Buch mit 2 Punkten gelesen, aber nicht am Fundort. Welches es war, steht nicht im Log. Klapp die Zeilen auf, dort steht, woran du es im Spiel erkennst."
            : "Du hast " + books + " Bücher mit je 2 Punkten gelesen, aber nicht am Fundort. Welche es waren, steht nicht im Log. Klapp die Zeilen auf, dort steht, woran du es im Spiel erkennst.", 12.5, false, Theme.SOFT);
        board.gap(3);
      }
      if (ring || map) board.text("So siehst du nach:", 12.5, false, Theme.SOFT);
      if (ring) board.part("Ring", Route.IN_RING + "Halte die Maus darauf, dann steht da der Name.");
      if (map) board.part(ring ? "Punkte" : "Karte", (ring ? "Punkte im Passivbaum haben dort kein Symbol. " : "") + Route.ON_MAP + "Ist es grau, hast du ihn.");
      board.gap(3);
      board.link("Oder den Charakter einlesen", 0, () -> window.show(GuideWindow.Tab.HERO, GuideWindow.IMPORT));
      board.gap(5);
      bonusRows(unclear);
      if (unclear.size() > 1) {
        board.gap(3);
        board.buttons(0, List.of(new Board.Button("Ich habe alle " + unclear.size(), Board.Look.SECOND, window.then(() -> unclear.forEach(s -> app.remember("haken " + s.key()))))));
        board.gap(3);
      }
    }
    int strange = app.progress().strangeBooks();
    if (strange > 0) board.text("Dazu " + (strange == 1 ? "ein Buch" : strange + " Bücher") + " mit 2 Punkten aus unbekannter Quelle.", 12.5, false, Theme.SOFT);
    if (!open.isEmpty()) {
      board.heading("Fehlt noch");
      board.text("Offen: Diese hast du sicher noch nicht. Alle lassen sich nachholen, auch aus früheren Akten: per Wegpunkt auf der Weltkarte (Taste U). Doch schon geholt? Aufklappen und auf „Erledigt“ klicken.", 12.5, false, Theme.SOFT);
      board.gap(5);
      bonusRows(open);
    }
    if (!got.isEmpty()) {
      board.heading("Hast du");
      board.text("Geholt: Das Spiel hat es gemeldet, oder du hast es abgehakt.", 12.5, false, Theme.SOFT);
      board.gap(5);
      bonusRows(got);
    }
    var later = app.route().bonuses().stream().filter(s -> !due.contains(s)).toList();
    if (later.isEmpty()) return;
    boolean unfolded = window.isUnfolded(LATER);
    board.link("Spätere Gebiete: " + later.size() + (unfolded ? " ausblenden" : " anzeigen"), 0, window.unfold(LATER));
    if (!unfolded) return;
    board.gap(4);
    bonusRows(later);
  }

  private void bonusRows(List<Guide.Step> list) {
    var unclear = app.route().unclearBonuses();
    for (var step : list) {
      boolean open = window.isOpen(step.key());
      boolean done = app.progress().isDone(step);
      var todo = unclear.contains(step) ? step : app.route().todo(step);
      // Zwei verschiedene Bücher im selben Akt geben dasselbe. Erst der Name dahinter unterscheidet sie.
      boolean isTwice = app.route().bonuses().stream().anyMatch(s -> !s.equals(step) && s.section().act() == step.section().act() && s.get("lohn").equals(step.get("lohn")));
      String name = app.guide().nameOf(step);
      board.card(new Board.Card("", step.get("lohn").isEmpty() ? step.title() : step.get("lohn") + (isTwice ? " · " + name : ""), app.route().headline(todo) + ", " + todo.section().name(), "", done ? "gut" : "", done ? Theme.SOFT : Theme.GOOD), open, () -> window.toggle(step.key()));
      if (open) {
        steps.body(todo, () -> { });
        board.endPanel();
      }
      board.gap(5);
    }
  }

  // ---------- Build ----------

  private void noBuild() {
    board.text("Dafür braucht Vadem einen Build. Dann siehst du hier, welcher Punkt und welcher Skill als Nächstes kommt.", 13, false, Theme.TEXT);
    board.gap(8);
    board.buttons(0, List.of(new Board.Button("Build laden", Board.Look.MAIN, () -> window.show(GuideWindow.Tab.HERO, GuideWindow.BUILD))));
  }

  private void buildPage() {
    var build = app.build();
    board.heading("Build");
    var older = app.builds().older();
    if (older != null) {
      board.notice("Du hattest schon einen Build mit dem Namen „" + older.name() + "“. Ist der neue nur eine neuere Fassung davon?", Theme.TEXT, List.of(new Board.Button("Ja, alten ersetzen", Board.Look.MAIN, app.builds()::replaceOlder),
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
      if (!build.link().isEmpty()) board.link("Seite zum Build öffnen (" + build.site() + ")", 0, () -> app.opener().page(build.link()));
    } else board.text(app.builds().all().isEmpty() ? "Es ist noch keiner geladen." : "Für " + (app.hero().type().isEmpty() ? "diesen Charakter" : app.hero().type()) + " ist noch keiner geladen.", 13, false, Theme.TEXT);
    var others = app.builds().all().stream().filter(b -> b != build).toList();
    if (!others.isEmpty()) {
      board.heading("Zu einem anderen wechseln");
      board.text("Jeder Charakter hat seinen eigenen Build. Ein Klick gilt nur für den, den du gerade spielst.", 12.5, false, Theme.SOFT);
      board.gap(5);
      for (var other : others) {
        String file = app.builds().fileOf(other);
        board.card(new Board.Card("", other.name(), (other.type().isEmpty() ? "" : "Für " + other.type()) + (file.isEmpty() ? "" : (other.type().isEmpty() ? "" : ", ") + file), "", "", app.builds().fits(other) ? Theme.GOLD : Theme.SOFT), false, () -> app.builds().use(other));
        board.gap(5);
      }
    }
    board.heading(build == null ? "Build laden" : "Neuen Build laden");
    board.part("1", "Lade eine Datei mit der Endung .build herunter. Auf mobalytics.gg heißt der Knopf „Build Planner Export“.");
    board.part("2", "Wähl sie hier aus.");
    board.gap(6);
    board.buttons(12, List.of(new Board.Button("Datei auswählen", Board.Look.MAIN, app::chooseBuild)));
    board.heading("Auch im Spiel anzeigen");
    board.part("1", "Leg dieselbe Datei in den Ordner des Spiels.");
    board.gap(6);
    board.buttons(12, List.of(new Board.Button("Ordner öffnen", Board.Look.SECOND, app.opener()::gameBuilds)));
    board.part("2", "Drück im Spiel P, klick oben links auf das blaue Symbol und wähl den Build.");
  }
}
