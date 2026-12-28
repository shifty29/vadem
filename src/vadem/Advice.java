package vadem;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Was den Charakter gerade stärker macht und woher man es bekommt. Alle Stellen im Programm zeigen Ausschnitte
 * derselben Liste. Grundlage ist nur, was das Log meldet und welche Teile der Spieler selbst gezeigt hat. Die
 * Grenzen sind Faustregeln.
 */
final class Advice {
  /** BOSS hilft nur gegen den nächsten Endboss, SHOW macht den Rat genauer und nicht den Charakter stärker. */
  enum Topic { TREE, SKILLS, GEAR, BONUS, LEVEL, BOSS, SHOW }

  /**
   * Ein Tipp. where sagt kurz, wohin man dafür geht, ways zählt alle Möglichkeiten auf. Beim Händler zu haben ist
   * er, wenn buy gesetzt ist. step ist der Schritt der Anleitung dazu oder null.
   */
  record Tip(Topic topic, String icon, String title, String where, String why, List<String> ways, int weight, boolean buy, Guide.Step step) {
    /** Die Seite im Handbuch mit dem Hintergrund, oder leer. */
    String page() {
      return switch (topic) {
        case LEVEL -> "Gebietslevel und dein Level";
        case SKILLS -> "Vom Build abweichen";
        case BOSS -> "Resistenzen";
        case GEAR -> pageFor(icon);
        default -> "";
      };
    }
  }

  /** Die Seite im Handbuch zu einem Platz der Ausrüstung oder einer Resistenz. Bei Stiefeln geht es ums Lauftempo, dazu gibt es keine. */
  static String pageFor(String icon) {
    return switch (icon) {
      case "waffe" -> "Wann Waffenschaden zählt";
      case "life-flask", "mana-flask", "charm" -> "Flaschen, Charms und Sterben";
      case "helm", "brust", "handschuhe", "zweithand" -> "Rüstung, Ausweichen und Energieschild";
      case "stiefel" -> "";
      default -> "Resistenzen";
    };
  }

  /** Bis dahin sind leere Plätze normal. */
  private static final int FIRST_GEAR = 6;
  static final int LEVELS_FINE = 3;
  private static final int LEVELS_RISKY = 5;
  /** So viele Level vor dem Endboss wird seine Resistenz zum Thema. */
  private static final int BOSS_NEAR = 5;
  /** Ab so vielen gezeigten Teilen gilt die Summe der Resistenzen als vollständig genug. */
  private static final int MOST_PIECES = 6;
  /** In den Karten zählen alle drei gleich, egal wer der Boss ist. */
  private static final List<String> IN_MAPS = List.of("Feuer", "Kälte", "Blitz");
  /** Mehr zählt das Spiel ohne besondere Zusätze nicht. */
  static final int MOST_RESISTANCE = 75;
  /** Nach jedem Akt zieht das Spiel so viel Prozent von allen drei Resistenzen ab. */
  private static final int LOSS_PER_ACT = 10;
  private static final List<GearCheck.Place> OTHERS = List.of(GearCheck.Place.BODY, GearCheck.Place.HELMET, GearCheck.Place.GLOVES, GearCheck.Place.BOOTS,
      GearCheck.Place.BELT, GearCheck.Place.AMULET, GearCheck.Place.RING, GearCheck.Place.RING2, GearCheck.Place.RING3, GearCheck.Place.OFFHAND);
  private static final List<GearCheck.Place> RINGS = List.of(GearCheck.Place.RING, GearCheck.Place.RING2);

  private final App app;
  private final Belongings own;
  private final Tiers.Act act;
  private final String town;

  Advice(App app) {
    this.app = app;
    own = app.own();
    act = app.tiers().act(app.route().act());
    town = app.route().townName();
  }

  // ---------- Listen ----------

  /** Alles, was gerade hilft, das Wichtigste zuerst. */
  List<Tip> tips() {
    var out = new ArrayList<Tip>();
    points(out);
    skills(out);
    weapon(out);
    flasks(out);
    armour(out);
    bare(out);
    var element = resistances(out);
    bonuses(out, element);
    level(out);
    unknown(out);
    return out.stream().sorted(Comparator.comparingInt(Tip::weight).reversed()).toList();
  }

  /** Was es beim Händler dieses Akts gibt. */
  List<Tip> shopping() {
    return tips().stream().filter(Tip::buy).toList();
  }

  /** Was vor einem schweren Kampf noch hilft. Dass Teile unbekannt sind, zählt nicht dazu. */
  List<Tip> beforeBoss() {
    return tips().stream().filter(t -> t.topic() != Topic.SHOW).toList();
  }

  /** Was nach mehreren Toden an dieser Stelle hilft. */
  List<Tip> help(Guide.Section place) {
    var out = new ArrayList<>(beforeBoss());
    if (app.route().isEndgame()) {
      // Im Endgame wählt man selbst, wie schwer es wird. Das hilft immer, nur ein grober Mangel ist wichtiger.
      out.removeIf(t -> t.topic() == Topic.LEVEL);
      out.add(Math.min(1, out.size()), easierMap("Leichtere Karten bringen Level und Ausrüstung."));
      return out;
    }
    if (app.guide().isTrial(place.id())) {
      out.addFirst(new Tip(Topic.LEVEL, "unique", "Mit ein paar Leveln mehr wiederkommen", "Erst mit der Hauptquest weitermachen", "Die Prüfung bleibt offen, und nichts anderes hängt von ihr ab. Mit jedem Level wird sie leichter.", List.of(), 0, false, null));
      return out;
    }
    if (!out.isEmpty()) return out;
    out.addAll(tips());
    out.addFirst(place.hasStory() ? levelUp(place, "An deinen Werten fällt nichts auf. Jedes Level bringt mehr Leben und einen Punkt im Passivbaum.")
        : new Tip(Topic.LEVEL, "unique", "Später wiederkommen", "Erst mit der Hauptquest weitermachen", "Dieses Gebiet ist freiwillig und wird mit jedem Level leichter.", List.of(), 0, false, null));
    return out;
  }

  // ---------- Punkte, Skills, Level ----------

  private void points(List<Tip> out) {
    int free = app.progress().pointsToSpend();
    if (free == 0) return;
    out.add(new Tip(Topic.TREE, "attribute", (free == 1 ? "1 Punkt" : free + " Punkte") + " im Passivbaum verteilen", "Im Spiel Taste P", "", List.of(), 95, false, null));
  }

  /** Was an einem Skill noch fehlt. planned sind alle Support Gems, die er jetzt haben soll. */
  record Gap(String skill, boolean isNew, List<String> planned, List<String> more, List<String> less) {}

  /** Der Unterschied zwischen den eingelesenen Skills und dem Build, leer wenn die eigenen nicht bekannt sind. */
  List<Gap> gaps() {
    var built = own.skills();
    var out = new ArrayList<Gap>();
    if (built.isEmpty() || app.build() == null) return out;
    int zone = Math.max(app.progress().zoneLevel, level());
    for (var skill : app.build().skills()) {
      String name = app.gems().name(skill.id());
      if (!skill.isFor(level()) || out.stream().anyMatch(g -> g.skill().equals(name))) continue;
      var planned = skill.supports().stream().filter(s -> s.isFor(level()) && app.tiers().supportLevel(app.gems().tier(s.id())) <= zone).map(s -> app.gems().name(s.id())).distinct().toList();
      var mine = built.getOrDefault(name, List.of());
      var more = planned.stream().filter(s -> !mine.contains(s)).toList();
      if (built.containsKey(name) && more.isEmpty()) continue;
      out.add(new Gap(name, !built.containsKey(name), planned, more, mine.stream().filter(s -> !planned.contains(s)).toList()));
    }
    return out;
  }

  /** Der Schritt, der sicher ein Gem für diesen Skill mitbringt, in diesem Akt, ob geschafft oder nicht. Null, wenn Vadem keinen kennt. Andere Wege gibt es immer. */
  Guide.Step source(String id) {
    int tier = app.gems().tier(id);
    return tier == 0 ? null : app.guide().sections().stream().filter(s -> s.act() == app.route().act()).flatMap(s -> s.steps().stream()).filter(s -> !s.get("quelle").isEmpty() && s.givesGem(app.gems().type(id), tier)).findFirst().orElse(null);
  }

  /** Wo es dieses Gem sicher gibt, je nachdem, wie weit man dort schon ist. Was im Inventar liegt, weiß Vadem nicht. */
  String whereFrom(String id) {
    var source = source(id);
    if (source == null || !isNextFrom(source, id)) return "";
    if (app.progress().isDone(source)) return "Einen Uncut " + app.gems().type(id) + " Gem gab es schon bei „" + source.title() + "“. Sieh im Inventar und in der Truhe nach.";
    return app.gems().type(id) + " Gem: " + (app.route().towards(source).equals(source) ? source.get("tun") : source.get("quelle"));
  }

  /** Ein Fundort gibt nur ein Gem. Braucht der Build mehrere, ist es für den ersten, der noch fehlt. Läuft nach dem Fund schon einer, steckt es in dem. */
  private boolean isNextFrom(Guide.Step source, String id) {
    var all = permanent();
    if (!all.contains(id)) return true;
    var missing = missing(all);
    return !missing.isEmpty() && missing.getFirst().equals(id) && !(app.progress().isDone(source) && missing.size() < all.size());
  }

  /** Alle Skills aus dem Build für dieses Level, die dauerhaft laufen und dafür Spirit belegen. */
  List<String> permanent() {
    return app.build() == null ? List.of() : app.build().skills().stream().filter(s -> s.isFor(level())).map(Build.Entry::id).filter(id -> app.gems().type(id).equals("Spirit")).distinct().toList();
  }

  /** Welche davon der Spieler noch nicht hat, soweit Vadem das weiß. */
  private List<String> missing(List<String> ids) {
    if (!own.skills().isEmpty()) return ids.stream().filter(id -> !own.skills().containsKey(app.gems().name(id))).toList();
    var fresh = app.build().changes(own.skillsSeen(), level()).stream().filter(Build.Change::isNew).map(Build.Change::id).toList();
    return ids.stream().filter(fresh::contains).toList();
  }

  /** Was alle dauerhaften Skills zusammen mindestens belegen, neben dem, was der Spieler dafür hat. Leer, wenn es nur um einen geht. */
  String spiritTogether() {
    var all = permanent().stream().map(app.gems()::needs).filter(java.util.Objects::nonNull).toList();
    if (all.size() < 2) return "";
    int needed = all.stream().mapToInt(Gems.Needs::spirit).sum();
    var has = own.now("Spirit");
    int earned = app.route().bonuses().stream().filter(s -> app.progress().isDone(s)).map(s -> s.get("lohn")).filter(l -> l.matches("\\+\\d+ Spirit")).mapToInt(l -> Integer.parseInt(l.substring(1, l.indexOf(' ')))).sum();
    return (all.size() == 2 ? "Beide" : "Alle " + all.size()) + " dauerhaften Skills aus deinem Build belegen zusammen mindestens " + needed + " Spirit, manche Support Gems machen es mehr. "
        + (has != null ? "Du hast " + has + "." : "Aus der Quest hast du bisher " + earned + ", dazu kommt, was deine Ausrüstung gibt.") + (needed > (has != null ? has : earned) ? " Reicht es nicht, schalte erst den wichtigsten ein." : "");
  }

  private List<String> waysTo(String skill) {
    var entry = app.build().skills().stream().filter(s -> s.isFor(level()) && app.gems().name(s.id()).equals(skill)).findFirst().orElse(null);
    String from = entry == null ? "" : whereFrom(entry.id());
    return from.isEmpty() ? List.of() : List.of(from);
  }

  private void skills(List<Tip> out) {
    var build = app.build();
    int level = own.level();
    if (build == null || level == 0) return;
    if (!own.skills().isEmpty()) {
      var gaps = gaps();
      if (gaps.isEmpty()) return;
      var first = gaps.stream().filter(Gap::isNew).findFirst().orElse(gaps.getFirst());
      out.add(new Tip(Topic.SKILLS, "skill-gem", first.isNew() ? first.skill() + " einbauen" : "Support Gems ergänzen",
          first.isNew() ? "Aus einem Uncut Gem" : first.skill() + ": " + String.join(", ", first.more()), "Aus deinem Build für Level " + level + ".", first.isNew() ? waysTo(first.skill()) : List.of(), 68, false, null));
      return;
    }
    var changes = build.changes(own.skillsSeen(), level);
    if (changes.isEmpty()) return;
    var fresh = changes.stream().filter(Build.Change::isNew).findFirst().orElse(null);
    String where = fresh == null ? String.join(", ", changes.stream().map(c -> app.gems().name(c.id())).toList())
        : app.gems().name(fresh.id()) + ", aus einem Uncut " + app.gems().type(fresh.id()) + " Gem";
    out.add(new Tip(Topic.SKILLS, "skill-gem", fresh == null ? "Support Gems tauschen" : "Neuen Skill einbauen", where, "Aus deinem Build ab deinem Level.", fresh == null ? List.of() : waysTo(app.gems().name(fresh.id())), 68, false, null));
  }

  private void level(List<Tip> out) {
    int level = app.hero().level();
    int zone = app.progress().zoneLevel;
    int behind = zone - level;
    var place = app.guide().sections().stream().filter(s -> s.id().equals(app.progress().zone)).findFirst().orElse(null);
    boolean isMap = app.route().isEndgame() && Atlas.isMap(app.progress().zone);
    if (level == 0 || place == null && !isMap || app.route().isInTown()) return;
    // So weit darüber gibt es noch volle Erfahrung: drei Level und eins mehr für je 16 eigene.
    int over = -behind - LEVELS_FINE - level / 16;
    if (over > LEVELS_FINE && place != null && place.hasStory() && app.progress().aim() == null)
      out.add(new Tip(Topic.LEVEL, "unique", "Hier nur durchlaufen", "Deutlich weniger Erfahrung", "Du bist Level " + level + ", das Gebiet hat Level " + zone + ". Weiter vorn steigst du schneller auf.", List.of(), 30, false, null));
    if (behind <= LEVELS_FINE) return;
    var tip = isMap ? easierMap("Du bist Level " + level + ", die Karte hat Level " + zone + ". Bis zu drei Level Abstand sind gut machbar.") : levelUp(place, "Du bist Level " + level + ", das Gebiet hat Level " + zone + ". Bis zu drei Level Abstand sind gut machbar.");
    out.add(new Tip(tip.topic(), tip.icon(), tip.title(), tip.where(), tip.why(), tip.ways(), behind > LEVELS_RISKY ? 88 : 45, false, null));
  }

  /** Im Endgame wählt man die Schwierigkeit selbst: mit der Stufe des Waystones und den Zeilen darauf. */
  private Tip easierMap(String why) {
    int tier = app.guide().atlas().tier(app.progress().zone, app.progress().zoneLevel);
    return new Tip(Topic.LEVEL, "unique", "Leichtere Karten spielen", tier > 1 ? "Waystone Stufe " + (tier - 1) + " oder niedriger" : "Waystone mit wenigen Zeilen", why,
        List.of("Waystones mit wenigen Zeilen: Jede Zeile macht die Karte schwerer und kostet Versuche."), 0, false, null);
  }

  private Tip levelUp(Guide.Section place, String why) {
    String before = place.get("von").isEmpty() ? "Das Gebiet davor" : app.guide().nameOf(place.get("von"));
    return new Tip(Topic.LEVEL, "unique", "Ein oder zwei Level aufsteigen", before + " noch einmal durchlaufen", why, List.of(), 0, false, null);
  }

  // ---------- Ausrüstung ----------

  private void weapon(List<Tip> out) {
    var item = own.worn(GearCheck.Place.WEAPON);
    var base = base(item);
    if (base == null) {
      if (isNew(own.weapon())) out.add(buy("waffe", own.weapon() + " ansehen", act.smith(), sinceShopping("gibt es eine bessere Stufe.", "Auf deinem Level gibt es bessere Stufen. Ob sich der Tausch lohnt, zeigt sich, sobald Vadem deine Waffe kennt."), List.of(), 55));
      return;
    }
    var verdict = check(item, base).verdict();
    if (verdict == GearCheck.Verdict.GOOD) return;
    if (base.kind().equals("Sceptre")) {
      out.add(buy("waffe", "Sceptre für Begleiter suchen", act.smith(), "Deins bringt Spirit, macht deine Begleiter aber nicht stärker. Achte auf Zeilen mit „Minions“.", List.of(act.smith() + at() + ": Nach jedem Levelaufstieg gibt es neue Ware.", "Selbst machen: ein weißes Sceptre aufheben, dann Orb of Transmutation und Orb of Augmentation darauf benutzen."), 40));
      return;
    }
    var best = app.gearCheck().bases().best(base, level());
    boolean caster = best == null || item.damage() == 0;
    String why = caster ? "Deiner Waffe fehlen Werte, die Zauber stärken: „+ Level aller Skills“ oder mehr Zauberschaden."
        : "Deine macht " + Math.round(item.damage()) + " Schaden pro Sekunde. Eine einfache " + best.name() + " ohne Zusätze schafft schon " + Math.round(best.value()) + ".";
    var ways = new ArrayList<String>();
    ways.add((caster ? act.smith() + " oder " + act.mage() : act.smith()) + at() + ": Nach jedem Levelaufstieg gibt es neue Ware.");
    if (!caster) ways.add("Selbst machen: eine weiße " + best.name() + " aufheben, dann Orb of Transmutation und Orb of Augmentation darauf benutzen.");
    out.add(buy("waffe", base.kind() + " ersetzen", caster ? act.smith() + " oder " + act.mage() : act.smith(), why, ways, verdict == GearCheck.Verdict.BAD ? 100 : 40));
  }

  private void flasks(List<Tip> out) {
    String best = app.tiers().flaskName(level());
    boolean known = false;
    for (var place : List.of(GearCheck.Place.LIFE_FLASK, GearCheck.Place.MANA_FLASK)) {
      var item = own.worn(place);
      var base = base(item);
      if (base == null) continue;
      known = true;
      var verdict = check(item, base).verdict();
      if (verdict == GearCheck.Verdict.GOOD) continue;
      out.add(buy(place.icon, best + " " + place.title + " holen", act.mage(), "Füllt pro Schluck mehr auf als deine " + base.name() + ".", List.of(), verdict == GearCheck.Verdict.BAD ? 80 : 60));
    }
    if (!known && isNew("Flaschen")) out.add(buy("life-flask", best + " Life und Mana Flask holen", act.mage(), sinceShopping("gibt es größere. Sie füllen pro Schluck mehr auf.", "Die beste Stufe für dein Level."), List.of(), 58));
  }

  private void armour(List<Tip> out) {
    int possible = app.tiers().bootSpeed(level());
    for (var place : OTHERS) {
      var item = own.worn(place);
      var base = base(item);
      if (base == null) continue;
      boolean bad = check(item, base).verdict() == GearCheck.Verdict.BAD;
      if (place == GearCheck.Place.BOOTS) {
        if (bad || item.speed() < possible - 5) out.add(buy("stiefel", "Stiefel mit Lauftempo holen", act.smith(), "Deine haben " + (item.speed() == 0 ? "keins" : item.speed() + " %") + ". Auf deinem Level gibt es bis " + possible + " %.", List.of(), bad ? 85 : 35));
        continue;
      }
      if (!bad) continue;
      String who = isJewellery(place) ? act.mage() : place == GearCheck.Place.BELT ? act.smith() + " oder " + act.mage() : act.smith();
      out.add(buy(place.icon, place.title + " ersetzen", who, "Dein jetziges Teil ist zu schwach für dein Level. Es zählen Leben und Resistenzen.", List.of(who + at(), "Beute: gelbe und blaue Teile"), 50));
    }
    if (own.worn(GearCheck.Place.BOOTS) == null && isNew("Stiefel")) out.add(buy("stiefel", "Nach Stiefeln mit Lauftempo sehen", act.smith(), sinceShopping("sind bis " + possible + " % möglich.", "Auf deinem Level sind bis " + possible + " % möglich."), List.of(), 34));
  }

  /** Plätze, an denen sicher nichts getragen wird. Neben einer Waffe für zwei Hände bleibt die zweite Hand leer. */
  List<GearCheck.Place> barePlaces() {
    var weapon = base(own.worn(GearCheck.Place.WEAPON));
    return GearCheck.Place.USUAL.stream().filter(own::isBare).filter(p -> p != GearCheck.Place.OFFHAND || weapon != null && !GearCheck.isTwoHanded(weapon)).toList();
  }

  /** An einem leeren Platz hilft jedes Teil. */
  private void bare(List<Tip> out) {
    var places = barePlaces().stream().filter(OTHERS::contains).toList();
    if (places.isEmpty() || level() < FIRST_GEAR) return;
    String names = String.join(", ", places.stream().map(p -> p.title).toList());
    boolean trinket = places.stream().anyMatch(Advice::isJewellery);
    boolean armour = places.stream().anyMatch(p -> !isJewellery(p));
    String who = armour && trinket ? act.smith() + " oder " + act.mage() : armour ? act.smith() : act.mage();
    out.add(buy(places.getFirst().icon, places.size() == 1 ? names + " anlegen" : "Leere Plätze füllen", who, "Leer: " + names + ". Jedes Teil ist besser als keins.",
        List.of(who + at(), "Beute: Heb jedes blaue und gelbe Teil für diese Plätze auf."), 78));
  }

  /** Teile, die Vadem nicht kennt. Ohne sie bleibt der Rat ungenau. */
  private void unknown(List<Tip> out) {
    var missing = missing();
    if (missing.isEmpty()) return;
    boolean all = OTHERS.stream().noneMatch(p -> own.worn(p) != null) && own.worn(GearCheck.Place.WEAPON) == null;
    String names = String.join(", ", missing.stream().map(p -> p.title).toList());
    out.add(new Tip(Topic.SHOW, "zweithand", all ? "Deine Ausrüstung zeigen" : "Die restlichen Teile zeigen", all ? "Geht mit Strg+C im Spiel" : names, all ? "Danach steht hier, was fehlt und woher du es bekommst." : "Diese kennt Vadem noch nicht: " + names + ". Vielleicht steckt dort noch eine leichte Verbesserung.", List.of(), 10, false, null));
  }

  /** Plätze, zu denen noch nichts gezeigt wurde. Bei einer Waffe für zwei Hände bleibt die zweite Hand leer. */
  List<GearCheck.Place> missing() {
    var weapon = base(own.worn(GearCheck.Place.WEAPON));
    return GearCheck.Place.USUAL.stream().filter(p -> base(own.worn(p)) == null && !own.isBare(p))
        .filter(p -> p != GearCheck.Place.OFFHAND || weapon == null || !GearCheck.isTwoHanded(weapon)).toList();
  }

  // ---------- Suche beim Händler ----------

  /** Etwas, das ein Teil beim Händler haben soll: so steht es in Vadem, und daran erkennt es die Suche im Spiel. */
  record Wish(String name, String find) {}

  /** Mehr Zeichen nimmt das Suchfeld im Spiel nicht an. */
  private static final int LONGEST_SEARCH = 250;

  /** Was dem Charakter fehlt und am Text eines Teils zu erkennen ist, das Wichtigste zuerst. */
  List<Wish> wishes() {
    var out = new ArrayList<Wish>();
    var item = own.worn(GearCheck.Place.WEAPON);
    var base = base(item);
    if (base != null && check(item, base).verdict() != GearCheck.Verdict.GOOD) {
      var best = app.gearCheck().bases().best(base, level());
      if (base.kind().equals("Sceptre")) out.add(new Wish("Sceptre, das Begleiter stärkt", "minions"));
      else if (best == null || item.damage() == 0) out.add(new Wish("+ Level für Skills", "to level of all"));
      else out.add(new Wish(best.name(), best.name().toLowerCase()));
    }
    for (var place : List.of(GearCheck.Place.LIFE_FLASK, GearCheck.Place.MANA_FLASK)) {
      var flask = own.worn(place);
      if (base(flask) == null || check(flask, base(flask)).verdict() == GearCheck.Verdict.GOOD) continue;
      String name = app.tiers().flaskName(level()) + " " + place.title;
      out.add(new Wish(name, name.toLowerCase()));
    }
    int possible = app.tiers().bootSpeed(level());
    var boots = own.worn(GearCheck.Place.BOOTS);
    var speeds = IntStream.iterate(10, s -> s <= possible, s -> s + 5).filter(s -> boots == null || s > boots.speed()).mapToObj(Integer::toString).toList();
    if (!speeds.isEmpty()) out.add(new Wish("Stiefel mit Lauftempo" + (boots == null || boots.speed() == 0 ? "" : ", ab " + speeds.getFirst() + " %"), (speeds.size() == 1 ? speeds.getFirst() : "(" + String.join("|", speeds) + ")") + "% increased movement"));
    if (hasAnyPiece()) {
      for (String[] element : GearCheck.ELEMENTS) if (IN_MAPS.contains(element[1]) && resistance(element) < act.wanted()) out.add(new Wish(element[1] + "-Resistenz", element[0].toLowerCase() + "( and \\w+)? resistance"));
      if (out.stream().anyMatch(w -> w.name().endsWith("-Resistenz"))) out.add(new Wish("Alle Resistenzen", "elemental resistances"));
    }
    out.add(new Wish("Leben", "to maximum life"));
    return out;
  }

  /** Ein Text für das Suchfeld im Spiel. Es umrandet jedes Teil, auf das eins davon passt. Passt nicht alles hinein, fällt das Unwichtigste weg. */
  static String search(List<Wish> wishes) {
    var text = new StringBuilder();
    for (var wish : wishes) if (text.length() + wish.find().length() + 3 <= LONGEST_SEARCH) text.append(text.isEmpty() ? "" : "|").append(wish.find());
    return text.isEmpty() ? "" : "\"" + text + "\"";
  }

  // ---------- Resistenzen ----------

  /** Die Resistenz, die für den Endboss fehlt. Gibt zurück, um welche es geht, damit kein Bonus doppelt auftaucht. */
  private List<String> resistances(List<Tip> out) {
    var boss = app.route().boss();
    boolean maps = app.route().isEndgame();
    if (knownPieces() == 0 || !maps && (boss == null || own.level() < boss.section().level() - BOSS_NEAR)) return List.of();
    var wanted = maps ? IN_MAPS : List.of(boss.get("check").split(", "));
    var found = new ArrayList<String>();
    for (String[] element : GearCheck.ELEMENTS) {
      if (!wanted.contains(element[1])) continue;
      int value = resistance(element);
      int good = act.wanted();
      if (value >= good) continue;
      found.add(element[1]);
      boolean sure = knowsResistances();
      String why = (maps ? "In den Karten zieht das Spiel dir 60 % ab. " : boss.title().replace(" töten", "") + " macht viel " + element[1] + "schaden. ") + (sure ? "Du hast etwa " : "Nach den bisher gezeigten Teilen hast du etwa ") + value + " %, gut sind " + good + " %.";
      var ways = ways(element);
      out.add(new Tip(maps ? Topic.GEAR : Topic.BOSS, element[2], element[1] + "-Resistenz erhöhen", ways.getFirst().replaceFirst(",.*", ""), why, ways, value * 2 >= good ? 65 : sure ? 90 : 72, true, null));
    }
    return found;
  }

  /** Woher eine Resistenz kommt, das Beste für diesen Charakter zuerst. In der Stadt ist das der Händler. */
  private List<String> ways(String[] element) {
    var out = new ArrayList<String>();
    var source = app.tiers().element(element[0]);
    for (var step : app.route().missedBonuses()) if (bonus(step, element[1]) > 0) out.add(app.route().todo(step).section().name() + ": " + app.route().todo(step).title() + ", gibt +" + bonus(step, element[1]) + " % für immer.");
    boolean room = RINGS.stream().map(own::worn).anyMatch(r -> r == null || r.resistance(element[0]) < 15);
    if (source != null && room && level() >= source.level()) out.add(app.route().isInTown() ? 0 : out.size(), act.mage() + at() + ": " + source.ring() + ", hat immer " + source.percent() + " %.");
    for (var place : OTHERS) {
      var item = own.worn(place);
      if (item != null && item.hasFreeSocket()) {
        out.add("Freier Runen-Platz (" + place.title + "): " + app.tiers().runeText(element[0], level()));
        break;
      }
    }
    out.add(act.smith() + " oder Beute: Rüstung mit „to " + element[0] + " Resistance“");
    return out;
  }

  /** Kennt Vadem genug Teile, um die Resistenzen einzuschätzen, oder hat Path of Building sie ausgerechnet? */
  boolean knowsResistances() {
    return knownPieces() >= MOST_PIECES || knownPieces() > 0 && own.rest("Fire") != null;
  }

  /** Was zu einem Kampf dazugehört und Vadem nicht kennt oder nicht beurteilen kann. Ohne das kann es niemanden für bereit erklären. */
  List<String> unknownForFight() {
    var out = new ArrayList<String>();
    var missing = missing();
    if (missing.contains(GearCheck.Place.WEAPON)) out.add("Waffe");
    if (missing.contains(GearCheck.Place.LIFE_FLASK) || missing.contains(GearCheck.Place.MANA_FLASK)) out.add("Flaschen");
    return out;
  }

  /** Beruhen die Resistenzen auf wenigstens einem Teil, das welche geben kann? */
  boolean hasAnyPiece() {
    return knownPieces() > 0;
  }

  /** So viel Prozent sollten es vor dem Endboss dieses Akts sein. */
  int wantedResistance() {
    return act.wanted();
  }

  private long knownPieces() {
    return OTHERS.stream().filter(p -> base(own.worn(p)) != null || p.isUsual() && own.isBare(p)).count();
  }

  /** Geschätzt aus gezeigten Teilen, Passivbaum und geholten Boni, abzüglich dessen, was das Spiel nach jedem Akt wegnimmt. */
  int resistance(String[] element) {
    var worn = new EnumMap<GearCheck.Place, Item>(GearCheck.Place.class);
    for (var place : OTHERS) if (own.worn(place) != null) worn.put(place, own.worn(place));
    Integer rest = own.rest(element[0]);
    return resistance(element, worn, app.progress().passives(), app.route().bonuses().stream().filter(app.progress()::isDone).toList()) + (rest == null ? 0 : rest) - lossAt(app.progress().highestAct());
  }

  /** Was diese Teile, Punkte und Boni zusammen geben, ohne Abzug. */
  int resistance(String[] element, Map<GearCheck.Place, Item> worn, Collection<String> passives, List<Guide.Step> bonuses) {
    return OTHERS.stream().map(worn::get).filter(i -> i != null).mapToInt(i -> i.resistance(element[0])).sum() + fromTree(element[0], passives) + bonuses.stream().mapToInt(s -> bonus(s, element[1])).sum();
  }

  /** So viel Prozent fehlen in diesem Akt an jeder Resistenz. In den Karten ist es so viel wie in einem siebten. */
  static int lossAt(int act) {
    return LOSS_PER_ACT * (act - 1);
  }

  private int fromTree(String element, Collection<String> passives) {
    var pattern = Pattern.compile("\\+(\\d+)% to (?:all Elemental Resistances|" + element + " Resistance)");
    return passives.stream().map(app.tree()::node).filter(n -> n != null).flatMap(n -> Stream.of(n.stats().split(" / ")))
        .map(pattern::matcher).filter(m -> m.matches()).mapToInt(m -> Integer.parseInt(m.group(1))).sum();
  }

  /** So viel Prozent gibt dieser Bonus gegen dieses Element. */
  private static int bonus(Guide.Step step, String element) {
    var match = Pattern.compile("\\+(\\d+) % " + element + "-Resistenz").matcher(step.get("lohn"));
    return match.matches() ? Integer.parseInt(match.group(1)) : 0;
  }

  // ---------- Boni ----------

  /** Liegen gebliebene Boni, die den Charakter selbst stärker machen. */
  private void bonuses(List<Tip> out, List<String> elements) {
    for (var step : app.route().missedBonuses()) {
      String gain = step.get("lohn");
      boolean ascent = gain.contains("Aufstiegsklasse");
      if (!gain.startsWith("+") && !ascent || elements.stream().anyMatch(e -> bonus(step, e) > 0)) continue;
      var todo = app.route().todo(step);
      out.add(new Tip(Topic.BONUS, "questgegenstand", gain.startsWith("+") ? gain + " nachholen" : "Aufstiegsklasse holen", todo.title() + ", " + todo.section().name(),
          ascent ? "Das macht mehr aus als jeder andere Bonus der Kampagne." : "", List.of(), ascent ? 94 : gain.contains("Passivbaum") ? 70 : 48, false, todo));
    }
  }

  // ---------- Hilfen ----------

  private Tip buy(String icon, String title, String who, String why, List<String> ways, int weight) {
    return new Tip(Topic.GEAR, icon, title, who + at(), why, ways, weight, true, null);
  }

  private String at() {
    return " (" + town + ")";
  }

  /** Seit wann es das gibt, soweit Vadem es weiß. Hat es noch keinen Besuch beim Händler gesehen, sagt es nur, was auf diesem Level geht. */
  private String sinceShopping(String news, String otherwise) {
    var hero = app.hero();
    return hero.hasBought() ? "Seit deinem letzten Einkauf " + news : hero.wasInTown() ? "Seit deinem letzten Besuch in der Stadt " + news : otherwise;
  }

  /** Beim Händler gibt es davon eine bessere Stufe als beim letzten Einkauf. */
  private boolean isNew(String what) {
    return app.tiers().news(own.weapon(), app.hero().shoppedLevel(), app.hero().level()).contains(what);
  }

  private static boolean isJewellery(GearCheck.Place place) {
    return place == GearCheck.Place.AMULET || RINGS.contains(place);
  }

  private int level() {
    return Math.max(1, own.level());
  }

  private Bases.Base base(Item item) {
    return item == null ? null : app.gearCheck().bases().of(item);
  }

  private GearCheck.Result check(Item item, Bases.Base base) {
    return app.gearCheck().check(item, base, level());
  }
}
