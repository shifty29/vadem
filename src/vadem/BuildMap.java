package vadem;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import static vadem.Theme.px;

/** Gesamter geplanter Baum im Maßstab der Spieldaten. Ein Klick zeigt einen Knoten, er verteilt nichts. */
final class BuildMap implements Board.Picture {
  private final Tree tree;
  private final BuildAnalysis.Plan plan;
  private final Map<String, Tree.Node> nodes = new LinkedHashMap<>();
  private final Consumer<String> choose;
  private final String selected;
  private final Rectangle bounds;

  BuildMap(Tree tree, BuildAnalysis.Plan plan, String selected, Consumer<String> choose) {
    this.tree = tree;
    this.plan = plan;
    this.choose = choose;
    this.selected = selected;
    bounds = new Rectangle(0, 0, -1, -1);
    for (var n : tree.nodes()) if (plan.goal().contains(n.id()) || plan.current().contains(n.id()) || plan.owned().contains(n.id())) {
      nodes.put(n.id(), n);
      bounds.add(n.x(), n.y());
    }
  }

  private Point at(Tree.Node n, int w, int h) {
    double scale = Math.min((w - px(64.0)) / (double) Math.max(1000, bounds.width), (h - px(56.0)) / (double) Math.max(1000, bounds.height));
    return new Point((int) Math.round(w / 2.0 + (n.x() - bounds.getCenterX()) * scale),
        (int) Math.round(h / 2.0 + (n.y() - bounds.getCenterY()) * scale));
  }

  Color color(String id) {
    return plan.owned().contains(id) ? Theme.GOOD : plan.current().contains(id) ? Theme.GOLD : Theme.LEAGUE;
  }

  String state(String id) {
    if (plan.owned().contains(id)) return plan.goal().isEmpty() || plan.current().contains(id) || plan.goal().contains(id) ? "Verteilt" : "Außerhalb des Plans";
    return plan.current().contains(id) ? "Aktuelle Stufe" : "Endziel";
  }

  public void paint(Graphics2D g, int w, int h) {
    g.setColor(Theme.BACK);
    g.fillRect(0, 0, w, h);
    g.setColor(Theme.alpha(Theme.LINES, 0.4));
    for (int x = px(15); x < w; x += px(20)) for (int y = px(15); y < h; y += px(20)) g.fillRect(x, y, px(1), px(1));
    g.setStroke(new BasicStroke(px(2), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    for (var n : nodes.values()) {
      var a = at(n, w, h);
      for (int i : n.neighbours()) {
        var other = tree.nodes().get(i);
        if (!nodes.containsKey(other.id()) || other.id().compareTo(n.id()) <= 0 || other.distance(n) > 2500) continue;
        var b = at(other, w, h);
        g.setColor(Theme.alpha(color(n.id()) == color(other.id()) ? color(n.id()) : Theme.SOFT, 0.56));
        g.drawLine(a.x, a.y, b.x, b.y);
      }
    }
    var labels = new ArrayList<Rectangle>();
    for (var n : nodes.values()) {
      var p = at(n, w, h);
      int r = px(n.isBig() ? 6 : 3.5);
      g.setColor(Theme.BACK);
      g.fillOval(p.x-r-1, p.y-r-1, 2*r+2, 2*r+2);
      g.setColor(color(n.id()));
      if (plan.owned().contains(n.id())) g.fillOval(p.x-r, p.y-r, 2*r, 2*r);
      else g.drawOval(p.x-r, p.y-r, 2*r, 2*r);
      if (n.isBig()) g.drawOval(p.x-r-px(3), p.y-r-px(3), 2*r+px(6), 2*r+px(6));
      if (selected.equals(n.id())) {
        g.setColor(Theme.TEXT);
        g.drawOval(p.x-px(13), p.y-px(13), px(26), px(26));
      }
      labels.add(new Rectangle(p.x-r, p.y-r, 2*r, 2*r));
    }
    int shown = 0;
    for (var n : nodes.values()) {
      if (!n.isBig() || shown == 5) continue;
      var p = at(n, w, h);
      var text = RichText.plain(n.name(), Theme.bold(12), color(n.id()), px(156));
      int width = (int) Math.ceil(text.widest()) + px(8);
      int height = text.height() + px(4);
      for (int side : new int[]{1, -1}) {
        int x = p.x + (side > 0 ? px(12) : -px(12)-width);
        int y = p.y - height/2;
        var box = new Rectangle(x, y, width, height);
        if (x < 0 || y < 0 || x+width > w || y+height > h || labels.stream().anyMatch(box::intersects)) continue;
        g.setColor(Theme.alpha(Theme.HEAD, 0.96));
        g.fill(box);
        text.paint(g, x+px(4), y+px(2), 0);
        labels.add(box);
        shown++;
        break;
      }
    }
  }

  public List<Board.Spot> spots(int width, int height) {
    var out = new ArrayList<Board.Spot>();
    for (var n : nodes.values()) {
      Point p = at(n, width, height);
      int r = px(n.isBig() ? 9 : 5);
      out.add(new Board.Spot(n.name() + " · " + state(n.id()), new Rectangle(p.x-r, p.y-r, 2*r, 2*r), () -> choose.accept(n.id())));
    }
    return out;
  }
}
