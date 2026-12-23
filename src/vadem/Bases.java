package vadem;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Alle Grundtypen der Ausrüstung und die Erklärungen zu allem anderen. */
final class Bases {
  /** value ist der Wert ohne Zusätze, 0 wenn er nicht zum Vergleich taugt. speed und hit sind Angriffe je Sekunde und mittlerer Treffer, nur bei Waffen für Angriffe. */
  record Base(String place, String group, int level, String name, double value, double speed, double hit) {}

  record Thing(String name, String icon, String does, String now, String never) {}

  private final List<Base> bases = new ArrayList<>();
  private final List<Thing> things = new ArrayList<>();

  Bases(Path baseFile, Path thingFile) throws IOException {
    for (String line : Files.readAllLines(baseFile)) {
      if (line.isBlank() || line.startsWith("#")) continue;
      String[] parts = line.split("\\|");
      bases.add(new Base(parts[0], parts[1], Integer.parseInt(parts[2]), parts[3], parts[4].equals("-") ? 0 : Double.parseDouble(parts[4]), parts.length > 5 ? Double.parseDouble(parts[5]) : 0, parts.length > 6 ? Double.parseDouble(parts[6]) : 0));
    }
    for (String line : Files.readAllLines(thingFile)) {
      if (line.isBlank() || line.startsWith("#")) continue;
      String[] parts = line.split("\\|", 5);
      things.add(new Thing(parts[0].strip(), parts[1].strip(), parts[2].strip(), parts[3].strip(), parts[4].strip()));
    }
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
