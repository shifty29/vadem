package vadem;

import java.awt.EventQueue;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Spielt die ganze Kampagne durch: betritt Gebiete, lässt Bosse sprechen und vergleicht nach jeder Station, was das
 * Fenster zeigt, mit einer festgehaltenen Erwartung. Hat sich mit Absicht etwas geändert, schreibt
 * {@code ./test.sh Campaign test/route.txt neu} sie neu, und der Unterschied steht dann in git.
 */
public class Campaign {
  private static final Path EXPECTED = Path.of("test/route-erwartet.txt");

  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    var out = new ArrayList<String>();
    EventQueue.invokeAndWait(() -> {
      try {
        play(args[0], out);
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });
    if (args.length > 1 && args[1].equals("neu")) {
      Files.write(EXPECTED, out);
      System.out.println(out.size() + " Zeilen nach " + EXPECTED + " geschrieben");
      System.exit(0);
    }
    System.exit(compare(Files.readAllLines(EXPECTED), out) ? 0 : 1);
  }

  private static void play(String route, List<String> out) throws Exception {
    var rig = new Rig(Files.createTempDirectory("stand"), Files.createTempDirectory("log").resolve("Client.txt"), true);
    int level = 1;
    for (String line : Files.readAllLines(Path.of(route))) {
      line = line.strip();
      if (line.isEmpty()) continue;
      boolean zone = line.matches("G\\w+");
      rig.pass(90);
      if (line.startsWith("!")) rig.click(line.substring(1));
      else if (zone) rig.zone(line, Math.min(64, ++level / 2 + 1), 1);
      else rig.line(line);
      out.add((zone ? "== " + line + " " + rig.app.guide().nameOf(line) : "> " + line));
      out.add("   " + seen(rig));
    }
  }

  /** Was gerade zu sehen ist: der große Schritt, was sonst noch zur Story gehört, was sich lohnt, was danach kommt, der Weg dorthin und das Ziel auf der Karte. */
  private static String seen(Rig rig) {
    var route = rig.app.route();
    var shown = new ArrayList<Guide.Step>(route.here(true));
    shown.addAll(route.elsewhere());
    var next = route.next();
    var after = route.sideParent() == null ? route.after(shown) : null;
    var text = new StringBuilder("Jetzt: " + (next == null ? "nichts" : next.title()));
    if (next != null && !next.section().id().equals(rig.app.progress().zone)) text.append(" | Hin: ").append(route.travel(next.section()));
    text.append(" | Story: ").append(titles(shown)).append(" | Lohnt sich: ").append(titles(route.here(false)));
    if (after != null) text.append(" | Danach: ").append(after.title());
    var sketches = rig.app.maps().of(rig.app.progress().zone);
    if (!sketches.isEmpty()) {
      var focus = rig.app.guideWindow().focus();
      var found = focus != null && focus.section().id().equals(rig.app.progress().zone) ? route.targets(focus, sketches.getFirst()) : route.wayTo(focus, sketches.getFirst());
      text.append(" | Karte: ").append(found.stream().map(p -> p.name().isEmpty() ? p.type() : p.name()).sorted().toList());
    }
    return text.toString();
  }

  private static List<String> titles(List<Guide.Step> steps) {
    return steps.stream().map(Guide.Step::title).toList();
  }

  private static boolean compare(List<String> wanted, List<String> found) {
    int bad = 0;
    for (int i = 0; i < Math.max(wanted.size(), found.size()) && bad < 5; i++) {
      String a = i < wanted.size() ? wanted.get(i) : "(nichts)";
      String b = i < found.size() ? found.get(i) : "(nichts)";
      if (a.equals(b)) continue;
      bad++;
      System.out.println("FEHLER in Zeile " + (i + 1) + (i > 0 ? ", nach " + found.get(Math.min(i, found.size()) - 1) : "") + "\n  erwartet: " + a + "\n  gezeigt:  " + b);
    }
    if (bad == 0) System.out.println("ok  " + found.size() / 2 + " Stationen wie erwartet");
    return bad == 0;
  }
}
