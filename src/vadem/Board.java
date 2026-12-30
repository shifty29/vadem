package vadem;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.Function;
import javax.swing.JComponent;

/**
 * Zeichenfläche der Anleitung, aufgebaut wie ein Blatt mit Randspalte: Text steht rechts, in der schmalen Spalte links stehen Zeichen,
 * Bilder und der Weg. Bausteine werden von oben nach unten aneinandergereiht. Alles bis {@link #startScrolling()} bleibt oben
 * stehen, der Rest lässt sich mit dem Mausrad verschieben.
 */
final class Board extends JComponent {
  private static final long serialVersionUID = 1L;
  /** Hier fängt der Text an. Davor liegt die Randspalte. */
  private static final int LEFT = 36;
  private static final int RIGHT = 14;
  /** Die Mitte der Randspalte. Dort stehen Zeichen, und dort verläuft der Weg. */
  private static final int MARGIN = 18;
  /** Bei einem Abstecher laufen zwei Wege nebeneinander: links bleibt der Hauptweg, rechts liegt der Umweg. */
  private static final int MAIN_WAY = 11;
  private static final int SIDE_WAY = 23;
  private static final int CORNER = 13;
  private static final int SOFT_EDGE = 3;

  /** Wozu die Fläche hinter mehreren Bausteinen gehört. */
  private enum Panel { STEP, NOTICE, OPEN }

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
  private transient Panel panel;
  private transient Color panelEdge;
  private int panelTop;
  private int panelStart;
  /** Auf dieser Höhe steht der Schritt, um den es geht, und hier geht es danach weiter. -1, wenn nicht. */
  private int here;
  private int after;
  private int firstStop;
  private boolean marked;
  private boolean isDetour;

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
    marked = false;
    here = -1;
    after = -1;
  }

  void startScrolling() {
    fixedHeight = y;
  }

  boolean moving() {
    return moved;
  }

  /** Wie weit der Text gerade verschoben ist. */
  int scroll() {
    return scroll;
  }

  /** Schließt den Aufbau ab und liefert die Fenstergröße. from ist die Lesestelle, an der es weitergeht. */
  Dimension end(int maxHeight, int from) {
    if (here >= 0) way();
    if (fixedHeight < 0) fixedHeight = y;
    fullHeight = y + px(12);
    var size = new Dimension(width, Math.min(fullHeight, maxHeight));
    scroll = Math.clamp(from, 0, fullHeight - size.height);
    setPreferredSize(size);
    setSize(size);
    repaint();
    return size;
  }

  int inner() {
    return right() - left();
  }

  private static int left() {
    return px(LEFT);
  }

  private int right() {
    return width - px(RIGHT);
  }

  private static int px(double size) {
    return Theme.px(size);
  }

  private void add(String name, Rectangle area, Paint paint, Runnable click, DoubleConsumer slide) {
    items.add(new Item(name, area, paint, click, slide, fixedHeight < 0));
  }

  /** Rahmen um die ganze Gruppe. Aufklappbare Karten behalten ihre eigenen Flächen. */
  void highlight(Runnable body) {
    int first = items.size();
    int top = y;
    gap(5);
    body.run();
    int h = y - top;
    items.add(first, new Item("", new Rectangle(0, top, width, h), (g, hot) -> {
      fill(g, px(5), top, width - px(10), h, Theme.CARD);
      g.setColor(Theme.alpha(Theme.GOLD, 0.75));
      g.draw(new Rectangle2D.Double(px(5), top, width - px(10), h - 1));
    }, null, null, fixedHeight < 0));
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
    int x = left();
    var rich = rich(text, size, bold, color, inner());
    int top = y;
    add(text, new Rectangle(x, y, inner(), rich.height()), (g, hot) -> rich.paint(g, x, top, outline()), click, null);
    y += rich.height();
  }

  /** Beschriftung links, Text rechts daneben. Leeres fällt weg. Eine Ziffer bekommt eine schmale Spalte, ein Leerzeichen hält die normale frei. */
  void part(String label, String value) {
    if (value.isEmpty()) return;
    if (RichText.width(label, Theme.text(12)) > px(56)) {
      point(label, value);
      return;
    }
    int left = left();
    int column = label.isEmpty() ? 0 : label.matches("\\d") ? px(18) : px(61);
    gap(5);
    var name = RichText.plain(label, Theme.text(12), Theme.SOFT, px(200));
    var rich = rich(value, 13, false, Theme.TEXT, inner() - column);
    int top = y;
    add((label + " " + value).strip(), new Rectangle(left, y, inner(), rich.height()), (g, hot) -> {
      name.paint(g, left, top + px(1), outline());
      rich.paint(g, left + column, top, outline());
    }, null, null);
    y += rich.height();
  }

  /** Stichwort fett über seiner Erklärung, für längere Aufzählungen. */
  void point(String name, String value) {
    int left = left();
    gap(6);
    var head = RichText.plain(name, Theme.bold(12.5), Theme.GOLD, inner());
    var rich = rich(value, 13, false, Theme.TEXT, inner());
    int top = y;
    add(name + " " + value, new Rectangle(left, y, inner(), head.height() + rich.height()), (g, hot) -> {
      head.paint(g, left, top, outline());
      rich.paint(g, left, top + head.height(), outline());
    }, null, null);
    y += head.height() + rich.height();
  }

  /**
   * Eine Zeile zum Anklicken. icon ist ein Bild oder leer, dann steht in der Randspalte ein Zeichen, dessen Form und Farbe sagen, was es ist.
   * sub ist die blassere Zeile unter dem Titel. sign ist ein Zeichen aus {@link Icons#sign} am rechten Rand und ersetzt den Pfeil.
   */
  record Card(String icon, String title, String sub, String right, String sign, Color color) {
    Card(String title, String right, Color color) {
      this("", title, "", right, "", color);
    }
  }

  /** Eine Zeile zum Aufklappen. Ist sie offen, gehört alles bis {@link #endPanel()} dazu, und in der Randspalte läuft ein Strich daneben her. */
  void card(Card card, boolean open, Runnable click) {
    if (open) panel(Panel.OPEN, card.color());
    int x = left();
    int end = right();
    boolean picture = !card.icon().isEmpty();
    float rightWidth = card.right().isEmpty() ? 0 : RichText.width(card.right(), Theme.text(12)) + px(8);
    float room = inner() - px(20);
    var title = rich(card.title(), 13.5, open, Theme.TEXT, room - rightWidth);
    var sub = RichText.plain(card.sub(), Theme.text(12.5), Theme.SOFT, room);
    var note = RichText.plain(card.right(), Theme.text(12), Theme.SOFT, width);
    int text = title.height() + (card.sub().isEmpty() ? 0 : sub.height());
    int h = Math.max(px(picture ? 30 : 0), text + px(9));
    int top = y;
    add((card.title() + " " + card.sub() + " " + card.right()).strip().replaceAll(" +", " "), new Rectangle(px(6), y, end - px(6), h), (g, hot) -> {
      if (hot) fill(g, px(6), top, width - px(12), h, Theme.CARD_OPEN);
      if (picture) Pictures.draw(g, card.icon(), px(MARGIN) - px(10), top + px(5), px(20));
      else Icons.bullet(g, card.color(), px(MARGIN), top + px(4.5) + title.line() / 2, px(13));
      title.paint(g, x, top + px(4), outline());
      if (!card.sub().isEmpty()) sub.paint(g, x, top + px(4) + title.height(), outline());
      if (!card.right().isEmpty()) note.paint(g, end - px(20) - rightWidth + px(8), top + px(5), outline());
      double middle = top + px(4) + title.line() / 2;
      if (!card.sign().isEmpty()) Icons.sign(g, card.sign(), end - px(7), middle, px(13));
      else if (click != null) Icons.control(g, open ? "ab" : "rechts", end - px(6), middle, px(12), hot ? Theme.TEXT : Theme.SOFT);
    }, click, null);
    y += h;
  }

  /** Der eine Schritt, um den es gerade geht. Er ist größer geschrieben, immer offen, und der Weg in der Randspalte führt zu ihm. */
  void focus(String title, boolean isDetour) {
    panel(Panel.STEP, Theme.GOLD);
    int x = left();
    gap(3);
    var rich = rich(title, 16.5, true, Theme.TEXT, inner());
    int top = y;
    stop(isDetour, top + (int) (rich.line() / 2));
    add(title, new Rectangle(x, y, inner(), rich.height()), (g, hot) -> rich.paint(g, x, top, outline()), null, null);
    y += rich.height();
  }

  /** In der kleinen Ansicht steht der Schritt in der nächsten Zeile. */
  void stop(boolean isDetour) {
    stop(isDetour, y + px(9));
  }

  /** Steht schon ein Schritt groß da, hat der Weg sein Ziel, und ein zweiter bekommt keins mehr. */
  private void stop(boolean isDetour, int at) {
    if (here >= 0) return;
    here = at;
    this.isDetour = isDetour;
  }

  /** Bis hierher führt der Weg nach dem Schritt weiter. Gemeint ist die nächste Zeile. */
  void then() {
    if (here >= 0 && after < 0) after = y + px(9);
  }

  /**
   * Der Weg in der Randspalte: durchgezogen bis zu dem Schritt, der dran ist, gepunktet bis zu dem danach. Bei einem Abstecher zweigt er ab, und
   * der Hauptweg läuft daneben weiter, bis beide wieder zusammenkommen.
   */
  private void way() {
    int top = fixedHeight < 0 ? firstStop : fixedHeight;
    int at = here;
    int next = after;
    boolean detour = isDetour;
    boolean fixed = fixedHeight < 0;
    int first = 0;
    while (first < items.size() && items.get(first).fixed() && !(fixed && first > 0)) first++;
    items.add(first, new Item("", new Rectangle(0, 0, 0, 0), (g, hot) -> {
      double main = px(detour ? MAIN_WAY : MARGIN);
      double side = px(detour ? SIDE_WAY : MARGIN);
      double bend = side - main;
      double end = next < 0 ? at : next;
      var solid = new BasicStroke(px(2), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND);
      var dotted = new BasicStroke(px(2), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1, new float[] {px(3), px(4)}, 0);
      if (detour && next >= 0) {
        g.setColor(Theme.alpha(Theme.SOFT, 0.55));
        g.setStroke(solid);
        g.draw(line(main, top, main, end));
      }
      if (next >= 0) {
        g.setColor(detour ? Theme.GOLD : Theme.alpha(Theme.SOFT, 0.7));
        g.setStroke(dotted);
        g.draw(detour ? line(side, at, side, end - bend, main, end) : line(main, at, main, end));
      }
      g.setColor(Theme.GOLD);
      g.setStroke(solid);
      g.draw(detour ? line(main, top, main, Math.max(top, at - bend - px(4)), side, at - px(4), side, at) : line(main, top, main, at));
      Icons.stop(g, side, at, px(13), true);
      if (next >= 0) Icons.stop(g, main, end, px(9), false);
    }, null, null, fixed));
  }

  private static Path2D line(double... points) {
    var path = new Path2D.Double();
    path.moveTo(points[0], points[1]);
    for (int i = 2; i < points.length; i += 2) path.lineTo(points[i], points[i + 1]);
    return path;
  }

  private void panel(Panel kind, Color edge) {
    panel = kind;
    panelEdge = edge;
    panelTop = y;
    panelStart = items.size();
  }

  /** Schließt ab, was seit dem Öffnen dazugekommen ist. Eine Frage liegt auf einer eigenen Fläche, neben Aufgeklapptem läuft ein Strich her. */
  void endPanel() {
    gap(panel == Panel.OPEN ? 5 : 9);
    int top = panelTop;
    int h = y - top;
    var edge = panelEdge;
    if (panel == Panel.STEP) return;
    boolean notice = panel == Panel.NOTICE;
    items.add(panelStart, new Item("", new Rectangle(0, top, width, h), (g, hot) -> {
      if (notice) {
        fill(g, px(8), top, width - px(16), h, Theme.CARD);
        g.setColor(edge);
        g.fill(new Rectangle2D.Double(px(8), top, px(3), h));
      } else {
        g.setColor(Theme.alpha(edge, 0.6));
        g.fill(new Rectangle2D.Double(px(MARGIN) - px(0.75), top + px(23), px(1.5), h - px(26)));
      }
    }, null, null, fixedHeight < 0));
  }

  /** Bild und Text daneben, für einzelne Befunde. */
  void fact(String icon, String text, Color color) {
    int left = left();
    gap(5);
    var rich = rich(text, 13, false, color, inner() - px(24));
    int top = y;
    int h = Math.max(rich.height(), px(17));
    add(text, new Rectangle(left, y, inner(), h), (g, hot) -> {
      Pictures.draw(g, icon, left, top + px(1), px(16));
      rich.paint(g, left + px(24), top, outline());
    }, null, null);
    y += h;
  }

  /** Der Weg zurück zur Übersicht, immer an derselben Stelle. */
  void back(Runnable click) {
    text("‹ Zurück", 12.5, true, Theme.GOLD, click);
  }

  /** Verweise nebeneinander, erkennbar am kleinen Pfeil dahinter. Ist kein Platz mehr, geht es darunter weiter. */
  void links(List<Choice> links) {
    flow(left(), right(), links, true);
  }

  /** Ein Buchstabe in der Randspalte und daneben alles, was damit anfängt, zum Anklicken. */
  void index(String letter, List<Choice> names) {
    gap(5);
    int top = y;
    var head = RichText.plain(letter, Theme.title(15), Theme.GOLD, px(20));
    add(letter, new Rectangle(px(8), y, px(20), head.height()), (g, hot) -> head.paint(g, px(MARGIN) - head.widest() / 2, top, outline()), null, null);
    flow(left(), right(), names, false);
  }

  private void flow(int left, int end, List<Choice> links, boolean arrow) {
    int x = left;
    int h = 0;
    for (var link : links) {
      var plain = RichText.plain(link.name(), Theme.text(12.5), arrow ? Theme.SOFT : Theme.TEXT, end - left - px(16));
      var bright = RichText.plain(link.name(), Theme.text(12.5), arrow ? Theme.TEXT : Theme.GOLD, end - left - px(16));
      int w = (int) plain.widest() + px(arrow ? 18 : 2);
      if (x > left && x + w > end) {
        x = left;
        y += h;
      }
      h = plain.height() + px(4);
      int from = x;
      int top = y;
      int bottom = y + h;
      add(link.name(), new Rectangle(x, y, w, h), (g, hot) -> {
        (hot ? bright : plain).paint(g, from, top + px(2), outline());
        if (arrow) Icons.control(g, "rechts", from + plain.end() + px(9), bottom - px(10), px(9), hot ? Theme.TEXT : Theme.GOLD);
      }, link.click(), null);
      x += w + px(14);
    }
    y += h;
  }

  void link(String text, Runnable click) {
    links(List.of(new Choice(text, false, click)));
  }

  record Value(String icon, String text, String name, Color color) {}

  /** Bilder mit einer Zahl oder einem Namen dahinter, bei Platzmangel in der nächsten Zeile. Zu einer Zahl steht darunter, was sie misst, denn das Bild allein kennt nicht jeder. */
  void values(List<Value> values) {
    int x = left();
    int h = px(values.stream().allMatch(v -> v.name().isEmpty()) ? 24 : 40);
    for (var value : values) {
      int w = px(23) + (int) Math.ceil(Math.max(RichText.width(value.text(), Theme.bold(13)), RichText.width(value.name(), Theme.text(12)))) + px(14);
      if (x > left() && x + w - px(14) > right()) {
        x = left();
        y += h;
      }
      int from = x;
      int top = y;
      var number = RichText.plain(value.text(), Theme.bold(13), value.color(), width);
      var name = value.name().isEmpty() ? null : RichText.plain(value.name(), Theme.text(12), Theme.SOFT, width);
      add((value.name() + " " + value.text()).strip(), new Rectangle(x, y, w, h), (g, hot) -> {
        Pictures.draw(g, value.icon(), from, top + px(2), px(18));
        number.paint(g, from + px(23), top + px(2), outline());
        if (name != null) name.paint(g, from + px(23), top + px(19), outline());
      }, null, null);
      x += w;
    }
    y += h;
  }

  record Slot(String item, String icon, String name, String status, Color color, boolean open, Runnable click) {}

  /** Jede Zeile richtet sich nach dem längsten Titel, auch bei großer Schrift und weiteren Waffensätzen. */
  void slots(List<Slot> slots) {
    int gap = px(4);
    int columns = Math.max(1, inner() / px(104));
    int w = (inner() + gap) / columns - gap;
    int room = w - px(31);
    for (int i = 0; i < slots.size(); i += columns) {
      var row = slots.subList(i, Math.min(slots.size(), i + columns));
      var titles = row.stream().map(s -> RichText.plain(s.name(), Theme.bold(12.5), Theme.TEXT, room)).toList();
      var labels = row.stream().map(s -> RichText.plain(s.status(), Theme.text(12), s.color(), room)).toList();
      int h = px(11) + titles.stream().mapToInt(t -> t.height()).max().orElse(0) + labels.stream().mapToInt(t -> t.height()).max().orElse(0);
      for (int j = 0; j < row.size(); j++) {
        Slot slot = row.get(j);
        int x = left() + j * (w + gap), top = y;
        var title = titles.get(j);
        var label = labels.get(j);
        add((slot.item() + " " + slot.name() + " " + slot.status()).strip(), new Rectangle(x, y, w, h), (g, hot) -> {
          fill(g, x, top, w, h, slot.open() || hot ? Theme.CARD_OPEN : Theme.CARD);
          g.setColor(slot.open() || hot ? Theme.GOLD : Theme.EDGE);
          g.draw(box(x, top, w, h));
          Pictures.draw(g, slot.icon(), x + px(5), top + (h - px(18)) / 2, px(18));
          int start = top + (h - title.height() - label.height()) / 2;
          title.paint(g, x + px(26), start, outline());
          label.paint(g, x + px(26), start + title.height(), outline());
        }, slot.click(), null);
      }
      y += h + gap;
    }
  }

  /** Eine Fläche, so deckend wie das Fenster. */
  private void fill(Graphics2D g, double x, double top, double w, double h, Color color) {
    g.setColor(Theme.alpha(color, solid));
    g.fill(box(x, top, w, h));
  }

  private static Shape box(double x, double top, double w, double h) {
    return new RoundRectangle2D.Double(x, top, w, h, 2 * px(SOFT_EDGE), 2 * px(SOFT_EDGE));
  }

  /** Hinweis auf einer eigenen Fläche, wenn nötig mit Knöpfen darunter. */
  void notice(String text, Color color, List<Button> answers) {
    panel(Panel.NOTICE, color == Theme.TEXT ? Theme.GOLD : color);
    int left = left();
    gap(8);
    var rich = rich(text, 13, false, color, inner());
    int top = y;
    add(text, new Rectangle(left, y, inner(), rich.height()), (g, hot) -> rich.paint(g, left, top, outline()), null, null);
    y += rich.height();
    if (!answers.isEmpty()) {
      gap(8);
      buttons(answers);
    }
    endPanel();
  }

  /** Kurze Frage mit den Knöpfen rechts daneben. Passt beides nicht nebeneinander, stehen sie darunter. */
  void question(String text, Button... answers) {
    gap(3);
    var buttons = List.of(answers);
    double wide = buttons.stream().mapToDouble(b -> RichText.width(b.name(), Theme.bold(12.5)) + px(24)).sum() + px(5) * (buttons.size() - 1);
    double free = inner() - wide - px(8);
    boolean beside = RichText.width(text, Theme.text(12.5)) < free;
    int top = y;
    if (beside) y += px(4);
    text(text, 12.5, false, Theme.TEXT);
    if (beside) y = top;
    else gap(4);
    buttons(beside ? (int) (inner() - wide - 3) : 0, buttons);
    gap(2);
  }

  /** Zwischenüberschrift. */
  void heading(String text) {
    gap(7);
    int x = left();
    var rich = RichText.plain(text, Theme.title(16.5), Theme.GOLD, inner());
    int top = y;
    add(text, new Rectangle(x, y, inner(), rich.height()), (g, hot) -> rich.paint(g, x, top, outline()), null, null);
    y += rich.height() + px(1);
  }

  /** Feine Linie über die ganze Breite. */
  void divider() {
    int top = y + px(4);
    add("", new Rectangle(0, y, width, px(9)), (g, hot) -> {
      g.setColor(Theme.alpha(Theme.EDGE, 0.8));
      g.fill(new Rectangle2D.Double(0, top, width, 1));
    }, null, null);
    y += px(9);
  }

  /** Alles bis hierher ist der Kopf. Er liegt auf einem helleren Streifen mit den Höhenlinien des Gebiets. */
  void endHead(String zone) {
    int h = y;
    firstStop = h;
    items.addFirst(new Item("", new Rectangle(0, 0, width, h), (g, hot) -> {
      var own = (Graphics2D) g.create();
      own.clip(sheet(width, getHeight()));
      own.clipRect(0, 0, width, h);
      own.setColor(Theme.alpha(Theme.HEAD, solid));
      own.fillRect(0, 0, width, h);
      // Nach unten laufen die Linien aus, dort stehen die Reiter.
      own.setPaint(new GradientPaint(0, h * 0.35f, Theme.alpha(Theme.LINES, 0.75 * solid), 0, h * 0.8f, Theme.alpha(Theme.LINES, 0.16 * solid)));
      own.setStroke(new BasicStroke(1f));
      own.draw(Terrain.lines(zone, width, h));
      own.dispose();
      g.setColor(Theme.alpha(Theme.EDGE, solid));
      g.fill(new Rectangle2D.Double(0, h - 1.0, width, 1));
    }, null, null, true));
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
    int x = beside ? right() - wide : left();
    int line = beside ? top : y;
    var note = RichText.plain(right, Theme.bold(12.5), color, wide + 1);
    add(right, new Rectangle(x, line, wide, note.height()), (g, hot) -> note.paint(g, x, line, outline()), rightClick, null);
    if (!beside) y += note.height();
  }

  /** Das Zeichen des Programms groß über der Kopfzeile, statt klein daneben. */
  void mark() {
    marked = true;
    int size = px(52);
    int top = y + px(4);
    add("", new Rectangle(left(), top, size, size), (g, hot) -> Icons.mark(g, left() - px(2), top, size), null, null);
    y += size + px(8);
  }

  /** Kopfzeile: Titel links, Bedienzeichen rechts. Ein langer Titel bekommt eine zweite Zeile. */
  void header(String title, Font font, Color color, List<Control> controls) {
    int size = px(24);
    int x = left();
    int free = inner() - controls.size() * size + px(2);
    var rich = RichText.plain(title, font, color, free);
    int h = Math.max(size, rich.height());
    int top = y;
    double middle = top + (h - rich.height()) / 2.0 + rich.line() / 2;
    boolean small = !marked;
    add(title, new Rectangle(x, y, free, h), (g, hot) -> {
      if (small) Icons.emblem(g, px(MARGIN), middle, px(17));
      rich.paint(g, x, top + (h - rich.height()) / 2f, outline());
    }, null, null);
    for (int i = 0; i < controls.size(); i++) {
      var control = controls.get(i);
      int left = right() - (controls.size() - i) * size + px(3);
      add(control.icon(), new Rectangle(left, y, size, size), (g, hot) -> {
        if (hot) fill(g, left, top, size, size, Theme.CARD_OPEN);
        Icons.control(g, control.icon(), left + size / 2.0, top + size / 2.0, px(14), control.on() ? Theme.GOLD : hot ? Theme.TEXT : Theme.SOFT);
      }, control.click(), null);
    }
    y += h;
  }

  /** Eine Zeile mit dem grünen Stern der Karte in der Randspalte: Hier ist noch ein dauerhafter Bonus offen. Ein Klick zeigt ihn. */
  void star(String text, Runnable click) {
    int left = left();
    gap(2);
    var plain = RichText.plain(text, Theme.text(12.5), Theme.SOFT, inner());
    var bright = RichText.plain(text, Theme.text(12.5), Theme.TEXT, inner());
    int top = y;
    add(text, new Rectangle(px(6), y, right() - px(6), plain.height()), (g, hot) -> {
      Icons.place(g, "bonus", px(MARGIN), top + plain.line() / 2, px(12));
      (hot ? bright : plain).paint(g, left, top, outline());
    }, click, null);
    y += plain.height();
  }

  /** Etwas zum Auswählen. Mit news bekommt es einen Punkt: Dort hat sich etwas geändert. */
  record Choice(String name, boolean on, boolean news, Runnable click) {
    Choice(String name, boolean on, Runnable click) {
      this(name, on, false, click);
    }
  }

  /** Reiter nebeneinander. Der offene ist hell und unterstrichen. */
  void tabs(List<Choice> tabs) {
    double total = tabs.stream().mapToDouble(t -> RichText.width(t.name(), Theme.bold(13))).sum();
    double space = Math.min(px(24), (inner() - total) / (tabs.size() - 1));
    double left = left();
    int h = px(27);
    int top = y;
    for (var tab : tabs) {
      double w = RichText.width(tab.name(), Theme.bold(13));
      double from = left;
      add(tab.name() + (tab.news() ? " neu" : ""), new Rectangle((int) (left - space / 2), y, (int) (w + space), h), (g, hot) -> {
        RichText.plain(tab.name(), Theme.bold(13), tab.on() || hot ? Theme.TEXT : Theme.SOFT, width).paint(g, (float) from, top + px(3), outline());
        g.setColor(Theme.GOLD);
        if (tab.on()) g.fill(new Rectangle2D.Double(from, top + h - px(3), w, px(3)));
        if (tab.news()) Icons.stop(g, from + w + px(7), top + px(8), px(7), true);
      }, tab.click(), null);
      left += w + space;
    }
    y += h;
  }

  enum Look { MAIN, SECOND, QUIET }

  record Button(String name, Look look, Runnable click) {}

  /** Knöpfe nebeneinander, bei Platzmangel in der nächsten Zeile. */
  void buttons(List<Button> buttons) {
    buttons(0, buttons);
  }

  private void buttons(int indent, List<Button> buttons) {
    int h = px(26);
    int left = left() + indent;
    int x = left;
    for (var button : buttons) {
      int w = (int) RichText.width(button.name(), Theme.bold(12.5)) + px(button.look() == Look.QUIET ? 12 : 22);
      if (x > left && x + w > right()) {
        x = left;
        y += h + px(5);
      }
      int from = x;
      int top = y;
      add(button.name(), new Rectangle(x, y, w, h), (g, hot) -> {
        var shape = box(from, top, w, h);
        Color color = hot ? Theme.TEXT : Theme.SOFT;
        if (button.look() == Look.MAIN) {
          g.setColor(hot ? Theme.TEXT : Theme.GOLD);
          g.fill(shape);
          color = Theme.BACK;
        } else if (button.look() == Look.SECOND) {
          g.setColor(Theme.alpha(hot ? Theme.EDGE : Theme.CARD_OPEN, Math.max(solid, 0.4)));
          g.fill(shape);
          color = Theme.TEXT;
        }
        var label = RichText.plain(button.name(), Theme.bold(12.5), color, width);
        boolean isFirst = button.look() == Look.QUIET && from == left;
        label.paint(g, isFirst ? from : from + (w - label.widest()) / 2, top + (h - label.height()) / 2f, button.look() == Look.QUIET ? outline() : 0);
      }, button.click(), null);
      x += w + px(6);
    }
    y += h;
  }

  /** Regler von min bis max. */
  void slider(String name, String shown, int value, int min, int max, Consumer<Integer> change) {
    int x = left();
    int w = inner();
    int labels = px(104);
    int number = px(50);
    int h = px(26);
    int top = y;
    int from = x + labels;
    int length = w - labels - number;
    var label = RichText.plain(name, Theme.text(13), Theme.TEXT, w);
    var reading = RichText.plain(shown, Theme.text(12.5), Theme.SOFT, w);
    add(name, new Rectangle(x, y, labels, h), (g, hot) -> label.paint(g, x, top + px(4), outline()), null, null);
    add(name + " Regler", new Rectangle(from, y, length, h), (g, hot) -> {
      double share = (value - min) / (double) (max - min);
      int middle = top + h / 2;
      g.setColor(Theme.alpha(Theme.SOFT, 0.35));
      g.fill(new Rectangle2D.Double(from, middle - px(1), length, px(2)));
      g.setColor(Theme.GOLD);
      g.fill(new Rectangle2D.Double(from, middle - px(1), length * share, px(2)));
      Icons.stop(g, from + length * share, middle, px(hot ? 17 : 15), true);
      reading.paint(g, from + length + px(12), top + px(5), outline());
    }, null, share -> change.accept((int) Math.round(min + share * (max - min))));
    y += h;
  }

  /** Eine Einstellung mit einem Wert, der sich nach links und rechts durchblättern lässt. */
  void stepper(String name, String value, Runnable back, Runnable forward) {
    int x = left();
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
      fill(g, left, top, size, size, hot ? Theme.EDGE : Theme.CARD_OPEN);
      Icons.control(g, icon, left + size / 2.0, top + size / 2.0, px(12), hot ? Theme.TEXT : Theme.SOFT);
    }, click, null);
  }

  /** Schalter an oder aus. */
  void toggle(String name, boolean on, Runnable click) {
    int x = left();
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
      g.fill(box(left, top + px(3), tw, th));
      g.setColor(on ? Theme.BACK : Theme.TEXT);
      double knob = th - px(5);
      g.fill(new Rectangle2D.Double(on ? left + tw - knob - px(2.5) : left + px(2.5), top + px(5.5), knob, knob));
    }, click, null);
    y += full;
  }

  /** Eine Zeile im Waffenvergleich. Beide Werte verwenden denselben Maßstab. */
  void weaponBar(String label, double dps, double maximum, Color color) {
    measure(label, Math.round(dps) + " Waffen-DPS", dps / maximum, color);
  }

  void measure(String label, String value, double share, Color color) {
    int x = left(), w = inner(), top = y;
    var font = Theme.bold(13);
    int numberWidth = (int) Math.ceil(RichText.width(value, font)) + px(2);
    var name = RichText.plain(label, Theme.text(13), Theme.TEXT, Math.max(px(45), w - numberWidth - px(8)));
    var number = RichText.plain(value, font, color, numberWidth);
    int h = Math.max(number.height(), name.height()) + px(14);
    add(label + " " + value, new Rectangle(x, y, w, h), (g, hot) -> {
      name.paint(g, x, top, outline());
      number.paint(g, x + w - numberWidth, top, outline());
      g.setColor(Theme.alpha(Theme.SOFT, 0.25));
      g.fill(new Rectangle2D.Double(x, top + h - px(10), w, px(4)));
      g.setColor(color);
      g.fill(new Rectangle2D.Double(x, top + h - px(10), w * Math.clamp(share, 0, 1), px(4)));
    }, null, null);
    y += h;
  }

  record Tile(String icon, String title, String value, Color color, boolean selected, Runnable click) {}

  /** Eine gemeinsame Grundlinie pro Zeile, auch mit langen Skillnamen oder großer Schrift. */
  void tiles(List<Tile> items, int maximum) {
    int gap = px(6);
    int columns = Math.max(1, Math.min(Math.min(maximum, items.size()), inner() / px(150)));
    int w = (inner() + gap) / columns - gap;
    int room = w - px(46);
    for (int i = 0; i < items.size(); i += columns) {
      var row = items.subList(i, Math.min(items.size(), i + columns));
      var names = row.stream().map(t -> RichText.plain(t.title(), Theme.bold(13), Theme.TEXT, room)).toList();
      var notes = row.stream().map(t -> RichText.plain(t.value(), Theme.text(12.5), t.color(), room)).toList();
      int h = px(17);
      for (int j = 0; j < row.size(); j++) h = Math.max(h, px(17) + names.get(j).height() + notes.get(j).height());
      int height = h;
      for (int j = 0; j < row.size(); j++) {
        int x = left() + j * (w + gap), top = y;
        var tile = row.get(j);
        var name = names.get(j);
        var note = notes.get(j);
        add(tile.title() + " " + tile.value(), new Rectangle(x, y, w, height), (g, hot) -> {
          fill(g, x, top, w, height, hot || tile.selected() ? Theme.CARD_OPEN : Theme.CARD);
          g.setColor(tile.selected() || hot ? Theme.GOLD : Theme.EDGE);
          g.draw(box(x, top, w, height));
          if (tile.selected()) fill(g, x, top, px(3), height, Theme.GOLD);
          Pictures.draw(g, tile.icon(), x + px(10), top + (height - px(20)) / 2, px(20));
          int start = top + (height - name.height() - note.height()) / 2;
          name.paint(g, x + px(37), start, outline());
          note.paint(g, x + px(37), start + name.height(), outline());
        }, tile.click(), null);
      }
      y += height + gap;
    }
  }

  /** Fortschrittsbalken. */
  void bar(int done, int all) {
    int x = left();
    int w = inner();
    int top = y + px(4);
    add("", new Rectangle(x, y, w, px(12)), (g, hot) -> {
      g.setColor(Theme.alpha(Theme.SOFT, 0.3));
      g.fill(new Rectangle2D.Double(x, top, w, px(4)));
      g.setColor(Theme.GOOD);
      g.fill(new Rectangle2D.Double(x, top, w * (double) done / Math.max(1, all), px(4)));
    }, null, null);
    y += px(14);
  }

  /** Ein Bild über die ganze Breite. Der Maler bekommt die linke obere Ecke und die Größe. */
  void picture(int height, Picture picture) {
    int x = left();
    int top = y;
    int w = inner();
    int h = px(height);
    add("", new Rectangle(x, y, w, h), (g, hot) -> {
      fill(g, x, top, w, h, Theme.CARD);
      var own = (Graphics2D) g.create();
      own.clip(box(x, top, w, h));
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
    g.fill(box(x, top, w, h));
    g.setColor(Theme.GOLD);
    g.setStroke(new BasicStroke(1f));
    g.draw(box(x, top, w, h));
    label.paint(g, (float) x + px(7), top + px(2), 0);
  }

  /** Kartenzeichen in der Randspalte mit Erklärung daneben. */
  void legend(String type, String meaning) {
    int x = left();
    int top = y;
    var rich = RichText.plain(meaning, Theme.text(13), Theme.TEXT, inner());
    int h = Math.max(px(22), rich.height() + px(5));
    add(meaning, new Rectangle(x, y, inner(), h), (g, hot) -> {
      Icons.place(g, type, px(MARGIN), top + px(2) + rich.line() / 2, px(16));
      rich.paint(g, x, top + px(2), outline());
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
      g.fill(new Rectangle2D.Double(getWidth() - px(5), from, px(3), length));
    }
    g.dispose();
  }

  /**
   * Fensterhintergrund: ein Blatt, dessen untere rechte Ecke umgeknickt ist. Ganz durchsichtig wird er nie, sonst gingen Klicks neben
   * den Text versehentlich ins Spiel.
   */
  static void frame(Graphics2D g, int width, int height, double solid) {
    g.setColor(Theme.alpha(Theme.BACK, Math.max(solid, 0.012)));
    g.fill(sheet(width, height));
    if (solid < 0.05) return;
    int corner = px(CORNER);
    g.setColor(Theme.alpha(Theme.EDGE, solid));
    var fold = line(width - corner, height, width - corner, height - corner, width, height - corner);
    fold.closePath();
    g.fill(fold);
    g.setColor(Theme.alpha(Theme.EDGE, 0.35 + solid * 0.5));
    g.setStroke(new BasicStroke(1f));
    var edge = line(0.5, 0.5, width - 0.5, 0.5, width - 0.5, height - corner, width - corner, height - 0.5, 0.5, height - 0.5);
    edge.closePath();
    g.draw(edge);
  }

  private static Shape sheet(int width, int height) {
    int corner = px(CORNER);
    var sheet = line(0, 0, width, 0, width, height - corner, width - corner, height, 0, height);
    sheet.closePath();
    return sheet;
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
    return find("", start);
  }

  /** Wie {@link #find(String)}, aber erst unterhalb einer Zeile, deren Text mit after anfängt. */
  Point find(String after, String start) {
    boolean reached = false;
    for (var item : items) {
      reached |= item.name().startsWith(after);
      if (reached && item.name().startsWith(start) && (item.click() != null || item.slide() != null))
        return new Point((int) item.area().getCenterX(), (int) item.area().getCenterY() - (item.fixed() ? 0 : scroll));
    }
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
      if (moved) {
        moved = false;
        onDrop.run();
      } else if (sliding == null && e.getButton() == MouseEvent.BUTTON1) {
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
