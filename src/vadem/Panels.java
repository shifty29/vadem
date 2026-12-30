package vadem;

import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.util.List;

/** Spielmenüs werden nur aus den gewählten Tasten abgeleitet. Mausklicks im Spiel bleiben unbekannt. */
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
  private Side edge;
  private boolean parked;
  /** Im Chat sind Buchstaben nur Buchstaben. */
  private boolean typing;

  /** Der Spieler hat die Taste für dieses Fenster gedrückt. Meldet, ob sich etwas geändert hat. */
  boolean toggle(Panel panel) {
    // Über dem Passivbaum und der Weltkarte liegt nichts anderes, dort schreibt man höchstens in das Suchfeld.
    if (typing || full != null && full != panel) return false;
    edge = null;
    parked = false;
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
    boolean changed = !typing && isAside();
    if (changed) reset();
    typing = false;
    return changed;
  }

  /** Neues Gebiet: Alles ist zu. */
  void reset() {
    restore();
    typing = false;
  }

  void restore() {
    clear();
    full = null;
    edge = null;
    parked = false;
  }

  private void clear() {
    left = null;
    right = null;
  }

  boolean isOpen() {
    return left != null || right != null || full != null;
  }

  boolean isAside() {
    return isOpen() || edge != null || parked;
  }

  boolean isParked() {
    return parked;
  }

  void park(boolean on) {
    parked = on;
  }

  void otherEdge(Rectangle window, Rectangle screen) {
    edge = window.getCenterX() <= screen.getCenterX() ? Side.RIGHT : Side.LEFT;
  }

  /** Erst die Spielmenüs freihalten, dann möglichst viel der gewünschten Textbreite. */
  int beside(Rectangle window, Rectangle screen, int reserve) {
    int min = screen.x + GAP;
    int max = Math.max(min, screen.x + screen.width - window.width - GAP);
    if (edge != null) return edge == Side.LEFT ? min : max;
    if (parked && right != null) return min;
    if (parked && left != null) return max;
    if (full != null || parked) return window.x - min <= max - window.x ? min : max;
    if (!isOpen()) return window.x;

    int wide = (int) Math.round(screen.height * SHARE);
    int from = left == null ? min : min + wide;
    int to = right == null ? max : max - wide;
    if (from > to) {
      if (left == null) return min;
      if (right == null) return max;
      return min + (max - min) / 2;
    }
    if (right != null && right.id().equals("inventar"))
      to = Math.max(from, to - (int) Math.round(wide * reserve / 100.0));
    return Math.clamp(window.x, from, to);
  }
}
