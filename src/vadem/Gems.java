package vadem;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Alle Skill und Support Gems mit Namen und Stufe. Build-Dateien nennen nur deren Kennung. */
final class Gems {
  /** Name eines Gems, die Stufe, ab der ein Uncut Gem dafür reicht (0 heißt unbekannt), und dessen Art. */
  private record Gem(String name, int tier, String type) {}

  private final Map<String, Gem> gems = new HashMap<>();

  Gems(Path file) throws IOException {
    for (String line : Files.readAllLines(file)) {
      if (line.startsWith("#")) continue;
      String[] parts = line.split("\\|");
      if (parts.length == 4) gems.put(parts[0], new Gem(parts[1], Integer.parseInt(parts[2]), parts[3]));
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

  private static String key(String id) {
    return id.substring(id.lastIndexOf('/') + 1);
  }
}
