package vadem;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Ab welchem Level es beim Händler die nächste Stufe Flaschen, Waffen und Stiefel gibt. */
final class Tiers {
  private record Tier(int level, String name) {}

  private record Weapon(List<String> classes, String name, List<Tier> tiers) {}

  /** wanted ist die Resistenz in Prozent, die für den Endboss gut ist. */
  record Act(String smith, String mage, String resistance, int wanted) {}

  /** Womit sich eine Resistenz gezielt erhöhen lässt. */
  record Element(String key, String ring, int level, String percent, String rune, int runePercent) {}

  private final List<Element> elements = new ArrayList<>();
  private final List<Integer> supports = new ArrayList<>();
  private final List<Tier> flasks = new ArrayList<>();
  private final List<Tier> boots = new ArrayList<>();
  private final List<Weapon> weapons = new ArrayList<>();
  private final List<Act> acts = new ArrayList<>();
  /** Aufstiegsklasse zu Klasse, jede Klasse auch zu sich selbst. */
  private final Map<String, String> classes = new HashMap<>();

  Tiers(Path file) throws IOException {
    for (String line : Files.readAllLines(file)) {
      if (line.isBlank() || line.startsWith("#")) continue;
      String value = line.substring(line.indexOf(':') + 1).strip();
      String[] parts = value.split("\\s*\\|\\s*");
      switch (line.substring(0, line.indexOf(':'))) {
        case "flaschen" -> flasks.addAll(named(value));
        case "stiefel" -> boots.addAll(named(value));
        case "waffe" -> weapons.add(new Weapon(List.of(parts[0].split(", ")), parts[1],
            List.of(parts[2].split(" ")).stream().map(l -> new Tier(Integer.parseInt(l), "")).toList()));
        case "akt" -> acts.add(new Act(parts[1], parts[2], parts[3], Integer.parseInt(parts[4])));
        case "klasse" -> {
          for (String name : value.split("\\s*[|,]\\s*")) classes.put(name, parts[0]);
        }
        case "element" -> elements.add(new Element(parts[0], parts[1], Integer.parseInt(parts[2]), parts[3], parts[4], Integer.parseInt(parts[5])));
        case "support" -> List.of(value.split(" ")).forEach(l -> supports.add(Integer.parseInt(l)));
        default -> throw new IOException("stufen.txt nicht verstanden: " + line);
      }
    }
  }

  private static List<Tier> named(String value) {
    var out = new ArrayList<Tier>();
    for (String part : value.split(", ")) {
      int space = part.indexOf(' ');
      out.add(new Tier(Integer.parseInt(part.substring(0, space)), part.substring(space + 1)));
    }
    return out;
  }

  /** Die Klasse zu dem, was das Spiel beim Levelaufstieg nennt. Leer, wenn sie unbekannt ist. */
  String baseClass(String type) {
    return classes.getOrDefault(type, "");
  }

  Act act(int number) {
    return acts.get(Math.clamp(number, 1, acts.size()) - 1);
  }

  Element element(String key) {
    return elements.stream().filter(e -> e.key().equals(key)).findFirst().orElse(null);
  }

  /** Ab welchem Gebietslevel Support Gems dieser Stufe fallen. */
  int supportLevel(int tier) {
    return tier < 1 || tier > supports.size() ? 0 : supports.get(tier - 1);
  }

  List<String> weapons() {
    return weapons.stream().map(Weapon::name).toList();
  }

  /** Die übliche Waffe einer Klasse, leer wenn die Klasse unbekannt ist. */
  String usual(String type) {
    return weapons.stream().filter(w -> w.classes().contains(type)).map(Weapon::name).findFirst().orElse("");
  }

  private Weapon weapon(String name) {
    return weapons.stream().filter(w -> w.name().equals(name)).findFirst().orElse(null);
  }

  /** Was seit dem letzten Einkauf neu dazugekommen ist, leer wenn nichts. */
  List<String> news(String weaponName, int before, int now) {
    var out = new ArrayList<String>();
    var weapon = weapon(weaponName);
    if (weapon != null && weapon.tiers().stream().anyMatch(t -> t.level() > before && t.level() <= now)) out.add(weapon.name());
    for (var tier : flasks) if (tier.level() > before && tier.level() <= now) {
      out.add("Flaschen");
      break;
    }
    for (var tier : boots) if (tier.level() > before && tier.level() <= now) {
      out.add("Stiefel");
      break;
    }
    return out;
  }

  String flask(int level) {
    var now = best(flasks, level);
    var next = next(flasks, level);
    return now.name() + " Life und Mana Flask" + (now.level() > 1 ? " (ab Level " + now.level() + ")" : "")
        + (next == null ? "." : ". Nächste Stufe " + next.name() + " ab Level " + next.level() + ".");
  }

  String flaskName(int level) {
    return best(flasks, level).name();
  }

  /** Wie viele Stufen eine Flasche hinter der besten für dieses Level liegt. */
  int flasksBehind(String base, int level) {
    var now = flasks.stream().filter(t -> base.startsWith(t.name() + " ")).findFirst().orElse(null);
    return now == null ? 0 : flasks.indexOf(best(flasks, level)) - flasks.indexOf(now);
  }

  /** So viel Prozent Lauftempo können Stiefel auf diesem Level haben. */
  int bootSpeed(int level) {
    return Integer.parseInt(best(boots, level).name().replaceAll("\\D", ""));
  }

  String weapon(String name, int level) {
    var weapon = weapon(name);
    if (weapon == null) return "";
    var next = next(weapon.tiers(), level);
    return "Beste Stufe gerade die von Level " + best(weapon.tiers(), level).level()
        + (next == null ? "." : ", die nächste ab Level " + next.level() + ".");
  }

  String boots(int level) {
    var next = next(boots, level);
    return "Lauftempo ist das Wichtigste. Möglich sind gerade bis " + best(boots, level).name()
        + (next == null ? "." : ", ab Gegenstandslevel " + next.level() + " bis " + next.name() + ".");
  }

  private static Tier best(List<Tier> tiers, int level) {
    return tiers.stream().filter(t -> t.level() <= level).reduce((a, b) -> b).orElse(tiers.getFirst());
  }

  private static Tier next(List<Tier> tiers, int level) {
    return tiers.stream().filter(t -> t.level() > level).findFirst().orElse(null);
  }
}
