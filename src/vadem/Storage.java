package vadem;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Der eigene Datenordner. Nur diese Klasse schreibt auf die Festplatte, und nur in diesen Ordner. Liegt er
 * beim Spiel, startet das Programm nicht.
 */
final class Storage {
  private static final Pattern GAME = Pattern.compile("path\\s*of\\s*exile", Pattern.CASE_INSENSITIVE);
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
    this.folder = real(folder.toAbsolutePath().normalize());
    if (isInGame(this.folder)) throw new IOException("Der Datenordner darf nicht beim Spiel liegen: " + this.folder);
    journal = this.folder.resolve("verlauf.txt");
    reports = this.folder.resolve("stimmt-nicht.txt");
    settingsFile = this.folder.resolve("einstellungen.txt");
    builds = this.folder.resolve("Builds");
    show = this.folder.resolve("zeigen");
    quit = this.folder.resolve("beenden");
    Files.createDirectories(builds);
    if (!builds.toRealPath().equals(builds)) throw new IOException("Der Ordner Builds ist nur ein Verweis: " + builds);
    lock = FileChannel.open(this.folder.resolve("laeuft.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE).tryLock();
    endLastLine();
    if (Files.exists(settingsFile))
      for (String line : read(settingsFile)) {
        int equals = line.indexOf('=');
        if (equals > 0) settings.put(line.substring(0, equals).strip(), line.substring(equals + 1).strip());
      }
  }

  /** Löst Verweise auf, auch wenn der Ordner selbst noch fehlt. So führt keiner davon unbemerkt ins Spiel. */
  private static Path real(Path folder) throws IOException {
    Path known = folder;
    while (!Files.exists(known) && known.getParent() != null) known = known.getParent();
    return known.toRealPath().resolve(known.relativize(folder));
  }

  /** Den Ordner des Spiels verrät sein Name oder, falls er anders heißt, die Logdatei darin. */
  private static boolean isInGame(Path folder) {
    for (Path at = folder; at != null; at = at.getParent())
      if (at.getFileName() != null && GAME.matcher(at.getFileName().toString()).find()
          || Files.exists(at.resolve("logs/Client.txt"))) return true;
    return false;
  }

  /** Liest auch beschädigte Dateien. Unlesbare Zeichen werden ersetzt, statt den Start zu verhindern. */
  private static List<String> read(Path file) throws IOException {
    return new String(Files.readAllBytes(file), StandardCharsets.UTF_8).lines().toList();
  }

  /** Falsch, wenn das Programm schon läuft. */
  boolean isFirst() {
    return lock != null;
  }

  /** Ein zweiter Start bittet das laufende Programm, sich wieder zu zeigen. */
  void askToShow() throws IOException {
    Files.write(show, List.of(), StandardOpenOption.CREATE, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS);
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
    for (String line : read(journal)) {
      String[] parts = line.split("\t", 2);
      if (parts.length == 2 && parts[0].length() == 19) entries.add(new Entry(parts[0], parts[1]));
    }
    return entries;
  }

  /** Brach das Speichern mitten in einer Zeile ab, beginnt der nächste Eintrag trotzdem auf einer neuen. */
  private void endLastLine() throws IOException {
    if (!Files.exists(journal) || Files.size(journal) == 0) return;
    byte[] all = Files.readAllBytes(journal);
    if (all[all.length - 1] != '\n') append(journal, List.of(""));
  }

  void append(List<Entry> entries) throws IOException {
    if (!entries.isEmpty()) append(journal, entries.stream().map(e -> e.time() + "\t" + e.text()).toList());
  }

  // ---------- Gemeldete Fehler ----------

  void report(String line) throws IOException {
    append(reports, List.of(line));
  }

  List<String> readReports() throws IOException {
    return Files.exists(reports) ? read(reports) : List.of();
  }

  private static void append(Path file, List<String> lines) throws IOException {
    Files.write(file, lines, StandardOpenOption.CREATE, StandardOpenOption.APPEND, LinkOption.NOFOLLOW_LINKS);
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

  /** Schreibt erst eine neue Datei und tauscht sie dann aus. So bleibt auch bei einem Absturz eine ganze übrig. */
  void set(String key, Object value) throws IOException {
    if (!value.toString().equals(settings.put(key, value.toString()))) saveSettings();
  }

  void remove(String key) throws IOException {
    if (settings.remove(key) != null) saveSettings();
  }

  /** Alles, was unter dem einen Namen gemerkt ist, gilt ab jetzt für den anderen. Was der andere schon hat, bleibt. */
  void rename(String from, String to, List<String> kinds) throws IOException {
    boolean changed = false;
    for (String kind : kinds) for (String key : List.copyOf(settings.keySet())) {
      if (!key.equals(kind + from) && !key.startsWith(kind + from + ".")) continue;
      settings.putIfAbsent(kind + to + key.substring(kind.length() + from.length()), settings.get(key));
      settings.remove(key);
      changed = true;
    }
    if (changed) saveSettings();
  }

  private void saveSettings() throws IOException {
    Path fresh = folder.resolve("einstellungen.neu");
    Files.write(fresh, settings.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue()).toList());
    Files.move(fresh, settingsFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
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
