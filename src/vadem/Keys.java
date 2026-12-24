package vadem;

import java.awt.EventQueue;
import java.awt.event.KeyEvent;
import java.util.List;
import java.util.function.Consumer;

/** Welche F-Taste was auslöst. Bei Windows meldet sie {@link Native} an. */
final class Keys {
  /** Die Aktionen in der Reihenfolge, in der sie bei Windows angemeldet sind, mit ihrer üblichen Taste. */
  private static final List<String> ACTIONS = List.of("karte", "anleitung", "gegenstand");
  private static final List<Integer> USUAL = List.of(7, 8, 6);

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

  /** Die Taste mit einem Satzteil davor, zum Beispiel „dann F6“. Ohne Taste steht da, wo man eine auswählt. */
  String press(String action) {
    return number(action) == 0 ? "dann die Taste, die du dafür in den Einstellungen auswählst" : "dann F" + number(action);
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
    keyboard.setKeys(ACTIONS.stream().map(a -> a.equals("gegenstand") && !settings.mayReadItems() ? 0 : code(number(a))).toList());
  }

  /** Tasten gelten nur, solange das Spiel vorn ist. */
  void setActive(boolean active) {
    keyboard.setActive(active);
  }

  boolean isRefused() {
    return keyboard.isRefused();
  }

  private static int code(int number) {
    return number == 0 ? 0 : KeyEvent.VK_F1 + number - 1;
  }
}
