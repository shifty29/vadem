package vadem;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Der Spielstand eines Charakters, abgeleitet aus Meldungen des Spiels und eigenen Haken. */
final class Progress {
  static final String FIRST_ZONE = "G1_1";
  static final Pattern AREA = Pattern.compile("^Generating level (\\d{1,3}) area \"([^\"]+)\" with seed (\\d+)");
  /** Eigenes Zeichen im Verlauf der Meldungen, so steht es auch in der Anleitung. */
  private static final String ASCENDED = "#Aufstiegsklasse";
  /** Ebenso, dahinter die Zahl: So viele Punkte der Aufstiegsklasse waren schon einmal verteilt. */
  private static final String ASCENDANCY = "#Aufstiegspunkte ";
  /** Ebenso, dahinter die Stufe: Eine neue Karte wurde geöffnet. */
  private static final String OPENED = "#Karte ";
  /** So steht das eigene Hideout im Verlauf und in der Anleitung, egal welches es ist. */
  private static final String HIDEOUT = "hideout";
  private static final Set<String> CLASSES = Set.of("Warrior", "Marauder", "Ranger", "Huntress", "Witch", "Sorceress", "Mercenary", "Duelist", "Monk", "Shadow", "Druid", "Templar");
  static final Pattern LEVEL = Pattern.compile("^: (\\S+) \\(([^)]+)\\) is now level (\\d{1,3})\\b");
  /** Ein Levelaufstieg in irgendeiner Sprache: Name, Klasse in Klammern und am Ende die Zahl. */
  private static final Pattern ANY_LEVEL = Pattern.compile("^: \\S+? ?[(（][^)）]+[)）].*\\d+\\D{0,12}$");
  private static final Pattern PASSIVE = Pattern.compile("^Successfully (allocated|\\S*(?:unallocated|deallocated|refunded)) passive skill id: ([^,]+)");
  /** Diesen Satz nennt das Spiel mit Namen, also vielleicht auch für Mitspieler in der Gruppe. */
  static final Pattern RECEIVED = Pattern.compile("^: (\\S+) has received ");
  static final Pattern POINTS = Pattern.compile("^: You have received (\\d{1,3}) Passive Skill Points?");
  static final Pattern SLAIN = Pattern.compile("^: (\\S+) has (?:been slain|committed suicide)\\b");
  private static final Pattern COUNT = Pattern.compile("^(\\d+)x (.+)$");

  /** So viele Sekunden nach einer Ansage gilt ein Tod noch als Folge davon. */
  private static final int ECHO = 10;
  /** Wer kürzer in einem Gebiet war und von dort keinen Kampf mitbringt, hat nur hineingesehen. In Sekunden. */
  private static final int SHORT_VISIT = 60;
  /** Wer länger in einem Gebiet war, hat dort vielleicht nachgeholt, was fehlte. In Sekunden. */
  private static final int LONG_VISIT = 300;

  private record Event(String zone, String text) {}

  /** Ein eigener Tod: wo, und welcher Satz eines Bosses höchstens zehn Sekunden davor fiel, sonst leer. */
  private record Death(String zone, String words) {}

  /** Der letzte Satz eines Bosses: bei welchem Besuch und an welcher Stelle im Verlauf. */
  private record Speech(int visit, int at) {}

  /** Ein gelesenes Buch: an welcher Stelle im Verlauf, woher es sein kann und woher es war, null, solange das offen ist. */
  private static final class Read {
    final int at;
    /** Woran eine Antwort dieses Buch wiedererkennt, auch nach dem erneuten Einlesen: der Zeitpunkt der Meldung und das wievielte Buch in dieser Sekunde. */
    final String id;
    /** Da las noch eine ältere Fassung mit. */
    final boolean isOld;
    /** Eine ältere Fassung hat dafür etwas anderes abgehakt. Das ändert Vadem nicht still, der Spieler sagt es. */
    final boolean isDisputed;
    List<Guide.Step> from;
    Guide.Step book;
    /** Der Spieler wusste es nicht. Vadem fragt nicht noch einmal. */
    boolean isWaved;

    Read(int at, String id, List<Guide.Step> from, boolean isOld, boolean isDisputed) {
      this.at = at;
      this.id = id;
      this.isOld = isOld;
      this.from = from;
      this.isDisputed = isDisputed;
    }
  }

  /** Eine eigene Markierung auf der Karte, Lage von 0 bis 1000. */
  record Marker(String type, int x, int y) {}

  private final List<Event> events = new ArrayList<>();
  private final Set<String> passives = new LinkedHashSet<>();
  /** Abgehakte und wieder geöffnete Schritte und wie viele Meldungen es da schon gab. Was nach dem Öffnen kommt, zählt wieder. */
  private final Map<String, Integer> ticked = new HashMap<>();
  private final Map<String, Integer> reopened = new HashMap<>();
  /** Kämpfe, zu denen der Spieler gesagt hat, dass sie gewonnen sind. Was danach zu holen oder zu bereden ist, hat er damit nicht gesagt. */
  private final Set<String> won = new HashSet<>();
  private final Map<Guide.Step, Boolean> doneCache = new HashMap<>();
  /** Abschnitte der Hauptquest, in denen man war, und die Stelle im Verlauf, an der man zuletzt hineinging. */
  private final Map<Integer, Integer> entered = new HashMap<>();
  private final Guide guide;
  private final Map<String, Integer> mapChoice = new HashMap<>();
  private final Map<String, List<Marker>> markers = new HashMap<>();
  private final Set<String> reported = new HashSet<>();
  /** Boni, zu denen der Spieler gesagt hat, dass sie noch fehlen. */
  private final Set<String> missing = new HashSet<>();
  /** Boni, nach denen Vadem nach einem „Nein“ schon ein zweites Mal gefragt hat. */
  private final Set<String> askedAgain = new HashSet<>();
  /** Der Schritt, den der Spieler verfolgt, leer ohne. Nur er selbst wählt ihn, und nur ein sicherer Abschluss beendet ihn. */
  private String aim = "";
  /** Der Bonus, den er unterwegs zu seinem Ziel mitnimmt, leer ohne. Es gibt höchstens einen, der Rückweg führt immer zum Ziel. */
  private String detour = "";
  /** Das Ziel, das in diesem Gebiet erreicht wurde. Im nächsten steht es nicht mehr da. */
  private String arrived = "";
  private boolean isLeagueHidden;
  /** Gebiete, zu denen der Spieler gesagt hat, dass er ihren Wegpunkt hat. Das Spiel meldet es nicht. */
  private final Set<String> waypoints = new HashSet<>();
  /** Alle gelesenen Bücher mit Punkten. Die Meldung nennt nicht, welches es war. */
  private final List<Read> reads = new ArrayList<>();
  /**
   * Bücher, die der Spieler im Nachschlagewerk abgehakt hat, solange mehrere gelesene Bücher dafür infrage kamen. Dass er sie hat, steht
   * fest. Welches der gelesenen es war, hat er nicht gesagt, also legt Vadem es auch nicht fest.
   */
  private final Set<String> somewhere = new HashSet<>();
  /** Was davor im Verlauf steht, hat noch eine Fassung gesehen, die jedes Buch dem Ort zuschrieb, an dem man gerade stand. */
  private final String booksSince;
  /** Boni mit einem Namen aus der Zeit, als noch nicht feststand, wie die Figur heißt. Sie können einem Mitspieler gehören und zählen deshalb nicht. */
  private final List<Event> nameless = new ArrayList<>();
  private boolean fromStart;
  private int questPoints;
  private int ascendancyPoints;
  /** Der Abschnitt, in dem man zuerst unterwegs war. Beginnt das Log mitten in der Kampagne, war man bis dorthin schon überall. */
  private int logStart = Integer.MAX_VALUE;
  /** Punkte, die schon verteilt waren, ohne dass Vadem es gesehen hat. */
  private int pointsBefore;
  /** So viele Punkte sind mehr verteilt, als der Charakter hat. Das geht nur mit Punkten, die nur für ein Waffenset gelten. */
  private int setPoints;
  private boolean pointsUnclear;
  private int maxAct;
  private int reached;
  String zone = "";
  private boolean inHideout;
  /** Karten samt Kennzahl, die schon einmal offen waren. Durch ein Portal zurück ist keine neue Karte. */
  private final Set<String> opened = new HashSet<>();
  private int bestTier;
  /** Tode je Karte samt Kennzahl. Durch ein Portal zurück in dieselbe Karte zählen sie weiter. */
  private final Map<String, Integer> deathsInMaps = new HashMap<>();
  private String map = "";
  private int mapVisits;
  int zoneLevel;
  int level;
  /** Tode je Stelle. Eine Stelle ist ein Gebiet und der Schritt der Story, der dort gerade offen ist. */
  private final Map<String, Integer> deaths = new HashMap<>();
  private String deathZone = "";
  /** Gebiete, in denen es beim letzten Besuch einen Kampf gegeben haben kann: Ein Boss sprach, man starb oder blieb länger als eine Minute. */
  private final Set<String> fought = new HashSet<>();
  /** Die Stelle im Verlauf, an der das Spiel beim Levelaufstieg zuletzt noch die Grundklasse nannte, oder -1. */
  private int plainSince = -1;
  /** Gebiete, in denen der letzte Kampf mit dem eigenen Tod endete. */
  private final Set<String> lost = new HashSet<>();
  /** Gerade gestorben und noch nicht wieder aufgestanden. Was ein Boss jetzt noch ruft, gehört zum verlorenen Kampf. */
  private boolean isDown;
  /** Je Gebiet und Boss, wann er zuletzt sprach. */
  private final Map<String, Speech> speeches = new HashMap<>();
  /** Wann und an welcher Stelle im Verlauf man in das jetzige Gebiet kam. Nach einem Tod dort aufzuwachen zählt nicht als neuer Besuch. */
  private String enteredAt = "";
  private int visit;
  /** Zeitpunkt der Meldung, die gerade verarbeitet wird. */
  private String now = "";
  /** Der letzte Satz, mit dem ein Boss einen Angriff ankündigt, und der letzte, zu dem die Anleitung nichts weiß. */
  private String lastWords = "";
  private String lastWordsTime = "";
  private String said = "";
  private String saidTime = "";
  /** Jeder eigene Tod, der jüngste am Ende. */
  private final List<Death> ends = new ArrayList<>();

  Progress(Guide guide) {
    this(guide, "");
  }

  Progress(Guide guide, String booksSince) {
    this.guide = guide;
    this.booksSince = booksSince;
  }

  /** Zählt diese Meldung für den Spielstand? Gesprochenes nur, wenn die Anleitung danach fragt oder ein Boss es in seinem Gebiet sagt. */
  static boolean isRelevant(String text, Guide guide, String zone) {
    if (text.startsWith("!")) return true;
    var area = AREA.matcher(text);
    if (area.find()) return !Atlas.isFromFirstGame(area.group(2));
    return Stream.of(LEVEL, PASSIVE, POINTS, SLAIN).anyMatch(p -> p.matcher(text).find())
        || guide.asks(text) || !guide.speaker(text, zone).isEmpty();
  }

  /** Meldet das Spiel hier einen Levelaufstieg in einer anderen Sprache als Englisch? */
  static boolean isForeignLevel(String text) {
    return ANY_LEVEL.matcher(text).find() && !LEVEL.matcher(text).find();
  }

  void accept(String time, String text, String ownName) {
    now = time;
    accept(text, ownName);
    settleAim();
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
      if (!id.equals(zone)) leave(id);
      isDown = false;
      arrived = "";
      zone = id;
      inHideout = false;
      lastWords = "";
      said = "";
      missing.removeIf(key -> placeOf(key).startsWith(id + "/") && !isOptional(key));
      if (logStart == Integer.MAX_VALUE && !isInTown()) logStart = guide.sections().stream().filter(s -> s.id().equals(id)).mapToInt(Guide.Section::index).max().orElse(logStart);
      if (!isInTown() && !spot(id).equals(spot(deathZone))) deathZone = "";
      zoneLevel = Integer.parseInt(area.group(1));
      if (Atlas.isMap(id)) {
        map = id + " " + area.group(3);
        mapVisits++;
        // Jede Karte ist ein neuer Anlauf für alles, was in irgendeiner Karte zu schaffen ist.
        missing.removeIf(key -> key.startsWith(Atlas.ANY + "/"));
        if (opened.add(map)) open(id);
      }
      events.add(new Event(id, "@" + id));
      doneCache.clear();
      enter(id);
      return;
    }
    var passive = PASSIVE.matcher(text);
    if (passive.find()) {
      if (passive.group(1).equals("allocated")) passives.add(passive.group(2));
      else passives.remove(passive.group(2));
      // Für welches Waffenset ein Punkt gilt, meldet das Spiel nicht. Dass es solche gibt, zeigt sich erst, wenn sonst keiner mehr frei wäre.
      if (fromStart && level > 0) setPoints = Math.max(setPoints, spentPoints().size() + pointsBefore - points());
      if (passive.group(2).startsWith("Ascendancy")) ascend();
      int points = (int) passives.stream().filter(id -> id.startsWith("Ascendancy") && !id.endsWith("Start")).count();
      if (points > ascendancyPoints) {
        ascendancyPoints = points;
        events.add(new Event(zone, ASCENDANCY + points));
        doneCache.clear();
      }
      return;
    }
    var slain = SLAIN.matcher(text);
    if (slain.find()) {
      if (slain.group(1).equals(ownName)) {
        deathZone = zone;
        fought.add(zone);
        tryAgain(zone, "");
        lost.add(zone);
        isDown = true;
        if (Atlas.isMap(zone)) deathsInMaps.merge(map, 1, Integer::sum);
        deaths.merge(spot(zone), 1, Integer::sum);
        ends.add(new Death(zone, isEcho(lastWords, lastWordsTime) ? lastWords : isEcho(said, saidTime) ? said : ""));
        // Dieser Satz gehört zu diesem Tod. Vor dem nächsten muss der Boss wieder etwas sagen.
        lastWords = "";
        said = "";
      }
      return;
    }
    var up = LEVEL.matcher(text);
    if (up.find()) {
      if (!up.group(1).equals(ownName)) return;
      if (CLASSES.contains(up.group(2))) plainSince = events.size();
      else ascend();
      return;
    }
    var received = RECEIVED.matcher(text);
    if (received.find() && !received.group(1).equals(ownName)) {
      if (ownName.isEmpty()) nameless.add(new Event(zone, text));
      return;
    }
    var points = POINTS.matcher(text);
    if (points.find()) questPoints += Integer.parseInt(points.group(1));
    String boss = guide.speaker(text, zone);
    if (!boss.isEmpty()) {
      fought.add(zone);
      tryAgain(zone, boss);
      if (!isDown) lost.remove(zone);
      speeches.put(zone + "/" + boss, new Speech(visit, events.size()));
      doneCache.clear();
    }
    if (!boss.isEmpty() && guide.isCue(text)) {
      lastWords = text;
      lastWordsTime = now;
      return;
    }
    if (!boss.isEmpty()) {
      said = text;
      saidTime = now;
      if (!guide.asks(text)) return;
    }
    events.add(new Event(zone, text));
    doneCache.clear();
    if (Guide.isBook(text)) readBook();
  }

  // ---------- Das eigene Ziel ----------

  /** Ist das Ziel oder der Abstecher sicher geschafft, ist die Wahl erfüllt. Danach gilt wieder der Hauptweg. */
  private void settleAim() {
    if (!detour.isEmpty() && isClosed(detour)) detour = "";
    if (aim.isEmpty() || !isClosed(aim)) return;
    if (step(aim) != null) arrived = aim;
    aim = "";
    detour = "";
  }

  private boolean isClosed(String key) {
    var step = step(key);
    return step == null || isDone(step);
  }

  /** Was der Spieler verfolgt, oder null. */
  Guide.Step aim() {
    return step(aim);
  }

  /** Was er unterwegs mitnimmt, oder null. */
  Guide.Step detour() {
    return step(detour);
  }

  /** Das eben erreichte Ziel, oder null. */
  Guide.Step arrived() {
    return step(arrived);
  }

  /** Will diese Figur keine Empfehlungen zur Liga? Nachschlagen und verfolgen lässt sie sich trotzdem. */
  boolean isLeagueHidden() {
    return isLeagueHidden;
  }

  /** Hat der Spieler gesagt, dass er diesen Wegpunkt hat? Dort gewesen zu sein beweist es nicht. */
  boolean hasWaypoint(String id) {
    return waypoints.contains(id);
  }

  /** So oft kam man bisher in dieses Gebiet. */
  int visits(String id) {
    return Collections.frequency(events, new Event(id, "@" + id));
  }

  // ---------- Bücher ----------

  /**
   * Ein Buch wurde gelesen. Am Fundort ist klar, welches. Sonst kann es jedes sein, das noch offen ist und in dessen Gebiet
   * man schon war, denn ein Buch lässt sich mitnehmen. Nur wenn genau eins übrig bleibt, zählt es.
   */
  private void readBook() {
    var open = guide.books().filter(b -> !isDone(b)).toList();
    var here = open.stream().filter(b -> b.section().id().equals(zone)).toList();
    boolean isFound = !here.isEmpty() && !isTown(zone);
    var from = isFound ? here : open.stream().filter(this::canHave).toList();
    boolean isOld = now.compareTo(booksSince) < 0;
    boolean isDisputed = isOld && !from.containsAll(here);
    String second = now.replace(' ', '_') + "#";
    String id = second + (reads.stream().filter(r -> r.id.startsWith(second)).count() + 1);
    reads.add(new Read(events.size(), id, isDisputed ? Stream.concat(from.stream(), here.stream()).toList() : from, isOld, isDisputed));
    settle();
  }

  /** Kann der Spieler dieses Buch bei sich haben? Für das, was man in der Stadt bekommt, zählt das Gebiet des Fundstücks. */
  private boolean canHave(Guide.Step book) {
    var place = book.section().isTown() ? guide.placeOf(book) : book.section();
    return wasVisited(place.id()) || isBeforeLog(place) && missing.contains(book.key());
  }

  /** Woher dieses Buch jetzt noch sein kann. Bleibt nur übrig, was der Spieler danach selbst wieder geöffnet hat, war es das nicht. */
  private List<Guide.Step> options(Read read) {
    var left = read.from.stream().filter(b -> !isDone(b) || somewhere.contains(b.key())).toList();
    return left.stream().allMatch(b -> isReopened(b, read)) ? List.of() : left;
  }

  private boolean isReopened(Guide.Step book, Read read) {
    return reopened.getOrDefault(book.key(), -1) >= read.at;
  }

  /** Bleiben für ein Buch nur noch so viele Herkünfte, wie Bücher dafür gelesen sind, stehen alle fest. Was der Spieler wieder geöffnet hat, bleibt offen. */
  private void settle() {
    for (boolean again = true; again;) {
      again = place();
      doneCache.clear();
      var open = reads.stream().filter(r -> r.book == null).toList();
      for (var read : open) {
        var options = options(read);
        var same = open.stream().filter(r -> !options(r).isEmpty() && options.containsAll(options(r))).toList();
        if (options.isEmpty() || same.size() < options.size() || options.size() == 1 && same.stream().allMatch(r -> r.isDisputed) || options.stream().anyMatch(b -> isReopened(b, read))) continue;
        for (int i = 0; i < options.size(); i++) {
          same.get(i).book = options.get(i);
          somewhere.remove(options.get(i).key());
        }
        again = true;
        break;
      }
    }
    doneCache.clear();
  }

  /** Kommt für ein abgehaktes Buch nur noch ein gelesenes infrage, war es das. Kommt keins mehr infrage, hatte der Spieler es anders. */
  private boolean place() {
    for (String key : List.copyOf(somewhere)) {
      var fits = fitting(key);
      if (fits.size() > 1) continue;
      somewhere.remove(key);
      if (fits.isEmpty()) continue;
      fits.getFirst().book = step(key);
      return true;
    }
    return false;
  }

  /** Die gelesenen Bücher ohne Herkunft, die dieses gewesen sein können. */
  private List<Read> fitting(String key) {
    return reads.stream().filter(r -> r.book == null && options(r).stream().anyMatch(b -> b.key().equals(key))).toList();
  }

  /** Der Spieler sagt irgendwo, dass er dieses Buch hat. Kommt genau ein gelesenes infrage, war es das. Sind es mehrere, bleibt offen, welches. */
  private void claim(String key) {
    boolean isKnown = reads.stream().anyMatch(r -> r.book != null && r.book.key().equals(key));
    if (!isKnown && !fitting(key).isEmpty()) somewhere.add(key);
  }

  /**
   * Der Spieler antwortet auf die Frage nach einem bestimmten Buch. Die Antwort gilt nur dafür. Steht es nicht mehr im Verlauf
   * oder ist seine Herkunft schon klar, bleibt sie ein Haken.
   */
  private void answer(String id, String key) {
    reads.stream().filter(r -> r.id.equals(id) && r.book == null && options(r).stream().anyMatch(b -> b.key().equals(key))).findFirst().ifPresent(r -> {
      r.book = step(key);
      somewhere.remove(key);
    });
    tick(key);
  }

  /** Der Spieler sagt, dass er dieses Buch doch nicht hat. Dann ist wieder offen, woher die Punkte kamen. */
  private void release(String key) {
    somewhere.remove(key);
    for (var read : reads) if (read.book != null && read.book.key().equals(key)) {
      read.book = null;
      read.isWaved = false;
      if (read.from.size() == 1) read.from = List.of();
    }
  }

  /** Die Stelle im Verlauf, an der das Buch dieses Gebiets gelesen wurde, oder -1. */
  private int readAt(String zone) {
    return reads.stream().filter(r -> r.book != null && r.book.section().id().equals(zone)).mapToInt(r -> r.at).max().orElse(-1);
  }

  /** Das zuletzt gelesene Buch, nach dem Vadem noch fragen muss, oder null. */
  private Read asked() {
    return reads.reversed().stream().filter(r -> r.book == null && !r.isWaved && options(r).stream().anyMatch(b -> !isDone(b))).findFirst().orElse(null);
  }

  /** Welches gelesene Buch die Frage gerade meint. Gehört zur Antwort, damit sie nicht bei einem anderen landet. Leer, wenn es nichts zu fragen gibt. */
  String askedBook() {
    var read = asked();
    return read == null ? "" : read.id;
  }

  /** Woher das Buch sein kann, nach dem Vadem gerade fragt, leer, wenn es nichts zu fragen gibt. */
  List<Guide.Step> bookQuestion() {
    var read = asked();
    return read == null ? List.of() : options(read);
  }

  /** Was der Spieler von diesem Buch noch weiß: die Punkte, die er eben bekam, sonst der Ort, an dem er es las. */
  String bookOccasion() {
    var read = asked();
    if (read == null) return "";
    if (read.isOld) return "Ein Buch mit 2 Punkten hat Vadem früher vielleicht falsch abgehakt.";
    var event = events.get(read.at - 1);
    boolean isNow = events.subList(read.at, events.size()).stream().noneMatch(e -> e.text().startsWith("@"));
    return isNow ? "Du hast gerade 2 Punkte bekommen." : "In " + guide.nameOf(event.zone()) + " hast du 2 Punkte bekommen.";
  }

  /** Kann eins der gelesenen Bücher dieses gewesen sein? Dann fehlt es nicht sicher, und geholt ist es auch nicht sicher. */
  boolean isUndecided(Guide.Step book) {
    return !somewhere.contains(book.key()) && reads.stream().anyMatch(r -> r.book == null && options(r).contains(book));
  }

  /** So viele gelesene Bücher, bei denen offen ist, welches es war. */
  int undecidedBooks() {
    return Math.max(0, (int) reads.stream().filter(r -> r.book == null && !options(r).isEmpty()).count() - somewhere.size());
  }

  /** So viele gelesene Bücher, zu denen die Anleitung keine Herkunft kennt. */
  int strangeBooks() {
    return (int) reads.stream().filter(r -> r.book == null && options(r).isEmpty()).count();
  }

  private boolean isEcho(String words, String time) {
    if (words.isEmpty()) return false;
    long passed = secondsSince(time);
    return passed >= 0 && passed <= ECHO;
  }

  private long secondsSince(String time) {
    return Duration.between(Hero.time(time), Hero.time(now)).toSeconds();
  }

  private Guide.Step step(String key) {
    return guide.sections().stream().flatMap(s -> s.steps().stream()).filter(s -> s.key().equals(key)).findFirst().orElse(null);
  }

  /** Ein dauerhafter Bonus neben der Hauptquest. */
  private boolean isOptional(String key) {
    var step = step(key);
    return step != null && step.isBonus() && !step.isStory();
  }

  /**
   * Gab es hier einen neuen Anlauf auf einen Bonus, zu dem der Spieler „Nein“ gesagt hat? Sicher ist es, wenn sein Boss
   * wieder spricht. Wer dort starb oder lange blieb, wird höchstens noch einmal gefragt. Nur durchzulaufen ist kein Anlauf.
   */
  private void tryAgain(String id, String boss) {
    missing.removeIf(key -> isOptional(key) && placeOf(key).startsWith(id + "/") && (!boss.isEmpty() && (step(key).isAbout(boss) || step(placeOf(key)).isAbout(boss)) || boss.isEmpty() && askedAgain.add(key)));
  }

  /** Es geht in ein anderes Gebiet. Dort beginnt ein neuer Besuch. */
  private void leave(String next) {
    long stayed = enteredAt.isEmpty() ? 0 : secondsSince(enteredAt);
    if (stayed > SHORT_VISIT) fought.add(zone);
    if (stayed > LONG_VISIT) tryAgain(zone, "");
    fought.remove(next);
    lost.remove(next);
    enteredAt = now;
    visit = events.size();
  }

  /** Kann es beim letzten Besuch in diesem Gebiet einen Kampf gegeben haben? */
  boolean hasFought(String id) {
    return fought.contains(id);
  }

  /** Endete der letzte Kampf in diesem Gebiet mit dem eigenen Tod? */
  boolean hasLost(String id) {
    return lost.contains(id);
  }

  /** Nur das Gesprochene, ohne den Namen davor und ohne die Schriftbefehle des Spiels wie {@code <i>{Text}}. */
  private static String sentence(String text) {
    return text.substring(text.indexOf(": ") + 2).replaceAll("<[^<>]*>\\{([^{}]*)}", "$1").strip();
  }

  /** Der Satz dieses Bosses vor einem Tod. Leer, wenn der Tod woanders war, niemand sprach oder ein anderer. */
  private String wordsOf(Guide.Step step, Death death) {
    return death.zone().equals(step.section().id()) && step.isAbout(guide.speaker(death.words())) ? death.words() : "";
  }

  /** Der Satz dieses Bosses vor dem letzten Tod, mit back = 1 vor dem davor. Es zählen alle Tode, auch die anderswo. */
  private String wordsBefore(Guide.Step step, int back) {
    return ends.size() <= back ? "" : wordsOf(step, ends.get(ends.size() - 1 - back));
  }

  private static Guide.Cue cueIn(Guide.Step step, String words) {
    return step.cues().stream().filter(c -> c.isIn(words)).findFirst().orElse(null);
  }

  /** Was dieser Boss kurz vor dem letzten Tod sagte, leer, wenn es nichts gab. */
  String lastWords(Guide.Step step) {
    String words = wordsBefore(step, 0);
    return words.isEmpty() ? "" : sentence(words);
  }

  /** So oft fiel dieser Satz schon kurz vor einem Tod hier. */
  int timesHeard(Guide.Step step) {
    return (int) ends.stream().map(d -> wordsOf(step, d)).filter(w -> !w.isEmpty() && sentence(w).equals(lastWords(step))).count();
  }

  /** Der Angriff, den dieser Boss kurz vor dem letzten Tod angekündigt hat, oder null. */
  Guide.Cue lastCue(Guide.Step step) {
    return cueIn(step, wordsBefore(step, 0));
  }

  /** Kam vor den letzten beiden Toden derselbe Angriff? Dann die Sätze, mit denen er angekündigt wurde, sonst nichts. Es zählt der Angriff, nicht der Wortlaut. */
  List<String> sameAgain(Guide.Step step) {
    var cue = lastCue(step);
    if (cue == null || !cue.equals(cueIn(step, wordsBefore(step, 1)))) return List.of();
    return Stream.of(wordsBefore(step, 1), wordsBefore(step, 0)).map(cue::spoken).distinct().toList();
  }

  /** Das Spiel meldet die Wahl der Aufstiegsklasse nicht. Sie zeigt sich am neuen Namen der Klasse oder am ersten Punkt darin. */
  private void ascend() {
    if (isAscended()) return;
    events.add(new Event(zone, ASCENDED));
    doneCache.clear();
  }

  boolean isAscended() {
    return events.stream().anyMatch(e -> e.text().equals(ASCENDED));
  }

  /** Im Endgame ist das Hideout so gut wie die Stadt: Dort stehen Händler und Map Device. */
  boolean isInTown() {
    return inHideout || isTown(zone);
  }

  static boolean isTown(String id) {
    return id.toLowerCase().endsWith("_town");
  }

  /** Das Gebiet außerhalb der Städte, in dem man zuletzt war, leer vor dem ersten. */
  String lastField() {
    return events.reversed().stream().filter(e -> e.text().startsWith("@") && !isTown(e.zone()) && !e.zone().equals(HIDEOUT)).map(Event::zone).findFirst().orElse("");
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
    int tier = guide.atlas().tier(id, zoneLevel);
    if (tier == 0) return;
    // Bei einer unbekannten Karte ist die Stufe nur aus dem Gebietslevel abgeleitet. Eine Karte war es, für mehr reicht das nicht als Beleg.
    boolean sure = guide.atlas().isKnown(id);
    if (sure) bestTier = Math.max(bestTier, tier);
    events.add(new Event(id, OPENED + (sure ? tier : 1)));
  }

  /** So oft ist man bisher in eine Karte gegangen, auch zurück in dieselbe. */
  int mapVisits() {
    return mapVisits;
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
    return deathsInMaps.getOrDefault(map, 0);
  }

  /** Der höchste Akt, in dem man bisher war, mindestens der erste. */
  int highestAct() {
    return Math.max(1, maxAct);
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
    // Eine Prüfung besteht aus Vorraum und mehreren Etagen, alle unter einem Namen.
    if (guide.isTrial(zone)) return guide.nameOf(zone);
    if (Atlas.isMap(zone)) return zone + "/" + opened.size();
    return zone + "/" + guide.sections().stream().filter(s -> s.id().equals(zone)).flatMap(s -> s.steps().stream())
        .filter(s -> s.isStory() && isOpen(s)).map(Guide.Step::title).findFirst().orElse("");
  }

  /** Ein betretenes Gebiet zählt als Fortschritt, wenn dort die Hauptquest weitergeht. */
  private void enter(String id) {
    Guide.Section section = null;
    for (var s : guide.sections()) if (s.id().equals(id) && isVisible(s) && !waits(s)) section = s;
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
    entered.put(section.index(), events.size() - 1);
    reached = Math.max(reached, section.index());
  }

  static boolean isSide(Guide.Section section) {
    return section.get("seite").equals("ja");
  }

  boolean isPassed(Guide.Section section) {
    return section.act() > 0 && section.act() < maxAct || isPassed(section, 0);
  }

  /** Ging es seit dieser Stelle im Verlauf hinter dem Abschnitt weiter? In einer Gruppe ist die Reihenfolge frei, dort beweist das nichts. */
  private boolean isPassed(Guide.Section section, int since) {
    return entered.entrySet().stream().filter(e -> e.getValue() >= since && e.getKey() > section.index()).map(e -> guide.sections().get(e.getKey()).get("gruppe"))
        .anyMatch(group -> group.isEmpty() || !group.equals(section.get("gruppe")));
  }

  // Der Spieler kann die Werkbank schon benutzen, ohne mit dieser Figur das Werkzeug abgegeben zu haben.
  private boolean benchAvailable;

  boolean hasBench() {
    return benchAvailable || guide.sections().stream().flatMap(s -> s.steps().stream()).anyMatch(s -> s.isBench() && isTicked(s));
  }

  boolean isDone(Guide.Step step) {
    if (benchAvailable && (step.isBench() || step.get("ziel").equals("Salvage Bench") || step.get("quest").equals("Finding the Forge"))) return true;
    if (reopened.containsKey(step.key())) return isDoneAgain(step, reopened.get(step.key()));
    if (ticked.containsKey(step.key())) return true;
    var delivery = guide.deliveryOf(step);
    if (delivery != null && isDone(delivery)) return true;
    String with = step.get("mit");
    if (!with.isEmpty() && guide.sections().stream().flatMap(s -> s.steps().stream()).anyMatch(s -> s.id().equals(with) && isDone(s))) return true;
    return doneCache.computeIfAbsent(step, this::isDoneByLog);
  }

  /** Hat der Spieler den Schritt selbst abgehakt? */
  boolean isTicked(Guide.Step step) {
    return ticked.containsKey(step.key());
  }

  /** Nach dem Wieder-Öffnen zählt nur, was danach kam. Eine neuere Meldung des Spiels gewinnt gegen den älteren Klick. */
  private boolean isDoneAgain(Guide.Step step, int since) {
    String signals = step.get("fertig");
    return !signals.isEmpty() && end(step.section().id(), signals, since) >= 0 || step.isStory() && !step.get("bleibt").equals("ja") && isPassed(step.section(), since);
  }

  private boolean isDoneByLog(Guide.Step step) {
    var section = step.section();
    String signals = step.get("fertig");
    if (!signals.isEmpty() && isReported(step, signals)) return true;
    if (step.isStory()) {
      if (step.get("bleibt").equals("ja")) return false;
      if (isPassed(section) || section.steps().stream().dropWhile(s -> !s.equals(step)).skip(1).anyMatch(s -> s.isStory() && isTold(s))) return true;
      if (section.isTown() && !section.get("gruppe").isEmpty()) return signals.isEmpty() && leftTownAfter(section);
      return signals.isEmpty() && !section.get("weiter").isEmpty() && !section.get("weiter").endsWith("_town")
          && wasIn(section.get("weiter"), section);
    }
    // Alles Freiwillige ohne eigene Meldung hakt nur der Spieler ab. Dort gewesen zu sein beweist nichts.
    return false;
  }

  /**
   * Stand dieser freiwillige Schritt in der Stadt schon einmal da? Dann muss er nicht bei jedem Besuch wieder vorn stehen. Geschafft ist er
   * damit nicht, denn das Spiel meldet ihn nicht. Nach dem Wieder-Öffnen steht er noch einmal da.
   */
  boolean isSeen(Guide.Step step) {
    return !step.isStory() && !step.isBonus() && step.section().isTown() && step.get("fertig").isEmpty() && !isDone(step) && visitedAndLeft(step, reopened.getOrDefault(step.key(), 0));
  }

  /** Hat das Spiel diesen Schritt mit einem Satz gemeldet? Bei einem Pflichtschritt ist dann auch geschafft, was im selben Gebiet davor kommt. */
  boolean isTold(Guide.Step step) {
    String signals = step.get("fertig");
    return !signals.isEmpty() && !signals.contains("gebiet ") && isReported(step, signals);
  }

  /** Kam die Meldung? Manche Bosse sagen ihren letzten Satz schon im Kampf. Spricht so einer beim selben Besuch weiter, lebt er noch. */
  private boolean isReported(Guide.Step step, String signals) {
    String here = step.section().id();
    int end = end(here, signals);
    if (end < 0 || !step.get("vorschnell").equals("ja")) return end >= 0;
    return speeches.entrySet().stream().filter(e -> e.getKey().startsWith(here + "/")).filter(e -> end > e.getValue().visit() && step.isAbout(e.getKey().substring(here.length() + 1)))
        .allMatch(e -> end(here, signals, e.getValue().at()) >= 0);
  }

  /** Ist der Kampf gewonnen und nur noch offen, ob der Spieler die Belohnung genommen hat? Das meldet das Spiel nicht. */
  boolean isHalfway(Guide.Step step) {
    return !step.get("zwischen").isEmpty() && !isDone(step) && (won.contains(step.key()) || matches(step.section().id(), step.get("zwischen")));
  }

  /** Ist das die letzte offene von mehreren Prüfungen, die zusammengehören (Feld „rest“)? */
  boolean isLastOfGroup(Guide.Step step) {
    return !step.get("rest").isEmpty() && !isDone(step) && !isHalfway(step) && step.section().steps().stream().filter(s -> !s.equals(step) && !s.get("rest").isEmpty()).allMatch(s -> isDone(s) || isHalfway(s));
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

  /** War man hier, seit der Schritt dran ist, und danach wieder woanders? */
  boolean visitedAndLeft(Guide.Step step) {
    return visitedAndLeft(step, 0);
  }

  /** Ebenso, aber erst ab dieser Stelle im Verlauf. */
  private boolean visitedAndLeft(Guide.Step step, int since) {
    int from = start(step.section());
    if (from >= 0 && !step.get("wenn").isEmpty()) from = end(step.section().id(), step.get("wenn"));
    if (from < 0) return false;
    boolean there = false;
    for (int i = Math.max(0, Math.max(from, since) - 1); i < events.size(); i++) {
      var event = events.get(i);
      if (event.zone().equals(step.section().id())) there = true;
      else if (there) return true;
    }
    return false;
  }

  /** War man nach den Kämpfen, von denen dieser Abschnitt handelt, in der Stadt und ist wieder losgezogen? Dann ist dort abgegeben, was man mitgebracht hat. */
  private boolean leftTownAfter(Guide.Section town) {
    int from = 0;
    for (var fight : guide.before(town)) {
      int won = ticked.getOrDefault(fight.key(), fight.get("fertig").isEmpty() ? -1 : end(fight.section().id(), fight.get("fertig")));
      if (won < 0) return false;
      from = Math.max(from, won);
    }
    boolean there = false;
    for (int i = 0; i < events.size(); i++) {
      var event = events.get(i);
      if (!event.text().startsWith("@")) continue;
      boolean here = event.zone().equals(town.id());
      if (i >= from && there && !here) return true;
      there = here;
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
    var find = guide.findOf(step);
    if (find != null && find.section().equals(step.section()) && !isDone(find)) return false;
    return isVisible(step.section()) && (step.get("wenn").isEmpty() || matches(step.section().id(), step.get("wenn"))) && !(step.isStory() && waits(step.section()));
  }

  /**
   * Fehlt vor diesem Abschnitt noch ein Kampf? Im Gebiet des Bosses gewesen zu sein ist kein Sieg. Wo Vadem danach
   * fragt, gilt der Kampf bis zur Antwort als offen, überall sonst nur, wenn der Spieler „Noch nicht“ gesagt hat. Hat
   * der Boss gesprochen und reicht das der Anleitung, gilt er nur nach einem Tod dort als offen.
   */
  private boolean waits(Guide.Section section) {
    return guide.before(section).stream().anyMatch(s -> !isDone(s) && (isDenied(s) || (Guide.trusts(section) ? hasLost(s.section().id()) : guide.asksIn(section.id()))));
  }

  boolean isOpen(Guide.Step step) {
    return isVisible(step) && !isDone(step);
  }

  boolean wasVisited(String id) {
    return lastVisit(id) >= 0;
  }

  /** Die Stelle im Verlauf, an der man zuletzt in dieses Gebiet kam, oder -1. */
  int lastVisit(String id) {
    return events.lastIndexOf(new Event(id, "@" + id));
  }

  private void own(String command) {
    if (command.startsWith("einlesen\t")) {
      for (String part : command.substring(9).split("\t")) own(part);
      return;
    }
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
      case "werkbank" -> {
        benchAvailable = true;
        doneCache.clear();
        settle();
      }
      case "haken" -> guide.currentKeys(rest).forEach(this::tick);
      case "offen" -> guide.currentKeys(rest).forEach(this::reopen);
      case "gewonnen" -> {
        won.addAll(guide.currentKeys(rest));
        doneCache.clear();
      }
      case "fehlt" -> {
        var keys = guide.currentKeys(rest);
        missing.addAll(keys);
        for (var read : reads) if (read.book == null) read.from = read.from.stream().filter(b -> !keys.contains(b.key())).toList();
        settle();
      }
      case "buch" -> answer(words[0], guide.currentKeys(rest.substring(words[0].length() + 1)).getFirst());
      case "buch-unklar" -> {
        if (space > 0) reads.stream().filter(r -> r.id.equals(words[0])).forEach(r -> r.isWaved = true);
        else if (asked() != null) asked().isWaved = true;
      }
      case "gemeldet" -> reported.addAll(guide.currentKeys(rest));
      case "punkte" -> {
        passives.clear();
        passives.addAll(List.of(words));
        pointsBefore = 0;
        setPoints = Math.max(0, spentPoints().size() - points());
        pointsUnclear = false;
      }
      case "verteilt" -> {
        pointsBefore = points() + setPoints - spentPoints().size();
        pointsUnclear = false;
      }
      case "aufstieg" -> ascend();
      case "verfolgen" -> {
        aim = guide.currentKeys(rest).getFirst();
        detour = "";
        arrived = "";
        doneCache.clear();
      }
      case "verfolgen-aus" -> {
        aim = "";
        detour = "";
        doneCache.clear();
      }
      case "abstecher" -> detour = aim.isEmpty() ? "" : guide.currentKeys(rest).getFirst();
      case "abstecher-aus" -> detour = "";
      case "wegpunkt" -> waypoints.add(words[0]);
      case "liga-aus" -> isLeagueHidden = true;
      case "liga-an" -> isLeagueHidden = false;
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
   * Spieler es gesagt haben, oder er war noch nie dort. Was vor dem Anfang des Logs lag, kann er immer haben.
   */
  boolean isMissing(Guide.Step step) {
    if (isUndecided(step)) return false;
    var place = guide.placeOf(step);
    var find = guide.findOf(step);
    boolean told = step.get("frage").isEmpty() || find != null && !find.get("fertig").isEmpty() && !isDone(find);
    return !isDone(step) && (missing.contains(step.key()) || isStillPlain(step) || !isBeforeLog(place) && (told || !wasWhere(step)));
  }

  /** Stehen Boni im Verlauf, bei denen offen ist, ob sie dieser Figur gehören? */
  boolean hasNameless() {
    return !nameless.isEmpty();
  }

  /** Nannte das Spiel beim letzten Levelaufstieg noch die Grundklasse, und war man seitdem in keiner Prüfung? Dann fehlt die Aufstiegsklasse sicher. */
  private boolean isStillPlain(Guide.Step step) {
    return plainSince >= 0 && step.get("fertig").equals(ASCENDED) && !isAscended() && guide.areas().ids(step.get("ort")).stream().noneMatch(id -> lastVisit(id) >= plainSince);
  }

  /** War man dort, wo es diesen Bonus gibt? Eine Prüfung steht in der Stadt, gemacht wird sie woanders. */
  private boolean wasWhere(Guide.Step bonus) {
    var place = guide.placeOf(bonus);
    boolean elsewhere = place.isTown() && !bonus.get("ort").isEmpty();
    return !elsewhere && wasVisited(place.id()) || guide.areas().ids(bonus.get("ort")).stream().anyMatch(this::wasVisited);
  }

  /** War der Charakter in diesem Abschnitt vielleicht schon, bevor sein Log beginnt? */
  boolean isBeforeLog(Guide.Section section) {
    return !fromStart && section.index() <= logStart;
  }

  /** Bei einer Abgabe zählt das Gebiet, in dem man das Fundstück holt. Die Stadt betritt man auch ohne es ständig. */
  private String placeOf(String key) {
    return guide.finds().entrySet().stream().filter(e -> e.getKey().key().equals(key)).map(e -> e.getValue().key()).findFirst().orElse(key);
  }

  boolean isReported(Guide.Step step) {
    return reported.contains(step.key());
  }

  private void tick(String key) {
    reopened.remove(key);
    claim(key);
    ticked.put(key, events.size());
    settle();
  }

  private void reopen(String key) {
    if (benchAvailable && guide.sections().stream().flatMap(s -> s.steps().stream()).anyMatch(s -> s.key().equals(key)
        && (s.get("quest").equals("Finding the Forge") || s.get("ziel").equals("Salvage Bench")))) {
      benchAvailable = false;
      doneCache.clear();
    }
    ticked.remove(key);
    won.remove(key);
    reopened.put(key, events.size());
    release(key);
    settle();
  }

  boolean isFromStart() {
    return fromStart;
  }

  /** Abschnitt, bis zu dem die Hauptquest sicher gekommen ist. */
  int reached() {
    return reached;
  }

  /**
   * Die letzten Meldungen, damit sich ein gemeldeter Fehler nachvollziehen lässt. Wer die Datei weitergibt, soll keinen Namen
   * mitgeben, auch keinen, den Vadem nicht kennt. Deshalb steht hier nie die Zeile selbst, sondern nur, was die Anleitung davon kennt.
   */
  String recent(int count) {
    var tail = events.subList(Math.max(0, events.size() - count), events.size());
    String out = String.join(" / ", tail.stream().map(e -> e.text().startsWith("@") ? e.text() : e.zone() + ": " + guide.outline(e.text())).toList());
    return nameless.isEmpty() ? out : out + " / Boni ohne klare Figur: " + nameless.size();
  }

  Set<String> passives() {
    return passives;
  }

  /** Freie Skillpunkte oder -1, wenn das Log den Charakter nicht von Anfang an kennt. */
  int freePoints() {
    return !fromStart || level == 0 ? -1 : Math.max(0, points() + setPoints - spentPoints().size() - pointsBefore);
  }

  /** Alle Punkte aus Leveln und Büchern. */
  private int points() {
    return level - 1 + questPoints;
  }

  /** Die verteilten Punkte im Passivbaum, ohne die der Aufstiegsklasse. */
  Set<String> spentPoints() {
    return passives.stream().filter(id -> !id.startsWith("Ascendancy")).collect(Collectors.toCollection(LinkedHashSet::new));
  }

  /** Freie Skillpunkte, soweit die Zahl sicher ist, sonst 0. */
  int pointsToSpend() {
    return pointsUnclear ? 0 : Math.max(0, freePoints());
  }

  /** Kennt Vadem den Charakter von Anfang an, hat aber nicht jeden Aufstieg gesehen? Dann stimmt die Zahl freier Punkte vielleicht nicht. */
  boolean arePointsUnclear() {
    return pointsUnclear && freePoints() >= 0;
  }

  /** Hat Vadem gesehen, wie jeder einzelne Punkt verteilt wurde? */
  boolean isEveryPointKnown() {
    return freePoints() >= 0 && !pointsUnclear;
  }

  /** Zwischen zwei Aufstiegen fehlen Level. Was dabei verteilt wurde, fehlt dann auch. */
  void missLevels() {
    pointsUnclear = true;
  }

  int count(Guide.Step step, String signal) {
    int n = 0;
    for (int from = after(0, signal, step.section().id()); from >= 0; from = after(from, signal, step.section().id())) n++;
    return n;
  }

  /**
   * Signale: || heißt oder, && heißt und, -> heißt danach. Ein Signal ist "gebiet ID" (auch mehrere mit
   * Komma), "stufe N" (eine neue Karte ab dieser Stufe), "geschafft TITEL" (ein anderer Schritt), "TEXT", "hier TEXT" (nur in diesem Gebiet) oder
   * "in ID TEXT" (nur in jenem Gebiet). "2x " davor heißt zweimal.
   */
  private boolean matches(String here, String signals) {
    return end(here, signals) >= 0;
  }

  private int end(String here, String signals) {
    return end(here, signals, 0);
  }

  /** Ebenso, aber das letzte Ereignis muss an oder nach dieser Stelle im Verlauf stehen. */
  private int end(String here, String signals, int since) {
    int best = -1;
    for (String way : signals.split("\\|\\|")) {
      int all = 0;
      for (String part : way.split("&&")) {
        int from = 0;
        String[] steps = part.split("->");
        for (int i = 0; i < steps.length && from >= 0; i++) from = after(i == steps.length - 1 ? Math.max(from, since) : from, steps[i].strip(), here);
        all = all < 0 || from < 0 ? -1 : Math.max(all, from);
      }
      if (all > 0 && (best < 0 || all < best)) best = all;
    }
    return best;
  }

  /** Die Stelle im Verlauf, an der ein Schritt geschafft war, vom Spieler abgehakt oder vom Spiel gemeldet, oder -1. */
  private int doneAt(String title) {
    var step = guide.sections().stream().flatMap(s -> s.steps().stream()).filter(s -> s.id().equals(title)).findFirst().orElse(null);
    if (step == null) return -1;
    if (ticked.containsKey(step.key())) return ticked.get(step.key());
    String signals = step.get("fertig");
    return signals.isEmpty() ? -1 : end(step.section().id(), signals, reopened.getOrDefault(step.key(), 0));
  }

  private static boolean isCampaign(String zone) {
    int act = Guide.actOf(zone);
    return act > 0 && act < Atlas.ACT;
  }

  /** Position hinter dem gesuchten Ereignis oder -1. */
  private int after(int from, String signal, String here) {
    if (signal.startsWith("geschafft ")) {
      int at = doneAt(signal.substring(10));
      return at >= from ? at : -1;
    }
    String only = "";
    boolean inCampaign = false;
    if (signal.startsWith("hier ")) {
      only = here;
      signal = signal.substring(5);
    } else if (signal.startsWith("kampagne ")) {
      inCampaign = true;
      signal = signal.substring(9);
    } else if (signal.startsWith("in ")) {
      String[] parts = signal.split(" ", 3);
      only = parts[1];
      signal = parts[2];
    }
    // Die Meldung ist bei jedem Buch dieselbe. Es zählt, welches es war, nicht, wo es gelesen wurde.
    if (Guide.isBook(signal)) {
      int at = readAt(only);
      return at > from ? at : -1;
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
          : zones.isEmpty() ? Guide.says(event.text(), signal) : event.text().startsWith("@") && zones.contains(event.zone());
      if (hit && (only.isEmpty() || event.zone().equals(only)) && (!inCampaign || isCampaign(event.zone())) && --needed == 0) return i + 1;
    }
    return -1;
  }
}
