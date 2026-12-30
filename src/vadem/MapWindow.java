package vadem;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;
import java.util.Set;
import javax.swing.JComponent;

/**
 * Die Kartenskizze des Gebiets. Mausklicks gehen durch sie hindurch ins Spiel, außer beim Bearbeiten.
 */
final class MapWindow {
  record Sign(String type, String meaning) {}

  static final List<Sign> SIGNS = List.of(new Sign("eingang", "Ein- oder Ausgang"), new Sign("treppe", "Treppe zum nächsten Stockwerk"), new Sign("start", "Hier kommst du an"),
      new Sign("wegpunkt", "Wegpunkt"), new Sign("checkpoint", "Checkpoint"), new Sign("boss", "Boss"), new Sign("boss+", "Boss mit dauerhaftem Bonus"),
      new Sign("bonus", "Dauerhafter Bonus"), new Sign("gegner", "Starker Gegner"), new Sign("person", "Person"), new Sign("quest", "Questgegenstand"), new Sign("beute", "Truhe oder Beute"),
      new Sign("altar", "Altar, zum Beispiel Ritual"), new Sign("spalte", "Abyss: Risse im Boden, aus denen Gegner kommen"), new Sign("punkt", "Sonstiger Ort"));
  /** Was die Karte um die Zeichen herum zeichnet. */
  static final List<Sign> MARKS = List.of(new Sign("ziel", "Goldener Ring: das Ziel des Schritts, der gerade dran ist"), new Sign("verfolgt", "Doppelter Ring: der Weg zu dem Ziel, das du verfolgst"), new Sign("fertig", "Grüner Haken: hier ist alles erledigt"),
      new Sign("linie", "Gestrichelte Linie: So hängen die Orte ungefähr zusammen. Der genaue Weg sieht jedes Mal anders aus."), new Sign("eigen", "Weißer Ring: ein Zeichen, das du selbst gesetzt hast"));
  private static final List<String> OWN = List.of("eingang", "boss", "quest", "beute", "punkt");
  static final int SMALLEST = 220;
  private static final int MARGIN = 26;
  private static final int GAP = 10;

  private final App app;
  private final View view = new View();
  private final Overlay window = new Overlay(App.NAME + " Karte", view);
  private String tool = OWN.getFirst();
  private boolean editing;
  private boolean moving;
  /** Die Namen zur jetzigen Skizze, null ohne Skizze. */
  private Labels labels;

  MapWindow(App app) {
    this.app = app;
  }

  Overlay window() {
    return window;
  }

  JComponent view() {
    return view;
  }

  /** Solange die Karte nie verschoben wurde, bleibt sie neben der Anleitung, sonst liegt sie, wo man sie hingezogen hat. */
  void place() {
    var guide = app.guideWindow().window().bounds();
    var saved = new Point(app.settings().get("karte.x", -1), app.settings().get("karte.y", -1));
    var screen = window.screenAt(saved);
    if (screen != null) {
      window.place(saved, screen);
      return;
    }
    screen = app.guideWindow().window().screen();
    int right = guide.x + guide.width + GAP;
    int left = guide.x - side() - GAP;
    boolean fits = right + side() <= screen.x + screen.width;
    window.place(new Point(fits ? right : left, guide.y), screen);
  }

  boolean isEditing() {
    return editing;
  }

  void setEditing(boolean on) {
    editing = on;
    if (on && !app.settings().isMapOn()) app.toggleMap();
  }

  private int side() {
    return app.settings().get("karte.groesse", 260);
  }

  private static int head() {
    return Theme.px(28);
  }

  /** Hier endet die Skizze samt den Namen, die in ihr keinen Platz haben. */
  private int below() {
    return head() + side() + (labels == null ? 0 : labels.notesHeight());
  }

  /** Orte, um die es im Schritt geht, der gerade dran oder aufgeklappt ist. */
  private Set<Maps.Place> targets(Maps.Sketch sketch) {
    var route = app.route();
    var next = app.guideWindow().focus();
    return route.goals(next, sketch);
  }

  /** Zeigt der Ring gerade den Weg zu dem Ziel, das der Spieler selbst gewählt hat? */
  private boolean isAim() {
    var lead = app.route().lead();
    return lead != null && lead.kind() == Lead.Kind.AIM && lead.step().equals(app.guideWindow().focus());
  }

  private Labels labels() {
    var sketch = current();
    return sketch == null ? null : new Labels(sketch.places(), targets(sketch), this::spot, this::color, new Rectangle(0, head(), side(), side()), side() - 24);
  }

  /** Was gerade gezeichnet ist, null ohne Skizze. */
  Labels shownLabels() {
    return labels;
  }

  private String zone() {
    return app.progress().zone;
  }

  private Maps.Sketch current() {
    var sketches = app.maps().of(zone());
    return sketches.isEmpty() ? null : sketches.get(Math.min(app.progress().mapChoice(zone()), sketches.size() - 1));
  }

  void render() {
    labels = labels();
    var size = new Dimension(side(), below() + (editing ? 46 + Theme.px(30) : 0));
    view.setSize(size);
    view.setPreferredSize(size);
    window.fit(size);
    if (!moving) place();
    view.repaint();
  }

  /** Zu sehen nur in Gebieten mit Skizze oder eigenen Zeichen. */
  void show(boolean wanted) {
    boolean something = current() != null || !app.progress().markersOf(zone()).isEmpty();
    boolean visible = wanted && !zone().isEmpty() && (something || editing);
    window.show(visible);
    if (visible) Native.setClickThrough(window.title(), !editing);
  }

  // ---------- Zeichnen ----------

  private final class View extends JComponent {
    private static final long serialVersionUID = 1L;

    View() {
      var mouse = new Mouse();
      addMouseListener(mouse);
      addMouseMotionListener(mouse);
    }

    @Override protected void paintComponent(Graphics graphics) {
      var g = Theme.smooth(graphics);
      g.setComposite(AlphaComposite.Clear);
      g.fillRect(0, 0, getWidth(), getHeight());
      double solid = Math.max(app.settings().get("karte.sichtbar", 45) / 100.0, editing ? 0.7 : 0);
      g.setComposite(AlphaComposite.SrcOver);
      if (solid > 0) Board.frame(g, getWidth(), getHeight(), solid);
      g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, editing ? 1 : Math.clamp(app.settings().get("karte.zeichen", 100) / 100f, 0.2f, 1)));
      content(g);
      g.dispose();
    }

    private void content(Graphics2D g) {
      String name = app.guide().nameOf(zone());
      double size = 14;
      while (size > 10 && RichText.width(name, Theme.title(size)) > getWidth() - 24) size -= 0.5;
      var font = Theme.title(size);
      var title = RichText.plain(RichText.clip(name, font, getWidth() - 16), font, Theme.TEXT, getWidth());
      title.paint(g, (getWidth() - title.widest()) / 2, 7, 1);
      var sketch = current();
      if (sketch != null) sketch(g, sketch);
      for (var marker : app.progress().markersOf(zone())) {
        var spot = spot(marker.x(), marker.y());
        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke(1.4f));
        g.draw(new Ellipse2D.Double(spot.x - 11, spot.y - 11, 22, 22));
        Icons.place(g, marker.type(), spot.x, spot.y, 14);
      }
      if (editing) tools(g);
    }

    private void sketch(Graphics2D g, Maps.Sketch sketch) {
      var route = app.route();
      var targets = targets(sketch);
      for (int[] path : sketch.paths()) {
        var a = spot(sketch.places().get(path[0]));
        var b = spot(sketch.places().get(path[1]));
        var line = new Line2D.Double(a, b);
        g.setStroke(new BasicStroke(4.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(Theme.alpha(Theme.BACK, 0.7));
        g.draw(line);
        g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1, new float[] {6, 5}, 0));
        g.setColor(Theme.GOLD);
        g.draw(line);
      }
      if (labels != null) {
        for (var label : labels.placed()) label.text().paint(g, (float) label.x(), (float) label.y(), 1);
        int top = head() + side() + Theme.px(2);
        for (var note : labels.notes()) {
          RichText.plain(note.number() + "", Theme.bold(11.5), Theme.TEXT, 100).paint(g, 12, top, 1);
          note.text().paint(g, 12 + Theme.px(16), top, 1);
          top += note.text().height();
        }
      }
      for (var place : sketch.places()) {
        var spot = spot(place);
        boolean done = route.isDone(place, sketch);
        if (targets.contains(place)) {
          g.setColor(Theme.alpha(Theme.GOLD, 0.25));
          g.fill(new Ellipse2D.Double(spot.x - 15, spot.y - 15, 30, 30));
          g.setColor(Theme.GOLD);
          g.setStroke(new BasicStroke(2.2f));
          g.draw(new Ellipse2D.Double(spot.x - 15, spot.y - 15, 30, 30));
          if (isAim()) {
            g.setStroke(new BasicStroke(1.4f));
            g.draw(new Ellipse2D.Double(spot.x - 19, spot.y - 19, 38, 38));
          }
        }
        Icons.place(g, done ? "punkt" : place.type(), spot.x, spot.y, targets.contains(place) ? 20 : 17);
        if (done) Icons.control(g, "haken", spot.x, spot.y, 14, Theme.GOOD);
      }
    }

    private void tools(Graphics2D g) {
      int top = below();
      g.setColor(Theme.EDGE);
      g.drawLine(14, top, getWidth() - 14, top);
      for (int i = 0; i < OWN.size(); i++) {
        var area = toolArea(i);
        g.setColor(OWN.get(i).equals(tool) ? Theme.CARD_OPEN : Theme.CARD);
        g.fill(new RoundRectangle2D.Double(area.x, area.y, area.width, area.height, 6, 6));
        if (OWN.get(i).equals(tool)) {
          g.setColor(Theme.GOLD);
          g.setStroke(new BasicStroke(1.2f));
          g.draw(new RoundRectangle2D.Double(area.x, area.y, area.width, area.height, 6, 6));
        }
        Icons.place(g, OWN.get(i), area.getCenterX(), area.getCenterY(), 16);
      }
      var done = doneArea();
      g.setColor(Theme.GOLD);
      g.fill(new RoundRectangle2D.Double(done.x, done.y, done.width, done.height, 6, 6));
      var label = RichText.plain("Fertig", Theme.bold(12), Theme.BACK, 100);
      label.paint(g, (float) (done.getCenterX() - label.widest() / 2), done.y + (done.height - label.height()) / 2f, 0);
      var help = RichText.plain(getWidth() < 250 ? "Klick setzt oder entfernt." : "Klick setzt das Zeichen, Klick auf ein eigenes entfernt es. Oben anfassen und schieben.",
          Theme.text(10.5), Theme.SOFT, getWidth() - 24);
      help.paint(g, 12, top + 38, 0);
    }
  }

  Point.Double spot(Maps.Place place) {
    return spot(place.x(), place.y());
  }

  private Point.Double spot(int x, int y) {
    double room = side() - 2.0 * MARGIN;
    return new Point.Double(MARGIN + room * x / 1000, head() + MARGIN * 0.6 + room * y / 1000);
  }

  private Color color(Maps.Place place) {
    if (place.type().startsWith("boss")) return Theme.BOSS;
    var spans = app.names().find(place.name());
    if (!spans.isEmpty()) return spans.getFirst().color();
    return switch (place.type()) {
      case "eingang", "treppe" -> Theme.ZONE;
      case "gegner" -> Theme.BOSS;
      case "wegpunkt" -> Theme.WAYPOINT;
      case "quest", "bonus" -> Theme.QUEST;
      case "beute" -> Theme.LIGHTNING;
      case "person", "altar" -> Theme.PERSON;
      default -> Theme.TEXT;
    };
  }

  private Rectangle toolArea(int i) {
    return new Rectangle(12 + i * 28, below() + 8, 25, 25);
  }

  private Rectangle doneArea() {
    return new Rectangle(side() - 60, below() + 8, 50, 25);
  }

  // ---------- Maus, nur beim Bearbeiten ----------

  private final class Mouse extends MouseAdapter {
    private Point grip;
    private boolean moved;

    @Override public void mousePressed(MouseEvent e) {
      grip = e.getY() < head() ? e.getPoint() : null;
      moved = false;
    }

    @Override public void mouseDragged(MouseEvent e) {
      if (grip == null) return;
      moved = true;
      moving = true;
      window.moveTo(new Point(e.getXOnScreen() - grip.x, e.getYOnScreen() - grip.y));
    }

    @Override public void mouseMoved(MouseEvent e) {
      view.setCursor(Cursor.getPredefinedCursor(!editing ? Cursor.DEFAULT_CURSOR : e.getY() < head() ? Cursor.MOVE_CURSOR
          : e.getY() < head() + side() ? Cursor.CROSSHAIR_CURSOR : Cursor.HAND_CURSOR));
    }

    @Override public void mouseReleased(MouseEvent e) {
      moving = false;
      if (moved) app.savePlace("karte", window);
      if (!moved && editing) click(e.getPoint());
      grip = null;
    }
  }

  private void click(Point p) {
    if (doneArea().contains(p)) editing = false;
    for (int i = 0; i < OWN.size(); i++) if (toolArea(i).contains(p)) tool = OWN.get(i);
    if (p.y > head() && p.y < head() + side()) mark(p);
    app.refresh();
  }

  private void mark(Point p) {
    var markers = app.progress().markersOf(zone());
    for (int i = 0; i < markers.size(); i++)
      if (spot(markers.get(i).x(), markers.get(i).y()).distance(p) < 12) {
        app.remember("marke-weg " + zone() + " " + i);
        return;
      }
    double room = side() - 2.0 * MARGIN;
    long x = Math.round((p.x - MARGIN) / room * 1000);
    long y = Math.round((p.y - head() - MARGIN * 0.6) / room * 1000);
    app.remember("marke " + zone() + " " + tool + " " + Math.clamp(x, -60, 1060) + " " + Math.clamp(y, -60, 1060));
  }
}
