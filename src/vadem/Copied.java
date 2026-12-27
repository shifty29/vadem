package vadem;

/**
 * Was bei einem Druck auf die Taste oder einem Klick in der Zwischenablage lag. Nur ein Gegenstand oder ein Code bringt seinen Text
 * mit. Von allem anderen bleibt nur, dass es nichts davon war. LOCKED heißt, ein anderes Programm hielt sie gerade fest.
 */
record Copied(Kind kind, String text) {
  enum Kind { ITEM, CODE, OTHER, LOCKED }

  static final Copied OTHER = new Copied(Kind.OTHER, "");
  static final Copied LOCKED = new Copied(Kind.LOCKED, "");

  static Copied of(String text) {
    return Item.isItem(text) ? new Copied(Kind.ITEM, text) : Snapshot.isCode(text) ? new Copied(Kind.CODE, text) : OTHER;
  }
}
