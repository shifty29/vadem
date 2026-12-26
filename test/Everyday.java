package vadem;

import java.awt.*;
import java.nio.file.*;
import java.time.LocalDateTime;

/** Alltag über echte Neustarts: zustimmen, abhaken, melden, Karte, Regler, Tasten, Log geleert. Aufruf mit Phase und Ordner. */
public class Everyday {
  static void ok(boolean good, String what) {
    System.out.println((good ? "ok  " : "FEHLER ") + what);
    if (!good) throw new AssertionError(what);
  }

  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    var folder = Path.of(args[1]);
    var data = folder.resolve("daten");
    var log = folder.resolve("Client.txt");
    EventQueue.invokeAndWait(() -> {
      try {
        if (args[0].equals("1")) Rig.sample(log, LocalDateTime.now().minusMinutes(10));
        if (args[0].equals("3")) Files.writeString(log, "");
        var rig = new Rig(data, log, false);
        var app = rig.app;
        var map = app.mapWindow();
        switch (args[0]) {
          case "1" -> {
            rig.has(true, "Bevor es losgeht");
            rig.has(false, "Ogham");
            ok(!Files.exists(data.resolve("verlauf.txt")), "Vor der Zustimmung wird nichts gespeichert");
            app.tick();
            ok(!Files.exists(data.resolve("verlauf.txt")), "Auch nicht beim Warten");
            ok(!map.window().isVisible(), "Karte noch zu");
            rig.click("Einverstanden");
            rig.has(true, "Talvi, Level 12  ·  Gebietslevel 12");
            ok(map.window().isVisible() && app.guideWindow().window().isVisible(), "Beide Fenster da");
            rig.has(true, "Noch nicht abgehakt");
            rig.click("Noch nicht abgehakt");
            rig.click("Una den Ring");
            rig.clickBelow("Una den Ring", "Erledigt");
            rig.has(false, "Una den Ring");
            rig.click("Stimmt nicht?");
            rig.has(true, "Was stimmt hier nicht?");
            rig.click("Weg stimmt nicht");
            rig.click("Gemeldet");
            rig.has(true, "Weg stimmt nicht: G1_13_1, Eingang zu Ogham Village finden");
            System.out.println("    " + Files.readString(data.resolve("stimmt-nicht.txt")).strip());
            rig.click("Charakter");
            rig.click("Dauerhafte Boni");
            rig.has(true, "+10 % Kälte-Resistenz Beira töten und ihren Kopf benutzen, Clearfell");
            rig.click("Talvi");
            rig.click("Korben");
            rig.has(true, "Korben, Level 26");
            rig.click("Korben");
            rig.click("Talvi");
            rig.has(true, "Talvi, Level 12");
            // Karte
            rig.click("karte");
            ok(!map.window().isVisible(), "Karte aus");
            rig.click("karte");
            ok(map.window().isVisible(), "Karte wieder an");
            rig.click("regler");
            rig.click("Karte bearbeiten");
            ok(map.isEditing(), "Bearbeiten an");
            Shots.click(map.view(), new Point(60, 200));
            Shots.click(map.view(), new Point(12 + 28 + 10, 28 + 260 + 15));
            Shots.click(map.view(), new Point(200, 60));
            ok(app.progress().markersOf("G1_13_1").toString().contains("boss") && app.progress().markersOf("G1_13_1").size() == 2, "Zwei Zeichen gesetzt " + app.progress().markersOf("G1_13_1"));
            Shots.click(map.view(), new Point(60, 200));
            ok(app.progress().markersOf("G1_13_1").size() == 1, "Eins wieder entfernt");
            rig.click("Fertig");
            ok(!map.isEditing(), "Bearbeiten aus");
            var spot = app.guideWindow().board().find("Hintergrund Regler");
            Shots.click(app.guideWindow().board(), spot);
            ok(app.settings().get("anleitung.sichtbar", 88) == 50, "Regler auf der Mitte ergibt 50 %");
            rig.click("Karte ein oder aus rechts");
            ok(app.keys().number("karte") == 9, "F8 ist belegt, also F9");
            rig.click("Karte ein oder aus links");
            ok(app.keys().number("karte") == 7, "und zurück auf F7");
            for (int i = 0; i < 6; i++) rig.click("Karte ein oder aus links");
            rig.has(true, "keine");
            rig.click("regler");
          }
          case "2" -> {
            rig.has(true, "Ogham Farmlands");
            rig.has(false, "Una den Ring");
            ok(app.settings().get("anleitung.sichtbar", 88) == 50 && app.keys().number("karte") == 0, "Einstellungen noch da");
            ok(app.progress().markersOf("G1_13_1").size() == 1, "Eigenes Zeichen noch da");
            rig.has(false, "Zuletzt gespielt");
            rig.line("[WINDOW] Lost focus");
            ok(!map.window().isVisible() && !app.guideWindow().window().isVisible(), "Spiel nicht vorn: beide weg");
            rig.line("[WINDOW] Gained focus");
            ok(map.window().isVisible() && app.guideWindow().window().isVisible(), "Spiel vorn: beide da");
            rig.line("Closing game gracefully");
            ok(!app.guideWindow().window().isVisible(), "Spiel beendet: weg");
            Files.writeString(data.resolve("zeigen"), "");
            app.tick();
            ok(app.guideWindow().window().isVisible() && !Files.exists(data.resolve("zeigen")), "Zweiter Start holt das Fenster zurück");
            rig.line(": Talvi has been slain.");
            rig.line(": You have received 2 Passive Skill Points.");
            rig.has(true, "5 Punkte frei");
            rig.click("5 Punkte frei");
            rig.has(true, "Dafür braucht Vadem einen Build");
            rig.click("Build laden");
            rig.has(true, "Build Planner Export");
            rig.click("Jetzt");
            rig.line(": Talvi (Ranger) is now level 16");
            rig.zone("G1_town", 15, 1);
            rig.has(true, "Bow ansehen Renly (Clearfell Encampment)");
            rig.has(true, "Grand Life und Mana Flask holen Una (Clearfell Encampment)");
            rig.has(true, "Nach Stiefeln mit Lauftempo sehen Renly (Clearfell Encampment)");
            rig.click("Schon eingekauft");
            rig.has(false, "Hier einkaufen");
            rig.zone("G1_13_1", 12, 77);
          }
          case "3" -> {
            rig.has(true, "Ogham Farmlands");
            rig.has(false, "Una den Ring");
            rig.has(true, "Talvi, Level 16");
            rig.line("nichts");
            for (String page : new String[] {"Alle Gebiete", "Handbuch", "Nach der Kampagne", "Hilfe", "Über Vadem"}) {
              rig.click("Nachschlagen");
              rig.click(page);
              rig.has(true, "‹ Zurück");
            }
            rig.has(true, GuideWindow.AFFILIATION);
            rig.click("Gemeldete Fehler");
            rig.has(true, "Weg stimmt nicht: G1_13_1");
            rig.click("‹ Zurück");
            rig.has(true, GuideWindow.AFFILIATION);
            for (String page : new String[] {"Ausrüstung", "Dauerhafte Boni", "Build"}) {
              rig.click("Charakter");
              rig.click(page);
              rig.has(true, "‹ Zurück");
            }
            rig.click("Nachschlagen");
            rig.click("Alle Gebiete");
            rig.click("Akt 3");
            rig.click("Utzaal");
            rig.click("Viper Napuatzi töten");
            rig.has(true, "Hin ");
            rig.click("‹ Zurück");
            rig.has(true, "Aggorat");
            rig.zone("G5_2", 54, 9);
            rig.has(true, "Aggorat");
            rig.click("Jetzt");
            rig.has(true, "Keine Karte für dieses Gebiet");
            ok(!map.window().isVisible(), "Ohne Skizze kein Kartenfenster");
            rig.click("Keine Karte für dieses Gebiet");
            ok(map.window().isVisible() && map.isEditing(), "Eigene Karte anlegen");
            rig.zone("G_Endgame_Town", 65, 9);
          }
          default -> { }
        }
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });
    System.exit(0);
  }
}
