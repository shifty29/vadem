package vadem;

import java.awt.EventQueue;
import java.awt.event.KeyEvent;
import java.util.HashSet;
import java.util.List;
import java.util.function.Consumer;

/** Welche F-Taste was auslöst und welche Taste im Spiel welches Fenster öffnet. Bei Windows kümmert sich {@link Native} darum. */
final class Keys {
  /** Die Aktionen in der Reihenfolge, in der sie bei Windows angemeldet sind, mit ihrer üblichen Taste. */
  private static final List<String> ACTIONS = List.of("karte", "anleitung", "gegenstand", "platz");
  /** Den zweiten Platz gibt es auch mit der Maus, deshalb hat er am Anfang keine Taste. */
  private static final List<Integer> USUAL = List.of(7, 8, 6, 0);

  /**
   * Eine Taste, 0 heißt keine. Windows meldet eine Taste nicht, solange Strg noch gedrückt ist. Bei loose zählt sie auch dann, denn
   * nach Strg+C ist der Finger oft noch darauf.
   */
  record Hotkey(int code, boolean loose) {}

  /** Eine Taste, die der Spieler im Spiel gedrückt hat, mit oder ohne Strg. */
  record Press(int code, boolean control) {
    boolean isCopy() {
      return control && code == KeyEvent.VK_C;
    }
  }

  /** Bei Windows hat Enter eine andere Nummer als in Java. Bei Esc und den Buchstaben sind sie gleich. */
  static final int ENTER = 0x0D;

  private final Settings settings;
  private final Native keyboard;
  private final Runnable changed;
  private volatile int generation;

  Keys(Settings settings, Consumer<String> onKey, Consumer<Press> onPress, Runnable changed) {
    this.settings = settings;
    this.changed = changed;
    keyboard = new Native(key -> dispatch(() -> onKey.accept(ACTIONS.get(key))), press -> dispatch(() -> onPress.accept(press)));
    apply();
  }

  /** Eine schon eingereihte Taste gehört noch zur alten Belegung oder Sitzung. */
  private void dispatch(Runnable action) {
    int before = generation;
    EventQueue.invokeLater(() -> {
      if (before == generation) action.run();
    });
  }

  void discardPending() {
    generation++;
  }

  /** 0 heißt keine Taste, sonst F1 bis F12. */
  int number(String action) {
    return settings.get("taste." + action, USUAL.get(ACTIONS.indexOf(action)));
  }

  /** So prüft man ein Teil, in einer Zeile, mit der Taste, die wirklich eingestellt ist. */
  String howTo() {
    return "Maus im Spiel aufs Teil halten › Strg+C" + (settings.showsCopied() ? "." : " › Tasten loslassen › " + name("gegenstand") + ".");
  }

  /** „F6“, oder was da steht, solange keine Taste ausgewählt ist. */
  String name(String action) {
    return number(action) == 0 ? "deine Taste dafür" : "F" + number(action);
  }

  /** Warum eine Taste gerade nichts tun kann, leer, wenn nichts dagegen spricht oder Vadem es nicht sicher weiß. */
  String trouble(String action) {
    if (action.equals("gegenstand") && settings.showsCopied() && !keyboard.isBroken()) return "";
    if (number(action) == 0) return "Für diese Prüfung ist keine Taste ausgewählt.";
    if (keyboard.isBroken()) return "Windows lässt Vadem gerade gar keine Taste anmelden. Starte Vadem neu.";
    return keyboard.isRefused(ACTIONS.indexOf(action)) ? name(action) + " ist blockiert, ein anderes Programm benutzt sie schon." : "";
  }

  void change(String action, int step) {
    var taken = ACTIONS.stream().filter(a -> !a.equals(action)).map(this::number).toList();
    int next = number(action);
    do {
      next = Math.floorMod(next + step, 13);
    } while (next != 0 && taken.contains(next));
    settings.set("taste." + action, next);
    apply();
    changed.run();
  }

  /** Meldet die Tasten so an, wie sie jetzt eingestellt sind. */
  void apply() {
    discardPending();
    keyboard.setKeys(ACTIONS.stream().map(a -> new Hotkey(a.equals("gegenstand") && !settings.mayReadItems() ? 0 : code(number(a)), a.equals("gegenstand"))).toList());
    var watched = new HashSet<Integer>();
    if (settings.makesRoom()) {
      Panels.ALL.stream().map(this::letter).filter(c -> c != 0).forEach(watched::add);
      watched.addAll(List.of(ENTER, KeyEvent.VK_ESCAPE));
    }
    if (settings.showsCopied()) watched.add(KeyEvent.VK_C);
    keyboard.watch(watched);
  }

  // ---------- Tasten des Spiels ----------

  private static final String MENU_KEYS = "\0ABCDEFGHIJKLMNOPQRSTUVWXYZ1234567890";

  /** Die gewählte einzelne Taste. Nur die ausdrücklich zugeordneten Tasten werden beobachtet. */
  int letter(Panels.Panel panel) {
    int key = settings.get("spieltaste." + panel.id(), panel.usual());
    return MENU_KEYS.indexOf(key) > 0 ? key : 0;
  }

  Panels.Panel panel(int code) {
    return Panels.ALL.stream().filter(p -> code != 0 && letter(p) == code).findFirst().orElse(null);
  }

  void changeLetter(Panels.Panel panel, int step) {
    int index = MENU_KEYS.indexOf(letter(panel));
    do {
      index = Math.floorMod(index + step, MENU_KEYS.length());
    } while (index != 0 && panel(MENU_KEYS.charAt(index)) != null);
    settings.set("spieltaste." + panel.id(), (int) MENU_KEYS.charAt(index));
    apply();
    changed.run();
  }

  /** Tasten gelten nur, solange das Spiel vorn ist. */
  void setActive(boolean active) {
    discardPending();
    keyboard.setActive(active);
  }

  /** Ob das Spiel noch vorn ist, steht gerade nicht fest. */
  void stopWatching() {
    discardPending();
    keyboard.stopWatching();
  }

  /** Alle Tasten, die Windows sicher abgelehnt hat, zum Beispiel „F7“. */
  List<String> refused() {
    return ACTIONS.stream().filter(a -> number(a) != 0 && keyboard.isRefused(ACTIONS.indexOf(a))).map(this::name).toList();
  }

  private static int code(int number) {
    return number == 0 ? 0 : KeyEvent.VK_F1 + number - 1;
  }
}
