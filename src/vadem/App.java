package vadem;

import java.awt.Desktop;
import java.awt.EventQueue;
import java.awt.FileDialog;
import java.awt.Frame;
import java.awt.MenuItem;
import java.awt.PopupMenu;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.awt.event.KeyEvent;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import javax.swing.JOptionPane;
import javax.swing.Timer;
import javax.swing.filechooser.FileSystemView;

/**
 * Hält alles zusammen: liest das Log, führt den Spielstand, merkt sich Eigenes und zeigt die beiden Fenster.
 * Liest vom Spiel nur die Logdatei und auf Tastendruck einen kopierten Gegenstand. Schreibt nur über {@link Storage}.
 */
public final class App {
  static final String NAME = "Vadem";
  static final String VERSION = "1.8.0";
  static final String DATE = "24.12.2026";
  static final String WEBSITE = "https://vadem.marvinlorek.de";
  static final String REPORTS = "https://github.com/shifty29/vadem/issues";
  static final String PATH_OF_BUILDING = "https://github.com/PathOfBuildingCommunity/PathOfBuilding-PoE2/releases/latest";

  /** Ein so großes Log liest ein eigener Thread. Sonst stünde das Fenster beim Start sekundenlang still. */
  private static final long LARGE_LOG = 20_000_000;
  /** Steht in den Einstellungen für einen Zeilenumbruch, weil dort jede Zeile ein eigener Eintrag ist. */
  private static final String LINE_END = " ¶ ";
  /** So viele Takte liegen zwischen zwei Suchen, solange die Logdatei fehlt, das sind 20 Sekunden. */
  private static final int LOG_SEARCH = 80;
  /** Steht in den Einstellungen für einen Platz, an dem sicher nichts getragen wird. */
  private static final String NOTHING = "nichts";
  private static final int SKILLS_BACK = 3;
  /** Was zu einem Charakter gehört. Bis zum ersten Levelaufstieg nennt das Spiel keinen Namen, dann zieht es um. */
  private static final List<String> PERSONAL = List.of("teil.", "waffe.", "ziel.", "skills.", "gems.", "eingelesen.", "build.");

  /** Name eines Gems, die Stufe, ab der ein Uncut Gem dafür reicht (0 heißt unbekannt), und dessen Art. */
  private record Gem(String name, int tier, String type) {}

  private final Storage storage;
  private final Guide guide;
  private final Tree tree;
  private final Tiers tiers;
  private final GearCheck gearCheck;
  private final Names names;
  private final Maps maps;
  private final Map<String, Gem> gems = new HashMap<>();
  private final Path programFolder;
  private final Native keys;
  private final GuideWindow guideWindow;
  private final MapWindow mapWindow;
  private Path logFile;
  private LogTail log;
  private Roster roster;
  private List<Build> builds = List.of();
  private Build build;
  /** Für welchen Charakter der Build ausgesucht ist. Wechselt der Charakter, wird neu ausgesucht. */
  private String buildFor = "";
  private String problem = "";
  private String buildProblem = "";
  private String hint = "";
  private String newVersion = "";
  private boolean reading;
  private boolean hidden;
  private boolean guideOn = true;
  private String shownZone = "";
  private int ticks;

  App(Path programFolder, Storage storage, Path logFile) throws IOException {
    this.programFolder = programFolder;
    this.storage = storage;
    Theme.load(programFolder.resolve("schriften"));
    Theme.setScale(storage.get("schrift", 100));
    Theme.setWeight(storage.get("schriftdicke", 0));
    guide = Guide.load(programFolder.resolve("anleitung"));
    tree = new Tree(programFolder.resolve("daten/baum.txt"));
    tiers = new Tiers(programFolder.resolve("daten/stufen.txt"));
    gearCheck = new GearCheck(new Bases(programFolder.resolve("daten/basen.txt"), programFolder.resolve("daten/gegenstaende.txt")), tiers);
    Pictures.load(programFolder.resolve("bilder"));
    maps = new Maps(programFolder.resolve("daten/karten.txt"));
    names = new Names(programFolder.resolve("daten/namen.txt"), guide);
    for (String line : Files.readAllLines(programFolder.resolve("daten/gemmen.txt"))) {
      if (line.startsWith("#")) continue;
      String[] parts = line.split("\\|");
      if (parts.length == 4) gems.put(parts[0], new Gem(parts[1], Integer.parseInt(parts[2]), parts[3]));
    }
    roster = new Roster(guide);
    this.logFile = logFile != null ? logFile : savedLog();
    if (isAgreed()) replay();
    readBuild();
    keys = new Native(key -> EventQueue.invokeLater(() -> onKey(key)));
    guideWindow = new GuideWindow(this);
    mapWindow = new MapWindow(this);
    applyKeys();
  }

  /** Ohne Angaben: Daten in %APPDATA%, Log wird gesucht. Zum Testen lassen sich Datenordner und Log angeben. */
  public static void main(String[] args) {
    EventQueue.invokeLater(() -> {
      try {
        var storage = new Storage(args.length > 0 ? Path.of(args[0]) : Path.of(System.getenv("APPDATA"), NAME));
        if (!storage.isFirst()) {
          storage.askToShow();
          System.exit(0);
        }
        Path jar = Path.of(App.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        new App(jar.getParent(), storage, args.length > 1 ? Path.of(args[1]) : null).start();
      } catch (Exception e) {
        JOptionPane.showMessageDialog(null, "Start nicht möglich: " + e, NAME, JOptionPane.ERROR_MESSAGE);
        System.exit(1);
      }
    });
  }

  void start() throws IOException {
    storage.wasAskedToQuit();
    addTrayIcon();
    refresh();
    lookForUpdate();
    new Timer(250, e -> tick()).start();
  }

  private void lookForUpdate() {
    if (!isAgreed() || !mayLookForUpdates()) return;
    Updates.look(Updates.LATEST, VERSION, version -> EventQueue.invokeLater(() -> offerUpdate(version)));
  }

  void offerUpdate(String version) {
    newVersion = version;
    refresh();
  }

  /** Die neuere Version, leer wenn es keine gibt oder der Hinweis weggeklickt ist. */
  String newVersion() {
    return newVersion;
  }

  /** Solange niemand gefragt wurde, ist die Antwort weder ja noch nein. */
  boolean isUpdateQuestionOpen() {
    return storage.get("updates", -1) < 0;
  }

  boolean mayLookForUpdates() {
    return storage.get("updates", -1) == 1;
  }

  void allowUpdates(boolean allowed) {
    set("updates", allowed ? 1 : 0);
    lookForUpdate();
    refresh();
  }

  private void addTrayIcon() {
    if (!SystemTray.isSupported()) return;
    var menu = new PopupMenu();
    menu.add(item("Anzeigen", this::showAgain));
    menu.add(item("Karte ein oder aus", this::toggleMap));
    menu.addSeparator();
    menu.add(item("Beenden", App::quit));
    var size = SystemTray.getSystemTray().getTrayIconSize();
    var icon = new TrayIcon(Icons.logo(size.width), NAME, menu);
    icon.addActionListener(e -> showAgain());
    try {
      SystemTray.getSystemTray().add(icon);
    } catch (java.awt.AWTException e) {
      problem = "Das Zeichen neben der Uhr ließ sich nicht anlegen.";
    }
  }

  private static MenuItem item(String name, Runnable action) {
    var item = new MenuItem(name);
    item.addActionListener(e -> action.run());
    return item;
  }

  static void quit() {
    System.exit(0);
  }

  private void showAgain() {
    hidden = false;
    guideOn = true;
    refresh();
  }

  // ---------- Log ----------

  private Path savedLog() {
    try {
      Path saved = Path.of(storage.get("logdatei", ""));
      if (Files.isRegularFile(saved)) return saved;
    } catch (InvalidPathException e) {
      problem = "Der gemerkte Ort der Logdatei ist unbrauchbar.";
    }
    return GameLog.find();
  }

  void tick() {
    try {
      if (storage.wasAskedToQuit()) quit();
      boolean changed = storage.wasAskedToShow();
      if (changed) {
        hidden = false;
        guideOn = true;
      }
      if (log != null) changed |= readLog();
      if (++ticks % 240 == 0) changed = true;
      if (logFile == null && ticks % LOG_SEARCH == 0) logFile = savedLog();
      if (ticks % 20 == 0 && log == null && logFile != null && isAgreed() && !reading) {
        replay();
        changed = true;
      }
      if (changed) refresh();
    } catch (IOException | RuntimeException e) {
      String text = unreadable(e.getMessage());
      if (text.equals(problem)) return;
      problem = text;
      refresh();
    }
  }

  private record Reading(Roster roster, LogTail log, List<Entry> fresh) {}

  /** Baut den Stand neu auf. Fehlt das Log, gilt das Gemerkte, und {@link #tick} versucht es wieder. */
  private void replay() {
    roster = new Roster(guide);
    log = null;
    Path file = logFile;
    try {
      var saved = storage.readJournal();
      saved.forEach(roster::accept);
      if (file == null) return;
      if (Files.size(file) < LARGE_LOG) {
        take(read(saved, file));
        return;
      }
      reading = true;
      Thread.ofPlatform().daemon().name("Log").start(() -> {
        Reading result = null;
        String trouble = "";
        try {
          result = read(saved, file);
        } catch (IOException | RuntimeException e) {
          trouble = e.getMessage();
        }
        var done = result;
        String message = trouble;
        EventQueue.invokeLater(() -> finish(file, done, message));
      });
    } catch (IOException e) {
      problem = unreadable(e.getMessage());
    }
  }

  private void finish(Path file, Reading result, String trouble) {
    reading = false;
    if (!file.equals(logFile)) return;
    try {
      if (result != null) take(result);
      else problem = unreadable(trouble);
    } catch (IOException e) {
      problem = "Speichern ging nicht: " + e.getMessage();
    }
    refresh();
  }

  private void take(Reading result) throws IOException {
    roster = result.roster();
    log = result.log();
    problem = "";
    storage.append(result.fresh());
    // Stieg ein neuer Charakter auf, während Vadem aus war, gehört ihm, was noch ohne Namen gemerkt ist.
    if (!roster.onlyName().isEmpty()) storage.rename("", roster.onlyName(), PERSONAL);
  }

  private static String unreadable(String reason) {
    return "Das Log lässt sich gerade nicht lesen: " + reason;
  }

  /**
   * Erst Gemerktes aus der Zeit vor dem Log, dann das Log selbst und dazwischen, nach Zeit einsortiert, die
   * eigenen Einträge. So bleibt alles erhalten, auch wenn das Spiel sein Log leert.
   */
  private Reading read(List<Entry> saved, Path file) throws IOException {
    var roster = new Roster(guide);
    var log = new LogTail(file);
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

  private boolean readLog() throws IOException {
    var fresh = new ArrayList<Entry>();
    boolean changed = false;
    for (var lines = log.readNewLines(); !lines.isEmpty(); lines = log.readNewLines()) {
      changed |= !problem.isEmpty();
      problem = "";
      for (String line : lines) {
        changed |= readFocus(line);
        var entry = Entry.fromLog(line);
        boolean nameless = hero().name().isEmpty();
        if (entry == null || !roster.accept(entry)) continue;
        fresh.add(entry);
        if (nameless && Progress.LEVEL.matcher(entry.text()).find() && !hero().name().isEmpty()) storage.rename("", hero().name(), PERSONAL);
      }
    }
    storage.append(fresh);
    return changed || !fresh.isEmpty();
  }

  /** Das Spiel meldet selbst, ob es vorn ist. Danach richten sich Fenster und Tasten. */
  private boolean readFocus(String line) {
    boolean gained = line.contains("[WINDOW] Gained focus");
    boolean lost = line.contains("[WINDOW] Lost focus") || line.contains("] Closing game gracefully");
    if (!gained && !lost) return false;
    hidden = lost && isOnlyInGame();
    keys.setActive(gained);
    return true;
  }

  // ---------- Eigene Einträge ----------

  /** Merkt sich einen eigenen Eintrag und wendet ihn an. */
  void remember(String command) {
    var entry = new Entry(LocalDateTime.now().format(Hero.TIME), "!" + command);
    try {
      storage.append(List.of(entry));
      roster.accept(entry);
    } catch (IOException e) {
      problem = "Speichern ging nicht: " + e.getMessage();
    }
  }

  void report(Guide.Step step, String reason) {
    var hero = roster.current();
    var progress = progress();
    try {
      storage.report(String.join(" | ", LocalDateTime.now().format(Hero.TIME), reason, step.key(),
          "Charakter " + hero.name() + " Level " + hero.level(), "Gebiet " + progress.zone + " Level " + progress.zoneLevel,
          "Karte " + (progress.mapChoice(progress.zone) + 1), "zuletzt: " + progress.recent(8)));
      remember("gemeldet " + step.key());
    } catch (IOException e) {
      problem = "Speichern ging nicht: " + e.getMessage();
    }
  }

  List<String> reports() {
    try {
      return storage.readReports();
    } catch (IOException e) {
      return List.of();
    }
  }

  // ---------- Einstellungen ----------

  boolean isAgreed() {
    return storage.get("einverstanden", "").equals("ja");
  }

  void agree() {
    set("einverstanden", "ja");
    replay();
    refresh();
  }

  int setting(String key, int standard) {
    return storage.get(key, standard);
  }

  private void forget(String key) {
    try {
      storage.remove(key);
    } catch (IOException e) {
      problem = "Speichern ging nicht: " + e.getMessage();
    }
  }

  void set(String key, Object value) {
    try {
      storage.set(key, value);
    } catch (IOException e) {
      problem = "Speichern ging nicht: " + e.getMessage();
    }
  }

  void setScale(int percent) {
    set("schrift", percent);
    Theme.setScale(percent);
  }

  /** Eine Stufe dünner oder kräftiger, nach der letzten geht es von vorn los. */
  void changeWeight(int step) {
    int next = Math.floorMod(setting("schriftdicke", 0) + step, Theme.weights());
    set("schriftdicke", next);
    Theme.setWeight(next);
    refresh();
  }

  /** Die Waffe, für die es Kauftipps gibt: selbst gewählt, sonst die getragene, sonst aus dem Build, sonst die übliche der Klasse. */
  String weapon() {
    var worn = worn(GearCheck.Place.WEAPON);
    var base = worn == null ? null : gearCheck.bases().of(worn);
    String carried = base == null ? "" : tiers.weapons().stream().filter(w -> base.group().toLowerCase().contains(w.toLowerCase())).max(Comparator.comparingInt(String::length)).orElse("");
    String planned = build == null ? "" : build.gear().stream().filter(g -> g.id().startsWith("Weapon"))
        .flatMap(g -> tiers.weapons().stream().filter(w -> Pattern.compile("\\b" + w + "\\b").matcher(g.text()).find())).findFirst().orElse("");
    return storage.get("waffe." + hero().name(), !carried.isEmpty() ? carried : planned.isEmpty() ? tiers.usual(hero().type()) : planned);
  }

  void changeWeapon(int step) {
    var names = tiers.weapons();
    set("waffe." + hero().name(), names.get(Math.floorMod(names.indexOf(weapon()) + step, names.size())));
    refresh();
  }

  /** Das selbst gewählte Ziel im Passivbaum, leer wenn das nächste gelten soll. */
  String goal() {
    return storage.get("ziel." + hero().name(), "");
  }

  void setGoal(String id) {
    set("ziel." + hero().name(), id);
    refresh();
  }

  /** Bis zu diesem Level hat der Spieler die Skills des Builds schon gesehen. Am Anfang gilt ein kleiner Rückblick. */
  int skillsSeen() {
    return storage.get(skillsKey(), Math.max(1, level() - SKILLS_BACK));
  }

  /** Der Spieler hat seine Skills so umgestellt, wie der Build es vorsieht. */
  void seeSkills() {
    set(skillsKey(), level());
    if (!ownSkills().isEmpty() && build != null) {
      var own = new LinkedHashMap<>(ownSkills());
      for (var gap : advice().gaps()) own.put(gap.skill(), gap.planned());
      saveSkills(own);
    }
    refresh();
  }

  private String skillsKey() {
    return "skills." + hero().name() + "." + (build == null ? "" : build.file().getFileName().toString().replace('=', '-'));
  }

  boolean isMapOn() {
    return storage.get("karte", 1) == 1;
  }

  boolean isOnlyInGame() {
    return storage.get("nurimspiel", 1) == 1;
  }

  boolean isColored() {
    return storage.get("farben", 1) == 1;
  }

  void toggle(String key) {
    set(key, 1 - storage.get(key, 1));
    refresh();
  }

  void toggleMap() {
    toggle("karte");
  }

  // ---------- Ausrüstung ----------

  /** Erst wenn der Spieler zugestimmt hat, gibt es die Taste, und nur sie löst das Lesen aus. */
  boolean mayReadItems() {
    return storage.get("gegenstaende", 0) == 1;
  }

  void allowItems(boolean allowed) {
    set("gegenstaende", allowed ? 1 : 0);
    applyKeys();
    refresh();
  }

  private static String placeKey(Hero hero, GearCheck.Place place) {
    return "teil." + hero.name() + "." + place.name().toLowerCase();
  }

  /** Was der Charakter dort trägt, soweit es bekannt ist, sonst null. Neben einer Waffe für zwei Hände zählt in der zweiten nichts. */
  Item worn(GearCheck.Place place) {
    var item = saved(place);
    return place == GearCheck.Place.OFFHAND && item != null && !gearCheck.fits(saved(GearCheck.Place.WEAPON), item, hasGiantsBlood()) ? null : item;
  }

  private Item saved(GearCheck.Place place) {
    String text = storage.get(placeKey(hero(), place), "");
    return text.isEmpty() || text.equals(NOTHING) ? null : new Item(text.replace(LINE_END, "\n"));
  }

  /** Mit diesem Punkt im Passivbaum passt neben große Äxte, Keulen und Schwerter noch etwas in die zweite Hand. */
  private boolean hasGiantsBlood() {
    return progress().passives().stream().map(tree::node).anyMatch(n -> n != null && n.name().equals("Giant's Blood"));
  }

  /** Trägt der Charakter dort sicher nichts? */
  boolean isBare(GearCheck.Place place) {
    return storage.get(placeKey(hero(), place), "").equals(NOTHING);
  }

  /**
   * Merkt sich ein Teil an einem Platz, null macht ihn unbekannt. Eine andere Waffe ersetzt auch die von Hand
   * gewählte Art. Was nicht mehr in die andere Hand passt, trägt der Charakter nicht mehr, und was dort jetzt ist, weiß Vadem nicht.
   */
  void wear(GearCheck.Place place, Item item) {
    if (place == GearCheck.Place.WEAPON) forget("waffe." + hero().name());
    set(placeKey(hero(), place), item == null ? "" : item.text().replace("\n", LINE_END));
    if (saved(GearCheck.Place.OFFHAND) != null && worn(GearCheck.Place.OFFHAND) == null)
      forget(placeKey(hero(), place == GearCheck.Place.OFFHAND ? GearCheck.Place.WEAPON : GearCheck.Place.OFFHAND));
    refresh();
  }

  // ---------- Charakter aus Path of Building ----------

  /** Ein Klick auf „Einfügen“ liest die Zwischenablage genau einmal. */
  void pasteCharacter() {
    String text = Clip.read();
    guideWindow.showCharacter(Snapshot.isCode(text) ? text : "");
  }

  /** Die verteilten Punkte im Passivbaum, ohne Aufstiegsklasse und Boni. */
  List<String> ownPoints(Snapshot snapshot) {
    return snapshot.nodes().stream().map(tree::id).filter(id -> id != null && tree.isPoint(id)).toList();
  }

  List<Guide.Step> bonusesIn(Snapshot snapshot) {
    return route().bonuses().stream().filter(s -> !s.marks().isEmpty() && s.marks().stream().allMatch(m -> snapshot.nodes().contains(m.node()))).toList();
  }

  /**
   * Übernimmt den Charakter. Danach gilt, was Path of Building sagt, bis der Spieler etwas Neueres zeigt. Fehlt im
   * Code die ganze Ausrüstung oder der ganze Baum, wurde er dort nicht mit geladen. Dann bleibt, was Vadem schon weiß.
   */
  void take(Snapshot snapshot) {
    if (!snapshot.gear().isEmpty()) {
      for (var place : GearCheck.Place.values()) {
        var item = snapshot.gear().get(place);
        set(placeKey(hero(), place), item == null ? NOTHING : item.text().replace("\n", LINE_END));
      }
      forget("waffe." + hero().name());
    }
    if (!snapshot.skills().isEmpty()) saveSkills(snapshot.skills());
    set("eingelesen." + hero().name(), snapshot.level());
    var points = ownPoints(snapshot);
    if (!points.isEmpty()) remember("punkte " + String.join(" ", points));
    if (!snapshot.ascendancy().isEmpty()) remember("aufstieg");
    var has = bonusesIn(snapshot);
    // Ein älteres Path of Building kennt die Boni nicht. Steht kein einziger im Code, sagt das nichts darüber, welche fehlen.
    if (!has.isEmpty()) {
      for (var step : has) if (!progress().isDone(step)) remember("haken " + step.key());
      for (var step : route().bonuses()) {
        if (step.marks().isEmpty() || has.contains(step)) continue;
        if (progress().isDone(step)) remember("offen " + step.key());
        if (route().unclearBonuses().contains(step)) remember("fehlt " + step.key());
      }
    }
    refresh();
  }

  /** Auf welchem Level der Charakter zuletzt eingelesen wurde, 0 wenn noch nie. */
  int takenAt() {
    return storage.get("eingelesen." + hero().name(), 0);
  }

  /** Das Level aus dem Log. Hat das Spiel noch keins gemeldet, gilt das vom letzten Einlesen, sonst 0. */
  int level() {
    return hero().level() > 0 ? hero().level() : takenAt();
  }

  private void saveSkills(Map<String, List<String>> skills) {
    set("gems." + hero().name(), skills.entrySet().stream().map(e -> e.getKey() + ">" + String.join(";", e.getValue())).collect(Collectors.joining("|")));
  }

  /** Welche Support Gems in welchem Skill stecken, leer wenn es nicht bekannt ist. */
  Map<String, List<String>> ownSkills() {
    var out = new LinkedHashMap<String, List<String>>();
    for (String part : storage.get("gems." + hero().name(), "").split("\\|")) {
      String[] sides = part.split(">", 2);
      if (sides.length == 2 && !sides[0].isEmpty()) out.put(sides[0], sides[1].isEmpty() ? List.of() : List.of(sides[1].split(";")));
    }
    return out;
  }

  Advice advice() {
    return new Advice(this);
  }

  GearCheck gearCheck() {
    return gearCheck;
  }

  // ---------- Tasten ----------

  /** Die Aktionen in der Reihenfolge, in der sie bei Windows angemeldet sind, mit ihrer üblichen Taste. */
  private static final List<String> ACTIONS = List.of("karte", "anleitung", "gegenstand");
  private static final List<Integer> USUAL = List.of(7, 8, 6);

  /** 0 heißt keine Taste, sonst F1 bis F12. */
  int key(String action) {
    return storage.get("taste." + action, USUAL.get(ACTIONS.indexOf(action)));
  }

  /** Die Taste mit einem Satzteil davor, zum Beispiel „dann F6“. Ohne Taste steht da, wo man eine auswählt. */
  String pressKey(String action) {
    return key(action) == 0 ? "dann die Taste, die du dafür in den Einstellungen auswählst" : "dann F" + key(action);
  }

  void changeKey(String action, int step) {
    var taken = ACTIONS.stream().filter(a -> !a.equals(action)).map(this::key).toList();
    int next = key(action);
    do {
      next = Math.floorMod(next + step, 13);
    } while (next != 0 && taken.contains(next));
    set("taste." + action, next);
    applyKeys();
    refresh();
  }

  boolean areKeysRefused() {
    return keys.isRefused();
  }

  private void applyKeys() {
    keys.setKeys(ACTIONS.stream().map(a -> a.equals("gegenstand") && !mayReadItems() ? 0 : code(key(a))).toList());
  }

  private static int code(int number) {
    return number == 0 ? 0 : KeyEvent.VK_F1 + number - 1;
  }

  private void onKey(int action) {
    switch (action) {
      case 0 -> toggleMap();
      case 1 -> {
        guideOn = !guideOn;
        refresh();
      }
      default -> {
        if (!mayReadItems()) return;
        String text = Clip.read();
        if (Snapshot.isCode(text)) {
          guideOn = true;
          guideWindow.showCharacter(text);
        } else showItem(text);
      }
    }
  }

  /** Zeigt, was über einen kopierten Gegenstand zu sagen ist. Ein leerer Text heißt, dass keiner da war. */
  void showItem(String text) {
    guideOn = true;
    guideWindow.showItem(text);
  }

  // ---------- Fenster ----------

  void refresh() {
    if (!buildFor.equals(owner())) readBuild();
    String zone = progress().zone;
    if (!zone.equals(shownZone)) {
      shownZone = zone;
      guideWindow.enterZone();
    }
    guideWindow.render();
    guideWindow.window().show(guideOn && !hidden);
    mapWindow.render();
    mapWindow.show(!hidden && isAgreed() && !reading && isMapOn());
  }

  void resetWindows() {
    for (String key : List.of("anleitung.x", "anleitung.y", "karte.x", "karte.y")) set(key, -1);
    guideWindow.placeAtStart();
    refresh();
  }

  void savePlace(String window, Overlay overlay) {
    set(window + ".x", overlay.bounds().x);
    set(window + ".y", overlay.bounds().y);
    mapWindow.render();
  }

  GuideWindow guideWindow() {
    return guideWindow;
  }

  MapWindow mapWindow() {
    return mapWindow;
  }

  // ---------- Dateien auswählen ----------

  void chooseLog() {
    Path chosen = choose("Client.txt im Ordner logs von Path of Exile 2 auswählen", "*.txt", null);
    if (chosen == null) return;
    logFile = chosen;
    set("logdatei", chosen);
    if (isAgreed()) agree();
    refresh();
  }

  void chooseBuild() {
    Path chosen = choose("Build-Datei auswählen (.build)", "*.build", Path.of(System.getProperty("user.home"), "Downloads"));
    if (chosen == null) return;
    try {
      keep(chosen);
    } catch (IOException | RuntimeException e) {
      buildProblem = chosen.getFileName() + " lässt sich nicht lesen. Lade die Datei noch einmal herunter.";
    }
    refresh();
  }

  /** Speichert eine Build-Datei. Passt sie nicht zur Klasse, wartet sie auf einen Charakter, zu dem sie passt. */
  void keep(Path chosen) throws IOException {
    var fresh = Build.load(chosen);
    var file = storage.keepBuild(chosen).getFileName();
    if (!fresh.type().isEmpty()) set("klassenbuild." + fresh.type(), file);
    if (fits(fresh)) set("build." + hero().name(), file);
    else hint = "„" + fresh.name() + "“ ist gespeichert, aber für " + fresh.type() + ". " + hero().name() + " ist " + hero().type() + ". Spielst du einen Charakter dieser Klasse, nimmt Vadem den Build von selbst.";
    readBuild();
  }

  private static Path choose(String title, String pattern, Path folder) {
    var dialog = new FileDialog((Frame) null, title, FileDialog.LOAD);
    dialog.setAlwaysOnTop(true);
    dialog.setFile(pattern);
    if (folder != null && Files.isDirectory(folder)) dialog.setDirectory(folder.toString());
    dialog.setVisible(true);
    File[] files = dialog.getFiles();
    dialog.dispose();
    return files.length == 0 ? null : files[0].toPath();
  }

  /** Öffnet den Ordner des Spiels für Build-Dateien im Explorer. Hineinlegen muss der Spieler die Datei selbst. */
  void openGameBuilds() {
    open(FileSystemView.getFileSystemView().getDefaultDirectory().toPath().resolve("My Games/Path of Exile 2/BuildPlanner"));
  }

  void openOwnFolder() {
    open(storage.folder());
  }

  /** Öffnet eine Seite im Browser des Spielers. Das Programm selbst lädt sie nicht. */
  void openPage(String address) {
    try {
      Desktop.getDesktop().browse(URI.create(address));
    } catch (IOException | IllegalArgumentException | UnsupportedOperationException e) {
      hint = "Der Browser ließ sich nicht öffnen. Die Adresse ist " + address;
      refresh();
    }
  }

  void openLicenses() {
    open(programFolder.resolve("lizenzen"));
  }

  private void open(Path folder) {
    try {
      if (!Files.isDirectory(folder)) throw new IOException("Den Ordner gibt es noch nicht: " + folder);
      Desktop.getDesktop().open(folder.toFile());
    } catch (IOException e) {
      hint = e.getMessage();
      refresh();
    }
  }

  private String owner() {
    return hero().name() + "/" + hero().type();
  }

  /** Jeder Charakter hat seinen eigenen Build. Hat er noch keinen, gilt der zuletzt geladene für seine Klasse, sonst irgendeiner, der passt. */
  private void readBuild() {
    buildFor = owner();
    buildProblem = "";
    var found = new ArrayList<Build>();
    try {
      for (Path file : storage.builds()) {
        try {
          found.add(Build.load(file));
        } catch (IOException | RuntimeException e) {
          buildProblem = file.getFileName() + " lässt sich nicht lesen. Wähl die Datei noch einmal aus.";
        }
      }
    } catch (IOException e) {
      buildProblem = "Die gespeicherten Builds lassen sich nicht lesen.";
    }
    builds = found;
    keepOldChoice();
    build = named("build." + hero().name()).or(() -> named("klassenbuild." + tiers.baseClass(hero().type())))
        .or(() -> found.stream().filter(this::fits).findFirst()).orElse(null);
  }

  /** Bis Version 1.7 gab es nur einen Build für alle. Er bleibt dem Charakter, zu dessen Klasse er passt. */
  private void keepOldChoice() {
    var old = named("build").filter(this::fits);
    if (old.isEmpty()) return;
    if (storage.get("build." + hero().name(), "").isEmpty()) set("build." + hero().name(), old.get().file().getFileName());
    if (!hero().name().isEmpty()) forget("build");
  }

  /** Der Build, dessen Datei unter diesem Schlüssel in den Einstellungen steht. */
  private Optional<Build> named(String key) {
    String file = storage.get(key, "");
    return builds.stream().filter(b -> b.file().getFileName().toString().equals(file)).findFirst();
  }

  /** Alle gespeicherten Builds. */
  List<Build> builds() {
    return builds;
  }

  /** Gehört der Build zur Klasse des Charakters? Ist eine von beiden unbekannt, spricht nichts dagegen. */
  boolean fits(Build build) {
    String mine = tiers.baseClass(hero().type());
    return mine.isEmpty() || build.type().isEmpty() || mine.equals(build.type());
  }

  void useBuild(Build chosen) {
    set("build." + hero().name(), chosen.file().getFileName());
    readBuild();
    refresh();
  }

  // ---------- Zugriff für die Fenster ----------

  Guide guide() {
    return guide;
  }

  Roster roster() {
    return roster;
  }

  Hero hero() {
    return roster.current();
  }

  Progress progress() {
    return roster.current().progress();
  }

  Route route() {
    return new Route(guide, progress());
  }

  Tree tree() {
    return tree;
  }

  Tiers tiers() {
    return tiers;
  }

  Names names() {
    return names;
  }

  Maps maps() {
    return maps;
  }

  Build build() {
    return build;
  }

  String buildProblem() {
    return buildProblem;
  }

  String problem() {
    return problem;
  }

  /** Was beim letzten Klick nicht ging. Der nächste Klick räumt es weg. */
  String hint() {
    return hint;
  }

  void clearHint() {
    hint = "";
  }

  boolean isReading() {
    return reading;
  }

  Path logFile() {
    return logFile;
  }

  String gem(String id) {
    var gem = gems.get(gemKey(id));
    return gem != null ? gem.name() : gemKey(id).replaceFirst("^(SkillGem|SupportGem)", "").replaceAll("(?<=[a-z])(?=[A-Z])", " ");
  }

  int gemTier(String id) {
    var gem = gems.get(gemKey(id));
    return gem == null ? 0 : gem.tier();
  }

  /** Woraus man ihn macht: Skill, Support oder Spirit. */
  String gemType(String id) {
    var gem = gems.get(gemKey(id));
    return gem == null ? "Skill" : gem.type();
  }

  private static String gemKey(String id) {
    return id.substring(id.lastIndexOf('/') + 1);
  }
}
