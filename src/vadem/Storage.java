package vadem;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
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
  private static final String BUILD = ".build";
  /** So oft versucht Vadem den Tausch noch einmal, und so viele Millisekunden wartet es dazwischen. */
  private static final int SWAPS = 5;
  private static final int SWAP_WAIT = 30;
  /** Mehrere Stufen eines Builds in einer Datei, wie viele Guides sie anbieten. */
  private static final String ZIP = ".zip";
  private static final String CLEAN = "# Ab hier schreibt Vadem keine Namen von Figuren auf.";
  private final Path folder;
  private final Path journal;
  private final Path reports;
  private final Path settingsFile;
  private final Path builds;
  private final Path show;
  private final Path quit;
  private final Path setup;
  private final Map<String, String> settings = new TreeMap<>();
  /** Zeilen des Verlaufs ohne brauchbaren Zeitpunkt oder ohne Text. */
  private final List<String> damaged = new ArrayList<>();
  private final FileLock lock;
  private static final String PENDING = "# Einlesen\t";
  private boolean pending;

  Storage(Path folder) throws IOException {
    this.folder = real(folder.toAbsolutePath().normalize());
    if (isInGame(this.folder)) throw new IOException("Der Datenordner darf nicht beim Spiel liegen: " + this.folder);
    journal = this.folder.resolve("verlauf.txt");
    reports = this.folder.resolve("stimmt-nicht.txt");
    settingsFile = this.folder.resolve("einstellungen.txt");
    builds = this.folder.resolve("Builds");
    show = this.folder.resolve("zeigen");
    quit = this.folder.resolve("beenden");
    setup = this.folder.resolve("Update/Vadem-Setup.exe");
    Files.createDirectories(builds);
    if (!builds.toRealPath().equals(builds)) throw new IOException("Der Ordner Builds ist nur ein Verweis: " + builds);
    lock = FileChannel.open(this.folder.resolve("laeuft.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE).tryLock();
    if (lock == null) return;
    if (Files.exists(settingsFile)) {
      var lines = read(settingsFile);
      if (!lines.isEmpty() && lines.getFirst().startsWith(PENDING)) {
        lines = recover(lines);
        replace(settingsFile, lines);
      }
      for (String line : lines) {
        int equals = line.indexOf('=');
        if (equals > 0) settings.put(line.substring(0, equals).strip(), line.substring(equals + 1).strip());
      }
    }
    endLastLine();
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

  /** Legt das geladene Installationsprogramm ab, damit Windows es starten kann. */
  Path keepSetup(byte[] program) throws IOException {
    Files.createDirectories(setup.getParent());
    if (!setup.getParent().toRealPath().equals(setup.getParent())) throw new IOException("Der Ordner Update ist nur ein Verweis: " + setup.getParent());
    Files.deleteIfExists(setup);
    return Files.write(setup, program, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS);
  }

  /** Räumt es beim nächsten Start weg. Läuft es da noch, geht das eben beim übernächsten. */
  void dropSetup() {
    try {
      Files.deleteIfExists(setup);
    } catch (IOException e) {
      // Es stört nicht, wenn es noch liegt.
    }
  }

  // ---------- Verlauf ----------

  /**
   * In der Reihenfolge, in der es geschah, auch wenn etwas später nachgetragen wurde. Bis Version 1.9 konnte ein
   * gekürztes Log noch einmal von vorn gezählt werden: Springt die Zeit zurück, fällt weg, was schon dasteht.
   */
  List<Entry> readJournal() throws IOException {
    damaged.clear();
    if (!Files.exists(journal)) return List.of();
    var known = new HashSet<Entry>();
    var out = new ArrayList<Entry>();
    String latest = "";
    boolean isBack = false;
    for (String line : read(journal)) {
      String[] parts = line.split("\t", 2);
      if (parts.length != 2 || !Entry.isTime(parts[0])) {
        if (!line.isBlank()) damaged.add(line);
        continue;
      }
      var entry = new Entry(parts[0], parts[1]);
      int order = entry.time().compareTo(latest);
      isBack = order < 0 || order == 0 && isBack;
      if (order > 0) latest = entry.time();
      if (known.add(entry) || !isBack) out.add(entry);
    }
    out.sort(Comparator.comparing(Entry::time));
    return out;
  }

  /** So viele Zeilen des Verlaufs ließen sich beim letzten Lesen nicht verwenden. */
  int damaged() {
    return damaged.size();
  }

  /** Brach das Speichern mitten in einer Zeile ab, beginnt der nächste Eintrag trotzdem auf einer neuen. */
  private void endLastLine() throws IOException {
    if (!Files.exists(journal) || Files.size(journal) == 0) return;
    byte[] all = Files.readAllBytes(journal);
    if (all[all.length - 1] != '\n') append(journal, List.of(""));
  }

  void append(List<Entry> entries) throws IOException {
    if (entries.isEmpty()) return;
    flushImport();
    append(journal, entries.stream().map(Storage::line).toList());
  }

  private static String line(Entry entry) {
    return entry.time() + "\t" + entry.text();
  }

  /** Schreibt den Verlauf neu, wenn er weniger enthalten soll als bisher. Zeilen, die sich nicht lesen ließen, kommen vorher in eine eigene Datei. */
  void replaceJournal(List<Entry> entries) throws IOException {
    flushImport();
    if (!damaged.isEmpty()) append(folder.resolve("verlauf-beschaedigt.txt"), damaged);
    damaged.clear();
    replace(journal, entries.stream().map(Storage::line).toList());
  }

  /** Schreibt erst eine neue Datei und tauscht sie dann aus. So bleibt auch bei einem Absturz eine ganze übrig. */
  private void replace(Path file, List<String> lines) throws IOException {
    Path fresh = folder.resolve(file.getFileName().toString().replace(".txt", ".neu"));
    Files.write(fresh, lines, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, LinkOption.NOFOLLOW_LINKS);
    swap(fresh, file);
  }

  /** Hält ein Virenscanner die alte Datei gerade fest, lehnt Windows den Tausch ab. Das dauert nur Augenblicke, deshalb ein paar kurze Versuche. */
  private static void swap(Path fresh, Path old) throws IOException {
    for (int left = SWAPS;; left--) try {
      Files.move(fresh, old, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
      return;
    } catch (FileSystemException e) {
      if (left == 0) throw e;
      try {
        Thread.sleep(SWAP_WAIT);
      } catch (InterruptedException stop) {
        Thread.currentThread().interrupt();
        throw e;
      }
    }
  }

  // ---------- Gemeldete Fehler ----------

  /** Vor der ersten Meldung ohne Namen steht, dass es ab hier keine mehr gibt. Was ältere Versionen schrieben, bleibt darüber stehen. */
  void report(String line) throws IOException {
    var lines = new ArrayList<String>();
    if (readReports().stream().noneMatch(l -> l.startsWith(CLEAN))) lines.add(CLEAN + (hasOldReports() ? " Die Zeilen darüber können Namen von Figuren enthalten. Sieh sie durch, bevor du die Datei weitergibst." : ""));
    lines.add(line);
    append(reports, lines);
  }

  /** Stehen Meldungen in der Datei, die noch Namen enthalten können? */
  boolean hasOldReports() throws IOException {
    var lines = readReports();
    return lines.stream().takeWhile(l -> !l.startsWith(CLEAN)).anyMatch(l -> !l.isBlank());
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

  List<String> keys() {
    return List.copyOf(settings.keySet());
  }

  void set(String key, Object value) throws IOException {
    change(Map.of(key, value.toString()));
  }

  /** Ändert mehrere Einstellungen auf einmal, null entfernt eine. */
  void change(Map<String, String> changes) throws IOException {
    change(changes, null);
  }

  private static List<String> lines(Map<String, String> values) {
    return values.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue()).toList();
  }

  void change(Map<String, String> changes, Entry entry) throws IOException {
    var next = new TreeMap<>(settings);
    changes.forEach((key, value) -> {
      if (value == null) next.remove(key);
      else next.put(key, value);
    });
    if (entry == null) {
      if (next.equals(settings)) return;
      replace(settingsFile, lines(next));
      pending = false;
    } else {
      saveImport(next, entry);
    }
    settings.clear();
    settings.putAll(next);
    if (pending) {
      try {
        flushImport();
      } catch (IOException ignored) {
        // Beide Stände sind gesichert. Vor einem Kürzen des Verlaufs muss das Aufräumen gelingen.
      }
    }
  }

  private void flushImport() throws IOException {
    if (!pending) return;
    replace(settingsFile, lines(settings));
    pending = false;
  }

  /** Erst die vollständige Zeile an genau dieser Stelle macht den vorbereiteten Stand gültig. */
  private void saveImport(Map<String, String> next, Entry entry) throws IOException {
    if (Files.exists(journal, LinkOption.NOFOLLOW_LINKS) && !Files.isRegularFile(journal, LinkOption.NOFOLLOW_LINKS))
      throw new IOException("Der Verlauf ist keine reguläre Datei.");
    Path fresh = folder.resolve("verlauf.neu");
    if (Files.isDirectory(fresh, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Die neue Verlaufsdatei ist gesperrt.");
    try {
      if (Files.exists(journal)) Files.copy(journal, fresh, StandardCopyOption.REPLACE_EXISTING);
      else Files.write(fresh, new byte[0], LinkOption.NOFOLLOW_LINKS, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
      long start = Files.size(fresh);
      append(fresh, List.of(line(entry)));
      var prepared = new ArrayList<String>();
      prepared.add(PENDING + start + "\t" + settings.size() + "\t" + line(entry));
      prepared.addAll(lines(settings));
      prepared.addAll(lines(next));
      replace(settingsFile, prepared);
      pending = true;
      swap(fresh, journal);
    } catch (IOException e) {
      try {
        Files.deleteIfExists(fresh);
        flushImport();
      } catch (IOException cleanup) {
        e.addSuppressed(cleanup);
      }
      throw e;
    }
  }

  private List<String> recover(List<String> lines) throws IOException {
    String[] header = lines.getFirst().substring(PENDING.length()).split("\t", 3);
    if (header.length != 3 || !header[0].matches("[0-9]{1,18}") || !header[1].matches("[0-9]{1,8}"))
      throw new IOException("Vorbereitung des Einlesens ist beschädigt.");
    int split = Integer.parseInt(header[1]) + 1;
    long start = Long.parseLong(header[0]);
    if (split > lines.size() || Files.exists(journal, LinkOption.NOFOLLOW_LINKS) && !Files.isRegularFile(journal, LinkOption.NOFOLLOW_LINKS))
      throw new IOException("Der Verlauf passt nicht zum unterbrochenen Einlesen.");
    byte[] data = Files.exists(journal) ? Files.readAllBytes(journal) : new byte[0];
    if (data.length == start) return lines.subList(1, split);
    if (data.length > start) {
      String tail = new String(data, (int) start, data.length - (int) start, StandardCharsets.UTF_8);
      if (tail.startsWith(header[2] + "\n") || tail.startsWith(header[2] + "\r\n")) return lines.subList(split, lines.size());
    }
    throw new IOException("Der Verlauf wurde während des Einlesens geändert.");
  }

  // ---------- Builds ----------

  /**
   * Kopiert eine vom Spieler ausgewählte Build-Datei in den eigenen Ordner. Viele Dateien heißen gleich, etwa
   * „Guide.build“. Liegt unter dem Namen schon eine andere, bekommt die neue eine Nummer, und keine geht verloren.
   */
  Path keepBuild(Path chosen) throws IOException {
    String name = chosen.getFileName().toString();
    String end = name.toLowerCase().endsWith(ZIP) ? ZIP : BUILD;
    if (!name.toLowerCase().endsWith(end)) name += end;
    String start = name.substring(0, name.length() - end.length());
    for (int number = 1;; number++) {
      Path target = builds.resolve(number == 1 ? name : start + " (" + number + ")" + end);
      if (!Files.exists(target, LinkOption.NOFOLLOW_LINKS)) return Files.copy(chosen, target);
      if (Arrays.equals(Files.readAllBytes(chosen), Files.readAllBytes(target))) return target;
    }
  }

  /** Die neue Fassung eines gespeicherten Builds ersetzt die alte und behält deren Dateinamen. Beide liegen schon im eigenen Ordner. */
  void replaceBuild(Path old, Path fresh) throws IOException {
    if (!old.getParent().equals(builds) || !fresh.getParent().equals(builds)) throw new IOException("Kein eigener Build: " + old);
    swap(fresh, old);
  }

  List<Path> builds() throws IOException {
    try (Stream<Path> files = Files.list(builds)) {
      return files.filter(f -> f.toString().toLowerCase().endsWith(BUILD) || f.toString().toLowerCase().endsWith(ZIP)).sorted().toList();
    }
  }
}
