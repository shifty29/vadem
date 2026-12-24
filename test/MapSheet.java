package vadem;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;

/** Alle Karten auf einem Bild, jeweils mit dem ersten Schritt des Gebiets als Ziel. */
public class MapSheet {
  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    EventQueue.invokeAndWait(() -> {
      try {
        var data = Files.createTempDirectory("shots");
        var log = data.resolve("Client.txt");
        Files.writeString(log, "");
        var app = Shots.app(data.toString(), log.toString());
        app.settings().set("einverstanden", "ja");
        var maps = new Maps(Path.of("programm/daten/karten.txt"));
        var ids = app.guide().sections().stream().map(Guide.Section::id).distinct().filter(i -> !maps.of(i).isEmpty()).toList();
        int per = 18;
        for (int page = 0; page * per < ids.size(); page++) {
          var sheet = Shots.game(6 * 270, 3 * 300);
          var g = sheet.createGraphics();
          for (int i = 0; i < per && page * per + i < ids.size(); i++) {
            String id = ids.get(page * per + i);
            app.session().roster().current().add(new Entry("2026/12/22 12:00:00", "Generating level 5 area \"" + id + "\" with seed 77"));
            app.refresh();
            Shots.paint(g, app.mapWindow().view(), 5 + i % 6 * 270, 5 + i / 6 * 300);
          }
          Shots.save(sheet, "karten-" + page);
        }
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });
    System.exit(0);
  }
}
