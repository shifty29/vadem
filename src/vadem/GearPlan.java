package vadem;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import vadem.GearCheck.Place;

/** Prüft zusammengehörige Plätze nach allen Änderungen, unabhängig von der Reihenfolge der Kopien. */
record GearPlan(Belongings own, GearCheck check, Collection<String> passives, Map<Place, Item> parts) {
  record Conflict(Place place, String message) {}

  private Item after(Place p) {
    return parts.containsKey(p) ? parts.get(p) : own.saved(p);
  }

  static int capacity(Item belt, boolean bare, Collection<String> passives) {
    if (passives.contains("passive_keystone_oasis")) return 0;
    int count = belt == null ? bare ? 0 : -1 : belt.charmLimit();
    if (count < 0) return -1;
    return Math.min(Place.CHARMS.size(), count + (passives.contains("charms8") ? 1 : 0));
  }

  int capacity() {
    return capacity(after(Place.BELT), parts.containsKey(Place.BELT) || own.isBare(Place.BELT), passives);
  }

  List<Conflict> conflicts() {
    var conflicts = new ArrayList<Conflict>();
    for (int set = 1; set <= 3; set++) {
      var main = WeaponChoice.main(set);
      var off = main.otherHand();
      if (!parts.containsKey(main) && !parts.containsKey(off)) continue;
      var second = after(off);
      if (second != null && !check.fits(after(main), second, passives)) {
        String why = after(main) == null ? "Prüfe zuerst die Hauptwaffe." : "Passt nicht zu " + after(main).name() + ".";
        conflicts.add(new Conflict(off, off.title + " · " + second.name() + ". " + why));
      }
    }
    if (parts.containsKey(Place.BELT) || Place.CHARMS.stream().anyMatch(parts::containsKey)) {
      int limit = capacity();
      for (int i = 0; i < Place.CHARMS.size(); i++) {
        Place p = Place.CHARMS.get(i);
        if (i < limit || after(p) == null) continue;
        String why = limit < 0 ? "Kopiere den Gürtel mit der Zahl der Charm-Plätze."
            : limit == 0 ? "Kein Charm-Platz verfügbar." : "Verfügbare Plätze für Charms · " + limit;
        conflicts.add(new Conflict(p, p.title + " · " + after(p).name() + ". " + why));
      }
    }
    return conflicts;
  }
}
