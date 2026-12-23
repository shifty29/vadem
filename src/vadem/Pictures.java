package vadem;

import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import javax.swing.ImageIcon;

/** Die farbigen Bilder für Ausrüstung und Werte. Selbst gestaltet, nichts davon stammt aus dem Spiel. */
final class Pictures {
  private static final Map<String, Image> FULL = new HashMap<>();
  private static final Map<String, BufferedImage> SCALED = new HashMap<>();

  private Pictures() {}

  static void load(Path folder) throws IOException {
    FULL.clear();
    SCALED.clear();
    try (var files = Files.list(folder)) {
      for (Path file : files.toList()) {
        String name = file.getFileName().toString();
        if (name.endsWith(".png")) FULL.put(name.substring(0, name.length() - 4), new ImageIcon(Files.readAllBytes(file)).getImage());
      }
    }
  }

  static boolean has(String name) {
    return FULL.containsKey(name);
  }

  /** Zeichnet ein Bild in der Auflösung des Bildschirms. Linke obere Ecke x y. */
  static void draw(Graphics2D g, String name, double x, double y, int size) {
    var full = FULL.get(name);
    if (full == null) return;
    int pixels = Math.max(1, (int) Math.round(size * g.getTransform().getScaleX()));
    var image = SCALED.computeIfAbsent(name + " " + pixels, k -> shrink(full, pixels));
    var own = (Graphics2D) g.create();
    own.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
    own.translate(x, y);
    own.scale(size / (double) pixels, size / (double) pixels);
    own.drawImage(image, 0, 0, null);
    own.dispose();
  }

  /** In halben Schritten, sonst gehen beim Verkleinern feine Linien verloren. */
  private static BufferedImage shrink(Image full, int pixels) {
    int size = full.getWidth(null);
    var image = scaled(full, size);
    while (size / 2 >= pixels) {
      size /= 2;
      image = scaled(image, size);
    }
    return size == pixels ? image : scaled(image, pixels);
  }

  private static BufferedImage scaled(Image image, int size) {
    var out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
    var g = out.createGraphics();
    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
    g.drawImage(image, 0, 0, size, size, null);
    g.dispose();
    return out;
  }
}
