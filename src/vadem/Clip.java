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

  /** Der kopierte Gegenstand oder der Code aus Path of Building, leer wenn dort etwas anderes liegt. */
  static String read() {
    try {
      String text = (String) Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor);
      return Item.isItem(text) || Snapshot.isCode(text) ? text : "";
    } catch (UnsupportedFlavorException | IOException | IllegalStateException e) {
      return "";
    }
  }
}
