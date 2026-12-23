package vadem;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Ein eigener Charakter mit allen Meldungen, die zu ihm gehören. */
final class Hero {
  private record Rank(String type, int level) {}

  static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss");
  private static final Duration PAUSE = Duration.ofHours(4);

  private final Set<String> strangers;
  private final Guide guide;
  private final List<Entry> entries = new ArrayList<>();
  private final Map<String, Rank> names = new LinkedHashMap<>();
  private final Set<String> seeds = new HashSet<>();
  private Progress progress;
  private String lastTime = "";
  private String pause = "";
  private int zonesSincePause;
  private int shoppedLevel = 1;
  private int listClosed;

  Hero(Guide guide, Set<String> strangers) {
    this.guide = guide;
    this.strangers = strangers;
    this.progress = new Progress(guide);
  }

  Progress progress() {
    return progress;
  }

  void add(Entry entry) {
    entries.add(entry);
    apply(entry);
  }

  private void apply(Entry entry) {
    var area = Progress.AREA.matcher(entry.text());
    boolean travels = area.find();
    if (isLongAgo(lastTime, entry.time())) {
      pause = lastTime;
      zonesSincePause = 0;
    }
    if (travels) zonesSincePause++;
    if (entry.text().equals("!weiter") || zonesSincePause > 2) pause = "";
    lastTime = entry.time();
    if (travels && progress.isInTown() || entry.text().equals("!eingekauft")) shoppedLevel = level();
    if (entry.text().equals("!eingekauft")) listClosed = level();
    if (travels && !area.group(3).equals("1")) seeds.add(area.group(2) + area.group(3));
    var up = Progress.LEVEL.matcher(entry.text());
    if (up.find()) names.put(up.group(1), new Rank(up.group(2), Integer.parseInt(up.group(3))));
    progress.accept(entry.time(), entry.text(), name());
    progress.level = level();
  }

  private static boolean isLongAgo(String before, String now) {
    return !before.isEmpty() && Duration.between(time(before), time(now)).compareTo(PAUSE) >= 0;
  }

  static LocalDateTime time(String text) {
    return LocalDateTime.parse(text, TIME);
  }

  /** Letzter Spielzeitpunkt vor einer längeren Pause. Leer ohne Pause oder wenn man längst wieder spielt. */
  String pauseSince(LocalDateTime now) {
    return isLongAgo(lastTime, now.format(TIME)) ? lastTime : pause;
  }

  /** Level beim letzten Besuch in der Stadt. */
  int shoppedLevel() {
    return shoppedLevel;
  }

  /** Der Einkaufszettel bleibt zu, bis man wieder ein Level aufsteigt. */
  boolean isListClosed() {
    return listClosed > 0 && listClosed == level();
  }

  int size() {
    return entries.size();
  }

  /** Nimmt alles ab dieser Stelle weg und gibt es zurück. */
  List<Entry> cut(int from) {
    var tail = entries.subList(from, entries.size());
    var removed = List.copyOf(tail);
    tail.clear();
    names.clear();
    seeds.clear();
    lastTime = "";
    pause = "";
    zonesSincePause = 0;
    shoppedLevel = 1;
    listClosed = 0;
    progress = new Progress(guide);
    entries.forEach(this::apply);
    return removed;
  }

  /** Dieser Name hat sich als Mitspieler herausgestellt: alles neu bestimmen, was an ihm hing. */
  void refresh(String stranger) {
    if (names.containsKey(stranger)) cut(entries.size());
  }

  boolean mentions(String name) {
    return names.containsKey(name);
  }

  boolean knowsArea(String id, String seed) {
    return seeds.contains(id + seed);
  }

  /**
   * Der eigene Name. Beim Levelaufstieg nennt das Spiel auch Mitspieler. Wer aber ein Gebiet "betritt" oder
   * "verlässt", ist nie man selbst. Übrig bleibt der eigene Name.
   */
  String name() {
    return names.keySet().stream().filter(n -> !strangers.contains(n)).findFirst().orElse("");
  }

  String type() {
    var rank = names.get(name());
    return rank == null ? "" : rank.type();
  }

  int level() {
    var rank = names.get(name());
    return rank != null ? rank.level() : progress.isFromStart() && !isForeign() ? 1 : 0;
  }

  /** Schon im ersten Gebiet steigt man auf. Steht nach dem dritten noch kein Level im Log, ist das Spiel nicht auf Englisch. */
  boolean isForeign() {
    return progress.isFromStart() && name().isEmpty() && seeds.size() > 2;
  }
}
