package vadem;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Alle Skill und Support Gems mit Namen und Stufe. Build-Dateien nennen nur deren Kennung. */
final class Gems {
  /** Name eines Gems, die Stufe, ab der ein Uncut Gem dafür reicht (0 heißt unbekannt), und dessen Art. */
  private record Gem(String name, int tier, String type, Needs needs) {}

  /** Was die erste Stufe eines Spirit Gems verlangt: Level, Attribute wie „21 Str“, so viel freien Spirit und eine Waffe wie „Martial Weapon“, leer, wenn jede geht. */
  record Needs(int level, String attributes, int spirit, String weapon) {}

  private final Map<String, Gem> gems = new HashMap<>();

  final SkillRules rules;

  Gems(Path file) throws IOException {
    rules = new SkillRules(file.resolveSibling("skillregeln.txt"));
    for (String line : Files.readAllLines(file)) {
      if (line.startsWith("#")) continue;
      String[] parts = line.split("\\|");
      var needs = parts.length >= 7 ? new Needs(Integer.parseInt(parts[4]), parts[5], Integer.parseInt(parts[6]), parts.length > 7 ? parts[7] : "") : null;
      if (parts.length == 4 || needs != null) gems.put(parts[0], new Gem(parts[1], Integer.parseInt(parts[2]), parts[3], needs));
    }
  }

  String name(String id) {
    var gem = gems.get(key(id));
    return gem != null ? gem.name() : key(id).replaceFirst("^(SkillGem|SupportGem)", "").replaceAll("(?<=[a-z])(?=[A-Z])", " ");
  }

  int tier(String id) {
    var gem = gems.get(key(id));
    return gem == null ? 0 : gem.tier();
  }

  /** Woraus man ihn macht: Skill, Support oder Spirit. */
  String type(String id) {
    var gem = gems.get(key(id));
    return gem == null ? "Skill" : gem.type();
  }

  /** Was die erste Stufe verlangt, oder null, wenn Vadem es nicht weiß. */
  Needs needs(String id) {
    var gem = gems.get(key(id));
    return gem == null ? null : gem.needs();
  }

  private static String key(String id) {
    return id.substring(id.lastIndexOf('/') + 1);
  }
}
