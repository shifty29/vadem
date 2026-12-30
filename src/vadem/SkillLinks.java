package vadem;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import static vadem.Theme.px;

/** Das aktive Gem mit seinen Supports. Herkunft steht zusätzlich zur Farbe direkt am Link. */
final class SkillLinks implements Board.Picture {
  private record Link(String name, String note, Color color) {}
  private final List<Link> links = new ArrayList<>();
  private final BuildAnalysis build;
  private final boolean plan;

  SkillLinks(BuildAnalysis build) {
    this.build = build;
    plan = build.planned.containsKey(build.focus);
    var actual = build.actual.getOrDefault(build.focus, List.of());
    var wanted = build.planned.getOrDefault(build.focus, List.of());
    var all = new LinkedHashSet<>(wanted);
    all.addAll(actual);
    for (String support : all) {
      boolean a = actual.contains(support), b = wanted.contains(support);
      links.add(new Link(support, a && b ? "Figur und Build" : a ? "An deiner Figur" : "Im Build", a && b ? Theme.GOOD : a ? Theme.LEAGUE : Theme.GOLD));
    }
  }

  int height() {
    return Math.max(108, 16 + 46 * links.size());
  }

  private static void title(Graphics2D g, String title, String sub, int x, int y, int room, Color color) {
    var name = RichText.plain(title, Theme.bold(13.5), Theme.TEXT, room);
    var note = RichText.plain(sub, Theme.text(12), color, room);
    int top = y - (name.height() + note.height())/2;
    name.paint(g, x, top, 0);
    note.paint(g, x, top + name.height(), 0);
  }

  public void paint(Graphics2D g, int w, int h) {
    int middle = h/2;
    int join = (int) (w*0.43);
    int to = join + px(34);
    g.setColor(Theme.BACK);
    g.fillRect(0, 0, w, h);
    int start = middle - px(46) * (links.size()-1)/2;
    var active = build.actual.containsKey(build.focus);
    var color = active ? plan ? Theme.GOOD : Theme.LEAGUE : Theme.GOLD;
    Pictures.draw(g, "skill-gem", px(12), middle - px(15), px(30));
    title(g, build.focus, (build.level > 0 ? "Stufe " + build.level + " · " : "") + (active ? plan ? "Figur und Build" : "An deiner Figur" : "Im Build"),
        px(51), middle, join - px(56), color);
    if (links.isEmpty()) {
      title(g, "Keine Supports", "Für diesen Skill erfasst", to, middle, w - to - px(5), Theme.SOFT);
      return;
    }
    g.setStroke(new BasicStroke(px(1.5)));
    for (int i = 0; i < links.size(); i++) {
      var link = links.get(i);
      int y = start + i * px(46);
      g.setColor(Theme.alpha(link.color(), 0.62));
      g.drawLine(join, middle, join+px(11), middle);
      g.drawLine(join+px(11), middle, join+px(11), y);
      g.drawLine(join+px(11), y, to-px(4), y);
      g.fillOval(to-px(7), y-px(3), px(6), px(6));
      Pictures.draw(g, "support-gem", to+px(4), y-px(10), px(20));
      title(g, link.name(), link.note(), to+px(31), y, w-to-px(39), link.color());
    }
  }

  public List<Board.Spot> spots(int width, int height) {
    return List.of();
  }
}
