package vadem;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Was es auslöst, ein Teil anzulegen: Kann der Charakter es überhaupt tragen, geht danach noch alles andere, reicht der
 * Spirit, fällt eine Resistenz unter das, was dieser Akt verlangt? Das steht vor dem Vergleich der Zahlen, denn ein
 * Teil mit besseren Werten hilft nicht, wenn danach die Waffe ausfällt. Kennt Vadem eine Zahl nicht, sagt es das und rät nicht.
 */
final class Swap {
  /** Eine Folge. stops ist wahr, wenn danach etwas nicht mehr geht oder das Teil selbst noch nicht zu tragen ist. remedy sagt, wie es trotzdem geht, sonst leer. */
  record Effect(String icon, String what, String remedy, boolean stops) {
    String text() {
      return remedy.isEmpty() ? what : what + " " + remedy;
    }
  }

  private static final Map<String, String> ATTRIBUTES = attributes();
  /** Weniger Verlust als das ist bei unbekannten Werten keine Zeile wert. */
  private static final int NOTABLE = 5;
  /** So viel gibt jeder Punkt „Attribute“ im Passivbaum. */
  private static final int ATTRIBUTE_POINT = 5;
  /** Mehr gleicht man nicht nebenbei aus. */
  private static final int MENDABLE = 15;
  private static final String CONTRADICTION = "Was Vadem sich von deinen Werten und Teilen gemerkt hat, passt nicht zusammen. Lies deinen Charakter neu aus Path of Building ein.";

  private final App app;
  private final Belongings own;
  private final GearCheck.Place place;
  private final Item next;
  /** Was dafür weicht: das Teil am selben Platz und vielleicht eins in der anderen Hand. */
  private final List<Item> gone;
  /** Was der Charakter danach außer dem neuen Teil noch trägt. */
  private final Map<GearCheck.Place, Item> rest = new LinkedHashMap<>();
  private final Map<GearCheck.Place, Item> disabled = new LinkedHashMap<>();
  private final Map<String, Integer> current = new LinkedHashMap<>();
  private final GearCheck.Place hand;
  private final List<Effect> followUps = new ArrayList<>();
  private final List<Effect> effects = new ArrayList<>();
  /** Stärke, Geschick und Intelligenz, die das neue Teil verlangt. */
  private final Map<String, Integer> needs;
  /** Lässt sich das neue Teil anlegen, sobald das alte weg ist? Sonst hilft auch keine Rune darin. */
  private final boolean isWearable;

  private Swap(App app, GearCheck.Place place, Item next) {
    this.app = app;
    this.place = place;
    this.next = next;
    own = app.own();
    var now = own.worn(place);
    var lost = own.displaced(place, next);
    gone = Stream.of(now, lost).filter(i -> i != null && !i.isIgnored()).toList();
    hand = place.mainHand() == null ? Stream.of(GearCheck.Place.values()).filter(p -> p.isWeapon() && own.applies(p)).findFirst().orElse(null) : place.mainHand();
    for (var p : GearCheck.Place.values()) {
      if (p == place || lost != null && p == place.otherHand()) continue;
      if (p.mainHand() != null && p.mainHand() != hand) continue;
      var item = own.worn(p);
      if (item != null && !item.isIgnored()) rest.put(p, item);
    }
    needs = app.gearCheck().bases().needs(next);
    for (String name : ATTRIBUTES.keySet()) current.put(name, read(name));
    isWearable = next.lacks().isEmpty() && (own.level() == 0 || next.level() <= own.level()) && needs.keySet().stream().allMatch(n -> now(n) == null || now(n) - lost(n) >= needs.get(n));
  }

  private static Map<String, String> attributes() {
    var out = new LinkedHashMap<String, String>();
    out.put("Str", "Stärke");
    out.put("Dex", "Geschick");
    out.put("Int", "Intelligenz");
    return out;
  }

  static String attribute(String name) {
    return ATTRIBUTES.get(name);
  }

  /** Alle Folgen, die schwersten zuerst. */
  static List<Effect> of(App app, GearCheck.Place place, Item next) {
    var swap = new Swap(app, place, next);
    if (ATTRIBUTES.keySet().stream().anyMatch(n -> swap.lost(n) > 0 && app.own().isContradictory(n))) swap.note("pruefen", CONTRADICTION);
    int level = app.own().level();
    if (next.level() > level && level > 0) swap.stop("pruefen", "Ab Level " + next.level() + " tragbar, du bist " + level + ".");
    swap.cascade();
    for (String name : ATTRIBUTES.keySet()) swap.check(name);
    swap.effects.addAll(swap.followUps);
    swap.consequences();
    if (!swap.own.skills().isEmpty()) swap.skills();
    swap.spirit();
    swap.resistances();
    swap.charms();
    return Stream.concat(swap.effects.stream().filter(Effect::stops), swap.effects.stream().filter(e -> !e.stops())).toList();
  }

  private void skills() {
    int affected = place.setMask();
    for (var p : disabled.keySet()) affected |= p.setMask();
    if (affected == 0) return;
    var rules = app.gems().rules;
    var masks = new LinkedHashMap<Integer, List<Bases.Base>>();
    var replacements = new LinkedHashMap<Integer, List<Bases.Base>>();
    for (String skill : own.skills().keySet()) {
      int enabled = WeaponChoice.enabled(own, skill);
      if ((enabled & affected) == 0 || rules.requires(skill).isEmpty()) continue;
      var before = masks.computeIfAbsent(enabled, mask -> app.advice().weapons(null, null, mask));
      if (before.isEmpty() || rules.conflicts(skill, before)) continue;
      var after = replacements.computeIfAbsent(enabled, mask -> app.advice().weapons(place, next, mask, disabled.keySet()));
      if (after.isEmpty() || rules.conflicts(skill, after))
        note("skill-gem", skill + " braucht " + rules.requires(skill) + ". Prüfe mit G, in welchem Waffensatz du den Skill nach dem Tausch einsetzen kannst.");
    }
  }

  private void stop(String icon, String text) {
    stop(icon, text, "");
  }

  private void stop(String icon, String text, String remedy) {
    effects.add(new Effect(icon, text, remedy, true));
  }

  private void note(String icon, String text) {
    effects.add(new Effect(icon, text, "", false));
  }

  // ---------- Attribute ----------

  private int lost(String name) {
    return gone.stream().mapToInt(i -> i.attribute(name)).sum();
  }

  /** Wie viel der Charakter jetzt davon hat, null, wenn Vadem es nicht weiß. Was das Spiel beim Kopieren sagt, ist neuer als jede eingelesene Zahl. */
  private Integer read(String name) {
    Integer now = !own.applies(place) || own.isContradictory(name) ? null : own.now(name);
    if (now != null && now < lost(name)) return null;
    int need = needs.getOrDefault(name, 0);
    return now != null && need > 0 && (next.lacks().contains(name) ? now >= need : now < need) ? null : now;
  }

  private Integer now(String name) {
    return current.get(name);
  }

  private int dropped(String name) {
    return disabled.values().stream().mapToInt(i -> i.attribute(name)).sum();
  }

  /** Gleiche Ausgangswerte für eine ganze Runde. Jeder ausgefallene Platz verliert seine Boni genau einmal. */
  private void cascade() {
    if (!isWearable || ATTRIBUTES.keySet().stream().noneMatch(n -> lost(n) > next.attribute(n))) return;
    var after = new LinkedHashMap<String, Integer>();
    for (String n : ATTRIBUTES.keySet()) if (now(n) != null) after.put(n, now(n) - lost(n) + next.attribute(n));
    var pending = new LinkedHashMap<>(rest);
    // Ein anfangs tragbarer Fund kann die Voraussetzung für sich selbst verlieren.
    pending.put(place, next);
    while (!pending.isEmpty()) {
      var removed = new LinkedHashMap<GearCheck.Place, Item>();
      for (var entry : pending.entrySet()) {
        var requirements = app.gearCheck().bases().needs(entry.getValue());
        for (var value : after.entrySet()) {
          String n = value.getKey();
          int need = requirements.getOrDefault(n, 0);
          if (need <= value.getValue() || need > now(n)) continue;
          removed.put(entry.getKey(), entry.getValue());
          if (entry.getKey() == place)
            followUps.add(new Effect("attribute", "Dem Fund selbst fehlen dann " + about() + (need - value.getValue()) + " " + attribute(n) + ". Auch seine Boni fallen weg.", "", true));
          else if (!disabled.isEmpty() || !entry.equals(hungry(n)))
            followUps.add(new Effect("attribute", name(entry) + " fällt aus. " + (own.isExact() ? "" : "Etwa ") + value.getValue() + " statt " + need + " " + attribute(n) + ".", "", true));
          break;
        }
      }
      if (removed.isEmpty()) break;
      pending.keySet().removeAll(removed.keySet());
      disabled.putAll(removed);
      after.replaceAll((n, value) -> value - removed.values().stream().mapToInt(i -> i.attribute(n)).sum());
    }
  }

  private void consequences() {
    if (disabled.isEmpty()) return;
    for (var n : ATTRIBUTES.keySet()) {
      int loss = dropped(n);
      if (loss <= 0) continue;
      if (now(n) == null) {
        note("attribute", "Mit den ausgefallenen Teilen verlierst du weitere " + loss + " " + attribute(n) + ". Prüfe mit C, was noch funktioniert.");
        continue;
      }
      int before = now(n) - lost(n) + next.attribute(n);
      int after = before - loss;
      int skill = skillNeed(n, needOf(hungry(n), n));
      if (before >= skill && after < skill)
        stop("skill-gem", "Ein Skill oder Support Gem braucht " + skill + " " + attribute(n) + ". Nach den Ausfällen bleiben " + about() + after + ".");
    }
  }

  private void check(String name) {
    int need = needs.getOrDefault(name, 0);
    int lost = lost(name);
    int less = lost - next.attribute(name);
    Integer now = now(name);
    if (now != null && lost > 0 && now - lost < need && both(name, need, now - lost, now - less)) return;
    wear(name, need, now, lost, next.lacks().contains(name));
    if (less > 0) others(name, now, less);
  }

  /**
   * Ohne das alte Teil reicht es weder für das neue noch für das, was angelegt bleibt. Dann genügt eine Warnung für alles zusammen: So viel fehlt,
   * bevor der Tausch überhaupt geht. Meldet, ob es so ist.
   */
  private boolean both(String name, int need, int without, int after) {
    var hungry = hungry(name);
    int skill = skillNeed(name, needOf(hungry, name));
    int other = Math.max(skill, needOf(hungry, name));
    if (after >= other) return false;
    String what = ATTRIBUTES.get(name);
    int missing = Math.max(need - without, other - after);
    stop("attribute", "Ohne " + old() + " hast du " + about() + without + " " + what + ". Das neue Teil braucht " + need + ", " + (skill > 0 ? "ein Skill oder Support Gem" : name(hungry)) + (other == need ? " auch." : " " + other + "."),
        "Hol dir zuerst " + about() + missing + " " + what + (missing > MENDABLE ? "." : ", zum Beispiel mit " + remedies(name, missing, false) + "."));
    return true;
  }

  private String old() {
    return gone.size() > 1 ? "die alten Teile" : "das alte Teil";
  }

  /** Das Teil, das davon am meisten verlangt, unter allem, was angelegt bleibt. Null, wenn Vadem dort keins kennt. */
  private Map.Entry<GearCheck.Place, Item> hungry(String name) {
    return rest.entrySet().stream().max(java.util.Comparator.comparingInt(e -> needOf(e, name))).orElse(null);
  }

  private int needOf(Map.Entry<GearCheck.Place, Item> piece, String name) {
    return piece == null ? 0 : app.gearCheck().bases().needs(piece.getValue()).getOrDefault(name, 0);
  }

  /** Das neue Teil selbst. Was es an Attributen mitbringt, hilft erst, wenn es schon angelegt ist, und das alte liegt dann nicht mehr an. */
  private void wear(String name, int need, Integer now, int lost, boolean lacks) {
    if (need == 0) return;
    String wanted = "Zum Tragen brauchst du " + need + " " + ATTRIBUTES.get(name) + ". ";
    if (lacks) stop("attribute", wanted + "So viel hast du laut Spiel gerade nicht.");
    else if (lost > 0 && now != null && now - lost < need) stop("attribute", wanted + "Ohne " + old() + " hast du " + about() + (now - lost) + ".", wayOut(name, need - now + lost, false));
    else if (lost > 0 && now == null) note("attribute", wanted + "Vom alten Teil kommen " + lost + " davon. Ob es ohne reicht, zeigt Taste C.");
  }

  /** Path of Building nennt den höchsten Bedarf von allem zusammen. Steckt er in keinem Teil, gehört er zu einem Skill. Sonst 0. */
  private int skillNeed(String name, int needOfRest) {
    int all = own.applies(place) ? own.values().getOrDefault("Req" + name, 0) : 0;
    return all > needOfRest && gone.stream().allMatch(i -> app.gearCheck().bases().needs(i).getOrDefault(name, 0) < all) ? all : 0;
  }

  /** Alles, was sonst noch angelegt ist, und die Skills. */
  private void others(String name, Integer now, int less) {
    String what = ATTRIBUTES.get(name);
    var hungry = hungry(name);
    int need = needOf(hungry, name);
    int all = skillNeed(name, need);
    boolean skill = all > 0;
    int most = skill ? all : need;
    if (now != null) {
      int after = now - less;
      if (after >= most) return;
      if (skill && after >= need) stop("attribute", "Danach hast du " + about() + after + " " + what + ". Ein Skill oder Support Gem braucht " + all + " und fällt dann aus.", wayOut(name, all - after, isWearable));
      else {
        String extra = skill ? " Ein Skill oder Support Gem braucht sogar " + all + "." : "";
        stop("attribute", "Danach hast du " + about() + after + " " + what + (now < need ? ", noch weniger als jetzt" : "") + ". " + name(hungry) + " braucht " + need + (now < need ? "." : " und wirkt dann nicht mehr.") + extra,
            wayOut(name, most - after, isWearable));
      }
    } else if (most > 0) note("attribute", less + " " + what + " weniger. " + (skill ? "Ein Skill oder Support Gem braucht " + all : name(hungry) + " braucht " + need) + ". Ob es noch reicht, zeigt Taste C.");
    else if (less >= NOTABLE) note("attribute", less + " " + what + " weniger. Sieh danach nach, ob noch alle Skills und Support Gems gehen.");
  }

  /** Fehlt nur wenig, lässt es sich ausgleichen: im Passivbaum oder mit einer Rune. Im neuen Teil hilft sie erst, wenn es schon angelegt ist (worn). */
  private String wayOut(String name, int missing, boolean worn) {
    return missing <= 0 || missing > MENDABLE ? "" : "Ausgleichen kannst du das mit " + remedies(name, missing, worn) + ".";
  }

  /** „einem Attribute-Punkt im Passivbaum oder einer Lesser Adept Rune im neuen Teil“ */
  private String remedies(String name, int missing, boolean worn) {
    int points = Math.ceilDiv(missing, ATTRIBUTE_POINT);
    String socket = worn && !disabled.containsKey(place) && next.hasFreeSocket() ? "im neuen Teil" : rest.entrySet().stream().filter(e -> !disabled.containsKey(e.getKey()) && e.getValue().hasFreeSocket()).map(e -> "im freien Platz (" + e.getKey().title + ")").findFirst().orElse(null);
    var rune = socket == null ? null : app.tiers().runes(name, own.level()).stream().filter(r -> r.amount() >= missing).findFirst().orElse(null);
    return (points == 1 ? "einem Attribute-Punkt" : points + " Attribute-Punkten") + " im Passivbaum" + (rune == null ? "" : " oder einer " + rune.name() + " " + socket);
  }

  private static String name(Map.Entry<GearCheck.Place, Item> piece) {
    String title = piece.getKey().title;
    return title.replaceFirst(" (?:links|rechts)$", "") + " „" + piece.getValue().name() + "“";
  }

  /** Seit dem Einlesen sind vielleicht Punkte im Passivbaum dazugekommen. Dann ist die Zahl nur ungefähr richtig. */
  private String about() {
    return own.isExact() ? "" : "etwa ";
  }

  // ---------- Spirit, Resistenzen, Charms ----------

  private Stream<Item> losses() {
    return Stream.concat(gone.stream(), disabled.values().stream());
  }

  private void spirit() {
    int less = losses().mapToInt(Item::spirit).sum() - next.spirit();
    if (less <= 0) return;
    Integer free = own.applies(place) ? own.now("SpiritUnreserved") : null;
    Integer total = own.now("Spirit");
    if (free != null && (total != null && (free > total || total < less) || free < 0)) {
      note("spirit", "Die Spirit-Werte passen nicht zusammen. Prüfe mit G, wie viel Spirit frei ist.");
      return;
    }
    if (free == null) note("spirit", less + " Spirit weniger. Braucht ein dauerhafter Skill davon etwas, geht er aus.");
    else if (free < less) stop("spirit", "Danach fehlen dir " + about() + (less - free) + " Spirit. Ein dauerhafter Skill geht dann aus.");
  }

  /** Bei lückenhaften Daten vor einem Boss nur den Verlust nennen. Sonst das Unterschreiten des Richtwerts prüfen. */
  private void resistances() {
    var advice = app.advice();
    var boss = app.route().nearBoss();
    boolean known = own.applies(place) && advice.knowsResistances();
    if (!known && boss == null && disabled.isEmpty() && gone.size() < 2) return;
    int wanted = advice.wantedResistance();
    String alternative = null;
    for (String[] element : GearCheck.ELEMENTS) {
      if (element[1].equals("Chaos")) continue;
      int change = next.resistance(element[0]) - losses().mapToInt(i -> i.resistance(element[0])).sum();
      if (change >= 0) continue;
      int now = advice.resistance(element, hand);
      if (alternative == null && (boss != null && boss.get("check").contains(element[1]) || !disabled.isEmpty() || gone.size() > 1)
          && (!known || now + change < wanted)) {
        alternative = advice.replaceResistance(element);
      }
      if ((!known || now < wanted) && (!disabled.isEmpty() || gone.size() > 1) && (boss == null || !boss.get("check").contains(element[1]))) {
        note(element[2], "Zusammen verlierst du " + -change + " Prozentpunkte " + element[1] + "-Resistenz. Prüfe den Gesamtwert mit C.");
        continue;
      }
      if (boss != null && boss.get("check").contains(element[1]) && (!known || now < wanted)) {
        note(element[2], "Für " + boss.title().replace(" töten", "") + " verlierst du " + -change + " Prozentpunkte " + element[1] + "-Resistenz. Prüfe den Gesamtwert mit C.");
        continue;
      }
      if (!known || now < wanted || now + change >= wanted) continue;
      note(element[2], element[1] + "-Resistenz danach etwa " + (now + change) + " %. Gut sind hier " + wanted + " %.");
    }
    if (alternative != null) note("pruefen", alternative);
  }

  private void charms() {
    if (place != GearCheck.Place.BELT && !GearCheck.Place.CHARMS.contains(place)) return;
    var plan = own.plan(Map.of(place, next));
    for (var conflict : plan.conflicts()) stop("charm", conflict.message());
    if (place != GearCheck.Place.BELT || gone.isEmpty()) return;
    int before = own.charmLimit();
    int after = plan.capacity();
    if (before > after && after >= 0) note("charm", after + (after == 1 ? " Platz" : " Plätze") + " für Charms statt " + before + ".");
  }
}
