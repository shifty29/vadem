package vadem;

import java.awt.EventQueue;
import java.nio.file.*;
import java.util.List;

/** Bilder aller Reiter für einen gegebenen Datenordner und ein Log. Angaben: Ordner mit daten und Client.txt, Vorsilbe der Bilder. */
public class Lage {
  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    EventQueue.invokeAndWait(() -> {
      try {
        Files.createDirectories(Shots.OUT);
        var from = Path.of(args[0]);
        var to = Files.createTempDirectory("lage");
        try (var files = Files.walk(from)) {
          for (var file : files.toList()) if (Files.isRegularFile(file)) {
            var target = to.resolve(from.relativize(file).toString());
            Files.createDirectories(target.getParent());
            Files.copy(file, target);
          }
        }
        var rig = new Rig(to.resolve("daten"), to.resolve("Client.txt"), true);
        var pages = List.of("NOW ", "HERO ", "HERO baum", "HERO skills", "HERO teile", "HERO boni", "HERO build", "LOOKUP ");
        for (String entry : pages) {
          String[] parts = entry.split(" ", 2);
          rig.app.guideWindow().show(GuideWindow.Tab.valueOf(parts[0]), parts[1]);
          Shots.save(Shots.shot(rig.app, false), args[1] + "-" + entry.strip().toLowerCase().replace(" ", "-"));
          System.out.println("## " + entry + "\n" + String.join("\n", rig.texts()));
        }
        rig.app.guideWindow().show(GuideWindow.Tab.NOW, "");
        rig.click("Weiß ich nicht");
        Shots.save(Shots.shot(rig.app, false), args[1] + "-unsicher");
        rig.click("Nein");
        for (String tip : List.of("+2 Punkte im Passivbaum", "Kälte-Resistenz", "Neuen Skill")) {
          rig.click(tip);
          Shots.save(Shots.shot(rig.app, false), args[1] + "-offen-" + tip.replaceAll("[^A-Za-z]", "").toLowerCase());
          rig.click(tip);
        }
        rig.click("Mehr dazu");
        rig.click("Stimmt nicht?");
        Shots.save(Shots.shot(rig.app, false), args[1] + "-mehr");
        rig.zone("G1_town", 15, 1);
        Shots.save(Shots.shot(rig.app, false), args[1] + "-stadt");
        System.out.println(String.join("\n", rig.texts()));
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });
    System.exit(0);
  }
}
