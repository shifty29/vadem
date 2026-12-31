package vadem;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import vadem.GearCheck.Place;

/** Die Auswahl gilt für die nächste Kopie. Ein schon zugeordnetes Teil wechselt seinen Platz nie von selbst. */
final class GearCapture {
  private final App app;
  private final Hero owner;
  private final int characterChanges;
  private final Map<Place, Item> pending = new EnumMap<>(Place.class);
  private String message = "";
  private int set = 1;
  private boolean second;
  private Place ring = Place.RING;
  private Place charm = Place.CHARM;
  private boolean empty;
  private boolean warning;
  private Runnable confirm;

  GearCapture(App app) {
    this.app = app;
    owner = app.hero();
    characterChanges = app.session().characterChanges();
  }

  boolean valid() {
    return app.settings().mayReadItems() && owner == app.hero() && characterChanges == app.session().characterChanges()
        && app.canAssignCopy() && !app.session().roster().isOpen();
  }

  void add(Copied copied) {
    if (!valid()) return;
    confirm = null;
    warning = true;
    if (copied.kind() != Copied.Kind.ITEM || Item.isForeign(copied.text())) {
      message = "Kopiere ein getragenes Teil mit englischem Gegenstandstext.";
      return;
    }
    var item = new Item(copied.text());
    var base = app.gearCheck().bases().of(item);
    var places = base == null ? List.<Place>of() : GearCheck.places(base);
    if (!item.lacks().isEmpty() || !item.isWearable() || places.isEmpty() || item.isUnidentified() || item.isIgnored() || item.name().isBlank()) {
      message = "Teil nicht zugeordnet. Prüfe es einzeln.";
      return;
    }
    var place = switch (places.getFirst()) {
      case WEAPON -> second ? WeaponChoice.main(set).otherHand() : WeaponChoice.main(set);
      case OFFHAND -> WeaponChoice.main(set).otherHand();
      case RING -> ring;
      case CHARM -> charm;
      default -> places.getFirst();
    };
    if (pending.containsKey(place)) {
      message = place.title + " ist schon belegt. Entferne zuerst den Eintrag aus der Vorschau.";
      return;
    }
    for (var p : Place.values()) {
      if (p == place || !p.icon.equals(place.icon) && (p.mainHand() == null || place.mainHand() == null)) continue;
      var other = pending.containsKey(p) ? pending.get(p) : app.own().saved(p);
      if (other != null && other.text().equals(item.text())) {
        message = "Schon erfasst · " + p.title + ". Trägst du ein weiteres Exemplar auf „" + place.title + "“?";
        confirm = () -> put(place, item);
        return;
      }
    }
    put(place, item);
  }

  private void put(Place place, Item item) {
    if (!valid() || pending.containsKey(place)) return;
    pending.put(place, item);
    if (place == Place.RING && !pending.containsKey(Place.RING2)) ring = Place.RING2;
    confirm = null;
    empty = false;
    warning = false;
    message = place.title + " · " + (item == null ? "leer" : item.name()) + " in der Vorschau.";
  }

  private void change(Runnable select) {
    confirm = null;
    message = "";
    select.run();
    app.refresh();
  }

  private void choose(Board board, GuideWindow window, int limit) {
    board.stepper("Waffensatz", BuildAnalysis.set(WeaponChoice.main(set)),
        () -> change(() -> set = set == 1 ? 3 : set - 1), () -> change(() -> set = set % 3 + 1));
    Runnable flip = () -> change(() -> second = !second);
    board.stepper("Waffe für", second ? "Zweithand" : "Haupthand", flip, flip);
    board.stepper("Nächster Ring", ring == Place.RING ? "links" : ring == Place.RING2 ? "rechts" : "dritter",
        () -> cycle(Place.RINGS, ring, -1), () -> cycle(Place.RINGS, ring, 1));
    if (ring == Place.RING3) board.text("Nur wählen, wenn du im Spiel einen dritten Ringplatz hast.", 12.5, false, Theme.GOLD);
    int index = Place.CHARMS.indexOf(charm) + 1;
    String status = limit < 0 ? " · offen" : index > limit ? " · gesperrt" : " von " + limit;
    board.stepper("Charm-Platz", index + status,
        () -> cycle(Place.CHARMS, charm, -1), () -> cycle(Place.CHARMS, charm, 1));
    if (!pending.containsKey(ring)) board.link(ring.title + " ist leer", window.then(() -> put(ring, null)));
    board.link(empty ? "Auswahl schließen" : "Weiteren Platz als leer markieren", window.then(() -> empty = !empty));
    if (!empty) return;
    var slots = new ArrayList<>(Place.USUAL);
    slots.removeAll(List.of(Place.WEAPON, Place.OFFHAND, Place.CHARM, Place.RING, Place.RING2));
    slots.addFirst(WeaponChoice.main(set).otherHand());
    slots.addFirst(WeaponChoice.main(set));
    slots.add(charm);
    var buttons = slots.stream().filter(p -> !pending.containsKey(p)).map(p ->
        new Board.Button(p.title, Board.Look.SECOND, window.then(() -> put(p, null)))).toList();
    if (!buttons.isEmpty()) board.buttons(buttons);
  }

  private void cycle(List<Place> slots, Place current, int step) {
    var next = slots.get(Math.floorMod(slots.indexOf(current) + step, slots.size()));
    change(() -> {
      if (slots.contains(Place.RING)) ring = next;
      else charm = next;
    });
  }

  void draw(Board board, GuideWindow window) {
    var plan = app.own().plan(pending);
    var conflicts = plan.conflicts();
    board.heading("Ausrüstung erfassen");
    window.sizeLink();
    board.text("Wähle den Platz vor dem Kopieren. Schild, Fokus und Köcher kommen in die Zweithand des gewählten Satzes.", 13, false, Theme.TEXT);
    board.part("", app.keys().howTo());
    board.gap(5);
    choose(board, window, plan.capacity());
    if (!message.isEmpty()) board.fact(warning ? "pruefen" : "gut", message, warning ? Theme.WARN : Theme.GOOD);
    if (confirm != null) {
      board.link("Weiteres Exemplar bestätigen", window.then(confirm));
      board.link("Kopie ignorieren", () -> change(() -> confirm = null));
    }
    for (var conflict : conflicts) {
      var p = conflict.place();
      board.fact("pruefen", conflict.message(), Theme.WARN);
      if (!pending.containsKey(p)) board.link(p.title + " ist jetzt leer", window.then(() -> put(p, null)));
      else board.link(p.title + " aus Vorschau entfernen", () -> remove(p));
    }
    board.heading("Vorschau · " + pending.size() + " für " + owner.name());
    board.text("Klick entfernt einen Eintrag. Alles andere bleibt unverändert. Verlassen verwirft die Vorschau.", 12.5, false, Theme.SOFT);
    for (var entry : pending.entrySet()) {
      var place = entry.getKey();
      var old = app.own().saved(place);
      String before = old != null ? old.name() : app.own().isBare(place) ? "leer" : "unbekannt";
      if (old != null && entry.getValue() == null) {
        String lost = GearCheck.gives(old);
        if (!lost.isEmpty()) before += " · " + lost;
      }
      String title = place == Place.WEAPON || place == Place.OFFHAND ? place.title + " in Satz I" : place.title;
      board.card(new Board.Card(place.icon, title + " · " + (entry.getValue() == null ? "leer" : entry.getValue().name()),
          "Bisher · " + before, "Entfernen", "", Theme.TEXT), false, () -> remove(place));
    }
    board.gap(6);
    var cancel = new Board.Button("Verwerfen", Board.Look.SECOND, () -> window.leave(GuideWindow.Tab.HERO, "teile"));
    var save = new Board.Button("Alle übernehmen", Board.Look.MAIN, () -> {
      app.tick();
      if (!valid() || !window.isCapturing(this) || confirm != null) return;
      if (app.own().capture(pending)) window.leave(GuideWindow.Tab.HERO, "teile");
      else {
        message = "Nichts übernommen. Prüfe die Hinweise und versuche es erneut.";
        warning = true;
        app.refresh();
      }
    });
    board.buttons(pending.isEmpty() || confirm != null || !conflicts.isEmpty() ? List.of(cancel) : List.of(save, cancel));
  }

  private void remove(Place place) {
    change(() -> {
      pending.remove(place);
      if (Place.RINGS.contains(place)) ring = place;
      if (Place.CHARMS.contains(place)) charm = place;
      if (place.mainHand() != null) {
        set = WeaponChoice.number(place.mainHand());
        second = place.isOffhand();
      }
    });
  }
}
