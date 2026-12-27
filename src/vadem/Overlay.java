package vadem;

import java.awt.Color;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Window;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.WindowConstants;

/** Ein rahmenloses Fenster über dem Spiel, das dem Spiel nie den Fokus wegnimmt. */
final class Overlay {
  private final JFrame frame;

  Overlay(String title, JComponent content) {
    frame = new JFrame(title);
    frame.setUndecorated(true);
    frame.setType(Window.Type.UTILITY);
    frame.setAlwaysOnTop(true);
    frame.setFocusableWindowState(false);
    frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
    if (canBeTransparent()) frame.setBackground(new Color(0, 0, 0, 0));
    content.setOpaque(false);
    frame.setContentPane(content);
  }

  private static boolean canBeTransparent() {
    return GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice()
        .isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSLUCENT);
  }

  String title() {
    return frame.getTitle();
  }

  void fit(java.awt.Dimension size) {
    if (!frame.getSize().equals(size)) frame.setSize(size);
  }

  void show(boolean visible) {
    if (frame.isVisible() != visible) frame.setVisible(visible);
  }

  boolean isVisible() {
    return frame.isVisible();
  }

  Rectangle bounds() {
    return frame.getBounds();
  }

  void moveTo(Point spot) {
    frame.setLocation(spot);
  }

  /** Setzt das Fenster an die gemerkte Stelle, oder an den Ersatzplatz, wenn dort kein Bildschirm mehr ist. */
  void place(int x, int y, Point otherwise) {
    boolean visible = false;
    for (var screen : GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices())
      visible |= screen.getDefaultConfiguration().getBounds().contains(new Rectangle(x, y, 80, 40));
    frame.setLocation(visible ? new Point(x, y) : otherwise);
  }

  /** Der Bildschirm, auf dem das Fenster liegt. */
  Rectangle screen() {
    return frame.getGraphicsConfiguration().getBounds();
  }

  /** Höhe des Bildschirms, auf dem das Fenster liegt. */
  int screenHeight() {
    return frame.getGraphicsConfiguration().getBounds().height;
  }

  int screenRight() {
    var screen = frame.getGraphicsConfiguration().getBounds();
    return screen.x + screen.width;
  }
}
