package vadem;

import java.awt.EventQueue;
import java.nio.file.*;

/** Bilder aus Situationen, die im Alltag vorkommen: melden, wechseln, Stadt, spätere Akte. */
public class Situations {
  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    EventQueue.invokeAndWait(() -> {
      try {
        Files.createDirectories(Shots.OUT);
        var folder = Files.createTempDirectory("shots");
        Rig.sample(folder.resolve("Client.txt"), Shots.YESTERDAY);
        var rig = new Rig(folder.resolve("d"), folder.resolve("Client.txt"), true);
        rig.click("Stimmt nicht");
        Shots.save(Shots.shot(rig.app, true), "melden");
        rig.click("Talvi");
        rig.click("Optional");
        rig.click("Talvi");
        Shots.save(Shots.shot(rig.app, true), "wechseln");
        rig.click("Talvi");
        rig.click("Story");
        rig.line(": Talvi (Ranger) is now level 16");
        rig.zone("G1_town", 15, 1);
        Shots.save(Shots.shot(rig.app, true), "stadt");
        rig.zone("G4_town", 50, 1);
        Shots.save(Shots.shot(rig.app, true), "akt4");
        rig.zone("G5_2", 54, 3);
        Shots.save(Shots.shot(rig.app, false), "ohne-karte");
        rig.zone("G2_4_3", 23, 3);
        Shots.save(Shots.shot(rig.app, true), "akt2");
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });
    System.exit(0);
  }
}
