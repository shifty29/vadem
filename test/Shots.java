package vadem;

import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import javax.imageio.ImageIO;

/** Bilder der Fenster auf einem gemalten Hintergrund, abgelegt im Ordner bilder. */
public class Shots {
  static final Path OUT = Path.of("bilder");
  /** Doppelt so groß gezeichnet, damit die Bilder auf jedem Bildschirm scharf sind. */
  private static final int ZOOM = 2;
  static final LocalDateTime YESTERDAY = LocalDate.now().minusDays(1).atTime(21, 3);

  static BufferedImage game(int w, int h) {
    var image = new BufferedImage(w * ZOOM, h * ZOOM, BufferedImage.TYPE_INT_RGB);
    var r = new java.util.Random(4);
    var g = image.createGraphics();
    g.scale(ZOOM, ZOOM);
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setPaint(new GradientPaint(0, 0, new Color(0x35423A), w, h, new Color(0x4F5240)));
    g.fillRect(0, 0, w, h);
    for (int i = 0; i < 700; i++) {
      int tone = r.nextInt(45);
      g.setColor(new Color(40 + tone, 52 + tone, 42 + tone / 2, 70));
      int s = 5 + r.nextInt(70);
      g.fillOval(r.nextInt(w), r.nextInt(h), s, s * 2 / 3);
    }
    return image;
  }

  static BufferedImage shot(App app, boolean withMap) {
    app.refresh();
    var a = app.guideWindow().board();
    var b = app.mapWindow().view();
    int w = a.getWidth() + (withMap ? b.getWidth() + 10 : 0) + 16;
    int h = Math.max(a.getHeight(), withMap ? b.getHeight() : 0) + 16;
    var image = game(w, h);
    var g = image.createGraphics();
    paint(g, a, 8, 8);
    if (withMap) paint(g, b, 18 + a.getWidth(), 8);
    return image;
  }

  /** Erst auf eine durchsichtige Fläche, wie es das Fenster auch tut. */
  static void paint(Graphics2D g, Component c, int x, int y) {
    var layer = new BufferedImage(c.getWidth() * ZOOM, c.getHeight() * ZOOM, BufferedImage.TYPE_INT_ARGB);
    var lg = layer.createGraphics();
    lg.scale(ZOOM, ZOOM);
    c.paint(lg);
    g.drawImage(layer, x * ZOOM, y * ZOOM, null);
  }

  static void save(BufferedImage image, String name) throws Exception {
    ImageIO.write(image, "png", OUT.resolve(name + ".png").toFile());
  }

  static void save0(App app, String name) {
    try {
      save(shot(app, false), name);
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  static void click(Component c, Point p) {
    for (int id : new int[] {MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED})
      c.dispatchEvent(new MouseEvent(c, id, 0, 0, p.x, p.y, 1, false, MouseEvent.BUTTON1));
  }

  static void tap(App app, String name) {
    var spot = app.guideWindow().board().find(name);
    if (spot == null) throw new AssertionError("Nicht da: " + name + " in " + app.guideWindow().board().texts());
    click(app.guideWindow().board(), spot);
  }

  static App app(String data, String log) throws Exception {
    var folder = Path.of(data);
    var app = new App(Path.of("programm").toAbsolutePath(), new Storage(folder), log == null ? null : Path.of(log));
    return app;
  }

  public static void main(String[] args) throws Exception {
    Files.createDirectories(OUT);
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    EventQueue.invokeAndWait(() -> {
      try {
        var folder = Files.createTempDirectory("shots");
        var log = folder.resolve("Client.txt");
        Rig.sample(log, YESTERDAY);
        var app = app(folder.resolve("daten").toString(), log.toString());
        save(shot(app, false), "1-start");
        app.agree();
        app.allowUpdates(false);
        save(shot(app, true), "2-jetzt");
        for (String page : new String[] {"", "teile", "boni", "build"}) {
          app.guideWindow().show(GuideWindow.Tab.HERO, page);
          save(shot(app, false), "3-charakter-" + page);
        }
        for (String page : new String[] {"", "gebiete", "akt 1", "handbuch", "endgame", "hilfe", "meldungen", "ueber"}) {
          app.guideWindow().show(GuideWindow.Tab.LOOKUP, page);
          save(shot(app, false), "4-nachschlagen-" + page.replace(" ", ""));
        }
        app.guideWindow().show(GuideWindow.Tab.LOOKUP, "handbuch");
        tap(app, "Welche Währung macht was?");
        save(shot(app, false), "6-handbuch-offen");
        app.guideWindow().show(GuideWindow.Tab.NOW, "");
        tap(app, "regler");
        save(shot(app, true), "7-regler");
        tap(app, "regler");
        for (int[] v : new int[][] {{0, 0}, {40, 0}, {100, 100}}) {
          app.settings().set("anleitung.sichtbar", v[0]);
          app.settings().set("karte.sichtbar", v[1]);
          save(shot(app, true), "8-sicht-" + v[0]);
        }
        app.settings().set("anleitung.sichtbar", 88);
        app.settings().set("karte.sichtbar", 45);
        app.mapWindow().setEditing(true);
        app.refresh();
        click(app.mapWindow().view(), new Point(70, 220));
        save(shot(app, true), "9-bearbeiten");
        app.mapWindow().setEditing(false);
        app.setScale(140);
        save(shot(app, true), "9-gross");
        app.setScale(100);
        tap(app, "klein");
        save(shot(app, true), "9-klein");
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });
    System.exit(0);
  }
}
