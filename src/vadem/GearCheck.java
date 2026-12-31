package vadem;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToIntFunction;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Beurteilt ein Ausrüstungsteil für ein Level. Das sind Faustregeln für die Kampagne: Bei Waffen zählt der
 * Schaden, bei allem anderen Leben, Resistenzen und ob das Teil zum Level passt.
 */
final class GearCheck {
  enum Verdict { GOOD, CHECK, BAD }

  /** Ein Ausrüstungsplatz: Kürzel zum Merken, Bild und Name. Die letzten hat nicht jeder. */
  enum Place {
    WEAPON("waffe", "Waffe"), OFFHAND("zweithand", "Zweithand"), HELMET("helm", "Helm"), BODY("brust", "Brust"), GLOVES("handschuhe", "Handschuhe"),
    BOOTS("stiefel", "Stiefel"), BELT("guertel", "Gürtel"), AMULET("amulett", "Amulett"), RING("ring", "Ring links"), RING2("ring", "Ring rechts"),
    LIFE_FLASK("life-flask", "Life Flask"), MANA_FLASK("mana-flask", "Mana Flask"), CHARM("charm", "Charm"),
    WEAPON2("waffe", "Waffe in Satz II"), OFFHAND2("zweithand", "Zweithand in Satz II"), WEAPON3("waffe", "Waffe in Satz III"), OFFHAND3("zweithand", "Zweithand in Satz III"),
    RING3("ring", "Dritter Ring"), CHARM2("charm", "Zweiter Charm"), CHARM3("charm", "Dritter Charm"),
    CHARM4("charm", "Vierter Charm"), CHARM5("charm", "Fünfter Charm"), CHARM6("charm", "Sechster Charm");

    static final List<Place> CHARMS = List.of(CHARM, CHARM2, CHARM3, CHARM4, CHARM5, CHARM6);
    static final List<Place> RINGS = List.of(RING, RING2, RING3);

    /** Die Plätze, die jeder Charakter hat. */
    static final List<Place> USUAL = Stream.of(values()).filter(p -> p.ordinal() <= CHARM.ordinal()).toList();
    /** Waffe und zweite Hand gehören paarweise zusammen, für jeden Waffensatz eins. */
    private static final List<Place> WEAPONS = List.of(WEAPON, WEAPON2, WEAPON3);
    private static final List<Place> OFFHANDS = List.of(OFFHAND, OFFHAND2, OFFHAND3);

    final String icon;
    final String title;

    Place(String icon, String title) {
      this.icon = icon;
      this.title = title;
    }

    boolean isUsual() {
      return USUAL.contains(this);
    }

    boolean isWeapon() {
      return WEAPONS.contains(this);
    }

    Place mainHand() {
      return isWeapon() ? this : isOffhand() ? otherHand() : null;
    }

    int setMask() {
      return mainHand() == null ? 0 : 1 << WEAPONS.indexOf(mainHand());
    }

    boolean isOffhand() {
      return OFFHANDS.contains(this);
    }

    /** Die andere Hand im selben Waffensatz, null, wenn es kein Platz für eine Hand ist. */
    Place otherHand() {
      return isWeapon() ? OFFHANDS.get(WEAPONS.indexOf(this)) : isOffhand() ? WEAPONS.get(OFFHANDS.indexOf(this)) : null;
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
  /** Ab diesem Abstand in der Qualität lohnt sich ein Hinweis. */
  private static final int QUALITY_COUNTS = 10;
  /** So viel Spirit hat jedes Sceptre von sich aus. */
  private static final int PLAIN_SPIRIT = 100;

  private static final Finding NO_LEVEL = new Finding("pruefen", "Dein Level kennt Vadem noch nicht, erst nach dem nächsten Aufstieg oder wenn du deinen Charakter einliest.", Verdict.CHECK);

  private final Bases bases;
  private final Tiers tiers;

  GearCheck(Bases bases, Tiers tiers) {
    this.bases = bases;
    this.tiers = tiers;
  }

  Bases bases() {
    return bases;
  }

  /** Alle Plätze, auf die ein Grundtyp passt und die jeder hat. */
  static List<Place> places(Bases.Base base) {
    return Place.USUAL.stream().filter(p -> p.icon.equals(base.place())).toList();
  }

  /** Neben diesen bleibt die zweite Hand leer. */
  private static final List<String> BOTH_HANDS = List.of("Crossbow", "Quarterstaff", "Staff", "Talisman", "Trap");

  static boolean leavesHandFree(Bases.Base weapon, Collection<String> passives) {
    return switch (weapon.group()) {
      case "Staff" -> passives.contains("AscendancySorceress3Notable5_");
      case "Talisman" -> passives.contains("passive_keystone_lord_of_the_wilds");
      case "Two Hand Axe", "Two Hand Mace", "Two Hand Sword" -> passives.contains("passive_keystone_giants_blood");
      default -> !isTwoHanded(weapon);
    };
  }

  static boolean isTwoHanded(Bases.Base base) {
    return base.group().startsWith("Two Hand") || BOTH_HANDS.contains(base.group());
  }

  /** Manche Ausnahmen erlauben nur eine bestimmte Zweithand. */
  boolean fits(Item weapon, Item offhand, Collection<String> passives) {
    if (offhand == null) return true;
    var first = weapon == null ? null : bases.of(weapon);
    var second = bases.of(offhand);
    if (second == null || weapon != null && first == null) return false;
    String main = first == null ? "" : first.group();
    String other = second.group();
    if (first != null && !leavesHandFree(first, passives)) return false;
    return switch (main) {
      case "Bow" -> other.equals("Quiver") || other.equals("Wand") && passives.contains("passive_keystone_arcane_archery");
      case "Talisman" -> other.equals("Sceptre") && !List.of("Unique", "Relic").contains(offhand.rarity());
      case "Staff" -> other.equals("Focus");
      default -> switch (other) {
        case "Sceptre", "Focus" -> true;
        case "One Hand Axe", "One Hand Mace", "One Hand Sword" -> passives.contains("passive_keystone_giants_blood") || !main.equals("Wand") && !main.equals("Sceptre");
        case "Claw", "Dagger", "Flail" -> !main.equals("Wand") && !main.equals("Sceptre");
        case "Two Hand Axe", "Two Hand Mace", "Two Hand Sword" -> passives.contains("passive_keystone_giants_blood");
        default -> other.startsWith("Shield ");
      };
    };
  }

  Result check(Item item, Bases.Base base, int level) {
    return check(item, base, level, true);
  }

  /** level 0 heißt, Vadem kennt es nicht. Dann urteilt es nicht über „dein Level“, sondern nennt nur, was dasteht. usable ist falsch bei einer Waffe einer anderen Art als der eigenen. Dann sagt ihr Schaden nicht, ob sie zum Charakter passt. */
  Result check(Item item, Bases.Base base, int level, boolean usable) {
    if (item.isUnidentified())
      return new Result(Verdict.CHECK, "noch nicht identifiziert", List.of(new Finding("pruefen", "Der Hooded One in der Stadt identifiziert es kostenlos. Danach noch einmal kopieren.", Verdict.CHECK)));
    var result = switch (base.place()) {
      case "waffe" -> base.kind().equals("Sceptre") ? sceptre(item) : weapon(item, base, level, usable);
      case "life-flask", "mana-flask" -> flask(base, level);
      case "charm" -> new Result(Verdict.GOOD, "löst angelegt automatisch aus", List.of(new Finding("charm", "Wähle einen Charm, der gegen deine häufigste Todesursache hilft.", Verdict.GOOD)));
      case "juwel" -> new Result(Verdict.CHECK, "für den Passivbaum", List.of(new Finding("juwel", "Kommt in einen Jewel Socket im Passivbaum.", Verdict.CHECK)));
      default -> armour(item, base, level);
    };
    var findings = new ArrayList<>(result.findings());
    var verdict = result.verdict();
    if (item.level() > level) findings.addFirst(new Finding("pruefen", tooLow(item), Verdict.CHECK));
    if (item.rarity().equals("Unique")) {
      findings.add(new Finding("unique", "Unique: Die besonderen Zeilen kann Vadem nicht bewerten, sie können den Ausschlag geben.", Verdict.CHECK));
      if (verdict == Verdict.BAD) verdict = Verdict.CHECK;
    }
    if (item.hasFreeSocket()) findings.add(new Finding("rune", ("Freier Platz für eine Rune. " + rune(base, level)).strip(), Verdict.CHECK));
    return new Result(verdict, result.summary(), findings);
  }

  /** Was in einem freien Platz bei dieser Art Teil allen hilft. Bei einem Sceptre hängt es vom Begleiter ab. */
  private String rune(Bases.Base base, int level) {
    if (!base.place().equals("waffe")) return tiers.runeText("Rüstung", level);
    return base.kind().equals("Sceptre") ? "" : tiers.runeText(base.kind().equals("Wand") || base.kind().equals("Staff") ? "Zauberwaffe" : "Waffe", level);
  }

  /** Ein Sceptre ist für Begleiter da. Schaden und Zauberschaden hat es fast nie, das ist kein Mangel. */
  private static Result sceptre(Item item) {
    int spirit = item.spirit();
    int lines = item.minionLines();
    var findings = new ArrayList<Finding>();
    findings.add(new Finding("spirit", "Bringt " + spirit + " Spirit für Begleiter und andere dauerhafte Skills.", Verdict.GOOD));
    findings.add(lines > 0 ? new Finding("schaden", lines == 1 ? "Eine Zeile macht deine Begleiter oder Verbündeten stärker." : lines + " Zeilen machen deine Begleiter oder Verbündeten stärker.", Verdict.GOOD)
        : new Finding("schaden", "Zeilen für Begleiter (Minions) fehlen.", Verdict.CHECK));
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
    if (level == 0) return new Result(Verdict.CHECK, Math.round(damage) + " Waffen-DPS", List.of(NO_LEVEL));
    var best = bases.best(base, level);
    if (best == null) return new Result(Verdict.CHECK, Math.round(damage) + " Waffen-DPS", List.of());
    double ratio = damage / best.value();
    var verdict = ratio >= GOOD_WEAPON ? Verdict.GOOD : ratio >= WEAK_WEAPON ? Verdict.CHECK : Verdict.BAD;
    if (!usable) verdict = Verdict.CHECK;
    return new Result(verdict, Math.round(damage) + " Waffen-DPS",
        List.of(new Finding("schaden", weaponComparison(item, best), verdict)));
  }

  static String weaponComparison(Item item, Bases.Base best) {
    return item.name() + " erreicht " + Math.round(item.damage()) + " Waffen-DPS. "
        + best.name() + " ohne Zusätze erreicht " + Math.round(best.value()) + " Waffen-DPS.";
  }

  private Result flask(Bases.Base base, int level) {
    if (level == 0) return new Result(Verdict.CHECK, base.name(), List.of(NO_LEVEL));
    int behind = tiers.flasksBehind(base.name(), level);
    var verdict = behind <= 0 ? Verdict.GOOD : behind == 1 ? Verdict.CHECK : Verdict.BAD;
    String text = behind <= 0 ? "Beste Stufe für dein Level." : "Auf deinem Level gibt es schon " + tiers.flaskName(level) + ", sie füllt mehr auf.";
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
    if (boots && level == 0) findings.add(new Finding("lauftempo", item.speed() == 0 ? "Kein Lauftempo, bei Stiefeln der wichtigste Wert." : item.speed() + " % Lauftempo.", item.speed() == 0 ? Verdict.CHECK : Verdict.GOOD));
    else if (boots) {
      int possible = tiers.bootSpeed(level);
      points += item.speed() >= possible - 5 && item.speed() > 0 ? 2 : item.speed() > 0 ? 1 : level >= 10 ? -2 : 0;
      findings.add(new Finding("lauftempo", item.speed() == 0 ? "Kein Lauftempo, bei Stiefeln der wichtigste Wert." : item.speed() + " % Lauftempo, möglich sind gerade " + possible + " %.",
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
        : verdict == Verdict.GOOD ? (item.level() > level ? "gut ab Level " + item.level() : "gut für dein Level") : item.life() == 0 ? "gibt kein Leben" : resistances == 0 ? "gibt keine Resistenz" : "in Ordnung";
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
    // Mit zwei Waffen schlagen die Hände abwechselnd zu. Es zählt also der Durchschnitt und nicht die Summe.
    double damage = now.stream().mapToDouble(Item::damage).filter(d -> d > 0).average().orElse(0);
    if (damage > 0 && Math.round(damage) != Math.round(next.damage())) {
      long percent = Math.round(100 * (next.damage() / damage - 1));
      out.add(new Change("schaden", "Waffen-DPS " + Math.round(next.damage()) + " statt " + Math.round(damage) + " (" + (percent > 0 ? "+" : "") + percent + " %)", next.damage() > damage));
    }
    refills(now, next, out);
    for (var value : VALUES) {
      int before = now.stream().mapToInt(value.of()::applyAsInt).sum();
      int after = value.of().applyAsInt(next);
      if (value.icon().equals("charm") && (before < 0 || after < 0)) continue;
      if (before != after) out.add(new Change(value.icon(), value.name() + " " + after + value.unit() + " statt " + before + value.unit(), after > before));
    }
    for (var pair : pairs(now, next)) if (HELPS.matcher(pair.next()).find() && pair.change() != 0) out.add(new Change("schaden", pair.text(), pair.change() > 0));
    return out;
  }

  /** Zwei Zeilen derselben Art, die sich nur in der Zahl unterscheiden, zum Beispiel +2 und +1 to Level of all Projectile Skills. */
  private record Pair(String next, String now) {
    private static final Pattern NUMBERS = Pattern.compile("[+-]?\\d[\\d.]*%?(?: to \\d[\\d.]*)?");

    static String kind(String line) {
      return NUMBERS.matcher(line).replaceAll("#");
    }

    private static double value(String line) {
      return Pattern.compile("\\d[\\d.]*").matcher(first(line)).results().mapToDouble(m -> Double.parseDouble(m.group().replaceFirst("\\.$", ""))).average().orElse(0);
    }

    private static String first(String line) {
      var match = NUMBERS.matcher(line);
      return match.find() ? match.group() : "";
    }

    double change() {
      return value(next) - value(now);
    }

    String text() {
      return next + " statt " + first(now);
    }
  }

  /** Bei diesen Zeilen ist mehr immer besser. */
  private static final Pattern HELPS = Pattern.compile("to Level of all|^Adds |as Extra |\\bincreased (?!.*(?:Requirements|Cost|Reload|taken)).*(?:Damage|Speed|Chance|Rate|Life|Mana|Bonus)\\b|Accuracy Rating$|Regeneration per second$|per enemy killed$|^Leeche?s? |^Grants \\d+ (?:Life|Mana)|Stun Threshold$|Critical (?:Hit Chance|Damage Bonus)$");

  /** Zeilen, die es auf beiden Seiten genau einmal gibt. Gleiche fallen heraus. */
  private static List<Pair> pairs(List<Item> now, Item next) {
    var mine = now.stream().flatMap(i -> i.unread().stream()).toList();
    var out = new ArrayList<Pair>();
    for (String line : next.unread()) {
      var same = mine.stream().filter(l -> Pair.kind(l).equals(Pair.kind(line))).toList();
      if (same.size() == 1 && !same.getFirst().equals(line) && next.unread().stream().filter(l -> Pair.kind(l).equals(Pair.kind(line))).count() == 1) out.add(new Pair(line, same.getFirst()));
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
      out.add("Erholung nicht verglichen: " + (next.refill() == null ? "Auf dieser Flasche" : "Bei deiner jetzigen") + " fehlen Vadem Menge und Dauer." + (next.refill() == null ? "" : " Zeig sie einmal mit Strg+C."));
    var mine = now.stream().flatMap(i -> i.unread().stream()).toList();
    var pairs = pairs(now, next);
    var changed = pairs.stream().filter(p -> !HELPS.matcher(p.next()).find()).map(Pair::text).limit(MOST_UNREAD).toList();
    var gained = next.unread().stream().filter(l -> !mine.contains(l) && pairs.stream().noneMatch(p -> p.next().equals(l))).limit(MOST_UNREAD).toList();
    var lost = mine.stream().filter(l -> !next.unread().contains(l) && pairs.stream().noneMatch(p -> p.now().equals(l))).limit(MOST_UNREAD).toList();
    if (!changed.isEmpty()) out.add("Anders wäre: " + String.join(", ", changed) + ".");
    if (!gained.isEmpty()) out.add("Neu dabei wäre: „" + String.join("“, „", gained) + "“.");
    if (!lost.isEmpty()) out.add("Weg wäre: „" + String.join("“, „", lost) + "“.");
    // Runen und Qualität lassen sich am neuen Teil nachholen. Sonst sieht jedes frische Teil schlechter aus, als es ist.
    var runes = now.stream().flatMap(i -> i.runes().stream()).toList();
    if (!runes.isEmpty() && next.sockets() > 0 && next.runes().isEmpty())
      out.add("In deinem " + (now.size() > 1 ? "alten Teil" : "jetzigen Teil") + " steckt durch Runen: " + String.join(", ", runes) + ". Das neue hat " + (next.sockets() == 1 ? "einen freien Platz" : next.sockets() + " freie Plätze") + " dafür.");
    int quality = now.stream().mapToInt(Item::quality).max().orElse(0);
    if (!flask && quality >= next.quality() + QUALITY_COUNTS) out.add("Deins hat " + quality + " % Qualität, das neue " + next.quality() + " %. Das lässt sich nachholen und macht Schaden oder Schutz größer.");
    return out;
  }

  static String tooLow(Item item) {
    return "Erst ab Level " + item.level() + " tragbar.";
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
    out.add(new Value("energieschild", "Runic Ward", "", Item::ward));
    out.add(new Value("charm", "Charm-Plätze", "", Item::charmLimit));
    // Einzeln, denn 22 Stärke ersetzen keine 22 Geschick.
    for (String name : List.of("Str", "Dex", "Int")) out.add(new Value("attribute", Swap.attribute(name), "", i -> i.attribute(name)));
    return out;
  }
}
