package vadem;

/**
 * Was groß dasteht und wofür: der Hauptweg, das Ziel, das der Spieler verfolgt, oder ein Abstecher. Nur eins davon ist
 * dran, und die Überschrift sagt immer, welches. step ist der Schritt der Anleitung, goal worum es dabei geht oder null.
 * title ist das, was jetzt zu tun ist. note ist die eine Zeile darunter, oft leer. offer ist ein Bonus, den man hier mitnehmen
 * kann, ohne sein Ziel zu verlieren, oder null.
 */
record Lead(Kind kind, Guide.Step step, Guide.Step goal, String title, String note, Guide.Step offer, Way way) {
  enum Kind { MAIN, SIDE, AIM, DETOUR }

  /**
   * Ist man da, muss man erst hin, oder reicht es gerade, den Wegpunkt mitzunehmen? Bei CHECK muss erst klar sein, ob man es schon hat, bei
   * ASK, ob man das Fundstück dabeihat. Bis dahin steht nirgends ein Weg, denn er kann umsonst sein.
   */
  enum Way { HERE, AWAY, WAYPOINT, CHECK, ASK }

  /** Hängt es noch von einer Antwort ab, wohin es geht? */
  boolean isWayOpen() {
    return way == Way.CHECK || way == Way.ASK;
  }

  /** Ist das die Hauptquest? Alles andere ist freiwillig und darf nie anders klingen. */
  boolean isMain() {
    return kind == Kind.MAIN;
  }

  /** Dient der Schritt dem gewählten Ziel, oder ist es der Abstecher davon? */
  boolean isChosen() {
    return kind == Kind.AIM || kind == Kind.DETOUR;
  }
}
