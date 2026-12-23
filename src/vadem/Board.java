package vadem;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.Function;
import javax.swing.JComponent;

/**
 * Zeichenfläche der Anleitung. Bausteine werden von oben nach unten aneinandergereiht. Alles bis
 * {@link #startScrolling()} bleibt oben stehen, der Rest lässt sich mit dem Mausrad verschieben.
 */
final class Board extends JComponent {
  private static final long serialVersionUID = 1L;
  static final int PAD = 14;
  private static final int RADIUS = 18;

  private interface Paint {
    void paint(Graphics2D g, boolean hot);
  }

  private record Item(String name, Rectangle area, Paint paint, Runnable click, DoubleConsumer slide, boolean fixed) {}

  private final transient List<Item> items = new ArrayList<>();
  private final transient Consumer<Point> onDrag;
  private final transient Runnable onDrop;
  private transient Function<String, List<Names.Span>> coloring = t -> List.of();
  private double solid = 0.85;
  private int width;
  private int y;
  private int fixedHeight;
  private int fullHeight;
  private int scroll;
  private transient Item hot;
  private transient Item sliding;
  private transient Item pressed;
  private transient Point grip;
  private boolean moved;

  Board(Consumer<Point> onDrag, Runnable onDrop) {
    this.onDrag = onDrag;
    this.onDrop = onDrop;
    var mouse = new Mouse();
    addMouseListener(mouse);
    addMouseMotionListener(mouse);
    addMouseWheelListener(mouse);
  }

  // ---------- Aufbau ----------

  void begin(int width, double solid, Function<String, List<Names.Span>> coloring) {
    items.clear();
    hot = null;
    this.width = width;
    this.solid = solid;
    this.coloring = coloring;
    y = px(10);
    fixedHeight = -1;
  }

  void startScrolling() {
    fixedHeight = y;
  }

  /** Schließt den Aufbau ab und liefert die Fenstergröße. */
  Dimension end(int maxHeight, boolean keepScroll) {
    if (fixedHeight < 0) fixedHeight = y;
    fullHeight = y + px(12);
    var size = new Dimension(width, Math.min(fullHeight, maxHeight));
    if (!keepScroll) scroll = 0;
    scroll = Math.clamp(scroll, 0, fullHeight - size.height);
    setPreferredSize(size);
    setSize(size);
    repaint();
    return size;
  }

  int inner() {
    return width - 2 * px(PAD);
  }

  private static int px(double size) {
    return Theme.px(size);
  }

  private void add(String name, Rectangle area, Paint paint, Runnable click, DoubleConsumer slide) {
    items.add(new Item(name, area, paint, click, slide, fixedHeight < 0));
  }

  void gap(double height) {
    y += px(height);
  }

  private RichText rich(String text, double size, boolean bold, Color color, float width) {
    var spans = color == Theme.TEXT ? coloring.apply(text) : List.<Names.Span>of();
    return new RichText(text, bold ? Theme.bold(size) : Theme.text(size), Theme.bold(size), color, width, spans);
  }

  private double outline() {
    return 1 - solid;
  }

  void text(String text, double size, boolean bold, Color color) {
    text(text, size, bold, color, null);
  }

  void text(String text, double size, boolean bold, Color color, Runnable click) {
    int x = px(PAD);
    var rich = rich(text, size, bold, color, inner());
    int top = y;
    add(text, new Rectangle(x, y, inner(), rich.height()), (g, hot) -> rich.paint(g, x, top, outline()), click, null);
    y += rich.height();
  }

  /** Beschriftung links, Text rechts daneben. Leeres fällt weg. */
  void part(String label, String value) {
    if (value.isEmpty()) return;
    int left = px(PAD + 12);
    int column = label.isEmpty() ? 0 : px(58);
    gap(5);
    var name = RichText.plain(label, Theme.text(12), Theme.SOFT, px(200));
    var rich = rich(value, 13, false, Theme.TEXT, width - left - column - px(PAD + 4));
    int top = y;
    add((label + " " + value).strip(), new Rectangle(left, y, inner(), rich.height()), (g, hot) -> {
      name.paint(g, left, top + px(1), outline());
      rich.paint(g, left + column, top, outline());
    }, null, null);
    y += rich.height();
  }

  /** Stichwort fett über seiner Erklärung, für längere Aufzählungen. */
  void point(String name, String value) {
    int left = px(PAD + 12);
    gap(6);
    var head = RichText.plain(name, Theme.bold(12.5), Theme.GOLD, inner());
    var rich = rich(value, 13, false, Theme.TEXT, width - left - px(PAD + 4));
    int top = y;
    add(name + " " + value, new Rectangle(left, y, inner(), head.height() + rich.height()), (g, hot) -> {
      head.paint(g, left, top, outline());
      rich.paint(g, left, top + head.height(), outline());
    }, null, null);
    y += head.height() + rich.height();
  }

  /** Eine Karte zum Auf- und Zuklappen: farbiger Punkt, Titel, Pfeil. */
  void row(String title, String right, boolean open, Color color, Runnable click) {
    int x = px(PAD);
    int w = inner();
    float rightWidth = right.isEmpty() ? 0 : RichText.width(right, Theme.text(12)) + px(8);
    var rich = rich(title, 13.5, open, Theme.TEXT, w - px(52) - rightWidth);
    var note = RichText.plain(right, Theme.text(12), Theme.SOFT, w);
    int h = rich.height() + px(13);
    int top = y;
    add((title + " " + right).strip(), new Rectangle(x, y, w, h), (g, hot) -> {
      card(g, x, top, w, h, open || hot ? Theme.CARD_OPEN : Theme.CARD, open ? color : null);
      g.setColor(color);
      g.fill(new RoundRectangle2D.Double(x + px(8), top + px(8), px(4), h - px(16), px(4), px(4)));
      rich.paint(g, x + px(20), top + px(6), outline());
      if (!right.isEmpty()) note.paint(g, x + w - px(26) - rightWidth + px(8), top + px(7), outline());
      Icons.control(g, open ? "ab" : "rechts", x + w - px(14), top + h / 2.0, px(12), Theme.SOFT);
    }, click, null);
    y += h;
  }

  /** Wie {@link #row}, mit einem Bild neben dem Farbbalken und einem Zeichen für das Urteil am Ende. */
  void item(String icon, String title, String right, String sign, boolean open, Color color, Runnable click) {
    int x = px(PAD);
    int w = inner();
    float rightWidth = right.isEmpty() ? 0 : RichText.width(right, Theme.text(12)) + px(8);
    var rich = rich(title, 13.5, open, Theme.TEXT, w - px(78) - rightWidth);
    var note = RichText.plain(right, Theme.text(12), Theme.SOFT, w);
    int h = Math.max(px(32), rich.height() + px(13));
    int top = y;
    add((title + " " + right).strip(), new Rectangle(x, y, w, h), (g, hot) -> {
      card(g, x, top, w, h, open || hot ? Theme.CARD_OPEN : Theme.CARD, open ? color : null);
      g.setColor(color);
      g.fill(new RoundRectangle2D.Double(x + px(8), top + px(8), px(4), h - px(16), px(4), px(4)));
      Pictures.draw(g, icon, x + px(18), top + (h - px(20)) / 2.0, px(20));
      rich.paint(g, x + px(44), top + (h - rich.height()) / 2f, outline());
      if (!right.isEmpty()) note.paint(g, x + w - px(30) - rightWidth + px(8), top + (h - note.height()) / 2f, outline());
      Pictures.draw(g, sign, x + w - px(24), top + (h - px(15)) / 2.0, px(15));
    }, click, null);
    y += h;
  }

  /** Bild und Text daneben, für einzelne Befunde. */
  void fact(String icon, String text, Color color) {
    int left = px(PAD + 12);
    gap(5);
    var rich = rich(text, 13, false, color, width - left - px(24) - px(PAD + 4));
    int top = y;
    int h = Math.max(rich.height(), px(17));
    add(text, new Rectangle(left, y, inner(), h), (g, hot) -> {
      Pictures.draw(g, icon, left, top + px(1), px(16));
      rich.paint(g, left + px(24), top, outline());
    }, null, null);
    y += h;
  }

  /** Eine Zeile einer Prüfliste: Bild, Stichwort fett, Befund dahinter und am Rand das Zeichen für das Urteil. */
  void check(String icon, String title, String text, Color color, String sign) {
    int left = px(PAD + 12);
    int right = width - px(PAD + 4) - px(15);
    gap(6);
    String line = title + "  " + text;
    var spans = new ArrayList<>(coloring.apply(line));
    spans.add(new Names.Span(0, title.length(), Theme.TEXT, true));
    var rich = new RichText(line, Theme.text(13), Theme.bold(13), color, right - left - px(32), spans);
    int top = y;
    int h = Math.max(rich.height(), px(17));
    add(title + " " + text, new Rectangle(left, y, inner(), h), (g, hot) -> {
      Pictures.draw(g, icon, left, top + px(1), px(16));
      rich.paint(g, left + px(24), top, outline());
      Pictures.draw(g, sign, right, top + px(1), px(15));
    }, null, null);
    y += h;
  }

  record Value(String icon, String text, String name, Color color) {}

  /** Bilder mit einer Zahl dahinter, bei Platzmangel in der nächsten Zeile. */
  void values(List<Value> values) {
    int x = px(PAD);
    int h = px(24);
    for (var value : values) {
      int w = px(23) + (int) Math.ceil(RichText.width(value.text(), Theme.bold(13))) + px(14);
      if (x > px(PAD) && x + w - px(14) > width - px(PAD)) {
        x = px(PAD);
        y += h;
      }
      int from = x;
      int top = y;
      var number = RichText.plain(value.text(), Theme.bold(13), value.color(), width);
      add(value.name() + " " + value.text(), new Rectangle(x, y, w, h), (g, hot) -> {
        Pictures.draw(g, value.icon(), from, top + px(2), px(18));
        number.paint(g, from + px(23), top + px(2), outline());
      }, null, null);
      x += w;
    }
    y += h;
  }

  private void card(Graphics2D g, int x, int top, int w, int h, Color fill, Color edge) {
    var shape = new RoundRectangle2D.Double(x + 0.5, top + 0.5, w - 1, h - 1, px(12), px(12));
    g.setColor(Theme.alpha(fill, solid));
    g.fill(shape);
    if (edge == null) return;
    g.setColor(Theme.alpha(edge, 0.55));
    g.setStroke(new BasicStroke(1f));
    g.draw(shape);
  }

  /** Hinweis in einem goldenen Rahmen, optional mit Knopf zum Wegklicken. */
  void notice(String text, Color color, Runnable dismiss) {
    int x = px(PAD);
    int w = inner();
    var rich = rich(text, 13, false, color, w - px(dismiss == null ? 20 : 40));
    int h = rich.height() + px(12);
    int top = y;
    add(text, new Rectangle(x, y, w, h), (g, hot) -> {
      card(g, x, top, w, h, Theme.CARD, color == Theme.TEXT ? Theme.GOLD : color);
      rich.paint(g, x + px(10), top + px(5), outline());
      if (dismiss != null) Icons.control(g, "zu", x + w - px(15), top + px(14), px(11), hot ? Theme.TEXT : Theme.SOFT);
    }, dismiss, null);
    y += h;
  }

  /** Zwischenüberschrift mit feiner Linie dahinter. */
  void heading(String text) {
    gap(6);
    int x = px(PAD);
    var rich = RichText.plain(text, Theme.title(15), Theme.GOLD, inner());
    int top = y;
    add(text, new Rectangle(x, y, inner(), rich.height()), (g, hot) -> {
      rich.paint(g, x, top, outline());
      int from = x + (int) rich.widest() + px(8);
      g.setColor(Theme.alpha(Theme.EDGE, 0.8));
      if (from < width - px(PAD)) g.drawLine(from, top + px(11), width - px(PAD), top + px(11));
    }, null, null);
    y += rich.height() + px(4);
  }

  /** Goldlinie mit kleiner Raute. */
  void divider() {
    int top = y + px(5);
    int x = px(PAD);
    add("", new Rectangle(x, y, inner(), px(10)), (g, hot) -> {
      double middle = width / 2.0;
      double gap = px(9);
      g.setColor(Theme.alpha(Theme.EDGE, 0.9));
      g.setStroke(new BasicStroke(1f));
      g.drawLine(x, top, (int) (middle - gap), top);
      g.drawLine((int) (middle + gap), top, width - x, top);
      var old = g.getTransform();
      g.translate(middle, top);
      g.rotate(Math.PI / 4);
      g.setColor(Theme.GOLD);
      double half = px(2.6);
      g.fill(new java.awt.geom.Rectangle2D.Double(-half, -half, 2 * half, 2 * half));
      g.setTransform(old);
    }, null, null);
    y += px(10);
  }

  record Control(String icon, boolean on, Runnable click) {}

  /** Zeile mit einem Text links und einem zweiten rechts. Passt der nicht daneben, steht er darunter. */
  void pair(String left, Runnable leftClick, String right, Color color, Runnable rightClick) {
    float space = inner() - RichText.width(left, Theme.text(12.5));
    int wide = (int) Math.ceil(RichText.width(right, Theme.bold(12.5)));
    int top = y;
    text(left, 12.5, false, Theme.SOFT, leftClick);
    if (right.isEmpty()) return;
    boolean beside = space > wide + px(10);
    int x = beside ? width - px(PAD) - wide : px(PAD);
    int line = beside ? top : y;
    var note = RichText.plain(right, Theme.bold(12.5), color, wide + 1);
    add(right, new Rectangle(x, line, wide, note.height()), (g, hot) -> note.paint(g, x, line, outline()), rightClick, null);
    if (!beside) y += note.height();
  }

  /** Das Zeichen des Programms über der Kopfzeile. */
  void mark() {
    int size = px(52);
    int top = y + px(4);
    add("", new Rectangle(px(PAD), top, size, size), (g, hot) -> Icons.mark(g, px(PAD) - px(2), top, size), null, null);
    y += size + px(8);
  }

  /** Kopfzeile: Titel links, Bedienzeichen rechts. */
  void header(String title, Font font, Color color, List<Control> controls) {
    int size = px(24);
    int x = px(PAD);
    int free = inner() - controls.size() * size - px(4);
    String shown = RichText.clip(title, font, free);
    var rich = RichText.plain(shown, font, color, inner());
    int top = y;
    add(title, new Rectangle(x, y, free, size), (g, hot) -> rich.paint(g, x, top + (size - rich.height()) / 2f, outline()), null, null);
    for (int i = 0; i < controls.size(); i++) {
      var control = controls.get(i);
      int left = width - px(PAD) - (controls.size() - i) * size + px(3);
      add(control.icon(), new Rectangle(left, y, size, size), (g, hot) -> {
        if (hot) card(g, left, top, size, size, Theme.CARD_OPEN, null);
        Icons.control(g, control.icon(), left + size / 2.0, top + size / 2.0, px(14), control.on() ? Theme.GOLD : hot ? Theme.TEXT : Theme.SOFT);
      }, control.click(), null);
    }
    y += size;
  }

  record Choice(String name, boolean on, Runnable click) {}

  /** Reiter als Pillen über die ganze Breite. */
  void tabs(List<Choice> tabs) {
    double total = tabs.stream().mapToDouble(t -> RichText.width(t.name(), Theme.bold(12.5))).sum();
    double spare = (inner() - total) / tabs.size();
    double left = px(PAD);
    int h = px(27);
    int top = y;
    int back = px(PAD);
    add("", new Rectangle(back, y, inner(), h), (g, hot) -> {
      g.setColor(Theme.alpha(Theme.CARD, solid));
      g.fill(new RoundRectangle2D.Double(back, top, inner(), h, h, h));
    }, null, null);
    for (var tab : tabs) {
      double w = RichText.width(tab.name(), Theme.bold(12.5)) + spare;
      double from = left;
      add(tab.name(), new Rectangle((int) left, y, (int) w, h), (g, hot) -> {
        if (tab.on()) {
          g.setColor(Theme.GOLD);
          g.fill(new RoundRectangle2D.Double(from + px(2), top + px(2), w - px(4), h - px(4), h, h));
        }
        var label = RichText.plain(tab.name(), Theme.bold(12.5), tab.on() ? Theme.BACK : hot ? Theme.TEXT : Theme.SOFT, width);
        label.paint(g, (float) (from + (w - label.widest()) / 2), top + (h - label.height()) / 2f, tab.on() ? 0 : outline());
      }, tab.click(), null);
      left += w;
    }
    y += h;
  }

  enum Look { MAIN, SECOND, QUIET }

  record Button(String name, Look look, Runnable click) {}

  /** Knöpfe nebeneinander, bei Platzmangel in der nächsten Zeile. */
  void buttons(int indent, List<Button> buttons) {
    int h = px(26);
    int left = px(PAD + indent);
    int x = left;
    for (var button : buttons) {
      int w = (int) RichText.width(button.name(), Theme.bold(12.5)) + px(button.look() == Look.QUIET ? 12 : 24);
      if (x > left && x + w > width - px(PAD)) {
        x = left;
        y += h + px(5);
      }
      int from = x;
      int top = y;
      add(button.name(), new Rectangle(x, y, w, h), (g, hot) -> {
        var shape = new RoundRectangle2D.Double(from + 0.5, top + 0.5, w - 1, h - 1, h, h);
        Color color = hot ? Theme.TEXT : Theme.SOFT;
        if (button.look() == Look.MAIN) {
          g.setColor(hot ? Color.WHITE : Theme.TEXT);
          g.fill(shape);
          color = Theme.BACK;
        } else if (button.look() == Look.SECOND) {
          g.setColor(Theme.alpha(hot ? Theme.CARD_OPEN : Theme.CARD, Math.max(solid, 0.4)));
          g.fill(shape);
          g.setColor(Theme.EDGE);
          g.setStroke(new BasicStroke(1f));
          g.draw(shape);
          color = Theme.TEXT;
        }
        var label = RichText.plain(button.name(), Theme.bold(12.5), color, width);
        label.paint(g, from + (w - label.widest()) / 2, top + (h - label.height()) / 2f, button.look() == Look.QUIET ? outline() : 0);
      }, button.click(), null);
      x += w + px(6);
    }
    y += h;
  }

  /** Regler von min bis max. */
  void slider(String name, String shown, int value, int min, int max, Consumer<Integer> change) {
    int x = px(PAD);
    int w = inner();
    int labels = px(112);
    int right = px(50);
    int h = px(26);
    int top = y;
    int from = x + labels;
    int length = w - labels - right;
    var label = RichText.plain(name, Theme.text(13), Theme.TEXT, w);
    var number = RichText.plain(shown, Theme.text(12.5), Theme.SOFT, w);
    add(name, new Rectangle(x, y, labels, h), (g, hot) -> label.paint(g, x, top + px(4), outline()), null, null);
    add(name + " Regler", new Rectangle(from, y, length, h), (g, hot) -> {
      double share = (value - min) / (double) (max - min);
      int middle = top + h / 2;
      g.setColor(Theme.alpha(Theme.SOFT, 0.35));
      g.fill(new RoundRectangle2D.Double(from, middle - px(2), length, px(4), px(4), px(4)));
      g.setColor(Theme.GOLD);
      g.fill(new RoundRectangle2D.Double(from, middle - px(2), length * share, px(4), px(4), px(4)));
      double knob = px(hot ? 8 : 7);
      g.fill(new java.awt.geom.Ellipse2D.Double(from + length * share - knob, middle - knob, 2 * knob, 2 * knob));
      number.paint(g, from + length + px(12), top + px(5), outline());
    }, null, share -> change.accept((int) Math.round(min + share * (max - min))));
    y += h;
  }

  /** Eine Einstellung mit einem Wert, der sich nach links und rechts durchblättern lässt. */
  void stepper(String name, String value, Runnable back, Runnable forward) {
    int x = px(PAD);
    int w = inner();
    int h = px(26);
    int top = y;
    int size = px(24);
    int column = px(84);
    var label = RichText.plain(name, Theme.text(13), Theme.TEXT, w - 2 * size - column);
    add(name, new Rectangle(x, y, w - 2 * size - column, h), (g, hot) -> label.paint(g, x, top + px(4), outline()), null, null);
    int left = x + w - 2 * size - column;
    var shown = RichText.plain(RichText.clip(value, Theme.bold(12.5), column), Theme.bold(12.5), Theme.GOLD, w);
    arrow(name, "links", left, top, size, back);
    add(value, new Rectangle(left + size, y, column, h), (g, hot) ->
        shown.paint(g, left + size + (column - shown.widest()) / 2, top + px(5), outline()), null, null);
    arrow(name, "rechts", left + size + column, top, size, forward);
    y += h;
  }

  private void arrow(String name, String icon, int left, int top, int size, Runnable click) {
    add(name + " " + icon, new Rectangle(left, top, size, size), (g, hot) -> {
      card(g, left, top, size, size, hot ? Theme.CARD_OPEN : Theme.CARD, null);
      Icons.control(g, icon, left + size / 2.0, top + size / 2.0, px(12), hot ? Theme.TEXT : Theme.SOFT);
    }, click, null);
  }

  /** Schalter an oder aus. */
  void toggle(String name, boolean on, Runnable click) {
    int x = px(PAD);
    int w = inner();
    int h = px(26);
    int top = y;
    var label = RichText.plain(name, Theme.text(13), Theme.TEXT, w - px(50));
    int full = Math.max(h, label.height() + px(8));
    add(name + (on ? " an" : " aus"), new Rectangle(x, y, w, full), (g, hot) -> {
      label.paint(g, x, top + px(4), outline());
      int tw = px(36);
      int th = px(19);
      double left = x + w - tw;
      g.setColor(on ? Theme.GOLD : Theme.alpha(Theme.SOFT, 0.35));
      g.fill(new RoundRectangle2D.Double(left, top + px(3), tw, th, th, th));
      g.setColor(on ? Theme.BACK : Theme.TEXT);
      double knob = th - px(5);
      g.fill(new java.awt.geom.Ellipse2D.Double(on ? left + tw - knob - px(2.5) : left + px(2.5), top + px(5.5), knob, knob));
    }, click, null);
    y += full;
  }

  /** Fortschrittsbalken. */
  void bar(int done, int all) {
    int x = px(PAD);
    int w = inner();
    int top = y + px(4);
    add("", new Rectangle(x, y, w, px(12)), (g, hot) -> {
      g.setColor(Theme.alpha(Theme.SOFT, 0.3));
      g.fill(new RoundRectangle2D.Double(x, top, w, px(5), px(5), px(5)));
      g.setColor(Theme.GOOD);
      g.fill(new RoundRectangle2D.Double(x, top, w * (double) done / Math.max(1, all), px(5), px(5), px(5)));
    }, null, null);
    y += px(14);
  }

  /** Ein Bild über die ganze Breite. Der Maler bekommt die linke obere Ecke und die Größe. */
  void picture(int height, Picture picture) {
    int x = px(PAD);
    int top = y;
    int w = inner();
    int h = px(height);
    add("", new Rectangle(x, y, w, h), (g, hot) -> {
      card(g, x, top, w, h, Theme.CARD, Theme.EDGE);
      var own = (Graphics2D) g.create();
      own.clip(new RoundRectangle2D.Double(x + 1, top + 1, w - 2, h - 2, px(12), px(12)));
      own.translate(x, top);
      picture.paint(own, w, h);
      own.dispose();
    }, null, null);
    for (var spot : picture.spots(w, h)) {
      var area = spot.area();
      add(spot.name(), new Rectangle(x + area.x, top + area.y, area.width, area.height), (g, hot) -> {
        if (hot) hint(g, spot.name(), x + area.x + area.width / 2.0, top + area.y, x, w);
      }, spot.click(), null);
    }
    y += h;
  }

  interface Picture {
    void paint(Graphics2D g, int width, int height);

    List<Spot> spots(int width, int height);
  }

  /** Anklickbare Stelle in einem Bild. Der Name erscheint, solange die Maus darüber steht. */
  record Spot(String name, Rectangle area, Runnable click) {}

  private void hint(Graphics2D g, String text, double middle, int bottom, int left, int room) {
    var label = RichText.plain(text, Theme.bold(12), Theme.TEXT, room);
    double w = label.widest() + px(14);
    int h = label.height() + px(5);
    double x = Math.clamp(middle - w / 2, left + 2, Math.max(left + 2, left + room - w - 2));
    int top = Math.max(px(2), bottom - h - px(3));
    g.setColor(Theme.BACK);
    g.fill(new RoundRectangle2D.Double(x, top, w, h, px(8), px(8)));
    g.setColor(Theme.GOLD);
    g.setStroke(new BasicStroke(1f));
    g.draw(new RoundRectangle2D.Double(x, top, w, h, px(8), px(8)));
    label.paint(g, (float) x + px(7), top + px(2), 0);
  }

  /** Kartenzeichen mit Erklärung. */
  void legend(String type, String meaning) {
    int x = px(PAD + 8);
    int top = y;
    var rich = RichText.plain(meaning, Theme.text(13), Theme.TEXT, inner() - px(34));
    int h = Math.max(px(22), rich.height() + px(5));
    add(meaning, new Rectangle(x, y, inner(), h), (g, hot) -> {
      Icons.place(g, type, x + px(9), top + px(10), px(16));
      rich.paint(g, x + px(28), top + px(2), outline());
    }, null, null);
    y += h;
  }

  // ---------- Zeichnen ----------

  @Override protected void paintComponent(Graphics graphics) {
    var g = Theme.smooth(graphics);
    g.setComposite(AlphaComposite.Clear);
    g.fillRect(0, 0, getWidth(), getHeight());
    g.setComposite(AlphaComposite.SrcOver);
    frame(g, getWidth(), getHeight(), solid);
    for (var item : items) if (item.fixed()) item.paint().paint(g, item == hot);
    g.clipRect(0, fixedHeight, getWidth(), getHeight() - fixedHeight - px(6));
    g.translate(0, -scroll);
    for (var item : items) if (!item.fixed()) item.paint().paint(g, item == hot);
    g.translate(0, scroll);
    int room = getHeight() - fixedHeight - px(12);
    int content = fullHeight - fixedHeight - px(12);
    if (content > room) {
      double length = Math.max(px(24), room * (double) room / content);
      double from = fixedHeight + (room - length) * scroll / (content - room);
      g.setColor(Theme.alpha(Theme.GOLD, 0.6));
      g.fill(new RoundRectangle2D.Double(getWidth() - px(6), from, px(3), length, px(3), px(3)));
    }
    g.dispose();
  }

  /**
   * Fensterhintergrund mit runden Ecken. Ganz durchsichtig wird er nie, sonst gingen Klicks neben den Text
   * versehentlich ins Spiel.
   */
  static void frame(Graphics2D g, int width, int height, double solid) {
    var shape = new RoundRectangle2D.Double(0.5, 0.5, width - 1, height - 1, px(RADIUS) * 2, px(RADIUS) * 2);
    g.setColor(Theme.alpha(Theme.BACK, Math.max(solid, 0.012)));
    g.fill(shape);
    if (solid < 0.05) return;
    g.setColor(Theme.alpha(Theme.EDGE, 0.35 + solid * 0.5));
    g.setStroke(new BasicStroke(1f));
    g.draw(shape);
  }

  // ---------- Maus ----------

  private Item at(Point p) {
    for (var item : items.reversed()) {
      if (item.click() == null && item.slide() == null) continue;
      if (!item.fixed() && p.y < fixedHeight) continue;
      if (item.area().contains(p.x, item.fixed() ? p.y : p.y + scroll)) return item;
    }
    return null;
  }

  /** Alles Sichtbare als Text, für Tests. */
  List<String> texts() {
    return items.stream().map(Item::name).filter(n -> !n.isEmpty()).toList();
  }

  /** Mitte der anklickbaren Fläche, deren Text so anfängt, oder null. Für Tests. */
  Point find(String start) {
    for (var item : items) if (item.name().startsWith(start) && (item.click() != null || item.slide() != null))
      return new Point((int) item.area().getCenterX(), (int) item.area().getCenterY() - (item.fixed() ? 0 : scroll));
    return null;
  }

  private final class Mouse extends MouseAdapter {
    @Override public void mousePressed(MouseEvent e) {
      var item = at(e.getPoint());
      pressed = item;
      moved = false;
      sliding = item != null && item.slide() != null ? item : null;
      grip = item == null && e.getY() < fixedHeight ? e.getPoint() : null;
      if (sliding != null) slide(e);
    }

    @Override public void mouseDragged(MouseEvent e) {
      if (sliding != null) slide(e);
      if (grip == null) return;
      moved = true;
      onDrag.accept(new Point(e.getXOnScreen() - grip.x, e.getYOnScreen() - grip.y));
    }

    @Override public void mouseReleased(MouseEvent e) {
      if (moved) onDrop.run();
      else if (sliding == null && e.getButton() == MouseEvent.BUTTON1) {
        var item = at(e.getPoint());
        if (item != null && pressed != null && item.area().equals(pressed.area())) item.click().run();
      }
      sliding = null;
      grip = null;
      moved = false;
    }

    private void slide(MouseEvent e) {
      var area = sliding.area();
      sliding.slide().accept(Math.clamp((e.getX() - area.x) / (double) area.width, 0, 1));
    }

    @Override public void mouseMoved(MouseEvent e) {
      var item = at(e.getPoint());
      if (item == hot) return;
      hot = item;
      setCursor(Cursor.getPredefinedCursor(item != null ? Cursor.HAND_CURSOR : e.getY() < fixedHeight ? Cursor.MOVE_CURSOR : Cursor.DEFAULT_CURSOR));
      repaint();
    }

    @Override public void mouseExited(MouseEvent e) {
      hot = null;
      repaint();
    }

    @Override public void mouseWheelMoved(MouseWheelEvent e) {
      int next = Math.clamp(scroll + (int) (e.getPreciseWheelRotation() * px(48)), 0, Math.max(0, fullHeight - getHeight()));
      if (next == scroll) return;
      scroll = next;
      hot = at(e.getPoint());
      repaint();
    }
  }
}
