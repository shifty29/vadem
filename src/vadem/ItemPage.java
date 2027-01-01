package vadem;

import java.util.ArrayList;
import vadem.GearCheck.Place;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Die Seite zu einem Gegenstand, den der Spieler im Spiel kopiert hat: was er macht, was er taugt, was sich ändert. */
final class ItemPage {
  private final App app;
  private final Board board;
  private final GuideWindow window;
  private Copied copied = Copied.OTHER;
  /** Beim letzten Druck lag noch genau derselbe Text dort wie beim Druck davor. */
  private boolean isAgain;
  /** Der letzte Gegenstand, auch wenn der Druck danach keinen fand. */
  private String last = "";
  /** Die Erklärung zur anderen Waffenart ist aufgeklappt. */
  private boolean more;
  private boolean expanded;
  private Hero owner;
  private int characterChanges;
  private final LinkedHashMap<String, Place> pinned = new LinkedHashMap<>();
  private Place target;
  private Place lastTarget;

  /** Nur für diese Sitzung und diese Figur. Nie das Urteil speichern, es kann nach jedem Wechsel falsch sein. */
  void checkOwner() {
    if (owner == app.hero() && characterChanges == app.session().characterChanges() && app.settings().mayReadItems()) return;
    characterChanges = app.session().characterChanges();
    owner = app.hero();
    expanded = false;
    pinned.clear();
    target = lastTarget = null;
    copied = Copied.OTHER;
    last = "";
    isAgain = false;
  }

  void foundItems() {
    if (!app.settings().mayReadItems()) return;
    if (!pinned.isEmpty()) {
      board.heading("Gemerkte Funde");
      for (String text : pinned.keySet()) {
        Item item = new Item(text);
        var base = app.gearCheck().bases().of(item);
        if (base == null) continue;
        var places = places(base);
        var views = WeaponViews.of(app, item, base, places, pinned.get(text));
        String note = views != null ? views.selected().title() + " · " + views.selected().summary() : places.stream().map(p -> {
          var worn = app.own().worn(p);
          if (worn != null && worn.text().equals(text)) return p.title + " · angelegt";
          var risks = Swap.of(app, p, item);
          if (risks.stream().anyMatch(Swap.Effect::stops)) return p.title + " · blockiert";
          if (!risks.isEmpty()) return p.title + " · prüfen";
          if (worn == null) return p.title + (app.own().isBare(p) ? " · leer" : " · unbekannt");
          var deltas = changes(item, p);
          return p.title + " · " + (deltas.isEmpty() ? "Werte gleich" : deltas.getFirst().text());
        }).collect(Collectors.joining(" / "));
        board.card(new Board.Card(base.place(), item.name(), note, "", "", Theme.GOLD), false, () -> {
          copied = new Copied(Copied.Kind.ITEM, text);
          target = pinned.get(text);
          isAgain = false;
          more = expanded = false;
          window.show(GuideWindow.Tab.HERO, GuideWindow.ITEM);
        });
      }
      board.link("Funde aus Liste entfernen", window.then(pinned::clear));
    }
    if (!last.isEmpty() && !pinned.containsKey(new Item(last).text())) {
      board.gap(5);
      board.card(new Board.Card("", "Zuletzt gezeigt", new Item(last).name(), "", "", Theme.GOLD), false, window::showLastItem);
      board.gap(5);
    }
  }

  private void forCopy(Runnable action) {
    int before = characterChanges;
    app.tick();
    if (before != app.session().characterChanges() || !app.settings().mayReadItems() || app.session().roster().unknown() != null) return;
    window.forHero(action);
  }

  private void pin(Item item, Place slot) {
    if (!app.settings().mayReadItems() || item.isIgnored()) return;
    String text = item.text();
    boolean saved = pinned.containsKey(text);
    if (!saved && pinned.size() >= 3) {
      board.part("Drei Funde gemerkt", "Entferne zuerst einen Fund in der Ausrüstungsübersicht.");
      return;
    }
    board.link(saved ? "Aus Merkliste entfernen" : "Für diese Sitzung merken", () -> forCopy(window.then(() -> {
      if (app.hero() != owner || !app.settings().mayReadItems()) return;
      if (saved) pinned.remove(text);
      else if (!pinned.containsKey(text) && pinned.size() < 3) pinned.putFirst(text, slot);
    })));
  }

  ItemPage(App app, Board board, GuideWindow window) {
    this.app = app;
    this.board = board;
    this.window = window;
  }

  void set(Copied copied) {
    checkOwner();
    boolean isItem = copied.kind() == Copied.Kind.ITEM;
    isAgain = isItem && copied.text().equals(last);
    if (isItem) {
      last = Item.isForeign(copied.text()) ? "" : copied.text();
      if (!isAgain) lastTarget = last.isEmpty() ? null : pinned.get(new Item(last).text());
    }
    target = lastTarget;
    this.copied = copied;
    more = expanded = false;
  }

  /** Zeigt den letzten Gegenstand noch einmal, auch wenn danach etwas anderes in der Zwischenablage lag. Gelesen wird dafür nichts. */
  void showLast() {
    if (!last.isEmpty()) copied = new Copied(Copied.Kind.ITEM, last);
    target = lastTarget;
    more = expanded = false;
    isAgain = false;
  }

  record Comparison(Item item, List<Place> slots, WeaponViews.Row row, boolean latest) {}

  Comparison comparison() {
    checkOwner();
    String text = copied.kind() == Copied.Kind.ITEM ? copied.text() : last;
    if (text.isEmpty() || Item.isForeign(text)) return null;
    var item = new Item(text);
    var base = app.gearCheck().bases().of(item);
    if (base == null || item.isUnidentified() || item.isIgnored()) return null;
    var slots = places(base);
    var views = WeaponViews.of(app, item, base, slots, target);
    boolean latest = !last.isEmpty() && new Item(last).text().equals(item.text());
    return new Comparison(item, slots, views == null ? null : views.selected(), latest);
  }

  private void select(Item item, Place slot) {
    target = slot;
    more = expanded = false;
    if (!last.isEmpty() && item.text().equals(new Item(last).text())) lastTarget = slot;
    if (pinned.containsKey(item.text())) pinned.put(item.text(), slot);
  }

  private void selector(Item item, WeaponViews views) {
    board.gap(5);
    board.text("Waffensätze vergleichen", 13, true, Theme.TEXT);
    board.gap(5);
    var tiles = new ArrayList<Board.Tile>();
    for (var row : views.rows()) {
      String label = row.title();
      if (row.slot().isWeapon() && views.rows().stream().anyMatch(r -> r.slot() == row.slot().otherHand())) label += " · Haupthand";
      var color = row.upgrade() ? Theme.GOOD : row.gain() < 0 ? Theme.WARN : row.available() ? Theme.TEXT : Theme.SOFT;
      String note = row.summary();
      if (row == views.tip()) note += " · DPS-Tipp";
      else if (row.slot().mainHand() == views.primary() && !app.advice().weaponChoice().skill().isEmpty()) note += " · Hauptskill";
      tiles.add(new Board.Tile(row.slot().icon, label, note, color, row == views.selected(),
          row.available() ? window.then(() -> select(item, row.slot())) : null));
    }
    boolean pairs = views.rows().stream().map(r -> r.slot().mainHand()).distinct().count() < tiles.size();
    if (pairs) {
      for (int i = 0; i < tiles.size();) {
        int end = i + 1;
        if (end < tiles.size() && views.rows().get(i).slot().otherHand() == views.rows().get(end).slot()) end++;
        board.tiles(tiles.subList(i, end), 2);
        i = end;
      }
    } else board.tiles(tiles, 3);
    var row = views.selected();
    String where = row.title();
    board.part(where, row.worn() == null ? app.own().isBare(row.slot()) ? "Platz frei" : "Dieser Platz ist noch unbekannt." : "Getragen · " + row.worn().name());
    if (row.skill() == null) board.fact("pruefen", app.advice().weaponChoice().skill() + " ist hier deaktiviert. Für diesen Satz ist kein eigener berechenbarer Angriff eingelesen.", Theme.SOFT);
    else if (!row.skill().focus.equals(app.advice().weaponChoice().skill()))
      board.fact("skill-gem", "Hier gilt " + row.skill().focus + ". Dein Hauptskill " + app.advice().weaponChoice().skill() + " ist in diesem Satz deaktiviert.", Theme.TEXT);
  }

  void build() {
    board.gap(5);
    String kept = app.own().knowsAnyPiece() ? " Deine gemerkte Ausrüstung bleibt unverändert." : "";
    if (copied.kind() == Copied.Kind.ITEM && (app.session().roster().isWaiting() || app.session().roster().unknown() != null)) {
      board.notice("Der Vergleich wartet, bis deine Figur feststeht." + kept, Theme.WARN, List.of());
      return;
    }
    if (copied.kind() == Copied.Kind.LOCKED) {
      board.notice("Zugriff gerade nicht möglich. Drück im Spiel noch einmal " + app.keys().name("gegenstand") + "." + kept, Theme.WARN, List.of());
      return;
    }
    if (copied.kind() != Copied.Kind.ITEM) {
      board.notice("Kein Gegenstand erkannt. " + app.keys().howTo() + kept, Theme.WARN, List.of());
      return;
    }
    if (Item.isForeign(copied.text())) {
      board.notice("Der Gegenstand ist nicht auf Englisch. Vadem versteht Gegenstände nur in der englischen Fassung des Spiels." + kept, Theme.WARN, List.of());
      return;
    }
    var item = new Item(copied.text());
    var base = app.gearCheck().bases().of(item);
    if (base != null) state(item, base);
    if (isAgain) board.text("Noch dasselbe Teil wie eben. Für ein anderes im Spiel wieder Strg+C drücken.", 12.5, false, Theme.SOFT);
    board.gap(3);
    if (base == null) thing(item);
    else piece(item, base);
    board.endPanel();
    window.askWhoPlays();
  }

  /** Erkannt heißt nicht gespeichert. Das steht deshalb über allem anderen, bis der Spieler auf „Trage ich“ klickt. */
  private void state(Item item, Bases.Base base) {
    var places = places(base);
    boolean isWorn = places.stream().map(app.own()::worn).anyMatch(w -> w != null && w.text().equals(item.text()));
    boolean isKnown = places.stream().map(app.own()::worn).anyMatch(w -> w != null && w.isSamePiece(item));
    String kind = places.isEmpty() ? base.name() : places.size() > 1 ? places.getFirst().title.replaceFirst(" links$", "") : places.getFirst().title;
    board.text(kind + " erkannt, " + (item.isUnidentified() ? "noch nicht identifiziert" : isWorn ? "schon gemerkt" : isKnown ? "gemerkt, inzwischen aber verändert" : "noch nicht gespeichert"), 13, true, isWorn ? Theme.GOOD : Theme.GOLD);
  }

  /** 0, solange Vadem es nicht kennt. Aus dem Gebiet lässt es sich nicht ablesen. */
  private int level() {
    return app.own().level();
  }

  /** Ein Ausrüstungsteil: Urteil, Vergleich mit dem getragenen und die Frage, ob es jetzt getragen wird. */
  private void piece(Item item, Bases.Base base) {
    var slots = places(base);
    var views = WeaponViews.of(app, item, base, slots, target);
    var row = views == null ? null : views.selected();
    var places = row == null ? slots : List.of(row.slot());
    boolean other = row == null ? !isOwnKind(base) : base.place().equals("waffe") && row.worn() != null && !kindAt(row.slot()).equals(base.kind());
    boolean usable = row == null ? !other || app.advice().weaponChoice().weapon(app.own()) == null
        : !other && row.skill() != null && row.compatible();
    var result = app.gearCheck().check(item, base, level(), usable);
    var effects = item.isUnidentified() || item.isIgnored() ? Map.<GearCheck.Place, List<Swap.Effect>>of() : effects(item, places);
    // Nur ein bekannter Platz ohne offene Tauschfolge kann die Empfehlung tragen.
    var choices = places.stream().filter(p -> canWear(p, item)).toList();
    boolean stops = choices.isEmpty() || !effects.isEmpty() && choices.stream().noneMatch(p -> isSafe(p, effects.get(p), item));
    // Kostet es etwas in der anderen Hand, ist ein grüner Haken zu viel versprochen.
    boolean costs = places.size() == 1 && (app.own().displaced(places.getFirst(), item) != null || mayCostHand(item, places.getFirst()));
    var verdict = result.verdict() == GearCheck.Verdict.GOOD && (costs || stops || item.isIgnored() || row != null && !row.upgrade()) ? GearCheck.Verdict.CHECK : result.verdict();
    board.card(new Board.Card(base.place(), item.name(), result.summary(), "", HeroTab.sign(verdict), HeroTab.color(verdict)), true, null);
    if (views != null && !item.isUnidentified()) selector(item, views);
    if (item.isIgnored()) board.fact("schlecht", "Du trägst es, aber es wirkt gerade nicht. " + (item.lacks().isEmpty() ? "Eine Anforderung ist nicht erfüllt." : "Es fehlt: " + String.join(", ", item.lacks().stream().map(l -> l.equals("Level") ? l : Swap.attribute(l)).toList()) + "."), Theme.WARN);
    effects(effects, item);
    if (other) otherKind(base, row == null ? ownKind() : kindAt(row.slot()));
    if (places.size() == 1) otherHand(item, places.getFirst());
    if (!item.isUnidentified()) for (var place : places) compare(item, place, places.size() > 1, usable, row);
    // Was schon im Vergleich steht, kommt nicht noch einmal. Darunter bleibt, was der Vergleich nicht sagt.
    var told = item.isUnidentified() ? Set.<String>of() : places.stream().flatMap(p -> changes(item, p).stream()).map(GearCheck.Change::icon).collect(Collectors.toSet());
    boolean isCompared = !told.isEmpty();
    for (var finding : result.findings()) {
      boolean isGood = finding.verdict() == GearCheck.Verdict.GOOD;
      if (isCompared && isGood && (told.contains(finding.icon()) || finding.icon().equals("ruestung"))) continue;
      if (finding.text().equals(GearCheck.tooLow(item)) || finding.text().equalsIgnoreCase(result.summary() + ".")) continue;
      board.fact(finding.icon(), finding.text(), finding.verdict() == GearCheck.Verdict.BAD ? Theme.WARN : Theme.TEXT);
    }
    needs(item, places);
    if (item.isUnidentified()) return;
    if (!item.isIgnored() && !app.own().skills().isEmpty() && !places.isEmpty()) board.link("Skill-Schaden vergleichen", () -> window.show(GuideWindow.Tab.HERO, BuildPage.DAMAGE));
    if (window.isAsking()) return;
    board.gap(5);
    if (!places.isEmpty()) window.more(Advice.pageFor(places.getFirst().icon));
    board.gap(6);
    var buttons = new ArrayList<Board.Button>();
    if (!places.isEmpty() && choices.isEmpty()) {
      board.fact("pruefen", "Prüfe die zusammengehörigen Plätze unter „Mehrere Teile erfassen“.", Theme.WARN);
      board.link("Mehrere Teile erfassen", window::startCapture);
    }
    for (var place : choices)
      buttons.add(new Board.Button(row != null ? "Trage ich · " + row.title() + (place.isWeapon() ? " · Haupthand" : "") : places.size() == 1 ? "Trage ich" : "Trage ich, " + button(place), Board.Look.MAIN, () -> forCopy(() -> {
        if (!canWear(place, item) || !app.own().wear(place, item)) {
          app.refresh();
          return;
        }
        window.leave(GuideWindow.Tab.HERO, "teile");
        app.messages().done(place.title + ": " + item.name() + ". Für " + (app.hero().name().isEmpty() ? "diese Figur" : app.hero().name()) + " als getragen gemerkt.");
        app.refresh();
      })));
    if (!buttons.isEmpty()) board.buttons(buttons);
    if (!places.isEmpty()) pin(item, row == null ? null : row.slot());
  }

  private boolean canWear(Place p, Item item) {
    if (p == Place.BELT || Place.CHARMS.contains(p)) return app.own().plan(Map.of(p, item)).conflicts().isEmpty();
    if (!p.isOffhand()) return true;
    var weapon = app.own().worn(p.otherHand());
    var passives = app.progress().passives();
    return app.gearCheck().fits(weapon, item, passives) || app.gearCheck().fits(null, item, passives);
  }

  private List<Place> places(Bases.Base base) {
    var hands = WeaponViews.slots(app, base);
    if (!hands.isEmpty()) return hands;
    var out = new ArrayList<>(GearCheck.places(base));
    if (base.place().equals("charm")) {
      int count = app.own().charmLimit();
      for (var p : Place.CHARMS) if (p != Place.CHARM && (Place.CHARMS.indexOf(p) < count || app.own().worn(p) != null)) out.add(p);
    } else if (base.place().equals("ring") && (app.own().worn(Place.RING3) != null || app.own().isBare(Place.RING3))) out.add(Place.RING3);
    return out;
  }

  /** Die Art der Waffe an diesem Platz, leer, wenn dort keine bekannt ist. */
  private String kindAt(GearCheck.Place place) {
    var item = app.own().worn(place);
    var base = item == null ? null : app.gearCheck().bases().of(item);
    return base == null ? "" : base.kind();
  }

  private static String button(GearCheck.Place place) {
    return switch (place) {
      case WEAPON -> "erste Hand";
      case OFFHAND -> "zweite Hand";
      case CHARM, CHARM2, CHARM3, CHARM4, CHARM5, CHARM6 -> "Platz " + (Place.CHARMS.indexOf(place) + 1);
      default -> place.title.toLowerCase().replace("ring ", "");
    };
  }

  /** Was der Tausch an jedem Platz auslöst, an den das Teil passt. Leer, wenn der Charakter es schon trägt. */
  private Map<GearCheck.Place, List<Swap.Effect>> effects(Item item, List<GearCheck.Place> places) {
    var out = new LinkedHashMap<GearCheck.Place, List<Swap.Effect>>();
    for (var place : places) {
      var worn = app.own().worn(place);
      if (worn == null || !worn.text().equals(item.text())) out.put(place, Swap.of(app, place, item));
    }
    return out.size() < places.size() ? Map.of() : out;
  }

  /** Weiß Vadem, was dort steckt, und fällt durch den Tausch nichts aus? */
  private boolean isSafe(GearCheck.Place place, List<Swap.Effect> effects, Item item) {
    if (!effects.isEmpty() || item.rarity().equals("Unique") || item.isUnidentified()) return false;
    var old = app.own().worn(place);
    if (old == null) return app.own().isBare(place);
    if (old.isIgnored() || old.isUnidentified() || old.rarity().equals("Unique")) return false;
    if (!Place.RINGS.contains(place)) return true;
    var changes = GearCheck.compare(old, item);
    return !changes.isEmpty() && changes.stream().allMatch(GearCheck.Change::better) && GearCheck.open(List.of(old), item, false).isEmpty();
  }

  /** Was überall gilt, steht einmal da. Was nur an einem Platz ausfällt, nennt diesen Platz, und davor steht der andere, wenn es dort gut geht. */
  private void effects(Map<GearCheck.Place, List<Swap.Effect>> all, Item item) {
    if (all.isEmpty()) return;
    var common = all.values().stream().min(Comparator.comparingInt(List::size)).get().stream().filter(e -> all.values().stream().allMatch(l -> l.contains(e))).toList();
    for (var effect : common) fact(effect, effect.text());
    var safe = all.keySet().stream().filter(p -> canWear(p, item) && isSafe(p, all.get(p), item)).toList();
    String instead = safe.size() == 1 ? app.own().isBare(safe.getFirst()) ? safe.getFirst().title + " ist frei. " : safe.getFirst().title + " tauschen. " : "";
    boolean longList = all.values().stream().anyMatch(list -> list.size() - common.size() > 3);
    if (!instead.isEmpty() && all.values().stream().anyMatch(list -> !list.isEmpty())) {
      board.fact("gut", instead.strip(), Theme.GOOD);
    }
    for (var place : all.keySet()) for (var effect : all.get(place)) if (!common.contains(effect)) {
      if (longList && !expanded && !effect.stops()) continue;
      fact(effect, place.title + ": " + (safe.size() == 1 ? effect.what() : effect.text()));
    }
    if (longList && all.values().stream().flatMap(List::stream).anyMatch(e -> !common.contains(e) && !e.stops()))
      board.link(expanded ? "Weniger anzeigen" : "Weitere Folgen und Alternativen", window.then(() -> expanded = !expanded));
  }

  private void fact(Swap.Effect effect, String text) {
    board.fact(effect.icon(), text, effect.stops() ? Theme.WARN : Theme.TEXT);
  }

  // ---------- Waffenart und Anforderungen ----------

  /** Die Waffenart, die zum Charakter passt: die getragene, sonst die aus dem Build oder die übliche der Klasse. Leer, wenn nichts davon bekannt ist. */
  private String ownKind() {
    var worn = app.advice().weaponChoice().weapon(app.own());
    var base = worn == null ? null : app.gearCheck().bases().of(worn);
    return base != null ? base.kind() : app.advice().weaponKind();
  }

  private boolean isOwnKind(Bases.Base base) {
    return base.kind().isEmpty() || Stream.of(GearCheck.Place.values()).anyMatch(p -> kindAt(p).equals(base.kind())) || ownKind().isEmpty() || base.kind().equals(ownKind());
  }

  /** Mehr Schaden heißt bei einer fremden Waffe noch nicht, dass sie besser ist. Das steht deshalb zuerst da. */
  private void otherKind(Bases.Base base, String current) {
    boolean worn = app.advice().weaponChoice().weapon(app.own()) != null;
    board.part("", "Andere Waffenart: " + base.kind() + (current.isEmpty() ? "." : worn ? " statt " + current + "." : ". Zu deinem Charakter passt sonst " + current + ".")
        + " Ob deine Skills damit gehen, zeigt das Skillfenster.");
    if (more) board.part("Warum", "Viele Angriffe gehen nur mit ihrer eigenen Waffenart. Angriffe rechnen mit dem Schaden der Waffe. Zauber bringen ihren eigenen Schaden mit, für sie zählen „+ Level aller Skills“ und mehr Zauberschaden.");
    board.link(more ? "Weniger" : "Mehr dazu", window.then(() -> more = !more));
  }

  /** Stärke, Geschick und Intelligenz stehen nicht im Log. */
  private void needs(Item item, List<Place> places) {
    if (item.needs().isEmpty()) return;
    var parts = new ArrayList<String>();
    if (item.level() > 0) parts.add("Level " + item.level() + (level() > 0 && item.level() > level() ? " (du bist " + level() + ")" : ""));
    item.needs().forEach((name, amount) -> parts.add(amount + switch (name) {
      case "Str" -> " Stärke (Str)";
      case "Dex" -> " Geschick (Dex)";
      default -> " Intelligenz (Int)";
    }));
    int last = parts.size() - 1;
    board.fact("attribute", "Braucht " + (last == 0 ? parts.getFirst() : String.join(", ", parts.subList(0, last)) + " und " + parts.get(last)) + ". " + enough(item, places), Theme.TEXT);
  }

  /** Beim Einlesen aus Path of Building erfährt Vadem auch, wie viel Stärke, Geschick und Intelligenz es waren. */
  private String enough(Item item, List<Place> places) {
    var own = app.own();
    if (!item.lacks().isEmpty()) return "";
    if (places.stream().anyMatch(p -> !own.applies(p))) return "Prüfe deine Attribute mit C im gewählten Waffensatz.";
    if (item.needs().keySet().stream().anyMatch(n -> own.now(n) == null || own.isContradictory(n) || own.now(n) < item.needs().get(n))) return "Deine Werte zeigt Taste C.";
    // Kommt etwas davon aus dem Teil, das dafür weicht, sind es nach dem Tausch weniger.
    boolean changes = places.stream().map(own::worn).anyMatch(w -> w != null && !w.isSamePiece(item) && item.needs().keySet().stream().anyMatch(n -> w.attribute(n) > 0));
    return (changes ? "Vor dem Tausch hast du " : "Du hast ") + (own.isExact() ? "" : "etwa ") + item.needs().keySet().stream().map(n -> own.now(n) + " " + Swap.attribute(n)).collect(Collectors.joining(" und ")) + ".";
  }

  // ---------- Vergleich ----------

  /** Bei Waffen zählt, was in beiden Händen steckt: Eine große Keule kostet auch den Schild. */
  private void compare(Item item, GearCheck.Place place, boolean twice, boolean usable, WeaponViews.Row row) {
    var now = app.own().worn(place);
    if (now == null) return;
    var lost = app.own().displaced(place, item);
    String where = twice ? " (" + place.title + ")" : "";
    if (now.isSamePiece(item)) {
      board.part("", "Das trägst du gerade" + where + (now.text().equals(item.text()) ? "." : ". Gemerkt ist noch der alte Stand, „Trage ich“ holt ihn nach."));
      if (now.text().equals(item.text())) return;
    }
    board.gap(3);
    var changes = changes(item, place);
    long better = changes.stream().filter(GearCheck.Change::better).count();
    boolean stops = Swap.of(app, place, item).stream().anyMatch(Swap.Effect::stops);
    String mine = lost == null ? "dein jetziges Teil" + where : "beides zusammen";
    var open = GearCheck.open(lost == null ? List.of(now) : List.of(now, lost), item, place.icon.endsWith("flask"));
    if (row == null || changes.isEmpty()) board.part("", changes.isEmpty() ? open.isEmpty() ? "Genauso gut wie " + mine + "." : "In den verglichenen Werten kein Unterschied zu " + (lost == null ? "deinem jetzigen Teil" + where : "beidem zusammen") + "." : !usable ? "Die Werte gegen " + mine + ":"
        : better == changes.size() ? (stops ? "Bessere Werte als " : "Besser als ") + mine + ":" : better == 0 ? "Schlechter als " + mine + ":" : "Teils besser, teils schlechter als " + mine + ":");
    String decision = decision(now, item, lost, usable, place, changes, !open.isEmpty());
    if (row != null && row.upgrade()) decision = "Teste „" + item.name() + "“ in " + row.title() + ". Prüfe mit G denselben Angriff vor und nach dem Wechsel.";
    else if (row != null && row.delta() != null && row.gain() > 0 && row.delta().after().result() < row.delta().before().result())
      decision = "Mehr Waffen-DPS, aber weniger Schaden pro Treffer. Prüfe mit G, ob das höhere Tempo deinem Angriff hilft.";
    else if (row != null && row.skill() == null && !stops && lost == null) decision = "";
    if (!decision.isEmpty()) board.part("Entscheidung" + where, decision);
    if (usable && (!changes.isEmpty() || row != null && row.delta() != null)) {
      var analysis = row == null ? new BuildAnalysis(app) : row.skill();
      if (analysis != null && !analysis.focus.isEmpty()) {
        var delta = row == null ? analysis.swap(app, place, item) : row.delta();
        if (delta != null) {
          board.gap(6);
          board.text(analysis.focus + " · Stufe " + analysis.level + " · " + BuildAnalysis.set(delta.hand()), 13, true, Theme.GOLD);
          board.gap(5);
          BuildPage.bars(board, "Getragen", "Fund", delta.before().result(), delta.after().result(), "pro Treffer");
          board.text("Teilrechnung ohne Tempo, Nachladen und weitere Boni. Keine Gesamt-DPS.", 12.5, false, Theme.SOFT);
        }
      }
    }
    for (var change : changes) board.fact(change.icon(), change.text(), change.better() ? Theme.GOOD : Theme.WARN);
    for (int i = 0; i < open.size(); i++) board.part(i == 0 ? "Offen" : " ", open.get(i));
  }

  /** Der erste relevante Zielkonflikt vor der Liste aller Unterschiede. Kein Summenwert über ungleiche Einheiten. */
  private String decision(Item now, Item next, Item lost, boolean usable, GearCheck.Place place, List<GearCheck.Change> changes, boolean unknown) {
    var effects = Swap.of(app, place, next);
    if (next.isIgnored() || effects.stream().anyMatch(Swap.Effect::stops))
      return "Noch nicht wechseln. Kläre zuerst die fehlende Voraussetzung.";
    if (!effects.isEmpty() && effects.stream().anyMatch(e -> e.icon().equals("attribute") || e.icon().equals("spirit") || e.icon().equals("pruefen")))
      return "Prüfe mit C deine Werte und mit G die aktiven Skills, bevor du wechselst.";
    if (now.isIgnored() || now.isUnidentified()) return "Prüfe zuerst, welche Werte des getragenen Teils wirklich zählen.";
    if (lost != null) return "Der Wechsel kostet auch " + lost.name() + ". Vergleiche beide Plätze zusammen.";
    if (!usable || effects.stream().anyMatch(e -> e.icon().equals("skill-gem")))
      return "Prüfe zuerst den Waffensatz deines Hauptskills. Der angezeigte Waffenschaden allein reicht hier nicht.";
    if (now.rarity().equals("Unique") || next.rarity().equals("Unique"))
      return "Prüfe den besonderen Effekt im Build, bevor du wechselst. Er ist in den Zahlen nicht vollständig enthalten.";
    var boss = app.route().nearBoss();
    for (var element : GearCheck.ELEMENTS) {
      int loss = now.resistance(element[0]) - next.resistance(element[0]);
      if (boss != null && boss.get("check").contains(element[1]) && loss > 0)
        return "Du verlierst " + loss + " Punkte " + element[1] + "-Resistenz. Prüfe vor dem Boss, ob ein anderes Teil das ausgleicht.";
    }
    if (next.armour() > now.armour() && next.life() < now.life())
      return "Mehr Rüstung, aber " + (now.life() - next.life()) + " Leben weniger. Bei Elementartreffern hilft dir das Leben. Behalte das alte Teil, bis du den Verlust ausgleichst.";
    if (place.isWeapon() && next.damage() > now.damage() && now.damage() > 0 && !unknown
        && effects.isEmpty() && !changes.isEmpty() && changes.stream().allMatch(GearCheck.Change::better))
      return "Teste den Fund statt „" + now.name() + "“. Vergleiche mit G vor und nach dem Wechsel denselben Angriff. Bestätige erst danach mit „Trage ich“.";
    if (effects.isEmpty() && !unknown && !changes.isEmpty()) {
      if (changes.stream().allMatch(GearCheck.Change::better)) return "Der Fund verbessert die geprüften Werte. Nach dem Anlegen mit „Trage ich“ bestätigen.";
      if (changes.stream().noneMatch(GearCheck.Change::better)) return "Behalte dein jetziges Teil. Kein geprüfter Wert steigt.";
    }
    if (place.isWeapon() && now.damage() > 0 && next.damage() > 0 && next.damage() != now.damage())
      return "Vergleiche mit G denselben Angriff vor und nach dem Wechsel. Waffen-DPS zählen weder die Support Gems noch die Zeit für das Nachladen.";
    if (unknown) return "Prüfe vor dem Wechsel die offenen Eigenschaften unten.";
    return "";
  }

  /** Was sich mit diesem Teil ändert, leer, solange Vadem das getragene nicht kennt. */
  private List<GearCheck.Change> changes(Item item, GearCheck.Place place) {
    var now = app.own().worn(place);
    if (now == null || now.text().equals(item.text())) return List.of();
    var lost = app.own().displaced(place, item);
    return GearCheck.compare(lost == null ? List.of(now) : List.of(now, lost), item);
  }

  /** Was der Wechsel in der anderen Hand kostet. Das steht vor den Vorteilen, denn sonst merkt man es erst im Kampf. */
  private void otherHand(Item item, GearCheck.Place place) {
    var now = app.own().worn(place);
    var lost = app.own().displaced(place, item);
    if (lost != null) loss(lost);
    else if (place.isWeapon() && now != null && !now.text().equals(item.text())) hands(place, now, item);
    else if (now == null && mayCostHand(item, place))
      board.fact("pruefen", (isBow(item) ? "In die zweite Hand passt daneben nur ein Quiver." : "Dafür brauchst du beide Hände.") + " Trägst du dort gerade etwas anderes, zum Beispiel einen Schild, fällt es weg. Vadem kennt deine zweite Hand noch nicht.", Theme.WARN);
  }

  /** Passt neben dieser Waffe nicht mehr, was vorher in der zweiten Hand stecken konnte, und weiß Vadem nicht, was das ist? */
  private boolean mayCostHand(Item item, GearCheck.Place place) {
    var own = app.own();
    var now = own.worn(place);
    if (!place.isWeapon() || own.worn(place.otherHand()) != null || own.isBare(place.otherHand())) return false;
    return now == null ? !own.leavesHandFree(item) || isBow(item) : own.leavesHandFree(now) && (!own.leavesHandFree(item) || isBow(now) != isBow(item));
  }

  private boolean isBow(Item item) {
    var base = app.gearCheck().bases().of(item);
    return base != null && base.kind().equals("Bow");
  }

  /** Was aus der anderen Hand wegfällt, mit Namen und Werten. */
  private void loss(Item lost) {
    var base = app.gearCheck().bases().of(lost);
    String what = base == null ? "Dein Teil" : base.group().startsWith("Shield") ? "Dein Schild" : base.kind().isEmpty() ? "Dein " + base.group() : "Deine Waffe";
    String gives = GearCheck.gives(lost);
    board.fact("schlecht", what + " fällt weg: " + lost.name() + "." + (gives.isEmpty() ? "" : " Damit verlierst du " + gives + "."), Theme.WARN);
  }

  /** Vadem weiß nicht, was in der zweiten Hand steckt: Dann bleibt dieser Verlust offen und steht auch so da. */
  private void hands(Place place, Item now, Item next) {
    if (app.gearCheck().bases().of(now) == null) return;
    boolean before = app.own().leavesHandFree(now);
    boolean after = app.own().leavesHandFree(next);
    boolean bow = isBow(now);
    boolean bowNext = isBow(next);
    if (mayCostHand(next, place))
      board.fact("pruefen", (bow ? "Was du mit dem Quiver verlierst, " : (after ? "" : "Dafür brauchst du beide Hände. ") + "Was du mit der zweiten Hand verlierst, zum Beispiel mit einem Schild, ") + "ist noch offen. Zeig Vadem auch dieses Teil.", Theme.WARN);
    else if (!before && after) board.fact("zweithand", bowNext ? "In die zweite Hand passt dann ein Quiver." : "Danach hast du eine Hand frei, zum Beispiel für einen Schild.", Theme.TEXT);
  }

  /** Währung, Gems und alles andere. */
  private void thing(Item item) {
    boolean gem = item.rarity().equals("Gem");
    var thing = app.gearCheck().bases().thing(item);
    board.card(new Board.Card(thing != null ? thing.icon() : gem ? "skill-gem" : "questgegenstand", item.name(), "", "", "", Theme.GOLD), true, null);
    if (thing == null && !gem && item.isWearable()) {
      board.part("", "Diesen Grundtyp kennt Vadem noch nicht. Vergleichen und merken geht deshalb nicht.");
      return;
    }
    if (thing == null) {
      board.part("", gem ? "Ein fertiger Skill oder Support. Zieh ihn im Skillfenster in einen Platz." : "Dazu gibt es hier noch keine Erklärung.");
      if (!item.description().isEmpty()) board.part("Im Spiel", item.description());
      return;
    }
    if (app.route().isEndgame() && thing.name().equals("Waystone")) {
      waystone(item);
      return;
    }
    board.part("", thing.does());
    board.part("Benutzen", app.route().isEndgame() && !thing.maps().isEmpty() ? thing.maps() : thing.now());
    board.part("Nicht", thing.never());
    if (thing.name().equals("Uncut Skill Gem")) skillAdvice(item.gemLevel());
  }

  /** Im Endgame ist ein Waystone die nächste Karte: wie schwer sie wird, wie oft man sterben darf und ob er für die Hauptquest reicht. */
  private void waystone(Item item) {
    int tier = item.tier();
    if (tier == 0) board.part("", "Öffnet eine Karte und ist danach weg. Je höher die Stufe, desto schwerer die Karte und desto besser die Beute.");
    else {
      int area = Atlas.level(tier);
      int behind = area - level();
      int fits = level() + Advice.LEVELS_FINE - Atlas.level(0);
      board.part("", "Öffnet eine Karte der Stufe " + tier + ", das ist Gebietslevel " + area + ". Danach ist er weg.");
      if (level() == 0) board.fact("pruefen", "Gut machbar sind Karten bis drei Gebietslevel über deinem eigenen. Deins zeigt Taste C.", Theme.TEXT);
      else if (behind > Advice.LEVELS_FINE) board.fact("unique", "Das sind " + behind + " Level über dir. Gut machbar sind bis zu drei, für dich also " + (fits > 1 ? "höchstens Stufe " + fits : "Stufe 1") + ".", Theme.WARN);
      else board.fact("gut", "Für dein Level gut machbar.", Theme.TEXT);
    }
    if (item.isUnidentified()) board.fact("pruefen", "Nicht identifiziert. So nimmt ihn das Map Device nicht.", Theme.WARN);
    perils(item);
    int revives = item.revives();
    if (revives == 0) board.part("Versuche", "Nur einer. Beim ersten Tod ist die Karte verloren.");
    else if (revives > 0) board.part("Versuche", "Du kannst dich dort " + revives + "-mal wiederbeleben. Beim Tod danach ist die Karte verloren.");
    board.part("Ausnahme", "Immer nur ein Versuch, egal was hier steht: " + String.join(", ", app.guide().atlas().singleTries()) + ".");
    var next = app.route().nextMap();
    if (next == null) return;
    int needed = Route.neededTier(next);
    String quest = "„" + next.title() + "“";
    if (needed == 0) board.part("Quest", "Für " + quest + " reicht jede Stufe.");
    else if (tier >= needed) board.part("Quest", "Reicht für " + quest + ". Dafür brauchst du Stufe " + needed + " oder mehr." + advice(item, ""));
    else if (tier > 0) board.part("Quest", "Für " + quest + " brauchst du Stufe " + needed + " oder mehr." + advice(item, " Spiel diesen auf dem Weg dorthin."));
  }

  /** Der Rat muss zu dem passen, was oben über den Stein steht. otherwise gilt nur, wenn nichts dagegen spricht. */
  private String advice(Item item, String otherwise) {
    int area = Atlas.level(item.tier());
    if (level() > 0 && area - level() > Advice.LEVELS_FINE) return " Heb diesen Stein auf, bis du Level " + (area - Advice.LEVELS_FINE) + " bist.";
    if (item.isUnidentified()) return " Identifizier ihn zuerst.";
    return level() == 0 || app.perils().of(item).stream().anyMatch(Perils.Peril::isDeadly) || !app.perils().unknown(item).isEmpty() ? "" : otherwise;
  }

  /** Woran man in dieser Karte stirbt, steht einzeln da. Was sie nur mühsamer macht, passt in eine Zeile. */
  private void perils(Item item) {
    var all = app.perils().of(item);
    for (var peril : all) if (peril.isDeadly()) board.fact("unique", peril.text() + own(peril), Theme.WARN);
    var rest = all.stream().filter(p -> !p.isDeadly()).toList();
    if (!rest.isEmpty()) board.part("Schwerer", String.join(", ", rest.stream().map(Perils.Peril::text).toList()) + "." + rest.stream().map(this::own).filter(t -> !t.isEmpty()).collect(Collectors.joining()));
    var unknown = app.perils().unknown(item);
    if (!unknown.isEmpty()) board.part("Außerdem", String.join(", ", unknown) + ".");
    if (all.isEmpty() && unknown.isEmpty() && !item.isUnidentified()) board.part("Zeilen", "Keine macht diese Karte gefährlicher.");
  }

  /** Reicht die eigene Resistenz dagegen nicht, steht es dabei. */
  private String own(Perils.Peril peril) {
    if (peril.element().isEmpty() || !app.advice().knowsResistances()) return "";
    for (String[] element : GearCheck.ELEMENTS) if (element[0].equals(peril.element())) {
      int value = app.advice().resistance(element);
      if (value < (element[0].equals("Chaos") ? 0 : Advice.MOST_RESISTANCE)) return " Deine " + element[1] + "-Resistenz liegt nur bei etwa " + value + " %.";
    }
    return "";
  }

  /** Welche Skills der Build gerade vorsieht. Auf die gehört ein gutes Gem zuerst. */
  private void skillAdvice(int gemLevel) {
    var build = app.build();
    if (gemLevel > 0) board.part("Level", "Dieses geht bis Level " + gemLevel + ". Es lohnt sich für Skills, die darunter liegen.");
    if (build == null || level() == 0) return;
    String planned = build.skills().stream().filter(s -> s.isFor(level())).map(s -> app.gems().name(s.id())).distinct().collect(Collectors.joining(", "));
    if (!planned.isEmpty()) board.part("Dein Build", "In dieser Reihenfolge: " + planned + ".");
  }
}
