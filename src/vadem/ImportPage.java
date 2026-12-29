package vadem;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Die Seite „Charakter einlesen“: Anleitung für Path of Building und der eingefügte Code, bevor er gilt. */
final class ImportPage {
  private final App app;
  private final Board board;
  private final GuideWindow window;
  private static final String ALL_STEPS = "Alle Schritte anzeigen";
  private Snapshot offer;
  private Path source;
  private Hero owner;
  private boolean fromFile;

  private void clear() {
    offer = null;
    code = "";
    fromFile = false;
  }

  void read(Path file) {
    if (file == null) return;
    try {
      set(Snapshot.file(file));
      if (offer != null) {
        source = file;
        owner = app.hero();
        fromFile = true;
      } else trouble = "Die Datei enthält keinen gültigen PoB2-Charakter. Aktualisiere die Figur in PoB und speichere den Build erneut.";
    } catch (IOException | IllegalArgumentException e) {
      clear();
      trouble = "Wähle einen lokal gespeicherten PoB2-Build (.xml, bis 8 MB). Prüfe, ob die Datei noch am selben Ort liegt.";
    }
  }

  /** Der eingefügte Text, aus dem offer kommt. */
  private String code = "";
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

  /** Nimmt entgegen, was in der Zwischenablage lag. */
  void set(Copied copied) {
    clear();
    code = copied.text();
    trouble = "";
    wearsNothing = false;
    askedForeign = false;
    if (copied.kind() == Copied.Kind.LOCKED) trouble = "Zugriff gerade nicht möglich, ein anderes Programm hält die Zwischenablage fest. Klick noch einmal auf „Einfügen“.";
    else if (copied.kind() == Copied.Kind.ITEM) trouble = "In der Zwischenablage liegt ein Gegenstand aus dem Spiel, kein Code aus Path of Building. Klick dort auf „Generate“, dann auf „Copy“.";
    else if (copied.kind() != Copied.Kind.CODE) trouble = "In der Zwischenablage liegt kein Code aus Path of Building. Klick dort erst auf „Generate“, dann auf „Copy“.";
    else try {
      offer = Snapshot.read(code, app.gearCheck().bases());
      codeWins = app.importer().isLikelyNewer(offer);
    } catch (IllegalArgumentException e) {
      code = "";
      trouble = "Der Code lässt sich nicht lesen. Klick in Path of Building noch einmal auf „Generate“ und „Copy“. (" + e.getMessage() + ")";
    }
  }

  void build() {
    if (owner != app.hero()) {
      if (fromFile) clear();
      source = null;
      owner = null;
    }
    board.heading("Charakter einlesen");
    if (!trouble.isEmpty()) {
      board.notice(trouble, Theme.WARN, List.of());
      board.gap(4);
    }
    if (offer == null) steps();
    else if (app.session().roster().isGuess()) window.whoPlays(() -> codeWins = app.importer().isLikelyNewer(offer));
    else offer();
  }

  /** Beim ersten Mal steht jeder Schritt da. Danach reicht der letzte Stand und eine Erinnerung, alles andere lässt sich aufklappen. */
  private void steps() {
    board.heading("Ausrüstung ohne PoB");
    board.text("Getragene Teile einzeln kopieren und gemeinsam bestätigen. Für Skills und Passivbaum unten Datei oder Code wählen.", 13, false, Theme.TEXT);
    if (app.settings().mayReadItems()) {
      board.link("Mehrere Teile erfassen", window::startCapture);
      window.askWhoPlays();
    } else board.link("Gegenstände einschalten", () -> window.show(GuideWindow.Tab.HERO, "teile"));
    board.heading("Gespeicherter PoB-Build");
    board.text("In PoB die Figur aktualisieren und speichern. Wähle hier die XML-Datei. Vadem liest sie nur auf Klick und zeigt die Änderungen vorab.", 13, false, Theme.TEXT);
    if (source != null) board.link("Dieselbe Datei neu lesen", () -> window.showBuildFile(source));
    board.link("PoB-Datei öffnen", () -> window.showBuildFile(Opener.choose("Gespeicherter PoB2-Build", "*.xml", source == null ? null : source.getParent())));
    board.heading("Mit Path of Building");
    if (app.own().takenAt() == 0) allSteps();
    else {
      int now = app.hero().level();
      board.text("Zuletzt auf Level " + app.own().takenAt() + " eingelesen." + (now > app.own().takenAt() ? " Jetzt bist du Level " + now + "." : ""), 14, true, Theme.TEXT);
      board.gap(3);
      board.text("In Path of Building die Figur aktualisieren, dann „Generate“ und „Copy“. Hier einfügen.", 13, false, Theme.TEXT);
      board.gap(9);
      board.buttons(List.of(new Board.Button("Einfügen", Board.Look.MAIN, app::pasteCharacter)));
      board.gap(4);
      board.link(window.isUnfolded(ALL_STEPS) ? "Schritte ausblenden" : ALL_STEPS, window.unfold(ALL_STEPS));
      if (window.isUnfolded(ALL_STEPS)) {
        board.gap(3);
        allSteps();
      }
    }
    if (!app.importer().canUndo()) return;
    board.gap(6);
    board.notice("Falscher Code beim letzten Mal: Der Stand davor lässt sich wiederherstellen. Spätere Änderungen bleiben.", Theme.TEXT,
        List.of(new Board.Button("Letztes Einlesen zurücknehmen", Board.Look.SECOND, () -> {
          window.leave(GuideWindow.Tab.HERO, "");
          app.importer().undo();
        })));
  }

  private void allSteps() {
    board.text("Übernimmt Ausrüstung, Skills, Passivbaum und dauerhafte Boni. Nötig ist das kostenlose Path of Building für PoE2 ab Version 0.27 (steht dort unten links, daneben „Check for Update“).", 13, false, Theme.TEXT);
    board.part("1", "In Path of Building einen neuen Build öffnen, oben links „Import/Export Build“.");
    board.part("2", "„Authorize with Path of Exile“, im Browser anmelden, Charakter auswählen.");
    board.part("3", "„Passive Tree and Jewels“, danach „Items and Skills“.");
    board.part("4", "Weiter unten „Generate“, dann „Copy“.");
    board.part("5", "Hier „Einfügen“. Diese Seite bleibt so lange offen.");
    board.gap(9);
    board.buttons(List.of(new Board.Button("Einfügen", Board.Look.MAIN, app::pasteCharacter),
        new Board.Button("Path of Building laden", Board.Look.SECOND, () -> app.opener().page(App.PATH_OF_BUILDING))));
    board.gap(8);
    board.text("Der Klick liest einmal die Zwischenablage. Angemeldet wird im Browser bei GGG, dein Passwort sieht Vadem nie. Alles bleibt auf deinem PC.", 12.5, false, Theme.SOFT);
  }

  /** Erst zeigen, dann übernehmen. So landet kein fremder Charakter aus Versehen im eigenen Stand, und nichts verschwindet unbemerkt. */
  private void offer() {
    var hero = app.hero();
    String kind = offer.ascendancy().isEmpty() ? offer.type() : offer.ascendancy();
    board.text("Gefunden: " + kind + ", Level " + offer.level(), 14, true, Theme.TEXT);
    if (fromFile) board.part("Quelle", "Gespeicherte PoB-Datei. Nur die letzte Speicherung ist enthalten.");
    String skill = Snapshot.selected(offer.values());
    int target = offer.values().getOrDefault("Gegner", 0);
    if (target > offer.level() + Advice.LEVELS_FINE)
      board.fact("pruefen", "PoB rechnet gegen Level " + target + ". Für einen Vergleich in PoB unter Configuration das Gegnerlevel an dein Gebiet anpassen.", Theme.WARN);
    else if (!skill.isEmpty()) board.part("In PoB ausgewählt", skill + (target == 0 ? " · Gegnerlevel unbekannt" : " · Gegnerlevel " + target));
    if (!app.own().changedGear() && !app.importer().isForeign(offer)) {
      String comparison = offer.damageChange(app.own().values());
      if (!comparison.isEmpty()) board.point("Vergleich der PoB-Stände", comparison);
    }
    boolean choice = app.importer().mayBeOlder(offer) && app.importer().plan(offer, true, wearsNothing).takesSomethingAway();
    for (String doubt : doubts(hero, choice)) {
      board.gap(6);
      board.notice(doubt, Theme.WARN, List.of());
    }
    if (offer.isAllEmpty()) allEmpty();
    if (choice) whichCounts(hero);
    var plan = app.importer().plan(offer, codeWins, wearsNothing);
    // Derselbe Code sagt nichts über das Spiel, nur dass in Path of Building kein neuer entstanden ist.
    if (app.own().isLastCode(code)) board.part("", fromFile ? "Unveränderte Datei. Aktualisiere die Figur in PoB und speichere erneut." : "Derselbe Code wie beim letzten Einlesen. Für neue Werte die Figur in Path of Building aktualisieren, dann „Generate“ und „Copy“.");
    if (plan.changes().isEmpty()) board.part("", fromFile ? "Teile, Skills und Punkte bleiben gleich." : "Vadem weiß schon alles, was im Code steht." + (app.own().isLastCode(code) ? "" : " Der Code ist neu, aber Teile, Skills und Punkte sind dieselben."));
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
    var drop = new Board.Button("Verwerfen", Board.Look.QUIET, window.then(this::clear));
    Runnable take = () -> {
      String imported = code;
      clear();
      window.leave(GuideWindow.Tab.HERO, "");
      window.showResult(true);
      app.importer().take(plan, imported);
      app.messages().done("Eingelesen und für " + (hero.name().isEmpty() ? "diese Figur" : hero.name()) + " gespeichert.");
      app.refresh();
    };
    boolean foreign = app.importer().isForeign(offer);
    if (foreign && askedForeign) {
      board.notice("Wirklich einen " + offer.type() + " als " + hero.name() + " (" + hero.type() + ") speichern? Sein Passivbaum und seine Teile ersetzen dann die Angaben zu " + hero.name() + ".", Theme.WARN,
          List.of(new Board.Button("Nein, verwerfen", Board.Look.MAIN, drop.click()), new Board.Button("Ja, trotzdem übernehmen", Board.Look.SECOND, take)));
      return;
    }
    board.buttons(List.of(new Board.Button("Für " + (hero.name().isEmpty() ? "deinen Charakter" : hero.name()) + " übernehmen", foreign ? Board.Look.SECOND : Board.Look.MAIN, foreign ? window.then(() -> askedForeign = true) : take), drop));
  }

  /** Lauter leere Plätze schreibt Path of Building auch dann, wenn dort nie Ausrüstung geladen wurde. */
  private void allEmpty() {
    board.gap(6);
    board.text((fromFile ? "In der Datei" : "Im Code") + " ist jeder Platz leer. Meistens heißt das nur, dass „Items and Skills“ in Path of Building noch nicht angeklickt war. Was gilt?", 13, false, Theme.TEXT);
    board.gap(5);
    board.tabs(List.of(new Board.Choice("Meine Teile bleiben", !wearsNothing, window.then(() -> wearsNothing = false)), new Board.Choice("Ich trage nichts", wearsNothing, window.then(() -> wearsNothing = true))));
    board.gap(3);
  }

  /** Ein Code trägt kein Datum. Ist er nicht sicher neuer, entscheidet der Spieler, und die Liste darunter zeigt sofort, was das heißt. */
  private void whichCounts(Hero hero) {
    board.gap(6);
    board.text(fromFile ? "Wenn sich Datei und gespeicherter Stand unterscheiden, welchen möchtest du übernehmen?" : (offer.level() < hero.level() ? "Der Code ist älter: Er ist von Level " + offer.level() + ", du bist schon Level " + hero.level() + "." : "Der Code trägt kein Datum. Seitdem kann sich etwas geändert haben.") + " Was gilt, wo sich beide widersprechen?", 13, false, Theme.TEXT);
    board.gap(5);
    board.tabs(List.of(new Board.Choice(fromFile ? "Die Datei" : "Der Code", codeWins, window.then(() -> codeWins = true)), new Board.Choice("Was Vadem weiß", !codeWins, window.then(() -> codeWins = false))));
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
    String subject = fromFile ? "Die Datei" : "Der Code";
    if (app.importer().isForeign(offer)) out.add(start + " ist " + hero.type() + ", " + (fromFile ? "die Datei" : "der Code") + " gehört zu " + offer.type() + ". Ist es der richtige Charakter? Die Klasse lässt sich im Spiel nicht wechseln.");
    if (hero.level() > 0 && offer.level() > hero.level()) out.add(subject + " ist von Level " + offer.level() + ", " + who + " ist Level " + hero.level() + ". Ist es der richtige Charakter?");
    else if (offer.level() < hero.level() && !choice) out.add((fromFile ? "Die Datei ist von Level " : "Der Code ist älter: Er ist von Level ") + offer.level() + ", " + who + " ist schon Level " + hero.level() + ".");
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
      out.add(Character.toUpperCase(missing.charAt(0)) + missing.substring(1) + (fromFile ? " in der Datei." : " im Code.") + " Klick in Path of Building noch auf " + String.join(" und ", clicks) + (fromFile ? " und speichere neu." : ", dann auf „Generate“ und „Copy“.") + " Bei einer Übernahme bleiben die bisherigen Angaben dazu erhalten.");
    }
    if (!offer.broken().isEmpty()) out.add("Im Code " + (offer.broken().size() == 1 ? "fehlt das Teil" : "fehlen die Teile") + " zu: " + String.join(", ", offer.broken().stream().map(p -> p.title).toList()) + ". Was Vadem dazu weiß, bleibt.");
    int strange = app.importer().unknownPoints(offer);
    if (strange > 0) out.add(strange + (strange == 1 ? " Punkt" : " Punkte") + " im Passivbaum des Codes kennt Vadem nicht. " + (strange == 1 ? "Er zählt" : "Sie zählen") + " nicht mit.");
    return out;
  }
}
