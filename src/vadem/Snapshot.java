package vadem;

import java.nio.charset.StandardCharsets;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

/**
 * Ein ganzer Charakter aus Path of Building. Dort meldet sich der Spieler bei GGG an und lädt seinen Charakter über deren
 * offizielle Schnittstelle. Hier kommt sein gespeicherter Build an, als XML oder als gepackter Code von
 * Path of Building. nodes sind die Nummern aller verteilten Punkte, auch der Boni aus der Kampagne. skills nennt zu
 * jedem Skill seine Support Gems. empty sind Plätze, die der Code ausdrücklich als leer nennt. broken sind Plätze, zu denen er
 * auf ein Teil verweist, das darin fehlt oder sich nicht lesen lässt. Von allen übrigen steht nichts im Code. blurred zählt
 * Skills, die der Code nennt, aber ohne lesbaren Namen. values ist, was Path of Building ausgerechnet und mitgeschrieben hat, dazu unter
 * PENALTY, wie viel es dabei von den Resistenzen abgezogen hat.
 */
record Snapshot(String type, String ascendancy, int level, Set<Integer> nodes, Map<GearCheck.Place, Item> gear, Set<GearCheck.Place> empty, Set<GearCheck.Place> broken, Map<String, List<String>> skills, int blurred, Map<String, Integer> values, Map<String, Integer> levels, Map<String, Integer> sets) {
  static final String PENALTY = "Abzug";
  /** Diese Zahlen von Path of Building benutzt Vadem, in der Reihenfolge, in der es sie zeigt. */
  static final List<String> VALUES = List.of("CombinedDPS", "TotalDPS", "Life", "EnergyShield", "Mana", "Spirit", "SpiritUnreserved", "Armour", "Evasion",
      "FireResist", "ColdResist", "LightningResist", "ChaosResist", "Str", "Dex", "Int", "ReqStr", "ReqDex", "ReqInt");
  /** Ohne eigene Einstellung rechnet Path of Building wie im Endgame. */
  private static final int USUAL_PENALTY = 60;
  private static final Pattern PENALTY_INPUT = Pattern.compile("<Input\\b(?=[^>]*name=\"resistancePenalty\")[^>]*number=\"-?(\\d+)\"");
  private static final Pattern NUMBER = Pattern.compile("-?\\d{1,9}(?:\\.\\d+)?");
  private static final int LONGEST_CODE = 1_000_000;
  private static final int LONGEST_TEXT = 8_000_000;
  private static final Pattern CODE = Pattern.compile("[A-Za-z0-9_-]{200,}={0,2}");
  private static final Pattern ATTRIBUTE = Pattern.compile("([\\w:]+)=\"([^\"]*)\"");
  /** Grenzen einer Zeile, die Path of Building selbst zusammensetzt: {range:0.4}+(10-20) to maximum Life. */
  private static final Pattern LIMITS = Pattern.compile("\\((-?[\\d.]+)-(-?[\\d.]+)\\)");
  private static final Pattern MARK = Pattern.compile("\\{([^{}]*)}");
  static final Map<String, GearCheck.Place> SLOTS = Map.ofEntries(Map.entry("Weapon 1", GearCheck.Place.WEAPON), Map.entry("Weapon 2", GearCheck.Place.OFFHAND),
      Map.entry("Helmet", GearCheck.Place.HELMET), Map.entry("Body Armour", GearCheck.Place.BODY), Map.entry("Gloves", GearCheck.Place.GLOVES), Map.entry("Boots", GearCheck.Place.BOOTS),
      Map.entry("Belt", GearCheck.Place.BELT), Map.entry("Amulet", GearCheck.Place.AMULET), Map.entry("Ring 1", GearCheck.Place.RING), Map.entry("Ring 2", GearCheck.Place.RING2),
      Map.entry("Flask 1", GearCheck.Place.LIFE_FLASK), Map.entry("Flask 2", GearCheck.Place.MANA_FLASK), Map.entry("Charm 1", GearCheck.Place.CHARM),
      Map.entry("Weapon 1 Swap", GearCheck.Place.WEAPON2), Map.entry("Weapon 2 Swap", GearCheck.Place.OFFHAND2), Map.entry("Weapon 1 Set 3", GearCheck.Place.WEAPON3), Map.entry("Weapon 2 Set 3", GearCheck.Place.OFFHAND3),
      Map.entry("Ring 3", GearCheck.Place.RING3), Map.entry("Charm 2", GearCheck.Place.CHARM2), Map.entry("Charm 3", GearCheck.Place.CHARM3),
      Map.entry("Charm 4", GearCheck.Place.CHARM4), Map.entry("Charm 5", GearCheck.Place.CHARM5), Map.entry("Charm 6", GearCheck.Place.CHARM6));

  static boolean isCode(String text) {
    if (text == null) return false;
    if (isXml(text)) return true;
    if (text.length() >= LONGEST_CODE) return false;
    String code = text.strip();
    if (!CODE.matcher(code).matches()) return false;
    // Desktop und PoB Web verpacken XML als zlib. Beliebige lange Schlüssel bleiben draußen.
    byte[] first = Base64.getUrlDecoder().decode(code.substring(0, 4));
    int method = first[0] & 255, flags = first[1] & 255;
    return (method & 15) == 8 && method <= 120 && (flags & 32) == 0 && (method * 256 + flags) % 31 == 0;
  }

  private static boolean isXml(String text) {
    if (text.length() > LONGEST_TEXT) return false;
    String xml = text.strip();
    if (xml.startsWith("\ufeff")) xml = xml.substring(1).stripLeading();
    if (xml.startsWith("<?xml") && xml.indexOf("?>") > 0) xml = xml.substring(xml.indexOf("?>") + 2).stripLeading();
    return xml.startsWith("<PathOfBuilding2>") && xml.endsWith("</PathOfBuilding2>")
        && !xml.contains("<!DOCTYPE") && !xml.contains("<!ENTITY") && xml.contains("</Build>");
  }

  /** Nur die per Dateidialog gewählte PoB-Datei, kein Durchsuchen und kein Beobachten von Ordnern. */
  static Copied file(Path path) throws IOException {
    if (!path.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".xml")
        || path.toString().startsWith("\\\\") || !Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)
        || Files.size(path) > LONGEST_TEXT) throw new IOException("Keine passende XML-Datei");
    try (var input = Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS)) {
      byte[] bytes = input.readNBytes(LONGEST_TEXT + 1);
      String text = new String(bytes, StandardCharsets.UTF_8);
      if (bytes.length > LONGEST_TEXT || !isXml(text)) throw new IOException("Kein vollständiger PoB2-Build");
      return new Copied(Copied.Kind.CODE, text);
    }
  }

  /** Liest den Code. Alles Unerwartete ergibt eine IllegalArgumentException. */
  static Snapshot read(String code, Bases bases) {
    String xml = isXml(code) ? code : unpack(code.strip());
    Snapshot snapshot = parse(xml, bases);
    if (snapshot.type().isBlank() || snapshot.level() < 1 || snapshot.level() > 100)
      throw new IllegalArgumentException("Klasse oder Level fehlt");
    return snapshot;
  }

  private static String unpack(String code) {
    var inflater = new Inflater();
    try {
      inflater.setInput(Base64.getUrlDecoder().decode(code));
      var text = new StringBuilder();
      byte[] part = new byte[1 << 16];
      while (!inflater.finished()) {
        int read = inflater.inflate(part);
        if (read == 0 && !inflater.finished()) throw new IllegalArgumentException("Der Code ist nicht vollständig");
        text.append(new String(part, 0, read, StandardCharsets.ISO_8859_1));
        if (text.length() > LONGEST_TEXT) throw new IllegalArgumentException("Zu groß für einen Charakter");
      }
      return new String(text.toString().getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8);
    } catch (DataFormatException e) {
      throw new IllegalArgumentException("Das ist kein Code aus Path of Building", e);
    } finally {
      inflater.end();
    }
  }

  static Snapshot parse(String xml, Bases bases) {
    if (xml.contains("<PathOfBuilding>")) throw new IllegalArgumentException("Dieser Code stammt aus Path of Building für PoE1");
    if (!xml.contains("<PathOfBuilding2>")) throw new IllegalArgumentException("Das ist kein Charakter aus Path of Building für PoE2");
    var build = attributes(first(xml, "Build"));
    String ascendancy = build.getOrDefault("ascendClassName", "");
    var gear = new EnumMap<GearCheck.Place, Item>(GearCheck.Place.class);
    var empty = EnumSet.noneOf(GearCheck.Place.class);
    var broken = EnumSet.noneOf(GearCheck.Place.class);
    gear(xml, bases, gear, empty, broken);
    var skills = new LinkedHashMap<String, List<String>>();
    var levels = new LinkedHashMap<String, Integer>();
    var stats = new LinkedHashMap<>(values(xml));
    var sets = new LinkedHashMap<String, Integer>();
    var items = attributes(first(xml, "Items"));
    var selectedItems = all(xml, "ItemSet").stream().map(row -> attributes(row[0]))
        .filter(attrs -> items.getOrDefault("activeItemSet", "1").equals(attrs.get("id"))).findFirst().orElse(Map.of());
    var source = selectedItems.containsKey("weaponSet") || selectedItems.containsKey("useSecondWeaponSet") ? selectedItems : items;
    int weaponSet = number(source.get("weaponSet"));
    if (weaponSet == 0 && source.containsKey("useSecondWeaponSet")) weaponSet = "true".equals(source.get("useSecondWeaponSet")) ? 2 : 1;
    sets.put("Aktiv", weaponSet >= 1 && weaponSet <= 3 ? weaponSet : 0);
    int main = number(build.getOrDefault("mainSocketGroup", build.get("mainSkillIndex")));
    int blurred = skills(xml, skills, levels, main, stats, sets);
    var calculated = WeaponChoice.calculated(sets, selected(sets));
    if (!stats.isEmpty() && calculated != null) stats.put("Waffensatz", WeaponChoice.number(calculated));
    return new Snapshot(build.getOrDefault("className", ""), ascendancy.equals("None") ? "" : ascendancy, number(build.get("level")), nodes(xml), gear, empty, broken, skills, blurred, stats, levels, sets);
  }

  static final List<String> METRICS = List.of("CombinedDPS", "TotalDPS");
  static final List<String> RATES = List.of("FiringRate", "ReloadTime", "Speed");

  static Map<String, Double> skillStats(String xml) {
    var numbers = new LinkedHashMap<String, Double>();
    for (var row : all(xml, "PlayerStat")) {
      var attr = attributes(row[0]);
      String name = attr.getOrDefault("stat", "");
      if (!METRICS.contains(name) && !RATES.contains(name)) continue;
      String value = attr.getOrDefault("value", "");
      if (!value.matches("\\d{1,9}(?:\\.\\d+)?")) {
        if (name.endsWith("DPS")) throw new IllegalArgumentException("Der DPS-Wert in PoB ist ungültig. Berechne den Skill erneut.");
        continue;
      }
      double number = Double.parseDouble(value);
      var previous = numbers.put(name, number);
      if (previous != null && previous != number)
        throw new IllegalArgumentException("PoB nennt unterschiedliche Werte für " + name + ". Speichere die Datei erneut.");
    }
    return numbers;
  }

  /** In den Einstellungen stehen nur ganze Zahlen. Zeiten und Raten behalten drei Nachkommastellen. */
  static Map<String, Double> rates(Map<String, Integer> values) {
    var out = new LinkedHashMap<String, Double>();
    for (String name : RATES) {
      Integer scaled = values.get("Tempo:" + name);
      if (scaled != null) out.put(name, scaled / 1000.0);
    }
    return out;
  }

  /** Was Path of Building ausgerechnet hat. Leer, wenn der Code keine Resistenzen nennt, denn dann hat es nichts gerechnet. */
  private static Map<String, Integer> values(String xml) {
    var out = new LinkedHashMap<String, Integer>();
    for (String[] stat : all(xml, "PlayerStat")) {
      var parts = attributes(stat[0]);
      String value = parts.getOrDefault("value", "");
      if (VALUES.contains(parts.getOrDefault("stat", "")) && NUMBER.matcher(value).matches()) out.put(parts.get("stat"), (int) Math.round(Double.parseDouble(value)));
    }
    if (!out.keySet().containsAll(List.of("FireResist", "ColdResist", "LightningResist"))) return Map.of();
    try {
      skillStats(xml).forEach((name, value) -> {
        if (RATES.contains(name) && value < 999999) out.put("Tempo:" + name, (int) Math.round(value * 1000));
      });
    } catch (IllegalArgumentException conflicting) {
      METRICS.forEach(out::remove);
    }
    var contributions = new LinkedHashMap<String, Double>();
    for (String[] stat : all(xml, "FullDPSSkill")) {
      var row = attributes(stat[0]);
      String name = row.getOrDefault("stat", "");
      String part = row.getOrDefault("skillPart", "");
      if (!part.isBlank()) name += " · " + part;
      String value = row.getOrDefault("value", "");
      if (name.matches("[^;=|<>\\p{Cntrl}]{1,96}") && NUMBER.matcher(value).matches()) {
        double dps = Double.parseDouble(value);
        if (dps > 0 && (contributions.size() < 32 || contributions.containsKey(name)))
          contributions.merge(name, dps, Double::sum);
      }
    }
    contributions.forEach((name, dps) -> {
      long rounded = Math.round(dps);
      if (rounded > 0 && rounded < 1_000_000_000) out.put("DPS:" + name, (int) rounded);
    });
    String config = chosen(xml, "Config", "activeConfigSet", "ConfigSet");
    if (config.isEmpty() && all(xml, "ConfigSet").isEmpty()) config = String.join("", all(xml, "Config").stream().map(c -> c[1]).toList());
    var penalty = PENALTY_INPUT.matcher(config);
    var target = Pattern.compile("<(?:Input|Placeholder)\\b[^>]*>").matcher(config);
    int fallback = 0;
    while (target.find()) {
      var attr = attributes(target.group());
      if (!"enemyLevel".equals(attr.get("name"))) continue;
      fallback = number(attr.get("number"));
      if (target.group().startsWith("<Input")) break;
    }
    if (fallback > 0) {
      out.put("Gegner", fallback);
      // Nur ein Hinweis für die Vorschau, ob derselbe Konfigurationssatz vorliegt. Keine Details speichern.
      out.put("Konfiguration", config.strip().hashCode() & 0x1fffffff);
    }
    out.put(PENALTY, penalty.find() ? Integer.parseInt(penalty.group(1)) : USUAL_PENALTY);
    return out;
  }

  /**
   * Nennt der Code Plätze, aber jeder ist leer? Path of Building schreibt das auch, wenn dort nie Ausrüstung geladen wurde.
   * Ob der Charakter wirklich nichts trägt, weiß dann nur der Spieler.
   */
  boolean isAllEmpty() {
    return gear.isEmpty() && broken.isEmpty() && !empty.isEmpty();
  }

  static String selected(Map<String, Integer> stats) {
    return stats.keySet().stream().filter(k -> k.startsWith("Skill:")).map(k -> k.substring(6)).findFirst().orElse("");
  }

  /** Zwei gespeicherte Rechnungen, keine Hochrechnung auf einen einzelnen neuen Gegenstand. */
  String damageChange(Map<String, Integer> before) {
    String skill = selected(values);
    if (skill.isEmpty() || !skill.equals(selected(before)) || !values.containsKey("Gegner")
        || !values.get("Gegner").equals(before.get("Gegner")) || !values.containsKey("Konfiguration") || !values.get("Konfiguration").equals(before.get("Konfiguration"))
        || values.get("Gegner") > level + Advice.LEVELS_FINE
        || values.get("Gegner") > before.getOrDefault(Belongings.LEVEL, 0) + Advice.LEVELS_FINE) return "";
    if (!values.containsKey("Waffensatz") || !values.get("Waffensatz").equals(before.get("Waffensatz"))) return "";
    String key = values.getOrDefault("CombinedDPS", 0) > 0 ? "CombinedDPS" : "TotalDPS";
    int now = values.getOrDefault(key, 0), old = before.getOrDefault(key, 0);
    if (old <= 0 || now <= 0 || old == now || key.equals("TotalDPS") && before.getOrDefault("CombinedDPS", 0) > 0) return "";
    return skill + " · " + now + " statt " + old + " DPS beim letzten Import. Beide Werte gelten für den gesamten PoB-Build.";
  }

  // ---------- Aufbau der Datei ----------

  static String first(String xml, String tag) {
    var match = Pattern.compile("<" + tag + "\\b([^>]*)>").matcher(xml);
    return match.find() ? match.group(1) : "";
  }

  /** Alle Abschnitte dieser Art: vorn die Angaben, dahinter der Inhalt. Dieselbe Art steht nie in sich selbst. */
  static List<String[]> all(String xml, String tag) {
    var out = new ArrayList<String[]>();
    var match = Pattern.compile("<" + tag + "\\b([^>]*?)(/?)>").matcher(xml);
    while (match.find()) {
      if (match.group(2).equals("/")) {
        out.add(new String[] {match.group(1), ""});
        continue;
      }
      int end = xml.indexOf("</" + tag + ">", match.end());
      out.add(new String[] {match.group(1), end < 0 ? "" : xml.substring(match.end(), end)});
    }
    return out;
  }

  static Map<String, String> attributes(String text) {
    var out = new HashMap<String, String>();
    var match = ATTRIBUTE.matcher(text);
    while (match.find()) out.put(match.group(1), plain(match.group(2)));
    return out;
  }

  private static String plain(String text) {
    return text.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&");
  }

  private static int number(String text) {
    return text != null && text.matches("\\d{1,9}") ? Integer.parseInt(text) : 0;
  }

  /** Der ausgewählte von mehreren Sätzen, sonst der erste. */
  static String chosen(String xml, String list, String key, String tag) {
    var sets = all(xml, tag);
    if (sets.isEmpty()) return "";
    String wanted = attributes(first(xml, list)).getOrDefault(key, "1");
    return sets.stream().filter(s -> wanted.equals(attributes(s[0]).get("id"))).findFirst().orElse(sets.getFirst())[1];
  }

  private static Set<Integer> nodes(String xml) {
    var specs = all(xml, "Spec");
    var out = new LinkedHashSet<Integer>();
    if (specs.isEmpty()) return out;
    int active = number(attributes(first(xml, "Tree")).get("activeSpec"));
    var spec = specs.get(Math.clamp(active, 1, specs.size()) - 1);
    var lists = new ArrayList<String>(List.of(attributes(spec[0]).getOrDefault("nodes", "")));
    // Punkte nur für einen Waffensatz stehen meist auch in der großen Liste, aber nicht jedes Werkzeug schreibt sie dort hinein.
    for (int set = 1; set <= 3; set++) for (var part : all(spec[1], "WeaponSet" + set)) lists.add(attributes(part[0]).getOrDefault("nodes", ""));
    for (String list : lists) for (String id : list.split(",")) if (number(id) > 0) out.add(number(id));
    return out;
  }

  /** Sammelt die Skills und gibt zurück, wie viele sich nicht benennen ließen. */
  private static int skills(String xml, Map<String, List<String>> out, Map<String, Integer> levels, int main, Map<String, Integer> stats, Map<String, Integer> sets) {
    int blurred = 0, index = 0;
    for (var group : all(chosen(xml, "Skills", "activeSkillSet", "SkillSet"), "Skill")) {
      index++;
      var about = attributes(group[0]);
      if (about.getOrDefault("enabled", "").equals("false") || about.containsKey("source") || about.getOrDefault("removed", "").equals("true")) continue;
      String skill = "";
      int level = 0;
      var supports = new ArrayList<String>();
      for (var gem : all(group[1], "Gem")) {
        var values = attributes(gem[0]);
        String name = values.getOrDefault("nameSpec", "");
        if (name.isEmpty() || values.getOrDefault("enabled", "").equals("false")) continue;
        if (values.getOrDefault("skillId", "").startsWith("Support")) supports.add(name);
        else if (skill.isEmpty()) {
          skill = name;
          level = number(values.get("level"));
        }
      }
      if (!skill.isEmpty()) {
        if (index == main && !stats.isEmpty() && skill.matches("[^;=|<>\\p{Cntrl}]{1,96}")) stats.put("Skill:" + skill, 1);
        if (index == main || !out.containsKey(skill) || !sets.containsKey("Skill:" + skill) && out.get(skill).size() < supports.size()) {
          if (skill.matches("[^;=|<>\\p{Cntrl}]{1,96}")) {
            int mask = 0;
            for (int set = 1; set <= 3; set++) if (!"false".equals(about.get("set" + set))) mask |= 1 << (set - 1);
            sets.put("Satz:" + skill, mask == 0 ? 7 : mask);
            if (index == main) sets.put("Skill:" + skill, 1);
          }
          out.put(skill, supports);
          if (level > 0 && level <= 40 && skill.matches("[^;=|>\\t\\r\\n]+")) levels.put(skill, level);
          else levels.remove(skill);
        }
      } else if (all(group[1], "Gem").stream().anyMatch(g -> attributes(g[0]).getOrDefault("nameSpec", "").isEmpty())) blurred++;
    }
    return blurred;
  }

  // ---------- Ausrüstung ----------

  /** In Path of Building steht an einem leeren Platz die Nummer 0. So schreibt es jeden Platz, auch den leeren. */
  private static void gear(String xml, Bases bases, Map<GearCheck.Place, Item> gear, Set<GearCheck.Place> empty, Set<GearCheck.Place> broken) {
    var texts = new HashMap<String, String>();
    for (var item : all(xml, "Item")) texts.put(attributes(item[0]).getOrDefault("id", ""), plain(item[1].replaceAll("<[^>]*>", "")));
    var ids = new EnumMap<GearCheck.Place, String>(GearCheck.Place.class);
    for (var slot : all(chosen(xml, "Items", "activeItemSet", "ItemSet"), "Slot")) {
      var values = attributes(slot[0]);
      var place = SLOTS.get(values.getOrDefault("name", ""));
      if (place == null) continue;
      String id = values.getOrDefault("itemId", "");
      if (id.equals("0")) {
        if (!ids.containsKey(place)) empty.add(place);
        continue;
      }
      empty.remove(place);
      String other = ids.putIfAbsent(place, id);
      var item = !id.isEmpty() && texts.containsKey(id) ? item(texts.get(id), bases) : null;
      if (other != null && !other.equals(id) || item == null || item.name().isEmpty()) {
        gear.remove(place);
        broken.add(place);
      } else if (!broken.contains(place)) gear.put(place, item);
    }
  }

  /** Schreibt einen Gegenstand so um, wie ihn das Spiel mit Strg+C ausgibt. */
  private static Item item(String text, Bases bases) {
    var lines = text.strip().lines().map(String::strip).filter(l -> !l.isEmpty()).toList();
    var out = new ArrayList<String>();
    var mods = new ArrayList<String>();
    int quality = 0;
    boolean inMods = false;
    for (String line : lines) {
      int colon = line.indexOf(": ");
      String key = colon < 0 ? "" : line.substring(0, colon);
      if (line.equals("Corrupted")) mods.add(line);
      else if (inMods) mods.add(mod(line));
      else if (key.equals("Rarity")) {
        String rarity = line.substring(colon + 2);
        if (!rarity.isEmpty()) out.add("Rarity: " + rarity.charAt(0) + rarity.substring(1).toLowerCase());
      } else if (key.isEmpty()) out.add(line);
      else {
        if (out.size() < 4 && !out.contains("--------")) out.add("--------");
        switch (key) {
          case "Armour", "Evasion", "Energy Shield", "Sockets", "Item Level", "Charm Slots" -> out.add(line);
          case "LevelReq" -> {
            if (number(line.substring(colon + 2)) > 0) out.add("Requires: Level " + line.substring(colon + 2));
          }
          case "Quality" -> {
            quality = number(line.substring(colon + 2));
            if (quality > 0) out.add("Quality: +" + quality + "%");
          }
          case "Rune" -> {
            if (!line.equals("Rune: None")) out.add(line);
          }
          case "Implicits" -> inMods = true;
          default -> { }
        }
      }
    }
    out.addAll(mods);
    var item = new Item(String.join("\n", out));
    var base = bases.of(item);
    if (base == null || base.speed() == 0) return item;
    out.addAll(Math.max(1, out.indexOf("--------") + 1), attack(item, base, quality));
    return new Item(String.join("\n", out));
  }

  /** Eine Zeile mit Werten ohne die Vermerke davor. Steckt sie in einer Rune, steht das dahinter wie im Spiel. */
  private static String mod(String line) {
    boolean rune = false;
    String[] shares = {};
    var mark = MARK.matcher(line);
    var rest = new StringBuilder();
    while (mark.find()) {
      if (mark.group(1).equals("rune")) rune = true;
      if (mark.group(1).startsWith("range:")) shares = mark.group(1).substring(6).split(",");
      mark.appendReplacement(rest, "");
    }
    mark.appendTail(rest);
    String[] parts = shares;
    int[] at = {0};
    return LIMITS.matcher(rest).replaceAll(m -> Matcher.quoteReplacement(between(m.group(1), m.group(2), at[0] < parts.length ? parts[at[0]++] : "0.5"))) + (rune ? " (rune)" : "");
  }

  private static String between(String from, String to, String share) {
    double low = Double.parseDouble(from);
    double value = low + (Double.parseDouble(to) - low) * (share.matches("[\\d.]+") ? Double.parseDouble(share) : 0.5);
    return from.contains(".") || to.contains(".") ? "" + Math.round(value * 100) / 100.0 : "" + Math.round(value);
  }

  /** Path of Building nennt bei Waffen nur die Zusätze. Schaden und Tempo ergeben sich aus dem Grundtyp und diesen Zeilen. */
  private static List<String> attack(Item item, Bases.Base base, int quality) {
    double physical = (base.hit() + item.added("Physical")) * (1 + item.total("^(\\d+)% increased Physical Damage\\b") / 100) * (1 + quality / 100.0);
    double other = base.other() + item.added("(?:Fire|Cold|Lightning|Chaos)");
    double speed = base.speed() * (1 + item.total("^(\\d+)% increased Attack Speed\\b") / 100);
    var out = new ArrayList<String>();
    out.add("Physical Damage: " + round(physical) + "-" + round(physical));
    if (other > 0) out.add("Elemental Damage: " + round(other) + "-" + round(other));
    out.add("Attacks per Second: " + round(speed));
    return out;
  }

  private static double round(double value) {
    return Math.round(value * 100) / 100.0;
  }
}
