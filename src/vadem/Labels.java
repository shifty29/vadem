package vadem;

import java.awt.Color;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * Wo die Namen auf der Kartenskizze stehen. Ziele und Ausgänge kommen zuerst, ein einzelnes Ziel immer mit vollem Namen. Passt ein
 * anderer Name nirgends hin, ohne etwas zu verdecken, steht dort eine Nummer und der volle Name unter der Skizze.
 */
final class Labels {
  /** Ein Text und seine linke obere Ecke. */
  record Placed(RichText text, double x, double y) {}

  /** Eine Zeile unter der Skizze. */
  record Note(int number, RichText text) {}

  private static final List<String> IMPORTANT = List.of("eingang", "treppe", "wegpunkt", "boss+", "bonus", "boss", "quest");
  /** So viel seiner Fläche darf ein Name etwas anderes streifen. */
  private static final double TOUCH = 0.02;
  private static final int NUMBER_ROOM = 16;

  private final List<Placed> placed = new ArrayList<>();
  private final List<Note> notes = new ArrayList<>();
  private final List<Rectangle2D> taken = new ArrayList<>();
  private final Rectangle2D area;

  /** area ist die Fläche der Skizze, width die Breite für die Zeilen darunter. */
  Labels(List<Maps.Place> places, Set<Maps.Place> targets, Function<Maps.Place, Point2D> spot, Function<Maps.Place, Color> color, Rectangle2D area, double width) {
    this.area = area;
    for (var place : places) {
      double reach = targets.contains(place) ? 16 : 9;
      var at = spot.apply(place);
      taken.add(new Rectangle2D.Double(at.getX() - reach, at.getY() - reach, 2 * reach, 2 * reach));
    }
    var order = places.stream().filter(p -> !p.name().isEmpty()).sorted(Comparator.comparingInt(p -> targets.contains(p) ? -1 : IMPORTANT.contains(p.type()) ? IMPORTANT.indexOf(p.type()) : IMPORTANT.size())).toList();
    for (var place : order) {
      boolean target = targets.contains(place);
      var font = target ? Theme.bold(12) : Theme.text(11.5);
      var at = spot.apply(place);
      double reach = target ? 17 : 11;
      if (place(at, reach, target && targets.size() == 1, w -> RichText.plain(place.name(), font, color.apply(place), w))) continue;
      int number = notes.size() + 1;
      notes.add(new Note(number, RichText.plain(place.name(), Theme.text(11.5), color.apply(place), (float) width - Theme.px(NUMBER_ROOM))));
      place(at, target ? reach : 9, true, w -> RichText.plain("" + number, Theme.bold(11.5), color.apply(place), w));
    }
  }

  List<Placed> placed() {
    return placed;
  }

  List<Note> notes() {
    return notes;
  }

  int notesHeight() {
    return notes.isEmpty() ? 0 : Theme.px(6) + notes.stream().mapToInt(n -> n.text().height()).sum();
  }

  /** Sucht den Platz, an dem am wenigsten verdeckt wird. always heißt, der Text kommt in jedem Fall hin. */
  private boolean place(Point2D at, double reach, boolean always, Function<Float, RichText> text) {
    Placed best = null;
    Rectangle2D box = null;
    double least = Double.MAX_VALUE;
    float most = (float) (area.getWidth() - 10);
    for (float share : new float[] {0.45f, 0.6f, 0.34f, 0.8f}) {
      var rich = text.apply(Math.min(most, (float) area.getWidth() * share));
      double w = rich.widest();
      double h = rich.height();
      for (double[] shift : new double[][] {{-w / 2, reach}, {-w / 2, -reach - h}, {reach + 2, -h / 2}, {-reach - 2 - w, -h / 2}, {4, reach}, {-w - 4, reach}, {4, -reach - h}, {-w - 4, -reach - h}, {-w / 2, reach + 8}, {-w / 2, -reach - h - 8}, {reach + 2, 2}, {-reach - 2 - w, 2}, {reach + 2, -h - 2}, {-reach - 2 - w, -h - 2}}) {
        double x = Math.clamp(at.getX() + shift[0], area.getX() + 5, Math.max(area.getX() + 5, area.getMaxX() - w - 5));
        double y = Math.clamp(at.getY() + shift[1], area.getY(), Math.max(area.getY(), area.getMaxY() - h - 3));
        var here = new Rectangle2D.Double(x, y, w, h);
        double hidden = hidden(here) / Math.max(1, w * h);
        if (hidden >= least) continue;
        least = hidden;
        box = here;
        best = new Placed(rich, x, y);
      }
      if (least == 0) break;
    }
    if (least > TOUCH && !always) return false;
    placed.add(best);
    taken.add(box);
    return true;
  }

  private double hidden(Rectangle2D box) {
    double sum = 0;
    for (var other : taken) {
      var both = box.createIntersection(other);
      if (both.getWidth() > 0 && both.getHeight() > 0) sum += both.getWidth() * both.getHeight();
    }
    return sum;
  }

  /** So viel Fläche verdecken sich Namen und Zeichen gegenseitig, für die Prüfung. */
  double overlap() {
    double sum = 0;
    for (var one : placed) {
      var box = new Rectangle2D.Double(one.x(), one.y(), one.text().widest(), one.text().height());
      sum += hidden(box) - box.getWidth() * box.getHeight();
    }
    return sum;
  }
}
