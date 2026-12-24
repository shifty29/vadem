package vadem;

import java.util.ArrayList;
import java.util.List;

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
    if (item.isUnidentified())
      return new Result(Verdict.CHECK, "noch nicht identifiziert", List.of(new Finding("pruefen", "Der Hooded One in der Stadt identifiziert es umsonst. Dann zeig es noch einmal.", Verdict.CHECK)));
    var result = switch (base.place()) {
      case "waffe" -> weapon(item, base, level);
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

  private Result weapon(Item item, Bases.Base base, int level) {
    if (base.value() == 0 && item.damage() == 0) {
      boolean helps = item.has("to Level of all .*Skills") || item.has("increased .*(?:Spell|Fire|Cold|Lightning|Chaos|Elemental) Damage|as Extra .* Damage");
      return new Result(helps ? Verdict.GOOD : Verdict.CHECK, helps ? "stärkt deine Zauber" : "stärkt deine Zauber nicht",
          List.of(new Finding("schaden", helps ? "Für Zauber zählen „+ Level aller Skills“ und mehr Zauberschaden. Davon hat sie etwas."
              : "Für Zauber zählen „+ Level aller Skills“ und mehr Zauberschaden. Beides fehlt hier.", helps ? Verdict.GOOD : Verdict.CHECK)));
    }
    double damage = item.damage();
    var best = bases.best(base, level);
    if (best == null) return new Result(Verdict.CHECK, Math.round(damage) + " Schaden pro Sekunde", List.of());
    double ratio = damage / best.value();
    var verdict = ratio >= GOOD_WEAPON ? Verdict.GOOD : ratio >= WEAK_WEAPON ? Verdict.CHECK : Verdict.BAD;
    String simple = "eine einfache " + best.name() + " für dein Level. Die macht " + Math.round(best.value()) + " pro Sekunde. ";
    String text = switch (verdict) {
      case GOOD -> "Deutlich mehr als " + simple + "Behalten lohnt sich.";
      case CHECK -> "Etwa so viel wie " + simple + "Eine bessere bringt dir sofort mehr.";
      default -> "Weniger als " + simple + "Eine neue Waffe hilft dir gerade am meisten.";
    };
    return new Result(verdict, Math.round(damage) + " Schaden pro Sekunde", List.of(new Finding("schaden", text, verdict)));
  }

  private Result flask(Bases.Base base, int level) {
    int behind = tiers.flasksBehind(base.name(), level);
    var verdict = behind <= 0 ? Verdict.GOOD : behind == 1 ? Verdict.CHECK : Verdict.BAD;
    String text = behind <= 0 ? "Das ist die beste Stufe für dein Level." : "Auf deinem Level gibt es schon die Stufe " + tiers.flaskName(level) + ". Sie füllt mehr auf.";
    return new Result(verdict, behind <= 0 ? "beste Stufe für dein Level" : tiers.flaskName(level) + " wäre besser", List.of(new Finding(base.place(), text, verdict)));
  }

  private Result armour(Item item, Bases.Base base, int level) {
    var findings = new ArrayList<Finding>();
    int points = 0;
    var best = base.value() > 0 || item.defence() > 0 ? bases.best(base, level) : null;
    boolean old = false;
    if (best != null) {
      double ratio = item.defence() / best.value();
      old = ratio < 0.5;
      points += ratio >= 0.85 ? 1 : old ? -1 : 0;
      findings.add(new Finding("ruestung", ratio >= 0.85 ? "Der Schutzwert passt zu deinem Level." : "Der Schutzwert ist niedrig: " + Math.round(100 * ratio) + " % von einem einfachen Teil auf deinem Level.",
          ratio >= 0.85 ? Verdict.GOOD : old ? Verdict.BAD : Verdict.CHECK));
    }
    boolean boots = base.place().equals("stiefel");
    if (boots) {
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
    boolean slow = boots && item.speed() == 0 && level >= 10;
    var verdict = points >= (level < EARLY ? 2 : 3) && !old && !slow ? Verdict.GOOD : points <= 0 ? Verdict.BAD : Verdict.CHECK;
    String summary = slow ? "kein Lauftempo" : old ? "zu schwach für dein Level" : item.life() == 0 && resistances == 0 && other.isEmpty() ? "ohne nützliche Werte"
        : verdict == Verdict.GOOD ? "gut für dein Level" : item.life() == 0 ? "gibt kein Leben" : resistances == 0 ? "gibt keine Resistenz" : "in Ordnung, besser geht noch";
    return new Result(verdict, summary, findings);
  }

  static final String[][] ELEMENTS = {{"Fire", "Feuer", "feuerresistenz"}, {"Cold", "Kälte", "kaelteresistenz"}, {"Lightning", "Blitz", "blitzresistenz"}, {"Chaos", "Chaos", "chaosresistenz"}};

  /** Ein Unterschied zwischen zwei Teilen, better sagt, ob das neue dabei gewinnt. */
  record Change(String icon, String text, boolean better) {}

  /** Was sich ändert, wenn man das eine Teil gegen das andere tauscht. */
  static List<Change> compare(Item now, Item next) {
    var out = new ArrayList<Change>();
    if (now.damage() > 0 && Math.round(now.damage()) != Math.round(next.damage())) {
      long percent = Math.round(100 * (next.damage() / now.damage() - 1));
      out.add(new Change("schaden", "Schaden " + Math.round(next.damage()) + " statt " + Math.round(now.damage()) + " (" + (percent > 0 ? "+" : "") + percent + " %)", next.damage() > now.damage()));
    }
    change(out, "ruestung", "Schutz", (int) now.defence(), (int) next.defence(), "");
    change(out, "leben", "Leben", now.life(), next.life(), "");
    for (String[] element : ELEMENTS) change(out, element[2], element[1], now.resistance(element[0]), next.resistance(element[0]), " %");
    change(out, "lauftempo", "Lauftempo", now.speed(), next.speed(), " %");
    change(out, "mana", "Mana", now.mana(), next.mana(), "");
    change(out, "spirit", "Spirit", now.spirit(), next.spirit(), "");
    change(out, "attribute", "Attribute", now.attributes(), next.attributes(), "");
    return out;
  }

  private static void change(List<Change> out, String icon, String name, int now, int next, String unit) {
    if (now != next) out.add(new Change(icon, name + " " + next + unit + " statt " + now + unit, next > now));
  }
}
