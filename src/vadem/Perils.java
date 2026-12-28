package vadem;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Was die Zeilen auf einem Waystone für den Spieler heißen: woran man in der Karte stirbt und was sie nur mühsamer macht. */
final class Perils {
  /** Eine übersetzte Zeile. element ist die Resistenz, die dagegen hilft, leer, wenn keine es tut. */
  record Peril(String text, boolean isDeadly, String element) {}

  private record Rule(Pattern pattern, boolean isDeadly, String text, String element) {}

  /** Zeilen, die nur Beute bringen oder den Waystone erklären. */
  private static final Pattern HARMLESS = Pattern.compile("^(?:Can be used|Waystones|Revives|Item |Rarity|Waystone|Monster (?:Rarity|Pack Size|Effectiveness|Level)|Magic Monsters|Rare Monsters:|\\(|\\+?\\d+% (?:increased|more|to) (?:number of|Waystones|Monster Pack Size|Magic|Rare|Monster Pack|Pack|Quantity|Rarity|Gold|Experience|amount)|Area contains|Map (?:has|contains)|Corrupted|Unidentified)");

  private final List<Rule> rules = new ArrayList<>();

  Perils(Path file) throws IOException {
    for (String line : Files.readAllLines(file)) {
      if (line.isBlank() || line.startsWith("#")) continue;
      // Im Muster selbst steht auch ein Strich, deshalb trennt nur einer mit Leerzeichen auf beiden Seiten.
      String[] parts = line.split(" \\| ");
      if (parts.length < 3 || !List.of("gefahr", "schwerer").contains(parts[1])) throw new IOException("kartenzeilen.txt nicht verstanden: " + line);
      rules.add(new Rule(Pattern.compile(parts[0]), parts[1].equals("gefahr"), parts[2], parts.length > 3 ? parts[3] : ""));
    }
  }

  /** Alle Zeilen, die Vadem versteht, gefährliche zuerst, jede Erklärung nur einmal. */
  List<Peril> of(Item waystone) {
    var out = new ArrayList<Peril>();
    for (String line : waystone.modLines()) for (var rule : rules) {
      var match = rule.pattern().matcher(line);
      if (!match.find()) continue;
      var peril = new Peril(match.groupCount() > 0 && match.group(1) != null ? rule.text().replace("$1", match.group(1)) : rule.text(), rule.isDeadly(), rule.element());
      if (!out.contains(peril)) out.add(peril);
      break;
    }
    out.sort((a, b) -> Boolean.compare(b.isDeadly(), a.isDeadly()));
    return out;
  }

  /** Zeilen, die vielleicht gefährlich sind und die Vadem nicht kennt. */
  List<String> unknown(Item waystone) {
    return waystone.modLines().stream().filter(l -> !HARMLESS.matcher(l).find() && rules.stream().noneMatch(r -> r.pattern().matcher(l).find())).toList();
  }
}
