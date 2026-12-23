package vadem;

import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.io.IOException;

/**
 * Liest die Zwischenablage. Die einzige Klasse, die das kann, und sie wird nur aufgerufen, wenn der Spieler die
 * Taste dafür drückt: ein Tastendruck, einmal lesen. Alles, was kein Gegenstand aus dem Spiel ist, bleibt hier.
 */
final class Clip {
  private Clip() {}

  /** Der Text des kopierten Gegenstands, leer wenn dort etwas anderes liegt. */
  static String read() {
    try {
      String text = (String) Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor);
      return Item.isItem(text) ? text : "";
    } catch (UnsupportedFlavorException | IOException | IllegalStateException e) {
      return "";
    }
  }
}
