package vadem;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Alle eigenen Charaktere. Das Log nennt beim Einloggen keinen Namen. Erkannt wird der Charakter daran, dass
 * er wieder in demselben Gebiet mit derselben Kennzahl steht, sonst am letzten Aufenthaltsort. Der nächste
 * Levelaufstieg nennt den Namen und korrigiert eine falsche Zuordnung. Ein Name, den Vadem noch nicht kennt, kann
 * dabei auch einem Mitspieler gehören. Dann entscheidet der Spieler.
 */
final class Roster {
  private static final Pattern LOGIN = Pattern.compile("^Async connecting to \\S*login");
  private static final Pattern STRANGER = Pattern.compile("^: (\\S+) has (?:joined|left) the area");

  /** Ein neuer Name, der aufstieg, als noch nicht feststand, wer spielt. */
  record Unknown(String name, String type, int level) {}

  private final Guide guide;
  /** Namen, zu denen der Spieler „Nein“ gesagt hat. Sie gelten bis zum Beenden und stehen nirgends auf der Festplatte. */
  private final Set<String> denied;
  private final Set<String> strangers = new HashSet<>();
  /** Bis dahin hat eine Fassung mitgelesen, die Bücher noch anders zuordnete. Leer, wenn es keine gab. */
  private final String booksSince;
  private final List<Hero> heroes = new ArrayList<>();
  /** Boni mit einem Namen, der noch zu keiner eigenen Figur gehört. Sie bleiben im Arbeitsspeicher, bis feststeht, wem sie gehören. */
  private final List<Entry> held = new ArrayList<>();
  /** Was seit dem letzten Abholen in den eigenen Verlauf gehört. */
  private final List<Entry> fresh = new ArrayList<>();
  private Hero current;
  private int sessionStart;
  /** Wann die laufende Sitzung begann, leer vor der ersten. */
  private String since = "";
  /** Eingeloggt, aber noch in keinem Gebiet. Bis dahin gehört zur neuen Sitzung noch nichts. */
  private boolean waiting = true;
  /** Der Spieler hat schon vor dem ersten Gebiet gesagt, mit wem er spielt. */
  private boolean chosen;
  private boolean sure;
  /** Zählt die Sitzungen. In einer Sitzung spielt immer derselbe Charakter, auch wenn sich erst später klärt, welcher. */
  private int sessions;
  private Unknown unknown;
  private boolean isJournalStale;

  Roster(Guide guide) {
    this(guide, Set.of());
  }

  Roster(Guide guide, Set<String> denied) {
    this(guide, denied, "");
  }

  Roster(Guide guide, Set<String> denied, String booksSince) {
    this.guide = guide;
    this.denied = denied;
    this.booksSince = booksSince;
    this.current = hero(1);
  }

  private Hero hero(int number) {
    return new Hero(guide, strangers, number, booksSince);
  }

  Hero current() {
    return current;
  }

  /** Der einzige bekannte Charakter, null, wenn es mehrere gibt oder der eine noch keinen Namen hat. */
  Hero only() {
    return heroes.size() == 1 && !heroes.getFirst().name().isEmpty() ? heroes.getFirst() : null;
  }

  /** Bekannte Charaktere mit Namen, zuletzt gespielte zuerst. */
  List<Hero> named() {
    return heroes.reversed().stream().filter(h -> !h.name().isEmpty()).toList();
  }

  /** Ist der gezeigte Charakter nur vermutet? Kennt Vadem bloß einen, gibt es nichts zu verwechseln. */
  boolean isGuess() {
    return isUnsure() && named().size() > 1;
  }

  /** Steht noch nicht fest, wer spielt? */
  boolean isUnsure() {
    return !sure && !waiting && !current.name().isEmpty();
  }

  /** Eingeloggt, aber noch in keinem Gebiet. */
  boolean isWaiting() {
    return waiting;
  }

  /** Kann sich noch herausstellen, dass jemand anderes spielt, oder fehlt der Name ganz? */
  boolean isOpen() {
    return !sure || current.name().isEmpty();
  }

  String since() {
    return since;
  }

  /** Wem die Sitzung gehört, die zu diesem Zeitpunkt begann, oder null, wenn der Verlauf sie nicht mehr kennt. */
  Hero ownerOf(String start) {
    return heroes.reversed().stream().filter(h -> h.enteredAt(start)).findFirst().orElse(null);
  }

  /** Hat sich dieser Name als der eines Mitspielers herausgestellt? */
  boolean isStranger(String name) {
    return strangers.contains(name);
  }

  /** Vielleicht spielt gerade jemand, den Vadem noch nicht kennt. Sonst null. */
  Unknown unknown() {
    return unknown;
  }

  void dismiss() {
    unknown = null;
  }

  /** Was in den eigenen Verlauf gehört und noch nicht abgeholt ist. Namen fremder Spieler sind nie dabei. */
  List<Entry> takeFresh() {
    var out = List.copyOf(fresh);
    fresh.clear();
    return out;
  }

  /** Verarbeitet einen Eintrag und meldet, ob sich dadurch etwas geändert hat. */
  boolean accept(Entry entry) {
    String text = entry.text();
    String english = guide.language().english(text);
    if (!english.equals(text)) {
      // Level und Tod versteht Vadem so auch, Quests und Bosse aber nicht. Deshalb bleibt gemerkt, dass das Spiel anders spricht.
      boolean changed = accept(new Entry(entry.time(), english));
      return current.hearsTranslated() || changed;
    }
    if (text.startsWith("!charakter ")) {
      choose(text.substring(11));
      return keep(entry);
    }
    var confirmed = Hero.NEW.matcher(text);
    if (confirmed.find()) {
      var known = find(confirmed.group(2));
      moveSession(known != null ? known : hero(1));
      sure = true;
      unknown = null;
      return add(entry);
    }
    if (LOGIN.matcher(text).find()) {
      waiting = true;
      chosen = false;
      unknown = null;
      return keep(entry);
    }
    if (Progress.isForeignLevel(text)) return current.hears(false);
    if (Stream.of(STRANGER, Progress.LEVEL, Progress.SLAIN, Progress.POINTS).anyMatch(p -> p.matcher(text).find())) current.hears(true);
    var stranger = STRANGER.matcher(text);
    if (stranger.find()) return meet(stranger.group(1));
    var up = Progress.LEVEL.matcher(text);
    if (up.find()) return level(entry, up.group(1), up.group(2), Integer.parseInt(up.group(3)));
    var slain = Progress.SLAIN.matcher(text);
    if (slain.find()) return slain(entry, slain.group(1));
    if (!Progress.isRelevant(text, guide, current.progress().zone) || isPlayer(text)) return false;
    // Den Bonus, den ein Mitspieler bekommt, schreibt das Spiel mit dessen Namen dazu.
    var received = Progress.RECEIVED.matcher(text);
    if (received.find() && find(received.group(1)) == null) {
      if (strangers.contains(received.group(1)) || denied.contains(received.group(1)) || sure && !current.name().isEmpty()) return false;
      current.add(entry);
      held.add(entry);
      return false;
    }
    var area = Progress.AREA.matcher(text);
    if (area.find() && waiting) start(entry.time(), area.group(2), area.group(3));
    return add(new Entry(entry.time(), guide.quote(text)));
  }

  /** Sagt das ein Spieler, dessen Namen Vadem kennt? */
  private boolean isPlayer(String text) {
    int colon = text.indexOf(": ");
    if (colon < 1) return false;
    String name = text.substring(0, colon);
    return strangers.contains(name) || denied.contains(name) || heroes.stream().anyMatch(h -> h.name().equals(name));
  }

  private boolean add(Entry entry) {
    current.add(entry);
    if (sure && !current.name().isEmpty()) {
      for (var bonus : held) if (bonus.text().startsWith(": " + current.name() + " ")) fresh.add(bonus);
      held.clear();
    }
    return keep(entry);
  }

  private boolean keep(Entry entry) {
    fresh.add(entry);
    return true;
  }

  // ---------- Namen ----------

  /** Wer ein Gebiet betritt oder verlässt, ist ein Mitspieler. Meldet, ob Vadem ihn für jemand anderen gehalten hat. */
  private boolean meet(String name) {
    var mistaken = heroes.stream().filter(h -> h.name().equals(name)).toList();
    if (!strangers.add(name)) return false;
    boolean asked = unknown != null && unknown.name().equals(name);
    if (asked) unknown = null;
    for (var hero : mistaken) {
      hero.refresh();
      if (hero.lastLevel() != null) fresh.add(hero.lastLevel());
    }
    isJournalStale |= !mistaken.isEmpty();
    return asked || !mistaken.isEmpty();
  }

  /**
   * Dieselben Einträge ohne alles, was andere Spieler verrät. Wer aufsteigt oder stirbt und kein eigener Charakter ist,
   * kommt darin nicht vor, und Gesprochenes nur, wenn es heute noch zählt. Einen Bonus mit fremdem Namen behält Vadem nur,
   * solange noch eine eigene Figur ohne Namen da ist, der er gehören kann.
   */
  List<Entry> withoutStrangers(List<Entry> entries) {
    var own = heroes.stream().map(Hero::name).collect(Collectors.toSet());
    var named = heroes.stream().noneMatch(h -> h.name().isEmpty()) ? Stream.of(Progress.LEVEL, Progress.SLAIN, STRANGER, Progress.RECEIVED).toList() : List.of(Progress.LEVEL, Progress.SLAIN, STRANGER);
    var out = new ArrayList<Entry>();
    String zone = "";
    for (var entry : entries) {
      String text = entry.text();
      var area = Progress.AREA.matcher(text);
      if (area.find()) zone = area.group(2);
      boolean known = named.stream().map(p -> p.matcher(text)).filter(Matcher::find).allMatch(m -> own.contains(m.group(1)));
      boolean spoken = !entry.isOwn() && text.indexOf(": ") > 0;
      if (known && (!spoken || Progress.isRelevant(text, guide, zone) && !isPlayer(text))) out.add(spoken ? new Entry(entry.time(), guide.quote(text)) : entry);
    }
    return out;
  }

  /** Steht im gespeicherten Verlauf noch der Name eines Mitspielers? Die Frage zählt nur einmal. */
  boolean wasJournalStale() {
    boolean was = isJournalStale;
    isJournalStale = false;
    return was;
  }

  private Hero find(String name) {
    return heroes.reversed().stream().filter(h -> h.name().equals(name)).findFirst().orElse(null);
  }

  private boolean level(Entry entry, String name, String type, int level) {
    if (strangers.contains(name)) return false;
    var known = name.equals(current.name()) ? current : find(name);
    if (known != current && sure && !current.name().isEmpty()) {
      // Ein Mitspieler. Der Name bleibt nur im Arbeitsspeicher, falls sich der bisherige noch als der eines anderen herausstellt.
      current.add(entry);
      return false;
    }
    if (known != null) {
      // Eine ältere Zeile, zum Beispiel aus einem neu geschriebenen Log, ändert nichts mehr.
      if (level <= known.level() && known.lastLevel() != null && entry.time().compareTo(known.lastLevel().time()) < 0) return false;
      if (level < known.level()) replace(known);
      else moveSession(known);
    } else if (!current.name().isEmpty()) {
      if (denied.contains(name)) return false;
      if (unknown == null || unknown.name().equals(name)) unknown = new Unknown(name, type, level);
      return true;
    }
    sure = true;
    unknown = null;
    return add(entry);
  }

  /** Ein Name gehört immer nur einem Charakter. Sinkt sein Level, gibt es den alten nicht mehr, und ein neuer heißt genauso. */
  private void replace(Hero old) {
    moveSession(hero(old.number() + 1));
    heroes.remove(old);
  }

  /** Stirbt ein eigener Charakter, steht fest, wer spielt. Alle anderen Tode gehen niemanden etwas an. */
  private boolean slain(Entry entry, String name) {
    var known = name.equals(current.name()) ? current : sure ? null : find(name);
    if (known == null) return false;
    moveSession(known);
    sure = true;
    unknown = null;
    return add(entry);
  }

  // ---------- Sitzungen ----------

  /** Der Spieler sagt selbst, mit wem er spielt. */
  private void choose(String name) {
    var hero = find(name);
    if (hero == null) return;
    moveSession(hero);
    sure = true;
    unknown = null;
    if (!waiting) return;
    chosen = true;
    sessions++;
  }

  private void start(String time, String zone, String seed) {
    waiting = false;
    if (goesOn(zone, seed)) return;
    since = time;
    sessions++;
    var recent = heroes.reversed();
    Hero found = seed.equals("1") ? null : recent.stream().filter(h -> h.knowsArea(zone, seed)).findFirst().orElse(null);
    sure = found != null || chosen;
    if (found == null && chosen) found = current;
    else if (found == null && Atlas.isHideout(zone)) {
      // Ins Hideout geht es vor allem zwischen den Karten. Wer schon dort war, ist wahrscheinlicher gemeint.
      found = recent.stream().filter(h -> h.progress().act() == Atlas.ACT).findFirst().or(() -> recent.stream().findFirst()).orElse(null);
    } else if (found == null && !zone.equals(Progress.FIRST_ZONE)) {
      found = recent.stream().filter(h -> h.progress().zone.equals(zone)).findFirst()
          .or(() -> recent.stream().filter(h -> Guide.actOf(h.progress().zone) == Guide.actOf(zone)).findFirst()).orElse(null);
    }
    chosen = false;
    use(found != null ? found : hero(1));
    sessionStart = current.size();
  }

  /**
   * Neu eingeloggt und zurück in derselben Instanz wie eben: Es spielt dieselbe Figur. Stand vorher nicht fest, welche, steht
   * es jetzt auch nicht fest. Beides ist dann eine Sitzung, und ein später genannter Name gilt für alles.
   */
  private boolean goesOn(String zone, String seed) {
    return !sure && !chosen && sessions > 0 && !current.name().isEmpty() && !seed.equals("1") && current.wasIn(zone, seed, sessionStart, current.size()) && !current.wasIn(zone, seed, 0, sessionStart);
  }

  private void use(Hero hero) {
    heroes.remove(hero);
    heroes.add(hero);
    current = hero;
  }

  /** Ordnet alles seit dem Einloggen einem anderen Charakter zu. Vor dem ersten Gebiet ist das noch nichts. */
  private void moveSession(Hero target) {
    if (target == current) return;
    var moved = waiting ? List.<Entry>of() : current.cut(sessionStart);
    if (current.size() == 0) heroes.remove(current);
    use(target);
    sessionStart = target.size();
    moved.forEach(target::add);
  }
}
