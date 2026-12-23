package vadem;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Was dem Charakter gerade fehlt. Daraus entstehen der Boss-Check, die Hilfe beim Festhängen und der Einkaufszettel.
 * Grundlage ist nur, was das Log meldet und welche Teile der Spieler selbst gezeigt hat. Die Grenzen sind Faustregeln.
 */
final class Advice {
  /** Ein geprüfter Punkt. Das Urteil ist null, solange sich nichts dazu sagen lässt. */
  record Point(String icon, String title, String text, GearCheck.Verdict verdict) {}

  /** Ein Kauf: worauf achten und bei wem. */
  record Purchase(String icon, String title, String text, String from, int weight) {}

  /** So lang sind Hilfe und Einkaufszettel höchstens, damit das Wichtigste nicht untergeht. */
  private static final int LIMIT = 3;
  private static final int LEVELS_FINE = 3;
  private static final int LEVELS_RISKY = 5;
  private static final int POINTS_URGENT = 3;
  /** Ab so vielen gezeigten Teilen gilt die Summe der Resistenzen als vollständig genug. */
  private static final int MOST_PIECES = 6;
  /** Nach jedem Akt zieht das Spiel so viel Prozent von allen drei Resistenzen ab. */
  private static final int LOSS_PER_ACT = 10;
  private static final List<GearCheck.Place> OTHERS = List.of(GearCheck.Place.BODY, GearCheck.Place.HELMET, GearCheck.Place.GLOVES, GearCheck.Place.BOOTS,
      GearCheck.Place.BELT, GearCheck.Place.AMULET, GearCheck.Place.RING, GearCheck.Place.RING2, GearCheck.Place.OFFHAND);

  private final App app;

  Advice(App app) {
    this.app = app;
  }

  // ---------- Boss-Check ----------

  /** Die Punkte, die vor einem Endboss zählen, immer in derselben Reihenfolge. */
  List<Point> bossCheck(Guide.Step boss) {
    var section = boss.section();
    var points = Stream.concat(Stream.of(level(section.level()), points(), weapon(), flasks()), resistances(boss));
    return Stream.concat(points, Stream.of(bonuses(section.act()))).filter(p -> p != null).toList();
  }

  /** Das schlechteste Urteil gibt den Ausschlag. Unbekanntes macht aus „gut“ ein „prüfen“. */
  static GearCheck.Verdict overall(List<Point> points) {
    if (points.stream().anyMatch(p -> p.verdict() == GearCheck.Verdict.BAD)) return GearCheck.Verdict.BAD;
    return points.stream().allMatch(p -> p.verdict() == GearCheck.Verdict.GOOD) ? GearCheck.Verdict.GOOD : GearCheck.Verdict.CHECK;
  }

  private Point level(int zoneLevel) {
    int level = app.hero().level();
    if (level == 0 || zoneLevel == 0) return null;
    int behind = zoneLevel - level;
    var verdict = behind <= LEVELS_FINE ? GearCheck.Verdict.GOOD : behind <= LEVELS_RISKY ? GearCheck.Verdict.CHECK : GearCheck.Verdict.BAD;
    return new Point("unique", "Level", level + ", das Gebiet hat " + zoneLevel + (behind <= LEVELS_FINE ? ". Passt." : ". Töte vorher noch ein paar Gegner."), verdict);
  }

  private Point points() {
    int free = app.progress().freePoints();
    if (free < 0) return null;
    return new Point("attribute", "Punkte", free == 0 ? "Alle verteilt." : (free == 1 ? "1 ist" : free + " sind") + " noch frei. Verteil sie mit P.",
        free == 0 ? GearCheck.Verdict.GOOD : free < POINTS_URGENT ? GearCheck.Verdict.CHECK : GearCheck.Verdict.BAD);
  }

  private Point weapon() {
    var item = app.worn(GearCheck.Place.WEAPON);
    var base = base(item);
    if (base == null) return unknown("waffe", "Waffe");
    var result = check(item, base);
    var best = app.gearCheck().bases().best(base, level());
    String text = best == null || item.damage() == 0 ? result.summary() + "."
        : Math.round(item.damage()) + " Schaden/s. Eine weiße " + best.name() + " hat " + Math.round(best.value()) + ".";
    return new Point("waffe", "Waffe", text, result.verdict());
  }

  private Point flasks() {
    var found = new ArrayList<Point>();
    for (var place : List.of(GearCheck.Place.LIFE_FLASK, GearCheck.Place.MANA_FLASK)) {
      var item = app.worn(place);
      var base = base(item);
      if (base == null) continue;
      var result = check(item, base);
      found.add(new Point(place.icon, "Flaschen", result.verdict() == GearCheck.Verdict.GOOD ? "Beste Stufe für dein Level."
          : "Für dein Level gibt es schon " + app.tiers().flaskName(level()) + " Flasks.", result.verdict()));
    }
    return found.stream().max(Comparator.comparing(Point::verdict)).orElse(unknown("life-flask", "Flaschen"));
  }

  private Stream<Point> resistances(Guide.Step boss) {
    var wanted = List.of(boss.get("check").split(", "));
    return Stream.of(GearCheck.ELEMENTS).filter(e -> wanted.contains(e[1])).map(e -> resistance(e, boss.section().act()));
  }

  /** Geschätzt aus gezeigten Teilen, Passivbaum und geholten Boni, abzüglich dessen, was das Spiel nach jedem Akt wegnimmt. */
  private Point resistance(String[] element, int act) {
    long shown = OTHERS.stream().filter(p -> base(app.worn(p)) != null).count();
    if (shown == 0) return new Point(element[2], element[1], "Zeig mir Rüstung und Schmuck, dann rechne ich die Resistenz aus.", null);
    int value = OTHERS.stream().map(app::worn).filter(i -> i != null).mapToInt(i -> i.resistance(element[0])).sum() + fromTree(element[0]) + fromBonuses(element[1]) - LOSS_PER_ACT * (act - 1);
    int wanted = app.tiers().act(act).wanted();
    boolean enough = value >= wanted;
    boolean complete = shown >= MOST_PIECES;
    String text = "Etwa " + value + " % gegen " + element[1] + (complete ? "" : ", soweit ich deine Teile kenne") + ". Gut sind hier " + wanted + " %.";
    return new Point(element[2], element[1], text, enough ? GearCheck.Verdict.GOOD : value * 2 >= wanted || !complete ? GearCheck.Verdict.CHECK : GearCheck.Verdict.BAD);
  }

  private int fromTree(String element) {
    var pattern = Pattern.compile("\\+(\\d+)% to (?:all Elemental Resistances|" + element + " Resistance)");
    return app.progress().passives().stream().map(app.tree()::node).filter(n -> n != null).flatMap(n -> Stream.of(n.stats().split(" / ")))
        .map(pattern::matcher).filter(m -> m.matches()).mapToInt(m -> Integer.parseInt(m.group(1))).sum();
  }

  private int fromBonuses(String element) {
    var pattern = Pattern.compile("\\+(\\d+) % " + element + "-Resistenz");
    return app.route().bonuses().stream().filter(app.progress()::isDone).map(s -> pattern.matcher(s.get("lohn")))
        .filter(m -> m.matches()).mapToInt(m -> Integer.parseInt(m.group(1))).sum();
  }

  /** Boni, die bis zu diesem Akt liegen geblieben sind und den Charakter selbst stärker machen. */
  private Point bonuses(int act) {
    var missed = app.route().missedBonuses().stream().filter(s -> s.section().act() <= act && s.get("lohn").startsWith("+")).toList();
    if (missed.isEmpty()) return new Point("questgegenstand", "Boni", "Keiner liegen geblieben.", GearCheck.Verdict.GOOD);
    String text = missed.stream().limit(2).map(s -> s.get("lohn") + " (" + s.title() + ", " + s.section().name() + ")").collect(Collectors.joining(", "));
    return new Point("questgegenstand", "Boni", "Noch offen: " + text + (missed.size() > 2 ? " und " + (missed.size() - 2) + " weitere" : "") + ". Schon geholt? Dann abhaken.", GearCheck.Verdict.CHECK);
  }

  private static Point unknown(String icon, String title) {
    return new Point(icon, title, "Hast du mir noch nicht gezeigt.", null);
  }

  // ---------- Festhängen ----------

  /** Was in diesem Gebiet am meisten hilft, das Dringendste zuerst. */
  List<Point> help(Guide.Section place) {
    var boss = place.steps().stream().filter(s -> !s.get("check").isEmpty()).findFirst();
    var all = new ArrayList<Point>();
    Stream.of(points(), weapon(), flasks(), level(place.level())).filter(p -> p != null).forEach(all::add);
    boss.ifPresent(b -> resistances(b).forEach(all::add));
    all.add(bonuses(place.act()));
    var out = new ArrayList<>(all.stream().filter(p -> p.verdict() == GearCheck.Verdict.BAD || p.verdict() == GearCheck.Verdict.CHECK)
        .sorted(Comparator.comparing(Point::verdict).reversed()).limit(LIMIT).toList());
    if (out.size() < LIMIT && all.stream().anyMatch(p -> p.verdict() == null))
      out.add(new Point("waffe", "Ausrüstung", "Zeig mir im Reiter „Ausrüstung“, was du trägst. Dann sage ich dir, ob es daran liegt.", null));
    String before = place.get("von").isEmpty() ? "das Gebiet davor" : app.guide().nameOf(place.get("von"));
    if (out.size() < LIMIT) out.add(place.hasStory() ? new Point("unique", "Mehr Level", "Lauf " + before + " noch einmal durch. Schon ein oder zwei Level merkst du.", null)
        : new Point("unique", "Freiwillig", "Für die Story brauchst du hier nichts. Geh weiter und komm stärker zurück.", null));
    return out;
  }

  // ---------- Einkaufszettel ----------

  /** Die wichtigsten Käufe beim Händler dieses Akts, höchstens drei. */
  List<Purchase> shopping() {
    var out = new ArrayList<Purchase>();
    var act = app.tiers().act(app.route().act());
    int level = level();
    for (var place : GearCheck.Place.values()) {
      var item = app.worn(place);
      var base = base(item);
      if (base == null) continue;
      var verdict = check(item, base).verdict();
      if (verdict == GearCheck.Verdict.GOOD) continue;
      boolean bad = verdict == GearCheck.Verdict.BAD;
      switch (place) {
        case WEAPON -> {
          var best = app.gearCheck().bases().best(base, level);
          boolean caster = best == null;
          out.add(new Purchase("waffe", base.group(), caster ? "Eine mit „+ Level aller Skills“ oder Zauberschaden." : "Mehr als " + Math.round(Math.max(best.value(), item.damage())) + " Schaden pro Sekunde. Deine hat " + Math.round(item.damage()) + ".",
              caster ? act.smith() + " oder " + act.mage() : act.smith(), bad ? 100 : 60));
        }
        case BOOTS -> {
          if (bad || item.speed() < app.tiers().bootSpeed(level) - 5) out.add(new Purchase("stiefel", "Stiefel", "Mit Lauftempo, möglich sind bis " + app.tiers().bootSpeed(level) + " %. Deine haben " + (item.speed() == 0 ? "keins." : item.speed() + " %."), act.smith(), bad ? 90 : 35));
        }
        case LIFE_FLASK, MANA_FLASK -> out.add(new Purchase(place.icon, place.title, app.tiers().flaskName(level) + " ist die beste Stufe für dein Level.", act.mage(), (bad ? 80 : 45) - place.ordinal() + GearCheck.Place.LIFE_FLASK.ordinal()));
        case CHARM -> { }
        default -> {
          if (bad) out.add(new Purchase(place.icon, place.title, "Mit Leben und Resistenz.", jewellery(place) ? act.mage() : place == GearCheck.Place.BELT ? act.smith() + " oder " + act.mage() : act.smith(), 50));
        }
      }
    }
    app.guide().sections().stream().filter(s -> s.act() == app.route().act()).flatMap(s -> s.steps().stream()).filter(s -> !s.get("check").isEmpty() && app.progress().isOpen(s)).findFirst().ifPresent(boss ->
        resistances(boss).filter(p -> p.verdict() == GearCheck.Verdict.BAD || p.verdict() == GearCheck.Verdict.CHECK).findFirst().ifPresent(p ->
            out.add(new Purchase(p.icon(), p.title() + "-Resistenz", p.text().replace(" Gut sind hier ", " Für den Endboss sind gut: "), act.mage() + " (Ringe) oder " + act.smith(), p.verdict() == GearCheck.Verdict.BAD ? 75 : 42))));
    news(out, act);
    return out.stream().sorted(Comparator.comparingInt(Purchase::weight).reversed()).limit(LIMIT).toList();
  }

  /** Für Teile, die ich nicht kenne: was seit dem letzten Einkauf an besserer Ware dazugekommen ist. */
  private void news(List<Purchase> out, Tiers.Act act) {
    var hero = app.hero();
    var news = app.tiers().news(app.weapon(), hero.shoppedLevel(), hero.level());
    if (app.worn(GearCheck.Place.WEAPON) == null && news.contains(app.weapon())) out.add(new Purchase("waffe", app.weapon(), "Seit deinem letzten Einkauf gibt es eine bessere Stufe.", act.smith(), 55));
    if (app.worn(GearCheck.Place.LIFE_FLASK) == null && news.contains("Flaschen")) out.add(new Purchase("life-flask", "Flaschen", app.tiers().flaskName(hero.level()) + " Life und Mana Flask.", act.mage(), 44));
    if (app.worn(GearCheck.Place.BOOTS) == null && news.contains("Stiefel")) out.add(new Purchase("stiefel", "Stiefel", "Mit Lauftempo, jetzt sind bis " + app.tiers().bootSpeed(hero.level()) + " % möglich.", act.smith(), 34));
  }

  private static boolean jewellery(GearCheck.Place place) {
    return List.of(GearCheck.Place.AMULET, GearCheck.Place.RING, GearCheck.Place.RING2).contains(place);
  }

  // ---------- Hilfen ----------

  private int level() {
    return Math.max(1, app.hero().level());
  }

  private Bases.Base base(Item item) {
    return item == null ? null : app.gearCheck().bases().of(item);
  }

  private GearCheck.Result check(Item item, Bases.Base base) {
    return app.gearCheck().check(item, base, level());
  }
}
