package vadem;

import java.awt.EventQueue;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Liest das Log und weiß daraus, welcher Charakter gerade spielt und wie weit er ist. Was der Spieler selbst abhakt,
 * kommt dazu. Alles, was zählt, steht auch im eigenen Verlauf, falls das Spiel sein Log leert.
 */
final class Session {
  /** Ein so großes Log liest ein eigener Thread. Sonst stünde das Fenster beim Start sekundenlang still. */
  private static final long LARGE_LOG = 20_000_000;
  /** So viele Takte liegen zwischen zwei Versuchen, ein vorhandenes Log zu öffnen, das sind 5 Sekunden. */
  private static final int RETRY = 20;
  /** So viele Takte liegen zwischen zwei Suchen, solange die Logdatei fehlt, das sind 20 Sekunden. */
  private static final int SEARCH = 80;

  private record Reading(Roster roster, LogTail log, List<Entry> fresh) {}

  private final Guide guide;
  private final Storage storage;
  private final Settings settings;
  private final Messages messages;
  private final Consumer<Boolean> onFocus;
  private final Runnable onRead;
  private Path file;
  private LogTail log;
  private Roster roster;
  private boolean reading;
  private int ticks;

  /** Ohne Datei wird das Log gesucht. onFocus erfährt, ob das Spiel vorn ist, onRead, wann ein großes Log fertig gelesen ist. */
  Session(Guide guide, Storage storage, Settings settings, Messages messages, Path file, Consumer<Boolean> onFocus, Runnable onRead) {
    this.guide = guide;
    this.storage = storage;
    this.settings = settings;
    this.messages = messages;
    this.onFocus = onFocus;
    this.onRead = onRead;
    this.file = file != null ? file : find();
    roster = new Roster(guide);
    if (settings.isAgreed()) replay();
  }

  Path logFile() {
    return file;
  }

  Roster roster() {
    return roster;
  }

  Hero hero() {
    return roster.current();
  }

  boolean isReading() {
    return reading;
  }

  /** Der Spieler hat die Logdatei selbst ausgewählt. */
  void use(Path chosen) {
    file = chosen;
    settings.set("logdatei", chosen);
  }

  private Path find() {
    try {
      Path saved = Path.of(settings.get("logdatei", ""));
      if (Files.isRegularFile(saved)) return saved;
    } catch (InvalidPathException e) {
      messages.problem("Der gemerkte Ort der Logdatei ist unbrauchbar.");
    }
    return GameLog.find();
  }

  /** Viermal in der Sekunde: liest Neues oder versucht wieder, das Log zu finden. Meldet, ob sich etwas geändert hat. */
  boolean tick() throws IOException {
    boolean changed = log != null && readLog();
    ticks++;
    if (file == null && ticks % SEARCH == 0) file = find();
    if (ticks % RETRY != 0 || log != null || file == null || !settings.isAgreed() || reading) return changed;
    replay();
    return true;
  }

  // ---------- Alles einlesen ----------

  /** Baut den Stand neu auf. Fehlt das Log, gilt das Gemerkte, und {@link #tick} versucht es wieder. */
  void replay() {
    roster = new Roster(guide);
    log = null;
    Path from = file;
    try {
      var saved = storage.readJournal();
      saved.forEach(roster::accept);
      if (from == null) return;
      if (Files.size(from) < LARGE_LOG) {
        take(read(saved, from));
        return;
      }
      reading = true;
      Thread.ofPlatform().daemon().name("Log").start(() -> {
        Reading result = null;
        String trouble = "";
        try {
          result = read(saved, from);
        } catch (IOException | RuntimeException e) {
          trouble = e.getMessage();
        }
        var done = result;
        String message = trouble;
        EventQueue.invokeLater(() -> finish(from, done, message));
      });
    } catch (IOException e) {
      messages.problem(unreadable(e));
    }
  }

  private void finish(Path from, Reading result, String trouble) {
    reading = false;
    if (!from.equals(file)) return;
    try {
      if (result != null) take(result);
      else messages.problem(unreadable(trouble));
    } catch (IOException e) {
      messages.notSaved(e);
    }
    onRead.run();
  }

  private void take(Reading result) throws IOException {
    roster = result.roster();
    log = result.log();
    messages.problem("");
    storage.append(result.fresh());
    // Stieg ein neuer Charakter auf, während Vadem aus war, gehört ihm, was noch ohne Namen gemerkt ist.
    if (!roster.onlyName().isEmpty()) storage.rename("", roster.onlyName(), Belongings.KINDS);
  }

  static String unreadable(Exception e) {
    return unreadable(e.getMessage());
  }

  private static String unreadable(String reason) {
    return "Das Log lässt sich gerade nicht lesen: " + reason;
  }

  /**
   * Erst Gemerktes aus der Zeit vor dem Log, dann das Log selbst und dazwischen, nach Zeit einsortiert, die
   * eigenen Einträge. So bleibt alles erhalten, auch wenn das Spiel sein Log leert.
   */
  private Reading read(List<Entry> saved, Path from) throws IOException {
    var roster = new Roster(guide);
    var log = new LogTail(from);
    var own = new ArrayDeque<Entry>();
    var fresh = new ArrayList<Entry>();
    String lastSaved = "";
    String logStart = "";
    for (var entry : saved) if (!entry.isOwn()) lastSaved = entry.time();
    for (var lines = log.readNewLines(); !lines.isEmpty(); lines = log.readNewLines())
      for (String line : lines) {
        if (logStart.isEmpty() && line.matches("\\d{4}/.*") && line.length() > 19) {
          logStart = line.substring(0, 19);
          for (var entry : saved) if (entry.time().compareTo(logStart) < 0) roster.accept(entry);
          else if (entry.isOwn()) own.add(entry);
        }
        var entry = Entry.fromLog(line);
        if (entry == null) continue;
        while (!own.isEmpty() && own.peek().time().compareTo(entry.time()) < 0) roster.accept(own.remove());
        if (roster.accept(entry) && entry.time().compareTo(lastSaved) > 0) fresh.add(entry);
      }
    if (logStart.isEmpty()) saved.forEach(roster::accept);
    own.forEach(roster::accept);
    return new Reading(roster, log, fresh);
  }

  // ---------- Neues einlesen ----------

  private boolean readLog() throws IOException {
    var fresh = new ArrayList<Entry>();
    boolean changed = false;
    for (var lines = log.readNewLines(); !lines.isEmpty(); lines = log.readNewLines()) {
      changed |= !messages.problem().isEmpty();
      messages.problem("");
      for (String line : lines) {
        changed |= readFocus(line);
        var entry = Entry.fromLog(line);
        boolean nameless = hero().name().isEmpty();
        if (entry == null || !roster.accept(entry)) continue;
        fresh.add(entry);
        if (nameless && Progress.LEVEL.matcher(entry.text()).find() && !hero().name().isEmpty()) storage.rename("", hero().name(), Belongings.KINDS);
      }
    }
    storage.append(fresh);
    return changed || !fresh.isEmpty();
  }

  /** Das Spiel meldet selbst, ob es vorn ist. */
  private boolean readFocus(String line) {
    boolean gained = line.contains("[WINDOW] Gained focus");
    boolean lost = line.contains("[WINDOW] Lost focus") || line.contains("] Closing game gracefully");
    if (gained || lost) onFocus.accept(gained);
    return gained || lost;
  }

  // ---------- Eigene Einträge ----------

  /** Merkt sich einen eigenen Eintrag und wendet ihn an. */
  void remember(String command) {
    var entry = new Entry(LocalDateTime.now().format(Hero.TIME), "!" + command);
    try {
      storage.append(List.of(entry));
      roster.accept(entry);
    } catch (IOException e) {
      messages.notSaved(e);
    }
  }

  /** Schreibt auf, was an einem Schritt nicht stimmt, und was dabei gerade los war. */
  void report(Guide.Step step, String reason) {
    var hero = hero();
    var progress = hero.progress();
    try {
      storage.report(String.join(" | ", LocalDateTime.now().format(Hero.TIME), reason, step.key(),
          "Charakter " + hero.name() + " Level " + hero.level(), "Gebiet " + progress.zone + " Level " + progress.zoneLevel,
          "Karte " + (progress.mapChoice(progress.zone) + 1), "zuletzt: " + progress.recent(8)));
      remember("gemeldet " + step.key());
    } catch (IOException e) {
      messages.notSaved(e);
    }
  }

  List<String> reports() {
    try {
      return storage.readReports();
    } catch (IOException e) {
      return List.of();
    }
  }
}
