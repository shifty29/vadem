package vadem;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** Liest neue, vollständige Zeilen einer wachsenden Datei. Öffnet sie nur zum Lesen. */
final class LogTail {
  /** Was bisher in der Datei stand: nichts, ein Log von Path of Exile 2 oder eins ohne Gebiete, das Log des ersten Teils oder etwas ganz anderes. */
  enum Kind { EMPTY, LOG, FIRST_GAME, OTHER }

  private static final int MAX_CHUNK = 1 << 20;
  private static final Pattern STAMP = Pattern.compile("^\\d{4}/\\d\\d/\\d\\d \\d\\d:\\d\\d:\\d\\d ");
  private static final int STAMP_LENGTH = 19;
  private final Path file;
  private long position;
  private Kind kind = Kind.EMPTY;
  /** Zeitpunkt der letzten Zeile und alle Zeilen aus derselben Sekunde. */
  private String last = "";
  private final Set<String> atLast = new HashSet<>();
  /** Die Datei wurde kürzer. Bis zur ersten neueren Zeile ist alles schon bekannt. */
  private boolean again;

  LogTail(Path file) {
    this.file = file;
  }

  /** Die nächsten neuen Zeilen. Eine leere Liste heißt, dass gerade nichts mehr kommt. */
  List<String> readNewLines() throws IOException {
    long size = Files.size(file);
    if (size < position) {
      position = 0;
      again = !last.isEmpty();
    }
    var lines = List.<String>of();
    for (long before = -1; lines.isEmpty() && position != before;) {
      before = position;
      lines = readChunk(size).stream().filter(l -> !isKnown(l)).toList();
    }
    return lines;
  }

  private List<String> readChunk(long size) throws IOException {
    if (size == position) return List.of();
    byte[] chunk;
    try (var in = Files.newInputStream(file)) {
      in.skipNBytes(position);
      chunk = in.readNBytes((int) Math.min(size - position, MAX_CHUNK));
    }
    int end = chunk.length;
    while (end > 0 && chunk[end - 1] != '\n') end--;
    if (end == 0 && chunk.length == MAX_CHUNK) end = chunk.length;
    position += end;
    return new String(chunk, 0, end, StandardCharsets.UTF_8).lines().toList();
  }

  Kind kind() {
    return kind;
  }

  /** Merkt sich, wie weit gelesen ist. Fängt die Datei nach dem Kürzen von vorn an, zählt keine Zeile zweimal. */
  private boolean isKnown(String line) {
    if (!STAMP.matcher(line).find()) {
      if (kind == Kind.EMPTY && !line.isBlank()) kind = Kind.OTHER;
      return again;
    }
    sort(line);
    String time = line.substring(0, STAMP_LENGTH);
    int order = time.compareTo(last);
    if (again && (order < 0 || order == 0 && atLast.contains(line))) return true;
    if (order > 0) atLast.clear();
    if (order >= 0) {
      last = time;
      atLast.add(line);
    }
    if (order > 0) again = false;
    return false;
  }

  private void sort(String line) {
    int found = line.indexOf("Generating level");
    var area = found < 0 ? null : Progress.AREA.matcher(line.substring(found));
    if (area != null && area.find()) kind = Atlas.isFromFirstGame(area.group(2)) ? Kind.FIRST_GAME : Kind.LOG;
    else if (kind != Kind.FIRST_GAME) kind = Kind.LOG;
  }
}
