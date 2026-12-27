package vadem;

import java.awt.EventQueue;
import java.awt.event.KeyEvent;
import java.util.List;
import java.util.function.Consumer;

/** Welche F-Taste was auslöst. Bei Windows meldet sie {@link Native} an. */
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

  private final Settings settings;
  private final Native keyboard;
  private final Runnable changed;

  Keys(Settings settings, Consumer<String> onKey, Runnable changed) {
    this.settings = settings;
    this.changed = changed;
    keyboard = new Native(key -> EventQueue.invokeLater(() -> onKey.accept(ACTIONS.get(key))));
    apply();
  }

  /** 0 heißt keine Taste, sonst F1 bis F12. */
  int number(String action) {
    return settings.get("taste." + action, USUAL.get(ACTIONS.indexOf(action)));
  }

  /** So prüft man ein Teil, in einer Zeile, mit der Taste, die wirklich eingestellt ist. */
  String howTo() {
    return "Maus im Spiel aufs Teil halten › Strg+C › Tasten loslassen › " + name("gegenstand") + ".";
  }

  /** „F6“, oder was da steht, solange keine Taste ausgewählt ist. */
  String name(String action) {
    return number(action) == 0 ? "deine Taste dafür" : "F" + number(action);
  }

  /** Warum eine Taste gerade nichts tun kann, leer, wenn nichts dagegen spricht oder Vadem es nicht sicher weiß. */
  String trouble(String action) {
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
    keyboard.setKeys(ACTIONS.stream().map(a -> new Hotkey(a.equals("gegenstand") && !settings.mayReadItems() ? 0 : code(number(a)), a.equals("gegenstand"))).toList());
  }

  /** Tasten gelten nur, solange das Spiel vorn ist. */
  void setActive(boolean active) {
    keyboard.setActive(active);
  }

  /** Alle Tasten, die Windows sicher abgelehnt hat, zum Beispiel „F7“. */
  List<String> refused() {
    return ACTIONS.stream().filter(a -> number(a) != 0 && keyboard.isRefused(ACTIONS.indexOf(a))).map(this::name).toList();
  }

  private static int code(int number) {
    return number == 0 ? 0 : KeyEvent.VK_F1 + number - 1;
  }
}
