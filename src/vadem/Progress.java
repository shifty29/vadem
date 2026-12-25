package vadem;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Der Spielstand eines Charakters, abgeleitet aus Meldungen des Spiels und eigenen Haken. */
final class Progress {
  static final String FIRST_ZONE = "G1_1";
  static final Pattern AREA = Pattern.compile("^Generating level (\\d+) area \"([^\"]+)\" with seed (\\d+)");
  /** Eigenes Zeichen im Verlauf der Meldungen, so steht es auch in der Anleitung. */
  private static final String ASCENDED = "#Aufstiegsklasse";
  /** Ebenso, dahinter die Stufe: Eine neue Karte wurde geöffnet. */
  private static final String OPENED = "#Karte ";
  /** So steht das eigene Hideout im Verlauf und in der Anleitung, egal welches es ist. */
  private static final String HIDEOUT = "hideout";
  private static final Set<String> CLASSES = Set.of("Warrior", "Marauder", "Ranger", "Huntress", "Witch", "Sorceress", "Mercenary", "Duelist", "Monk", "Shadow", "Druid", "Templar");
  static final Pattern LEVEL = Pattern.compile("^: (\\S+) \\(([^)]+)\\) is now level (\\d+)");
  private static final Pattern PASSIVE = Pattern.compile("^Successfully (allocated|\\S*(?:unallocated|deallocated|refunded)) passive skill id: ([^,]+)");
  private static final Pattern POINTS = Pattern.compile("^: You have received (\\d+) Passive Skill Points?");
  private static final Pattern SLAIN = Pattern.compile("^: (\\S+) has been slain");
  private static final Pattern COUNT = Pattern.compile("^(\\d+)x (.+)$");

  /** So viele Sekunden nach einer Ansage gilt ein Tod noch als Folge davon. */
  private static final int ECHO = 10;

  private record Event(String zone, String text) {}

  /** Eine eigene Markierung auf der Karte, Lage von 0 bis 1000. */
  record Marker(String type, int x, int y) {}

  private final List<Event> events = new ArrayList<>();
  private final Set<String> passives = new LinkedHashSet<>();
  private final Set<String> ticked = new HashSet<>();
  private final Set<String> reopened = new HashSet<>();
  private final Map<Guide.Step, Boolean> doneCache = new HashMap<>();
  private final Set<Integer> entered = new HashSet<>();
  private final Guide guide;
  private final Map<String, Integer> mapChoice = new HashMap<>();
  private final Map<String, List<Marker>> markers = new HashMap<>();
  private final Set<String> reported = new HashSet<>();
  /** Boni, zu denen der Spieler gesagt hat, dass sie noch fehlen. */
  private final Set<String> missing = new HashSet<>();
  private boolean fromStart;
  private int questPoints;
  private int maxAct;
  private int reached;
  String zone = "";
  private boolean inHideout;
  /** Karten samt Kennzahl, die schon einmal offen waren. Durch ein Portal zurück ist keine neue Karte. */
  private final Set<String> opened = new HashSet<>();
  private int bestTier;
  private int deathsInMap;
  int zoneLevel;
  int level;
  /** Tode je Stelle. Eine Stelle ist ein Gebiet und der Schritt der Story, der dort gerade offen ist. */
  private final Map<String, Integer> deaths = new HashMap<>();
  private String deathZone = "";
  /** Zeitpunkt der Meldung, die gerade verarbeitet wird. */
  private String now = "";
  private String lastWords = "";
  private String lastWordsTime = "";
  /** Was zuletzt zu hören war, bevor der Spieler starb. Leer, wenn es länger her war. */
  private String wordsBeforeDeath = "";
  /** Der letzte Satz eines Bosses, zu dem die Anleitung nichts weiß. */
  private String said = "";
  private String saidTime = "";
  /** Je Gebiet und Boss, was kurz vor einem Tod zu hören war, in der Reihenfolge der Tode. */
  private final Map<String, List<String>> fatal = new HashMap<>();

  Progress(Guide guide) {
    this.guide = guide;
  }

  /** Zählt diese Meldung für den Spielstand? Gesprochenes nur, wenn die Anleitung danach fragt oder ein Boss es sagt. */
  static boolean isRelevant(String text, Guide guide) {
    if (text.startsWith("!")) return true;
    return Stream.of(AREA, LEVEL, PASSIVE, POINTS, SLAIN).anyMatch(p -> p.matcher(text).find())
        || guide.asks(text) || !guide.speaker(text).isEmpty();
  }

  void accept(String time, String text, String ownName) {
    now = time;
    accept(text, ownName);
  }

  private void accept(String text, String ownName) {
    if (text.startsWith("!")) {
      own(text.substring(1));
      return;
    }
    var area = AREA.matcher(text);
    if (area.find()) {
      String id = area.group(2);
      if (Atlas.isHideout(id)) {
        enterHideout();
        return;
      }
      if (events.isEmpty() && id.equals(FIRST_ZONE)) fromStart = true;
      zone = id;
      inHideout = false;
      lastWords = "";
      said = "";
      missing.removeIf(key -> key.startsWith(id + "/"));
      if (!isInTown() && !id.equals(deathZone)) deathZone = "";
      zoneLevel = Integer.parseInt(area.group(1));
      if (Atlas.isMap(id) && opened.add(id + " " + area.group(3))) open(id);
      events.add(new Event(id, "@" + id));
      doneCache.clear();
      enter(id);
      return;
    }
    var passive = PASSIVE.matcher(text);
    if (passive.find()) {
      if (passive.group(1).equals("allocated")) passives.add(passive.group(2));
      else passives.remove(passive.group(2));
      if (passive.group(2).startsWith("Ascendancy")) ascend();
      return;
    }
    var slain = SLAIN.matcher(text);
    if (slain.find()) {
      if (slain.group(1).equals(ownName)) {
        deathZone = zone;
        deathsInMap++;
        deaths.merge(spot(zone), 1, Integer::sum);
        wordsBeforeDeath = isEcho(lastWords, lastWordsTime) ? lastWords : "";
        if (wordsBeforeDeath.isEmpty() && isEcho(said, saidTime)) fatal.computeIfAbsent(zone + "/" + guide.speaker(said), k -> new ArrayList<>()).add(sentence(said));
      }
      return;
    }
    var up = LEVEL.matcher(text);
    if (up.find()) {
      if (up.group(1).equals(ownName) && !CLASSES.contains(up.group(2))) ascend();
      return;
    }
    var points = POINTS.matcher(text);
    if (points.find()) questPoints += Integer.parseInt(points.group(1));
    if (guide.isCue(text)) {
      lastWords = text;
      lastWordsTime = now;
      return;
    }
    if (!guide.speaker(text).isEmpty()) {
      said = text;
      saidTime = now;
      if (!guide.asks(text)) return;
    }
    events.add(new Event(zone, text));
    doneCache.clear();
  }

  private boolean isEcho(String words, String time) {
    return !words.isEmpty() && Duration.between(Hero.time(time), Hero.time(now)).toSeconds() <= ECHO;
  }

  /** Nur das Gesprochene, ohne den Namen davor und ohne die Schriftbefehle des Spiels wie {@code <i>{Text}}. */
  private static String sentence(String text) {
    return text.substring(text.indexOf(": ") + 2).replaceAll("<[^<>]*>\\{([^{}]*)}", "$1").strip();
  }

  String wordsBeforeDeath() {
    return wordsBeforeDeath;
  }

  /** Was dieser Boss vor den Toden hier zuletzt gesagt hat, der jüngste Tod am Ende. Nur Sätze, zu denen die Anleitung nichts weiß. */
  List<String> saidBeforeDeaths(Guide.Step step) {
    return fatal.entrySet().stream().filter(e -> e.getKey().startsWith(step.section().id() + "/") && step.isAbout(e.getKey().substring(step.section().id().length() + 1))).flatMap(e -> e.getValue().stream()).toList();
  }

  /** Die Ansage dieses Bosses kurz vor dem letzten Tod, oder null. */
  Guide.Cue lastCue(Guide.Step step) {
    return wordsBeforeDeath.isEmpty() || !deathZone.equals(step.section().id()) ? null : step.cues().stream().filter(c -> c.isIn(wordsBeforeDeath)).findFirst().orElse(null);
  }

  /** Das Spiel meldet die Wahl der Aufstiegsklasse nicht. Sie zeigt sich am neuen Namen der Klasse oder am ersten Punkt darin. */
  private void ascend() {
    if (events.stream().anyMatch(e -> e.text().equals(ASCENDED))) return;
    events.add(new Event(zone, ASCENDED));
    doneCache.clear();
  }

  /** Im Endgame ist das Hideout so gut wie die Stadt: Dort stehen Händler und Map Device. */
  boolean isInTown() {
    return inHideout || zone.toLowerCase().endsWith("_town");
  }

  boolean isInHideout() {
    return inHideout;
  }

  /** In der Kampagne zählt ein Abstecher ins Hideout nicht, danach geht es am selben Ort weiter. */
  private void enterHideout() {
    if (Guide.actOf(zone) != Atlas.ACT) return;
    inHideout = true;
    events.add(new Event(HIDEOUT, "@" + HIDEOUT));
    doneCache.clear();
  }

  private void open(String id) {
    deathsInMap = 0;
    int tier = guide.atlas().tier(id, zoneLevel);
    if (tier == 0) return;
    bestTier = Math.max(bestTier, tier);
    events.add(new Event(id, OPENED + tier));
  }

  /** Die höchste Stufe, auf der bisher eine Karte offen war, 0 vor der ersten. */
  int bestTier() {
    return bestTier;
  }

  /** So viele Karten waren bisher offen. */
  int mapsOpened() {
    return (int) events.stream().filter(e -> e.text().startsWith(OPENED)).count();
  }

  /** So oft ist man in der Karte gestorben, die gerade offen ist oder zuletzt offen war. */
  int deathsInMap() {
    return deathsInMap;
  }

  /** Der Akt, in dem man gerade ist. An Orten ohne eigenen Akt gilt der, bis zu dem man gekommen ist. */
  int act() {
    int act = Guide.actOf(zone);
    return act == 0 ? maxAct : act;
  }

  /** Gebiet, um das es bei der Hilfe geht: das jetzige, in der Stadt das, in dem man zuletzt gestorben ist. */
  String fightZone() {
    return isInTown() ? deathZone : zone;
  }

  /** Wie oft man dort schon gestorben ist, seit sich etwas getan hat. Mit jedem geschafften Schritt fängt es neu an. */
  int deaths() {
    return deaths.getOrDefault(spot(fightZone()), 0);
  }

  private String spot(String zone) {
    if (Atlas.isMap(zone)) return zone + "/" + opened.size();
    return zone + "/" + guide.sections().stream().filter(s -> s.id().equals(zone)).flatMap(s -> s.steps().stream())
        .filter(s -> s.isStory() && isOpen(s)).map(Guide.Step::title).findFirst().orElse("");
  }

  /** Ein betretenes Gebiet zählt als Fortschritt, wenn dort die Hauptquest weitergeht. */
  private void enter(String id) {
    Guide.Section section = null;
    for (var s : guide.sections()) if (s.id().equals(id) && isVisible(s)) section = s;
    if (section == null) return;
    if (section.act() > maxAct) {
      maxAct = section.act();
      for (var s : guide.sections()) if (s.act() == maxAct) {
        reached = Math.max(reached, s.index());
        break;
      }
    }
    boolean counts = section.hasStory() && !section.isTown() && !isSide(section)
        && (section.get("zaehlt").isEmpty() || matches(section.id(), section.get("zaehlt")));
    if (!counts) return;
    entered.add(section.index());
    reached = Math.max(reached, section.index());
  }

  static boolean isSide(Guide.Section section) {
    return section.get("seite").equals("ja");
  }

  boolean isPassed(Guide.Section section) {
    if (section.act() > 0 && section.act() < maxAct) return true;
    for (int i : entered) {
      if (i <= section.index()) continue;
      String group = guide.sections().get(i).get("gruppe");
      if (group.isEmpty() || !group.equals(section.get("gruppe"))) return true;
    }
    return false;
  }

  boolean isDone(Guide.Step step) {
    if (reopened.contains(step.key())) return false;
    if (ticked.contains(step.key())) return true;
    String with = step.get("mit");
    if (!with.isEmpty() && guide.sections().stream().flatMap(s -> s.steps().stream()).anyMatch(s -> s.title().equals(with) && isDone(s))) return true;
    return doneCache.computeIfAbsent(step, this::isDoneByLog);
  }

  private boolean isDoneByLog(Guide.Step step) {
    var section = step.section();
    String signals = step.get("fertig");
    if (!signals.isEmpty() && matches(section.id(), signals)) return true;
    if (step.isStory()) {
      if (step.get("bleibt").equals("ja")) return false;
      if (isPassed(section)) return true;
      return signals.isEmpty() && !section.get("weiter").isEmpty() && !section.get("weiter").endsWith("_town")
          && wasIn(section.get("weiter"), section);
    }
    return signals.isEmpty() && section.isTown() && visitedAndLeft(step);
  }

  /** War man in diesem Abschnitt, seit er sichtbar ist? */
  boolean wasIn(Guide.Section section) {
    return wasIn(section.id(), section);
  }

  /** Hat der Spieler gesagt, dass er das noch nicht hat? */
  boolean isDenied(Guide.Step step) {
    return missing.contains(step.key());
  }

  /** War das Gebiet nach dem Beginn dieses Abschnitts dran? */
  private boolean wasIn(String id, Guide.Section section) {
    int from = start(section);
    return from >= 0 && after(from, "gebiet " + id, section.id()) >= 0;
  }

  /** Tipps in der Stadt gelten als gesehen, sobald man danach wieder woanders war. */
  private boolean visitedAndLeft(Guide.Step step) {
    int from = start(step.section());
    if (from >= 0 && !step.get("wenn").isEmpty()) from = end(step.section().id(), step.get("wenn"));
    if (from < 0) return false;
    boolean there = false;
    for (int i = Math.max(0, from - 1); i < events.size(); i++) {
      var event = events.get(i);
      if (event.zone().equals(step.section().id())) there = true;
      else if (there) return true;
    }
    return false;
  }

  private int start(Guide.Section section) {
    return section.get("wenn").isEmpty() ? 0 : end(section.id(), section.get("wenn"));
  }

  boolean isVisible(Guide.Section section) {
    return section.get("wenn").isEmpty() || matches(section.id(), section.get("wenn"));
  }

  boolean isVisible(Guide.Step step) {
    return isVisible(step.section()) && (step.get("wenn").isEmpty() || matches(step.section().id(), step.get("wenn")));
  }

  boolean isOpen(Guide.Step step) {
    return isVisible(step) && !isDone(step);
  }

  boolean wasVisited(String id) {
    return events.stream().anyMatch(e -> e.text().equals("@" + id));
  }

  private void own(String command) {
    try {
      apply(command);
    } catch (NumberFormatException | IndexOutOfBoundsException e) {
      // Eine beschädigte Zeile im Verlauf wird übergangen, sonst ließe sich das Programm nicht mehr starten.
    }
  }

  private void apply(String command) {
    int space = command.indexOf(' ');
    String rest = command.substring(space + 1);
    String[] words = rest.split(" ");
    switch (space < 0 ? command : command.substring(0, space)) {
      case "haken" -> tick(guide.currentKey(rest));
      case "offen" -> reopen(guide.currentKey(rest));
      case "fehlt" -> missing.add(guide.currentKey(rest));
      case "gemeldet" -> reported.add(guide.currentKey(rest));
      case "punkte" -> {
        passives.clear();
        passives.addAll(List.of(words));
      }
      case "aufstieg" -> ascend();
      case "hilfe-aus" -> deaths.remove(spot(rest));
      case "karte" -> mapChoice.put(words[0], Integer.parseInt(words[1]));
      case "marke" -> markersOf(words[0]).add(new Marker(words[1], Integer.parseInt(words[2]), Integer.parseInt(words[3])));
      case "marke-weg" -> markersOf(words[0]).remove(Integer.parseInt(words[1]));
      default -> { }
    }
  }

  List<Marker> markersOf(String zone) {
    return markers.computeIfAbsent(zone, z -> new ArrayList<>());
  }

  int mapChoice(String zone) {
    return mapChoice.getOrDefault(zone, 0);
  }

  /**
   * Fehlt dieser Bonus sicher? Meldet das Spiel ihn von sich aus, reicht es, dass nichts kam. Sonst muss der
   * Spieler es gesagt haben, oder er war noch nie in dem Gebiet.
   */
  boolean isMissing(Guide.Step step) {
    return isOpen(step) && (step.get("frage").isEmpty() || missing.contains(step.key()) || fromStart && !wasVisited(step.section().id()));
  }

  boolean isReported(Guide.Step step) {
    return reported.contains(step.key());
  }

  private void tick(String key) {
    reopened.remove(key);
    ticked.add(key);
  }

  private void reopen(String key) {
    ticked.remove(key);
    reopened.add(key);
  }

  boolean isFromStart() {
    return fromStart;
  }

  /** Abschnitt, bis zu dem die Hauptquest sicher gekommen ist. */
  int reached() {
    return reached;
  }

  /** Die letzten Meldungen, damit sich ein gemeldeter Fehler nachvollziehen lässt. */
  String recent(int count) {
    var tail = events.subList(Math.max(0, events.size() - count), events.size());
    return String.join(" / ", tail.stream().map(e -> e.text().startsWith("@") ? e.text() : e.zone() + ": " + e.text()).toList());
  }

  Set<String> passives() {
    return passives;
  }

  /** Freie Skillpunkte oder -1, wenn das Log den Charakter nicht von Anfang an kennt. */
  int freePoints() {
    if (!fromStart || level == 0) return -1;
    long spent = passives.stream().filter(id -> !id.startsWith("Ascendancy")).count();
    return (int) Math.max(0, level - 1 + questPoints - spent);
  }

  int count(Guide.Step step, String signal) {
    int n = 0;
    for (int from = after(0, signal, step.section().id()); from >= 0; from = after(from, signal, step.section().id())) n++;
    return n;
  }

  /**
   * Signale: || heißt oder, && heißt und, -> heißt danach. Ein Signal ist "gebiet ID" (auch mehrere mit
   * Komma), "stufe N" (eine neue Karte ab dieser Stufe), "TEXT", "hier TEXT" (nur in diesem Gebiet) oder
   * "in ID TEXT" (nur in jenem Gebiet). "2x " davor heißt zweimal.
   */
  private boolean matches(String here, String signals) {
    return end(here, signals) >= 0;
  }

  private int end(String here, String signals) {
    int best = -1;
    for (String way : signals.split("\\|\\|")) {
      int all = 0;
      for (String part : way.split("&&")) {
        int from = 0;
        for (String signal : part.split("->")) if (from >= 0) from = after(from, signal.strip(), here);
        all = all < 0 || from < 0 ? -1 : Math.max(all, from);
      }
      if (all > 0 && (best < 0 || all < best)) best = all;
    }
    return best;
  }

  /** Position hinter dem gesuchten Ereignis oder -1. */
  private int after(int from, String signal, String here) {
    String only = "";
    if (signal.startsWith("hier ")) {
      only = here;
      signal = signal.substring(5);
    } else if (signal.startsWith("in ")) {
      String[] parts = signal.split(" ", 3);
      only = parts[1];
      signal = parts[2];
    }
    int needed = 1;
    var count = COUNT.matcher(signal);
    if (count.matches()) {
      needed = Integer.parseInt(count.group(1));
      signal = count.group(2);
    }
    List<String> zones = signal.startsWith("gebiet ") ? List.of(signal.substring(7).split(",")) : List.of();
    int tier = signal.startsWith("stufe ") ? Integer.parseInt(signal.substring(6)) : 0;
    for (int i = from; i < events.size(); i++) {
      var event = events.get(i);
      boolean hit = tier > 0 ? event.text().startsWith(OPENED) && Integer.parseInt(event.text().substring(OPENED.length())) >= tier
          : zones.isEmpty() ? event.text().contains(signal) : event.text().startsWith("@") && zones.contains(event.zone());
      if (hit && (only.isEmpty() || event.zone().equals(only)) && --needed == 0) return i + 1;
    }
    return -1;
  }
}
