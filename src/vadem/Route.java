package vadem;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Was gerade ansteht: verbindet Anleitung und Spielstand. */
record Route(Guide guide, Progress progress) {
  private static final int MANY_DEATHS = 2;
  private static final int FAR_BEHIND = 3;
  static final String LOOK_UP = "Drück im Spiel P. In der Mitte des Passivbaums liegen rund um das Bild deiner Klasse kleine Symbole, eins für jeden Bonus der Kampagne. ";

  /** Offene Schritte im Gebiet, in dem man steht. */
  List<Guide.Step> here(boolean story) {
    return sectionsHere().filter(s -> !story || !waitsForBoss(s)).flatMap(s -> s.steps().stream()).filter(s -> s.isStory() == story && progress.isOpen(s)).toList();
  }

  /** Wer vor dem Endboss noch einmal in die Stadt geht, soll dort nicht schon abreisen. Gilt nur, wenn das Spiel den Sieg meldet. */
  private boolean waitsForBoss(Guide.Section town) {
    return town.isTown() && guide.sections().stream().filter(s -> s.act() == town.act() && s.index() < town.index()).flatMap(s -> s.steps().stream())
        .anyMatch(s -> !s.get("check").isEmpty() && !s.get("fertig").isEmpty() && progress.isOpen(s));
  }

  List<Guide.Step> doneHere(boolean story) {
    return sectionsHere().filter(progress::isVisible).flatMap(s -> s.steps().stream())
        .filter(s -> s.isStory() == story && progress.isVisible(s) && progress.isDone(s)).toList();
  }

  private Stream<Guide.Section> sectionsHere() {
    return guide.sections().stream().filter(s -> !progress.isInHideout() && s.id().equals(progress.zone));
  }

  // ---------- Endgame ----------

  boolean isEndgame() {
    return act() == Atlas.ACT;
  }

  /** Eine Karte, zu der die Anleitung nichts Eigenes sagt. */
  boolean isInOrdinaryMap() {
    return !isInTown() && Atlas.isMap(progress.zone) && guide.sections().stream().noneMatch(s -> s.id().equals(progress.zone));
  }

  /** Was sich neben der Hauptquest lohnt und nicht an einer bestimmten Karte hängt. In den Karten der Hauptquest würde es nur ablenken. */
  List<Guide.Step> besideQuest() {
    return !isEndgame() || !isInTown() && !isInOrdinaryMap() ? List.of()
        : guide.sections().stream().filter(Guide.Section::isAnyMap).flatMap(s -> s.steps().stream()).filter(s -> !s.isStory() && progress.isOpen(s)).toList();
  }

  /** Wie es mit der Hauptquest weitergeht. Anders als in der Kampagne zählt nur die Reihenfolge der Anleitung, denn dazwischen liegen viele andere Karten. */
  private List<Guide.Step> quest() {
    var open = questSteps().filter(s -> progress.isOpen(s) && !isHere(s.section())).toList();
    if (open.isEmpty()) return List.of();
    var first = open.getFirst().section();
    String group = first.get("gruppe");
    return open.stream().filter(s -> s.section().equals(first) || !group.isEmpty() && s.section().get("gruppe").equals(group)
        && open.stream().noneMatch(o -> o.section().id().equals(s.section().get("von")))).toList();
  }

  /** Alle Schritte der Hauptquest im Endgame. */
  Stream<Guide.Step> questSteps() {
    return guide.sections().stream().filter(s -> s.act() == Atlas.ACT).flatMap(s -> s.steps().stream()).filter(Guide.Step::isStory);
  }

  private boolean isHere(Guide.Section section) {
    return !progress.isInHideout() && section.id().equals(progress.zone);
  }

  /** Ein Schritt in einer Karte der Hauptquest, aus der man gerade kommt, oder null. Das Spiel meldet nicht, ob man dort fertig geworden ist. */
  Guide.Step justLeft() {
    return !isEndgame() ? null : questSteps().filter(s -> !s.section().isTown() && !s.section().isAnyMap() && !isHere(s.section()))
        .filter(s -> progress.isOpen(s) && !progress.isDenied(s) && progress.wasIn(s.section())).findFirst().orElse(null);
  }

  // ---------- Wo es weitergeht ----------

  boolean isInTown() {
    return progress.isInTown();
  }

  int act() {
    return progress.act();
  }

  /** Offene Schritte der Hauptquest in anderen Gebieten: Liegengebliebenes und der nächste Schritt. */
  List<Guide.Step> elsewhere() {
    if (isEndgame()) return here(true).isEmpty() ? quest() : List.of();
    var here = here(true);
    var open = guide.sections().stream()
        .filter(s -> !Progress.isSide(s) && !s.id().equals(progress.zone)).flatMap(s -> s.steps().stream())
        .filter(s -> s.isStory() && progress.isOpen(s)).toList();
    int end = here.isEmpty() ? -1 : here.getFirst().section().index() - 1;
    var side = sideParent();
    if (side != null) end = Math.min(end, side.index() - 1);
    String group = "";
    if (here.isEmpty())
      for (var step : open) if (step.section().index() >= progress.reached()) {
        end = step.section().index();
        group = step.section().get("gruppe");
        break;
      }
    var out = new ArrayList<Guide.Step>();
    for (var step : open) {
      var section = step.section();
      boolean sameGroup = !group.isEmpty() && section.get("gruppe").equals(group)
          && open.stream().noneMatch(o -> o.section().id().equals(section.get("von")) && o.section().get("gruppe").equals(section.get("gruppe")));
      if (section.index() <= end && (group.isEmpty() || !section.get("gruppe").equals(group)) || sameGroup) out.add(step);
    }
    return out;
  }

  /** Der eine Schritt, der als Nächstes dran ist, oder null nach dem Ende der Kampagne. */
  Guide.Step next() {
    var here = here(true);
    if (!here.isEmpty()) return here.getFirst();
    var elsewhere = elsewhere();
    if (isEndgame()) return elsewhere.isEmpty() ? null : elsewhere.getFirst();
    return elsewhere.stream().filter(s -> s.section().index() >= progress.reached()).findFirst()
        .orElse(elsewhere.isEmpty() ? null : elsewhere.getFirst());
  }

  /** In Nebengebieten der Hauptquest: der Abschnitt, in den man danach zurückgeht. */
  Guide.Section sideParent() {
    for (var section : guide.sections()) if (section.id().equals(progress.zone) && Progress.isSide(section))
      for (var parent : guide.sections()) if (parent.id().equals(section.get("von"))) return parent;
    return null;
  }

  /** Der nächste Schritt der Hauptquest, der noch nicht in der Liste steht. */
  Guide.Step after(List<Guide.Step> shown) {
    int last = shown.stream().mapToInt(s -> s.section().index()).max().orElse(0);
    for (var section : guide.sections()) {
      if (section.index() < last || Progress.isSide(section) || !section.isPlace()) continue;
      for (var step : section.steps()) if (step.isStory() && !shown.contains(step) && !progress.isDone(step)) return step;
    }
    return null;
  }

  /** Der letzte geschaffte Schritt der Hauptquest. */
  Guide.Step lastDone() {
    Guide.Step last = null;
    for (var section : guide.sections()) {
      if (section.index() > progress.reached() || !section.isPlace()) continue;
      for (var step : section.steps()) if (step.isStory() && progress.isVisible(step) && progress.isDone(step)) last = step;
    }
    return last;
  }

  List<Guide.Step> bonuses() {
    return guide.sections().stream().flatMap(s -> s.steps().stream()).filter(Guide.Step::isBonus).toList();
  }

  /** Dauerhafte Boni aus Gebieten, die schon dran waren und sicher noch fehlen. */
  List<Guide.Step> missedBonuses() {
    return passedBonuses().filter(progress::isMissing).toList();
  }

  /** Ein Bonus, zu dem das Spiel nichts meldet und zu dem noch niemand gefragt wurde, oder null. */
  Guide.Step openQuestion() {
    return unclearBonuses().stream().findFirst().orElse(null);
  }

  /** Wo man im Spiel nachsieht, ob man einen Bonus schon hat. */
  static String lookUp(Guide.Step step) {
    if (!step.get("nachsehen").isEmpty()) return step.get("nachsehen");
    var names = step.marks().stream().map(m -> "„" + m.name() + "“").toList();
    return LOOK_UP + "Halte die Maus darauf. Findest du " + String.join(", ", names) + ", hast du " + (names.size() == 1 ? "ihn." : "alle.");
  }

  /** Boni aus verlassenen Gebieten, bei denen offen ist, ob der Spieler sie hat. */
  List<Guide.Step> unclearBonuses() {
    return passedBonuses().filter(s -> !progress.isMissing(s)).toList();
  }

  private Stream<Guide.Step> passedBonuses() {
    return bonuses().stream().filter(step -> {
      var section = step.section();
      if (section.id().equals(progress.zone) || section.isTown() || !progress.isOpen(step)) return false;
      return progress.isPassed(section) || progress.wasVisited(section.id());
    });
  }

  /** Der Endboss des Akts, solange er lebt, sonst null. */
  Guide.Step boss() {
    return guide.sections().stream().filter(s -> s.act() == act()).flatMap(s -> s.steps().stream()).filter(s -> !s.get("check").isEmpty() && progress.isOpen(s)).findFirst().orElse(null);
  }

  String townName() {
    return guide.nameOf(isEndgame() ? Atlas.TOWN : "G" + act() + "_town");
  }

  /** Der Ort, an dem man steht, in Worten. */
  String placeName() {
    return progress.isInHideout() ? "Hideout" : guide.nameOf(progress.zone);
  }

  /** Das Gebiet, an dem man hängt, oder null. In der Stadt gilt das noch weiter, denn dort lässt sich etwas ändern. */
  Guide.Section stuck() {
    if (progress.deaths() < MANY_DEATHS) return null;
    String zone = progress.fightZone();
    return guide.sections().stream().filter(s -> s.id().equals(zone) && progress.isVisible(s)).reduce((a, b) -> b)
        .orElseGet(() -> Atlas.isMap(zone) ? new Guide.Section(-1, zone, guide.nameOf(zone), Map.of(), List.of()) : null);
  }

  /** So viele Level fehlen für das Gebiet, 0 wenn es passt. */
  int levelsBehind() {
    int behind = progress.zoneLevel - progress.level;
    return progress.zone.isEmpty() || isInTown() || progress.level == 0 || behind <= FAR_BEHIND ? 0 : behind;
  }

  /** Woran man merkt, dass der Schritt fertig ist. */
  String finish(Guide.Step step) {
    if (!step.get("ende").isEmpty()) return step.get("ende");
    if (isWayOut(step)) return "Sobald du in " + guide.nameOf(step.section().get("weiter")) + " bist. Das hakt sich selbst ab.";
    if (!step.get("quest").isEmpty()) return "Rechts in der Questliste steht bei „" + step.get("quest") + "“ ein neuer Satz.";
    return step.isStory() ? "Rechts in der Questliste steht ein neuer Satz." : "";
  }

  private static boolean isWayOut(Guide.Step step) {
    return step.title().matches(".*(Eingang|Ausgang|Weiter|Durch|Abstieg).*") && !step.section().get("weiter").isEmpty();
  }

  /** Wie man in das Gebiet kommt, je nachdem was schon besucht wurde. */
  String travel(Guide.Section target) {
    String name = target.name();
    if (!target.get("hin").isEmpty()) return target.get("hin");
    if (target.isTown()) return "Portal in die Stadt, nach " + name + ".";
    String from = target.get("von");
    if (progress.wasVisited(target.id()) && !target.get("wp").equals("nein"))
      return "Wegpunkt „" + name + "“ auf der Weltkarte anklicken." + (from.isEmpty() ? "" : " Fehlt er dir, dann zu Fuß über " + guide.nameOf(from) + ".");
    if (!target.get("reise").isEmpty()) return target.get("reise") + ", Ziel " + name + ".";
    if (from.isEmpty()) return "Nach " + name + ".";
    if (from.equals(progress.zone)) return "Von hier zu Fuß nach " + name + ".";
    return "Wegpunkt „" + guide.nameOf(from) + "“, von dort zu Fuß nach " + name + ".";
  }

  /** Orte auf der Kartenskizze, um die es in diesem Schritt geht. Nennt der Schritt keinen, bleibt es leer, denn ein geratenes Ziel schickt weg. */
  Set<Maps.Place> targets(Guide.Step step, Maps.Sketch sketch) {
    String fixed = step.get("karte");
    if (!fixed.isEmpty()) {
      var wanted = List.of(fixed.split(", "));
      return sketch.places().stream().filter(p -> wanted.contains(p.name()) || wanted.contains(p.type())).collect(Collectors.toSet());
    }
    for (String text : List.of(step.title(), step.get("tun"), step.get("weg"))) {
      var found = named(text, sketch);
      if (!found.isEmpty()) return found;
    }
    return Set.of();
  }

  /** Geht es woanders weiter: der Ausgang dorthin, sonst der Wegpunkt. */
  Set<Maps.Place> wayTo(Guide.Step step, Maps.Sketch sketch) {
    if (step == null) return Set.of();
    for (String name : List.of(step.section().name(), guide.nameOf(step.section().get("von")))) {
      var found = named(name, sketch);
      if (!found.isEmpty()) return found;
    }
    return sketch.places().stream().filter(p -> p.type().equals("wegpunkt")).collect(Collectors.toSet());
  }

  /** Auf der Skizze schon erledigt: jeder Schritt zu diesem Ort ist abgehakt. */
  boolean isDone(Maps.Place place, Maps.Sketch sketch) {
    if (Set.of("eingang", "start", "wegpunkt", "checkpoint").contains(place.type())) return false;
    var steps = sectionsHere().filter(progress::isVisible).flatMap(s -> s.steps().stream()).filter(s -> targets(s, sketch).contains(place)).toList();
    return !steps.isEmpty() && steps.stream().allMatch(progress::isDone);
  }

  /** Lange Namen zuerst, damit "Deshar" nicht in "The Spires of Deshar" gefunden wird. */
  private static Set<Maps.Place> named(String text, Maps.Sketch sketch) {
    var out = new HashSet<Maps.Place>();
    String rest = text;
    var names = sketch.places().stream().map(p -> core(p.name())).filter(n -> n.length() > 2).distinct()
        .sorted(Comparator.comparingInt(String::length).reversed()).toList();
    for (String name : names) {
      if (!rest.contains(name)) continue;
      rest = rest.replace(name, "");
      for (var place : sketch.places()) if (core(place.name()).equals(name)) out.add(place);
    }
    return out;
  }

  /** Auch ohne "The" davor, weil die Anleitung das je nach Satz weglässt. */
  private static String core(String name) {
    return name.startsWith("The ") ? name.substring(4) : name;
  }
}
