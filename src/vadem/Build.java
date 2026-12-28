package vadem;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipInputStream;

/** Ein Build im offiziellen Format des Spiels (*.build). type ist die Klasse, link eine Seite dazu, beides leer, wenn es fehlt. stages ist null, wenn er aus einer einzigen Stufe besteht. */
record Build(Path file, String name, String author, String type, String description, String link, List<Entry> passives, List<Entry> skills, List<Entry> gear, Stages stages) {
  /** Ein Eintrag gilt von Level from bis Level to. set ist der Waffensatz, für den ein Punkt im Passivbaum gilt, 0 heißt für alle. */
  record Entry(String id, int from, int to, String text, int set, List<Entry> supports) {
    boolean isFor(int level) {
      return level >= from && level <= to;
    }
  }

  private static final long MAX_SIZE = 5_000_000;
  static final int MAX_LEVEL = 100;
  /** Mehr Stufen hat kein Guide, und zusammen bleiben sie so klein wie eine sehr große Datei. */
  private static final int MAX_STAGES = 40;
  private static final Pattern PAGE = Pattern.compile("https://(?:www\\.)?([a-z0-9-]+(?:\\.[a-z0-9-]+)+)(?:/(?:[\\w./?=&#+~-]|%[0-9A-Fa-f]{2})*)?");

  /** In einem ZIP liegen Builds, die nicht zusammengehören. Die Nachricht sagt, welche. */
  static final class Mixed extends IllegalArgumentException {
    private static final long serialVersionUID = 1;

    Mixed(String what) {
      super(what);
    }
  }

  static Build load(Path file) throws IOException {
    if (Files.size(file) > MAX_SIZE) throw new IllegalArgumentException("Zu groß für einen Build");
    byte[] bytes = Files.readAllBytes(file);
    if (bytes.length < 4 || bytes[0] != 'P' || bytes[1] != 'K') return parse(file, file.getFileName().toString(), new String(bytes, StandardCharsets.UTF_8));
    var parts = unpack(file, bytes, new ArrayList<>());
    if (parts.isEmpty()) throw new IllegalArgumentException("In diesem ZIP liegt kein Build");
    var clash = Stages.clash(parts);
    if (!clash.isEmpty()) throw new Mixed(clash);
    return parts.size() == 1 ? parts.getFirst() : Stages.of(parts).merged(file, "", null);
  }

  /** Die Build-Dateien in einem ZIP, die sich nicht lesen lassen. Leer bei einer einzelnen Datei. */
  static List<String> broken(Path file) throws IOException {
    var out = new ArrayList<String>();
    byte[] bytes = Files.readAllBytes(file);
    if (bytes.length > 1 && bytes[0] == 'P' && bytes[1] == 'K') unpack(file, bytes, out);
    return out;
  }

  /** Liest alle Build-Dateien aus einem ZIP, nur im Speicher. Was darin sonst noch liegt, zählt nicht, und was sich nicht lesen lässt, steht danach in broken. */
  private static List<Build> unpack(Path file, byte[] bytes, List<String> broken) throws IOException {
    var out = new ArrayList<Build>();
    int left = (int) MAX_SIZE;
    try (var zip = new ZipInputStream(new ByteArrayInputStream(bytes), StandardCharsets.ISO_8859_1)) {
      for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
        String name = entry.getName().substring(Math.max(entry.getName().lastIndexOf('/'), entry.getName().lastIndexOf('\\')) + 1);
        if (entry.isDirectory() || !name.toLowerCase().endsWith(".build")) continue;
        byte[] part = zip.readNBytes(left + 1);
        left -= part.length;
        if (left < 0 || out.size() == MAX_STAGES) throw new IllegalArgumentException("Zu groß für einen Build");
        try {
          name = name.substring(0, name.length() - ".build".length());
          var build = parse(file, name, new String(part, StandardCharsets.UTF_8));
          out.add(Stages.isStage(build) || Stages.from(name) == 0 ? build : build.named(name));
        } catch (IllegalArgumentException e) {
          // Eine kaputte Stufe nimmt den anderen nichts.
          broken.add(name);
        }
      }
    }
    return out;
  }

  private Build named(String other) {
    return new Build(file, other, author, type, description, link, passives, skills, gear, stages);
  }

  private static Build parse(Path file, String fallback, String json) {
    if (!(Json.parse(json) instanceof Map<?, ?> root))
      throw new IllegalArgumentException("Das ist kein Build");
    String name = text(root, "name");
    return new Build(file, name.isEmpty() ? fallback : name, text(root, "author"),
        text(root, "ascendancy").replaceFirst("\\d.*$", ""), plain(text(root, "description")), page(text(root, "link")),
        entries(root.get("passives"), "id"), entries(root.get("skills"), "id"),
        entries(root.get("inventory_slots"), "inventory_id"), null);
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

  /** Der Waffensatz, für den der Build diesen Punkt auf diesem Level vorsieht. 0, wenn er für alle gilt oder in mehreren steht. */
  int setOf(String id, int level) {
    var sets = passives.stream().filter(e -> e.id().equals(id) && e.isFor(level)).map(Entry::set).distinct().toList();
    return sets.size() == 1 ? sets.getFirst() : 0;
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
      if (item instanceof String id) out.add(new Entry(id, 0, Integer.MAX_VALUE, "", 0, List.of()));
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
      out.add(new Entry(text(map, key), from, to, plain(note), map.get("weapon_set") instanceof Double d && d > 0 ? d.intValue() : 0, entries(map.get("support_skills"), "id")));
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
