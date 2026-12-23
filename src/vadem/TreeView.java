package vadem;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Ausschnitt des Passivbaums, so ausgerichtet wie im Spiel: eigene Punkte grün, der Weg zum Ziel golden und
 * nummeriert, der übrige Plan blass. Geplante große Punkte lassen sich als Ziel anklicken.
 */
final class TreeView implements Board.Picture {
  static final int HEIGHT = 230;
  private static final int MARGIN = 30;
  private static final double SMALLEST = 2200;
  private static final double LONGEST_LINE = 2500;
  private static final List<String> SIDES = List.of("rechts", "rechts unten", "unten", "links unten", "links", "links oben", "oben", "rechts oben");

  private final Tree tree;
  private final Set<String> owned;
  private final Set<String> planned;
  private final List<Tree.Node> path;
  private final Consumer<String> choose;
  private final Tree.Node start;
  private final Tree.Node landmark;
  private final double left;
  private final double top;
  private final double wide;
  private final double high;

  TreeView(Tree tree, Set<String> owned, Set<String> planned, List<Tree.Node> path, Consumer<String> choose) {
    this.tree = tree;
    this.owned = owned;
    this.planned = planned;
    this.path = path;
    this.choose = choose;
    start = tree.startOf(path, owned);
    landmark = start == null ? null : landmark();
    var shown = new ArrayList<>(path);
    if (start != null) shown.add(start);
    if (landmark != null) shown.add(landmark);
    left = shown.stream().mapToInt(Tree.Node::x).min().orElse(0);
    top = shown.stream().mapToInt(Tree.Node::y).min().orElse(0);
    wide = shown.stream().mapToInt(Tree.Node::x).max().orElse(0) - left;
    high = shown.stream().mapToInt(Tree.Node::y).max().orElse(0) - top;
  }

  /** Der nächste schon verteilte große Punkt. Den findet man im Spiel am leichtesten wieder. */
  private Tree.Node landmark() {
    Tree.Node best = null;
    for (String id : owned) {
      var node = tree.node(id);
      if (node != null && node.isBig() && (best == null || node.distance(start) < best.distance(start))) best = node;
    }
    return best;
  }

  /** Beschreibt den Weg von einem bekannten Punkt aus. */
  String directions() {
    var goal = path.getLast();
    String search = " Oder drück im Passivbaum Strg+F und tipp „" + goal.name() + "“, dann leuchtet er auf.";
    if (start == null) return "Fang an deinem Klassenstart an, Richtung " + side(path.getFirst(), goal) + "." + search;
    var from = landmark == null ? start : landmark;
    return "Such deinen Punkt „" + from.name() + "“. Von dort liegt das Ziel " + side(from, goal) + "." + search;
  }

  private static String side(Tree.Node from, Tree.Node to) {
    double angle = Math.toDegrees(Math.atan2(to.y() - from.y(), to.x() - from.x()));
    return SIDES.get(Math.floorMod(Math.round(angle / 45), 8));
  }

  // ---------- Umrechnen ----------

  private double scale(int width, int height) {
    double x = (width - 2.0 * Theme.px(MARGIN)) / Math.max(wide, SMALLEST);
    double y = (height - 2.0 * Theme.px(MARGIN)) / Math.max(high, SMALLEST * height / width);
    return Math.min(x, y);
  }

  private Point2D.Double spot(Tree.Node node, int width, int height) {
    double scale = scale(width, height);
    return new Point2D.Double(width / 2.0 + (node.x() - left - wide / 2) * scale, height / 2.0 + (node.y() - top - high / 2) * scale);
  }

  private boolean isVisible(Tree.Node node, int width, int height) {
    if (node.id().startsWith("Ascendancy") || node.type().equals("S") || node.neighbours().length == 0) return false;
    var spot = spot(node, width, height);
    return spot.x > -20 && spot.y > -20 && spot.x < width + 20 && spot.y < height + 20;
  }

  // ---------- Zeichnen ----------

  @Override public void paint(Graphics2D g, int width, int height) {
    for (var node : tree.nodes()) {
      if (!isVisible(node, width, height)) continue;
      for (int next : node.neighbours()) {
        var other = tree.nodes().get(next);
        if (other.id().compareTo(node.id()) < 0 && isVisible(other, width, height) || other.id().startsWith("Ascendancy") || other.type().equals("S")
            || node.distance(other) > LONGEST_LINE) continue;
        boolean both = owned.contains(node.id()) && owned.contains(other.id());
        line(g, node, other, width, height, both ? Theme.GOOD : Theme.alpha(Theme.SOFT, 0.22), both ? 2.4 : 1);
      }
    }
    var before = start;
    for (var node : path) {
      if (before != null) line(g, before, node, width, height, Theme.GOLD, 3);
      before = node;
    }
    for (var node : tree.nodes()) {
      if (!isVisible(node, width, height) || path.contains(node)) continue;
      boolean mine = owned.contains(node.id());
      boolean plan = planned.contains(node.id());
      double size = Theme.px(node.isBig() ? 11 : 6);
      dot(g, node, width, height, size, mine ? Theme.GOOD : plan ? Theme.alpha(Theme.GOLD, 0.35) : Theme.alpha(Theme.SOFT, 0.28),
          plan && !mine && node.isBig() ? Theme.GOLD : null);
    }
    for (int i = 0; i < path.size(); i++) {
      var node = path.get(i);
      boolean goal = i == path.size() - 1;
      dot(g, node, width, height, Theme.px(goal ? 22 : 16), Theme.GOLD, goal ? Theme.TEXT : null);
      var number = RichText.plain("" + (i + 1), Theme.bold(goal ? 12.5 : 10.5), Theme.BACK, 100);
      var spot = spot(node, width, height);
      number.paint(g, (float) (spot.x - number.widest() / 2), (float) (spot.y - number.height() / 2.0), 0);
    }
    var taken = new ArrayList<Rectangle>();
    for (var node : path) taken.add(around(node, width, height));
    label(g, path.getLast(), path.getLast().name(), Theme.GOLD, taken, width, height);
    if (landmark != null) label(g, landmark, landmark.name(), Theme.GOOD, taken, width, height);
  }

  private Rectangle around(Tree.Node node, int width, int height) {
    var spot = spot(node, width, height);
    int half = Theme.px(11);
    return new Rectangle((int) spot.x - half, (int) spot.y - half, 2 * half, 2 * half);
  }

  private void line(Graphics2D g, Tree.Node a, Tree.Node b, int width, int height, Color color, double thick) {
    g.setColor(color);
    g.setStroke(new BasicStroke((float) thick, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    g.draw(new Line2D.Double(spot(a, width, height), spot(b, width, height)));
  }

  private void dot(Graphics2D g, Tree.Node node, int width, int height, double size, Color fill, Color edge) {
    var spot = spot(node, width, height);
    var shape = new Ellipse2D.Double(spot.x - size / 2, spot.y - size / 2, size, size);
    g.setColor(fill);
    g.fill(shape);
    if (edge == null) return;
    g.setColor(edge);
    g.setStroke(new BasicStroke(1.5f));
    g.draw(shape);
  }

  /** Schreibt den Namen über, unter, rechts oder links neben den Punkt, je nachdem, wo Platz ist. */
  private void label(Graphics2D g, Tree.Node node, String name, Color color, List<Rectangle> taken, int width, int height) {
    var text = RichText.plain(name, Theme.bold(12), color, width);
    int w = (int) Math.ceil(text.widest());
    int h = text.height();
    var spot = spot(node, width, height);
    int away = Theme.px(13);
    Rectangle best = null;
    double least = Double.MAX_VALUE;
    for (double[] shift : new double[][] {{-w / 2.0, away}, {-w / 2.0, -away - h}, {away, -h / 2.0}, {-away - w, -h / 2.0}}) {
      int x = (int) Math.clamp(spot.x + shift[0], 5, Math.max(5, width - w - 5));
      int y = (int) Math.clamp(spot.y + shift[1], 3, Math.max(3, height - h - 3));
      var box = new Rectangle(x, y, w, h);
      double hidden = 0;
      for (var other : taken) if (box.intersects(other)) {
        var both = box.intersection(other);
        hidden += (double) both.width * both.height;
      }
      if (hidden >= least) continue;
      least = hidden;
      best = box;
    }
    taken.add(best);
    text.paint(g, best.x, best.y, 1);
  }

  // ---------- Anklicken ----------

  @Override public List<Board.Spot> spots(int width, int height) {
    var out = new ArrayList<Board.Spot>();
    int half = Theme.px(9);
    var room = new Rectangle(half, half, width - 2 * half, height - 2 * half);
    for (var node : tree.nodes()) {
      if (!node.isBig() || !planned.contains(node.id()) || owned.contains(node.id()) || !isVisible(node, width, height)) continue;
      var spot = spot(node, width, height);
      if (room.contains(spot)) out.add(new Board.Spot(node.name(), new Rectangle((int) spot.x - half, (int) spot.y - half, 2 * half, 2 * half), () -> choose.accept(node.id())));
    }
    return out;
  }
}
