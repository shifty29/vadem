package vadem;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * Drei Dinge, die Java unter Windows nicht selbst kann: Mausklicks durch die eigene Karte hindurchlassen, bis zu vier Tasten
 * für die eigenen Fenster anmelden und, wenn der Spieler das erlaubt hat, bei einer Handvoll Tasten des Spiels nachsehen, ob sie
 * gerade gedrückt sind. Es werden nie Tasten oder Klicks erzeugt, und fremde Fenster werden nicht angefasst.
 */
final class Native {
  private static final int EX_STYLE = -20;
  private static final long LAYERED = 0x80000;
  private static final long TRANSPARENT = 0x20;
  private static final int HOTKEY = 0x0312;
  private static final int NO_REPEAT = 0x4000;
  private static final int CONTROL = 2;
  /** Nummern ab hier sind dieselben Tasten bei gedrücktem Strg. */
  private static final int WITH_CONTROL = 100;
  private static final int REMOVE = 1;
  private static final int CONTROL_KEY = 0x11;
  private static final int ALT_KEY = 0x12;
  /** So oft sieht es nach: selten, solange es nur auf angemeldete Tasten wartet, und öfter, wenn ein kurzer Druck nicht entgehen soll. */
  private static final int CALM = 50;
  private static final int ALERT = 25;
  private static final boolean WINDOWS = System.getProperty("os.name").startsWith("Windows");

  private final IntConsumer onKey;
  private final Consumer<Keys.Press> onPress;
  private volatile List<Keys.Hotkey> wanted = List.of();
  /** Die Tasten des Spiels, bei denen es nachsieht. Leer, solange der Spieler das nicht erlaubt hat. */
  private volatile Set<Integer> watched = Set.of();
  private volatile boolean active;
  private volatile boolean isWatching;
  /** Die Nummern der Tasten, die Windows abgelehnt hat, weil ein anderes Programm sie schon hat. */
  private volatile Set<Integer> refused = Set.of();
  private volatile boolean isBroken;

  Native(IntConsumer onKey, Consumer<Keys.Press> onPress) {
    this.onKey = onKey;
    this.onPress = onPress;
    if (WINDOWS) Thread.ofPlatform().daemon().name("Tasten").start(this::listen);
  }

  /** Die Position in der Liste ist die Nummer der Aktion. */
  void setKeys(List<Keys.Hotkey> keys) {
    wanted = List.copyOf(keys);
  }

  /** Bei diesen Tasten und bei keiner anderen sieht es nach. Das Spiel bekommt sie wie immer. */
  void watch(Set<Integer> codes) {
    watched = Set.copyOf(codes);
  }

  /** Tasten gelten nur, solange das Spiel vorn ist. */
  void setActive(boolean active) {
    this.active = active;
    isWatching = active;
  }

  /** Bis das Spiel wieder meldet, dass es vorn ist, sieht Vadem bei keiner Taste nach. Die angemeldeten bleiben, denn die drückt der Spieler eigens für Vadem. */
  void stopWatching() {
    isWatching = false;
  }

  /** Hat Windows genau diese Taste abgelehnt? Solange das Spiel noch nie vorn war, steht das nicht fest. */
  boolean isRefused(int action) {
    return refused.contains(action);
  }

  /** Lassen sich Tasten hier überhaupt nicht anmelden? */
  boolean isBroken() {
    return isBroken;
  }

  private void listen() {
    try (var arena = Arena.ofConfined()) {
      var register = function("RegisterHotKey", ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT);
      var unregister = function("UnregisterHotKey", ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT);
      var peek = function("PeekMessageW", ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT);
      var state = function("GetAsyncKeyState", ValueLayout.JAVA_SHORT, ValueLayout.JAVA_INT);
      var message = arena.allocate(48, 8);
      var down = new HashMap<Integer, Boolean>();
      List<Keys.Hotkey> current = List.of();
      while (true) {
        List<Keys.Hotkey> next = active ? wanted : List.of();
        if (!next.equals(current)) {
          for (int i = 0; i < current.size(); i++) if (current.get(i).code() != 0) {
            int0(unregister.invoke(MemorySegment.NULL, i));
            if (current.get(i).loose()) int0(unregister.invoke(MemorySegment.NULL, i + WITH_CONTROL));
          }
          var failed = new HashSet<Integer>();
          for (int i = 0; i < next.size(); i++) if (next.get(i).code() != 0) {
            if (int0(register.invoke(MemorySegment.NULL, i, NO_REPEAT, next.get(i).code())) == 0) failed.add(i);
            // Geht es nur mit Strg nicht, ist das kein Grund für eine Meldung. Ohne Strg gilt die Taste ja.
            if (next.get(i).loose()) int0(register.invoke(MemorySegment.NULL, i + WITH_CONTROL, NO_REPEAT | CONTROL, next.get(i).code()));
          }
          // Ist das Spiel nicht vorn, ist gar keine Taste angemeldet. Was zuletzt abgelehnt wurde, gilt dann weiter.
          if (!next.isEmpty()) refused = Set.copyOf(failed);
          current = next;
        }
        while (int0(peek.invoke(message, MemorySegment.NULL, HOTKEY, HOTKEY, REMOVE)) != 0)
          onKey.accept((int) message.get(ValueLayout.JAVA_LONG, 16) % WITH_CONTROL);
        look(state, down);
        Thread.sleep(down.isEmpty() ? CALM : ALERT);
      }
    } catch (Throwable e) {
      isBroken = true;
    }
  }

  /**
   * Sieht bei den erlaubten Tasten nach, welche seit dem letzten Mal dazugekommen ist. Was gedrückt wurde, während das Spiel nicht vorn war,
   * zählt nicht: Beim ersten Blick danach merkt es sich nur den Stand.
   */
  void look(MethodHandle state, Map<Integer, Boolean> down) throws Throwable {
    var codes = active && isWatching ? watched : Set.<Integer>of();
    if (codes.isEmpty()) {
      down.clear();
      return;
    }
    boolean isFirst = !down.keySet().equals(codes);
    if (isFirst) down.clear();
    // Bit 0 heißt: seit dem letzten Nachsehen kurz gedrückt, auch wenn die Taste schon wieder oben ist.
    boolean control = (short) state.invoke(CONTROL_KEY) != 0;
    boolean alt = (short) state.invoke(ALT_KEY) != 0;
    for (int code : codes) {
      short now = (short) state.invoke(code);
      boolean was = !isFirst && down.get(code);
      down.put(code, now < 0);
      if (!isFirst && !was && now != 0 && (control || !alt)) onPress.accept(new Keys.Press(code, control));
    }
  }

  /** Lässt Mausklicks durch das eigene Fenster mit diesem Titel hindurch oder wieder nicht. */
  static void setClickThrough(String ownTitle, boolean on) {
    if (!WINDOWS) return;
    try (var arena = Arena.ofConfined()) {
      var find = function("FindWindowW", ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS);
      var get = function("GetWindowLongPtrW", ValueLayout.JAVA_LONG, ValueLayout.ADDRESS, ValueLayout.JAVA_INT);
      var set = function("SetWindowLongPtrW", ValueLayout.JAVA_LONG, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_LONG);
      var window = (MemorySegment) find.invoke(MemorySegment.NULL, arena.allocateFrom(ownTitle, StandardCharsets.UTF_16LE));
      if (window.equals(MemorySegment.NULL)) return;
      long style = (long) get.invoke(window, EX_STYLE);
      long next = on ? style | LAYERED | TRANSPARENT : style & ~TRANSPARENT;
      if (next != style) set.invoke(window, EX_STYLE, next);
    } catch (Throwable e) {
      throw new IllegalStateException("Fenstereinstellung nicht möglich", e);
    }
  }

  private static int int0(Object value) {
    return (int) value;
  }

  private static MethodHandle function(String name, ValueLayout result, ValueLayout... arguments) {
    var library = SymbolLookup.libraryLookup("user32", Arena.global());
    return Linker.nativeLinker().downcallHandle(library.findOrThrow(name), FunctionDescriptor.of(result, arguments));
  }
}
