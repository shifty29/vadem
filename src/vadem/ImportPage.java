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
  /** Wissen beide etwas anderes: Gilt der Code oder was Vadem schon weiß? */
  private boolean codeWins;
  /** Im Code ist jeder Platz leer, und der Spieler sagt, dass das stimmt. */
  private boolean wearsNothing;
  /** Der Code gehört zu einer anderen Klasse. Übernommen wird er erst nach einer zweiten Frage. */
  private boolean askedForeign;

  ImportPage(App app, Board board, GuideWindow window) {
    this.app = app;
    this.board = board;
    this.window = window;
  }

  /** Nimmt einen Code entgegen. Leer heißt, in der Zwischenablage lag keiner. */
  void set(String code) {
    offer = null;
    trouble = "";
    wearsNothing = false;
    askedForeign = false;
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
    boolean choice = app.importer().mayBeOlder(offer) && app.importer().plan(offer, true, wearsNothing).takesSomethingAway();
    for (String doubt : doubts(hero, choice)) {
      board.gap(6);
      board.notice(doubt, Theme.WARN, List.of());
    }
    if (offer.isAllEmpty()) allEmpty();
    if (choice) whichCounts(hero);
    var plan = app.importer().plan(offer, codeWins, wearsNothing);
    if (plan.changes().isEmpty()) board.part("", "Vadem weiß schon alles, was im Code steht.");
    group("Neu", plan.texts(Importer.Kind.NEW));
    group("Ersetzt", plan.texts(Importer.Kind.REPLACED));
    group("Fällt weg", plan.texts(Importer.Kind.GONE));
    group("Bleibt", plan.texts(Importer.Kind.KEPT));
    if (!offer.nodes().isEmpty() && app.importer().bonuses(offer).isEmpty())
      board.part("Boni", "Keine gefunden, deine Haken bleiben deshalb, wie sie sind. Hast du schon welche geholt, ist dein Path of Building älter als Version 0.27.");
    board.gap(9);
    take(hero, plan);
    board.gap(6);
    board.text("Zurücknehmen kannst du es danach auf dieser Seite." + (app.session().roster().isUnsure() ? " Noch steht nicht fest, dass du gerade " + hero.name() + " spielst. Nennt das Spiel einen anderen Namen und du bestätigst ihn, zieht alles zu ihm um." : ""), 12.5, false, Theme.SOFT);
  }

  /** Gehört der Code zu einer anderen Klasse, kostet das Übernehmen eine zweite Antwort. */
  private void take(Hero hero, Importer.Plan plan) {
    var drop = new Board.Button("Verwerfen", Board.Look.QUIET, window.then(() -> offer = null));
    Runnable take = () -> {
      offer = null;
      window.leave(GuideWindow.Tab.HERO, "");
      window.showResult(true);
      app.importer().take(plan);
    };
    boolean foreign = app.importer().isForeign(offer);
    if (foreign && askedForeign) {
      board.notice("Wirklich einen " + offer.type() + " als " + hero.name() + " (" + hero.type() + ") speichern? Sein Passivbaum und seine Teile ersetzen dann die Angaben zu " + hero.name() + ".", Theme.WARN,
          List.of(new Board.Button("Nein, verwerfen", Board.Look.MAIN, drop.click()), new Board.Button("Ja, trotzdem übernehmen", Board.Look.SECOND, take)));
      return;
    }
    board.buttons(12, List.of(new Board.Button("Für " + (hero.name().isEmpty() ? "deinen Charakter" : hero.name()) + " übernehmen", foreign ? Board.Look.SECOND : Board.Look.MAIN, foreign ? window.then(() -> askedForeign = true) : take), drop));
  }

  /** Lauter leere Plätze schreibt Path of Building auch dann, wenn dort nie Ausrüstung geladen wurde. */
  private void allEmpty() {
    board.gap(6);
    board.text("Im Code ist jeder Platz leer. Meistens heißt das nur, dass „Items and Skills“ in Path of Building noch nicht angeklickt war. Was gilt?", 13, false, Theme.TEXT);
    board.gap(5);
    board.tabs(List.of(new Board.Choice("Meine Teile bleiben", !wearsNothing, window.then(() -> wearsNothing = false)), new Board.Choice("Ich trage nichts", wearsNothing, window.then(() -> wearsNothing = true))));
    board.gap(3);
  }

  /** Ein Code trägt kein Datum. Ist er nicht sicher neuer, entscheidet der Spieler, und die Liste darunter zeigt sofort, was das heißt. */
  private void whichCounts(Hero hero) {
    board.gap(6);
    board.text((offer.level() < hero.level() ? "Der Code ist älter: Er ist von Level " + offer.level() + ", du bist schon Level " + hero.level() + "." : "Der Code trägt kein Datum. Seitdem kann sich etwas geändert haben.") + " Was gilt, wo sich beide widersprechen?", 13, false, Theme.TEXT);
    board.gap(5);
    board.tabs(List.of(new Board.Choice("Der Code", codeWins, window.then(() -> codeWins = true)), new Board.Choice("Was Vadem weiß", !codeWins, window.then(() -> codeWins = false))));
    board.gap(3);
  }

  private void group(String name, List<String> lines) {
    for (int i = 0; i < lines.size(); i++) board.part(i == 0 ? name : " ", lines.get(i));
  }

  /** Alles, was gegen den Code spricht, das Wichtigste zuerst: der falsche Charakter, dann ein anderer Stand, dann Lücken. */
  private List<String> doubts(Hero hero, boolean choice) {
    var out = new ArrayList<String>();
    String who = hero.name().isEmpty() ? "dein Charakter" : hero.name();
    String start = Character.toUpperCase(who.charAt(0)) + who.substring(1);
    if (app.importer().isForeign(offer)) out.add(start + " ist " + hero.type() + ", der Code gehört zu " + offer.type() + ". Ist es der richtige Charakter? Die Klasse lässt sich im Spiel nicht wechseln.");
    if (hero.level() > 0 && offer.level() > hero.level()) out.add("Der Code ist von Level " + offer.level() + ", " + who + " ist Level " + hero.level() + ". Ist es der richtige Charakter?");
    else if (offer.level() < hero.level() && !choice) out.add("Der Code ist älter: Er ist von Level " + offer.level() + ", " + who + " ist schon Level " + hero.level() + ".");
    var gaps = new ArrayList<String>();
    boolean noGear = offer.gear().isEmpty() && !offer.isAllEmpty();
    if (noGear) gaps.add("deine Ausrüstung");
    if (offer.skills().isEmpty()) gaps.add("deine Skills");
    if (offer.nodes().isEmpty()) gaps.add("dein Passivbaum");
    if (!gaps.isEmpty()) {
      var clicks = new ArrayList<String>();
      if (offer.nodes().isEmpty()) clicks.add("„Passive Tree and Jewels“");
      if (noGear || offer.skills().isEmpty()) clicks.add("„Items and Skills“");
      String missing = gaps.size() == 1 ? gaps.getFirst() + (gaps.getFirst().endsWith("Skills") ? " fehlen" : " fehlt") : String.join(", ", gaps.subList(0, gaps.size() - 1)) + " und " + gaps.getLast() + " fehlen";
      out.add(Character.toUpperCase(missing.charAt(0)) + missing.substring(1) + " im Code. Klick in Path of Building noch auf " + String.join(" und ", clicks) + ", dann auf „Generate“ und „Copy“. Übernimmst du ihn so, bleiben die Angaben dazu, wie sie sind.");
    }
    if (!offer.broken().isEmpty()) out.add("Im Code " + (offer.broken().size() == 1 ? "fehlt das Teil" : "fehlen die Teile") + " zu: " + String.join(", ", offer.broken().stream().map(p -> p.title).toList()) + ". Was Vadem dazu weiß, bleibt.");
    int strange = app.importer().unknownPoints(offer);
    if (strange > 0) out.add(strange + (strange == 1 ? " Punkt" : " Punkte") + " im Passivbaum des Codes kennt Vadem nicht. " + (strange == 1 ? "Er zählt" : "Sie zählen") + " nicht mit.");
    return out;
  }
}
