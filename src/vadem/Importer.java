package vadem;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import vadem.GearCheck.Place;

/**
 * Übernimmt einen Charakter aus Path of Building. Erst entsteht ein Plan, der jede Änderung nennt. Übernommen wird
 * danach genau dieser Plan, und er lässt sich wieder zurücknehmen.
 */
final class Importer {
  enum Kind { NEW, REPLACED, GONE, KEPT }

  record Change(Kind kind, String text) {}

  /**
   * Was sich ändert. codeWins sagt, ob der Code gilt, wo beide etwas anderes wissen. Sonst füllt er nur Lücken. gear
   * sind die neuen Teile, bare die Plätze, die jetzt als leer gelten, skills sind null, wenn sie bleiben. commands
   * kommen in den Verlauf.
   */
  record Plan(Snapshot code, boolean codeWins, List<Change> changes, Map<Place, Item> gear, List<Place> bare, Set<Place> held, Map<String, List<String>> skills, List<String> commands) {
    List<String> texts(Kind kind) {
      return changes.stream().filter(c -> c.kind() == kind).map(Change::text).toList();
    }

    boolean takesSomethingAway() {
      return changes.stream().anyMatch(c -> c.kind() == Kind.REPLACED || c.kind() == Kind.GONE);
    }

    private void add(Kind kind, String text) {
      changes.add(new Change(kind, text));
    }
  }

  private final App app;

  Importer(App app) {
    this.app = app;
  }

  /** Die verteilten Punkte im Passivbaum, ohne Aufstiegsklasse und Boni. */
  List<String> points(Snapshot snapshot) {
    return snapshot.nodes().stream().map(app.tree()::id).filter(id -> id != null && app.tree().isPoint(id)).toList();
  }

  /** Die dauerhaften Boni der Kampagne, die im Passivbaum schon eingetragen sind. */
  List<Guide.Step> bonuses(Snapshot snapshot) {
    return app.route().bonuses().stream().filter(s -> !s.marks().isEmpty() && s.marks().stream().allMatch(m -> snapshot.nodes().contains(m.node()))).toList();
  }

  /**
   * Was Path of Building an Resistenz ausgerechnet hat, verglichen mit dem, was Vadem aus denselben Teilen, Punkten und Boni zusammenzählt. Bei 75 % hört
   * das Spiel auf zu zählen, dann weiß Vadem nur, dass es wenigstens so viel ist.
   */
  private Map<String, Integer> rest(Snapshot code) {
    var out = new LinkedHashMap<String, Integer>();
    if (code.values().isEmpty()) return out;
    String skill = Snapshot.selected(code.sets());
    var hand = WeaponChoice.calculated(code.sets(), skill);
    if (hand == null) hand = WeaponChoice.of(app, skill, code.sets(), code.gear()::get).place();
    out.put("Satz", WeaponChoice.number(hand));
    for (String[] element : GearCheck.ELEMENTS) {
      Integer value = code.values().get(element[0] + "Resist");
      if (value == null || element[1].equals("Chaos")) continue;
      int known = app.advice().resistance(element, code.gear(), points(code), bonuses(code), hand);
      int extra = value + code.values().get(Snapshot.PENALTY) - known;
      out.put(element[0], value >= Advice.MOST_RESISTANCE ? Math.max(0, extra) : extra);
    }
    return out;
  }

  /** So viele Punkte nennt der Code, die weder im Passivbaum noch unter den dauerhaften Boni vorkommen. Punkte der Aufstiegsklasse kennt Vadem nie, mit ihr sagt die Zahl nichts. */
  int unknownPoints(Snapshot snapshot) {
    if (!snapshot.ascendancy().isEmpty()) return 0;
    var marks = app.route().bonuses().stream().flatMap(s -> s.marks().stream()).map(Guide.Mark::node).toList();
    return (int) snapshot.nodes().stream().filter(id -> app.tree().id(id) == null && !marks.contains(id)).count();
  }

  /** Gehört der Code zu einer anderen Klasse? Die lässt sich im Spiel nicht wechseln, also ist es ein anderer Charakter. */
  boolean isForeign(Snapshot snapshot) {
    String mine = app.tiers().baseClass(app.hero().type());
    String theirs = app.tiers().baseClass(snapshot.type());
    return !mine.isEmpty() && !theirs.isEmpty() && !mine.equals(theirs);
  }

  /** Ein Code trägt kein Datum. Ab diesem Level ist er sicher neuer als alles, was Vadem weiß, darunter kann er älter sein. */
  boolean mayBeOlder(Snapshot snapshot) {
    return snapshot.level() <= app.hero().level();
  }

  /** Auf demselben Level ist der Code meist gerade erst entstanden, auf einem niedrigeren sicher von früher. */
  boolean isLikelyNewer(Snapshot snapshot) {
    return snapshot.level() >= app.hero().level();
  }

  // ---------- Der Plan ----------

  Plan plan(Snapshot code, boolean codeWins) {
    return plan(code, codeWins, false);
  }

  /** wearsNothing: Der Spieler hat bestätigt, dass er wirklich nichts trägt. Sonst sagen lauter leere Plätze nichts. */
  Plan plan(Snapshot code, boolean codeWins, boolean wearsNothing) {
    var skills = code.skills().isEmpty() || !codeWins && !app.own().skills().isEmpty() ? null : new LinkedHashMap<>(code.skills());
    // Nennt der Code einen Skill ohne lesbaren Namen, kann es jeder von denen sein, die sonst wegfielen.
    var doubtful = skills == null || code.blurred() == 0 ? List.<String>of() : app.own().skills().keySet().stream().filter(s -> !code.skills().containsKey(s)).toList();
    for (String skill : doubtful) skills.put(skill, app.own().skills().get(skill));
    var plan = new Plan(code, codeWins, new ArrayList<>(), new LinkedHashMap<>(), new ArrayList<>(), EnumSet.noneOf(Place.class), skills, new ArrayList<>());
    if (!code.gear().isEmpty() || code.isAllEmpty() && wearsNothing) gear(plan);
    if (!code.skills().isEmpty()) skills(plan);
    if (!doubtful.isEmpty()) plan.add(Kind.KEPT, "Skills: " + String.join(", ", doubtful) + ". Im Code ist ein Skill nicht lesbar, vielleicht dieser.");
    if (!code.nodes().isEmpty()) tree(plan);
    if (!code.ascendancy().isEmpty() && !app.progress().isAscended()) {
      plan.add(Kind.NEW, "Aufstiegsklasse " + code.ascendancy());
      plan.commands().add("aufstieg");
    }
    // Ein älteres Path of Building kennt die Boni nicht. Steht kein einziger im Code, sagt das nichts darüber, welche fehlen.
    var has = bonuses(code);
    if (!has.isEmpty()) ticks(plan, has);
    return plan;
  }

  /** Eine ausgelassene zweite Hand oder ein fehlender Charm darf durch den Teilimport nicht verloren gehen. */
  private void checkGroups(Plan plan) {
    var parts = new EnumMap<Place, Item>(Place.class);
    plan.code().gear().forEach((p, item) -> {
      if (plan.codeWins() || app.own().saved(p) == null) parts.put(p, item);
    });
    if (plan.codeWins()) for (var p : plan.code().empty()) parts.put(p, null);
    var points = new LinkedHashSet<>(points(plan.code()));
    if (points.isEmpty() || !plan.codeWins()) {
      if (!plan.codeWins() && app.progress().isEveryPointKnown() && !app.progress().spentPoints().isEmpty()) points.clear();
      points.addAll(app.progress().passives());
    }
    var next = new GearPlan(app.own(), app.gearCheck(), points, parts);
    for (var conflict : next.conflicts()) {
      var place = conflict.place();
      if (place.isOffhand()) {
        plan.held().add(place);
        plan.held().add(place.otherHand());
        plan.add(Kind.KEPT, BuildAnalysis.set(place) + " bleibt unverändert. " + conflict.message());
      } else {
        plan.held().add(Place.BELT);
        plan.held().addAll(Place.CHARMS);
        plan.add(Kind.KEPT, "Gürtel und Charms bleiben unverändert. " + conflict.message());
      }
    }
  }

  private void gear(Plan plan) {
    var own = app.own();
    checkGroups(plan);
    int fresh = 0;
    for (var place : Place.values()) {
      if (plan.held().contains(place)) continue;
      var now = own.saved(place);
      var next = plan.code().gear().get(place);
      if (next == null && !plan.code().empty().contains(place)) {
        // Fehlt der Platz im Code oder führt er ins Leere, sagt das nichts darüber, was der Charakter trägt.
        if (now != null) plan.add(Kind.KEPT, place.title + ": " + now.name() + (plan.code().broken().contains(place) ? ". Der Code verweist auf ein Teil, das darin fehlt." : ". Der Code sagt nichts zu diesem Platz."));
        continue;
      }
      if (now == null && next == null) {
        if (place.isUsual() && plan.codeWins() && !own.isBare(place)) plan.bare().add(place);
      } else if (now == null) {
        fresh++;
        plan.gear().put(place, next);
      } else if (next == null) {
        if (plan.codeWins()) plan.bare().add(place);
        plan.add(plan.codeWins() ? Kind.GONE : Kind.KEPT, place.title + ": " + now.name() + (plan.codeWins() ? ". Im Code ist der Platz leer." : ""));
      } else if (!isSame(now, next)) {
        if (plan.codeWins()) plan.gear().put(place, next);
        boolean renamed = !now.name().equals(next.name());
        plan.add(plan.codeWins() ? Kind.REPLACED : Kind.KEPT, place.title + ": " + now.name() + (!plan.codeWins() ? "" : renamed ? " durch " + next.name() : ", die Werte sind andere"));
      }
    }
    if (fresh > 0) plan.changes().addFirst(new Change(Kind.NEW, fresh + (fresh == 1 ? " Teil" : " Teile") + " deiner Ausrüstung"));
    if (!plan.bare().isEmpty()) {
      var empty = plan.bare().stream().filter(p -> own.worn(p) == null).map(p -> p.title).toList();
      if (!empty.isEmpty()) plan.add(Kind.NEW, "Dort trägst du nichts: " + String.join(", ", empty));
    }
  }

  /** Aus dem Spiel kopiert und aus Path of Building liest sich dasselbe Teil etwas anders. Es zählen Name und Werte. */
  private static boolean isSame(Item now, Item next) {
    return now.name().equals(next.name()) && now.charmLimit() == next.charmLimit() && now.quality() == next.quality() && now.sockets() == next.sockets() && now.runes().equals(next.runes())
        && GearCheck.compare(List.of(now), next).isEmpty() && GearCheck.open(List.of(now), next, false).isEmpty();
  }

  private void skills(Plan plan) {
    var now = app.own().skills();
    var next = plan.skills() == null ? plan.code().skills() : plan.skills();
    if (now.isEmpty()) plan.add(Kind.NEW, "Skills: " + String.join(", ", next.keySet()));
    else if (!plan.codeWins()) {
      if (!now.equals(next)) plan.add(Kind.KEPT, "Deine Skills: " + String.join(", ", now.keySet()));
    } else {
      list(plan, Kind.NEW, "Skills: ", next.keySet().stream().filter(s -> !now.containsKey(s)).toList());
      var levels = app.own().skillLevels();
      list(plan, Kind.REPLACED, "Gem-Stufe von ", plan.code().levels().entrySet().stream()
          .filter(e -> now.containsKey(e.getKey()) && !e.getValue().equals(levels.get(e.getKey())))
          .map(e -> e.getKey() + " auf " + e.getValue()).toList());
      list(plan, Kind.REPLACED, "Support Gems in ", next.keySet().stream().filter(s -> now.containsKey(s) && !now.get(s).equals(next.get(s))).toList());
      list(plan, Kind.GONE, "Skills: ", now.keySet().stream().filter(s -> !next.containsKey(s)).toList());
    }
  }

  private static void list(Plan plan, Kind kind, String start, List<String> names) {
    if (!names.isEmpty()) plan.add(kind, start + String.join(", ", names));
  }

  private void tree(Plan plan) {
    var next = new LinkedHashSet<>(points(plan.code()));
    var now = app.progress().spentPoints();
    if (next.isEmpty() || next.equals(now)) return;
    boolean known = !now.isEmpty();
    if (!plan.codeWins() && known) {
      // Hat Vadem jeden verteilten Punkt gesehen, bleibt es dabei. Sonst ergänzt der Code, was vorher war.
      if (app.progress().isEveryPointKnown()) {
        plan.add(Kind.KEPT, "Passivbaum mit " + amount(now.size()) + (now.size() == 1 ? "" : "n"));
        return;
      }
      next.addAll(now);
      if (next.equals(now)) return;
      plan.add(Kind.NEW, "Passivbaum: " + amount(next.size() - now.size()) + " dazu");
    } else plan.add(known ? Kind.REPLACED : Kind.NEW, "Passivbaum: " + (known ? "bisher " + amount(now.size()) + ", im Code " + next.size() : amount(next.size())));
    plan.commands().add("punkte " + String.join(" ", next));
  }

  private static String amount(int points) {
    return points + (points == 1 ? " Punkt" : " Punkte");
  }

  /** Was das Spiel selbst gemeldet hat, öffnet kein Code wieder. Nur ein eigener Haken kann falsch gewesen sein. */
  private void ticks(Plan plan, List<Guide.Step> has) {
    var progress = app.progress();
    var fresh = new ArrayList<Guide.Step>();
    int missing = 0;
    for (var step : app.route().bonuses()) {
      if (step.marks().isEmpty()) continue;
      boolean done = progress.isDone(step);
      if (has.contains(step)) {
        if (done) continue;
        fresh.add(step);
        plan.commands().add("haken " + step.key());
      } else if (done && progress.isTold(step)) plan.add(Kind.KEPT, bonus(step) + ". Das Spiel hat den Bonus gemeldet.");
      else if (done && plan.codeWins()) {
        plan.add(Kind.GONE, bonus(step) + " gilt wieder als offen. Im Code fehlt er.");
        plan.commands().add("offen " + step.key());
      } else if (done) plan.add(Kind.KEPT, bonus(step));
      else if (plan.codeWins() && app.route().unclearBonuses().contains(step)) {
        missing++;
        plan.commands().add("fehlt " + step.key());
      }
    }
    if (!fresh.isEmpty()) plan.add(Kind.NEW, "Boni: " + fresh.stream().map(Importer::bonus).collect(Collectors.joining(", ")));
    if (missing > 0) plan.add(Kind.NEW, missing == 1 ? "1 Bonus fehlt dir noch" : missing + " Boni fehlen dir noch");
  }

  private static String bonus(Guide.Step step) {
    return step.get("lohn").isEmpty() ? step.title() : step.get("lohn") + " (" + step.title() + ")";
  }

  // ---------- Übernehmen ----------

  boolean take(Plan plan, String code) {
    var changes = app.own().importChanges(plan, code, rest(plan.code()));
    boolean taken = app.session().remember("einlesen\t" + String.join("\t", plan.commands()), changes);
    app.refresh();
    return taken;
  }

  boolean canUndo() {
    return app.own().canUndo();
  }

  /** Stellt den Stand vor dem letzten Einlesen wieder her. Was der Spieler oder das Spiel seitdem geändert hat, bleibt. */
  boolean undo() {
    if (!canUndo()) return false;
    var changes = app.own().undoChanges();
    String problem = app.own().undoConflict(changes);
    boolean restored = problem.isEmpty() && app.session().remember(Hero.UNDO, changes);
    if (!problem.isEmpty()) app.messages().hint("Einlesen bleibt erhalten. " + problem
        + (app.own().canUndoCapture() ? " Nimm zuerst die letzte Erfassung zurück oder ändere den Platz." : " Prüfe den Platz unter Ausrüstung."));
    app.refresh();
    return restored;
  }
}
