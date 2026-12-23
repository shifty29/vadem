package vadem;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * Zwei Dinge, die Java unter Windows nicht selbst kann, beide nur für die eigenen Fenster: Mausklicks durch
 * die eigene Karte hindurchlassen und bis zu drei Tasten für das eigene Fenster anmelden. Es werden nie Tasten oder
 * Klicks erzeugt, und fremde Fenster werden nicht angefasst.
 */
final class Native {
  private static final int EX_STYLE = -20;
  private static final long LAYERED = 0x80000;
  private static final long TRANSPARENT = 0x20;
  private static final int HOTKEY = 0x0312;
  private static final int NO_REPEAT = 0x4000;
  private static final int REMOVE = 1;
  private static final boolean WINDOWS = System.getProperty("os.name").startsWith("Windows");

  private final IntConsumer onKey;
  private volatile List<Integer> wanted = List.of();
  private volatile boolean active;
  private volatile boolean refused;

  Native(IntConsumer onKey) {
    this.onKey = onKey;
    if (WINDOWS) Thread.ofPlatform().daemon().name("Tasten").start(this::listen);
  }

  /** Virtuelle Tastencodes, 0 heißt keine Taste. Die Position in der Liste ist die Nummer der Aktion. */
  void setKeys(List<Integer> keys) {
    wanted = List.copyOf(keys);
  }

  /** Tasten gelten nur, solange das Spiel vorn ist. */
  void setActive(boolean active) {
    this.active = active;
  }

  boolean isRefused() {
    return refused;
  }

  private void listen() {
    try (var arena = Arena.ofConfined()) {
      var register = function("RegisterHotKey", ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT);
      var unregister = function("UnregisterHotKey", ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT);
      var peek = function("PeekMessageW", ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT);
      var message = arena.allocate(48, 8);
      List<Integer> current = List.of();
      while (true) {
        List<Integer> next = active ? wanted : List.of();
        if (!next.equals(current)) {
          for (int i = 0; i < current.size(); i++) if (current.get(i) != 0) int0(unregister.invoke(MemorySegment.NULL, i));
          boolean failed = false;
          for (int i = 0; i < next.size(); i++)
            if (next.get(i) != 0) failed |= int0(register.invoke(MemorySegment.NULL, i, NO_REPEAT, (int) next.get(i))) == 0;
          refused = failed;
          current = next;
        }
        while (int0(peek.invoke(message, MemorySegment.NULL, HOTKEY, HOTKEY, REMOVE)) != 0)
          onKey.accept((int) message.get(ValueLayout.JAVA_LONG, 16));
        Thread.sleep(50);
      }
    } catch (Throwable e) {
      refused = true;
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
