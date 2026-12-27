package vadem;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Alle Grundtypen der Ausrüstung und die Erklärungen zu allem anderen. */
final class Bases {
  /**
   * value ist der Wert ohne Zusätze, 0 wenn er nicht zum Vergleich taugt. speed sind Angriffe je Sekunde, hit der mittlere
   * Treffer mit körperlichem Schaden, other der mit Feuer, Kälte, Blitz und Chaos. Alle drei gibt es nur bei Waffen für Angriffe.
   */
  record Base(String place, String group, int level, String name, double value, double speed, double hit, double other) {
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
      bases.add(new Base(parts[0], parts[1], Integer.parseInt(parts[2]), parts[3], number(parts, 4), number(parts, 5), number(parts, 6), number(parts, 7)));
    }
    for (String line : Files.readAllLines(thingFile)) {
      if (line.isBlank() || line.startsWith("#")) continue;
      String[] parts = line.split("\\|", 6);
      things.add(new Thing(parts[0].strip(), parts[1].strip(), parts[2].strip(), parts[3].strip(), parts[4].strip(), parts.length > 5 ? parts[5].strip() : ""));
    }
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
    String line = " " + item.baseLine() + " ";
    return bases.stream().filter(b -> line.contains(" " + b.name() + " ")).max(Comparator.comparingInt(b -> b.name().length())).orElse(null);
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
