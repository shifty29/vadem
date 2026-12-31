package vadem;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import vadem.GearCheck.Place;

record WeaponChoice(Place place, boolean ambiguous, String skill) {
  private static final List<Place> HANDS = List.of(Place.WEAPON, Place.WEAPON2, Place.WEAPON3);

  static int select(int compatible, int enabled, int active) {
    int candidates = compatible & enabled;
    if (candidates == 0) return 0;
    if (active >= 1 && active <= 3 && (candidates & (1 << (active - 1))) != 0) return active;
    if (active == 0 && Integer.bitCount(candidates) > 1) return 0;
    return Integer.numberOfTrailingZeros(candidates) + 1;
  }

  /** PoB verwendet den aktiven Satz, sonst den ersten für die Skillgruppe freigegebenen Satz. */
  static Place calculated(Map<String, Integer> sets, String skill) {
    return main(select(7, sets.getOrDefault("Satz:" + skill, 7), sets.getOrDefault("Aktiv", 0)));
  }

  static WeaponChoice of(App app, String skill) {
    return of(app, skill, app.own().weaponSets(), app.own()::worn);
  }

  static WeaponChoice of(App app, String skill, Map<String, Integer> sets, Function<Place, Item> equipment) {
    var rules = app.gems().rules;
    int active = sets.getOrDefault("Aktiv", 0);
    int enabled = sets.getOrDefault("Satz:" + skill, 7);
    int available = 0;
    boolean bound = !rules.requires(skill).isEmpty();
    for (int i = 0; i < HANDS.size(); i++) {
      var item = equipment.apply(HANDS.get(i));
      if (item == null || item.isIgnored() || item.isUnidentified()) continue;
      var base = app.gearCheck().bases().of(item);
      if (base != null && !rules.conflicts(skill, List.of(base))) available |= 1 << i;
    }
    if (available == 0 && !bound) {
      var set = calculated(sets, skill);
      return new WeaponChoice(set == null ? Place.WEAPON : set, false, skill);
    }
    int number = select(available, enabled, active);
    return new WeaponChoice(number == 0 ? null : HANDS.get(number - 1), number == 0 && (available & enabled) != 0, skill);
  }

  static Place main(int number) {
    return number >= 1 && number <= HANDS.size() ? HANDS.get(number - 1) : null;
  }

  static int number(Place hand) {
    return hand == null ? 0 : HANDS.indexOf(hand) + 1;
  }

  static int enabled(Belongings own, String skill) {
    return own.weaponSets().getOrDefault("Satz:" + skill, 7);
  }

  Item weapon(Belongings own) {
    return place == null ? null : own.worn(place);
  }

  Place forSlot(Place slot) {
    if (slot == Place.WEAPON) return place;
    if (slot == Place.OFFHAND) return place == null ? null : place.otherHand();
    return slot;
  }
}
