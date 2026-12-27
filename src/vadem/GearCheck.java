package vadem;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToIntFunction;
import java.util.stream.Stream;

/**
 * Beurteilt ein Ausrüstungsteil für ein Level. Das sind Faustregeln für die Kampagne: Bei Waffen zählt der
 * Schaden, bei allem anderen Leben, Resistenzen und ob das Teil zum Level passt.
 */
final class GearCheck {
  enum Verdict { GOOD, CHECK, BAD }

  /** Ein Ausrüstungsplatz: Kürzel zum Merken, Bild und Name. */
  enum Place {
    WEAPON("waffe", "Waffe"), OFFHAND("zweithand", "Zweithand"), HELMET("helm", "Helm"), BODY("brust", "Brust"), GLOVES("handschuhe", "Handschuhe"),
    BOOTS("stiefel", "Stiefel"), BELT("guertel", "Gürtel"), AMULET("amulett", "Amulett"), RING("ring", "Ring links"), RING2("ring", "Ring rechts"),
    LIFE_FLASK("life-flask", "Life Flask"), MANA_FLASK("mana-flask", "Mana Flask"), CHARM("charm", "Charm");

    final String icon;
    final String title;

    Place(String icon, String title) {
      this.icon = icon;
      this.title = title;
    }
  }

  record Finding(String icon, String text, Verdict verdict) {}

  record Result(Verdict verdict, String summary, List<Finding> findings) {}

  /** So viel mehr Schaden als eine weiße Waffe sollte es sein, damit sie gut ist. */
  private static final double GOOD_WEAPON = 1.4;
  private static final double WEAK_WEAPON = 0.95;
  private static final int EARLY = 16;
  /** So viele Zeilen, die Vadem nicht bewertet, stehen beim Vergleich höchstens da. */
  private static final int MOST_UNREAD = 3;
  /** So viel Spirit hat jedes Sceptre von sich aus. */
  private static final int PLAIN_SPIRIT = 100;

  private static final Finding NO_LEVEL = new Finding("pruefen", "Dein Level kennt Vadem noch nicht. Ob das Teil dafür gut genug ist, bleibt deshalb offen. Beim nächsten Levelaufstieg weiß es mehr, oder du liest deinen Charakter ein.", Verdict.CHECK);

  private final Bases bases;
  private final Tiers tiers;

  GearCheck(Bases bases, Tiers tiers) {
    this.bases = bases;
    this.tiers = tiers;
  }

  Bases bases() {
    return bases;
  }

  /** Alle Plätze, auf die ein Grundtyp passt. */
  static List<Place> places(Bases.Base base) {
    return List.of(Place.values()).stream().filter(p -> p.icon.equals(base.place())).toList();
  }

  static boolean isTwoHanded(Bases.Base base) {
    return base.group().equals("Crossbow") || base.group().startsWith("Two Hand") || base.group().startsWith("Staff") || base.group().startsWith("Talisman");
  }

  /**
   * Geht das zusammen: diese Waffe und dieses Teil in der zweiten Hand? Ein Quiver gehört zu einem Bow, alles andere
   * neben eine Waffe für eine Hand. giant steht für „Giant's Blood“, damit reicht auch für große Waffen eine Hand.
   */
  boolean fits(Item weapon, Item offhand, boolean giant) {
    var first = weapon == null ? null : bases.of(weapon);
    var second = bases.of(offhand);
    if (first == null || second == null) return true;
    if (first.group().equals("Bow") || second.group().equals("Quiver")) return first.group().equals("Bow") && second.group().equals("Quiver");
    return !isTwoHanded(first) || giant && first.group().startsWith("Two Hand");
  }

  Result check(Item item, Bases.Base base, int level) {
    return check(item, base, level, true);
  }

  /** level 0 heißt, Vadem kennt es nicht. Dann urteilt es nicht über „dein Level“, sondern nennt nur, was dasteht. usable ist falsch bei einer Waffe einer anderen Art als der eigenen. Dann sagt ihr Schaden nicht, ob sie zum Charakter passt. */
  Result check(Item item, Bases.Base base, int level, boolean usable) {
    if (item.isUnidentified())
      return new Result(Verdict.CHECK, "noch nicht identifiziert", List.of(new Finding("pruefen", "Der Hooded One in der Stadt identifiziert es umsonst. Dann zeig es noch einmal.", Verdict.CHECK)));
    var result = switch (base.place()) {
      case "waffe" -> base.kind().equals("Sceptre") ? sceptre(item) : weapon(item, base, level, usable);
      case "life-flask", "mana-flask" -> flask(base, level);
      case "charm" -> new Result(Verdict.GOOD, "wirkt von selbst", List.of(new Finding("charm", "Charms lösen von selbst aus. Nimm die, die gegen das hilft, woran du gerade stirbst.", Verdict.GOOD)));
      case "juwel" -> new Result(Verdict.CHECK, "für den Passivbaum", List.of(new Finding("juwel", "Kommt in einen Jewel Socket im Passivbaum, nicht an den Körper. Bis du dort einen hast, leg es in die Truhe.", Verdict.CHECK)));
      default -> armour(item, base, level);
    };
    var findings = new ArrayList<>(result.findings());
    var verdict = result.verdict();
    if (item.level() > level) findings.addFirst(new Finding("pruefen", "Tragen kannst du es ab Level " + item.level() + ".", Verdict.CHECK));
    if (item.rarity().equals("Unique")) {
      findings.add(new Finding("unique", "Ein Unique. Seine besonderen Zeilen kann Vadem nicht bewerten. Sie können mehr wert sein als alles andere.", Verdict.CHECK));
      if (verdict == Verdict.BAD) verdict = Verdict.CHECK;
    }
    if (item.hasFreeSocket()) findings.add(new Finding("rune", "Hier ist noch Platz für eine Rune.", Verdict.CHECK));
    return new Result(verdict, result.summary(), findings);
  }

  /** Ein Sceptre ist für Begleiter da. Schaden und Zauberschaden hat es fast nie, das ist kein Mangel. */
  private static Result sceptre(Item item) {
    int spirit = item.spirit();
    int lines = item.minionLines();
    var findings = new ArrayList<Finding>();
    findings.add(new Finding("spirit", "Bringt " + spirit + " Spirit. Den belegen Begleiter und andere Skills, die dauerhaft laufen.", Verdict.GOOD));
    findings.add(lines > 0 ? new Finding("schaden", lines == 1 ? "Eine Zeile macht deine Begleiter oder Verbündeten stärker." : lines + " Zeilen machen deine Begleiter oder Verbündeten stärker.", Verdict.GOOD)
        : new Finding("schaden", "Zeilen für Begleiter (Minions) fehlen. Damit wäre es noch besser.", Verdict.CHECK));
    return new Result(lines > 0 || spirit > PLAIN_SPIRIT ? Verdict.GOOD : Verdict.CHECK, spirit + " Spirit für Begleiter", findings);
  }

  private Result weapon(Item item, Bases.Base base, int level, boolean usable) {
    if (base.value() == 0 && item.damage() == 0) {
      boolean helps = item.has("to Level of all .*Skills") || item.has("increased .*(?:Spell|Fire|Cold|Lightning|Chaos|Elemental) Damage|as Extra .* Damage");
      return new Result(helps ? Verdict.GOOD : Verdict.CHECK, helps ? "stärkt deine Zauber" : "stärkt deine Zauber nicht",
          List.of(new Finding("schaden", helps ? "Für Zauber zählen „+ Level aller Skills“ und mehr Zauberschaden. Davon hat sie etwas."
              : "Für Zauber zählen „+ Level aller Skills“ und mehr Zauberschaden. Beides fehlt hier.", helps ? Verdict.GOOD : Verdict.CHECK)));
    }
    double damage = item.damage();
    if (level == 0) return new Result(Verdict.CHECK, Math.round(damage) + " Schaden pro Sekunde", List.of(NO_LEVEL));
    var best = bases.best(base, level);
    if (best == null) return new Result(Verdict.CHECK, Math.round(damage) + " Schaden pro Sekunde", List.of());
    double ratio = damage / best.value();
    var verdict = ratio >= GOOD_WEAPON ? Verdict.GOOD : ratio >= WEAK_WEAPON ? Verdict.CHECK : Verdict.BAD;
    String simple = "eine einfache " + best.name() + " für dein Level. Die macht " + Math.round(best.value()) + " pro Sekunde. ";
    if (!usable) return new Result(Verdict.CHECK, Math.round(damage) + " Schaden pro Sekunde",
        List.of(new Finding("schaden", (verdict == Verdict.GOOD ? "Deutlich mehr als " : verdict == Verdict.CHECK ? "Etwa so viel wie " : "Weniger als ") + simple.strip(), Verdict.CHECK)));
    String text = switch (verdict) {
      case GOOD -> "Deutlich mehr als " + simple + "Behalten lohnt sich.";
      case CHECK -> "Etwa so viel wie " + simple + "Eine bessere bringt dir sofort mehr.";
      default -> "Weniger als " + simple + "Eine neue Waffe hilft dir gerade am meisten.";
    };
    return new Result(verdict, Math.round(damage) + " Schaden pro Sekunde", List.of(new Finding("schaden", text, verdict)));
  }

  private Result flask(Bases.Base base, int level) {
    if (level == 0) return new Result(Verdict.CHECK, base.name(), List.of(NO_LEVEL));
    int behind = tiers.flasksBehind(base.name(), level);
    var verdict = behind <= 0 ? Verdict.GOOD : behind == 1 ? Verdict.CHECK : Verdict.BAD;
    String text = behind <= 0 ? "Das ist die beste Stufe für dein Level." : "Auf deinem Level gibt es schon die Stufe " + tiers.flaskName(level) + ". Sie füllt mehr auf.";
    return new Result(verdict, behind <= 0 ? "beste Stufe für dein Level" : tiers.flaskName(level) + " wäre besser", List.of(new Finding(base.place(), text, verdict)));
  }

  private Result armour(Item item, Bases.Base base, int level) {
    var findings = new ArrayList<Finding>();
    int points = 0;
    if (level == 0) findings.add(NO_LEVEL);
    var best = level > 0 && (base.value() > 0 || item.defence() > 0) ? bases.best(base, level) : null;
    boolean old = false;
    if (best != null) {
      double ratio = item.defence() / best.value();
      old = ratio < 0.5;
      points += ratio >= 0.85 ? 1 : old ? -1 : 0;
      findings.add(new Finding("ruestung", defences(item) + (ratio >= 0.85 ? " passt zu deinem Level." : " ist niedrig: " + Math.round(100 * ratio) + " % von einem einfachen Teil auf deinem Level."),
          ratio >= 0.85 ? Verdict.GOOD : old ? Verdict.BAD : Verdict.CHECK));
    }
    boolean boots = base.place().equals("stiefel");
    if (boots && level == 0) findings.add(new Finding("lauftempo", item.speed() == 0 ? "Kein Lauftempo. Das ist bei Stiefeln das Wichtigste." : item.speed() + " % Lauftempo.", item.speed() == 0 ? Verdict.CHECK : Verdict.GOOD));
    else if (boots) {
      int possible = tiers.bootSpeed(level);
      points += item.speed() >= possible - 5 && item.speed() > 0 ? 2 : item.speed() > 0 ? 1 : level >= 10 ? -2 : 0;
      findings.add(new Finding("lauftempo", item.speed() == 0 ? "Kein Lauftempo. Das ist bei Stiefeln das Wichtigste." : item.speed() + " % Lauftempo, möglich sind gerade " + possible + " %.",
          item.speed() == 0 ? Verdict.BAD : item.speed() >= possible - 5 ? Verdict.GOOD : Verdict.CHECK));
    }
    int resistances = 0;
    var found = new ArrayList<Finding>();
    for (String[] element : ELEMENTS) {
      int value = item.resistance(element[0]);
      if (value <= 0) continue;
      resistances++;
      found.add(new Finding(element[2], value + " % Resistenz gegen " + element[1] + ".", Verdict.GOOD));
    }
    points += Math.min(2, resistances);
    if (item.life() > 0) {
      points++;
      findings.add(new Finding("leben", "+" + item.life() + " Leben.", Verdict.GOOD));
    } else if (!base.place().equals("zweithand")) findings.add(new Finding("leben", "Gibt kein Leben.", Verdict.CHECK));
    if (found.isEmpty() && !base.place().equals("zweithand")) findings.add(new Finding("feuerresistenz", "Gibt keine Resistenz.", Verdict.CHECK));
    findings.addAll(found);
    var other = new ArrayList<String>();
    if (item.mana() > 0) other.add("+" + item.mana() + " Mana");
    if (item.has("Leech.*as Mana")) other.add("Mana bei Treffern");
    if (item.has("Mana Regeneration Rate")) other.add("schnelleres Mana");
    if (item.attributes() > 0) other.add("+" + item.attributes() + " Attribute");
    if (item.spirit() > 0) other.add("+" + item.spirit() + " Spirit");
    if (item.has("Damage to Attacks|increased Attack Speed|to Level of all .*Skills")) other.add("mehr Schaden");
    points += Math.min(2, other.size());
    if (!other.isEmpty()) findings.add(new Finding("attribute", "Außerdem: " + String.join(", ", other) + ".", Verdict.GOOD));
    if (level == 0) return new Result(Verdict.CHECK, "Level noch unbekannt", findings);
    boolean slow = boots && item.speed() == 0 && level >= 10;
    var verdict = points >= (level < EARLY ? 2 : 3) && !old && !slow ? Verdict.GOOD : points <= 0 ? Verdict.BAD : Verdict.CHECK;
    String summary = slow ? "kein Lauftempo" : old ? "zu schwach für dein Level" : item.life() == 0 && resistances == 0 && other.isEmpty() ? "ohne nützliche Werte"
        : verdict == Verdict.GOOD ? "gut für dein Level" : item.life() == 0 ? "gibt kein Leben" : resistances == 0 ? "gibt keine Resistenz" : "in Ordnung, besser geht noch";
    return new Result(verdict, summary, findings);
  }

  /** Wie der Schutz dieses Teils im Spiel heißt. Manche geben zwei Arten. */
  private static String defences(Item item) {
    var out = new ArrayList<String>();
    if (item.armour() > 0) out.add("Rüstung");
    if (item.evasion() > 0) out.add("Ausweichen");
    if (item.energyShield() > 0) out.add("Energieschild");
    return out.isEmpty() ? "Der Wert für Rüstung, Ausweichen und Energieschild" : out.size() == 1 ? out.getFirst() : "Der Wert für " + String.join(" und ", out);
  }

  static final String[][] ELEMENTS = {{"Fire", "Feuer", "feuerresistenz"}, {"Cold", "Kälte", "kaelteresistenz"}, {"Lightning", "Blitz", "blitzresistenz"}, {"Chaos", "Chaos", "chaosresistenz"}};

  /** Ein Unterschied zwischen zwei Teilen, better sagt, ob das neue dabei gewinnt. */
  record Change(String icon, String text, boolean better) {}

  /** Was sich ändert, wenn man das eine Teil gegen das andere tauscht. */
  static List<Change> compare(Item now, Item next) {
    return compare(List.of(now), next);
  }

  /** Ebenso, wenn für das neue Teil mehrere alte weichen, zum Beispiel Schwert und Schild für eine große Keule. */
  static List<Change> compare(List<Item> now, Item next) {
    var out = new ArrayList<Change>();
    double damage = now.stream().mapToDouble(Item::damage).sum();
    if (damage > 0 && Math.round(damage) != Math.round(next.damage())) {
      long percent = Math.round(100 * (next.damage() / damage - 1));
      out.add(new Change("schaden", "Schaden " + Math.round(next.damage()) + " statt " + Math.round(damage) + " (" + (percent > 0 ? "+" : "") + percent + " %)", next.damage() > damage));
    }
    refills(now, next, out);
    for (var value : VALUES) {
      int before = now.stream().mapToInt(value.of()::applyAsInt).sum();
      int after = value.of().applyAsInt(next);
      if (before != after) out.add(new Change(value.icon(), value.name() + " " + after + value.unit() + " statt " + before + value.unit(), after > before));
    }
    return out;
  }

  /** Bei Flaschen sind Menge, Tempo und Kosten drei verschiedene Dinge. Eine größere Menge kann langsamer kommen oder mehr vom Vorrat brauchen. */
  private static void refills(List<Item> now, Item next, List<Change> out) {
    var after = next.refill();
    var before = now.stream().map(Item::refill).filter(r -> r != null).findFirst().orElse(null);
    if (after == null || before == null || !after.what().equals(before.what())) return;
    String icon = after.what().equals("Life") ? "life-flask" : "mana-flask";
    String what = after.what().equals("Life") ? " Leben" : " Mana";
    if (after.amount() != before.amount()) out.add(new Change(icon, "Füllt pro Schluck " + after.amount() + what + " auf statt " + before.amount(), after.amount() > before.amount()));
    if (after.perSecond() != before.perSecond()) out.add(new Change(icon, "Tempo: " + after.perSecond() + what + " pro Sekunde statt " + before.perSecond(), after.perSecond() > before.perSecond()));
    if (after.cost() != before.cost() && after.cost() > 0 && before.cost() > 0) out.add(new Change(icon, "Ein Schluck kostet " + after.cost() + " Ladungen statt " + before.cost(), after.cost() < before.cost()));
    if (after.sips() != before.sips() && after.sips() > 0 && before.sips() > 0) out.add(new Change(icon, "Voll reicht sie für " + after.sips() + (after.sips() == 1 ? " Schluck" : " Schlucke") + " statt " + before.sips(), after.sips() > before.sips()));
  }

  /** Was beim Vergleich offen bleibt, in ganzen Sätzen. Leer, wenn Vadem alles gegeneinandergehalten hat. */
  static List<String> open(List<Item> now, Item next, boolean flask) {
    var out = new ArrayList<String>();
    if (flask && (next.refill() == null || now.stream().allMatch(i -> i.refill() == null)))
      out.add("Die Erholung ist noch nicht verglichen: " + (next.refill() == null ? "Auf dieser Flasche" : "Bei deiner jetzigen") + " fehlen Vadem Menge und Dauer." + (next.refill() == null ? "" : " Zeig sie einmal mit Strg+C."));
    var mine = now.stream().flatMap(i -> i.unread().stream()).toList();
    var gained = next.unread().stream().filter(l -> !mine.contains(l)).limit(MOST_UNREAD).toList();
    var lost = mine.stream().filter(l -> !next.unread().contains(l)).limit(MOST_UNREAD).toList();
    if (!gained.isEmpty()) out.add("Neu dabei wäre: „" + String.join("“, „", gained) + "“.");
    if (!lost.isEmpty()) out.add("Weg wäre: „" + String.join("“, „", lost) + "“.");
    return out;
  }

  /** In einem kurzen Satz, was der Tausch vor allem bringt und was er vor allem kostet. Leer, wenn es nur eins von beiden gibt. */
  static String summary(List<Change> changes) {
    var gain = first(changes, true);
    var loss = first(changes, false);
    return gain == null || loss == null ? "" : "Dafür spricht vor allem: " + gain.text() + ". Dagegen: " + loss.text() + ".";
  }

  /** Das Wichtigste zuerst. Beim Gewinn ist das der Schaden, beim Verlust sind es Leben und Resistenzen, denn daran stirbt man. */
  private static Change first(List<Change> changes, boolean better) {
    var order = better ? List.of("schaden", "life-flask", "mana-flask", "leben", "lauftempo") : List.of("leben", "feuerresistenz", "kaelteresistenz", "blitzresistenz", "life-flask", "mana-flask", "schaden", "lauftempo", "ruestung", "ausweichen", "energieschild");
    return changes.stream().filter(c -> c.better() == better).min(Comparator.comparingInt(c -> order.contains(c.icon()) ? order.indexOf(c.icon()) : order.size())).orElse(null);
  }

  /** Was ein Teil alles gibt, in Worten. Das verliert, wer es ablegt. */
  static String gives(Item item) {
    var out = new ArrayList<String>();
    if (item.damage() > 0) out.add(Math.round(item.damage()) + " Schaden pro Sekunde");
    for (var value : VALUES) {
      int amount = value.of().applyAsInt(item);
      if (amount > 0) out.add(amount + value.unit() + " " + value.name() + (value.isResistance() ? "-Resistenz" : ""));
    }
    int last = out.size() - 1;
    return last < 1 ? String.join("", out) : String.join(", ", out.subList(0, last)) + " und " + out.get(last);
  }

  /** Ein Wert, den Vadem auf jedem Teil findet und vergleicht. */
  private record Value(String icon, String name, String unit, ToIntFunction<Item> of) {
    boolean isResistance() {
      return Stream.of(ELEMENTS).anyMatch(e -> e[1].equals(name));
    }
  }

  private static final List<Value> VALUES = values();

  private static List<Value> values() {
    var out = new ArrayList<Value>();
    out.add(new Value("ruestung", "Rüstung", "", Item::armour));
    out.add(new Value("ausweichen", "Ausweichen", "", Item::evasion));
    out.add(new Value("energieschild", "Energieschild", "", Item::energyShield));
    out.add(new Value("zweithand", "Blockchance", " %", Item::block));
    out.add(new Value("leben", "Leben", "", Item::life));
    for (String[] element : ELEMENTS) out.add(new Value(element[2], element[1], " %", i -> i.resistance(element[0])));
    out.add(new Value("lauftempo", "Lauftempo", " %", Item::speed));
    out.add(new Value("mana", "Mana", "", Item::mana));
    out.add(new Value("spirit", "Spirit", "", Item::spirit));
    out.add(new Value("attribute", "Attribute", "", Item::attributes));
    return out;
  }
}
