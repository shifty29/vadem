package vadem;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Liest neue, vollständige Zeilen einer wachsenden Datei. Öffnet sie nur zum Lesen. */
final class LogTail {
  private static final int MAX_CHUNK = 1 << 20;
  private final Path file;
  private long position;

  LogTail(Path file) {
    this.file = file;
  }

  List<String> readNewLines() throws IOException {
    long size = Files.size(file);
    if (size < position) position = 0;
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
}
