package vadem;

import java.awt.EventQueue;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
  private final Runnable onUnsure;
  private final Runnable onRead;
  /** Namen, zu denen der Spieler gesagt hat, dass er sie nicht spielt. Sie gelten bis zum Beenden und werden nicht gespeichert. */
  private final Set<String> denied = new HashSet<>();
  private Path file;
  private LogTail log;
  private Roster roster;
  private boolean reading;
  private int ticks;
  private int characterChanges;

  int characterChanges() {
    return characterChanges;
  }

  /** Ohne Datei wird das Log gesucht. onFocus erfährt, ob das Spiel vorn ist, onUnsure, wenn das nicht mehr feststeht, onRead, wann ein großes Log fertig gelesen ist. */
  Session(Guide guide, Storage storage, Settings settings, Messages messages, Path file, Consumer<Boolean> onFocus, Runnable onUnsure, Runnable onRead) {
    this.guide = guide;
    this.storage = storage;
    this.settings = settings;
    this.messages = messages;
    this.onFocus = onFocus;
    this.onUnsure = onUnsure;
    this.onRead = onRead;
    this.file = file != null ? file : find();
    roster = new Roster(guide, denied, booksSince());
    if (settings.isAgreed()) replay();
  }

  Path logFile() {
    return file;
  }

  /** Was in der ausgewählten Datei steht. Solange sie nicht gelesen ist, gilt sie als leer. */
  LogTail.Kind kind() {
    return log == null ? LogTail.Kind.EMPTY : log.kind();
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
    roster = new Roster(guide, denied, booksSince());
    if (log != null) onUnsure.run();
    log = null;
    Path from = file;
    try {
      var saved = storage.readJournal();
      if (booksSince().isEmpty()) noteBooks(saved.isEmpty());
      roster = new Roster(guide, denied, booksSince());
      saved.forEach(roster::accept);
      roster.takeFresh();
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

  /**
   * Seit wann Vadem ein Buch nicht mehr einfach dem Ort zuschreibt, an dem man steht. Gab es vorher schon einen Verlauf,
   * hat der Spieler vielleicht nach einem falschen Haken gespielt. Dann fragt Vadem, statt still etwas anderes abzuhaken.
   */
  private String booksSince() {
    return settings.get("buecher-seit", "");
  }

  private void noteBooks(boolean isNew) {
    settings.save(Map.of("buecher-seit", isNew ? "0" : LocalDateTime.now().format(Hero.TIME)));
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
    cleanJournal();
    // Stieg ein neuer Charakter auf, während Vadem aus war, gehört ihm, was noch ohne Namen gemerkt ist.
    if (roster.only() != null) settings.rename("", roster.only().key(), false);
    sortOut();
    if (storage.damaged() > 0) messages.hint("In deinem Verlauf " + (storage.damaged() == 1 ? "ist 1 Zeile" : "sind " + storage.damaged() + " Zeilen") + " beschädigt. Vadem übergeht sie, alles andere gilt weiter. Steht die Meldung noch im Log des Spiels, holt Vadem sie von dort. Fehlt dir trotzdem ein Schritt, hak ihn selbst ab. Die Datei heißt verlauf.txt und liegt unter „Nachschlagen“, „Über Vadem“, „Meine Daten“.");
  }

  /**
   * Bis feststeht, wer spielt, gehört alles nur vorläufig dem vermuteten Charakter. Klärt es sich, zieht es um, auch wenn das
   * geschah, während Vadem aus war.
   */
  private void sortOut() {
    if (!settings.openSession().isEmpty()) {
      var owner = roster.ownerOf(settings.openSession());
      if (owner != null && !owner.key().equals(settings.guessed())) settings.moveGuessed(owner.key());
    }
    // Zwischen Einloggen und erstem Gebiet ist noch offen, ob dieselbe Sitzung weitergeht.
    if (roster.isWaiting()) return;
    if (roster.isOpen()) settings.guess(roster.since(), hero().key());
    else settings.settle();
  }

  /** Nimmt heraus, was von anderen Spielern in den Verlauf geraten ist, zum Beispiel aus älteren Versionen. */
  private void cleanJournal() throws IOException {
    var saved = storage.readJournal();
    var clean = roster.withoutStrangers(saved);
    if (!clean.equals(saved)) storage.replaceJournal(clean);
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
    var roster = new Roster(guide, denied, booksSince());
    var log = new LogTail(from);
    var own = new ArrayDeque<Entry>();
    String logStart = "";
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
        roster.accept(entry);
      }
    if (logStart.isEmpty()) saved.forEach(roster::accept);
    own.forEach(roster::accept);
    // Ein älterer Verlauf nennt bei Gesprochenem noch den Namen. Dieselbe Zeile kommt aus dem Log schon ohne.
    var known = new HashSet<>(saved);
    known.addAll(roster.withoutStrangers(saved));
    return new Reading(roster, log, roster.takeFresh().stream().filter(e -> !known.contains(e)).toList());
  }

  // ---------- Neues einlesen ----------

  /** Ist das Log unterbrochen, gilt nicht mehr, was es zuletzt über das Fenster des Spiels gesagt hat. Neue Zeilen danach gelten wieder. */
  private List<String> newLines() throws IOException {
    boolean whole = false;
    try {
      var lines = log.readNewLines();
      whole = !log.wasCut() && !log.wasReplaced();
      return lines;
    } finally {
      if (!whole) onUnsure.run();
    }
  }

  private boolean readLog() throws IOException {
    boolean changed = false;
    for (var lines = newLines(); !lines.isEmpty(); lines = newLines()) {
      changed |= !messages.problem().isEmpty();
      messages.problem("");
      for (String line : lines) {
        changed |= readFocus(line);
        var entry = Entry.fromLog(line);
        if (entry != null) changed |= accept(entry);
      }
    }
    storage.append(roster.takeFresh());
    if (roster.wasJournalStale()) cleanJournal();
    // An derselben Stelle liegt jetzt eine andere Datei. Von vorn gelesen gilt dasselbe wie nach einem Neustart.
    if (!log.wasReplaced()) return changed;
    replay();
    return true;
  }

  /** Verarbeitet eine Meldung. Klärt sich dabei, wer spielt, zieht mit um, was in dieser Sitzung schon für ihn gemerkt wurde. */
  private boolean accept(Entry entry) {
    var before = hero();
    String name = before.name();
    String key = before.key();
    boolean waiting = roster.isWaiting();
    var unknown = roster.unknown();
    if (!roster.accept(entry)) return false;
    // Auch ein erneutes Einloggen mit derselben Figur trennt zwei Aufträge innerhalb eines Logblocks.
    if (waiting != roster.isWaiting() || unknown != roster.unknown() || before != hero() || !hero().key().equals(key)) characterChanges++;
    // Vadem hielt einen Mitspieler für den eigenen Charakter. Was unter dessen Namen steht, gehört dem richtigen.
    if (hero() == before && !hero().key().equals(key) && roster.isStranger(name)) settings.rename(key, hero().key(), true);
    sortOut();
    return true;
  }

  /** Das Spiel meldet selbst, ob es vorn ist. Wer den Text nur in den Chat schreibt, bewirkt nichts. */
  private boolean readFocus(String line) {
    boolean gained = Entry.isSystem(line, "[WINDOW] Gained focus");
    boolean lost = Entry.isSystem(line, "[WINDOW] Lost focus") || Entry.isSystem(line, "Closing game gracefully");
    if (gained || lost) onFocus.accept(gained);
    return gained || lost;
  }

  // ---------- Eigene Einträge ----------

  /** Merkt sich einen eigenen Eintrag und wendet ihn an. */
  void remember(String command) {
    remember(command, null);
  }

  boolean remember(String command, Map<String, String> changes) {
    var entry = new Entry(LocalDateTime.now().format(Hero.TIME), "!" + command);
    try {
      if (changes == null) storage.append(List.of(entry));
      else if (!settings.change(changes, entry)) return false;
      accept(entry);
      roster.takeFresh();
      return true;
    } catch (IOException e) {
      messages.notSaved(e);
      return false;
    }
  }

  /** Der Spieler spielt wirklich den Charakter, den Vadem noch nicht kannte. Alles seit dem Einloggen gehört ihm. */
  void confirmUnknown() {
    var unknown = roster.unknown();
    if (unknown != null) remember("neu " + unknown.level() + " " + unknown.name() + " " + unknown.type());
  }

  /** Es war ein Mitspieler. */
  void denyUnknown() {
    if (roster.unknown() == null) return;
    denied.add(roster.unknown().name());
    roster.dismiss();
  }

  /** Schreibt auf, was an einem Schritt nicht stimmt, und was dabei gerade los war. Ein Name steht nicht darin, auch kein fremder, denn wer die Datei weitergibt, denkt daran nicht. */
  void report(Guide.Step step, String reason) {
    var hero = hero();
    var progress = hero.progress();
    try {
      storage.report(String.join(" | ", LocalDateTime.now().format(Hero.TIME), reason, step.key(),
          "Figur Level " + hero.level(), "Gebiet " + progress.zone + " Level " + progress.zoneLevel,
          "Karte " + (progress.mapChoice(progress.zone) + 1), "zuletzt: " + progress.recent(8)));
      remember("gemeldet " + step.key());
    } catch (IOException e) {
      messages.notSaved(e);
    }
  }

  List<String> reports() {
    try {
      return storage.readReports().stream().filter(l -> !l.startsWith("#")).toList();
    } catch (IOException e) {
      return List.of();
    }
  }

  /** Stehen in der Datei noch Meldungen aus Versionen, die Namen mitschrieben? */
  boolean hasOldReports() {
    try {
      return storage.hasOldReports();
    } catch (IOException e) {
      return false;
    }
  }
}
