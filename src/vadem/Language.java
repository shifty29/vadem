package vadem;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Übersetzt Meldungen des Spiels aus anderen Sprachen ins Englische. Alles dahinter kennt nur den englischen Wortlaut. */
final class Language {
  private record Rule(Pattern pattern, String english) {}

  private final List<Rule> rules = new ArrayList<>();
  private final Map<String, String> types = new HashMap<>();

  Language(Path file) throws IOException {
    for (String line : Files.readAllLines(file)) {
      int colon = line.indexOf(": ");
      int bar = line.indexOf(" | ");
      if (line.startsWith("#") || line.startsWith("==") || colon < 0 || bar < 0) continue;
      String left = line.substring(colon + 2, bar);
      String right = line.substring(bar + 3);
      if (line.startsWith("meldung")) rules.add(new Rule(Pattern.compile(left), right));
      else for (String name : right.split("; ")) types.put(name, left);
    }
  }

  /** Dieselbe Meldung auf Englisch. Ist sie das schon oder unbekannt, kommt sie unverändert zurück. */
  String english(String text) {
    for (var rule : rules) {
      var match = rule.pattern().matcher(text);
      if (!match.find()) continue;
      String out = match.replaceFirst(rule.english());
      return match.groupCount() < 2 ? out : out.replace("(" + match.group(2) + ")", "(" + types.getOrDefault(match.group(2), match.group(2)) + ")");
    }
    return text;
  }
}
