package vadem;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Ein Gegenstand, so wie ihn das Spiel mit Strg+C als Text ausgibt. */
final class Item {
  private static final int LONGEST = 6000;
  /** Mit Strg+Alt+C stehen hinter jeder Zahl ihre Grenzen in Klammern, manchmal mit Vorzeichen: +15(-20-+30)%. */
  private static final Pattern LIMITS = Pattern.compile("(?<=\\d)\\([+-]?[\\d.]+(?:-[+-]?[\\d.]+)?\\)");
  /** Steht vor dem Namen, wenn die Figur das Teil trägt, ihr dafür aber gerade etwas fehlt. */
  private static final Pattern IGNORED = Pattern.compile("(?m)^\\s*You cannot use this item\\b.*\\R(?:\\s*-{4,}\\s*\\R)?");
  /** So vermerkt das Spiel an einer Anforderung, dass sie nicht erfüllt ist, oder dass das Teil selbst sie verändert hat. */
  private static final Pattern REMARK = Pattern.compile(" ?\\((?:unmet|augmented)\\)");
  private static final Pattern REQUIRES = Pattern.compile("(?m)^\\s*Requires:? .*$");
  private static final Pattern DAMAGE = Pattern.compile("^(?:Physical|Elemental|Fire|Cold|Lightning|Chaos) Damage: (.*)");
  private static final Pattern RANGE = Pattern.compile("([\\d,.]+)-([\\d,.]+)");
  private static final Pattern TIER = Pattern.compile("\\(Tier (\\d+)\\)$");
  /** Ist es nur ein Wert, schreibt das Spiel ihn manchmal aus: 78 Intelligence. */
  private static final Pattern NEED = Pattern.compile("(\\d+) (Str|Dex|Int)(?:ength|terity|elligence)?\\b");
  private static final Pattern RESISTANCE = Pattern.compile("^([+-]\\d+)% to (?!Maximum )(.*?) Resistances?\\b(?! per\\b)");

  private static final Pattern ATTRIBUTE = Pattern.compile("^\\+(\\d+) to ((?:Strength|Dexterity|Intelligence)(?: and (?:Strength|Dexterity|Intelligence))?|all Attributes)\\b");
  private static final Pattern RECOVERS = Pattern.compile("^Recovers ([\\d,.]+) (Life|Mana) over ([\\d.]+) Seconds?");
  /** Zeilen, die Vadem versteht, oder die das Spiel schon in die Werte weiter oben eingerechnet hat. */
  private static final Pattern READ = Pattern.compile("^\\+\\d+ to (?:maximum (?:Life|Mana)|Spirit|Strength|Dexterity|Intelligence|all Attributes|Armour|Evasion Rating|maximum Energy Shield)\\b"
      + "|^[+-]\\d+% to (?!Maximum ).*Resistances?\\b|^\\d+% increased (?:Movement Speed|Attack Speed|Physical Damage|Armour|Evasion|Energy Shield)\\b|^Adds [\\d.]+ to [\\d.]+ \\w+ Damage(?: \\(\\w+\\))?$"
      + "|(?:Amount Recovered|Recovery [Rr]ate|Charges per use|Charges used|increased Charges)$|^Quality|^Has \\d+ Charm Slots?\\b|^(?:Runic Ward|Charm Slots): |reduced Attribute Requirements");
  /** Eine Notiz, die der Spieler selbst an das Teil geschrieben hat, meist ein Preis. Vadem braucht sie nicht und behält sie nicht. */
  private static final Pattern NOTE = Pattern.compile("(?m)^\\s*Note:.*\\R?");
  private final String text;
  private final List<String> lines = new ArrayList<>();
  private final String itemClass;
  private final String rarity;
  private final String name;
  private final String baseLine;
  /** Was der Figur laut Spiel beim Kopieren zum Tragen gefehlt hat: Str, Dex, Int oder Level. Das gilt nur für den Moment und wird nicht gemerkt. */
  private final Set<String> lacks = new LinkedHashSet<>();
  private final boolean isIgnored;

  Item(String text) {
    String plain = NOTE.matcher(text.replace("\r", "")).replaceAll("");
    isIgnored = IGNORED.matcher(plain).find();
    this.text = REQUIRES.matcher(IGNORED.matcher(plain).replaceAll("")).replaceAll(m -> Matcher.quoteReplacement(remember(m.group()))).strip();
    for (String line : this.text.split("\n")) {
      String clean = LIMITS.matcher(line.strip()).replaceAll("");
      if (!clean.isEmpty() && !clean.startsWith("{")) lines.add(clean);
    }
    itemClass = after("Item Class: ");
    rarity = after("Rarity: ");
    int head = lines.indexOf("Rarity: " + rarity) + 1;
    int end = head;
    while (end < lines.size() && !lines.get(end).startsWith("---")) end++;
    name = head < end ? lines.get(head) : "";
    baseLine = head < end ? lines.get(end - 1).replaceFirst("^Superior ", "") : "";
  }

  /** Merkt sich, was laut Spiel fehlt, und gibt die Zeile ohne Vermerke zurück. */
  private String remember(String line) {
    for (String part : line.split(",")) {
      if (!part.contains("(unmet)")) continue;
      var need = NEED.matcher(REMARK.matcher(part).replaceAll(""));
      lacks.add(need.find() ? need.group(2) : "Level");
    }
    return REMARK.matcher(line).replaceAll("");
  }

  /** Str, Dex, Int oder Level, soweit das Spiel beim Kopieren gesagt hat, dass es dafür nicht reicht. */
  Set<String> lacks() {
    return lacks;
  }

  /** Die Figur trägt es, aber das Spiel lässt seine Werte weg, weil eine Anforderung nicht erfüllt ist. */
  boolean isIgnored() {
    return isIgnored;
  }

  static boolean isItem(String text) {
    return text != null && text.length() < LONGEST && (text.startsWith("Item Class: ") || text.startsWith("Rarity: ") || isForeign(text));
  }

  /** Dieselbe erste Zeile in einer anderen Sprache des Spiels. */
  static boolean isForeign(String text) {
    return text.startsWith("Gegenstandsklasse: ");
  }

  private String after(String start) {
    return lines.stream().filter(l -> l.startsWith(start)).map(l -> l.substring(start.length()).strip()).findFirst().orElse("");
  }

  String text() {
    return text;
  }

  String itemClass() {
    return itemClass;
  }

  String rarity() {
    return rarity;
  }

  /** Hat das Spiel ihm eine Seltenheit gegeben, wie sie nur Ausrüstung hat? Währung, Gems und Questgegenstände heißen dort selbst so. */
  boolean isWearable() {
    return List.of("Magic", "Rare", "Unique").contains(rarity) || rarity.equals("Normal") && lines.stream().anyMatch(l -> l.startsWith("Item Level: ")) && !itemClass.matches("(?i).*(currency|map|waystone|gem|quest|tablet|key|relic).*");
  }

  String name() {
    return name;
  }

  /** Die Zeile mit dem Grundtyp. Bei blauen Teilen stehen Zusätze davor und dahinter. */
  String baseLine() {
    return baseLine;
  }

  /** Dahinter steht im Endgame oft noch eine Stufe, zum Beispiel „Unidentified (Tier 4)“. */
  boolean isUnidentified() {
    return has("^Unidentified(?: \\(Tier \\d+\\))?$");
  }

  /** Was das Spiel selbst über den Gegenstand schreibt: die Zeilen nach dem ersten Strich. */
  String description() {
    int first = lines.indexOf("--------");
    if (first < 0) return "";
    return String.join(" ", lines.subList(first + 1, lines.size()).stream()
        .filter(l -> !l.startsWith("---") && !l.startsWith("Stack Size") && !l.startsWith("Item Level") && !l.startsWith("Right click")).limit(4).toList());
  }

  // ---------- Zahlen ----------

  /** Die erste Zahl in jeder passenden Zeile, zusammengezählt. */
  private double sum(String regex) {
    var pattern = Pattern.compile(regex);
    return lines.stream().map(pattern::matcher).filter(m -> m.find()).mapToDouble(m -> number(m.group(1))).sum();
  }

  double total(String regex) {
    return sum(regex);
  }

  /** Mittlerer Schaden, den eine Waffe selbst dazubekommt. */
  double added(String kind) {
    var pattern = Pattern.compile("^Adds ([\\d.]+) to ([\\d.]+) " + kind + " Damage(?: \\(\\w+\\))?$");
    return lines.stream().map(pattern::matcher).filter(m -> m.find()).mapToDouble(m -> (number(m.group(1)) + number(m.group(2))) / 2).sum();
  }

  private static double number(String text) {
    return Double.parseDouble(text.replace(",", ""));
  }

  boolean has(String regex) {
    var pattern = Pattern.compile(regex);
    return lines.stream().anyMatch(l -> pattern.matcher(l).find());
  }

  /** Mittlerer Waffentreffer ohne Angriffstempo. */
  double hit() {
    Function<MatchResult, Double> middle = m -> (number(m.group(1)) + number(m.group(2))) / 2;
    return lines.stream().map(DAMAGE::matcher).filter(m -> m.find())
        .flatMap(m -> RANGE.matcher(m.group(1)).results()).mapToDouble(middle::apply).sum();
  }

  double attacksPerSecond() {
    return sum("^Attacks per Second: ([\\d.]+)");
  }

  double damage() {
    return hit() * attacksPerSecond();
  }

  /** Nur unbedingter flacher Schaden auf Schmuck, Rüstung und Köchern. */
  double attackBonus() {
    var pattern = Pattern.compile("^Adds ([\\d.]+) to ([\\d.]+) (?:Physical|Fire|Cold|Lightning|Chaos) Damage to Attacks$");
    return modLines().stream().map(pattern::matcher).filter(m -> m.matches())
        .mapToDouble(m -> (number(m.group(1)) + number(m.group(2))) / 2).sum();
  }

  int armour() {
    return (int) sum("^Armour: ([\\d,]+)");
  }

  int evasion() {
    return (int) sum("^Evasion(?: Rating)?: ([\\d,]+)");
  }

  int energyShield() {
    return (int) sum("^Energy Shield: ([\\d,]+)");
  }

  /** Alle drei zusammen, um ein Teil mit seinem Grundtyp zu vergleichen. Der Schild zählt doppelt, weil es davon viel weniger gibt. Als Zahl steht das nirgends. */
  double defence() {
    return armour() + evasion() + 2 * energyShield();
  }

  int life() {
    return (int) sum("^\\+(\\d+) to maximum Life");
  }

  int mana() {
    return (int) sum("^\\+(\\d+) to maximum Mana");
  }

  int speed() {
    return (int) sum("^(\\d+)% increased Movement Speed(?: \\(\\w+\\))?$");
  }

  /** Ein Sceptre nennt seinen ganzen Spirit in einer eigenen Zeile, alles andere als Zusatz. */
  int spirit() {
    int whole = (int) sum("^Spirit: (\\d+)");
    return whole > 0 ? whole : (int) sum("^\\+(\\d+) to Spirit");
  }

  /** So viele Zeilen machen Begleiter oder Verbündete stärker. Der Skill, den das Teil mitbringt, zählt nicht dazu. */
  int minionLines() {
    return (int) lines.stream().filter(l -> !l.startsWith("Grants Skill") && (l.contains("Minion") || l.contains("Companion") || l.startsWith("Allies in your Presence"))).count();
  }

  /** Wie viel eine Flasche auffüllt, in wie vielen Sekunden, und was ein Schluck von ihrem Vorrat kostet. */
  record Refill(int amount, String what, double seconds, int cost, int charges) {
    int perSecond() {
      return seconds == 0 ? 0 : (int) Math.round(amount / seconds);
    }

    /** So viele Schlucke sind in einer vollen Flasche. */
    int sips() {
      return cost == 0 ? 0 : charges / cost;
    }
  }

  /** Was auf der Flasche steht, null, wenn Menge oder Dauer fehlen, zum Beispiel nach dem Einlesen aus Path of Building. */
  Refill refill() {
    for (String line : lines) {
      var match = RECOVERS.matcher(line);
      if (match.find()) return new Refill((int) number(match.group(1)), match.group(2), number(match.group(3)), (int) sum("^Consumes (\\d+) of \\d+ Charges"), (int) sum("^Consumes \\d+ of (\\d+) Charges"));
    }
    return null;
  }

  /** Zeilen mit einer Zahl, die Vadem weder bewertet noch vergleicht. Was schon in Schaden, Schutz oder Erholung steckt, zählt nicht dazu. */
  List<String> unread() {
    int start = 0;
    for (int i = 0; i < lines.size(); i++) if (lines.get(i).startsWith("Item Level: ")) start = i + 1;
    return start == 0 ? List.of() : lines.subList(start, lines.size()).stream().filter(l -> l.matches(".*\\d.*") && !l.startsWith("Right click") && !l.startsWith("Requires") && !READ.matcher(l).find()).map(l -> l.replaceFirst(" \\((?:implicit|rune|enchant|crafted|desecrated|fractured)\\)$", "")).toList();
  }

  /** Die Zeilen nach dem Item Level, ohne Vermerke und Erklärungen dahinter. */
  List<String> modLines() {
    int start = 0;
    for (int i = 0; i < lines.size(); i++) if (lines.get(i).startsWith("Item Level: ")) start = i + 1;
    return start == 0 ? List.of() : lines.subList(start, lines.size()).stream().filter(l -> !l.startsWith("----") && !l.startsWith("("))
        .map(l -> l.replaceFirst(" — .*$", "").replaceFirst(" \\((?:implicit|rune|enchant|crafted|desecrated|fractured|mutated|corrupted)\\)$", "")).toList();
  }

  /** So viel Prozent der Treffer blockt ein Schild. */
  int block() {
    return (int) sum("^Block [Cc]hance: (\\d+)%");
  }

  /** Die Stufe hinter dem Namen, etwa 14 bei „Waystone (Tier 14)“, sonst 0. */
  int tier() {
    var match = TIER.matcher(baseLine);
    return match.find() ? Integer.parseInt(match.group(1)) : 0;
  }

  /** So oft kann man sich in der Karte dieses Waystones wiederbeleben, -1 wenn es nicht dasteht. */
  int revives() {
    return has("^Revives Available: \\d") ? (int) sum("^Revives Available: (\\d+)") : -1;
  }

  int attributes() {
    return attribute("Str") + attribute("Dex") + attribute("Int");
  }

  /** So viel gibt das Teil davon. name ist das Kürzel des Spiels: Str, Dex oder Int. */
  int attribute(String name) {
    int total = 0;
    for (String line : lines) {
      var match = ATTRIBUTE.matcher(line);
      if (match.find() && (match.group(2).startsWith("all") || match.group(2).contains(name))) total += Integer.parseInt(match.group(1));
    }
    return total;
  }

  private static final Pattern CHARM_LIMIT = Pattern.compile("^(Charm Slots: |Has |\\+)(\\d{1,3})( Charm Slots?)?(?: \\([^)]*\\))*$");

  /** Die Kopfzeile enthält die Summe bereits. Fehlende oder widersprüchliche Angaben bleiben unbekannt. */
  int charmLimit() {
    int total = -1;
    int base = -1;
    int extra = 0;
    for (String line : lines) {
      if (line.equals("Cannot use Charms")) return 0;
      var match = CHARM_LIMIT.matcher(line);
      if (!match.matches()) continue;
      int n = Integer.parseInt(match.group(2));
      if (match.group(1).equals("Charm Slots: ")) {
        if (total >= 0 && total != n) return -1;
        total = n;
      } else if (match.group(3) != null) {
        if (match.group(1).equals("+")) extra += n;
        else if (base >= 0 && base != n) return -1;
        else base = n;
      }
    }
    if (base >= 0 && total >= 0 && total != base + extra) return -1;
    return total >= 0 ? total : base >= 0 ? base + extra : -1;
  }

  /** Runic Ward, die Verteidigung, die es seit 1.0 zusätzlich gibt. */
  int ward() {
    return (int) sum("^Runic Ward: ([\\d,]+)");
  }

  int quality() {
    return (int) sum("^Quality: \\+(\\d+)%");
  }

  int sockets() {
    return lines.stream().filter(l -> l.startsWith("Sockets: ")).mapToInt(l -> (int) l.chars().filter(c -> c == 'S').count() - 1).findFirst().orElse(0);
  }

  /** Was die eingesetzten Runen geben, ohne den Vermerk dahinter. */
  List<String> runes() {
    return lines.stream().filter(l -> l.endsWith(" (rune)")).map(l -> l.replaceFirst(" \\(rune\\)$", "")).toList();
  }

  /** Ist es genau dasselbe Teil, vielleicht mit einer anderen Rune oder besserer Qualität? */
  boolean isSamePiece(Item other) {
    return !name.isEmpty() && name.equals(other.name) && baseLine.equals(other.baseLine) && rarity.equals(other.rarity) && charmLimit() == other.charmLimit() && own().equals(other.own()) && (!own().isEmpty() || text.equals(other.text));
  }

  /** Die Zeilen, die zum Teil selbst gehören: alles nach dem Item Level, was keine Rune ist. */
  private Set<String> own() {
    int start = 0;
    for (int i = 0; i < lines.size(); i++) if (lines.get(i).startsWith("Item Level: ")) start = i + 1;
    return start == 0 ? Set.of() : lines.subList(start, lines.size()).stream().filter(l -> l.matches(".*\\d.*") && !l.endsWith(" (rune)") && !l.startsWith("Quality: ")).collect(Collectors.toSet());
  }

  /** element ist Fire, Cold, Lightning oder Chaos. */
  int resistance(String element) {
    int total = 0;
    for (String line : lines) {
      var match = RESISTANCE.matcher(line);
      if (match.find() && (match.group(2).contains(element) || match.group(2).equals("all Elemental") && !element.equals("Chaos")))
        total += Integer.parseInt(match.group(1));
    }
    return total;
  }

  /** Wie viel Stärke, Geschick und Intelligenz man zum Tragen braucht, unter den Kürzeln des Spiels: Str, Dex, Int. */
  Map<String, Integer> needs() {
    var out = new LinkedHashMap<String, Integer>();
    for (String line : lines) if (line.startsWith("Requires")) NEED.matcher(line).results().forEach(m -> out.put(m.group(2), Integer.parseInt(m.group(1))));
    return out;
  }

  /** Ab welchem Level man es tragen kann. */
  int level() {
    return (int) sum("^Requires:? Level (\\d+)");
  }

  /** Die Zahl in „(Level 5)“ bei ungeschliffenen Gems. */
  int gemLevel() {
    return (int) sum("\\(Level (\\d+)\\)$");
  }

  /** PoB nennt die eingesetzten Runen einzeln. Eine einzelne Rune kann mehrere Werte geben. */
  boolean hasFreeSocket() {
    long installed = lines.stream().filter(s -> s.startsWith("Rune: ")).count();
    return installed > 0 ? installed < sockets() : sockets() > 0 && runes().isEmpty();
  }
}
