package vadem;

import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.io.IOException;

/**
 * Liest die Zwischenablage. Die einzige Klasse, die das kann, und sie wird nur aufgerufen, wenn der Spieler die
 * Taste dafür drückt oder auf „Einfügen“ klickt: ein Druck, einmal lesen. Alles, was weder ein Gegenstand aus dem Spiel
 * noch ein Code aus Path of Building ist, bleibt hier.
 */
final class Clip {
  private Clip() {}

  /** Liest genau einmal. Hält gerade ein anderes Programm die Zwischenablage fest, versucht es niemand von selbst noch einmal. */
  static Copied read() {
    try {
      return Copied.of((String) Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor));
    } catch (UnsupportedFlavorException e) {
      // Leer, oder dort liegt ein Bild oder eine Datei.
      return Copied.OTHER;
    } catch (IOException | IllegalStateException e) {
      return Copied.LOCKED;
    }
  }
}
