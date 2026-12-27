package vadem;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.font.FontRenderContext;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Umbrochener Text, in dem einzelne Wörter eine eigene Farbe haben. */
final class RichText {
  private static final FontRenderContext SMOOTH = new FontRenderContext(null, true, true);
  private static final double LINE_HEIGHT = 1.28;

  /** Zwischen Zahl und Einheit wird nicht umbrochen. */
  private static final Pattern UNIT = Pattern.compile("(?<=\\d) (?=%|Uhr\\b)");

  private record Run(String text, Font font, Color color, float x) {}

  private final List<List<Run>> lines = new ArrayList<>();
  private final float size;
  private float widest;

  RichText(String raw, Font normal, Font bold, Color base, float width, List<Names.Span> spans) {
    String text = UNIT.matcher(raw).replaceAll("\u00a0");
    size = normal.getSize2D();
    var fonts = new Font[text.length()];
    var colors = new Color[text.length()];
    java.util.Arrays.fill(fonts, normal);
    java.util.Arrays.fill(colors, base);
    for (var span : spans) for (int i = span.from(); i < span.to(); i++) {
      fonts[i] = span.bold() ? bold : normal;
      colors[i] = span.color();
    }
    float space = width(" ", normal);
    var line = new ArrayList<Run>();
    float x = 0;
    int from = 0;
    while (from <= text.length()) {
      int to = from;
      while (to < text.length() && text.charAt(to) != ' ' && text.charAt(to) != '\n') to++;
      boolean split = width(text.substring(from, to), normal) > width;
      while (to > from + 1 && width(text.substring(from, to), normal) > width) to--;
      var word = new ArrayList<Run>();
      float end = line.isEmpty() ? 0 : x + space;
      float start = end;
      for (int i = from, j; i < to; i = j) {
        j = i + 1;
        while (j < to && fonts[j] == fonts[i] && colors[j] == colors[i]) j++;
        String part = text.substring(i, j);
        word.add(new Run(part, fonts[i], colors[i], end));
        end += width(part, fonts[i]);
      }
      if (end > width && !line.isEmpty()) {
        lines.add(line);
        line = new ArrayList<>();
        float shift = start;
        word.replaceAll(r -> new Run(r.text(), r.font(), r.color(), r.x() - shift));
        end -= shift;
      }
      line.addAll(word);
      x = end;
      widest = Math.max(widest, x);
      if (to < text.length() && text.charAt(to) == '\n') {
        lines.add(line);
        line = new ArrayList<>();
        x = 0;
      }
      from = split ? to : to + 1;
    }
    lines.add(line);
  }

  static RichText plain(String text, Font font, Color color, float width) {
    return new RichText(text, font, font, color, width, List.of());
  }

  static float width(String text, Font font) {
    return (float) font.getStringBounds(text, SMOOTH).getWidth();
  }

  /** Kürzt mit … auf die Breite. */
  static String clip(String text, Font font, float width) {
    if (width(text, font) <= width) return text;
    int end = text.length();
    while (end > 0 && width(text.substring(0, end).stripTrailing() + "…", font) > width) end--;
    return text.substring(0, end).stripTrailing() + "…";
  }

  int height() {
    return (int) Math.ceil(lines.size() * size * LINE_HEIGHT);
  }

  /** Höhe einer Zeile. */
  double line() {
    return size * LINE_HEIGHT;
  }

  /** Wo die letzte Zeile aufhört. */
  float end() {
    if (lines.getLast().isEmpty()) return 0;
    var last = lines.getLast().getLast();
    return last.x() + width(last.text(), last.font());
  }

  float widest() {
    return widest;
  }

  /** Je durchsichtiger der Hintergrund, desto kräftiger der dunkle Rand um die Buchstaben. */
  void paint(Graphics2D g, float x, float y, double outline) {
    float base = y + size;
    for (var line : lines) {
      if (outline > 0.05) {
        g.setColor(Theme.alpha(Color.BLACK, outline * 0.6));
        for (int[] shift : new int[][] {{-1, 0}, {1, 0}, {0, -1}, {0, 1}, {1, 1}, {-1, 1}}) draw(g, line, x + shift[0], base + shift[1], false);
      }
      draw(g, line, x, base, true);
      base += (float) (size * LINE_HEIGHT);
    }
  }

  private static void draw(Graphics2D g, List<Run> line, float x, float y, boolean colored) {
    for (var run : line) {
      if (colored) g.setColor(run.color());
      g.setFont(run.font());
      g.drawString(run.text(), x + run.x(), y);
    }
  }
}
