package vadem;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Was Vadem über den gespielten Charakter weiß und nicht im Log steht: Ausrüstung, Skills, sein Ziel im Passivbaum. Es
 * kommt vom Spieler oder aus Path of Building und steht unter dem Namen des Charakters in den Einstellungen.
 */
final class Belongings {
  /** Womit alle Einträge beginnen, die zu einem Charakter gehören. Bis zum ersten Levelaufstieg nennt das Spiel keinen Namen, dann ziehen sie um. */
  static final List<String> KINDS = List.of("teil.", "waffe.", "ziel.", "skills.", "gems.", "eingelesen.", "gezeigt.", "build.");
  /** Steht in den Einstellungen für einen Zeilenumbruch, weil dort jede Zeile ein eigener Eintrag ist. */
  private static final String LINE_END = " ¶ ";
  /** Steht in den Einstellungen für einen Platz, an dem sicher nichts getragen wird. */
  private static final String NOTHING = "nichts";
  private static final int SKILLS_BACK = 3;

  private final Settings settings;
  private final Supplier<Hero> hero;
  private final Builds builds;
  private final Tree tree;
  private final Tiers tiers;
  private final GearCheck gearCheck;
  private final Runnable changed;

  Belongings(Settings settings, Supplier<Hero> hero, Builds builds, Tree tree, Tiers tiers, GearCheck gearCheck, Runnable changed) {
    this.settings = settings;
    this.hero = hero;
    this.builds = builds;
    this.tree = tree;
    this.tiers = tiers;
    this.gearCheck = gearCheck;
    this.changed = changed;
  }

  private String name() {
    return hero.get().name();
  }

  // ---------- Ausrüstung ----------

  private String key(GearCheck.Place place) {
    return "teil." + name() + "." + place.name().toLowerCase();
  }

  /** Was der Charakter dort trägt, soweit es bekannt ist, sonst null. Neben einer Waffe für zwei Hände zählt in der zweiten nichts. */
  Item worn(GearCheck.Place place) {
    var item = saved(place);
    return place == GearCheck.Place.OFFHAND && item != null && !gearCheck.fits(saved(GearCheck.Place.WEAPON), item, hasGiantsBlood()) ? null : item;
  }

  private Item saved(GearCheck.Place place) {
    String text = settings.get(key(place), "");
    return text.isEmpty() || text.equals(NOTHING) ? null : new Item(text.replace(LINE_END, "\n"));
  }

  private void save(GearCheck.Place place, Item item, String without) {
    settings.set(key(place), item == null ? without : item.text().replace("\n", LINE_END));
  }

  /** Mit diesem Punkt im Passivbaum passt neben große Äxte, Keulen und Schwerter noch etwas in die zweite Hand. */
  private boolean hasGiantsBlood() {
    return hero.get().progress().passives().stream().map(tree::node).anyMatch(n -> n != null && n.name().equals("Giant's Blood"));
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
    if (place == GearCheck.Place.WEAPON) settings.forget("waffe." + name());
    save(place, item, "");
    if (item != null) settings.set("gezeigt." + name(), level());
    if (saved(GearCheck.Place.OFFHAND) != null && worn(GearCheck.Place.OFFHAND) == null)
      settings.forget(key(place == GearCheck.Place.OFFHAND ? GearCheck.Place.WEAPON : GearCheck.Place.OFFHAND));
    changed.run();
  }

  /** Was der Charakter ablegen muss, wenn er dieses Teil anlegt, weil es nicht mehr in die andere Hand passt. Sonst null. */
  Item displaced(GearCheck.Place place, Item item) {
    if (place != GearCheck.Place.WEAPON && place != GearCheck.Place.OFFHAND) return null;
    boolean weapon = place == GearCheck.Place.WEAPON;
    var other = worn(weapon ? GearCheck.Place.OFFHAND : GearCheck.Place.WEAPON);
    return other == null || gearCheck.fits(weapon ? item : other, weapon ? other : item, hasGiantsBlood()) ? null : other;
  }

  /** Kann neben dieser Waffe etwas in der zweiten Hand stecken? Neben einem Bow nur ein Quiver. */
  boolean leavesHandFree(Item weapon) {
    var base = gearCheck.bases().of(weapon);
    return base != null && (!GearCheck.isTwoHanded(base) || hasGiantsBlood() && base.group().startsWith("Two Hand"));
  }

  /** Die Waffe, für die es Kauftipps gibt: selbst gewählt, sonst die getragene, sonst aus dem Build, sonst die übliche der Klasse. */
  String weapon() {
    var worn = worn(GearCheck.Place.WEAPON);
    var base = worn == null ? null : gearCheck.bases().of(worn);
    var build = builds.current();
    String carried = base == null ? "" : base.kind();
    String planned = build == null ? "" : build.gear().stream().filter(g -> g.id().startsWith("Weapon"))
        .flatMap(g -> tiers.weapons().stream().filter(w -> Pattern.compile("\\b" + w + "\\b").matcher(g.text()).find())).findFirst().orElse("");
    return settings.get("waffe." + name(), !carried.isEmpty() ? carried : planned.isEmpty() ? tiers.usual(hero.get().type()) : planned);
  }

  void changeWeapon(int step) {
    var names = tiers.weapons();
    settings.set("waffe." + name(), names.get(Math.floorMod(names.indexOf(weapon()) + step, names.size())));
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

  /** Welche Support Gems in welchem Skill stecken, leer wenn es nicht bekannt ist. */
  Map<String, List<String>> skills() {
    var out = new LinkedHashMap<String, List<String>>();
    for (String part : settings.get("gems." + name(), "").split("\\|")) {
      String[] sides = part.split(">", 2);
      if (sides.length == 2 && !sides[0].isEmpty()) out.put(sides[0], sides[1].isEmpty() ? List.of() : List.of(sides[1].split(";")));
    }
    return out;
  }

  private void saveSkills(Map<String, List<String>> skills) {
    settings.set("gems." + name(), skills.entrySet().stream().map(e -> e.getKey() + ">" + String.join(";", e.getValue())).collect(Collectors.joining("|")));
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
      saveSkills(own);
    }
    changed.run();
  }

  private String seenKey() {
    var build = builds.current();
    return "skills." + name() + "." + (build == null ? "" : build.file().getFileName().toString().replace('=', '-'));
  }

  // ---------- Aus Path of Building ----------

  /** Fehlt im Code die ganze Ausrüstung oder fehlen alle Skills, wurden sie dort nicht mit geladen. Dann bleibt, was Vadem schon weiß. */
  void take(Snapshot snapshot) {
    if (!snapshot.gear().isEmpty()) {
      for (var place : GearCheck.Place.values()) save(place, snapshot.gear().get(place), NOTHING);
      settings.forget("waffe." + name());
      settings.set("gezeigt." + name(), snapshot.level());
    }
    if (!snapshot.skills().isEmpty()) saveSkills(snapshot.skills());
    settings.set("eingelesen." + name(), snapshot.level());
  }

  /** Auf welchem Level der Charakter zuletzt eingelesen wurde, 0 wenn noch nie. */
  int takenAt() {
    return settings.get("eingelesen." + name(), 0);
  }

  /** Auf welchem Level zuletzt Ausrüstung dazukam, gezeigt oder eingelesen. 0 wenn Vadem es nicht weiß. */
  int shownAt() {
    return settings.get("gezeigt." + name(), 0);
  }

  /** Das Level aus dem Log. Hat das Spiel noch keins gemeldet, gilt das vom letzten Einlesen, sonst 0. */
  int level() {
    return hero.get().level() > 0 ? hero.get().level() : takenAt();
  }
}
