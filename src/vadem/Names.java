package vadem;

import java.awt.Color;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Findet Bosse, Gebiete, Personen, Questdinge und Schadensarten in einem Text, um sie farbig zu machen. */
final class Names {
  record Span(int from, int to, Color color, boolean bold) {}

  private static final Pattern DAMAGE = Pattern.compile("(?<fire>[Ff]euer)|(?<cold>Kälte|Eis)|(?<light>[Bb]litz)|(?<chaos>[Cc]haos|Gift)");
  private final Map<String, Color> colors = new HashMap<>();
  private final Pattern names;
  private final List<String> people = new ArrayList<>();

  /** Beinamen stehen in der Datei als eigener Eintrag nach einem Komma: "Gerung, the Brambleghast". */
  Names(Path file, Guide guide) throws IOException {
    for (var section : guide.sections()) if (section.isPlace() && !section.isAnyMap()) {
      colors.put(section.name(), Theme.ZONE);
      if (section.name().startsWith("The ")) colors.put(section.name().substring(4), Theme.ZONE);
    }
    for (String line : Files.readAllLines(file)) {
      if (line.isBlank() || line.startsWith("#")) continue;
      Color color = switch (line.substring(0, line.indexOf(':'))) {
        case "boss" -> Theme.BOSS;
        case "person" -> Theme.PERSON;
        default -> Theme.QUEST;
      };
      for (String name : line.substring(line.indexOf(':') + 1).split(",(?! (?:the|Song|Hand|Pontifex) )")) {
        colors.put(name.strip(), color);
        if (line.startsWith("person:")) people.add(name.strip());
      }
    }
    guide.atlas().bosses().forEach(name -> colors.put(name, Theme.BOSS));
    names = Pattern.compile(colors.keySet().stream().sorted(Comparator.comparingInt(String::length).reversed())
        .map(Pattern::quote).collect(Collectors.joining("|", "(?<![\\p{L}'])(?:", ")(?![\\p{L}])")));
  }

  /** Alle Personen der Story, wie sie in der Datei stehen, auch in anderen Fällen und mit Titel. */
  List<String> people() {
    return people;
  }

  List<Span> find(String text) {
    var spans = new ArrayList<Span>();
    var match = names.matcher(text);
    while (match.find()) spans.add(new Span(match.start(), match.end(), colors.get(match.group()), true));
    var damage = DAMAGE.matcher(text);
    while (damage.find()) {
      int from = damage.start();
      if (spans.stream().anyMatch(s -> s.from() <= from && from < s.to())) continue;
      Color color = damage.group("fire") != null ? Theme.FIRE : damage.group("cold") != null ? Theme.COLD
          : damage.group("light") != null ? Theme.LIGHTNING : Theme.CHAOS;
      spans.add(new Span(from, damage.end(), color, false));
    }
    return spans;
  }
}
