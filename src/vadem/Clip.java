package vadem;

import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.io.IOException;

/**
 * Die einzige Klasse, die an die Zwischenablage kommt. Sie liest nur, wenn der Spieler die Taste dafür drückt, auf „Einfügen“ klickt
 * oder, falls er das erlaubt hat, im Spiel Strg+C drückt: ein Druck, einmal lesen. Hinein legt sie nur, was er mit „Kopieren“ anklickt: den Suchtext oder seine vorgemerkten Fehler. Alles, was weder ein Gegenstand aus dem Spiel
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

  /** Legt einen Text hinein. Meldet, ob es ging, denn manchmal hält ein anderes Programm sie gerade fest. */
  static boolean write(String text) {
    try {
      Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
      return true;
    } catch (IllegalStateException e) {
      return false;
    }
  }
}
