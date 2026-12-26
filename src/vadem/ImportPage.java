package vadem;

import java.util.List;

/** Die Seite „Charakter einlesen“: Anleitung für Path of Building und der eingefügte Code, bevor er gilt. */
final class ImportPage {
  private final App app;
  private final Board board;
  private final GuideWindow window;
  private Snapshot offer;
  private String trouble = "";
  /** Wissen beide etwas anderes: Gilt der Code oder was Vadem schon weiß? */
  private boolean codeWins;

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
      codeWins = app.importer().isLikelyNewer(offer);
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
    if (offer == null) steps();
    else if (app.session().roster().isGuess()) window.whoPlays(() -> codeWins = app.importer().isLikelyNewer(offer));
    else offer();
  }

  private void steps() {
    if (app.importer().canUndo()) {
      board.notice("Zuletzt auf Level " + app.own().takenAt() + " eingelesen. War es der falsche Code? Dann stellt Vadem den Stand davor wieder her. Was du oder das Spiel seitdem geändert haben, bleibt.", Theme.TEXT,
          List.of(new Board.Button("Letztes Einlesen zurücknehmen", Board.Look.SECOND, () -> {
            window.leave(GuideWindow.Tab.HERO, "");
            app.importer().undo();
          })));
      board.gap(4);
    }
    board.text("Vadem übernimmt alles auf einmal: Ausrüstung, Skills, Passivbaum und welche dauerhaften Boni du schon hast. Dazu brauchst du das kostenlose Programm Path of Building für PoE2, Version 0.27 oder neuer. Die Version steht dort unten links, daneben aktualisierst du mit „Check for Update“.", 13, false, Theme.TEXT);
    board.part("1", "Öffne in Path of Building einen neuen Build und klick oben links auf „Import/Export Build“.");
    board.part("2", "Klick auf „Authorize with Path of Exile“, melde dich im Browser an und such dann deinen Charakter aus.");
    board.part("3", "Klick auf „Passive Tree and Jewels“, danach auf „Items and Skills“.");
    board.part("4", "Klick weiter unten auf „Generate“ und dann auf „Copy“.");
    board.part("5", "Klick hier auf „Einfügen“. Diese Seite bleibt offen, während du in Path of Building bist.");
    board.gap(9);
    board.buttons(12, List.of(new Board.Button("Einfügen", Board.Look.MAIN, app::pasteCharacter),
        new Board.Button("Path of Building laden", Board.Look.SECOND, () -> app.opener().page(App.PATH_OF_BUILDING))));
    board.gap(8);
    board.text("Bei diesem Klick sieht Vadem einmal in die Zwischenablage. Dein Passwort sieht es nie: Angemeldet wird im Browser bei GGG. Alles bleibt auf deinem PC.", 12.5, false, Theme.SOFT);
  }

  /** Erst zeigen, dann übernehmen. So landet kein fremder Charakter aus Versehen im eigenen Stand, und nichts verschwindet unbemerkt. */
  private void offer() {
    var hero = app.hero();
    String kind = offer.ascendancy().isEmpty() ? offer.type() : offer.ascendancy();
    board.text("Gefunden: " + kind + ", Level " + offer.level(), 14, true, Theme.TEXT);
    String doubt = doubt(hero);
    if (!doubt.isEmpty()) {
      board.gap(6);
      board.notice(doubt, Theme.WARN, List.of());
    }
    if (app.importer().mayBeOlder(offer) && app.importer().plan(offer, true).takesSomethingAway()) whichCounts(hero);
    var plan = app.importer().plan(offer, codeWins);
    if (plan.changes().isEmpty()) board.part("", "Vadem weiß schon alles, was im Code steht.");
    group("Neu", plan.texts(Importer.Kind.NEW));
    group("Ersetzt", plan.texts(Importer.Kind.REPLACED));
    group("Fällt weg", plan.texts(Importer.Kind.GONE));
    group("Bleibt", plan.texts(Importer.Kind.KEPT));
    if (!offer.nodes().isEmpty() && app.importer().bonuses(offer).isEmpty())
      board.part("Boni", "Keine gefunden, deine Haken bleiben deshalb, wie sie sind. Hast du schon welche geholt, ist dein Path of Building älter als Version 0.27.");
    board.gap(9);
    board.buttons(12, List.of(new Board.Button("Für " + (hero.name().isEmpty() ? "deinen Charakter" : hero.name()) + " übernehmen", Board.Look.MAIN, () -> {
      offer = null;
      window.leave(GuideWindow.Tab.HERO, "");
      window.showResult(true);
      app.importer().take(plan);
    }), new Board.Button("Verwerfen", Board.Look.QUIET, window.then(() -> offer = null))));
    board.gap(6);
    board.text("Zurücknehmen kannst du es danach auf dieser Seite.", 12.5, false, Theme.SOFT);
  }

  /** Ein Code trägt kein Datum. Ist er nicht sicher neuer, entscheidet der Spieler, und die Liste darunter zeigt sofort, was das heißt. */
  private void whichCounts(Hero hero) {
    board.gap(6);
    board.text("Der Code trägt kein Datum. " + (offer.level() < hero.level() ? "Er ist von Level " + offer.level() + ", du bist schon Level " + hero.level() + "." : "Seitdem kann sich etwas geändert haben.") + " Was gilt, wo sich beide widersprechen?", 13, false, Theme.TEXT);
    board.gap(5);
    board.tabs(List.of(new Board.Choice("Der Code", codeWins, window.then(() -> codeWins = true)), new Board.Choice("Was Vadem weiß", !codeWins, window.then(() -> codeWins = false))));
    board.gap(3);
  }

  private void group(String name, List<String> lines) {
    for (int i = 0; i < lines.size(); i++) board.part(i == 0 ? name : " ", lines.get(i));
  }

  private static String half(String what, String button) {
    return what + " im Code. Klick in Path of Building noch auf „" + button + "“, dann auf „Generate“ und „Copy“. Übernimmst du ihn so, bleiben die Angaben dazu, wie sie sind.";
  }

  private String doubt(Hero hero) {
    if (offer.gear().isEmpty()) return half("Deine Ausrüstung fehlt", "Items and Skills");
    if (offer.nodes().isEmpty()) return half("Dein Passivbaum fehlt", "Passive Tree and Jewels");
    String who = hero.name().isEmpty() ? "dein Charakter" : hero.name();
    boolean other = !hero.type().isEmpty() && !hero.type().equals(offer.type()) && !hero.type().equals(offer.ascendancy());
    if (other) return who + " ist " + hero.type() + ", der Code gehört zu " + offer.type() + ". Ist es der richtige Charakter?";
    if (hero.level() > 0 && offer.level() > hero.level()) return "Der Code ist von Level " + offer.level() + ", " + who + " ist Level " + hero.level() + ". Ist es der richtige Charakter?";
    return "";
  }
}
