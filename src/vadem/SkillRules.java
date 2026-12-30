package vadem;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Typprüfung wie in PoB2 CalcTools.lua. Kein Schadensrechner. Nur die importierten, eingeschalteten Gems prüfen. */
final class SkillRules {
  private record Rule(List<String> weapons, List<Set<String>> parts, String needs, String excludes, String adds, String family) {}
  private final Map<String, Rule> rules = new HashMap<>();
  private final Map<String, double[]> hits = new HashMap<>();

  double multiplier(String skill, int level) {
    var values = hits.get(skill);
    return values != null && level > 0 && level <= values.length ? values[level - 1] : 0;
  }

  boolean has(String skill, String tag) {
    var rule = rules.get(skill);
    return rule != null && rule.parts.stream().anyMatch(part -> part.contains(tag));
  }

  SkillRules(Path file) throws IOException {
    if (!Files.isRegularFile(file)) return; // Auch ältere Datenpakete bleiben lesbar.
    var table = file.resolveSibling("treffer.txt");
    if (Files.isRegularFile(table)) for (String line : Files.readAllLines(table)) {
      if (line.isBlank() || line.startsWith("#")) continue;
      String[] c = line.split("\\|", 2);
      hits.put(c[0], java.util.Arrays.stream(c[1].split(",")).mapToDouble(Double::parseDouble).toArray());
    }
    for (String line : Files.readAllLines(file)) {
      if (line.isBlank() || line.startsWith("#")) continue;
      String[] c = line.split("\\|", -1);
      var parts = new ArrayList<Set<String>>();
      if (!c[2].isEmpty()) for (String part : c[2].split(";")) parts.add(Set.copyOf(List.of(part.split(","))));
      rules.put(c[0], new Rule(List.of(c[1].split(", ")), parts, c[3], c[4], c[5], c[6]));
    }
  }

  /** PoB schreibt Bedingungen in Postfixnotation. Mehrere verbleibende Ausdrücke sind Alternativen. */
  static boolean matches(String expression, Set<String> tags) {
    var stack = new ArrayDeque<Boolean>();
    for (String word : expression.split(",")) {
      switch (word) {
        case "NOT" -> stack.push(!stack.pop());
        case "OR", "AND" -> {
          boolean a = stack.pop(), b = stack.pop();
          stack.push(word.equals("OR") ? a || b : a && b);
        }
        default -> stack.push(tags.contains(word));
      }
    }
    return stack.contains(true);
  }

  /** Nur eindeutige Waffenbindungen. Sonderfälle wie Unarmed, Schild, Verwandlungen und zwei Waffen auslassen. */
  String requires(String skill) {
    Rule rule = rules.get(skill);
    if (rule == null || !rule.weapons.stream().allMatch(w -> w.matches("Crossbow|Bow|Quarterstaff|Spear|Dagger|Talisman|(One|Two) Hand (Mace|Sword)"))) return "";
    return String.join(" oder ", rule.weapons);
  }

  boolean conflicts(String skill, Collection<Bases.Base> weapons) {
    return !weapons.isEmpty() && !requires(skill).isEmpty()
        && weapons.stream().noneMatch(w -> rules.get(skill).weapons.contains(w.group()));
  }

  List<String> problems(String skill, List<String> supports) {
    var result = new ArrayList<String>();
    Rule active = rules.get(skill);
    if (active == null || active.parts.isEmpty()) return result;
    var family = new HashMap<String, String>();
    boolean complex = active.parts.stream().anyMatch(p -> p.contains("Minion") || p.contains("CreatesMinion"))
        || supports.stream().map(rules::get).anyMatch(s -> s == null || !s.adds.isEmpty());
    for (String name : supports) {
      Rule support = rules.get(name);
      if (support == null) continue;
      if (!support.family.isEmpty()) {
        String other = family.putIfAbsent(support.family, name);
        if (other != null) {
          result.add(name + " und " + other + " gehören zur selben Support-Familie. Prüfe mit G, welcher davon aktiv ist.");
          continue;
        }
      }
      // Munition und abgefeuerter Schuss sind eigene Effekte. Ein passender Teil genügt.
      if (!complex && active.parts.stream().noneMatch(part ->
          (support.needs.isEmpty() || matches(support.needs, part)) &&
          (support.excludes.isEmpty() || !matches(support.excludes, part))))
        result.add(name + " passt laut PoB zu keinem Teil dieses Skills. Prüfe mit G die Verknüpfung.");
    }
    return result;
  }

  List<String> tactics(Map<String, List<String>> skills) {
    var tips = new ArrayList<String>();
    var rounds = skills.getOrDefault("Armour Piercing Rounds", List.of());
    if (rounds.contains("Multishot I"))
      tips.add("Multishot I gibt mehr Projektile, senkt aber Tempo und Schaden je Treffer. Teste am Einzelziel dieselben Runden einmal ohne diesen Support. Vergleiche mit G und achte darauf, wie viele Bolzen treffen.");
    if (rounds.contains("Armour Explosion"))
      tips.add("Armour Explosion löst erst beim vollständigen Rüstungsbruch aus. Achte beim Boss auf Fully Broken Armour. Weitere Treffer lösen nicht jedes Mal eine Explosion aus.");
    if (skills.containsKey("Fragmentation Rounds") && skills.containsKey("Armour Piercing Rounds"))
      tips.add("Fragmentation Rounds brauchen für die Eissplitter einen eingefrorenen Gegner. Rüstungsbruch allein löst sie nicht aus.");
    return tips;
  }
}
