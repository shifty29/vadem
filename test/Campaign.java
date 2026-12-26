package vadem;

import java.awt.EventQueue;
import java.nio.file.*;
import java.util.ArrayList;

/** Spielt die ganze Kampagne durch: betritt Gebiete, lässt Bosse sprechen und gibt aus, was das Fenster zeigt. */
public class Campaign {
  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    EventQueue.invokeAndWait(() -> {
      try {
        var rig = new Rig(Files.createTempDirectory("stand"), Files.createTempDirectory("log").resolve("Client.txt"), true);
        int level = 1;
        for (String line : Files.readAllLines(Path.of(args[0]))) {
          line = line.strip();
          if (line.isEmpty()) continue;
          boolean zone = line.matches("G\\w+");
          rig.pass(90);
          if (line.startsWith("!")) rig.click(line.substring(1));
          else if (zone) rig.zone(line, Math.min(64, ++level / 2 + 1), 1);
          else rig.line(line);
          var route = rig.app.route();
          var shown = new ArrayList<Guide.Step>(route.here(true));
          shown.addAll(route.elsewhere());
          var after = route.sideParent() == null ? route.after(shown) : null;
          var sketches = rig.app.maps().of(rig.app.progress().zone);
          String targets = "";
          if (!sketches.isEmpty()) {
            var next = rig.app.guideWindow().focus();
            var found = next != null && next.section().id().equals(rig.app.progress().zone) ? route.targets(next, sketches.getFirst()) : route.wayTo(next, sketches.getFirst());
            targets = "   Karte " + found.stream().map(p -> p.name().isEmpty() ? p.type() : p.name()).sorted().toList();
          }
          System.out.println((zone ? "\n" + line + " " + rig.app.guide().nameOf(line) : "  > " + line) + "\n     Story " + shown.size() + " Optional " + route.here(false).size()
              + "  " + String.join(" | ", shown.stream().map(Guide.Step::title).toList()) + (after == null ? "" : "   [Danach: " + after.title() + "]") + targets);
        }
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });
    System.exit(0);
  }
}
