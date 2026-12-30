package vadem;

import java.awt.EventQueue;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** Tasten des Spiels: Das Fenster rückt zur Seite und wieder zurück, im Chat sind Buchstaben nur Buchstaben, und ohne Erlaubnis geschieht nichts. Dazu die Suche nach dem Log. */
public class PanelsTest {
  private static final Rectangle SCREEN = new Rectangle(0, 0, 1920, 1080);

  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    EventQueue.invokeAndWait(() -> {
      try {
        aside();
        clearance();
        returnToPlace();
        chat();
        question();
        moves();
        letters();
        tapped();
        logs();
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });
    System.out.println("Alles stimmt");
    System.exit(0);
  }

  private static void same(Object wanted, Object found, String what) {
    Checks.check(wanted.equals(found), what + ": " + found);
  }

  private static Panels.Panel panel(String id) {
    return Panels.ALL.stream().filter(p -> p.id().equals(id)).findFirst().orElseThrow();
  }

  private static int x(Panels panels, int x) {
    return panels.beside(new Rectangle(x, 8, 368, 600), SCREEN, 100);
  }

  private static void aside() {
    System.out.println("-- Zur Seite rücken");
    var panels = new Panels();
    same(8, x(panels, 8), "Ist nichts offen, bleibt es links");
    panels.toggle(panel("inventar"));
    same(8, x(panels, 8), "Das Inventar ist rechts, links stört es nicht");
    same(1920 - 666 - 8 - 368, panels.beside(new Rectangle(1500, 8, 368, 600), SCREEN, 0), "Ohne Zusatzabstand direkt neben das Inventar");
    same(212, x(panels, 1500), "Neben dem Inventar bleibt Platz für den Gegenstandstext");
    panels.toggle(panel("charakter"));
    same(666 + 8, x(panels, 8), "Links rückt es rechts neben das Charakterfenster");
    panels.toggle(panel("skills"));
    same(666 + 8, x(panels, 8), "Die Skills ersetzen das Charakterfenster");
    panels.toggle(panel("skills"));
    panels.toggle(panel("inventar"));
    Checks.check(!panels.isOpen(), "Dieselbe Taste schließt wieder");
    panels.toggle(panel("charakter"));
    panels.toggle(panel("passivbaum"));
    same(8, x(panels, 8), "Am Rand bleibt das Fenster");
    same(1544, x(panels, 850), "Die Mitte des Passivbaums bleibt frei");
    Checks.check(!panels.toggle(panel("inventar")), "Im Suchfeld des Passivbaums zählt ein I nicht");
    Checks.check(panels.escape() && !panels.isOpen(), "Esc schließt alles");
    Checks.check(!panels.escape(), "Esc ohne offenes Fenster ändert nichts");
    var narrow = new Rectangle(0, 0, 1280, 1024);
    panels.toggle(panel("inventar"));
    panels.toggle(panel("charakter"));
    int middle = panels.beside(new Rectangle(8, 8, 368, 600), narrow, 100);
    same((1280 - 368) / 2, middle, "Ist in der Mitte zu wenig Platz, steht es genau dort");
  }

  private static void clearance() {
    var panels = new Panels();
    panels.toggle(panel("inventar"));
    for (int origin : List.of(-2560, 0, 2560)) {
      for (int width : List.of(368, 460, 552, 620, 775, 930, 780, 975, 1170)) {
        for (int extra = -1; extra <= 1; extra++) {
          var screen = new Rectangle(origin, -100, 2 * 666 + width + 16 + extra, 1080);
          var window = new Rectangle(origin + screen.width - width - 8, 8, width, 600);
          same(origin + 8 + Math.max(0, extra), panels.beside(window, screen, 100), "Genau zwei Inventarbreiten");
          same(origin + 8 + 666 + extra, panels.beside(window, screen, 0), "Nur das Inventar");
          same(origin + 8, panels.beside(window, screen, 200), "Breiter Text");
        }
      }
    }
    var wide = new Rectangle(-2560, 0, 2560, 1440);
    var window = new Rectangle(-376, 8, 368, 600);
    same(-376 - 2 * 887, panels.beside(window, wide, 100), "Zweiter Monitor links");
    panels.toggle(panel("rechts1"));
    same(-376 - 887, panels.beside(window, wide, 100), "Anderes Menü ohne Zusatzbreite");
    panels.toggle(panel("inventar"));
    panels.toggle(panel("charakter"));
    same(674, x(panels, 1544), "Das linke Menü hat Vorrang vor der Zusatzbreite");
    panels.enter();
    panels.restore();
    Checks.check(!panels.toggle(panel("inventar")), "Zurückstellen schließt keinen Chat");
  }

  private static void returnToPlace() throws Exception {
    var rig = rig();
    var app = rig.app;
    var guide = app.guideWindow().window();
    var map = app.mapWindow();
    app.allowKeys(true);
    rig.zone("G1_11", 11, 2);
    rig.click("platz");
    stands(rig, 1544, "Zweiter Platz am rechten Rand");
    boolean visible = map.window().isVisible();
    press(rig, KeyEvent.VK_I, false);
    stands(rig, 64, "Platz für Inventar und Text");
    Checks.check(!map.window().isVisible(), "Karte weicht");
    rig.click("Anderer Rand");
    stands(rig, 1544, "Vorübergehend ganz rechts");
    rig.click("Anderer Rand");
    stands(rig, 8, "Ganz links");
    rig.click("Nur Leiste");
    app.refresh();
    same(180, guide.bounds().width, "Nur die Leiste bleibt");
    rig.click("Weiterlesen");
    stands(rig, 8, "Wieder am gewählten Rand");
    rig.click("Wie vorher");
    stands(rig, 1544, "Nach Schließen mit der Maus");
    same(visible, map.window().isVisible(), "Die Karte ist wieder wie vorher");
    press(rig, KeyEvent.VK_I, false);
    rig.click("regler");
    rig.click("Platz für Itemtext links");
    same(75, app.settings().itemSpace(), "Eine Stufe weniger");
    stands(rig, 249, "Der Abstand ändert sich sofort");
    rig.click("regler");
    rig.click("Nur Leiste");
    app.onKey("anleitung");
    rig.line("[WINDOW] Lost focus");
    press(rig, KeyEvent.VK_I, false);
    rig.line("[WINDOW] Gained focus");
    Checks.check(!guide.isVisible() && !app.panels().isAside(), "Absichtlich ausgeblendet bleibt ausgeblendet");
    app.onKey("anleitung");
    stands(rig, 1544, "Nach Fensterwechsel kein vermutetes Inventar");
    press(rig, KeyEvent.VK_I, false);
    map.setEditing(true);
    app.refresh();
    Checks.check(map.window().isVisible(), "Zum Verschieben bleibt die Karte erreichbar");
    rig.click("Nur Leiste");
    Checks.check(!map.window().isVisible(), "Auch beim Bearbeiten bleibt nur die Leiste");
    var again = new Rig(Rig.copy(rig.data), rig.log, true);
    same(75, again.app.settings().itemSpace(), "Abstand bleibt nach Neustart");
    stands(again, 1544, "Kein vorübergehender Platz gespeichert");
    same(368, again.app.guideWindow().window().bounds().width, "Leiste nicht gespeichert");
    press(rig, KeyEvent.VK_ESCAPE, false);
    stands(rig, 1544, "Esc beendet auch die Leiste");
    app.settings().set("inventar.abstand", 400);
    same(200, app.settings().itemSpace(), "Obergrenze");
    app.settings().set("inventar.abstand", -25);
    same(0, app.settings().itemSpace(), "Untergrenze");
  }

  private static void chat() {
    System.out.println("-- Chat");
    var panels = new Panels();
    panels.enter();
    Checks.check(!panels.toggle(panel("inventar")), "Beim Schreiben im Chat öffnet I nichts");
    panels.enter();
    Checks.check(panels.toggle(panel("inventar")), "Danach wieder");
    panels.enter();
    Checks.check(!panels.escape() && panels.isOpen(), "Esc schließt zuerst den Chat");
    Checks.check(panels.escape(), "und beim zweiten Mal das Inventar");
  }

  private static Rig rig() throws Exception {
    var rig = new Rig(Files.createTempDirectory("stand"), Files.createTempDirectory("log").resolve("Client.txt"), true);
    rig.app.allowUpdates(false);
    rig.zone("G1_2", 2, 1);
    rig.rise("Talvi", "Ranger", 2, 4);
    rig.line("[WINDOW] Gained focus");
    return rig;
  }

  /** Der Bildschirm im Test meldet einen neuen Platz manchmal erst nach einem Augenblick zurück. */
  private static void stands(Rig rig, int x, String what) throws Exception {
    var window = rig.app.guideWindow().window();
    for (int i = 0; i < 40 && window.bounds().x != x; i++) Thread.sleep(50);
    same(x, window.bounds().x, what);
  }

  private static void press(Rig rig, int code, boolean control) {
    rig.app.onPress(new Keys.Press(code, control));
  }

  private static void question() throws Exception {
    System.out.println("-- Frage");
    var rig = rig();
    rig.has(false, "zur Seite rücken, wenn");
    rig.zone("G1_town", 15, 2);
    rig.has(true, "zur Seite rücken, wenn");
    Shots.save(Shots.shot(rig.app, false), "tasten-frage");
    int x = rig.app.guideWindow().window().bounds().x;
    press(rig, KeyEvent.VK_C, false);
    stands(rig, x, "Ohne Antwort geschieht nichts");
    Checks.check(!rig.app.settings().showsCopied() && !rig.app.settings().mayReadItems(), "Auch die Zwischenablage ist zu");
    rig.click("Lieber nicht");
    rig.has(false, "zur Seite rücken, wenn");
    press(rig, KeyEvent.VK_C, false);
    stands(rig, x, "Bei Nein auch nicht");
    Checks.check(!rig.app.settings().makesRoom() && !rig.app.settings().showsCopied(), "Nein gilt für beides");
  }

  private static void moves() throws Exception {
    System.out.println("-- Im Fenster");
    var rig = rig();
    rig.zone("G1_town", 15, 2);
    rig.click("Einschalten");
    Checks.check(rig.app.settings().makesRoom() && rig.app.settings().showsCopied(), "Ja gilt für beides");
    Checks.check(!rig.app.keys().howTo().contains("F6"), "Zum Prüfen reicht Strg+C: " + rig.app.keys().howTo());
    var window = rig.app.guideWindow().window();
    int x = window.bounds().x;
    press(rig, KeyEvent.VK_C, false);
    stands(rig, 1200 * 986 / 1600 + 1 + 8, "Bei C rückt das Fenster nach rechts");
    press(rig, KeyEvent.VK_C, false);
    stands(rig, x, "und danach zurück");
    press(rig, KeyEvent.VK_C, false);
    rig.zone("G1_2", 2, 3);
    stands(rig, x, "Im nächsten Gebiet steht es wieder an seinem Platz");
    press(rig, KeyEvent.VK_C, false);
    press(rig, KeyEvent.VK_ESCAPE, false);
    stands(rig, x, "Nach Esc auch");
    press(rig, KeyEvent.VK_I, true);
    Checks.check(!rig.app.panels().isOpen(), "Strg+I ist etwas anderes");
    press(rig, KeyEvent.VK_C, false);
    window.moveTo(new java.awt.Point(900, 40));
    rig.app.savePlace("anleitung", window);
    press(rig, KeyEvent.VK_ESCAPE, false);
    rig.app.refresh();
    stands(rig, 900, "Wer es dabei selbst verschiebt, findet es dort wieder");
    rig.app.toggleKeys("platzmachen");
    rig.app.resetWindows();
    press(rig, KeyEvent.VK_C, false);
    stands(rig, x, "Ausgeschaltet bleibt es stehen");
  }

  private static void letters() throws Exception {
    System.out.println("-- Tasten einstellen");
    var rig = rig();
    rig.app.allowKeys(true);
    rig.app.guideWindow().openSettings();
    rig.has(true, "Passivbaum");
    Shots.save(Shots.shot(rig.app, false), "tasten-einstellungen");
    var keys = rig.app.keys();
    for (var extra : Panels.ALL) if (extra.usual() == 0) same(0, keys.letter(extra), "Zusatzbelegung aus");
    keys.changeLetter(panel("links1"), 1);
    same(panel("links1"), keys.panel(KeyEvent.VK_A), "Zusatzbelegung gilt");
    press(rig, KeyEvent.VK_A, false);
    Checks.check(rig.app.panels().isOpen(), "Extra-Fenster geöffnet");
    keys.changeLetter(panel("links1"), -1);
    Checks.check(!rig.app.panels().isOpen(), "Umbelegen setzt Fenster zurück");
    keys.changeLetter(panel("inventar"), 1);
    same("J", "" + (char) keys.letter(panel("inventar")), "Eine Taste weiter");
    keys.changeLetter(panel("skills"), -1);
    keys.changeLetter(panel("skills"), -1);
    keys.changeLetter(panel("skills"), -1);
    same("D", "" + (char) keys.letter(panel("skills")), "Zurück");
    keys.changeLetter(panel("skills"), -1);
    same("B", "" + (char) keys.letter(panel("skills")), "C ist schon vergeben und wird übersprungen");
    keys.changeLetter(panel("skills"), -1);
    keys.changeLetter(panel("skills"), -1);
    same(0, keys.letter(panel("skills")), "Vor A kommt keine");
    Checks.check(keys.panel(0) == null, "Keine Taste öffnet nichts");
    press(rig, KeyEvent.VK_J, false);
    Checks.check(rig.app.panels().isOpen(), "Die neue Taste gilt");
    keys.changeLetter(panel("rechts2"), -1);
    same(panel("rechts2"), keys.panel(KeyEvent.VK_0), "Ziffer kann ein Menü öffnen");
    keys.changeLetter(panel("voll2"), -1);
    same(panel("voll2"), keys.panel(KeyEvent.VK_9), "Vergebene Ziffer übersprungen");
    press(rig, KeyEvent.VK_0, false);
    Checks.check(rig.app.panels().isOpen(), "Gewählte Ziffer wirkt");
    press(rig, KeyEvent.VK_ESCAPE, false);
    Checks.check(!rig.app.panels().isOpen(), "Esc schließt zusätzliches Fenster");
  }

  private static final Map<Integer, Integer> KEYBOARD = new HashMap<>();
  private static final Set<Integer> ASKED = new TreeSet<>();

  /** Steht hier für GetAsyncKeyState von Windows. */
  static short state(int code) {
    ASKED.add(code);
    return KEYBOARD.getOrDefault(code, 0).shortValue();
  }

  private static void tapped() throws Exception {
    System.out.println("-- Nachsehen, welche Taste gedrückt ist");
    var presses = new ArrayList<Keys.Press>();
    var keyboard = new Native(k -> { }, presses::add);
    var state = MethodHandles.lookup().findStatic(PanelsTest.class, "state", MethodType.methodType(short.class, int.class));
    var down = new HashMap<Integer, Boolean>();
    int held = 0x8000;
    try {
      keyboard.look(state, down);
      keyboard.watch(Set.of(KeyEvent.VK_I, KeyEvent.VK_C));
      keyboard.look(state, down);
      Checks.check(ASKED.isEmpty(), "Ohne Erlaubnis und solange das Spiel nicht vorn ist, fragt es Windows nach keiner Taste");
      keyboard.setActive(true);
      KEYBOARD.put(KeyEvent.VK_I, 1);
      keyboard.look(state, down);
      same(List.of(), presses, "Was vorher getippt wurde, zählt nicht");
      same(Set.of(KeyEvent.VK_I, KeyEvent.VK_C, 0x11, 0x12), ASKED, "Gefragt wird nur nach den erlaubten Tasten, Strg und Alt");
      KEYBOARD.put(KeyEvent.VK_I, held);
      keyboard.look(state, down);
      keyboard.look(state, down);
      same(1, presses.size(), "Gedrückt halten zählt einmal");
      KEYBOARD.put(KeyEvent.VK_I, 0);
      keyboard.look(state, down);
      KEYBOARD.put(KeyEvent.VK_I, 1);
      keyboard.look(state, down);
      same(2, presses.size(), "Ein ganz kurzer Druck zählt auch");
      KEYBOARD.put(KeyEvent.VK_I, 0);
      KEYBOARD.put(0x11, held);
      KEYBOARD.put(KeyEvent.VK_C, held);
      keyboard.look(state, down);
      Checks.check(presses.getLast().isCopy(), "C mit Strg ist Kopieren");
      KEYBOARD.clear();
      keyboard.look(state, down);
      KEYBOARD.put(0x12, held);
      KEYBOARD.put(KeyEvent.VK_I, held);
      keyboard.look(state, down);
      same(3, presses.size(), "Mit Alt zählt es nicht");
      KEYBOARD.clear();
      keyboard.stopWatching();
      ASKED.clear();
      KEYBOARD.put(KeyEvent.VK_I, held);
      keyboard.look(state, down);
      Checks.check(ASKED.isEmpty() && presses.size() == 3, "Steht nicht fest, ob das Spiel vorn ist, fragt es auch nach keiner Taste");
      keyboard.setActive(true);
      keyboard.look(state, down);
      same(3, presses.size(), "Und was in der Zwischenzeit gedrückt wurde, zählt nicht nachträglich");
      KEYBOARD.clear();
      keyboard.setActive(false);
      keyboard.look(state, down);
      ASKED.clear();
      KEYBOARD.put(KeyEvent.VK_I, held);
      keyboard.look(state, down);
      Checks.check(ASKED.isEmpty() && presses.size() == 3, "Ist das Spiel nicht mehr vorn, sieht es nicht mehr nach");
    } catch (Exception e) {
      throw e;
    } catch (Throwable e) {
      throw new RuntimeException(e);
    }
  }

  private static void logs() throws Exception {
    System.out.println("-- Log suchen");
    var drive = Files.createTempDirectory("laufwerk");
    Checks.check(GameLog.on(drive) == null, "Ohne Spiel gibt es kein Log");
    var steam = Files.createDirectories(drive.resolve("Program Files (x86)/Steam/steamapps"));
    var library = Files.createTempDirectory("bibliothek");
    Files.writeString(steam.resolve("libraryfolders.vdf"), "\"0\"\n{\n  \"path\"  \"" + library + "\"\n}\n");
    var logs = Files.createDirectories(library.resolve("steamapps/common/Path of Exile 2/logs"));
    var latest = Files.writeString(logs.resolve("LatestClient.txt"), "");
    same(latest, GameLog.on(drive), "Gibt es nur das Log der letzten Sitzung, nimmt es das");
    var full = Files.writeString(logs.resolve("Client.txt"), "");
    same(full, GameLog.on(drive), "Sonst immer das ganze");
    var other = Files.createTempDirectory("laufwerk");
    for (String place : List.of("SteamLibrary/steamapps/common/Path of Exile 2", "Games/Grinding Gear Games/Path of Exile 2", "Spiele/Path of Exile 2")) {
      var root = Files.createTempDirectory(other, "d");
      Path log = Files.createDirectories(root.resolve(place).resolve("logs")).resolve("Client.txt");
      Files.writeString(log, "");
      same(log, GameLog.on(root), "Auch auf anderen Laufwerken unter " + place);
    }
  }
}
