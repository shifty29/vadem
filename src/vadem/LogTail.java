package vadem;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** Liest neue, vollständige Zeilen einer wachsenden Datei. Öffnet sie nur zum Lesen. Vollständig ist eine Zeile erst mit dem Zeilenumbruch. */
final class LogTail {
  /** Was bisher in der Datei stand: nichts, ein Log von Path of Exile 2 oder eins ohne Gebiete, das Log des ersten Teils oder etwas ganz anderes. */
  enum Kind { EMPTY, LOG, FIRST_GAME, OTHER }

  private static final int MAX_CHUNK = 1 << 20;
  /** So viele Bytes vom Anfang und von der Lesestelle merkt sich Vadem, um eine ausgetauschte Datei zu erkennen. */
  private static final int SAMPLE = 256;
  private static final Pattern STAMP = Pattern.compile("^\\d{4}/\\d\\d/\\d\\d \\d\\d:\\d\\d:\\d\\d ");
  private static final int STAMP_LENGTH = 19;
  private final Path file;
  private long position;
  /** Mitten in einer Zeile, die länger als MAX_CHUNK ist. Sie fällt ganz weg, auch ihr Ende. */
  private boolean skipping;
  private byte[] head = {};
  private byte[] tail = {};
  /** Größe der Datei, als zuletzt alles gelesen war. Ist sie gleich, wartet höchstens eine angefangene Zeile. */
  private long seenSize = -1;
  private boolean replaced;
  private Kind kind = Kind.EMPTY;
  /** Zeitpunkt der letzten Zeile und alle Zeilen aus derselben Sekunde. */
  private String last = "";
  private final Set<String> atLast = new HashSet<>();
  /** Die Datei wurde kürzer. Bis zur ersten neueren Zeile ist alles schon bekannt. */
  private boolean again;
  /** Beim letzten Lesen war die Datei kürzer als davor. */
  private boolean cut;

  LogTail(Path file) {
    this.file = file;
  }

  /** Die nächsten neuen Zeilen. Eine leere Liste heißt, dass gerade nichts mehr kommt. */
  List<String> readNewLines() throws IOException {
    long size = Files.size(file);
    if (replaced) return List.of();
    cut = size < position;
    if (cut) {
      position = 0;
      skipping = false;
      head = tail = new byte[0];
      again = !last.isEmpty();
      seenSize = -1;
    } else if (!isSameFile()) {
      replaced = true;
      return List.of();
    }
    if (size == seenSize) return List.of();
    var lines = List.<String>of();
    for (long before = -1; lines.isEmpty() && position != before;) {
      before = position;
      lines = readChunk(size).stream().filter(l -> !isKnown(l)).toList();
    }
    if (lines.isEmpty()) seenSize = size;
    return lines;
  }

  /** Liegt inzwischen eine andere Datei an dieser Stelle? Dann liest dieser Leser nichts mehr, damit sich zwei Logs nicht vermischen. */
  boolean wasReplaced() {
    return replaced;
  }

  /** Dazwischen kann etwas fehlen, was Vadem nie gesehen hat. */
  boolean wasCut() {
    return cut;
  }

  /** Steht am Anfang und vor der Lesestelle noch, was dort schon stand? Das Spiel hängt nur an. */
  private boolean isSameFile() throws IOException {
    if (position == 0) return true;
    try (var in = Files.newInputStream(file)) {
      if (!Arrays.equals(head, in.readNBytes(head.length))) return false;
      long between = position - tail.length - head.length;
      int known = (int) Math.max(0, -between);
      in.skipNBytes(Math.max(0, between));
      return Arrays.equals(Arrays.copyOfRange(tail, known, tail.length), in.readNBytes(tail.length - known));
    }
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
    int start = 0;
    if (skipping || end == 0 && chunk.length == MAX_CHUNK) {
      while (start < end && chunk[start] != '\n') start++;
      if (start < end) start++;
      skipping = end == 0;
      if (skipping) end = start = chunk.length;
    }
    remember(chunk, end);
    position += end;
    // Nur \n trennt. Ein einzelnes \r mitten in einer Zeile macht daraus keine zweite.
    return Arrays.stream(new String(chunk, start, end - start, StandardCharsets.UTF_8).split("\n")).filter(l -> !l.isBlank())
        .map(l -> l.endsWith("\r") ? l.substring(0, l.length() - 1) : l).toList();
  }

  private void remember(byte[] chunk, int end) {
    if (head.length < SAMPLE) head = join(head, Arrays.copyOfRange(chunk, 0, Math.min(end, SAMPLE - head.length)));
    var both = join(tail, Arrays.copyOfRange(chunk, Math.max(0, end - SAMPLE), end));
    tail = Arrays.copyOfRange(both, Math.max(0, both.length - SAMPLE), both.length);
  }

  private static byte[] join(byte[] first, byte[] second) {
    var both = Arrays.copyOf(first, first.length + second.length);
    for (int i = 0; i < second.length; i++) both[first.length + i] = second[i];
    return both;
  }

  Kind kind() {
    return kind;
  }

  /** Merkt sich, wie weit gelesen ist. Fängt die Datei nach dem Kürzen von vorn an, zählt keine Zeile zweimal. */
  private boolean isKnown(String line) {
    if (!STAMP.matcher(line).find() || !line.startsWith(last) && !Entry.isTime(line.substring(0, STAMP_LENGTH))) {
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
