package vadem;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;
import vadem.GearCheck.Place;
import static vadem.Snapshot.*;

/** Zwei vollständige, lokal gespeicherte PoB2-Rechnungen. Nur lesend, unabhängig vom Import. */
final class PoBPair {
  record Sample(String type, int level, String skill, int enemy, String metric, double dps,
                Place hand, String setup, Map<String, String> slots, Map<String, String> labels,
                Map<String, Double> rates) {}
  record Result(String problem, String slot, String oldItem, String newItem) {}
  private static final Pattern TAG = Pattern.compile("<(/?)([A-Za-z0-9_]+)\\b([^>]*)>");

  /** PoB kann beim Speichern die Reihenfolge der XML-Attribute ändern. */
  private static String key(String xml) {
    var tag = TAG.matcher(xml);
    var out = new StringBuilder();
    int at = 0;
    while (tag.find()) {
      out.append(xml, at, tag.start()).append('<').append(tag.group(1)).append(tag.group(2));
      out.append(new TreeMap<>(attributes(tag.group(3)))).append('>');
      at = tag.end();
    }
    return out.append(xml.substring(at)).toString().strip().replaceAll(">\\s+<", "><");
  }

  private static void requireSet(String xml, String list, String key, String tag) {
    var sets = all(xml, tag);
    var attrs = attributes(first(xml, list));
    if (sets.isEmpty() && !attrs.containsKey(key) && tag.equals("ConfigSet")) return;
    String id = attrs.getOrDefault(key, "1");
    if (sets.stream().filter(s -> id.equals(attributes(s[0]).get("id"))).count() != 1)
      throw new IllegalArgumentException("Die aktive Auswahl in " + list + " ist nicht eindeutig. Speichere die Datei erneut.");
  }

  static Sample load(String xml, App app) {
    var bases = app.gearCheck().bases();
    var snapshot = Snapshot.read(xml, bases);
    var stats = snapshot.values();
    var skill = selected(stats);
    if (skill.isEmpty() || !snapshot.skills().containsKey(skill) || snapshot.blurred() != 0)
      throw new IllegalArgumentException("Wähle in PoB den Hauptskill und speichere den berechneten Build als XML.");
    if (!snapshot.broken().isEmpty() || snapshot.gear().isEmpty())
      throw new IllegalArgumentException("Mindestens ein ausgerüstetes Teil ist nicht lesbar.");
    if (all(xml, "Build").size() != 1)
      throw new IllegalArgumentException("Speichere genau eine Figur mit Klasse und Level.");
    requireSet(xml, "Items", "activeItemSet", "ItemSet");
    requireSet(xml, "Skills", "activeSkillSet", "SkillSet");
    requireSet(xml, "Config", "activeConfigSet", "ConfigSet");
    var hand = WeaponChoice.calculated(snapshot.sets(), skill);
    if (hand == null) throw new IllegalArgumentException("Wähle in PoB einen eindeutigen Waffensatz für " + skill + ".");
    var rules = app.gems().rules;
    if (!rules.requires(skill).isEmpty()) {
      var problems = rules.problems(skill, snapshot.skills().get(skill));
      if (!problems.isEmpty()) throw new IllegalArgumentException(problems.getFirst());
      var weapon = snapshot.gear().get(hand);
      var base = weapon == null ? null : bases.of(weapon);
      var offhand = snapshot.gear().get(hand.otherHand());
      if (offhand != null && !app.gearCheck().fits(weapon, offhand, app.importer().points(snapshot)))
        throw new IllegalArgumentException(BuildAnalysis.set(hand) + " · Prüfe die Zweithand für " + skill + " in PoB.");
      if (base == null || weapon.isIgnored() || weapon.isUnidentified() || weapon.level() > snapshot.level()
          || rules.conflicts(skill, List.of(base)))
        throw new IllegalArgumentException(BuildAnalysis.set(hand) + " · Prüfe die Waffe für " + skill + " in PoB. Benötigt wird " + rules.requires(skill) + ".");
    }
    var numbers = skillStats(xml);
    String metric = numbers.getOrDefault("CombinedDPS", 0.0) > 0 ? "CombinedDPS" : "TotalDPS";
    double dps = numbers.getOrDefault(metric, 0.0);
    if (dps <= 0) throw new IllegalArgumentException("PoB hat für diesen Skill keine positiven DPS gespeichert.");
    int enemy = stats.getOrDefault("Gegner", 0);
    if (enemy < 1) throw new IllegalArgumentException("Stelle unter Configuration in PoB ein Gegnerlevel ein und speichere erneut.");

    var items = new LinkedHashMap<String, String>();
    for (var row : all(xml, "Item")) {
      var id = attributes(row[0]).get("id");
      if (id == null || items.put(id, key(row[1])) != null)
        throw new IllegalArgumentException("Die Gegenstände in PoB sind nicht eindeutig.");
    }
    var slots = new TreeMap<String, String>();
    var labels = new TreeMap<String, String>();
    String active = chosen(xml, "Items", "activeItemSet", "ItemSet");
    var setup = new ArrayList<String>();
    for (String section : List.of("Tree", "Skills", "Config", "Party", "Buffs", "TimelessData", "Spectre", "BeastCompanion", "RuneSlot")) {
      for (var row : all(xml, section)) setup.add(key("<" + section + row[0] + ">" + row[1]));
    }
    var build = new TreeMap<>(attributes(first(xml, "Build")));
    build.remove("viewMode"); // Ein Klick auf Items statt Tree ändert die Rechnung nicht.
    setup.add(build.toString());
    setup.add(attributes(first(xml, "Items")).getOrDefault("weaponSet", ""));
    String set = attributes(first(xml, "Items")).getOrDefault("activeItemSet", "1");
    for (var row : all(xml, "ItemSet")) if (set.equals(attributes(row[0]).get("id")))
      setup.add(new TreeMap<>(attributes(row[0])).toString());
    for (var row : all(xml, "Socket")) {
      String id = attributes(row[0]).get("itemId");
      if (id != null && !id.equals("0")) setup.add(items.getOrDefault(id, "unbekannt"));
    }
    for (var row : all(active, "Slot")) {
      var attr = new TreeMap<>(attributes(row[0]));
      String slot = attr.getOrDefault("name", ""), id = attr.remove("itemId");
      attr.remove("itemPbURL");
      attr.remove("note");
      if (slot.isBlank() || id == null || slots.containsKey(slot) || !id.equals("0") && !items.containsKey(id))
        throw new IllegalArgumentException("Die Plätze in PoB sind nicht eindeutig.");
      String item = id.equals("0") ? "" : items.get(id);
      // Ein- und Ausschalten von Flaschen ist eine andere Konfiguration.
      setup.add(attr.toString());
      if (!SLOTS.containsKey(slot)) {
        setup.add(item);
        continue;
      }
      slots.put(slot, item);
      var known = snapshot.gear().get(SLOTS.get(slot));
      labels.put(slot, item.isEmpty() ? "Leer" : known == null ? slot : known.name());
    }
    numbers.keySet().removeAll(METRICS);
    return new Sample(snapshot.type() + "/" + snapshot.ascendancy(), snapshot.level(), skill, enemy, metric, dps,
        hand, String.join("\n", setup), slots, labels, Map.copyOf(numbers));
  }

  static Result compare(Sample a, Sample b) {
    if (!a.type.equals(b.type) || a.level != b.level) return error("Klasse oder Level unterscheiden sich.");
    if (!a.skill.equals(b.skill) || !a.metric.equals(b.metric)) return error("Wähle in beiden Dateien denselben Hauptskill und dieselbe DPS-Anzeige.");
    if (a.enemy != b.enemy) return error("Die Gegnerlevel unterscheiden sich.");
    if (a.hand != b.hand) return error("Der Hauptskill verwendet unterschiedliche Waffensätze.");
    if (!a.setup.equals(b.setup)) return error("Passivbaum, Gems, Waffensatz oder PoB-Einstellungen unterscheiden sich. Erstelle B als Kopie von A und tausche nur ein Teil.");
    if (!a.slots.keySet().equals(b.slots.keySet())) return error("Die Ausrüstungsplätze stimmen nicht überein.");
    var changes = a.slots.keySet().stream().filter(slot -> !a.slots.get(slot).equals(b.slots.get(slot))).toList();
    if (changes.size() != 1) return error(changes.isEmpty() ? "Die angelegten Teile sind gleich." : "Mehrere Plätze haben sich geändert. Tausche in B nur ein Teil.");
    String slot = changes.getFirst();
    var target = SLOTS.get(slot).mainHand();
    if (target != null && target != a.hand)
      return error("Der Wechsel betrifft " + BuildAnalysis.set(target) + ". " + a.skill + " wird in " + BuildAnalysis.set(a.hand) + " berechnet.");
    return new Result("", SLOTS.get(slot).title, a.labels.get(slot), b.labels.get(slot));
  }

  private static Result error(String text) {
    return new Result(text, "", "", "");
  }
}
