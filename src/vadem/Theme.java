package vadem;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.io.IOException;
import java.nio.file.Path;

/** Farben, Schriften und Größe an einer Stelle. */
final class Theme {
  static final Color BACK = new Color(0x0F1115);
  static final Color CARD = new Color(0x1C1F27);
  static final Color CARD_OPEN = new Color(0x242833);
  static final Color EDGE = new Color(0x6B5632);
  static final Color TEXT = new Color(0xECE7DC);
  static final Color SOFT = new Color(0xAFA99C);
  static final Color GOLD = new Color(0xD9B66C);
  static final Color EMBER = new Color(0xE0703A);
  static final Color GOOD = new Color(0x93C97F);
  static final Color LEAGUE = new Color(0x7FB2E5);
  static final Color WARN = new Color(0xF0907F);

  static final Color BOSS = new Color(0xF59A56);
  static final Color ZONE = new Color(0xF0D28C);
  static final Color PERSON = new Color(0xCDB2F0);
  static final Color QUEST = new Color(0x9BD98C);
  static final Color WAYPOINT = new Color(0x6FB7EA);
  static final Color FIRE = new Color(0xFF7D57);
  static final Color COLD = new Color(0x7CC4F2);
  static final Color LIGHTNING = new Color(0xF2DE5E);
  static final Color CHAOS = new Color(0xC08BE8);

  private static Font text = new Font(Font.SANS_SERIF, Font.PLAIN, 13);
  private static Font bold = text.deriveFont(Font.BOLD);
  private static Font title = text;
  private static int scale = 100;

  private Theme() {}

  static void load(Path folder) throws IOException {
    try {
      text = Font.createFont(Font.TRUETYPE_FONT, folder.resolve("text-regular.ttf").toFile());
      bold = Font.createFont(Font.TRUETYPE_FONT, folder.resolve("text-bold.ttf").toFile());
      title = Font.createFont(Font.TRUETYPE_FONT, folder.resolve("titel.ttf").toFile());
    } catch (FontFormatException e) {
      throw new IOException("Schrift beschädigt", e);
    }
  }

  static void setScale(int percent) {
    scale = percent;
  }

  static int px(double size) {
    return (int) Math.round(size * scale / 100);
  }

  static Font text(double size) {
    return text.deriveFont((float) (size * scale / 100));
  }

  static Font bold(double size) {
    return bold.deriveFont((float) (size * scale / 100));
  }

  static Font title(double size) {
    return title.deriveFont((float) (size * scale / 100));
  }

  static Color alpha(Color color, double share) {
    return new Color(color.getRed(), color.getGreen(), color.getBlue(), (int) Math.round(Math.clamp(share, 0, 1) * 255));
  }

  static Graphics2D smooth(Graphics g) {
    var out = (Graphics2D) g.create();
    out.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    out.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    out.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
    out.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    return out;
  }

  static Color kind(Guide.Kind kind) {
    return switch (kind) {
      case MUSS -> GOLD;
      case LOHNT -> GOOD;
      case KANN -> SOFT;
      case LIGA -> LEAGUE;
    };
  }
}
