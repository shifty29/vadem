package vadem;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Was gerade ansteht: verbindet Anleitung und Spielstand. */
record Route(Guide guide, Progress progress) {
  private static final int MANY_DEATHS = 2;
  private static final int FAR_BEHIND = 3;
  /** So viele Zeichen passen im kleinen Fenster in zwei Zeilen. */
  private static final int NOTE = 72;
  /** Wo man nachsieht: Boni mit eigenem Symbol stehen im Ring des Passivbaums, Punkte haben dort keins und stehen nur auf der Weltkarte. */
  static final String IN_RING = "Drück im Spiel P. In der Mitte des Passivbaums liegen rund um das Bild deiner Klasse kleine Symbole für dauerhafte Boni. ";
  static final String ON_MAP = "Öffne im Spiel die Weltkarte (Taste U). Orte mit dauerhaftem Bonus haben dort ein kleines Zeichen. ";

  /** Offene Schritte im Gebiet, in dem man steht. */
  List<Guide.Step> here(boolean story) {
    return sectionsHere().flatMap(s -> s.steps().stream()).filter(s -> s.isStory() == story && progress.isOpen(s) && !isProbablyGiven(s)).toList();
  }

  /** Was das Spiel nicht meldet und wonach Vadem hier fragt: ein Kampf, aus dem man gerade kommt, oder eine Abgabe von einem früheren Besuch. Sonst null. */
  Guide.Step unsure() {
    var fight = unsureFight();
    return fight != null ? fight : sectionsHere().flatMap(s -> s.steps().stream()).filter(s -> progress.isOpen(s) && isProbablyGiven(s)).findFirst().orElse(null);
  }

  /**
   * Eine Abgabe, die kein Satz des Spiels bestätigt. War man seitdem schon einmal hier und ist wieder losgezogen, ist sie
   * meistens erledigt. Dann fragt Vadem nur noch danach, statt sie bei jedem Besuch als nächsten Schritt zu zeigen.
   */
  private boolean isProbablyGiven(Guide.Step step) {
    return step.isStory() && step.section().isTown() && step.get("bleibt").equals("ja") && !step.get("frage").isEmpty() && !progress.isDenied(step) && (progress.visitedAndLeft(step) || wentOn(step));
  }

  /** Im Endgame: War man schon in einer Karte der Hauptquest, die erst danach kommt? */
  private boolean wentOn(Guide.Step step) {
    return isEndgame() && guide.sections().stream().anyMatch(s -> s.index() > step.section().index() && s.hasStory() && Atlas.isMap(s.id()) && progress.wasVisited(s.id()));
  }

  /**
   * Ein Kampf aus einem Gebiet, aus dem man gerade kommt und dessen Ausgang das Spiel nicht meldet, oder null. Danach
   * fragt Vadem, statt einen Sieg anzunehmen. Wer nur kurz hineingesehen hat, wird nicht gefragt. Sind es mehrere,
   * kommt der aus dem zuletzt besuchten Gebiet zuerst.
   */
  private Guide.Step unsureFight() {
    if (isEndgame() || !guide.asksIn(progress.zone)) return null;
    return guide.sections().stream().filter(s -> s.act() < Atlas.ACT && !s.id().equals(progress.zone) && progress.wasIn(s)).flatMap(s -> s.steps().stream())
        .filter(s -> s.isStory() && !s.get("frage").isEmpty() && progress.isOpen(s) && !progress.isDenied(s) && wasReached(s))
        .filter(s -> guide.isTrusted(s) ? progress.hasLost(s.section().id()) : progress.hasFought(s.section().id()))
        .max(Comparator.comparingInt(s -> progress.lastVisit(s.section().id()))).orElse(null);
  }

  /**
   * Kam alles, was das Spiel vor diesem Kampf meldet? Sonst war man noch gar nicht dort. Was erst mit demselben Satz
   * endet wie der Kampf selbst, sagt darüber nichts.
   */
  private boolean wasReached(Guide.Step fight) {
    return fight.section().steps().stream().takeWhile(s -> !s.equals(fight)).noneMatch(s -> s.isStory() && !s.get("fertig").isEmpty() && !s.get("fertig").equals(fight.get("fertig")) && progress.isOpen(s));
  }

  List<Guide.Step> doneHere(boolean story) {
    return sectionsHere().filter(progress::isVisible).flatMap(s -> s.steps().stream())
        .filter(s -> s.isStory() == story && progress.isVisible(s) && progress.isDone(s)).toList();
  }

  /** In der Stadt: was man im Gebiet davor selbst abgehakt hat. So lässt sich ein falsches „Ja, weiter“ gleich zurücknehmen. */
  List<Guide.Step> tickedBefore() {
    return !isInTown() || isEndgame() ? List.of() : guide.sections().stream().filter(s -> s.id().equals(progress.lastField())).flatMap(s -> s.steps().stream()).filter(s -> s.isStory() && progress.isTicked(s)).toList();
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
    var open = questSteps().filter(s -> progress.isOpen(s) && !isHere(s.section()) && !isProbablyGiven(s)).toList();
    if (open.isEmpty()) return List.of();
    var first = open.getFirst().section();
    String group = first.get("gruppe");
    return open.stream().filter(s -> s.section().equals(first) || !group.isEmpty() && s.section().get("gruppe").equals(group)
        && open.stream().noneMatch(o -> o.section().id().equals(s.section().get("von")))).toList();
  }

  /** Der nächste Schritt der Hauptquest, für den man eine Karte öffnet, oder null. */
  Guide.Step nextMap() {
    return questSteps().filter(s -> progress.isOpen(s) && (Atlas.isMap(s.section().id()) || neededTier(s) > 0)).findFirst().orElse(null);
  }

  /** Ab welcher Stufe ein Waystone für diesen Schritt der Hauptquest reicht, 0 wenn jede reicht. */
  static int neededTier(Guide.Step step) {
    var played = Pattern.compile("^stufe (\\d+)$").matcher(step.get("fertig"));
    return played.find() ? Integer.parseInt(played.group(1)) : step.section().get("waystone").isEmpty() ? 0 : Integer.parseInt(step.section().get("waystone"));
  }

  /** Alle Schritte der Hauptquest im Endgame. */
  Stream<Guide.Step> questSteps() {
    return guide.sections().stream().filter(s -> s.act() == Atlas.ACT).flatMap(s -> s.steps().stream()).filter(Guide.Step::isStory);
  }

  private boolean isHere(Guide.Section section) {
    return !progress.isInHideout() && section.id().equals(progress.zone);
  }

  /**
   * Ein Schritt, den man in der Karte schaffen konnte, aus der man gerade kommt, oder null. Dass man dort war und wieder
   * draußen ist, sagt nichts darüber, ob der Boss tot ist. Das Spiel meldet weder Sieg noch Rückzug, also fragt Vadem.
   */
  Guide.Step justLeft() {
    return !isEndgame() ? null : questSteps().filter(s -> !s.section().isTown() && !isHere(s.section()) && progress.isOpen(s) && !progress.isDenied(s))
        .filter(s -> s.section().isAnyMap() ? !s.get("frage").isEmpty() && isInTown() && Atlas.isMap(progress.lastField()) : progress.wasIn(s.section())).findFirst().orElse(null);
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
    var open = openElsewhere();
    int end = here.isEmpty() ? -1 : here.getFirst().section().index() - 1;
    var side = sideParent();
    if (side != null) end = Math.min(end, side.index() - 1);
    String group = "";
    var ahead = here.isEmpty() ? ahead(open) : null;
    if (ahead != null) {
      end = ahead.section().index();
      group = ahead.section().get("gruppe");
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

  private List<Guide.Step> openElsewhere() {
    return guide.sections().stream().filter(s -> !Progress.isSide(s) && !s.id().equals(progress.zone)).flatMap(s -> s.steps().stream()).filter(s -> s.isStory() && progress.isOpen(s)).toList();
  }

  /** Der eine Schritt, der als Nächstes dran ist, oder null nach dem Ende der Kampagne. */
  Guide.Step next() {
    var trial = trial();
    if (trial != null) return trial;
    var here = here(true);
    if (!here.isEmpty()) return here.getFirst();
    var elsewhere = elsewhere();
    if (isEndgame()) return elsewhere.isEmpty() ? null : elsewhere.getFirst();
    return ahead(elsewhere);
  }

  /**
   * Womit es in einem Nebengebiet losgeht, solange dort noch ein dauerhafter Bonus offen ist, sonst null. Wer dort steht, ist
   * dafür hingegangen, und die Story geht woanders weiter. Führt erst ein anderer Schritt zum Bonus, ist der dran.
   * Wo der Kampf schon gewonnen ist, geht das andere vor.
   */
  Guide.Step side() {
    if (isEndgame() || isInTown() || trial() != null || sectionsHere().anyMatch(Guide.Section::hasStory)) return null;
    var open = here(false);
    return open.stream().allMatch(s -> bonusOf(s) == null) ? null : open.stream().filter(s -> s.kind() == Guide.Kind.LOHNT).min(Comparator.comparing(progress::isHalfway)).orElse(null);
  }

  // ---------- Das eigene Ziel ----------

  /**
   * Was groß dasteht. Ohne eigenes Ziel ist es der Bonus in einem Nebengebiet, sonst der nächste Schritt der Hauptquest. Mit
   * Ziel ist es der Weg dorthin, egal wohin man inzwischen gelaufen ist. Null nach dem Ende der Kampagne.
   */
  Lead lead() {
    var goal = progress.aim();
    if (goal == null) return withoutAim();
    var step = towards(goal);
    boolean isGoalUndecided = progress.isUndecided(goal);
    // Eine Prüfung betritt niemand aus Versehen. Wer drin steht, bleibt dabei, und das Ziel wartet.
    var trial = trial();
    var detour = trial != null && !guide.chain(goal).contains(trial) ? trial : progress.detour();
    if (detour != null) {
      var next = towards(detour);
      boolean isUndecided = progress.isUndecided(detour);
      if (isHere(next) || (isGoalUndecided ? isUndecided : !isHere(step))) return isUndecided ? check(Lead.Kind.DETOUR, detour) : asksOnTheWay(next, detour) ? ask(Lead.Kind.DETOUR, next, detour)
          : new Lead(Lead.Kind.DETOUR, next, detour, title(next, detour), way(next) == Lead.Way.HERE ? brief(next.get("kurz"), "Danach zurück zu " + guide.nameOf(goal) + ".") : "Danach zurück zu " + guide.nameOf(goal) + ".", null, way(next));
    }
    if (isGoalUndecided) return check(Lead.Kind.AIM, goal);
    var story = next();
    if (story != null && (step.isStory() || isBehindStory(step, story))) return new Lead(Lead.Kind.MAIN, story, goal, headline(story), "Das führt auch zu deinem Ziel: " + guide.nameOf(goal) + ".", null, way(story));
    if (isPassingBy(step)) return new Lead(Lead.Kind.AIM, step, goal, "Wegpunkt mitnehmen", title(step, goal) + ".", null, Lead.Way.WAYPOINT);
    if (asksOnTheWay(step, goal)) return ask(Lead.Kind.AIM, step, goal);
    var offer = offer(goal, step);
    return new Lead(Lead.Kind.AIM, step, goal, title(step, goal), isHere(step) ? alongside(step, story, offer) : offer == null ? "" : opportunity(offer), offer, way(step));
  }

  /** Rat und Rückweg zusammen, wenn beides in zwei kurze Zeilen passt. Sonst ist der Rat wichtiger. */
  private static String brief(String advice, String back) {
    return advice.isEmpty() || back.isEmpty() ? advice + back : advice.length() + back.length() < NOTE ? advice + " " + back : advice;
  }

  /** Vielleicht hat er es schon. Dann schickt ihn niemand los, und abgehakt ist es deshalb auch nicht. Das gilt für das Ziel und für den Abstecher gleich. */
  private Lead check(Lead.Kind kind, Guide.Step goal) {
    return new Lead(kind, goal, goal, guide.nameOf(goal) + ": erst nachsehen", goal.proof(), null, Lead.Way.CHECK);
  }

  /** Erst die Frage nach dem Fundstück. Mit „Ja“ geht es zur Abgabe, mit „Nein“ zum Fundort. */
  private Lead ask(Lead.Kind kind, Guide.Step step, Guide.Step goal) {
    return new Lead(kind, step, goal, goal.get("dabei"), isCarried(goal) ? "Dein Inventar zeigt es." : "Die Questliste rechts zeigt es.", null, Lead.Way.ASK);
  }

  /** Müsste man dafür woandershin, ohne dass feststeht, ob man das Fundstück nicht längst hat? */
  private boolean asksOnTheWay(Guide.Step step, Guide.Step goal) {
    return way(step) == Lead.Way.AWAY && asksForFind(goal);
  }

  /** Ist das Fundstück etwas zum Mitnehmen? Sonst geht es um einen Kampf oder etwas, das dort bleibt. */
  static boolean isCarried(Guide.Step goal) {
    return goal.get("dabei").endsWith("dabei?");
  }

  private Lead withoutAim() {
    var side = side();
    var story = next();
    if (side != null) return new Lead(Lead.Kind.SIDE, side, sideGoal(), headline(side), brief(side.get("kurz"), story == null ? "" : "Hauptweg: " + headline(story)), null, Lead.Way.HERE);
    if (story == null) return null;
    // In einer Prüfung steht ein freiwilliger Schritt da.
    return new Lead(story.isStory() ? Lead.Kind.MAIN : Lead.Kind.SIDE, story, story.isStory() ? null : story, headline(story), "", null, way(story));
  }

  /** Der Bonus, für den man in ein Nebengebiet geht, auch wenn davor noch etwas anderes dran ist. */
  private Guide.Step sideGoal() {
    return here(false).stream().map(this::bonusOf).filter(b -> b != null).findFirst().orElse(null);
  }

  private Lead.Way way(Guide.Step step) {
    return isHere(step) || isAnywhere(step) || !step.section().isPlace() || step.section().isAnyMap() ? Lead.Way.HERE : Lead.Way.AWAY;
  }

  /** Geht das überall, zum Beispiel weil man nur etwas im Inventar anklickt? */
  static boolean isAnywhere(Guide.Step step) {
    return step.get("ueberall").equals("ja");
  }

  /** Womit es zu diesem Ziel weitergeht: der erste offene Schritt nach dem letzten geschafften. */
  Guide.Step towards(Guide.Step goal) {
    var chain = guide.chain(goal);
    int last = -1;
    for (int i = 0; i < chain.size(); i++) if (progress.isDone(chain.get(i))) last = i;
    return chain.get(Math.min(last + 1, chain.size() - 1));
  }

  /** Was dafür jetzt zu tun ist. In ein anderes Gebiet muss man erst hin, dann nennt der Titel das Ziel, für das man geht. */
  private String title(Guide.Step step, Guide.Step goal) {
    return way(step) == Lead.Way.HERE || step.section().isTown() ? headline(step) : "Für " + guide.nameOf(goal) + " " + into(step.section());
  }

  /** „zurück in die Hunting Grounds“, beim ersten Mal ohne „zurück“. */
  private String into(Guide.Section section) {
    return (progress.wasVisited(section.id()) ? "zurück " : "") + (section.get("nach").isEmpty() ? "nach " + section.name() : section.get("nach"));
  }

  /**
   * Geht der Hauptweg in einem anderen Gebiet weiter? In die Stadt führt immer ein Portal, und im Endgame steht statt eines Wegs die Karte da.
   * Fragt Vadem gerade, wie der Kampf ausging, ist noch offen, wohin es geht. Dann schickt auch die kleine Ansicht niemanden los.
   */
  private boolean isMainAway(Lead lead) {
    return lead.isMain() && lead.way() == Lead.Way.AWAY && !isEndgame() && !lead.step().section().isTown() && unsure() == null;
  }

  /** So heißt es verkleinert. Dort steht kein Weg, und „Eingang zu Ogham Village finden“ klingt, als läge er in diesem Gebiet. Also kommt erst das Gebiet, in das man muss. */
  String briefTitle(Lead lead) {
    if (!isMainAway(lead)) return lead.title();
    String to = into(lead.step().section());
    return Character.toUpperCase(to.charAt(0)) + to.substring(1);
  }

  /** Dazu gehört dann, was dort zu tun ist, oder unterwegs, wie man hinkommt, wenn es nicht nebenan liegt. In der Stadt steht der Wegpunkt vor einem. Leer, wenn oben schon alles steht. */
  String briefWay(Lead lead) {
    if (!isMainAway(lead)) return "";
    String way = new Travel(guide, progress, progress.zone).to(lead.step().section()).brief();
    return isInTown() || way.isEmpty() ? "Dort: " + lead.title() : way;
  }

  /** Kommt man erst mit der Hauptquest dorthin? Dann ist sie dran, und das Ziel bleibt gemerkt. */
  private boolean isBehindStory(Guide.Step step, Guide.Step story) {
    var find = guide.findOf(step);
    if (!progress.isVisible(step) && (find == null || !progress.isDone(find))) return true;
    var section = step.section();
    if (isHere(step) || !isAhead(section)) return false;
    var before = guide.section(section.get("von"));
    return before == null || !progress.wasVisited(before.id()) || story.section().get("weiter").equals(section.id());
  }

  /** Eben zum ersten Mal in einem Gebiet, dessen Wegpunkt gleich am Eingang liegt? Ihn mitzunehmen kostet nichts und spart später den Weg. */
  private boolean isPassingBy(Guide.Step step) {
    return way(step) == Lead.Way.AWAY && !step.section().isTown() && progress.visits(progress.zone) == 1 && !progress.hasWaypoint(progress.zone) && sectionsHere().anyMatch(s -> s.get("wp").equals("nah"));
  }

  /** Ein anderer dauerhafter Bonus gleich hier, oder null. Kommt er auf dem Weg zum Ziel von selbst mit, ist er kein Abstecher. */
  private Guide.Step offer(Guide.Step goal, Guide.Step step) {
    return isInTown() ? null : here(false).stream().map(this::bonusOf).filter(b -> b != null && !b.equals(goal) && !guide.chain(b).contains(step)).findFirst().orElse(null);
  }

  /** Warum sich das Mitnehmen lohnt, in einem Satz. */
  String opportunity(Guide.Step offer) {
    String own = sectionsHere().map(s -> s.get("abstecher")).filter(t -> !t.isEmpty()).findFirst().orElse("");
    return !own.isEmpty() ? own : "Hier gibt es auch " + offer.gain() + ": " + guide.nameOf(offer) + ".";
  }

  /** Man ist beim Ziel. Die eine Zeile sagt, ob der Hauptweg hier auch weitergeht, sonst was man mitnehmen kann, sonst einen Rat. */
  private String alongside(Guide.Step step, Guide.Step story, Guide.Step offer) {
    if (story != null && !story.equals(step) && isHere(story)) return isWayOut(story) ? "Der Hauptweg führt hier auch nach " + guide.nameOf(story.section().get("weiter")) + "." : "Der Hauptweg geht hier auch weiter: " + headline(story) + ".";
    return offer != null ? opportunity(offer) : step.get("kurz");
  }

  /** Dauerhafte Boni gleich hier, außer dem, was groß dasteht. In der Stadt zählt eine Abgabe erst, wenn der Fund im Inventar ist. */
  List<Guide.Step> nearby(Lead lead) {
    return here(false).stream().filter(s -> lead == null || !s.equals(lead.step())).filter(s -> !isInTown() || todo(s).equals(s)).map(this::bonusOf).filter(b -> b != null).distinct().toList();
  }

  /** Lohnt es sich, nach dem Fund zu fragen? Man war dort, aber niemand weiß, ob er im Inventar liegt, und davon hängt ab, wohin es geht. */
  boolean asksForFind(Guide.Step goal) {
    var find = guide.findOf(goal);
    return find != null && !find.section().equals(goal.section()) && !goal.get("dabei").isEmpty() && !progress.isDone(find) && !progress.isDenied(goal) && !progress.isUndecided(goal)
        && progress.wasVisited(find.section().id()) && !isHere(find);
  }

  /** Was Vadem darüber weiß, ob man hier schon war und es schon hat. Leer, wenn der Schritt selbst alles sagt. */
  String standing(Guide.Step step) {
    var goal = guide.goalOf(step);
    var find = guide.findOf(goal);
    var place = find == null ? goal.section() : find.section();
    if (progress.isDone(goal) || progress.isUndecided(goal) || !place.isPlace() || place.isTown() || place.id().equals(progress.zone)) return "";
    if (find != null && progress.isDone(find)) return "";
    if (progress.wasVisited(place.id())) return find == null || find.section().equals(goal.section()) || progress.isDenied(goal) ? "" : "Du warst schon in " + place.name() + (isCarried(goal) ? ". Ob du es geholt hast, zeigt dein Inventar." : ". Ob du dort fertig bist, zeigt die Questliste.");
    if (!isAhead(place)) return "Einen Besuch in " + place.name() + " kennt Vadem nicht.";
    return progress.isBeforeLog(place) ? "" : "Das liegt noch vor dir" + (place.get("von").isEmpty() ? "." : ", hinter " + guide.nameOf(place.get("von")) + ".");
  }

  /** Muss ich das machen? Wofür es ist, was fehlt, wenn man es auslässt, und wie man später zurückkommt. */
  String must(Guide.Step step) {
    if (step.isStory()) return "Ja, Hauptquest.";
    if (step.kind() == Guide.Kind.LIGA) return "Nein, gehört zur Liga" + (guide.league().isEmpty() ? "" : " „" + guide.league() + "“") + ".";
    var goal = guide.goalOf(step);
    String later = goal.section().isTown() && guide.findOf(goal) == null ? "" : " Nachholen geht jederzeit in " + guide.placeOf(goal).name() + ".";
    if (goal.isBonus()) return "Nein. Der Bonus (" + goal.gain() + ") bleibt dauerhaft." + later;
    if (step.kind() == Guide.Kind.LOHNT) return "Nein. " + (step.get("lohn").isEmpty() ? "Es spart dir später Weg." : "Belohnung: " + step.get("lohn") + ".");
    return "Nein. " + (step.get("lohn").isEmpty() ? "Nur Beute." : "Nur Beute: " + step.get("lohn") + ".");
  }

  /** Spielt dieser Schritt da, wo man gerade steht? */
  boolean isHere(Guide.Step step) {
    return isHere(step.section()) || isTrialHere(step);
  }

  /** Spielt dieser Schritt in einer Prüfung, in der man gerade steht? */
  boolean isTrialHere(Guide.Step step) {
    return !step.get("ort").isEmpty() && step.get("ort").equals(placeName());
  }

  /** Eine offene Prüfung, in der man gerade steht, oder null. Nach der Kampagne sind erst die Prüfungen von dort dran. */
  private Guide.Step trial() {
    return guide.sections().stream().flatMap(s -> s.steps().stream()).filter(s -> isTrialHere(s) && !progress.isDone(s) && (isEndgame() || s.section().act() < Atlas.ACT))
        .min(Comparator.comparing(s -> isEndgame() && s.section().act() < Atlas.ACT)).orElse(null);
  }

  /**
   * Womit es weitergeht: mit dem, was im zuletzt besuchten Gebiet offen blieb, sonst ab dem Punkt, bis zu dem man
   * gekommen ist. Bei freier Reihenfolge geht es erst dahinter weiter, wenn alle Wege geschafft sind.
   */
  private Guide.Step ahead(List<Guide.Step> open) {
    String group = guide.sections().get(progress.reached()).get("gruppe");
    int end = group.isEmpty() ? -1 : open.stream().map(Guide.Step::section).filter(s -> s.get("gruppe").equals(group)).mapToInt(Guide.Section::index).max().orElse(-1);
    var free = open.stream().filter(s -> s.section().index() <= end).toList();
    var ways = free.isEmpty() ? open : free;
    String last = progress.lastField();
    return ways.stream().filter(s -> s.section().id().equals(last)).findFirst()
        .or(() -> ways.stream().filter(s -> s.section().index() >= progress.reached()).findFirst()).or(() -> ways.stream().findFirst()).orElse(null);
  }

  /** In Nebengebieten der Hauptquest: der Abschnitt, in den man danach zurückgeht. */
  Guide.Section sideParent() {
    for (var section : guide.sections()) if (section.id().equals(progress.zone) && Progress.isSide(section))
      for (var parent : guide.sections()) if (parent.id().equals(section.get("von"))) return parent;
    return null;
  }

  /** Der nächste Schritt der Hauptquest, der noch nicht in der Liste steht. Fehlt dafür noch ein anderer Kampf, ist erst der dran. */
  Guide.Step after(List<Guide.Step> shown) {
    int last = shown.stream().mapToInt(s -> s.section().index()).max().orElse(0);
    for (var section : guide.sections()) {
      if (section.index() < last || Progress.isSide(section) || !section.isPlace()) continue;
      for (var step : section.steps()) if (step.isStory() && !shown.contains(step) && !progress.isDone(step))
        return guide.before(section).stream().allMatch(s -> progress.isDone(s) || shown.stream().anyMatch(x -> x.equals(s) || x.get("mit").equals(s.id()))) ? step
            : ahead(openElsewhere().stream().filter(s -> !shown.contains(s)).toList());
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

  /** Ein Bonus, zu dem das Spiel nichts meldet und zu dem noch niemand gefragt wurde, oder null. Was gerade groß dasteht, braucht keine Frage. */
  Guide.Step openQuestion() {
    var waiting = toDeliver();
    var lead = progress.aim() == null ? null : lead();
    var open = unclearBonuses().stream().filter(s -> !s.get("frage").isEmpty() && !waiting.contains(s) && (lead == null || !s.equals(lead.step())) && !progress.isUndecided(s) && !progress.isBeforeLog(guide.placeOf(s))).toList();
    // Was gegen den Endboss des Akts hilft, ist zuerst dran.
    var boss = nearBoss();
    var elements = boss == null ? List.<String>of() : List.of(boss.get("check").split(", "));
    // Nach einer bestätigten Prüfung zuerst die noch offene Belohnung klären.
    // Ein bloßer Gebietsbesuch liefert weniger Hinweise als ein gemeldeter Teilerfolg.
    return open.stream().filter(s -> elements.stream().anyMatch(e -> s.get("lohn").contains(e + "-Resistenz"))).findFirst()
        .or(() -> open.stream().filter(progress::isHalfway).findFirst())
        .or(() -> open.stream().findFirst()).orElse(null);
  }

  /** Boni aus der Zeit, bevor das Log dieses Charakters beginnt. Danach fragt Vadem nur einmal für alle zusammen. */
  List<Guide.Step> earlierBonuses() {
    return unclearBonuses().stream().filter(s -> !progress.isUndecided(s) && progress.isBeforeLog(guide.placeOf(s))).toList();
  }

  /** Der dauerhafte Bonus, um den es in diesem Schritt geht: er selbst oder die Abgabe seines Fundstücks, solange sie offen ist. Sonst null. */
  Guide.Step bonusOf(Guide.Step step) {
    var bonus = step.isBonus() ? step : guide.deliveryOf(step);
    return bonus == null || !bonus.isBonus() || progress.isDone(bonus) ? null : bonus;
  }

  /** Womit es bei diesem Bonus weitergeht: Fehlt das Fundstück noch, dort, sonst mit der Abgabe. */
  Guide.Step todo(Guide.Step bonus) {
    var find = guide.findOf(bonus);
    return find != null && !progress.isDone(find) ? find : bonus;
  }

  /** Unter welchem Namen ein Schritt dasteht. Solange der Fund nicht abgehakt ist, fragt die Abgabe erst, ob man ihn dabeihat. */
  String titleOf(Guide.Step step) {
    if (step.isBench() && progress.hasBench()) return "Salvage Bench nutzbar";
    return todo(step).equals(step) ? headline(step) : step.get("dabei");
  }

  /** Was in diesem Schritt jetzt zu tun ist. Ist der Kampf gewonnen, steht dort nur noch, was danach offen ist. */
  String headline(Guide.Step step) {
    return progress.isHalfway(step) ? step.left() : step.title();
  }

  /** Wonach Vadem bei diesem Schritt noch fragen muss: nach dem Kampf oder, wenn der gewonnen ist, nur nach dem Rest. */
  String question(Guide.Step step) {
    return progress.isHalfway(step) ? step.thenQuestion() : step.get("frage");
  }

  /** Was man gefunden und noch zu niemandem gebracht hat, obwohl man längst woanders ist. */
  List<Guide.Step> toDeliver() {
    return passedBonuses().filter(s -> !guide.placeOf(s).equals(s.section()) && todo(s).equals(s)).toList();
  }

  /** Alle Boni, nach denen Vadem mit derselben Frage auf einmal fragt (Feld „zusammen“). Leer, wenn einer davon schon halb geschafft ist oder der Spieler etwas dazu gesagt hat. */
  List<Guide.Step> askedTogether(Guide.Step step) {
    if (step.get("zusammen").isEmpty()) return List.of();
    var group = bonuses().stream().filter(s -> s.get("zusammen").equals(step.get("zusammen"))).toList();
    return group.stream().allMatch(s -> !progress.isDone(s) && !progress.isMissing(s) && !progress.isHalfway(s)) ? group : List.of();
  }

  String lookUp(List<Guide.Step> steps) {
    return IN_RING + "Halte die Maus darauf. Findest du " + String.join(", ", steps.stream().flatMap(s -> s.marks().stream()).map(m -> "„" + m.name() + "“").toList()) + ", hast du alle.";
  }

  /** Wo man im Spiel nachsieht, ob man einen Bonus schon hat. */
  String lookUp(Guide.Step step) {
    if (progress.isUndecided(step)) return step.proof();
    if (!step.get("nachsehen").isEmpty()) return step.get("nachsehen");
    var names = step.marks().stream().map(m -> "„" + m.name() + "“").toList();
    if (names.isEmpty()) return ON_MAP + "Ist das bei " + guide.placeOf(step).name() + " grau, hast du ihn.";
    return IN_RING + "Halte die Maus darauf. Findest du " + String.join(", ", names) + ", hast du " + (names.size() == 1 ? "ihn." : "alle.");
  }

  /** Boni aus verlassenen Gebieten, bei denen offen ist, ob der Spieler sie hat. */
  List<Guide.Step> unclearBonuses() {
    var passed = passedBonuses().toList();
    return bonuses().stream().filter(s -> progress.isUndecided(s) || passed.contains(s) && !progress.isMissing(s)).toList();
  }

  /** Was man gerade vor sich hat, steht schon unter „Lohnt sich hier“ und zählt nicht. */
  private Stream<Guide.Step> passedBonuses() {
    return bonuses().stream().filter(bonus -> {
      var step = todo(bonus);
      var place = guide.placeOf(bonus);
      if (progress.isDone(bonus) || place.id().equals(progress.zone) || isHere(bonus) && progress.isVisible(bonus)) return false;
      // Eine Prüfung steht in der Stadt des Akts, aber niemand muss sie dort gleich machen. Übrig ist sie erst danach.
      if (guide.findOf(bonus) == null) return (place.isTown() ? !bonus.get("ort").isEmpty() && place.act() < act() : wasThere(place)) && progress.isVisible(bonus);
      return wasThere(place) && (bonus.section().isTown() || !step.equals(bonus) && bonus.get("frage").isEmpty() || wasThere(bonus.section()));
    });
  }

  private boolean wasThere(Guide.Section section) {
    return progress.isPassed(section) || progress.wasVisited(section.id());
  }

  /** Nur im Zielgebiet oder direkt davor. In der Stadt gilt der letzte Ausflug, auch nach einem Tod. */
  Guide.Step nearBoss() {
    var boss = boss();
    if (boss == null) return null;
    String field = isInTown() ? progress.lastField() : progress.zone;
    if (field.isEmpty()) return null;
    if (field.equals(boss.section().id())) return boss;
    if (!field.equals(boss.section().get("von"))) return null;
    boolean fight = guide.sections().stream().filter(s -> s.id().equals(field)).flatMap(s -> s.steps().stream())
        .anyMatch(s -> s.isStory() && !s.get("boss").isEmpty() && progress.isOpen(s));
    return fight ? null : boss;
  }

  /** Der Endboss des Akts, solange er lebt, sonst null. */
  Guide.Step boss() {
    return guide.sections().stream().filter(s -> s.act() == act()).flatMap(s -> s.steps().stream()).filter(s -> !s.get("check").isEmpty() && progress.isOpen(s) && !progress.isHalfway(s)).findFirst().orElse(null);
  }

  /** Liegt dieses Gebiet noch vor dem Spieler? */
  boolean isAhead(Guide.Section section) {
    return section.isPlace() && !progress.zone.isEmpty() && section.index() > progress.reached() && !progress.wasVisited(section.id());
  }

  /** Ist dieser Schritt noch gar nicht dran? */
  boolean isAhead(Guide.Step step) {
    return isAhead(step.section()) || step.section().isPlace() && !progress.zone.isEmpty() && !progress.isVisible(step) && !progress.isDone(step);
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
        .orElseGet(() -> Atlas.isMap(zone) || guide.isTrial(zone) ? new Guide.Section(-1, zone, guide.nameOf(zone), Map.of(), List.of()) : null);
  }

  /** So viele Level fehlen für das Gebiet, 0 wenn es passt. */
  int levelsBehind() {
    int behind = progress.zoneLevel - progress.level;
    return progress.zone.isEmpty() || isInTown() || progress.level == 0 || behind <= FAR_BEHIND ? 0 : behind;
  }

  /** Woran man merkt, dass der Schritt fertig ist. */
  String finish(Guide.Step step) {
    if (!step.get("ende").isEmpty()) return step.get("ende");
    // Der Schritt führt in das nächste Gebiet. Dass er dort fertig ist, versteht sich von selbst.
    if (isWayOut(step)) return "";
    if (!step.get("quest").isEmpty()) return "Rechts in der Questliste steht bei „" + step.get("quest") + "“ ein neuer Satz.";
    return step.isStory() ? "Rechts in der Questliste steht ein neuer Satz." : "";
  }

  /** Führt der Schritt nur in das nächste Gebiet? */
  static boolean isWayOut(Guide.Step step) {
    return (step.get("ausgang").equals("ja") || step.id().matches(".*(Eingang|Ausgang|Weiter|Durch|Abstieg).*")) && !step.section().get("weiter").isEmpty();
  }

  /** Wie man in das Gebiet kommt, je nachdem was schon besucht wurde. */
  String travel(Guide.Section target) {
    return new Travel(guide, progress, progress.zone).to(target).text();
  }

  /** Wohin der goldene Ring zeigt: auf den Ort des Schritts oder auf den Weg dorthin. Braucht ein Schritt im Nebengebiet keinen Ort, zeigt er schon den Rückweg. */
  Set<Maps.Place> goals(Guide.Step step, Maps.Sketch sketch) {
    if (step == null || !isHere(step)) return wayTo(step, sketch);
    var found = targets(step, sketch);
    return found.isEmpty() && progress.aim() == null && step.equals(side()) ? wayTo(next(), sketch) : found;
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

  /** Geht es woanders weiter: der Ort, an dem der Weg dorthin beginnt, so wie er unter „Hin“ steht. */
  Set<Maps.Place> wayTo(Guide.Step step, Maps.Sketch sketch) {
    if (step == null) return Set.of();
    for (String start : new Travel(guide, progress, sketch.zone()).to(step.section()).starts()) {
      var found = start.equals(Travel.WAYPOINT) ? sketch.places().stream().filter(p -> p.type().equals(start)).collect(Collectors.toSet()) : named(start, sketch);
      if (!found.isEmpty()) return found;
    }
    return Set.of();
  }

  /** Auf der Skizze schon erledigt: jeder Schritt zu diesem Ort ist abgehakt. */
  boolean isDone(Maps.Place place, Maps.Sketch sketch) {
    if (Set.of("eingang", "treppe", "start", "wegpunkt", "checkpoint").contains(place.type())) return false;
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
