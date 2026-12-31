package vadem;

import java.awt.EventQueue;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import javax.swing.JOptionPane;
import javax.swing.Timer;

/**
 * Setzt das Programm zusammen und zeigt die beiden Fenster. Was es weiß, steht in {@link Session} (aus dem Log),
 * {@link Belongings} (Ausrüstung und Skills), {@link Builds} und {@link Settings}. Schreiben kann nur {@link Storage}.
 */
public final class App {
  static final String NAME = "Vadem";
  static final String VERSION = "1.22.0";
  static final String DATE = "30.12.2026";
  static final String WEBSITE = "https://vadem.marvinlorek.de";
  static final String CONTACT = WEBSITE + "/mitmachen/";
  static final String REPORTS = "https://github.com/shifty29/vadem/issues";
  static final String POB_WEB = "https://pob.awx.at/";
  static final String PATH_OF_BUILDING = "https://github.com/PathOfBuildingCommunity/PathOfBuilding-PoE2/releases/latest";

  private static final int TICK = 250;
  /** So viele Takte lang bleibt ein Bild höchstens stehen, das ist eine Minute. Sonst veraltet, wann zuletzt gespielt wurde. */
  private static final int REDRAW = 240;
  /** So lange braucht das Spiel höchstens, bis ein kopiertes Teil in der Zwischenablage liegt. */
  private static final int COPYING = 150;

  private final Storage storage;
  private final Messages messages = new Messages();
  private final Settings settings;
  private final Guide guide;
  private final Tree tree;
  private final Tiers tiers;
  private final Perils perils;
  private final Gems gems;
  private final GearCheck gearCheck;
  private final Terms terms;
  private final Names names;
  private final Maps maps;
  private final Session session;
  private final Builds builds;
  private final Belongings own;
  private final Keys keys;
  private final Opener opener;
  private final GuideWindow guideWindow;
  private final MapWindow mapWindow;
  private final Panels panels = new Panels();
  private String newVersion = "";
  /** Die neue Version wird gerade geladen. */
  private boolean isUpdating;
  /** Das Spiel ist nicht im Vordergrund, und der Spieler will Vadem nur dort sehen. */
  private boolean away;
  private boolean guideOn = true;
  private String shownZone = "";
  private int ticks;
  /** Läuft zwischen Strg+C und dem einen Blick in die Zwischenablage. */
  private final Timer copying = new Timer(COPYING, e -> copied());
  /** Ist das Spiel vorn? Zählt außerdem, wie oft sich das oder die Erlaubnis geändert hat: Ein Auftrag von davor gilt nicht mehr. */
  private boolean isPlaying;
  private int changes;
  private int characterChanges;
  private Hero copyOwner;

  App(Path programFolder, Storage storage, Path logFile) throws IOException {
    this.storage = storage;
    settings = new Settings(storage, messages);
    Theme.load(programFolder.resolve("schriften"));
    Theme.setScale(settings.get("schrift", 100));
    Theme.setWeight(settings.get("schriftdicke", 0));
    Pictures.load(programFolder.resolve("bilder"));
    Path data = programFolder.resolve("daten");
    guide = Guide.load(programFolder.resolve("anleitung"));
    tree = new Tree(data.resolve("baum.txt"));
    tiers = new Tiers(data.resolve("stufen.txt"));
    perils = new Perils(data.resolve("kartenzeilen.txt"));
    gems = new Gems(data.resolve("gemmen.txt"));
    gearCheck = new GearCheck(new Bases(data.resolve("basen.txt"), data.resolve("gegenstaende.txt")), tiers);
    terms = new Terms(data.resolve("begriffe.txt"), gearCheck.bases());
    maps = new Maps(data.resolve("karten.txt"));
    names = new Names(data.resolve("namen.txt"), guide);
    copying.setRepeats(false);
    session = new Session(guide, storage, settings, messages, logFile, this::onFocus, this::onUnsure, this::refresh);
    builds = new Builds(storage, settings, messages, tiers, this::hero, this::refresh);
    own = new Belongings(settings, this::hero, builds, tiers, gearCheck, this::refresh);
    keys = new Keys(settings, this::onKey, this::onPress, this::keysChanged);
    opener = new Opener(programFolder, storage.folder(), messages, this::refresh);
    guideWindow = new GuideWindow(this);
    mapWindow = new MapWindow(this);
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
    storage.dropSetup();
    Tray.add(this);
    refresh();
    lookForUpdate();
    new Timer(TICK, e -> tick()).start();
  }

  static void quit() {
    System.exit(0);
  }

  void tick() {
    try {
      if (storage.wasAskedToQuit()) quit();
      boolean changed = storage.wasAskedToShow();
      if (changed) {
        away = false;
        guideOn = true;
      }
      changed |= session.tick();
      if (++ticks % REDRAW == 0) changed = true;
      if (changed) refresh();
    } catch (IOException | RuntimeException e) {
      String text = Session.unreadable(e);
      if (text.equals(messages.problem())) return;
      messages.problem(text);
      refresh();
    }
  }

  // ---------- Fenster ----------

  void refresh() {
    if (characterChanges != session.characterChanges()) {
      characterChanges = session.characterChanges();
      guideWindow.cancelQuestion();
      forgetCopy();
      keys.discardPending();
      panels.reset();
    }
    builds.update();
    String zone = progress().zone;
    if (!zone.equals(shownZone)) {
      shownZone = zone;
      panels.reset();
      guideWindow.enterZone(guideOn);
    }
    guideWindow.render();
    // Wer seinen Charakter einliest oder einen Build lädt, arbeitet in einem anderen Programm. Die Anleitung dazu bleibt dabei stehen.
    guideWindow.window().show(guideOn && (!away || guideWindow.isForOutside()));
    mapWindow.render();
    mapWindow.show(!away && settings.isAgreed() && !session.isReading() && settings.isMapOn() && (!panels.isAside() || mapWindow.isEditing() && !panels.isParked()));
  }

  void showAgain() {
    away = false;
    guideOn = true;
    refresh();
  }

  /** Nach dem Spiel richten sich Fenster und Tasten. */
  void onFocus(boolean inFront) {
    if (!inFront) panels.reset();
    isPlaying = inFront;
    forgetCopy();
    away = !inFront && settings.isOnlyInGame();
    if (inFront) guideWindow.showResult(false);
    keys.setActive(inFront);
  }

  /** Das Log fehlt, ist ein anderes oder fängt von vorn an. Ob das Spiel noch vorn ist, weiß Vadem erst wieder, wenn es das selbst meldet. */
  void onUnsure() {
    panels.reset();
    isPlaying = false;
    forgetCopy();
    keys.stopWatching();
  }

  void resetWindows() {
    panels.reset();
    for (String key : List.of("anleitung.x", "anleitung.y", "anleitung2.x", "anleitung2.y", "karte.x", "karte.y")) settings.set(key, -1);
    settings.set("platz", 1);
    refresh();
  }

  void savePlace(String window, Overlay overlay) {
    // Wer das Fenster selbst verschiebt, solange es zur Seite gerückt ist, will es dort haben.
    if (overlay == guideWindow.window()) panels.restore();
    var bounds = overlay.bounds();
    settings.change(Map.of(window + ".x", "" + bounds.x, window + ".y", "" + bounds.y));
    refresh();
  }

  void toggle(String key) {
    settings.toggle(key);
    refresh();
  }

  void toggleMap() {
    toggle("karte");
  }

  void setScale(int percent) {
    settings.set("schrift", percent);
    Theme.setScale(percent);
  }

  /** Eine Stufe dünner oder kräftiger, nach der letzten geht es von vorn los. */
  void changeWeight(int step) {
    int next = Math.floorMod(settings.get("schriftdicke", 0) + step, Theme.weights());
    settings.set("schriftdicke", next);
    Theme.setWeight(next);
    refresh();
  }

  // ---------- Fragen an den Spieler ----------

  void agree() {
    settings.set("einverstanden", "ja");
    if (settings.isAgreed()) session.replay();
    refresh();
  }

  void allowItems(boolean allowed) {
    settings.set("gegenstaende", allowed ? 1 : 0);
    if (!allowed) guideWindow.cancelQuestion();
    forgetCopy();
    keys.apply();
    refresh();
  }

  void allowUpdates(boolean allowed) {
    settings.set("updates", allowed ? 1 : 0);
    lookForUpdate();
    refresh();
  }

  private void lookForUpdate() {
    if (!settings.isAgreed() || !settings.mayLookForUpdates()) return;
    Updates.look(Updates.LATEST, VERSION, version -> EventQueue.invokeLater(() -> offerUpdate(version)));
  }

  void offerUpdate(String version) {
    newVersion = version;
    refresh();
  }

  /** Lädt die neuere Version und startet ihr Installationsprogramm. Das beendet Vadem und bietet am Ende an, es wieder zu starten. */
  void update() {
    update(Updates.DOWNLOADS);
  }

  void update(String address) {
    if (isUpdating || newVersion.isEmpty()) return;
    isUpdating = true;
    refresh();
    Updates.fetch(address, newVersion, setup -> EventQueue.invokeLater(() -> install(setup)), () -> EventQueue.invokeLater(() -> notUpdated("Vadem ließ sich nicht laden.")));
  }

  private void install(byte[] setup) {
    try {
      opener.start(storage.keepSetup(setup));
      isUpdating = false;
      newVersion = "";
      refresh();
    } catch (IOException | RuntimeException e) {
      notUpdated("Das Installationsprogramm ließ sich nicht starten.");
    }
  }

  private void notUpdated(String why) {
    isUpdating = false;
    messages.hint(why + " Versuch es später noch einmal, oder hol es dir auf der Seite bei GitHub.");
    refresh();
  }

  boolean isUpdating() {
    return isUpdating;
  }

  /** Die neuere Version, leer wenn es keine gibt oder der Hinweis weggeklickt ist. */
  String newVersion() {
    return newVersion;
  }

  void chooseLog() {
    Path chosen = Opener.choose("Client.txt im Ordner logs von Path of Exile 2 auswählen", "*.txt", null);
    if (chosen == null) return;
    session.use(chosen);
    if (settings.isAgreed()) agree();
    refresh();
  }

  void chooseBuild() {
    Path chosen = Opener.choose("Build-Datei auswählen (.build oder .zip)", "*.build;*.zip", Path.of(System.getProperty("user.home"), "Downloads"));
    if (chosen != null) builds.add(chosen);
  }

  // ---------- Zwischenablage ----------

  void onKey(String action) {
    switch (action) {
      case "karte" -> toggleMap();
      case "anleitung" -> {
        guideOn = !guideOn;
        refresh();
      }
      case "platz" -> guideWindow.swapPlace();
      case "gegenstand" -> {
        if (!isPlaying || !settings.mayReadItems()) return;
        forgetCopy();
        int before = changes;
        tick();
        if (before == changes && isPlaying && settings.mayReadItems() && readyForItem(false)) showItem(Clip.read());
      }
    }
  }

  /**
   * Der Spieler hat im Spiel eine der Tasten gedrückt, bei denen Vadem nachsehen darf. Strg+C heißt: Er hat ein Teil kopiert. Alles andere
   * öffnet oder schließt dort ein Fenster.
   */
  void onPress(Keys.Press press) {
    if (!isPlaying) return;
    if (press.isCopy()) {
      if (settings.showsCopied() && readyForItem(true)) {
        copyOwner = hero();
        copying.restart();
      }
      return;
    }
    if (!settings.makesRoom()) return;
    if (press.code() == Keys.ENTER) panels.enter();
    else if (press.code() == KeyEvent.VK_ESCAPE ? panels.escape() : !press.control() && keys.panel(press.code()) != null && panels.toggle(keys.panel(press.code()))) {
      refresh();
    }
  }

  private boolean readyForItem(boolean automatic) {
    if (canAssignCopy()) return true;
    var roster = session.roster();
    if (roster.isWaiting()) messages.hint("Betritt erst ein Gebiet und kopiere den Gegenstand dann noch einmal.");
    else if (roster.unknown() != null) messages.hint("Beantworte zuerst die Frage zur Figur und kopiere den Gegenstand dann noch einmal.");
    else if (!automatic) return true;
    else if (roster.isGuess()) messages.hint("Wähle oben beim Namen deine Figur und kopiere den Gegenstand dann noch einmal.");
    else if (keys.number("gegenstand") != 0) messages.hint("Dein Name fehlt noch. Drück " + keys.name("gegenstand") + " für eine einzelne Vorschau.");
    else messages.hint("Beim nächsten Levelaufstieg erfährt Vadem deinen Namen. Kopiere den Gegenstand dann noch einmal.");
    refresh();
    return false;
  }

  boolean canAssignCopy() {
    var roster = session.roster();
    return !roster.isWaiting() && !roster.isGuess() && roster.unknown() == null && !hero().name().isEmpty();
  }

  /** Seit Strg+C ist etwas dazwischengekommen. Dann liest Vadem nicht mehr, auch wenn der Spieler gleich wieder im Spiel ist. */
  private void forgetCopy() {
    copyOwner = null;
    copying.stop();
    changes++;
  }

  /** Wartet nach Strg+C noch ein Blick in die Zwischenablage? */
  boolean isCopying() {
    return copying.isRunning();
  }

  /** Vor dem Lesen kommt, was das Spiel inzwischen gemeldet hat. Hat der Spieler es verlassen, kann in der Zwischenablage schon etwas anderes liegen. */
  void copied() {
    var owner = copyOwner;
    if (owner == null) return;
    forgetCopy();
    int before = changes;
    tick();
    if (isPlaying && changes == before && owner == hero() && canAssignCopy() && settings.showsCopied()) readCopied();
  }

  /** Einmal nach Strg+C. War es kein Teil, bleibt alles, wie es ist, denn vielleicht hat der Spieler im Chat etwas kopiert. */
  private void readCopied() {
    var copied = Clip.read();
    if (copied.kind() == Copied.Kind.ITEM) showItem(copied);
  }

  /** Ein Klick auf „Kopieren“ legt den Suchtext für den Händler in die Zwischenablage. Einfügen muss ihn der Spieler selbst. */
  void copySearch(String text) {
    copy(text, "Suchtext kopiert. Klick beim Händler unten in das Suchfeld und drück Strg+V.");
  }

  /** Legt einen Text in die Zwischenablage, den der Spieler gerade vor sich sieht. */
  void copy(String text, String done) {
    if (Clip.write(text)) messages.done(done);
    else messages.hint("Kopieren ging gerade nicht. Versuch es noch einmal.");
    refresh();
  }

  /** Darf Vadem bei Tasten des Spiels nachsehen? Die Antwort gilt für beides, einzeln lässt es sich in den Einstellungen ändern. */
  void allowKeys(boolean allowed) {
    panels.reset();
    if (allowed) settings.change(Map.of("platzmachen", "1", "gegenstaende", "1", "kopiertes", "1"));
    else settings.set("platzmachen", 0);
    forgetCopy();
    keys.apply();
    refresh();
  }

  private void keysChanged() {
    forgetCopy();
    panels.reset();
    refresh();
  }

  void toggleKeys(String key) {
    settings.set(key, settings.get(key, 0) == 1 ? 0 : 1);
    forgetCopy();
    panels.reset();
    keys.apply();
    refresh();
  }

  /** Zeigt, was über das Kopierte zu sagen ist: ein Gegenstand, ein ganzer Charakter oder warum gerade nichts davon da ist. */
  void showItem(Copied copied) {
    panels.park(false);
    guideOn = true;
    if (copied.kind() == Copied.Kind.CODE || copied.kind() == Copied.Kind.BUILD_LINK) guideWindow.showCharacter(copied);
    else guideWindow.showItem(copied);
  }

  /** Ein Klick auf „Einfügen“ liest die Zwischenablage genau einmal. */
  void pasteCharacter() {
    guideWindow.showCharacter(Clip.read());
  }

  // ---------- Zugriff für die Fenster ----------

  Messages messages() {
    return messages;
  }

  Panels panels() {
    return panels;
  }

  Settings settings() {
    return settings;
  }

  Session session() {
    return session;
  }

  Hero hero() {
    return session.hero();
  }

  Progress progress() {
    return hero().progress();
  }

  Route route() {
    return new Route(guide, progress());
  }

  void remember(String command) {
    session.remember(command);
  }

  Belongings own() {
    return own;
  }

  Builds builds() {
    return builds;
  }

  Build build() {
    return builds.current();
  }

  Advice advice() {
    return new Advice(this);
  }

  Importer importer() {
    return new Importer(this);
  }

  Keys keys() {
    return keys;
  }

  Opener opener() {
    return opener;
  }

  Guide guide() {
    return guide;
  }

  Tree tree() {
    return tree;
  }

  Perils perils() {
    return perils;
  }

  Tiers tiers() {
    return tiers;
  }

  Gems gems() {
    return gems;
  }

  GearCheck gearCheck() {
    return gearCheck;
  }

  Terms terms() {
    return terms;
  }

  Names names() {
    return names;
  }

  Purpose purpose() {
    return new Purpose(guide, names);
  }

  Maps maps() {
    return maps;
  }

  GuideWindow guideWindow() {
    return guideWindow;
  }

  MapWindow mapWindow() {
    return mapWindow;
  }
}
