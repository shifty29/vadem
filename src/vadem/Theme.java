package vadem;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Farben, Schriften und Größe an einer Stelle. */
final class Theme {
  static final Color BACK = new Color(0x152321);
  /** Der Streifen hinter der Kopfzeile und die Höhenlinien darauf. */
  static final Color HEAD = new Color(0x1E332E);
  static final Color LINES = new Color(0x3F6055);
  static final Color CARD = new Color(0x22372F);
  static final Color CARD_OPEN = new Color(0x2E4A41);
  static final Color EDGE = new Color(0x47685C);
  static final Color TEXT = new Color(0xEEE4CF);
  static final Color SOFT = new Color(0xB4C8BD);
  static final Color GOLD = new Color(0xE5C17C);
  static final Color GOOD = new Color(0x93C97F);
  static final Color LEAGUE = new Color(0x7FB2E5);
  static final Color WARN = new Color(0xF0907F);

  static final Color BOSS = new Color(0xF59A56);
  static final Color ZONE = GOLD;
  static final Color PERSON = new Color(0xCDB2F0);
  static final Color QUEST = new Color(0x9BD98C);
  static final Color WAYPOINT = new Color(0x6FB7EA);
  static final Color FIRE = new Color(0xFF7D57);
  static final Color COLD = new Color(0x7CC4F2);
  static final Color LIGHTNING = new Color(0xF2DE5E);
  static final Color CHAOS = new Color(0xC08BE8);

  /** Schriftdicken von dünn nach kräftig: Name, Datei für den Text, Datei für Hervorgehobenes. */
  private static final String[][] WEIGHTS = {{"normal", "text-regular", "text-bold"}, {"kräftiger", "text-medium", "text-bold"},
      {"fett", "text-semibold", "text-extrabold"}};

  private static final Map<String, Font> FONTS = new HashMap<>();
  private static Font text = new Font(Font.SANS_SERIF, Font.PLAIN, 13);
  private static Font bold = text.deriveFont(Font.BOLD);
  private static Font title = text;
  private static int scale = 100;

  private Theme() {}

  static void load(Path folder) throws IOException {
    try {
      for (String[] weight : WEIGHTS)
        for (int i = 1; i < weight.length; i++) FONTS.put(weight[i], Font.createFont(Font.TRUETYPE_FONT, folder.resolve(weight[i] + ".ttf").toFile()));
      title = Font.createFont(Font.TRUETYPE_FONT, folder.resolve("titel.ttf").toFile());
    } catch (FontFormatException e) {
      throw new IOException("Schrift beschädigt", e);
    }
    setWeight(0);
  }

  static int weights() {
    return WEIGHTS.length;
  }

  static String weightName(int weight) {
    return WEIGHTS[Math.clamp(weight, 0, WEIGHTS.length - 1)][0];
  }

  static void setWeight(int weight) {
    String[] files = WEIGHTS[Math.clamp(weight, 0, WEIGHTS.length - 1)];
    text = FONTS.get(files[1]);
    bold = FONTS.get(files[2]);
  }

  static void setScale(int percent) {
    scale = Math.clamp(percent, 50, 300);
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
      case STORY -> GOLD;
      case LOHNT -> GOOD;
      case KANN -> SOFT;
      case LIGA -> LEAGUE;
    };
  }
}
