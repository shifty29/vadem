package vadem;

import java.awt.EventQueue;
import java.nio.file.*;

/** Der Passivbaum im Build-Reiter: Bild, Zielwahl, Schriftdicke, Waffenwahl. Angaben: Build-Datei und Log. */
public class TreeShots {
  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    EventQueue.invokeAndWait(() -> {
      try {
        Files.createDirectories(Shots.OUT);
        var folder = Files.createTempDirectory("baum");
        Files.copy(Path.of(args[1]), folder.resolve("Client.txt"));
        Files.createDirectories(folder.resolve("d/Builds"));
        Files.copy(Path.of(args[0]), folder.resolve("d/Builds").resolve(Path.of(args[0]).getFileName()));
        var rig = new Rig(folder.resolve("d"), folder.resolve("Client.txt"), true);
        rig.click("Charakter");
        rig.click("Passivbaum");
        Shots.save(Shots.shot(rig.app, false), "baum-1");
        System.out.println(String.join("\n", rig.texts()));
        String first = rig.app.tree().paths(rig.app.progress().passives(), rig.app.build().planned(14), 2).get(1).getLast().name();
        rig.click(first);
        rig.has(true, "Dein nächstes Ziel: " + first);
        rig.app.changeWeight(1);
        Shots.save(Shots.shot(rig.app, false), "baum-2");
        rig.app.changeWeight(1);
        rig.click("‹ Zurück");
        rig.click("Ausrüstung");
        rig.app.allowItems(true);
        rig.app.own().wear(GearCheck.Place.WEAPON, new Item(GearTest.CROSSBOW));
        rig.click("Worauf du achten");
        Checks.check(rig.app.own().weapon().equals("Crossbow"), "Die getragene Waffe zählt mehr als die übliche der Klasse");
        rig.app.own().changeWeapon(1);
        rig.has(true, rig.app.own().weapon());
        rig.app.own().changeWeapon(-1);
        Shots.save(Shots.shot(rig.app, false), "baum-3");
        rig.click("regler");
        rig.has(true, "fett");
        Shots.save(Shots.shot(rig.app, false), "baum-4");
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });
    System.exit(0);
  }
}
