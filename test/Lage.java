package vadem;

import java.awt.EventQueue;
import java.nio.file.*;
import java.util.List;

/**
 * Bilder aller Reiter für einen Datenordner und ein Log. Angaben: Ordner mit daten und Client.txt, Vorsilbe der Bilder.
 * Ohne Angaben gilt der Stand aus test/beispiel-log.txt. Gearbeitet wird immer mit einer Kopie.
 */
public class Lage {
  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    EventQueue.invokeAndWait(() -> {
      try {
        Files.createDirectories(Shots.OUT);
        var to = Files.createTempDirectory("lage");
        String name = args.length > 1 ? args[1] : "lage";
        if (args.length > 0) copy(Path.of(args[0]), to);
        else Rig.sample(to.resolve("Client.txt"), Shots.YESTERDAY);
        var rig = new Rig(to.resolve("daten"), to.resolve("Client.txt"), true);
        var pages = List.of("NOW ", "HERO ", "HERO baum", "HERO skills", "HERO teile", "HERO boni", "HERO build", "LOOKUP ");
        for (String entry : pages) {
          String[] parts = entry.split(" ", 2);
          rig.app.guideWindow().show(GuideWindow.Tab.valueOf(parts[0]), parts[1]);
          Shots.save(Shots.shot(rig.app, false), name + "-" + entry.strip().toLowerCase().replace(" ", "-"));
          System.out.println("## " + entry + "\n" + String.join("\n", rig.texts()));
        }
        // Der Zustand mit einer offenen Frage: Alle anderen Fragen sind beantwortet, bei diesem einen war der Spieler gerade.
        rig.app.settings().set("updates", 0);
        var steps = rig.app.guide().sections().stream().flatMap(s -> s.steps().stream()).toList();
        var bonus = steps.stream().filter(s -> s.isBonus() && !s.get("frage").isEmpty() && rig.app.guide().placeOf(s).equals(s.section()) && !rig.app.progress().isBeforeLog(s.section())).findFirst().orElseThrow();
        for (var step : steps) if (!step.get("frage").isEmpty() && !step.equals(bonus)) rig.app.remember("haken " + step.key());
        if (rig.app.guide().findOf(bonus) != null) rig.app.remember("haken " + rig.app.guide().findOf(bonus).key());
        rig.app.remember("haken " + bonus.key());
        System.out.println("## Offene Frage: " + bonus.key());
        rig.app.remember("offen " + bonus.key());
        rig.zone(bonus.section().id(), bonus.section().level(), 77);
        rig.zone("G1_town", 15, 1);
        rig.app.guideWindow().show(GuideWindow.Tab.NOW, "");
        rig.has(true, bonus.get("frage"));
        rig.click("Weiß ich nicht");
        rig.has(true, "So siehst du nach");
        Shots.save(Shots.shot(rig.app, false), name + "-unsicher");
        rig.clickBelow(bonus.get("frage"), "Nein");
        rig.has(false, bonus.get("frage"));
        Checks.check(rig.app.route().missedBonuses().contains(bonus), "Das Nein ist gemerkt");
        // Jede angebotene Zeile unter „Charakter“ einmal öffnen und wieder schließen
        rig.click("Charakter");
        rig.click("Dauerhafte Boni");
        rig.click(bonus.get("lohn"));
        rig.has(true, bonus.title());
        Shots.save(Shots.shot(rig.app, false), name + "-offen-bonus");
        rig.click("Jetzt");
        rig.zone("G1_4", 4, 78);
        rig.click("Stimmt nicht?");
        Shots.save(Shots.shot(rig.app, false), name + "-mehr");
        rig.click("Stimmt nicht?");
        rig.zone("G1_town", 15, 1);
        Shots.save(Shots.shot(rig.app, false), name + "-stadt");
        System.out.println(String.join("\n", rig.texts()));
        // Gegenprobe: Ein Ziel, das es nicht gibt, hält den Lauf an.
        boolean stopped = false;
        try {
          rig.click("Diesen Knopf gibt es nicht");
        } catch (AssertionError e) {
          stopped = true;
        }
        Checks.check(stopped, "Ein fehlendes Klickziel fällt auf");
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });
    System.exit(0);
  }

  private static void copy(Path from, Path to) throws Exception {
    try (var files = Files.walk(from)) {
      for (var file : files.toList()) if (Files.isRegularFile(file)) {
        var target = to.resolve(from.relativize(file).toString());
        Files.createDirectories(target.getParent());
        Files.copy(file, target);
      }
    }
  }
}
