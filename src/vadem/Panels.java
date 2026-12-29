package vadem;

import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.util.List;

/**
 * Welche Fenster des Spiels offen sind. Vadem sieht den Bildschirm nicht, es schließt das nur aus den Tasten, mit denen man sie
 * öffnet. Schließt man eins mit der Maus, merkt es das erst bei Esc oder im nächsten Gebiet. Deshalb rückt das eigene
 * Fenster nur zur Seite und verschwindet nie.
 */
final class Panels {
  enum Side { LEFT, RIGHT, FULL }

  /** Ein Fenster des Spiels, wo es liegt und welche Taste es am Anfang öffnet. */
  record Panel(String id, String name, Side side, int usual) {}

  static final List<Panel> ALL = List.of(new Panel("inventar", "Inventar", Side.RIGHT, KeyEvent.VK_I), new Panel("charakter", "Charakter", Side.LEFT, KeyEvent.VK_C),
      new Panel("skills", "Skills", Side.LEFT, KeyEvent.VK_G), new Panel("passivbaum", "Passivbaum", Side.FULL, KeyEvent.VK_P), new Panel("weltkarte", "Weltkarte", Side.FULL, KeyEvent.VK_U),
      new Panel("links1", "Links 1", Side.LEFT, 0), new Panel("links2", "Links 2", Side.LEFT, 0),
      new Panel("rechts1", "Rechts 1", Side.RIGHT, 0), new Panel("rechts2", "Rechts 2", Side.RIGHT, 0),
      new Panel("voll1", "Vollbild 1", Side.FULL, 0), new Panel("voll2", "Vollbild 2", Side.FULL, 0));
  /** So breit ist ein seitliches Fenster des Spiels im Verhältnis zur Höhe des Bildschirms: 986 von 1600 Punkten. */
  private static final double SHARE = 986 / 1600.0;
  private static final int GAP = 8;

  private Panel left;
  private Panel right;
  private Panel full;
  /** Im Chat sind Buchstaben nur Buchstaben. */
  private boolean typing;

  /** Der Spieler hat die Taste für dieses Fenster gedrückt. Meldet, ob sich etwas geändert hat. */
  boolean toggle(Panel panel) {
    // Über dem Passivbaum und der Weltkarte liegt nichts anderes, dort schreibt man höchstens in das Suchfeld.
    if (typing || full != null && full != panel) return false;
    switch (panel.side()) {
      case LEFT -> left = left == panel ? null : panel;
      case RIGHT -> right = right == panel ? null : panel;
      case FULL -> {
        clear();
        full = full == panel ? null : panel;
      }
    }
    return true;
  }

  /** Enter öffnet den Chat oder schickt ab, was darin steht. */
  void enter() {
    typing = !typing;
  }

  /** Esc schließt erst den Chat, dann alles andere. */
  boolean escape() {
    boolean changed = !typing && isOpen();
    if (changed) reset();
    typing = false;
    return changed;
  }

  /** Neues Gebiet: Alles ist zu. */
  void reset() {
    clear();
    full = null;
    typing = false;
  }

  private void clear() {
    left = null;
    right = null;
  }

  boolean isOpen() {
    return left != null || right != null || full != null;
  }

  /** Der linke Rand für ein eigenes Fenster, damit es nicht unter einem seitlichen Fenster des Spiels liegt. Ist es das nicht, bleibt es, wo es ist. */
  int beside(Rectangle window, Rectangle screen) {
    if (!isOpen()) return window.x;
    int min = screen.x + GAP;
    int max = Math.max(min, screen.x + screen.width - window.width - GAP);
    // Vollbild hat keine freie Seite. Am nächstgelegenen Rand bleibt die Mitte möglichst frei.
    if (full != null) return window.x - min <= max - window.x ? min : max;
    int wide = (int) Math.round(screen.height * SHARE);
    int from = screen.x + wide + GAP;
    int to = screen.x + screen.width - wide - GAP - window.width;
    boolean fromLeft = left != null && window.x < from - GAP;
    boolean fromRight = right != null && window.x > to + GAP;
    if (!fromLeft && !fromRight) return window.x;
    // Ist zwischen beiden zu wenig Platz, liegt es in der Mitte und ragt auf beiden Seiten gleich weit hinein.
    if (left != null && right != null && from > to) return (from + to) / 2;
    return Math.clamp(fromLeft ? from : to, min, max);
  }
}
