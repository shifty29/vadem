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

  /** Der gespeicherte Platz kann auf einem anderen Bildschirm als das bisherige Fenster liegen. */
  Rectangle screenAt(Point point) {
    if (point.x == -1 && point.y == -1) return null;
    for (var device : GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices()) {
      var bounds = device.getDefaultConfiguration().getBounds();
      if (bounds.contains(point)) return bounds;
    }
    return null;
  }

  Rectangle screen() {
    return frame.getGraphicsConfiguration().getBounds();
  }

  void place(Point spot, Rectangle screen) {
    var bounds = bounds();
    int x = Math.clamp(spot.x, screen.x, screen.x + Math.max(0, screen.width - bounds.width));
    int y = Math.clamp(spot.y, screen.y, screen.y + Math.max(0, screen.height - bounds.height));
    if (x != bounds.x || y != bounds.y) moveTo(new Point(x, y));
  }
}
