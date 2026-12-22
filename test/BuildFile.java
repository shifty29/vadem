package vadem;

import java.awt.EventQueue;
import java.nio.file.*;

/** Zeigt eine Build-Datei so, wie sie ein Ranger auf Level 12 sieht. Angabe: die Datei. */
public class BuildFile {
  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    EventQueue.invokeAndWait(() -> {
      try {
        Files.createDirectories(Shots.OUT);
        var folder = Files.createTempDirectory("shots");
        Rig.sample(folder.resolve("Client.txt"), Shots.YESTERDAY);
        Files.createDirectories(folder.resolve("d/Builds"));
        Files.copy(Path.of(args[0]), folder.resolve("d/Builds").resolve(Path.of(args[0]).getFileName()));
        var rig = new Rig(folder.resolve("d"), folder.resolve("Client.txt"), true);
        rig.click("Build");
        Shots.save(Shots.shot(rig.app, false), "build-punkte");
        System.out.println(String.join("\n", rig.texts()));
        rig.line(": Talvi (Ranger) is now level 16");
        rig.click("Skills");
        Shots.save(Shots.shot(rig.app, false), "build-skills");
        rig.click("Ausrüstung aus");
        Shots.save(Shots.shot(rig.app, false), "build-ausruestung");
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });
    System.exit(0);
  }
}
