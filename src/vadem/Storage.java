package vadem;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

/**
 * Der eigene Datenordner. Nur diese Klasse schreibt auf die Festplatte, und nur in diesen Ordner. Liegt er
 * beim Spiel, startet das Programm nicht.
 */
final class Storage {
  private final Path folder;
  private final Path journal;
  private final Path reports;
  private final Path settingsFile;
  private final Path builds;
  private final Path show;
  private final Path quit;
  private final Map<String, String> settings = new TreeMap<>();
  private final FileLock lock;

  Storage(Path folder) throws IOException {
    this.folder = folder.toAbsolutePath().normalize();
    if (this.folder.toString().toLowerCase().contains("path of exile"))
      throw new IOException("Der Datenordner darf nicht beim Spiel liegen: " + this.folder);
    journal = this.folder.resolve("verlauf.txt");
    reports = this.folder.resolve("stimmt-nicht.txt");
    settingsFile = this.folder.resolve("einstellungen.txt");
    builds = this.folder.resolve("Builds");
    show = this.folder.resolve("zeigen");
    quit = this.folder.resolve("beenden");
    Files.createDirectories(builds);
    lock = FileChannel.open(this.folder.resolve("laeuft.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE).tryLock();
    if (Files.exists(settingsFile))
      for (String line : Files.readAllLines(settingsFile)) {
        int equals = line.indexOf('=');
        if (equals > 0) settings.put(line.substring(0, equals).strip(), line.substring(equals + 1).strip());
      }
  }

  /** Falsch, wenn das Programm schon läuft. */
  boolean isFirst() {
    return lock != null;
  }

  /** Ein zweiter Start bittet das laufende Programm, sich wieder zu zeigen. */
  void askToShow() throws IOException {
    Files.write(show, List.of(), StandardOpenOption.CREATE);
  }

  boolean wasAskedToShow() throws IOException {
    return Files.deleteIfExists(show);
  }

  /** Das Installationsprogramm legt diese Datei an, bevor es Dateien austauscht oder entfernt. */
  boolean wasAskedToQuit() throws IOException {
    return Files.deleteIfExists(quit);
  }

  Path folder() {
    return folder;
  }

  // ---------- Verlauf ----------

  List<Entry> readJournal() throws IOException {
    var entries = new ArrayList<Entry>();
    if (!Files.exists(journal)) return entries;
    for (String line : Files.readAllLines(journal)) {
      String[] parts = line.split("\t", 2);
      if (parts.length == 2 && parts[0].length() == 19) entries.add(new Entry(parts[0], parts[1]));
    }
    return entries;
  }

  void append(List<Entry> entries) throws IOException {
    if (!entries.isEmpty()) append(journal, entries.stream().map(e -> e.time() + "\t" + e.text()).toList());
  }

  // ---------- Gemeldete Fehler ----------

  void report(String line) throws IOException {
    append(reports, List.of(line));
  }

  List<String> readReports() throws IOException {
    return Files.exists(reports) ? Files.readAllLines(reports) : List.of();
  }

  private static void append(Path file, List<String> lines) throws IOException {
    Files.write(file, lines, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
  }

  // ---------- Einstellungen ----------

  String get(String key, String standard) {
    return settings.getOrDefault(key, standard);
  }

  int get(String key, int standard) {
    try {
      return Integer.parseInt(settings.getOrDefault(key, "" + standard));
    } catch (NumberFormatException e) {
      return standard;
    }
  }

  void set(String key, Object value) throws IOException {
    if (value.toString().equals(settings.put(key, value.toString()))) return;
    Files.write(settingsFile, settings.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue()).toList());
  }

  // ---------- Builds ----------

  /** Kopiert eine vom Spieler ausgewählte Build-Datei in den eigenen Ordner. */
  Path keepBuild(Path chosen) throws IOException {
    return Files.copy(chosen, builds.resolve(chosen.getFileName()), StandardCopyOption.REPLACE_EXISTING);
  }

  List<Path> builds() throws IOException {
    try (Stream<Path> files = Files.list(builds)) {
      return files.filter(f -> f.toString().toLowerCase().endsWith(".build")).sorted().toList();
    }
  }
}
