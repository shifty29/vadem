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
import java.util.regex.Pattern;

/** Ein eigener Charakter mit allen Meldungen, die zu ihm gehören. */
final class Hero {
  private record Rank(String type, Entry entry, int level) {}

  static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss");
  /** So beginnt der eigene Eintrag für einen Charakter, den der Spieler selbst bestätigt hat. Dahinter stehen Level, Name und Klasse. */
  static final Pattern NEW = Pattern.compile("^!neu (\\d{1,3}) (\\S+) (.+)$");
  /** So beginnt der eigene Eintrag für alles, was auf einmal aus Path of Building kam. */
  static final String IMPORT = "!einlesen\t";
  /** Der eigene Eintrag, der das letzte Einlesen zurücknimmt, ohne das Zeichen davor. */
  static final String UNDO = "einlesen-weg";
  private static final Duration PAUSE = Duration.ofHours(4);

  private final Set<String> strangers;
  private final Guide guide;
  private final int number;
  private final String booksSince;
  private final List<Entry> entries = new ArrayList<>();
  private final Map<String, Rank> names = new LinkedHashMap<>();
  private final Set<String> seeds = new HashSet<>();
  /** Der Name, der erst weiter hinten im Verlauf steht. Beim erneuten Durchgehen gilt er von Anfang an. */
  private String later = "";
  private Progress progress;
  private String lastTime = "";
  private String pause = "";
  private int zonesSincePause;
  private int shoppedLevel = 1;
  private int listClosed;
  private boolean wasInTown;
  /** In welcher Sprache das Spiel zuletzt etwas gemeldet hat, das es übersetzt. */
  private boolean isEnglish;
  private boolean isOther;
  private boolean isTranslated;

  /** Die Nummer zählt Charaktere mit demselben Namen: Wird einer gelöscht und neu angelegt, ist der neue die Nummer 2. */
  Hero(Guide guide, Set<String> strangers, int number) {
    this(guide, strangers, number, "");
  }

  Hero(Guide guide, Set<String> strangers, int number, String booksSince) {
    this.guide = guide;
    this.strangers = strangers;
    this.number = number;
    this.booksSince = booksSince;
    this.progress = new Progress(guide, booksSince);
  }

  Progress progress() {
    return progress;
  }

  int number() {
    return number;
  }

  void add(Entry entry) {
    if (entry.text().equals("!" + UNDO)) {
      undoImport();
      return;
    }
    boolean wasNameless = name().isEmpty();
    entries.add(entry);
    apply(entry);
    // Jetzt steht fest, wem die Boni gehören, bei denen das Spiel einen Namen nannte.
    if (wasNameless && !name().isEmpty() && progress.hasNameless()) refresh();
  }

  private void apply(Entry entry) {
    String text = entry.text();
    var area = Progress.AREA.matcher(text);
    boolean travels = area.find();
    if (isLongAgo(lastTime, entry.time())) {
      pause = lastTime;
      zonesSincePause = 0;
    }
    if (travels) zonesSincePause++;
    if (text.equals("!weiter") || zonesSincePause > 2) pause = "";
    lastTime = entry.time();
    if (travels && progress.isInTown()) wasInTown = true;
    if (travels && progress.isInTown() || text.equals("!eingekauft")) shoppedLevel = level();
    if (text.equals("!eingekauft")) listClosed = level();
    if (travels && !area.group(3).equals("1")) seeds.add(area.group(2) + area.group(3));
    rank(entry);
    progress.accept(entry.time(), text, name().isEmpty() ? later : name());
    progress.level = level();
  }

  /** Merkt sich das Level. Fehlen Aufstiege dazwischen, fehlen vielleicht auch verteilte Punkte. */
  private void rank(Entry entry) {
    var own = NEW.matcher(entry.text());
    if (own.find()) names.put(own.group(2), new Rank(own.group(3), entry, Integer.parseInt(own.group(1))));
    var up = Progress.LEVEL.matcher(entry.text());
    if (!up.find()) return;
    var before = names.get(up.group(1));
    int level = Integer.parseInt(up.group(3));
    names.put(up.group(1), new Rank(up.group(2), entry, level));
    if (up.group(1).equals(name()) && level > (before == null ? 1 : before.level()) + 1) progress.missLevels();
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

  /** Hat der Spieler schon einmal gesagt, dass er eingekauft hat? */
  boolean hasBought() {
    return listClosed > 0;
  }

  /** War er nachweislich schon in einer Stadt und ist wieder losgezogen? */
  boolean wasInTown() {
    return wasInTown;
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
    refresh();
    return removed;
  }

  /** Bestimmt alles neu, zum Beispiel weil sich ein Name als der eines Mitspielers herausgestellt hat. */
  void refresh() {
    names.clear();
    entries.forEach(this::rank);
    later = name();
    names.clear();
    seeds.clear();
    lastTime = "";
    pause = "";
    zonesSincePause = 0;
    shoppedLevel = 1;
    listClosed = 0;
    wasInTown = false;
    progress = new Progress(guide, booksSince);
    entries.forEach(this::apply);
  }

  Set<String> passivesAfterUndo() {
    var copy = new Hero(guide, strangers, number, booksSince);
    copy.entries.addAll(entries);
    if (!copy.undoImport()) return progress.passives();
    return copy.progress.passives();
  }

  /** Nimmt zurück, was zuletzt aus Path of Building kam. Alles, was das Spiel seitdem gemeldet hat, bleibt. */
  private boolean undoImport() {
    for (int i = entries.size() - 1; i >= 0; i--) if (entries.get(i).text().startsWith(IMPORT)) {
      entries.set(i, new Entry(entries.get(i).time(), IMPORT.strip()));
      refresh();
      return true;
    }
    return false;
  }

  /** Kam dieser Charakter genau zu diesem Zeitpunkt in ein Gebiet? */
  boolean enteredAt(String time) {
    return entries.stream().anyMatch(e -> e.time().equals(time) && Progress.AREA.matcher(e.text()).find());
  }

  /** War er in diesem Teil seines Verlaufs schon in genau dieser Instanz? */
  boolean wasIn(String id, String seed, int from, int to) {
    return entries.subList(from, to).stream().map(e -> Progress.AREA.matcher(e.text())).anyMatch(m -> m.find() && m.group(2).equals(id) && m.group(3).equals(seed));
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

  /** Unter diesem Namen stehen Ausrüstung, Skills und Build in den Einstellungen. Ein Charakter erbt nichts von einem gelöschten, der genauso hieß. */
  String key() {
    return name().isEmpty() || number == 1 ? name() : name() + "~" + number;
  }

  String type() {
    var rank = names.get(name());
    return rank == null ? "" : rank.type();
  }

  int level() {
    var rank = names.get(name());
    return rank != null ? rank.level() : progress.isFromStart() && !isForeign() ? 1 : 0;
  }

  /** Der Eintrag, aus dem Name und Level zuletzt kamen, oder null. */
  Entry lastLevel() {
    var rank = names.get(name());
    return rank == null ? null : rank.entry();
  }

  /** Eine Meldung auf Englisch oder in einer anderen Sprache. Meldet, ob sich dadurch etwas ändert. */
  boolean hears(boolean english) {
    boolean was = isForeign();
    isTranslated = false;
    isEnglish = english;
    isOther = !english;
    return was != isForeign();
  }

  /** Eine Meldung in einer Sprache, die Vadem zum Teil versteht. */
  boolean hearsTranslated() {
    boolean was = isTranslated;
    hears(false);
    isTranslated = true;
    return !was;
  }

  /** Versteht Vadem wenigstens Level und Tod, obwohl das Spiel nicht auf Englisch läuft? */
  boolean isTranslated() {
    return isTranslated;
  }

  /** Kam wirklich eine Meldung, die nicht englisch ist? Sonst ist die andere Sprache nur eine Vermutung. */
  boolean isSurelyForeign() {
    return isOther;
  }

  /**
   * Läuft das Spiel in einer anderen Sprache? Sicher ist es nach einer Meldung, die nicht englisch ist. Sonst spricht
   * dafür, dass nie ein Levelaufstieg kam: Im ersten Gebiet steigt man schon auf, später dauert ein Level länger.
   */
  boolean isForeign() {
    return isOther || !isEnglish && name().isEmpty() && seeds.size() > (progress.isFromStart() ? 2 : 5);
  }
}
