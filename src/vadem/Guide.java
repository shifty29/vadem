package vadem;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Die Anleitung aus den Textdateien eines Ordners: Abschnitte in Reihenfolge der Story, darin die Schritte. */
record Guide(List<Section> sections, List<String> signals) {
  static final String HELP = "HILFE";
  static final String MANUAL = "HANDBUCH";
  static final String ENDGAME = "ENDGAME";

  enum Kind { STORY, LOHNT, KANN, LIGA }

  record Section(int index, String id, String name, Map<String, String> fields, List<Step> steps) {
    String get(String key) {
      return fields.getOrDefault(key, "");
    }

    boolean isTown() {
      return id.toLowerCase().endsWith("_town");
    }

    /** Nummer des Akts aus Kennungen wie G2_10_1, sonst 0. */
    int act() {
      return id.length() > 1 && id.charAt(0) == 'G' && Character.isDigit(id.charAt(1)) ? id.charAt(1) - '0' : 0;
    }

    int level() {
      return get("level").isEmpty() ? 0 : Integer.parseInt(get("level"));
    }

    /** Hilfe, Handbuch und Endgame gehören zu keinem Gebiet. */
    boolean isPlace() {
      return id.startsWith("G");
    }

    boolean hasStory() {
      return steps.stream().anyMatch(s -> s.kind() == Kind.STORY);
    }
  }

  record Step(Section section, Kind kind, String title, Map<String, String> fields) {
    String get(String key) {
      return fields.getOrDefault(key, "");
    }

    String key() {
      return section.id() + "/" + title;
    }

    boolean isStory() {
      return kind == Kind.STORY;
    }

    boolean isBonus() {
      return get("bonus").equals("ja");
    }

    @Override public boolean equals(Object other) {
      return other instanceof Step s && s.key().equals(key());
    }

    @Override public int hashCode() {
      return key().hashCode();
    }
  }

  List<Step> pages(String id) {
    return sections.stream().filter(s -> s.id().equals(id)).flatMap(s -> s.steps().stream()).toList();
  }

  /** Der heutige Schlüssel eines Schritts, auch wenn er beim Abhaken noch anders hieß (Feld „hiess“). */
  String currentKey(String key) {
    for (var section : sections) if (key.startsWith(section.id() + "/"))
      for (var step : section.steps()) if (key.equals(section.id() + "/" + step.get("hiess"))) return step.key();
    return key;
  }

  String nameOf(String id) {
    return sections.stream().filter(s -> s.id().equals(id)).map(Section::name).findFirst().orElse(id);
  }

  static List<Path> files(Path folder) throws IOException {
    try (var list = Files.list(folder)) {
      return list.filter(f -> f.getFileName().toString().endsWith(".txt")).sorted().toList();
    }
  }

  static Guide load(Path folder) throws IOException {
    var sections = new ArrayList<Section>();
    for (Path file : files(folder)) {
      Section section = null;
      Step step = null;
      int number = 0;
      for (String raw : Files.readAllLines(file)) {
        number++;
        String line = raw.strip();
        if (line.isEmpty() || line.startsWith("#")) continue;
        String where = file.getFileName() + ", Zeile " + number + ": ";
        if (line.startsWith("== ")) {
          String[] parts = split(line.substring(3), where);
          section = new Section(sections.size(), parts[0], parts[1], new LinkedHashMap<>(), new ArrayList<>());
          sections.add(section);
          step = null;
        } else if (line.startsWith("- ") && section != null) {
          String[] parts = split(line.substring(2), where);
          step = new Step(section, kind(parts[0], where), parts[1], new LinkedHashMap<>());
          section.steps().add(step);
        } else {
          int colon = line.indexOf(':');
          if (colon < 0) throw new IOException(where + "nicht verstanden");
          String key = line.substring(0, colon).strip();
          String value = line.substring(colon + 1).strip();
          if (step != null) step.fields().merge(key, value, (a, b) -> a + "\n" + b);
          else if (section != null) section.fields().put(key, value);
          else throw new IOException(where + "gehört zu keinem Gebiet");
        }
      }
    }
    return new Guide(sections, signals(sections));
  }

  /** Alle Sätze des Spiels, nach denen die Anleitung fragt. */
  private static List<String> signals(List<Section> sections) {
    var fields = new ArrayList<String>();
    for (var section : sections) {
      fields.add(section.get("wenn"));
      fields.add(section.get("zaehlt"));
      for (var step : section.steps()) fields.addAll(List.of(step.get("wenn"), step.get("fertig"), step.get("zaehler")));
    }
    return fields.stream().flatMap(f -> Stream.of(f.split("\\|\\||&&|->")))
        .map(s -> s.strip().replaceFirst("^(?:hier |in \\S+ )", "").replaceFirst("^\\d+x ", ""))
        .filter(s -> !s.isEmpty() && !s.startsWith("gebiet ")).distinct().toList();
  }

  private static String[] split(String text, String where) throws IOException {
    String[] parts = text.split("\\|", 2);
    if (parts.length < 2) throw new IOException(where + "hier fehlt ein |");
    return new String[] {parts[0].strip(), parts[1].strip()};
  }

  private static Kind kind(String name, String where) throws IOException {
    for (Kind kind : Kind.values()) if (kind.name().equals(name)) return kind;
    throw new IOException(where + "unbekannte Art " + name);
  }
}
