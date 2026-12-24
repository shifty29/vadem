package vadem;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Ein Build im offiziellen Format des Spiels (*.build). type ist die Klasse, link eine Seite dazu, beides leer, wenn es fehlt. */
record Build(Path file, String name, String author, String type, String description, String link, List<Entry> passives, List<Entry> skills, List<Entry> gear) {
  /** Ein Eintrag gilt von Level from bis Level to. */
  record Entry(String id, int from, int to, String text, List<Entry> supports) {
    boolean isFor(int level) {
      return level >= from && level <= to;
    }
  }

  private static final long MAX_SIZE = 5_000_000;
  private static final int MAX_LEVEL = 100;
  private static final Pattern PAGE = Pattern.compile("https://(?:www\\.)?([a-z0-9-]+(?:\\.[a-z0-9-]+)+)(?:/(?:[\\w./?=&#+~-]|%[0-9A-Fa-f]{2})*)?");

  static Build load(Path file) throws IOException {
    if (Files.size(file) > MAX_SIZE) throw new IllegalArgumentException("Zu groß für einen Build");
    if (!(Json.parse(Files.readString(file)) instanceof Map<?, ?> root))
      throw new IllegalArgumentException("Das ist kein Build");
    String name = text(root, "name");
    return new Build(file, name.isEmpty() ? file.getFileName().toString() : name, text(root, "author"),
        text(root, "ascendancy").replaceFirst("\\d.*$", ""), plain(text(root, "description")), page(text(root, "link")),
        entries(root.get("passives"), "id"), entries(root.get("skills"), "id"),
        entries(root.get("inventory_slots"), "inventory_id"));
  }

  /** Alles, was in einer fremden Datei keine gewöhnliche https-Adresse ist, zählt nicht als Link. */
  private static String page(String link) {
    return PAGE.matcher(link).matches() ? link : "";
  }

  /** Der Name der verlinkten Seite, zum Beispiel mobalytics.gg. */
  String site() {
    var match = PAGE.matcher(link);
    return match.matches() ? match.group(1) : "";
  }

  Set<String> planned(int level) {
    var ids = new HashSet<String>();
    for (var entry : passives) if (entry.isFor(level)) ids.add(entry.id());
    return ids;
  }

  /** Was sich an einem Skill ändert. Ein neuer Skill hat nur dazu, ein wegfallender nur weg. */
  record Change(String id, boolean isNew, boolean isGone, List<String> more, List<String> less) {}

  /** Der Unterschied zwischen den Skills auf zwei Leveln, in der Reihenfolge des Builds. */
  List<Change> changes(int before, int now) {
    var out = new ArrayList<Change>();
    for (String id : skills.stream().map(Entry::id).distinct().toList()) {
      var old = supports(id, before);
      var next = supports(id, now);
      boolean had = has(id, before);
      boolean has = has(id, now);
      var more = next.stream().filter(s -> !old.contains(s)).toList();
      var less = old.stream().filter(s -> !next.contains(s)).toList();
      if (had != has || has && !(more.isEmpty() && less.isEmpty())) out.add(new Change(id, has && !had, had && !has, more, less));
    }
    return out;
  }

  /** Das nächste Level, auf dem sich an den Skills etwas ändert, oder 0. */
  int nextChange(int level) {
    return skills.stream().flatMap(s -> Stream.concat(Stream.of(s), s.supports().stream())).flatMap(e -> Stream.of(e.from(), e.to() == Integer.MAX_VALUE ? 0 : e.to() + 1))
        .filter(l -> l > level && l <= MAX_LEVEL && !changes(level, l).isEmpty()).min(Integer::compare).orElse(0);
  }

  private boolean has(String id, int level) {
    return skills.stream().anyMatch(s -> s.id().equals(id) && s.isFor(level));
  }

  private List<String> supports(String id, int level) {
    return skills.stream().filter(s -> s.id().equals(id) && s.isFor(level)).flatMap(s -> s.supports().stream()).filter(s -> s.isFor(level)).map(Entry::id).distinct().toList();
  }

  private static List<Entry> entries(Object value, String key) {
    var out = new ArrayList<Entry>();
    if (!(value instanceof List<?> list)) return out;
    for (Object item : list) {
      if (item instanceof String id) out.add(new Entry(id, 0, Integer.MAX_VALUE, "", List.of()));
      if (!(item instanceof Map<?, ?> map) || text(map, key).isEmpty()) continue;
      int from = 0;
      int to = Integer.MAX_VALUE;
      if (map.get("level_interval") instanceof Double d) from = d.intValue();
      if (map.get("level_interval") instanceof List<?> range && !range.isEmpty()) {
        if (range.getFirst() instanceof Double d) from = d.intValue();
        if (range.size() > 1 && range.get(1) instanceof Double d) to = d.intValue();
      }
      String note = text(map, "additional_text");
      String unique = text(map, "unique_name");
      if (!unique.isEmpty()) note = unique + (note.isEmpty() ? "" : ": " + note);
      out.add(new Entry(text(map, key), from, to, plain(note), entries(map.get("support_skills"), "id")));
    }
    return out;
  }

  private static String text(Map<?, ?> map, String key) {
    return map.get(key) instanceof String s ? s.strip() : "";
  }

  /** Entfernt die Schrift- und Farbbefehle des Spiels wie <red>{Text}. */
  private static String plain(String text) {
    String before;
    do {
      before = text;
      text = text.replaceAll("<[^<>]+>\\{([^{}]*)}", "$1");
    } while (!text.equals(before));
    return text.strip();
  }
}
