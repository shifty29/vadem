package vadem;

import java.awt.EventQueue;
import java.nio.file.*;

/** Zeigt einen Build so, wie ihn ein Ranger auf Level 12 sieht. Angabe: eine Build-Datei, sonst die der Vorführung. */
public class BuildFile {
  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    EventQueue.invokeAndWait(() -> {
      try {
        Files.createDirectories(Shots.OUT);
        var folder = Files.createTempDirectory("shots");
        Rig.sample(folder.resolve("Client.txt"), Shots.YESTERDAY);
        Files.createDirectories(folder.resolve("d/Builds"));
        if (args.length > 0) Files.copy(Path.of(args[0]), folder.resolve("d/Builds").resolve(Path.of(args[0]).getFileName()));
        else Files.writeString(folder.resolve("d/Builds/Probe.build"), AdviceTest.BUILD);
        var rig = new Rig(folder.resolve("d"), folder.resolve("Client.txt"), true);
        rig.click("Charakter");
        rig.click("Build");
        rig.has(true, rig.app.build().name());
        Shots.save(Shots.shot(rig.app, false), "build-punkte");
        System.out.println(String.join("\n", rig.texts()));
        rig.line(": Talvi (Ranger) is now level 16");
        rig.click("Charakter");
        rig.click("Passivbaum");
        Shots.save(Shots.shot(rig.app, false), "build-passivbaum");
        rig.click("‹ Zurück");
        rig.click("Skills");
        rig.has(true, "Skills für Level 16");
        Shots.save(Shots.shot(rig.app, false), "build-skills");
        rig.click("‹ Zurück");
        rig.click("Ausrüstung");
        Shots.save(Shots.shot(rig.app, false), "build-ausruestung");
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });
    System.exit(0);
  }
}
