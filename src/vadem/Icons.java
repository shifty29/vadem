package vadem;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

/** Selbst gezeichnete Symbole. Alle Formen liegen in einem Feld von -10 bis 10. Nichts davon stammt aus dem Spiel. */
final class Icons {
  private static final Color DARK = new Color(0x15110B);
  private static final Color LOGO = new Color(0xEFC57A);
  private static final Color LOGO_BACK = new Color(0x102329);

  private Icons() {}

  /** Zeichen auf der Karte, Mittelpunkt x y. */
  static void place(Graphics2D graphics, String type, double x, double y, double size) {
    var g = (Graphics2D) graphics.create();
    g.translate(x, y);
    g.scale(size / 20, size / 20);
    switch (type) {
      case "eingang" -> {
        var door = new Path2D.Double();
        door.moveTo(-6, 8);
        door.lineTo(-6, -2);
        door.append(new Arc2D.Double(-6, -8, 12, 12, 180, -180, Arc2D.OPEN), true);
        door.lineTo(6, 8);
        door.closePath();
        shape(g, door, Theme.GOLD);
        g.setColor(DARK);
        g.fill(new Ellipse2D.Double(1.5, 0.5, 2.6, 2.6));
      }
      case "treppe" -> {
        var stairs = new Path2D.Double();
        stairs.moveTo(-8, 8);
        for (int i = 0; i < 4; i++) {
          stairs.lineTo(-8 + 4 * i, 5 - 4 * i);
          stairs.lineTo(-4 + 4 * i, 5 - 4 * i);
        }
        stairs.lineTo(8, 8);
        stairs.closePath();
        shape(g, stairs, Theme.GOLD);
      }
      case "ziel" -> {
        g.setColor(Theme.alpha(Theme.GOLD, 0.25));
        g.fill(new Ellipse2D.Double(-8, -8, 16, 16));
        g.setColor(Theme.GOLD);
        g.setStroke(new BasicStroke(2.2f));
        g.draw(new Ellipse2D.Double(-8, -8, 16, 16));
      }
      case "verfolgt" -> {
        g.setColor(Theme.GOLD);
        g.setStroke(new BasicStroke(2.2f));
        g.draw(new Ellipse2D.Double(-5.5, -5.5, 11, 11));
        g.setStroke(new BasicStroke(1.4f));
        g.draw(new Ellipse2D.Double(-9, -9, 18, 18));
      }
      case "eigen" -> {
        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke(1.6f));
        g.draw(new Ellipse2D.Double(-8, -8, 16, 16));
      }
      case "fertig" -> {
        place(g, "punkt", 0, 0, 20);
        control(g, "haken", 0, 0, 16, Theme.GOOD);
      }
      case "linie" -> {
        g.setColor(Theme.GOLD);
        g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1, new float[] {5, 5}, 0));
        g.draw(new java.awt.geom.Line2D.Double(-9, 0, 9, 0));
      }
      case "start" -> {
        shape(g, new Ellipse2D.Double(-6, -6, 12, 12), Color.WHITE);
        g.setColor(DARK);
        g.fill(new Ellipse2D.Double(-2.5, -2.5, 5, 5));
      }
      case "wegpunkt" -> {
        shape(g, polygon(6, 9, 0), Theme.WAYPOINT);
        g.setColor(DARK);
        g.fill(polygon(6, 3.6, 0));
      }
      case "boss", "boss+" -> {
        var head = new Path2D.Double();
        head.moveTo(-9, -9);
        head.quadTo(-8, -3, -4, -4.5);
        head.quadTo(0, -6.5, 4, -4.5);
        head.quadTo(8, -3, 9, -9);
        head.quadTo(10, 0, 6.5, 3);
        head.quadTo(5, 9, 0, 9);
        head.quadTo(-5, 9, -6.5, 3);
        head.quadTo(-10, 0, -9, -9);
        shape(g, head, Theme.BOSS);
        g.setColor(DARK);
        g.fill(new Ellipse2D.Double(-4.6, -0.6, 3.2, 3.2));
        g.fill(new Ellipse2D.Double(1.4, -0.6, 3.2, 3.2));
        if (type.equals("boss+")) {
          g.translate(8, 7);
          g.scale(0.62, 0.62);
          shape(g, star(), Theme.QUEST);
        }
      }
      case "gegner" -> shape(g, polygon(4, 7, 45), Theme.BOSS);
      case "quest" -> {
        shape(g, new Ellipse2D.Double(-8, -8, 16, 16), Theme.QUEST);
        g.setColor(DARK);
        g.fill(new RoundRectangle2D.Double(-1.4, -5.5, 2.8, 7, 2, 2));
        g.fill(new Ellipse2D.Double(-1.6, 3, 3.2, 3.2));
      }
      case "person" -> {
        shape(g, new Arc2D.Double(-8, 1, 16, 16, 0, 180, Arc2D.CHORD), Theme.PERSON);
        shape(g, new Ellipse2D.Double(-4.5, -9, 9, 9), Theme.PERSON);
      }
      case "bonus" -> shape(g, star(), Theme.QUEST);
      case "beute" -> {
        shape(g, new RoundRectangle2D.Double(-8, -6, 16, 13, 4, 4), Theme.LIGHTNING);
        g.setColor(DARK);
        g.fill(new RoundRectangle2D.Double(-8, -1.4, 16, 1.8, 0, 0));
        g.fill(new RoundRectangle2D.Double(-1.8, -2.4, 3.6, 4.4, 1.5, 1.5));
      }
      case "altar" -> {
        var altar = new Path2D.Double();
        altar.moveTo(0, -9);
        altar.lineTo(8, 7);
        altar.lineTo(-8, 7);
        altar.closePath();
        shape(g, altar, Theme.CHAOS);
        g.setColor(DARK);
        g.fill(new Ellipse2D.Double(-2, 0, 4, 4));
      }
      case "spalte" -> {
        var crack = new Path2D.Double();
        crack.moveTo(-2, -9);
        crack.lineTo(4, -3);
        crack.lineTo(-1, 0);
        crack.lineTo(5, 9);
        crack.lineTo(-5, 1);
        crack.lineTo(0, -2);
        crack.closePath();
        shape(g, crack, new Color(0x6FD9C8));
      }
      case "checkpoint" -> shape(g, polygon(4, 6, 0), new Color(0xBFE3F5));
      default -> shape(g, new Ellipse2D.Double(-3.5, -3.5, 7, 7), Theme.SOFT);
    }
    g.dispose();
  }

  private static void shape(Graphics2D g, Shape shape, Color color) {
    g.setColor(DARK);
    g.setStroke(new BasicStroke(3.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    g.draw(shape);
    g.setColor(color);
    g.fill(shape);
  }

  private static Shape polygon(int corners, double radius, double turn) {
    var path = new Path2D.Double();
    for (int i = 0; i < corners; i++) {
      double angle = Math.toRadians(turn - 90 + 360.0 * i / corners);
      if (i == 0) path.moveTo(Math.cos(angle) * radius, Math.sin(angle) * radius);
      else path.lineTo(Math.cos(angle) * radius, Math.sin(angle) * radius);
    }
    path.closePath();
    return path;
  }

  private static Shape star() {
    var path = new Path2D.Double();
    for (int i = 0; i < 10; i++) {
      double angle = Math.toRadians(-90 + 36 * i);
      double radius = i % 2 == 0 ? 10 : 4.4;
      if (i == 0) path.moveTo(0, -radius);
      else path.lineTo(Math.cos(angle) * radius, Math.sin(angle) * radius);
    }
    path.closePath();
    return path;
  }

  /** Urteil über ein Teil: gut, besser (es gibt schon etwas Besseres) oder schlecht. */
  static void sign(Graphics2D g, String name, double x, double y, double size) {
    switch (name) {
      case "gut" -> control(g, "haken", x, y, size, Theme.GOOD);
      case "besser" -> control(g, "pfeil", x, y, size, Theme.GOLD);
      default -> control(g, "zu", x, y, size, Theme.WARN);
    }
  }

  /** Bedienzeichen in der Kopfzeile. */
  static void control(Graphics2D graphics, String name, double x, double y, double size, Color color) {
    var g = (Graphics2D) graphics.create();
    g.translate(x, y);
    g.scale(size / 20, size / 20);
    g.setColor(color);
    g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    switch (name) {
      case "karte" -> {
        var map = new Path2D.Double();
        map.moveTo(-8, -5);
        map.lineTo(-3, -7);
        map.lineTo(3, -5);
        map.lineTo(8, -7);
        map.lineTo(8, 5);
        map.lineTo(3, 7);
        map.lineTo(-3, 5);
        map.lineTo(-8, 7);
        map.closePath();
        g.draw(map);
        g.draw(new Line2D.Double(-3, -7, -3, 5));
        g.draw(new Line2D.Double(3, -5, 3, 7));
      }
      case "regler" -> {
        for (int i = -1; i <= 1; i++) {
          g.draw(new Line2D.Double(-8, i * 6, 8, i * 6));
          double knob = i == 0 ? 3 : -3;
          g.fill(new Ellipse2D.Double(knob - 2.6, i * 6 - 2.6, 5.2, 5.2));
        }
      }
      case "platz" -> {
        g.draw(new Line2D.Double(-7, -3.5, 7, -3.5));
        g.draw(new Line2D.Double(3.5, -7, 7, -3.5));
        g.draw(new Line2D.Double(-7, 3.5, 7, 3.5));
        g.draw(new Line2D.Double(-3.5, 7, -7, 3.5));
      }
      case "klein" -> g.draw(new Line2D.Double(-6, 0, 6, 0));
      case "gross" -> {
        g.draw(new Line2D.Double(-6, 0, 6, 0));
        g.draw(new Line2D.Double(0, -6, 0, 6));
      }
      case "zu" -> {
        g.draw(new Line2D.Double(-5.5, -5.5, 5.5, 5.5));
        g.draw(new Line2D.Double(-5.5, 5.5, 5.5, -5.5));
      }
      case "auf", "ab", "links", "rechts" -> {
        double turn = switch (name) {
          case "auf" -> -90;
          case "ab" -> 90;
          case "links" -> 180;
          default -> 0;
        };
        g.rotate(Math.toRadians(turn));
        var arrow = new Path2D.Double();
        arrow.moveTo(-3, -6);
        arrow.lineTo(3, 0);
        arrow.lineTo(-3, 6);
        g.draw(arrow);
      }
      case "haken" -> {
        var tick = new Path2D.Double();
        tick.moveTo(-6, 0);
        tick.lineTo(-2, 5);
        tick.lineTo(7, -5);
        g.draw(tick);
      }
      case "pfeil" -> {
        g.draw(new Line2D.Double(0, 7, 0, -6));
        g.draw(new Line2D.Double(-5.5, -1, 0, -7));
        g.draw(new Line2D.Double(5.5, -1, 0, -7));
      }
      default -> throw new IllegalArgumentException(name);
    }
    g.dispose();
  }

  /** Ein Halt auf dem Weg: gefüllt, wo es jetzt weitergeht, sonst leer. */
  static void stop(Graphics2D g, double x, double y, double size, boolean isNow) {
    double half = size / 2;
    var shape = corners(x, y - half, x + half, y, x, y + half, x - half, y);
    g.setColor(isNow ? Theme.GOLD : Theme.BACK);
    g.fill(shape);
    g.setColor(isNow ? Theme.BACK : Theme.SOFT);
    g.setStroke(new BasicStroke(isNow ? 1f : 1.6f));
    g.draw(shape);
  }

  /** Das Zeichen vor einer Zeile. Die Form sagt dasselbe wie die Farbe: Hauptweg, lohnt sich, zur Liga, kann warten. */
  static void bullet(Graphics2D g, Color color, double x, double y, double size) {
    double half = size / 2;
    if (color == Theme.GOOD) place(g, "bonus", x, y, size * 1.05);
    else if (color == Theme.LEAGUE) {
      g.setColor(color);
      g.fill(corners(x, y - half * 0.85, x + half * 0.9, y + half * 0.7, x - half * 0.9, y + half * 0.7));
    } else {
      var shape = corners(x, y - half * 0.8, x + half * 0.8, y, x, y + half * 0.8, x - half * 0.8, y);
      g.setColor(color);
      if (color != Theme.SOFT) g.fill(shape);
      g.setStroke(new BasicStroke(1.4f));
      g.draw(shape);
    }
  }

  /** Das Programmzeichen klein in der Kopfzeile, Mittelpunkt x y: Raute und Stern, ohne den Weg darin. */
  static void emblem(Graphics2D graphics, double x, double y, double size) {
    var g = (Graphics2D) graphics.create();
    g.translate(x - size / 2, y - size / 2);
    g.scale(size / 100, size / 100);
    small(g);
    g.dispose();
  }

  private static void small(Graphics2D g) {
    g.setColor(LOGO);
    g.fill(corners(5, 48, 48, 5, 61, 18, 53, 26, 48, 21, 22, 48, 49, 75, 78, 48, 87, 56, 49, 94));
    g.fill(corners(73, 10, 79, 25, 95, 31, 79, 37, 73, 52, 67, 37, 51, 31, 67, 25));
  }

  /** Das Programmzeichen auf dunklem Grund. Klein ist es vereinfacht, sonst verschwimmt der Weg. */
  static BufferedImage logo(int size) {
    var image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
    var g = image.createGraphics();
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    g.scale(size / 100.0, size / 100.0);
    g.setColor(LOGO_BACK);
    g.fill(new RoundRectangle2D.Double(0, 0, 100, 100, 12, 12));
    if (size < 40) small(g);
    else mark(g, 12, 11, 76);
    g.dispose();
    return image;
  }

  /** Das Zeichen von Vadem: eine Raute, darin ein Weg, der zu einem Stern führt. */
  static void mark(Graphics2D graphics, double x, double y, double size) {
    var g = (Graphics2D) graphics.create();
    g.translate(x, y);
    g.scale(size / 100, size / 100);
    g.setColor(LOGO);
    var frame = new Path2D.Double(Path2D.WIND_EVEN_ODD);
    frame.append(corners(5, 46, 50, 0, 95, 46, 50, 100), false);
    frame.append(corners(8, 46, 50, 85, 92, 46, 50, 3), false);
    g.fill(frame);
    var way = new Path2D.Double();
    way.moveTo(46, 86);
    way.curveTo(46, 75, 72, 65, 47, 59);
    way.curveTo(17, 51, 59, 47, 60, 41);
    way.curveTo(62, 46, 24, 52, 51, 56);
    way.curveTo(82, 62, 53, 73, 52, 86);
    way.closePath();
    g.fill(way);
    var star = new Path2D.Double();
    star.moveTo(60, 23);
    star.quadTo(61, 29, 68, 30);
    star.quadTo(61, 31, 60, 38);
    star.quadTo(59, 31, 52, 30);
    star.quadTo(59, 29, 60, 23);
    g.fill(star);
    g.dispose();
  }

  private static Shape corners(double... points) {
    var path = new Path2D.Double();
    path.moveTo(points[0], points[1]);
    for (int i = 2; i < points.length; i += 2) path.lineTo(points[i], points[i + 1]);
    path.closePath();
    return path;
  }
}
