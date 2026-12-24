package vadem;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** Die Seite zu einem Gegenstand, den der Spieler im Spiel kopiert hat: was er macht, was er taugt, was sich ändert. */
final class ItemPage {
  private final App app;
  private final Board board;
  private final GuideWindow window;
  private String copied = "";

  ItemPage(App app, Board board, GuideWindow window) {
    this.app = app;
    this.board = board;
    this.window = window;
  }

  /** Leer heißt, in der Zwischenablage lag kein Gegenstand. */
  void set(String text) {
    copied = text;
  }

  void build() {
    board.gap(5);
    if (copied.isEmpty()) {
      board.notice("In der Zwischenablage liegt kein Gegenstand. Halte im Spiel die Maus auf einen, drück Strg+C, " + app.keys().press("gegenstand") + ".", Theme.WARN, List.of());
      return;
    }
    if (Item.isForeign(copied)) {
      board.notice("Vadem versteht Gegenstände nur, wenn das Spiel auf Englisch läuft.", Theme.WARN, List.of());
      return;
    }
    var item = new Item(copied);
    var base = app.gearCheck().bases().of(item);
    if (base == null) thing(item);
    else piece(item, base);
    board.endPanel();
  }

  private int level() {
    return Math.max(1, app.own().level());
  }

  /** Ein Ausrüstungsteil: Urteil, Vergleich mit dem getragenen und die Frage, ob es jetzt getragen wird. */
  private void piece(Item item, Bases.Base base) {
    var result = app.gearCheck().check(item, base, level());
    var places = GearCheck.places(base);
    board.card(new Board.Card(base.place(), item.name(), result.summary(), "", HeroTab.sign(result.verdict()), HeroTab.color(result.verdict())), true, null);
    for (var finding : result.findings()) board.fact(finding.icon(), finding.text(), finding.verdict() == GearCheck.Verdict.BAD ? Theme.WARN : Theme.TEXT);
    for (var place : places) compare(item, place, places.size() > 1);
    board.gap(9);
    var buttons = new ArrayList<Board.Button>();
    for (var place : places)
      buttons.add(new Board.Button(places.size() == 1 ? "Trage ich" : "Trage ich, " + place.title.toLowerCase().replace("ring ", ""), Board.Look.MAIN, () -> {
        window.show(GuideWindow.Tab.HERO, "teile");
        app.own().wear(place, item);
      }));
    if (!buttons.isEmpty()) board.buttons(12, buttons);
  }

  private void compare(Item item, GearCheck.Place place, boolean twice) {
    var now = app.own().worn(place);
    if (now == null) return;
    String where = twice ? " (" + place.title + ")" : "";
    if (now.text().equals(item.text())) {
      board.part("", "Das trägst du gerade" + where + ".");
      return;
    }
    var changes = GearCheck.compare(now, item);
    long better = changes.stream().filter(GearCheck.Change::better).count();
    board.gap(3);
    board.part("", changes.isEmpty() ? "Genauso gut wie dein jetziges Teil" + where + ", jedenfalls bei den Werten, die Vadem vergleicht."
        : better == changes.size() ? "Besser als dein jetziges Teil" + where + ":" : better == 0 ? "Schlechter als dein jetziges Teil" + where + ":" : "Teils besser, teils schlechter als dein jetziges Teil" + where + ":");
    for (var change : changes) board.fact(change.icon(), change.text(), change.better() ? Theme.GOOD : Theme.WARN);
  }

  /** Währung, Gems und alles andere. */
  private void thing(Item item) {
    boolean gem = item.rarity().equals("Gem");
    var thing = app.gearCheck().bases().thing(item);
    board.card(new Board.Card(thing != null ? thing.icon() : gem ? "skill-gem" : "questgegenstand", item.name(), "", "", "", Theme.GOLD), true, null);
    if (thing == null) {
      board.part("", gem ? "Ein fertiger Skill oder Support. Zieh ihn im Skillfenster in einen Platz." : "Dazu gibt es hier noch keine Erklärung.");
      if (!item.description().isEmpty()) board.part("Im Spiel", item.description());
      return;
    }
    board.part("", thing.does());
    board.part("Benutzen", thing.now());
    board.part("Nicht", thing.never());
    if (thing.name().equals("Uncut Skill Gem")) skillAdvice(item.gemLevel());
  }

  /** Welche Skills der Build gerade vorsieht. Auf die gehört ein gutes Gem zuerst. */
  private void skillAdvice(int gemLevel) {
    var build = app.build();
    if (gemLevel > 0) board.part("Level", "Dieses geht bis Level " + gemLevel + ". Es lohnt sich für Skills, die darunter liegen.");
    if (build == null) return;
    String planned = build.skills().stream().filter(s -> s.isFor(level())).map(s -> app.gems().name(s.id())).distinct().collect(Collectors.joining(", "));
    if (!planned.isEmpty()) board.part("Dein Build", "In dieser Reihenfolge: " + planned + ".");
  }
}
