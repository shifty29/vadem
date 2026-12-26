package vadem;

import java.awt.Color;
import java.awt.EventQueue;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

/** Was wirklich gezeichnet wird. Die anderen Tests lesen nur, wie ein Baustein heißt, und merken nicht, wenn er auf dem Bildschirm fehlt. */
public class PaintTest {
  private static final int ZOOM = 2;
  /** So weit liegt der goldene Ring um die Mitte eines Orts. */
  private static final int RING = 15;

  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    EventQueue.invokeAndWait(() -> {
      try {
        values();
        star();
        rings();
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });
    System.out.println("Alles stimmt");
    System.exit(0);
  }

  private static Rig rig() throws Exception {
    var folder = Files.createTempDirectory("gezeichnet");
    var rig = new Rig(folder.resolve("daten"), folder.resolve("Client.txt"), true);
    rig.app.allowUpdates(false);
    return rig;
  }

  private static BufferedImage image(java.awt.Component what) {
    var image = new BufferedImage(what.getWidth() * ZOOM, what.getHeight() * ZOOM, BufferedImage.TYPE_INT_ARGB);
    var g = image.createGraphics();
    g.scale(ZOOM, ZOOM);
    what.paint(g);
    g.dispose();
    return image;
  }

  private static boolean same(BufferedImage a, BufferedImage b) {
    return a.getWidth() == b.getWidth() && a.getHeight() == b.getHeight()
        && Arrays.equals(a.getRGB(0, 0, a.getWidth(), a.getHeight(), null, 0, a.getWidth()), b.getRGB(0, 0, b.getWidth(), b.getHeight(), null, 0, b.getWidth()));
  }

  private static BufferedImage value(String text, String name) {
    var board = new Board(p -> { }, () -> { });
    board.begin(368, 0.88, t -> List.of());
    board.values(List.of(new Board.Value("feuerresistenz", text, name, Theme.TEXT)));
    board.end(900, 0);
    return image(board);
  }

  private static void values() throws Exception {
    rig();
    Checks.check(same(value("etwa 12 %", "Feuer"), value("etwa 12 %", "Feuer")), "Gleiche Angaben, gleiches Bild");
    Checks.check(!same(value("etwa 12 %", "Feuer"), value("etwa 57 %", "Feuer")), "Der Wert einer Resistenz ist zu sehen");
    Checks.check(!same(value("etwa 12 %", "Feuer"), value("etwa 12 %", "Kälte")), "Und auch, welche es ist");
  }

  /** Verkleinert zeigt ein Stern neben dem Titel, dass hier noch ein dauerhafter Bonus offen ist. Für bloße Beute gibt es keinen. */
  private static void star() throws Exception {
    var rig = rig();
    rig.zone("G5_4", 55, 101);
    rig.click("klein");
    String wanted = "Bonus hier: +2 Punkte im Passivbaum";
    rig.has(true, wanted);
    var before = image(rig.app.guideWindow().board());
    rig.line(": You have received 2 Passive Skill Points.");
    rig.has(false, "Bonus hier");
    Checks.check(!same(before, image(rig.app.guideWindow().board())), "Der Stern ist zu sehen und verschwindet mit dem Bonus");
    rig.zone("G5_12", 58, 102);
    Checks.check(!rig.app.route().here(false).isEmpty(), "Hier gibt es etwas Freiwilliges, aber nichts für immer");
    rig.has(false, "Bonus hier");
  }

  /** Der goldene Ring liegt um das Ziel des Schritts, um den es geht, und um keinen anderen Ort. */
  private static void rings() throws Exception {
    var rig = rig();
    rig.zone("G1_11", 10, 101);
    ringed(rig, "Ogham Farmlands");
    rig.click("The Crowbell töten");
    ringed(rig, "The Crowbell");
    rig.click("Eingang zu Freythorn finden");
    ringed(rig, "Freythorn");
    rig.zone("G2_13", 22, 103);
    ringed(rig, "Trial of the Sekhemas");
  }

  private static void ringed(Rig rig, String wanted) {
    var app = rig.app;
    app.refresh();
    var image = image(app.mapWindow().view());
    var found = new ArrayList<String>();
    for (var place : app.maps().of(app.progress().zone).getFirst().places()) {
      var middle = app.mapWindow().spot(place);
      long gold = IntStream.range(0, 36).filter(i -> isGold(image, middle.x + RING * Math.cos(i * Math.PI / 18), middle.y + RING * Math.sin(i * Math.PI / 18))).count();
      if (gold > 24) found.add(place.name());
    }
    Checks.check(!found.isEmpty() && found.stream().allMatch(n -> n.replaceFirst("^The ", "").equals(wanted.replaceFirst("^The ", ""))), "Der gezeichnete Ring liegt nur um " + wanted + ": " + found);
  }

  private static boolean isGold(BufferedImage image, double x, double y) {
    int left = (int) Math.round(ZOOM * x);
    int top = (int) Math.round(ZOOM * y);
    if (left < 0 || top < 0 || left >= image.getWidth() || top >= image.getHeight()) return false;
    var color = new Color(image.getRGB(left, top), true);
    var gold = Theme.GOLD;
    return color.getAlpha() > 200 && Math.abs(color.getRed() - gold.getRed()) < 30 && Math.abs(color.getGreen() - gold.getGreen()) < 30 && Math.abs(color.getBlue() - gold.getBlue()) < 30;
  }
}
