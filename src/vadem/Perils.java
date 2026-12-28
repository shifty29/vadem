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

  /** Was eine Zeile höchstens nennt, wenn sie nur Beute oder mehr gewöhnliche Gegner bringt. */
  private static final String LOOT = "(?:Pack Size|Monster Packs?|Packs|Magic Monsters|Rare Monsters|(?:Item )?Rarity|(?:Item )?Quantity|Gold|Experience|Waystones?|Tablets|Shrines?|Strongbox(?:es)?|Essences?|Rare Chests?)";
  /**
   * Zeilen, die nur Beute bringen oder den Waystone erklären. Hier steht nur, was eindeutig ist. Alles andere nennt Vadem im Wortlaut,
   * denn aus „Area contains“ allein lässt sich nicht ablesen, ob das Neue harmlos ist.
   */
  private static final Pattern HARMLESS = Pattern.compile("^(?:Can be used|Waystones? |Waystone$|Revives|Item (?:Rarity|Quantity|Level)|Rarity|Monster (?:Rarity|Pack Size|Effectiveness|Level)|Magic Monsters:|Rare Monsters:|\\(|Corrupted$|Unidentified$"
      + "|(?:(?:Area|Map) (?:has|contains) )?\\+?\\d+%? (?:(?:increased|more|to|additional) )?(?:(?:number|amount) of )?(?:Monster )?" + LOOT + "\\b(?: (?:of (?:Items|Waystones|Tablets) )?(?:found|dropped)(?: in .*)?| gain| in (?:Map|Area|your Maps))?$"
      + "|(?:Area|Map) (?:has|contains) (?:an? |\\d+% increased chance to contain )(?:additional )?(?:Shrines?|Strongbox(?:es)?|Essences?)$)");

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
