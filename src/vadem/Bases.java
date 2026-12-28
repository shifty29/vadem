package vadem;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Alle Grundtypen der Ausrüstung und die Erklärungen zu allem anderen. */
final class Bases {
  /**
   * value ist der Wert ohne Zusätze, 0 wenn er nicht zum Vergleich taugt. speed sind Angriffe je Sekunde, hit der mittlere
   * Treffer mit körperlichem Schaden, other der mit Feuer, Kälte, Blitz und Chaos. Alle drei gibt es nur bei Waffen für Angriffe.
   * needs sagt, wie viel Str, Dex und Int man zum Tragen braucht.
   */
  record Base(String place, String group, int level, String name, double value, double speed, double hit, double other, Map<String, Integer> needs) {
    /** Die Waffenart, wie Skills sie nennen, zum Beispiel Mace für eine wie für zwei Hände. Leer bei allem, was keine Waffe ist. */
    String kind() {
      return !place.equals("waffe") ? "" : group.replaceFirst("^(?:One|Two) Hand ", "");
    }
  }

  /** now sagt, was man in der Kampagne damit tut, maps, was sich nach der Kampagne daran ändert, oft leer. */
  record Thing(String name, String icon, String does, String now, String never, String maps) {}

  private final List<Base> bases = new ArrayList<>();
  private final List<Thing> things = new ArrayList<>();

  Bases(Path baseFile, Path thingFile) throws IOException {
    for (String line : Files.readAllLines(baseFile)) {
      if (line.isBlank() || line.startsWith("#")) continue;
      String[] parts = line.split("\\|");
      var needs = needs(parts[parts.length - 1]);
      if (!needs.isEmpty()) parts = Arrays.copyOf(parts, parts.length - 1);
      bases.add(new Base(parts[0], parts[1], Integer.parseInt(parts[2]), parts[3], number(parts, 4), number(parts, 5), number(parts, 6), number(parts, 7), needs));
    }
    for (String line : Files.readAllLines(thingFile)) {
      if (line.isBlank() || line.startsWith("#")) continue;
      String[] parts = line.split("\\|", 6);
      things.add(new Thing(parts[0].strip(), parts[1].strip(), parts[2].strip(), parts[3].strip(), parts[4].strip(), parts.length > 5 ? parts[5].strip() : ""));
    }
  }

  /** Die letzte Spalte, wenn der Grundtyp Attribute verlangt: Str 16, Dex 16. */
  private static Map<String, Integer> needs(String text) {
    var out = new LinkedHashMap<String, Integer>();
    if (text.matches("(?:(?:Str|Dex|Int) \\d+(?:, )?)+")) for (String part : text.split(", ")) out.put(part.substring(0, 3), Integer.parseInt(part.substring(4)));
    return out;
  }

  private static double number(String[] parts, int at) {
    return at >= parts.length || parts[at].equals("-") ? 0 : Double.parseDouble(parts[at]);
  }

  List<Thing> things() {
    return things;
  }

  List<Base> all() {
    return bases;
  }

  /** Der Grundtyp eines Gegenstands, oder null wenn es keine Ausrüstung ist. */
  Base of(Item item) {
    if (List.of("Currency", "Gem", "Quest").contains(item.rarity()) || item.itemClass().contains("Quest")) return null;
    // Magische Teile heißen „Heavy Crown Mace of the Bear“. Heavy ist ein Zusatz, trotzdem steckt darin auch ein Helm namens Heavy Crown.
    // Deshalb zählt erst die Art, die das Spiel darüber schreibt, dann der Name, der weiter hinten endet, dann der längere.
    String line = " " + item.baseLine() + " ";
    int end = line.indexOf(" of ");
    var found = named(line);
    var front = end < 0 ? found : named(line.substring(0, end + 1));
    String kind = kind(item.itemClass());
    return (front.isEmpty() ? found : front).stream().max(Comparator.comparing((Base b) -> !kind.isEmpty() && b.group().startsWith(kind))
        .thenComparingInt(b -> line.lastIndexOf(" " + b.name() + " ") + b.name().length()).thenComparingInt(b -> b.name().length())).orElse(null);
  }

  private List<Base> named(String line) {
    return bases.stream().filter(b -> line.contains(" " + b.name() + " ")).toList();
  }

  /** Aus „Two Hand Maces“ wird „Two Hand Mace“, so heißt die Art in den Spieldaten. */
  private static String kind(String itemClass) {
    return switch (itemClass) {
      case "Staves" -> "Staff";
      case "Quarterstaves" -> "Quarterstaff";
      case "Foci" -> "Focus";
      case "Bucklers" -> "Shield";
      case "Gloves", "Boots" -> itemClass;
      default -> itemClass.endsWith("Flasks") ? "Flask" : itemClass.replaceFirst("s$", "");
    };
  }

  /** Wie viel Str, Dex und Int man zum Tragen braucht. Aus Path of Building steht das nicht am Teil, dann gilt der Grundtyp. */
  Map<String, Integer> needs(Item item) {
    if (!item.needs().isEmpty()) return item.needs();
    var base = of(item);
    if (base == null || item.text().contains("Item Class: ")) return Map.of();
    double share = 1 - item.total("^(\\d+)% reduced Attribute Requirements") / 100;
    var out = new LinkedHashMap<String, Integer>();
    base.needs().forEach((name, amount) -> out.put(name, (int) (amount * share)));
    return out;
  }

  /** Die Erklärung zu einem anderen Gegenstand, oder null. Fertige Gems heißen manchmal wie etwas anderes. */
  Thing thing(Item item) {
    if (item.rarity().equals("Gem")) return null;
    String name = item.name() + " " + item.baseLine();
    return things.stream().filter(t -> name.contains(t.name())).max(Comparator.comparingInt(t -> t.name().length())).orElse(null);
  }

  /** Der beste gewöhnliche Grundtyp derselben Art, den man auf diesem Level tragen kann, oder null. */
  Base best(Base like, int level) {
    return bases.stream().filter(b -> b.group().equals(like.group()) && b.value() > 0 && b.level() <= level).max(Comparator.comparingDouble(Base::value)).orElse(null);
  }
}
