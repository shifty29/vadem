package vadem;

import java.util.ArrayList;
import java.util.List;

/** Die Seite „Charakter einlesen“: Anleitung für Path of Building und der eingefügte Code, bevor er gilt. */
final class ImportPage {
  private final App app;
  private final Board board;
  private final GuideWindow window;
  private Snapshot offer;
  private String trouble = "";

  ImportPage(App app, Board board, GuideWindow window) {
    this.app = app;
    this.board = board;
    this.window = window;
  }

  /** Nimmt einen Code entgegen. Leer heißt, in der Zwischenablage lag keiner. */
  void set(String code) {
    offer = null;
    trouble = "";
    if (code.isEmpty()) trouble = "In der Zwischenablage liegt kein Code aus Path of Building. Klick dort erst auf „Generate“, dann auf „Copy“.";
    else try {
      offer = Snapshot.read(code, app.gearCheck().bases());
    } catch (IllegalArgumentException e) {
      trouble = "Der Code lässt sich nicht lesen. Klick in Path of Building noch einmal auf „Generate“ und „Copy“. (" + e.getMessage() + ")";
    }
  }

  void build() {
    board.heading("Charakter einlesen");
    if (!trouble.isEmpty()) {
      board.notice(trouble, Theme.WARN, List.of());
      board.gap(4);
    }
    if (offer != null) offer();
    else steps();
  }

  private void steps() {
    board.text("Vadem übernimmt alles auf einmal: Ausrüstung, Skills, Passivbaum und welche dauerhaften Boni du schon hast. Dazu brauchst du das kostenlose Programm Path of Building für PoE2, Version 0.27 oder neuer. Die Version steht dort unten links, daneben aktualisierst du mit „Check for Update“.", 13, false, Theme.TEXT);
    board.part("1", "Öffne in Path of Building einen neuen Build und klick oben links auf „Import/Export Build“.");
    board.part("2", "Klick auf „Authorize with Path of Exile“, melde dich im Browser an und such dann deinen Charakter aus.");
    board.part("3", "Klick auf „Passive Tree and Jewels“, danach auf „Items and Skills“.");
    board.part("4", "Klick weiter unten auf „Generate“ und dann auf „Copy“.");
    board.part("5", "Klick hier auf „Einfügen“.");
    board.gap(9);
    board.buttons(12, List.of(new Board.Button("Einfügen", Board.Look.MAIN, app::pasteCharacter),
        new Board.Button("Path of Building laden", Board.Look.SECOND, () -> app.openPage(App.PATH_OF_BUILDING))));
    board.gap(8);
    board.text("Bei diesem Klick sieht Vadem einmal in die Zwischenablage. Dein Passwort sieht es nie: Angemeldet wird im Browser bei GGG. Alles bleibt auf deinem PC.", 12.5, false, Theme.SOFT);
  }

  /** Erst zeigen, dann übernehmen. So landet kein fremder Charakter aus Versehen im eigenen Stand. */
  private void offer() {
    var hero = app.hero();
    String name = hero.name().isEmpty() ? "deinen Charakter" : hero.name();
    String kind = offer.ascendancy().isEmpty() ? offer.type() : offer.ascendancy();
    board.text("Gefunden: " + kind + ", Level " + offer.level(), 14, true, Theme.TEXT);
    board.part("Teile", offer.gear().isEmpty() ? "Keine. Hast du „Items and Skills“ angeklickt?" : offer.gear().size() + " von " + GearCheck.Place.values().length + " Plätzen belegt");
    board.part("Skills", offer.skills().isEmpty() ? "Keine" : String.join(", ", offer.skills().keySet()));
    board.part("Baum", offer.nodes().isEmpty() ? "Keine Punkte. Hast du „Passive Tree and Jewels“ angeklickt?" : app.ownPoints(offer).size() + " Punkte verteilt");
    int bonuses = app.bonusesIn(offer).size();
    board.part("Boni", bonuses > 0 ? bonuses + " aus der Kampagne" : "Keine gefunden, deine Haken bleiben deshalb, wie sie sind. Hast du schon welche geholt, ist dein Path of Building älter als Version 0.27.");
    String doubt = doubt(hero);
    if (!doubt.isEmpty()) {
      board.gap(8);
      board.notice(doubt, Theme.WARN, List.of());
    }
    board.gap(9);
    var buttons = new ArrayList<Board.Button>();
    buttons.add(new Board.Button("Für " + name + " übernehmen", Board.Look.MAIN, () -> {
      var taken = offer;
      offer = null;
      window.show(GuideWindow.Tab.HERO, "");
      app.take(taken);
    }));
    buttons.add(new Board.Button("Verwerfen", Board.Look.QUIET, window.then(() -> offer = null)));
    board.buttons(12, buttons);
  }

  private String doubt(Hero hero) {
    if (offer.nodes().isEmpty() || offer.gear().isEmpty()) return "Da fehlt die Hälfte. Übernimm es besser erst, wenn du beide Knöpfe in Path of Building angeklickt hast.";
    boolean other = !hero.type().isEmpty() && !hero.type().equals(offer.type()) && !hero.type().equals(offer.ascendancy());
    if (other) return hero.name() + " ist " + hero.type() + ", der Code gehört zu " + offer.type() + ". Ist es der richtige Charakter?";
    if (hero.level() > 0 && offer.level() > hero.level()) return "Der Code ist von Level " + offer.level() + ", " + hero.name() + " ist Level " + hero.level() + ". Ist es der richtige Charakter?";
    if (hero.level() - offer.level() > 4) return "Der Code ist schon älter: " + hero.name() + " ist inzwischen Level " + hero.level() + ".";
    return "";
  }
}
