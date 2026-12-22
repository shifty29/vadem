package vadem;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Ein Build im offiziellen Format des Spiels (*.build). */
record Build(Path file, String name, String author, List<Entry> passives, List<Entry> skills, List<Entry> gear) {
  /** Ein Eintrag gilt von Level from bis Level to. */
  record Entry(String id, int from, int to, String text, List<Entry> supports) {
    boolean isFor(int level) {
      return level >= from && level <= to;
    }
  }

  private static final long MAX_SIZE = 5_000_000;

  static Build load(Path file) throws IOException {
    if (Files.size(file) > MAX_SIZE) throw new IllegalArgumentException("Zu groß für einen Build");
    if (!(Json.parse(Files.readString(file)) instanceof Map<?, ?> root))
      throw new IllegalArgumentException("Das ist kein Build");
    String name = text(root, "name");
    return new Build(file, name.isEmpty() ? file.getFileName().toString() : name, text(root, "author"),
        entries(root.get("passives"), "id"), entries(root.get("skills"), "id"),
        entries(root.get("inventory_slots"), "inventory_id"));
  }

  Set<String> planned(int level) {
    var ids = new HashSet<String>();
    for (var entry : passives) if (entry.isFor(level)) ids.add(entry.id());
    return ids;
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
