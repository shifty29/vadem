package vadem;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import vadem.GearCheck.Place;

record WeaponViews(List<Row> rows, Row selected, Row tip, Place primary) {
  record Row(Place slot, Item worn, boolean compatible, boolean available,
             String summary, long gain, boolean upgrade, BuildAnalysis skill, BuildAnalysis.Delta delta) {
    String title() {
      return BuildAnalysis.set(slot) + (slot.isOffhand() ? " · Zweithand" : "");
    }
  }

  static List<Place> slots(App app, Bases.Base base) {
    boolean weapon = base.place().equals("waffe");
    if (!weapon && !base.place().equals("zweithand")) return List.of();
    var own = app.own();
    var slots = new ArrayList<Place>();
    var hands = List.of(Place.WEAPON, Place.WEAPON2, Place.WEAPON3);
    int last = 0;
    for (int i = 1; i < hands.size(); i++) {
      var hand = hands.get(i);
      if (own.worn(hand) != null || own.worn(hand.otherHand()) != null) last = i;
    }
    for (var hand : hands.subList(0, last + 1)) {
      var off = hand.otherHand();
      slots.add(weapon ? hand : off);
      if (!weapon || !GearCheck.leavesHandFree(base, app.progress().passives()) || base.kind().equals("Bow")) continue;
      var second = own.worn(off);
      var other = second == null ? null : app.gearCheck().bases().of(second);
      if (other != null && other.place().equals("waffe")) slots.add(off);
    }
    return List.copyOf(slots);
  }

  static WeaponViews of(App app, Item next, Bases.Base base, List<Place> slots, Place chosen) {
    if (slots.isEmpty() || slots.getFirst().mainHand() == null || slots.getLast().mainHand() == Place.WEAPON) return null;
    var main = new BuildAnalysis(app);
    var primary = main.weaponChoice(app).place();
    var rows = slots.stream().map(p -> row(app, main, p, next, base)).toList();
    var order = Comparator.comparing((Row r) -> !r.available())
        .thenComparing(r -> r.worn() == null || !r.worn().text().equals(next.text()))
        .thenComparing(r -> !r.compatible())
        .thenComparing(r -> r.slot().mainHand() != primary);
    var selected = rows.stream().filter(r -> r.slot() == chosen && r.available()).findFirst()
        .orElseGet(() -> rows.stream().min(order).orElseThrow());
    boolean worn = rows.stream().anyMatch(r -> r.worn() != null && r.worn().text().equals(next.text()));
    var tip = worn ? null : rows.stream().filter(Row::upgrade)
        .min(Comparator.comparingLong(Row::gain).reversed().thenComparing(r -> r.slot().mainHand() != primary))
        .orElse(null);
    return new WeaponViews(rows, selected, tip, primary);
  }

  private static Row row(App app, BuildAnalysis main, Place slot, Item next, Bases.Base base) {
    var own = app.own();
    var now = own.worn(slot);
    var old = now == null ? null : app.gearCheck().bases().of(now);
    var hand = slot.mainHand();
    if (now == null && own.worn(slot.otherHand()) == null)
      return new Row(slot, null, false, false, own.isBare(hand) ? "Leer" : "Unbekannt", 0, false, null, null);
    var lost = own.displaced(slot, next);
    boolean matches = old != null && old.kind().equals(base.kind()) && old.place().equals(base.place());
    boolean compatible = lost == null && (matches || !slot.isWeapon() && base.place().equals("zweithand"));
    var effects = Swap.of(app, slot, next);
    boolean same = now != null && now.text().equals(next.text());
    boolean blocked = next.isIgnored() || effects.stream().anyMatch(Swap.Effect::stops);
    var skill = main.inSet(app, hand);
    var delta = skill == null || same || blocked || !compatible ? null : skill.inSetSwap(app, slot, next);
    long gain = 0;
    boolean upgrade = false;
    String summary;
    if (same) summary = "Angelegt";
    else if (next.isUnidentified()) summary = "Unidentifiziert";
    else if (blocked) summary = "Blockiert";
    else if (lost != null) summary = slot.isWeapon() ? "Zweithand fällt weg" : "Waffe fällt weg";
    else if (now == null) summary = own.isBare(slot) ? "Platz frei" : "Platz unbekannt";
    else if (old == null || now.isIgnored() || now.isUnidentified()) summary = "Werte unklar";
    else if (!compatible) summary = "Ersetzt " + (old.kind().isEmpty() ? old.group() : old.kind());
    else {
      var changes = GearCheck.compare(now, next);
      boolean plus = changes.stream().anyMatch(GearCheck.Change::better);
      boolean minus = changes.stream().anyMatch(c -> !c.better());
      boolean unclear = !effects.isEmpty() || now.rarity().equals("Unique") || next.rarity().equals("Unique")
          || !GearCheck.open(List.of(now), next, false).isEmpty();
      if (now.damage() > 0 && next.damage() > 0) {
        gain = Math.round(next.damage()) - Math.round(now.damage());
        boolean lessHit = delta != null && delta.after().result() < delta.before().result();
        boolean usable = skill != null && (main.focus.isEmpty() || skill.hit(app, hand, null, null) != null);
        upgrade = gain > 0 && usable && !minus && !unclear && !lessHit && own.level() > 0;
        summary = gain == 0 ? "Waffen-DPS gleich" : (gain > 0 ? "+" : "") + gain + " Waffen-DPS";
        if (gain > 0 && (minus || lessHit)) summary += " · mit Verlust";
        else if (gain > 0 && !upgrade) summary += " · prüfen";
      } else {
        summary = plus && minus ? "Vor- und Nachteile" : unclear ? "Details prüfen"
            : plus ? "Bessere Werte" : minus ? "Schwächere Werte" : "Werte gleich";
      }
    }
    return new Row(slot, now, compatible, true, summary, gain, upgrade, skill, delta);
  }
}
