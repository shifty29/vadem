package vadem;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import vadem.GearCheck.Place;

/** Vorschau für selbst kopierte Teile des ersten Waffensatzes. Liest weder Tasten noch Zwischenablage. */
final class GearCapture {
  private final App app;
  private final Hero owner;
  private final int characterChanges;
  private final Map<Place, Item> pending = new EnumMap<>(Place.class);
  private String message = "";
  private Place ring = Place.RING;
  private boolean warning;

  GearCapture(App app) {
    this.app = app;
    owner = app.hero();
    characterChanges = app.session().characterChanges();
  }

  boolean valid() {
    return app.settings().mayReadItems() && owner == app.hero() && characterChanges == app.session().characterChanges()
        && !app.session().roster().isGuess() && app.session().roster().unknown() == null;
  }

  void add(Copied copied) {
    if (!valid()) return;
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
    var place = places.contains(Place.RING) ? ring : places.getFirst();
    if (pending.values().stream().anyMatch(i -> i != null && i.text().equals(item.text()))) {
      message = "Schon erfasst. Identische Teile bitte einzeln bestätigen.";
      return;
    }
    if (pending.containsKey(place)) {
      message = place.title + " ist schon belegt. Entferne zuerst den Eintrag aus der Vorschau.";
      return;
    }
    if (place.otherHand() != null) {
      Item other = pending.getOrDefault(place.otherHand(), app.own().worn(place.otherHand()));
      if (other != null && !app.gearCheck().fits(place.isWeapon() ? item : other, place.isWeapon() ? other : item, app.progress().passives())) {
        message = "Die andere Hand wäre betroffen. Prüfe den Tausch einzeln.";
        return;
      }
    }
    pending.put(place, item);
    if (place == Place.RING) ring = Place.RING2;
    warning = false;
    message = place.title + " erkannt. Du kannst direkt weiterkopieren.";
  }

  private boolean fits() {
    var weapon = pending.getOrDefault(Place.WEAPON, app.own().worn(Place.WEAPON));
    var other = pending.getOrDefault(Place.OFFHAND, app.own().worn(Place.OFFHAND));
    return other == null || app.gearCheck().fits(weapon, other, app.progress().passives());
  }

  void draw(Board board, GuideWindow window) {
    board.heading("Ausrüstung erfassen");
    board.text("Kopiere deine getragenen Teile auf Englisch. Verwende den ersten Waffensatz und den ersten Charm. Weitere Waffen und Charms einzeln prüfen.", 13, false, Theme.TEXT);
    board.part("", app.keys().howTo());
    board.gap(5);
    board.stepper("Nächster Ring", ring == Place.RING ? "links" : "rechts", this::flip, this::flip);
    if (!pending.containsKey(ring)) board.link(ring.title + " ist leer", window.then(() -> {
      pending.put(ring, null);
      warning = false;
      message = ring.title + " wird erst beim Übernehmen als leer gespeichert.";
      if (ring == Place.RING) ring = Place.RING2;
    }));
    if (!fits()) board.fact("pruefen", "Die gewählten Hände passen nicht zusammen. Entferne den Eintrag oder prüfe den Tausch einzeln.", Theme.WARN);
    if (!message.isEmpty()) board.fact(warning ? "pruefen" : "gut", message, warning ? Theme.WARN : Theme.GOOD);
    board.heading("Vorschau · " + pending.size() + " für " + (app.hero().name().isEmpty() ? "diese Figur" : app.hero().name()));
    board.text("Klick entfernt einen Eintrag. Alles andere bleibt unverändert. Verlassen verwirft die Vorschau.", 12.5, false, Theme.SOFT);
    for (var entry : pending.entrySet()) {
      var place = entry.getKey();
      var old = app.own().worn(place);
      board.card(new Board.Card(place.icon, place.title + " · " + (entry.getValue() == null ? "leer" : entry.getValue().name()),
          old == null ? "Bestätigen" : "Bisher: " + old.name(), "Entfernen", "", Theme.TEXT), false, window.then(() -> {
        pending.remove(place);
        if (place == Place.RING || place == Place.RING2) ring = place;
        message = "";
      }));
    }
    board.gap(6);
    var cancel = new Board.Button("Verwerfen", Board.Look.SECOND, () -> window.leave(GuideWindow.Tab.HERO, "teile"));
    var save = new Board.Button("Alle übernehmen", Board.Look.MAIN, () -> {
      if (!valid() || pending.isEmpty() || !fits()) return;
      app.own().wearAll(pending);
      window.leave(GuideWindow.Tab.HERO, "teile");
    });
    board.buttons(pending.isEmpty() || !fits() ? List.of(cancel) : List.of(save, cancel));
  }

  private void flip() {
    ring = ring == Place.RING ? Place.RING2 : Place.RING;
    app.refresh();
  }
}
