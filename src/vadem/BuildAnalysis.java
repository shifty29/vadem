package vadem;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import vadem.GearCheck.Place;

/** Aktive Stufe, Daten der Figur und Endziel bleiben drei getrennte Quellen. */
final class BuildAnalysis {
  record Plan(Set<String> current, Set<String> goal, Set<String> owned, String last, int unknown) {
    long done(Set<String> target) {
      return target.stream().filter(owned::contains).count();
    }

    String progress(Set<String> target) {
      return target.isEmpty() ? "Keine Punkte vorgegeben" : done(target) + " von " + target.size() + " Punkten";
    }

    static Plan of(App app, Build build) {
      var tree = app.tree();
      var owned = app.progress().passives().stream().filter(tree::isPoint).collect(Collectors.toSet());
      if (build == null) return new Plan(Set.of(), Set.of(), owned, "", 0);
      var current = build.planned(Math.max(1, app.own().level()));
      // Letzte Stufe mit Baum, auch wenn ihre Datei „Endgame“ heißt und kein Startlevel nennt.
      // Bei einem Umbau dürfen alte und neue Knoten nicht zusammengezählt werden.
      var stages = build.stages() == null ? List.of(new Stages.Stage("", 1, build)) : build.stages().all();
      String last = "";
      Set<String> goal = Set.of();
      for (var stage : stages.reversed()) {
        int end = stage.build().passives().stream().filter(e -> e.from() <= Math.min(e.to(), Build.MAX_LEVEL))
            .mapToInt(e -> Math.min(Build.MAX_LEVEL, e.to())).max().orElse(0);
        if (end < 1) continue;
        goal = stage.build().planned(end);
        last = stage.name();
        break;
      }
      var all = new LinkedHashSet<>(current);
      all.addAll(goal);
      return new Plan(current.stream().filter(tree::isPoint).collect(Collectors.toSet()),
          goal.stream().filter(tree::isPoint).collect(Collectors.toSet()), owned, last,
          (int) all.stream().filter(id -> tree.node(id) == null).count());
    }
  }

  final Map<String, List<String>> planned = new LinkedHashMap<>();
  final Map<String, List<String>> actual;
  final List<String> names;
  final String focus;
  final int level;
  final String source;
  private final SkillRules rules;

  BuildAnalysis(App app) {
    this(app, app.own().focus());
  }

  private BuildAnalysis(App app, String picked) {
    var own = app.own();
    rules = app.gems().rules;
    actual = own.skills();
    var build = app.build();
    int now = Math.max(1, own.level());
    if (build != null && app.builds().fits(build)) for (var skill : build.skills()) if (skill.isFor(now)) {
      var links = planned.computeIfAbsent(app.gems().name(skill.id()), k -> new ArrayList<>());
      for (var link : skill.supports()) if (link.isFor(now)) {
        var name = app.gems().name(link.id());
        if (!links.contains(name)) links.add(name);
      }
    }
    var all = new LinkedHashSet<>(planned.keySet());
    all.addAll(actual.keySet());
    names = List.copyOf(all);
    String pob = Snapshot.selected(own.weaponSets());
    if (all.contains(picked)) {
      focus = picked;
      source = "Deine Auswahl";
    } else if (actual.containsKey(pob)) {
      focus = pob;
      source = "In PoB ausgewählt";
    } else {
      focus = names.stream().filter(s -> actual.containsKey(s) && planned.containsKey(s) && damaging(s)).findFirst()
          .or(() -> actual.keySet().stream().filter(this::damaging).findFirst())
          .or(() -> names.stream().filter(this::damaging).findFirst()).orElse(names.isEmpty() ? "" : names.getFirst());
      source = actual.containsKey(focus) ? "Vorschlag aus deiner Figur" : "Vorschlag aus dem Build";
    }
    level = own.skillLevels().getOrDefault(focus, 0);
  }

  private boolean damaging(String skill) {
    return rules.has(skill, "Hit") && !rules.has(skill, "Persistent") && !rules.has(skill, "Triggered");
  }

  String role(String name) {
    if (rules.has(name, "CreatesMinion") || rules.has(name, "Minion")) return "Begleiter";
    if (rules.has(name, "Curse")) return "Fluch";
    if (rules.has(name, "Persistent") || rules.has(name, "HasReservation")) return "Dauerhafter Effekt";
    if (rules.has(name, "Warcry")) return "Kriegsschrei";
    if (rules.has(name, "Mark")) return "Markierung";
    if (rules.has(name, "Grenade")) return "Granate";
    if (rules.has(name, "CrossbowAmmoSkill")) return "Armbrustmunition";
    if (rules.has(name, "Spell")) return "Zauber";
    if (rules.has(name, "Melee")) return "Nahkampf";
    if (rules.has(name, "Attack")) return "Angriff";
    return "Skill";
  }

  String style() {
    var tags = new ArrayList<String>();
    String weapon = rules.requires(focus);
    if (!weapon.isEmpty() && !role(focus).equals("Armbrustmunition")) tags.add(weapon);
    tags.add(role(focus));
    for (String[] tag : List.of(new String[]{"Fire","Feuer"}, new String[]{"Cold","Kälte"}, new String[]{"Lightning","Blitz"},
        new String[]{"Chaos","Chaos"}, new String[]{"Physical","Physisch"}, new String[]{"Projectile","Projektile"}, new String[]{"Area","Fläche"}))
      if (rules.has(focus, tag[0])) tags.add(tag[1]);
    return String.join(" · ", tags);
  }

  /** Eine Kombination ist nur ein Spielvorschlag. Beschriftungen trennen Guide und eingelesene Gems. */
  record Combo(String first, String second, String how) {}

  Combo combo() {
    var pairs = List.of(
        new Combo("Armour Piercing Rounds", "High Velocity Rounds", "Brich zuerst die Rüstung vollständig. Wechsle bei „Fully Broken Armour“ auf den kräftigen Einzelschuss."),
        new Combo("Permafrost Bolts", "Fragmentation Rounds", "Friere das Ziel ein. Triff es dann mit Fragmentation Rounds, bevor es wieder auftaut. Der Treffer verbraucht die Vereisung und löst die Splitter aus."),
        new Combo("Gas Grenade", "Explosive Shot", "Lass die Gaswolke am Ziel entstehen. Schieße dann in die Wolke, um sie zur Explosion zu bringen."),
        new Combo("Lightning Rod", "Lightning Arrow", "Platziere den Blitzableiter beim Ziel. Die Blitze von Lightning Arrow können zum Pfeil am Boden überspringen und weitere Treffer auslösen."),
        new Combo("Contagion", "Essence Drain", "Triff denselben Gegner mit beiden Zaubern. Stirbt er unter Contagion, kann sich auch der Chaosschaden von Essence Drain auf die Gruppe ausbreiten."));
    for (var pair : pairs) if ((focus.equals(pair.first) || focus.equals(pair.second))
        && names.contains(pair.first) && names.contains(pair.second)) return pair;
    if (names.contains("Flame Wall")) {
      var projectile = focus.equals("Flame Wall") ? names.stream().filter(this::throughWall).findFirst().orElse("") : focus;
      if (throughWall(projectile)) return new Combo("Flame Wall", projectile, "Setze die Feuerwand zwischen dich und das Ziel. Feuere durch die Wand, damit deine Projektile zusätzlichen Feuerschaden erhalten.");
    }
    return null;
  }

  private boolean throughWall(String skill) {
    return rules.has(skill, "Projectile") && rules.has(skill, "ProjectilesFromUser") && damaging(skill)
        && !rules.has(skill, "Grenade") && !rules.has(skill, "Minion");
  }

  String explain() {
    return switch (focus) {
      case "Armour Piercing Rounds" -> "Brich mit schnellen Bolzen die Rüstung. Sobald „Fully Broken Armour“ erscheint, profitieren deine physischen Treffer vom Rüstungsbruch.";
      case "Permafrost Bolts" -> "Setze die eisigen Bolzen zum Einfrieren ein. Ziele bei Gruppen auf den vordersten Gegner, damit der Kegel dahinter weitere trifft.";
      case "High Velocity Rounds" -> "Der einzelne Bolzen profitiert von vollständig gebrochener Rüstung. Prüfe vor dem Schuss den Zustand deines Ziels.";
      case "Fragmentation Rounds" -> "Schieße auf eingefrorene Gegner, um Eissplitter auszulösen. Rüstungsbruch allein löst diesen Effekt nicht aus.";
      case "Rapid Shot" -> "Halte den Angriff für eine Schussfolge. Achte auf den Hitzeaufbau und plane das Nachladen zwischen den Angriffen des Bosses ein.";
      default -> {
        if (rules.has(focus, "CreatesMinion") || rules.has(focus, "Minion")) yield "Prüfe die Stufe der Begleiter und ihre eigenen Boni. Dein persönlicher Waffenschaden ist dafür kein Maßstab.";
        if (rules.has(focus, "Persistent") || rules.has(focus, "HasReservation")) yield "Prüfe unter G, ob der Effekt aktiv ist und genügend Spirit frei bleibt.";
        if (rules.has(focus, "Spell")) yield "Prüfe Gem-Stufen und passende Zauberboni. Die Angriffs-DPS deiner Waffe beschreiben diesen Zauber nicht.";
        if (rules.has(focus, "Attack")) yield "Prüfe die Waffenart und den Schaden pro Treffer. Bei mehreren Projektilen zählt am Boss, wie viele ihn wirklich treffen.";
        yield "Öffne unter G die Beschreibung und prüfe, welche Bedingungen den Effekt auslösen.";
      }
    };
  }

  record Hit(String weapon, double base, double extra, double factor, String support, int less) {
    double result() {
      return (base + extra) * factor * (100 - less) / 100;
    }
  }

  /** Isolierter Anteil des ersten Waffentreffers vor weiteren Multiplikatoren, niemals Gesamt-DPS. */
  Hit hit(App app, Place hand, Place replace, Item next) {
    if (level <= 0 || !actual.containsKey(focus) || !hand.isWeapon() || rules.requires(focus).isEmpty()) return null;
    if ((WeaponChoice.enabled(app.own(), focus) & hand.setMask()) == 0) return null;
    var supports = actual.get(focus);
    if (!rules.problems(focus, supports).isEmpty()) return null;
    double factor = rules.multiplier(focus, level);
    if (factor <= 0 || rules.has(focus, "Minion") || rules.has(focus, "Persistent")) return null;
    var weapon = hand == replace ? next : app.own().worn(hand);
    if (weapon == null || weapon.isIgnored() || weapon.isUnidentified() || weapon.hit() <= 0 || weapon.level() > app.own().level()) return null;
    var base = app.gearCheck().bases().of(weapon);
    if (base == null || rules.conflicts(focus, List.of(base))) return null;
    double extra = 0;
    for (var slot : Place.values()) {
      if (slot.isWeapon() || slot.isOffhand() && slot != hand.otherHand()
          || Place.CHARMS.contains(slot) || slot == Place.LIFE_FLASK || slot == Place.MANA_FLASK) continue;
      var item = slot == replace ? next : app.own().saved(slot);
      if (item == null) continue;
      if (slot.isOffhand()) {
        var other = app.gearCheck().bases().of(item);
        if (other == null || other.place().equals("waffe") || item.isIgnored() || item.isUnidentified()
            || !app.gearCheck().fits(weapon, item, app.progress().passives())) return null;
      }
      if (!item.isIgnored() && !item.isUnidentified() && item.level() <= app.own().level()) extra += item.attackBonus();
    }
    String support = rules.has(focus, "Projectile") ? supports.stream()
        .filter(s -> s.equals("Multishot I") || s.equals("Multishot II")).findFirst().orElse("") : "";
    int less = switch (support) {
      case "Multishot I" -> 35;
      case "Multishot II" -> 25;
      default -> 0;
    };
    return new Hit(weapon.name(), weapon.hit(), extra, factor, support, less);
  }

  BuildAnalysis inSet(App app, Place hand) {
    var sets = app.own().weaponSets();
    if ((sets.getOrDefault("Satz:" + focus, 7) & hand.setMask()) != 0)
      return this;
    for (var skill : actual.keySet()) {
      if (sets.getOrDefault("Satz:" + skill, 7) != hand.setMask() || !damaging(skill)) continue;
      var candidate = new BuildAnalysis(app, skill);
      if (candidate.hit(app, hand, null, null) != null) return candidate;
    }
    return null;
  }

  static String set(Place hand) {
    return switch (hand.mainHand()) {
      case WEAPON2 -> "Satz II";
      case WEAPON3 -> "Satz III";
      default -> "Satz I";
    };
  }

  WeaponChoice weaponChoice(App app) {
    return WeaponChoice.of(app, focus);
  }

  Place hand(App app) {
    var hand = weaponChoice(app).place();
    return hand != null && hit(app, hand, null, null) != null ? hand : null;
  }

  record Delta(Hit before, Hit after, Place hand) {}

  Delta swap(App app, Place place, Item next) {
    var hand = hand(app);
    if (hand == null || place.mainHand() != null && place.mainHand() != hand) return null;
    return projection(app, hand, place, next);
  }

  Delta inSetSwap(App app, Place place, Item next) {
    var hand = place.mainHand();
    if (hand == null || inSet(app, hand) != this) return null;
    return projection(app, hand, place, next);
  }

  private Delta projection(App app, Place hand, Place place, Item next) {
    if (next.isIgnored() || next.isUnidentified() || next.level() > app.own().level() || app.own().worn(place) == null
        || app.own().displaced(place, next) != null || Swap.of(app, place, next).stream().anyMatch(Swap.Effect::stops)) return null;
    var before = hit(app, hand, null, null);
    var after = hit(app, hand, place, next);
    if (before == null || after == null || Math.abs(before.result() - after.result()) < 0.005) return null;
    return new Delta(before, after, hand);
  }
}
