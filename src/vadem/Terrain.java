package vadem;

import java.awt.Shape;
import java.awt.geom.Path2D;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

/**
 * Höhenlinien wie auf einer Wanderkarte, als Zierde in der Kopfzeile. Jedes Gebiet hat seine eigenen, sie entstehen aus seiner Nummer
 * und sehen deshalb immer gleich aus. Mit dem Gelände im Spiel haben sie nichts zu tun.
 */
final class Terrain {
  private static final int CELL = 4;
  private static final int LEVELS = 11;
  private static final int HILLS = 7;
  private static final int KEPT = 12;

  private static final Map<String, Shape> DRAWN = new LinkedHashMap<>(16, 0.75f, true) {
    private static final long serialVersionUID = 1L;

    @Override protected boolean removeEldestEntry(Map.Entry<String, Shape> eldest) {
      return size() > KEPT;
    }
  };

  private Terrain() {}

  static Shape lines(String zone, int width, int height) {
    return DRAWN.computeIfAbsent(zone + " " + width + " " + height, k -> draw(new Random(zone.hashCode() * 31L + 7), width, height));
  }

  private static Shape draw(Random chance, int width, int height) {
    int columns = width / CELL + 2;
    int rows = height / CELL + 2;
    var ground = new double[columns][rows];
    for (int i = 0; i < HILLS; i++) {
      double x = chance.nextDouble() * columns;
      double y = (chance.nextDouble() * 1.8 - 0.4) * rows;
      double wide = (0.10 + 0.16 * chance.nextDouble()) * columns;
      double high = (0.35 + 0.5 * chance.nextDouble()) * rows;
      double top = chance.nextDouble() < 0.25 ? -0.7 : 0.6 + 0.6 * chance.nextDouble();
      for (int c = 0; c < columns; c++) for (int r = 0; r < rows; r++) ground[c][r] += top * Math.exp(-Math.pow((c - x) / wide, 2) - Math.pow((r - y) / high, 2));
    }
    var out = new Path2D.Double();
    for (int level = 0; level < LEVELS; level++) {
      double at = -0.45 + 1.9 * level / LEVELS;
      for (int c = 0; c < columns - 1; c++) for (int r = 0; r < rows - 1; r++) cell(out, ground, c, r, at);
    }
    return out;
  }

  /** Wo die Höhe zwischen zwei Ecken einer Zelle liegt, schneidet die Linie ihre Kante. Zwei Schnitte ergeben ein Stück, vier ergeben zwei. */
  private static void cell(Path2D out, double[][] ground, int c, int r, double at) {
    int[][] corners = {{c, r}, {c + 1, r}, {c + 1, r + 1}, {c, r + 1}};
    boolean open = false;
    for (int i = 0; i < 4; i++) {
      int[] a = corners[i];
      int[] b = corners[(i + 1) % 4];
      double from = ground[a[0]][a[1]] - at;
      double to = ground[b[0]][b[1]] - at;
      if (from < 0 == to < 0) continue;
      double share = from / (from - to);
      double x = (a[0] + share * (b[0] - a[0])) * CELL;
      double y = (a[1] + share * (b[1] - a[1])) * CELL;
      if (open) out.lineTo(x, y);
      else out.moveTo(x, y);
      open = !open;
    }
  }
}
