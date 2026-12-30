package vadem;

import java.util.LinkedHashMap;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Was Vadem über den gespielten Charakter weiß und nicht im Log steht: Ausrüstung, Skills, sein Ziel im Passivbaum. Es
 * kommt vom Spieler oder aus Path of Building und steht unter dem Namen des Charakters in den Einstellungen.
 */
final class Belongings {
  /** Womit alle Einträge beginnen, die zu einem Charakter gehören. Bis zum ersten Levelaufstieg nennt das Spiel keinen Namen, dann ziehen sie um. */
  static final List<String> KINDS = List.of("teil.", "waffe.", "fokus.", "saetze.", "ziel.", "skills.", "gems.", "gemstufen.", "eingelesen.", "code.", "gezeigt.", "build.", "vorher.", "werte.", "davor.", "rest.", "seit.");
  /** Steht in den Einstellungen für einen Zeilenumbruch, weil dort jede Zeile ein eigener Eintrag ist. */
  private static final String LINE_END = " ¶ ";
  private static final Pattern OLD_NOTE = Pattern.compile(" ¶ \\s*Note:[^¶\t]*(?= ¶ |\t|$)");
  /** Steht in den Einstellungen für einen Platz, an dem sicher nichts getragen wird. */
  private static final String NOTHING = "nichts";
  private static final int SKILLS_BACK = 3;

  private final Settings settings;
  private final Supplier<Hero> hero;
  private final Builds builds;
  private final Tiers tiers;
  private final GearCheck gearCheck;
  private final Runnable changed;

  Belongings(Settings settings, Supplier<Hero> hero, Builds builds, Tiers tiers, GearCheck gearCheck, Runnable changed) {
    this.settings = settings;
    this.hero = hero;
    this.builds = builds;
    this.tiers = tiers;
    this.gearCheck = gearCheck;
    this.changed = changed;
    dropNotes();
  }

  /** Bis Version 1.10 stand mit dem Teil auch die Notiz des Spielers in den Einstellungen, auch in dem, was sich zurücknehmen lässt. */
  private void dropNotes() {
    var changes = new LinkedHashMap<String, String>();
    for (String key : settings.keys()) {
      String value = settings.get(key, "");
      String clean = OLD_NOTE.matcher(value).replaceAll("");
      if (!clean.equals(value)) changes.put(key, clean);
    }
    if (!changes.isEmpty()) settings.save(changes);
  }

  private String name() {
    return hero.get().key();
  }

  // ---------- Ausrüstung ----------

  private String key(GearCheck.Place place) {
    return "teil." + name() + "." + place.name().toLowerCase();
  }

  /** Was der Charakter dort trägt, soweit es bekannt ist, sonst null. Neben einer Waffe für zwei Hände zählt in der zweiten nichts. */
  Item worn(GearCheck.Place place) {
    var item = saved(place);
    return place.isOffhand() && item != null && !gearCheck.fits(saved(place.otherHand()), item, passives()) ? null : item;
  }

  private Item saved(GearCheck.Place place) {
    String text = settings.get(key(place), "");
    return text.isEmpty() || text.equals(NOTHING) ? null : new Item(text.replace(LINE_END, "\n"));
  }

  private static String line(Item item) {
    return item.text().replace("\n", LINE_END);
  }

  private Collection<String> passives() {
    return hero.get().progress().passives();
  }

  /** Trägt der Charakter dort sicher nichts? */
  boolean isBare(GearCheck.Place place) {
    return settings.get(key(place), "").equals(NOTHING);
  }

  /**
   * Merkt sich ein Teil an einem Platz, null macht ihn unbekannt. Eine andere Waffe ersetzt auch die von Hand
   * gewählte Art. Was nicht mehr in die andere Hand passt, trägt der Charakter nicht mehr, und was dort jetzt ist, weiß Vadem nicht.
   */
  void wear(GearCheck.Place place, Item item) {
    shift(place, item);
    if (place == GearCheck.Place.WEAPON) settings.forget("waffe." + name());
    settings.set(key(place), item == null ? "" : line(item));
    settings.set(shownKey(place), item == null ? 0 : level());
    var offhand = place.isOffhand() ? place : place.otherHand();
    if (offhand != null && saved(offhand) != null && worn(offhand) == null) settings.forget(key(place.otherHand()));
    changed.run();
  }

  /** Ändert die eingelesenen Attribute und den Spirit um das, was dieser Wechsel ausmacht. */
  private void shift(GearCheck.Place place, Item next) {
    if (values().isEmpty()) return;
    var since = new LinkedHashMap<>(numbers(settings.get("seit." + name(), "")));
    adjust(since, place, next, next == null ? null : displaced(place, next));
    settings.set("seit." + name(), numbers(since));
  }

  private void adjust(Map<String, Integer> since, GearCheck.Place place, Item next, Item lost) {
    var gone = worn(place);
    if (gone != null ? next == null || !gone.text().equals(next.text()) : next != null || !isBare(place)) since.put("Ausrüstung", 1);
    if (!applies(place)) return;
    if (gone == null && !isBare(place)) since.put(UNSURE, 1);
    for (String key : MOVING) {
      int change = amount(next, key) - amount(gone, key) - amount(lost, key);
      if (change != 0) since.merge(key, change, Integer::sum);
    }
  }

  /** Ein bestätigter Satz kompatibler Teile. Null heißt ausdrücklich leer. Ausgelassene Plätze und der PoB-Stand bleiben erhalten. */
  void wearAll(Map<GearCheck.Place, Item> parts) {
    var changes = new LinkedHashMap<String, String>();
    var since = new LinkedHashMap<>(numbers(settings.get("seit." + name(), "")));
    for (var entry : parts.entrySet()) {
      var place = entry.getKey();
      var item = entry.getValue();
      adjust(since, place, item, null);
      changes.put(key(place), item == null ? NOTHING : line(item));
      changes.put(shownKey(place), "" + level());
      if (place == GearCheck.Place.WEAPON) changes.put("waffe." + name(), null);
    }
    if (!values().isEmpty()) changes.put("seit." + name(), numbers(since));
    settings.change(changes);
    changed.run();
  }

  private static int amount(Item item, String key) {
    return item == null ? 0 : key.equals("Spirit") || key.equals("SpiritUnreserved") ? item.spirit() : item.attribute(key);
  }

  /** Was der Charakter ablegen muss, wenn er dieses Teil anlegt, weil es nicht mehr in die andere Hand passt. Sonst null. */
  Item displaced(GearCheck.Place place, Item item) {
    if (place.otherHand() == null) return null;
    boolean weapon = place.isWeapon();
    var other = worn(place.otherHand());
    return other == null || gearCheck.fits(weapon ? item : other, weapon ? other : item, passives()) ? null : other;
  }

  /** Kann neben dieser Waffe etwas in der zweiten Hand stecken? Neben einem Bow nur ein Quiver. */
  boolean leavesHandFree(Item weapon) {
    var base = gearCheck.bases().of(weapon);
    return base != null && (GearCheck.leavesHandFree(base, passives()));
  }

  /** Die Waffe, für die es Kauftipps gibt: selbst gewählt, sonst die getragene, sonst aus dem Build, sonst die übliche der Klasse. */
  String weapon() {
    return weapon(GearCheck.Place.WEAPON);
  }

  String weapon(GearCheck.Place place) {
    var worn = worn(place);
    var base = worn == null ? null : gearCheck.bases().of(worn);
    var build = builds.current();
    String carried = base == null ? "" : base.kind();
    String planned = build == null ? "" : build.gear().stream().filter(g -> g.id().startsWith("Weapon") && g.isFor(level()))
        .flatMap(g -> tiers.weapons().stream().filter(w -> Pattern.compile("\\b" + w + "\\b").matcher(g.text()).find())).findFirst().orElse("");
    return settings.get("waffe." + name(), !carried.isEmpty() ? carried : planned.isEmpty() ? tiers.usual(hero.get().type()) : planned);
  }

  void changeWeapon(int step) {
    changeWeapon(step, weapon());
  }

  void changeWeapon(int step, String current) {
    var names = tiers.weapons();
    settings.set("waffe." + name(), names.get(Math.floorMod(names.indexOf(current) + step, names.size())));
    changed.run();
  }

  // ---------- Passivbaum ----------

  /** Das selbst gewählte Ziel im Passivbaum, leer wenn das nächste gelten soll. */
  String goal() {
    return settings.get("ziel." + name(), "");
  }

  void setGoal(String id) {
    settings.set("ziel." + name(), id);
    changed.run();
  }

  // ---------- Skills ----------

  Map<String, Integer> weaponSets() {
    String saved = settings.get("saetze." + name(), null);
    if (saved != null) return numbers(saved);
    var old = new LinkedHashMap<String, Integer>(values());
    old.put("Aktiv", old.getOrDefault("Waffensatz", 0));
    return old;
  }

  String focus() {
    return settings.get("fokus." + name(), "");
  }

  void focus(String skill) {
    settings.set("fokus." + name(), skill);
    changed.run();
  }

  /** Welche Support Gems in welchem Skill stecken, leer wenn es nicht bekannt ist. */
  Map<String, List<String>> skills() {
    var out = new LinkedHashMap<String, List<String>>();
    for (String part : settings.get("gems." + name(), "").split("\\|")) {
      String[] sides = part.split(">", 2);
      if (sides.length == 2 && !sides[0].isEmpty()) out.put(sides[0], sides[1].isEmpty() ? List.of() : List.of(sides[1].split(";")));
    }
    return out;
  }

  Map<String, Integer> skillLevels() {
    return numbers(settings.get("gemstufen." + name(), ""));
  }

  private static String line(Map<String, List<String>> skills) {
    return skills.entrySet().stream().map(e -> e.getKey() + ">" + String.join(";", e.getValue())).collect(Collectors.joining("|"));
  }

  /** Bis zu diesem Level hat der Spieler die Skills des Builds schon gesehen. Am Anfang gilt ein kleiner Rückblick. */
  int skillsSeen() {
    return settings.get(seenKey(), Math.max(1, level() - SKILLS_BACK));
  }

  /** Der Spieler hat seine Skills so umgestellt, wie der Build es vorsieht. Bis dahin fehlten ihm diese. */
  void seeSkills(List<Advice.Gap> gaps) {
    settings.set(seenKey(), level());
    if (!gaps.isEmpty()) {
      var own = new LinkedHashMap<>(skills());
      for (var gap : gaps) own.put(gap.skill(), gap.planned());
      settings.set("gems." + name(), line(own));
    }
    changed.run();
  }

  private String seenKey() {
    var build = builds.current();
    return "skills." + name() + "." + (build == null ? "" : build.file().getFileName().toString().replace('=', '-'));
  }

  // ---------- Aus Path of Building ----------

  /** Übernimmt, was der Plan nennt, und merkt sich, was vorher dastand. code ist der eingefügte Text, aus dem der Plan kommt, rest gehört zu {@link #rest}. */
  void take(Importer.Plan plan, String code, Map<String, Integer> rest) {
    int level = plan.code().level();
    var changes = new LinkedHashMap<String, String>();
    plan.gear().forEach((place, item) -> changes.put(key(place), line(item)));
    for (var place : plan.bare()) changes.put(key(place), NOTHING);
    if (plan.gear().containsKey(GearCheck.Place.WEAPON)) changes.put("waffe." + name(), null);
    for (var place : plan.gear().keySet()) changes.put(shownKey(place), "" + level);
    // Trägt er dort noch genau das, was der Code nennt, ist auch das jetzt wieder aktuell.
    if (plan.codeWins()) for (var place : plan.code().gear().keySet()) changes.put(shownKey(place), "" + level);
    if (plan.skills() != null) {
      changes.put("gems." + name(), line(plan.skills()));
      var sets = new LinkedHashMap<>(plan.code().sets());
      var previous = weaponSets();
      for (String skill : plan.skills().keySet()) if (!plan.code().skills().containsKey(skill)) {
        String key = "Satz:" + skill;
        if (previous.containsKey(key)) sets.put(key, previous.get(key));
      }
      changes.put("saetze." + name(), numbers(sets));
      var levels = new LinkedHashMap<>(plan.code().levels());
      // Ein unlesbarer Eintrag darf die Stufe einer deshalb beibehaltenen Gemme nicht löschen.
      skillLevels().forEach((skill, number) -> {
        if (plan.skills().containsKey(skill) && !plan.code().skills().containsKey(skill)) levels.put(skill, number);
      });
      changes.put("gemstufen." + name(), numbers(levels));
    }
    // Ist der Code älter als das, was Vadem schon weiß, sind es auch seine Zahlen.
    if (!plan.code().values().isEmpty() && (plan.codeWins() || values().isEmpty())) {
      if (!values().isEmpty() && values().get(LEVEL) < level) changes.put("davor." + name(), settings.get("werte." + name(), ""));
      var values = new LinkedHashMap<String, Integer>(Map.of(LEVEL, level));
      values.putAll(plan.code().values());
      changes.put("werte." + name(), numbers(values));
      changes.put("rest." + name(), numbers(rest));
      boolean partial = plan.code().gear().isEmpty() && plan.bare().isEmpty() && knowsAnyPiece()
          || !plan.code().broken().isEmpty() || !plan.codeWins() && !plan.texts(Importer.Kind.KEPT).isEmpty();
      changes.put("seit." + name(), partial ? numbers(Map.of("Ausrüstung", 1, UNSURE, 1)) : null);
    } else if (!values().isEmpty() && (!plan.gear().isEmpty() || !plan.bare().isEmpty() || plan.skills() != null)) {
      // Ein Import ohne neue Rechnung darf die alten DPS nicht auf die neuen Teile übertragen.
      var since = new LinkedHashMap<>(numbers(settings.get("seit." + name(), "")));
      since.put("Ausrüstung", 1);
      since.put(UNSURE, 1);
      changes.put("seit." + name(), numbers(since));
    }
    changes.put("eingelesen." + name(), "" + level);
    changes.put("code." + name(), digest(code));
    var all = new LinkedHashMap<String, String>();
    for (String key : backups()) all.put(key, null);
    changes.forEach((key, value) -> all.put(before(key), mark(settings.get(key, null)) + "\t" + mark(value)));
    all.putAll(changes);
    settings.change(all);
  }

  // Vor dem Einlesen: Unter „vorher.“ steht zu jeder Änderung der alte und der neue Wert, ein Minus für nichts.

  private String before(String key) {
    return "vorher." + name() + "." + key.replaceFirst(Pattern.quote("." + name()), ".*");
  }

  private List<String> backups() {
    return settings.keys().stream().filter(k -> k.startsWith("vorher." + name() + ".")).toList();
  }

  private static String mark(String value) {
    return value == null ? "-" : "+" + value;
  }

  boolean canUndo() {
    return !backups().isEmpty();
  }

  /** Stellt wieder her, was vor dem letzten Einlesen dastand. Was danach noch einmal geändert wurde, bleibt, wie es jetzt ist. */
  void undo() {
    var changes = new LinkedHashMap<String, String>();
    for (String key : backups()) {
      changes.put(key, null);
      String[] values = settings.get(key, "").split("\t", 2);
      String target = key.substring(("vorher." + name() + ".").length()).replaceFirst("\\.\\*", Matcher.quoteReplacement("." + name()));
      if (values.length == 2 && values[1].equals(mark(settings.get(target, null)))) changes.put(target, values[0].equals("-") ? null : values[0].substring(1));
    }
    settings.change(changes);
  }

  // ---------- Von Path of Building gerechnet ----------

  /** Unter diesem Namen steht bei den Werten, auf welchem Level sie gerechnet wurden. */
  static final String LEVEL = "Level";

  /** Der berechnete Schaden passt nur zu dem Stand, den PoB kannte. */
  boolean changedGear() {
    return numbers(settings.get("seit." + name(), "")).containsKey("Ausrüstung");
  }

  /** Was Path of Building beim letzten Einlesen ausgerechnet hatte, leer wenn es nichts gibt. */
  Map<String, Integer> values() {
    return numbers(settings.get("werte." + name(), ""));
  }

  /** Diese Zahlen ändern sich mit jedem Teil, das der Spieler danach anlegt. */
  private static final List<String> MOVING = List.of("Str", "Dex", "Int", "Spirit", "SpiritUnreserved");
  /** Steht dabei, wenn seitdem ein Teil dazukam, dessen Vorgänger Vadem nicht kannte. */
  private static final String UNSURE = "Unsicher";

  /** Eine dieser Zahlen mit allem, was seit dem Einlesen angelegt wurde. Null, wenn Vadem sie nicht kennt. */
  Integer now(String key) {
    var value = values().get(key);
    return value == null ? null : value + numbers(settings.get("seit." + name(), "")).getOrDefault(key, 0);
  }

  /** Geben die gemerkten Teile zusammen schon mehr davon, als der Charakter haben soll? Dann stimmt eins von beidem nicht mehr, und Vadem rechnet damit nicht. */
  boolean isContradictory(String attribute) {
    var now = now(attribute);
    return now != null && now < Math.max(0, java.util.Arrays.stream(GearCheck.Place.values()).filter(this::applies).map(this::worn).filter(i -> i != null && !i.isIgnored()).mapToInt(i -> i.attribute(attribute)).sum());
  }

  /** Ist seit dem Einlesen nichts passiert, was diese Zahlen auf anderem Weg ändert? */
  boolean isExact() {
    return level() <= values().getOrDefault(LEVEL, 0) && !numbers(settings.get("seit." + name(), "")).containsKey(UNSURE);
  }

  /** Dasselbe vom Einlesen auf einem Level davor, zum Vergleichen. */
  Map<String, Integer> valuesBefore() {
    return numbers(settings.get("davor." + name(), ""));
  }

  boolean applies(GearCheck.Place place) {
    if (place.mainHand() == null) return true;
    Integer set = rest("Satz");
    if (set == null) set = values().getOrDefault("Waffensatz", 1);
    return place.mainHand() == WeaponChoice.main(set);
  }

  /**
   * So viel Prozent Resistenz hat der Charakter mehr, als seine Teile, der Passivbaum und die Boni erklären, zum Beispiel aus der Aufstiegsklasse.
   * Das ergab sich beim Einlesen. Null, wenn es dazu keine Zahlen gibt.
   */
  Integer rest(String element) {
    return numbers(settings.get("rest." + name(), "")).get(element);
  }

  private static Map<String, Integer> numbers(String line) {
    var out = new LinkedHashMap<String, Integer>();
    for (String part : line.split(";")) {
      int equals = part.indexOf('=');
      if (equals > 0 && part.substring(equals + 1).matches("-?\\d{1,9}")) out.put(part.substring(0, equals), Integer.parseInt(part.substring(equals + 1)));
    }
    return out;
  }

  private static String numbers(Map<String, Integer> values) {
    return values.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue()).collect(Collectors.joining(";"));
  }

  /** Kennt Vadem irgendein Teil, das der Charakter trägt? */
  boolean knowsAnyPiece() {
    return Stream.of(GearCheck.Place.values()).anyMatch(p -> worn(p) != null);
  }

  /** Ist das genau der Code vom letzten Einlesen? Gemerkt ist nur eine Prüfzahl, nicht der Code. */
  boolean isLastCode(String code) {
    return !code.isEmpty() && settings.get("code." + name(), "").equals(digest(code));
  }

  private static String digest(String code) {
    return Integer.toHexString(code.strip().hashCode()) + "-" + code.strip().length();
  }

  /** Auf welchem Level der Charakter zuletzt eingelesen wurde, 0 wenn noch nie. */
  int takenAt() {
    return settings.get("eingelesen." + name(), 0);
  }

  private String shownKey(GearCheck.Place place) {
    return "gezeigt." + name() + "." + place.name().toLowerCase();
  }

  /** Auf welchem Level dieses Teil dazukam, gezeigt oder eingelesen. Bis Version 1.10 gab es dafür nur eine Zahl für alle. 0 wenn Vadem es nicht weiß. */
  private int shownAt(GearCheck.Place place) {
    int own = settings.get(shownKey(place), 0);
    return own > 0 ? own : settings.get("gezeigt." + name(), 0);
  }

  /** Von welchem Level das älteste bekannte Teil ist, 0 wenn Vadem es nicht weiß. Ein neuer Ring macht die Stiefel nicht neuer. */
  int shownAt() {
    return Stream.of(GearCheck.Place.values()).filter(p -> worn(p) != null).mapToInt(this::shownAt).filter(l -> l > 0).min().orElse(0);
  }

  /** So viele Teile sind schon seit so vielen Leveln dieselben. */
  long shownBefore(int level) {
    return Stream.of(GearCheck.Place.values()).filter(p -> worn(p) != null && shownAt(p) > 0 && shownAt(p) <= level).count();
  }

  /** Das Level aus dem Log. Hat das Spiel noch keins gemeldet, gilt das vom letzten Einlesen, sonst 0. */
  int level() {
    return hero.get().level() > 0 ? hero.get().level() : takenAt();
  }
}
