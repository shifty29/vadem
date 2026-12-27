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
        finds();
        rings();
        labels();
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

  /** Verkleinert steht da, dass hier noch ein dauerhafter Bonus offen ist und welcher: im Nebengebiet über dem Schritt, sonst mit einem Stern darunter. Für bloße Beute gibt es keinen. */
  private static void star() throws Exception {
    var rig = rig();
    rig.zone("G5_4", 55, 101);
    rig.click("klein");
    String wanted = "Abstecher für +2 Punkte";
    rig.has(true, wanted);
    var before = image(rig.app.guideWindow().board());
    rig.line(": You have received 2 Passive Skill Points.");
    rig.has(false, "Abstecher");
    Checks.check(!same(before, image(rig.app.guideWindow().board())), "Der Stern ist zu sehen und verschwindet mit dem Bonus");
    rig.zone("G5_12", 58, 102);
    Checks.check(!rig.app.route().here(false).isEmpty(), "Hier gibt es etwas Freiwilliges, aber nichts für immer");
    rig.has(false, "Freiwillig hier");
    rig.zone("G1_11", 10, 103);
    rig.has(true, "Freiwillig hier: Crowbell · +2 Punkte");
    var star = image(rig.app.guideWindow().board());
    rig.line(": You have received 2 Passive Skill Points.");
    rig.has(false, "Freiwillig hier");
    Checks.check(!same(star, image(rig.app.guideWindow().board())), "Der Stern ist zu sehen und verschwindet mit dem Bonus");
  }

  /** Alle Fundstücke, die man woanders gegen einen Bonus abgibt: Der Stern steht am Fundort und geht mit der Abgabe weg. */
  private static void finds() throws Exception {
    int bonuses = 0;
    for (var pair : rig().app.guide().finds().entrySet()) {
      var bonus = pair.getKey();
      var find = pair.getValue();
      // Ein Buch, das der Boss der Hauptquest fallen lässt, steht beim Schritt selbst.
      if (!bonus.isBonus() || find.isStory()) continue;
      bonuses++;
      for (boolean map : new boolean[] {true, false}) {
        var rig = rig();
        rig.zone("G1_1", 1, 5);
        rig.zone(find.section().id(), 14, 11);
        if (!map) rig.click("karte");
        // Groß steht der Fund mit dem Bonus dahinter in der Liste, klein als Stern.
        Checks.check(rig.app.route().here(false).stream().anyMatch(s -> s.equals(find)), find.key() + " ist offen");
        rig.click("klein");
        Checks.check0(star(rig), "Kein Hinweis auf den Bonus: " + rig.texts());
        rig.has(true, bonus.gain());
        Checks.check(!rig.app.progress().isDone(bonus), "Der Fundort allein zählt nicht als Bonus");
        // Gefunden, aber nicht abgegeben: Am Fundort ist nichts mehr zu holen, gezählt wird noch nichts.
        rig.app.remember("haken " + find.key());
        rig.app.refresh();
        boolean more = rig.app.route().here(false).stream().anyMatch(s -> rig.app.route().bonusOf(s) != null);
        Checks.check0(star(rig) == more, "Hinweis auf einen Bonus, erwartet " + more + ": " + rig.texts());
        Checks.check(!rig.app.progress().isDone(bonus) && rig.app.route().todo(bonus).equals(bonus), "Gefunden heißt noch abzugeben: " + bonus.title());
        rig.app.remember("haken " + bonus.key());
        rig.app.refresh();
        Checks.check(rig.app.progress().isDone(bonus) && rig.app.route().bonusOf(find) == null, "Erst die Abgabe zählt");
      }
    }
    Checks.check(bonuses == 10, "Zehn Wege vom Fund zum Bonus");
    var rig = rig();
    rig.zone("G1_13_1", 12, 7);
    rig.click("Una's Lute holen");
    rig.app.remember("haken G1_13_1/Una's Lute holen");
    rig.app.refresh();
    rig.click("klein");
    Checks.check(rig.app.route().here(false).stream().noneMatch(s -> rig.app.route().bonusOf(s) != null) && !rig.app.route().here(false).isEmpty(), "Übrig ist nur Beute wie der Kornkreis");
    rig.has(false, "Freiwillig hier");
  }

  private static boolean star(Rig rig) {
    return rig.texts().stream().anyMatch(t -> t.startsWith("Freiwillig hier: ") || t.contains("Abstecher für "));
  }

  /** Bei jeder Größe und Schrift ist jeder Name lesbar: auf der Skizze ohne Überdeckung oder als Nummer mit dem Namen darunter. */
  private static void labels() throws Exception {
    var rig = rig();
    var app = rig.app;
    int numbers = 0;
    int all = 0;
    double most = 0;
    for (var section : app.guide().sections()) {
      if (app.maps().of(section.id()).isEmpty() || section.id().equals(app.progress().zone)) continue;
      rig.zone(section.id(), 14, 11 + all);
      for (int size : new int[] {220, 260, 296, 480}) for (int scale : new int[] {80, 100, 150}) {
        app.settings().set("karte.groesse", size);
        app.setScale(scale);
        app.refresh();
        var sketch = app.maps().of(section.id()).getFirst();
        var labels = app.mapWindow().shownLabels();
        long named = sketch.places().stream().filter(p -> !p.name().isEmpty()).count();
        Checks.check0(labels.placed().size() == named, section.id() + " " + size + "/" + scale + ": Jeder Ort hat seinen Namen oder eine Nummer");
        most = Math.max(most, labels.overlap());
        Checks.check0(labels.overlap() < 120, section.id() + " " + size + "/" + scale + ": Namen verdecken sich um " + Math.round(labels.overlap()));
        Checks.check0(app.mapWindow().view().getHeight() >= size + labels.notesHeight(), section.id() + ": Die Namen unter der Skizze haben Platz");
        numbers += labels.notes().size();
        all++;
      }
    }
    System.out.println("    " + all + " Skizzen gezeichnet, " + numbers + " Namen stehen unter der Skizze, größte Überdeckung " + Math.round(most) + " Quadratpixel");
    app.setScale(100);
    app.settings().set("karte.groesse", 260);
    app.refresh();
    // Gegenprobe: Fünf Orte auf engstem Raum ergeben Nummern, nie zwei Namen übereinander.
    var crowd = java.util.stream.IntStream.range(0, 5).mapToObj(i -> new Maps.Place("punkt", "Ein ziemlich langer Name " + i, 500 + i, 500)).toList();
    var tight = new Labels(crowd, java.util.Set.of(), p -> new java.awt.geom.Point2D.Double(45, 20), p -> Theme.TEXT, new java.awt.Rectangle(0, 0, 90, 34), 80);
    Checks.check(!tight.notes().isEmpty(), "Ist kein Platz, wird daraus eine Nummer");
    Checks.check(all > 500, "Jede Skizze in zwölf Größen");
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
