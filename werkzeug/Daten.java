import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Erzeugt die Spieldaten von Vadem neu. Nach einem Update des Spiels, im Ordner des Projekts:
 *
 * <pre>java werkzeug/Daten.java PathOfBuilding-PoE2 poe2-skilltree-export</pre>
 *
 * Beide Ordner sind Klone der gleichnamigen Projekte. Geschrieben werden basen.txt, gemmen.txt und baum.txt, dazu die
 * Vergleichswerte für den Test FactsTest. Der sagt danach, was in den Dateien von Hand nicht mehr stimmt.
 */
final class Daten {
  private static final List<String> SHIELDS = List.of("Shield", "Buckler", "Crest Shield", "Targe", "Tower Shield");
  /** Kommt im normalen Spiel nicht als Ausrüstung vor. */
  private static final List<String> OTHERS = List.of("Transcendent Limb", "Prospero's Coin", "Fishing Rod");
  private static final Path DATA = Path.of("programm", "daten");

  public static void main(String[] args) throws IOException {
    var pob = Path.of(args[0]);
    var data = pob.resolve("src/Data");
    String version = Files.readString(pob.resolve("manifest.xml")).replaceAll("(?s).*<Version number=\"([^\"]+)\".*", "$1");
    write("skillregeln.txt", List.of("# Aus Path of Building " + version + " (MIT), erzeugt mit werkzeug/Daten.java. Daten von GGG.",
        "# Name | Waffen | Skilltypen je Teil | erforderliche Typen | ausgeschlossene Typen | zusätzliche Typen | Familie"), rules(data));
    write("treffer.txt", List.of("# Aus Path of Building " + version + " (MIT), erzeugt mit werkzeug/Daten.java. Daten von GGG.",
        "# Skill | Multiplikator des Waffentreffers pro Gem-Stufe ab 1. Keine allgemeine DPS-Rechnung."), hits(data));
    if (args.length == 1) return;
    var tree = new Table(Files.readString(Path.of(args[1], "data.json"))).json();
    write("basen.txt", List.of(
        "# Grundtypen der Ausrüstung: Platz|Art|ab Level|Name|Wert ohne Zusätze (Waffen: Schaden je Sekunde, Rüstung: Rüstung + Ausweichen + doppelter Energieschild)|nur Waffen für Angriffe: Angriffe je Sekunde|mittlerer Treffer mit körperlichem Schaden|dasselbe mit Feuer, Kälte, Blitz und Chaos, wenn der Grundtyp das hat. Ganz hinten steht, wie viel Str, Dex und Int man zum Tragen braucht",
        "# Ein Strich heißt: zählt nicht als Vergleich. Quelle: Spieldaten aus Path of Building (" + version + "). Erzeugt mit werkzeug/Daten.java, nicht von Hand ändern."), bases(data));
    write("gemmen.txt", List.of(
        "# Gems aus Path of Building (" + version + ", MIT, Daten von GGG): Kennung | Name | Stufe, ab der ein Uncut Gem dafür reicht | Art (Skill, Support, Spirit). Bei Spirit Gems dahinter, was die erste Stufe verlangt: Level | Attribute | freier Spirit | Waffe, wenn das Gem eine bestimmte braucht.",
        "# Erzeugt mit werkzeug/Daten.java, nicht von Hand ändern."), gems(data));
    write("baum.txt", List.of(
        "# Passivbaum aus dem offiziellen Export von GGG (poe2-skilltree-export). Erzeugt mit werkzeug/Daten.java, nicht von Hand ändern.",
        "# id#Nummer | Name | Art (N = Notable, K = Keystone, J = Juwel, S = Start) | Ort im Baum (x,y) | Nachbarn (Zeilennummer ab 0) | Werte"), nodes(tree));
    var ring = new ArrayList<>(List.of("# Dauerhafte Boni im Ring um die Mitte des Passivbaums, als Vergleich für den Test FactsTest: Nummer | Name | Wirkung",
        "# Quelle: der offizielle Export des Passivbaums von GGG. Erzeugt mit werkzeug/Daten.java, nicht von Hand ändern."));
    ring.addAll(bonuses(tree));
    Files.write(Path.of("test/boni-ggg.txt"), ring);
    var areas = lua(data.resolve("WorldAreas.lua"));
    check("test/gebiete-pob.txt", old -> {
      var area = map(areas.get(old[0]));
      return area == null ? null : old[0] + " | " + area.get("baseName") + " | " + whole(area.get("level"));
    }, version);
    values(data, areas, version);
  }

  // Grundtypen

  private static List<String> bases(Path data) throws IOException {
    var lines = new ArrayList<String[]>();
    var seen = new HashSet<String>();
    try (var files = Files.list(data.resolve("Bases"))) {
      for (var file : files.sorted().toList())
        for (var value : lua(file).values()) {
          var base = map(value);
          String type = (String) base.get("type");
          String place = place(type, (String) base.get("subType"));
          // „Ring“ heißt nur ein Platzhalter. Gibt es einen Namen zweimal, ist der zweite ein alter Stand, den das Spiel nicht mehr vergibt.
          if (place != null && !type.equals(base.get("name")) && seen.add(type + base.get("name"))) lines.add(base(base, place, type));
        }
    }
    lines.sort(Comparator.<String[], String>comparing(l -> l[0]).thenComparing(l -> l[1]).thenComparing(l -> Integer.parseInt(l[2])).thenComparing(l -> l[3]));
    return lines.stream().map(l -> String.join("|", l)).distinct().toList();
  }

  private static String[] base(Map<String, Object> base, String place, String type) {
    var weapon = map(base.get("weapon"));
    var armour = map(base.get("armour"));
    var need = map(base.get("req"));
    var sub = base.get("subType");
    // Vier Arten Schild haben je eine eigene Verteidigung. Verglichen wird nach der, also „Shield Evasion“ und nicht „Buckler“.
    String group = "Warstaff".equals(sub) ? "Quarterstaff" : (SHIELDS.contains(type) ? "Shield" : type) + (sub == null || type.equals("Flask") ? "" : " " + sub);
    double hit = weapon == null ? 0 : (number(weapon.get("PhysicalMin")) + number(weapon.get("PhysicalMax"))) / 2;
    double other = 0;
    if (weapon != null) for (var part : weapon.entrySet()) if (part.getKey().matches("(?:Fire|Cold|Lightning|Chaos)(?:Min|Max)")) other += number(part.getValue()) / 2;
    double speed = weapon == null ? 0 : number(weapon.get("AttackRateBase"));
    double value = weapon != null ? hit * speed : armour == null ? 0 : number(armour.get("Armour")) + number(armour.get("Evasion")) + 2 * number(armour.get("EnergyShield"));
    // Was kein gewöhnlicher Fund ist, taugt nicht als Maßstab: versteckte Grundtypen, umgeschmiedete, solche mit eigenem Elementarschaden und die Kanone, die keine Munition verschießt.
    boolean isCommon = value > 0 && other == 0 && !("" + base.get("implicit")).contains("Cannot load") && base.get("hidden") == null && !((String) base.get("name")).matches("Rune(?:forged|mastered) .*");
    var line = new ArrayList<>(List.of(place, group, "" + (need == null ? 0 : whole(need.get("level"))), (String) base.get("name"), isCommon ? tenth(value) : "-"));
    if (hit + other > 0) line.addAll(List.of(short_(speed), tenth(hit)));
    if (other > 0) line.add(tenth(other));
    var needs = need == null ? List.<String>of() : List.of("str", "dex", "int").stream().filter(n -> whole(need.get(n)) > 0).map(n -> n.substring(0, 1).toUpperCase() + n.substring(1) + " " + whole(need.get(n))).toList();
    if (!needs.isEmpty()) line.add(String.join(", ", needs));
    return line.toArray(String[]::new);
  }

  private static String place(String type, String sub) {
    if (SHIELDS.contains(type)) return "zweithand";
    return switch (type) {
      case "Amulet" -> "amulett";
      case "Belt" -> "guertel";
      case "Body Armour" -> "brust";
      case "Boots" -> "stiefel";
      case "Charm" -> "charm";
      case "Flask" -> sub.equals("Life") ? "life-flask" : "mana-flask";
      case "Gloves" -> "handschuhe";
      case "Helmet" -> "helm";
      case "Jewel" -> "juwel";
      case "Ring" -> "ring";
      case "Focus", "Quiver" -> "zweithand";
      case "Bow", "Claw", "Crossbow", "Dagger", "Flail", "One Hand Axe", "One Hand Mace", "One Hand Sword", "Quarterstaff", "Sceptre", "Spear", "Staff", "Talisman", "Trap", "Two Hand Axe", "Two Hand Mace", "Two Hand Sword", "Wand" -> "waffe";
      default -> {
        if (!OTHERS.contains(type)) throw new IllegalStateException("Path of Building kennt eine neue Art Ausrüstung: " + type);
        yield null;
      }
    };
  }

  // Gems

  private static String words(Map<String, Object> skill, String key) {
    if (skill.get(key) == null) return "";
    return String.join(",", list(skill.get(key)).stream().map(Object::toString).map(s -> s.replace("SkillType.", "")).toList());
  }

  /** Nur die oberste Leveltabelle eines Angriffs. Bei Armbrüsten zählt der Schuss, nicht das Laden. */
  private static List<String> hits(Path data) throws IOException {
    var effects = new LinkedHashMap<String, Map<Integer, String>>();
    var row = Pattern.compile("^\\t\\t\\[(\\d+)\\] = \\{ .*?\\bbaseMultiplier = (\\d+(?:\\.\\d+)?),");
    for (String file : List.of("act_str", "act_dex", "act_int", "other")) {
      String id = "";
      boolean hit = false, levels = false;
      for (String line : Files.readAllLines(data.resolve("Skills/" + file + ".lua"))) {
        if (line.startsWith("skills[\"")) {
          id = line.split("\"")[1];
          hit = levels = false;
        }
        if (line.startsWith("\tskillTypes = ")) hit = line.contains("[SkillType.Attack] = true") && line.contains("[SkillType.Hit] = true")
            && !line.contains("[SkillType.CrossbowAmmoSkill]") && !line.contains("[SkillType.Minion]");
        if (line.startsWith("\tlevels = {")) levels = hit;
        if (line.startsWith("\t}") || line.startsWith("}")) levels = false;
        if (!levels) continue;
        var match = row.matcher(line);
        if (match.find()) effects.computeIfAbsent(id, k -> new TreeMap<>()).put(Integer.parseInt(match.group(1)), match.group(2));
      }
    }
    var out = new TreeMap<String, String>();
    for (var entry : lua(data.resolve("Gems.lua")).values()) {
      var gem = map(entry);
      if (gem.get("name") == null || gem.get("weaponRequirements") == null) continue;
      var effect = gem.get("grantedEffectId");
      if ("Crossbow".equals(gem.get("weaponRequirements")) && !effects.containsKey(effect))
        effect = gem.get("additionalGrantedEffectId1");
      var levels = effects.get(effect);
      if (levels == null || !levels.containsKey(1)) continue;
      var values = new ArrayList<String>();
      for (int i = 1; i <= 40 && levels.containsKey(i); i++) values.add(levels.get(i));
      out.merge(gem.get("name").toString(), String.join(",", values), (a, b) -> a.equals(b) ? a : "");
    }
    return out.entrySet().stream().filter(e -> !e.getValue().isBlank()).map(e -> e.getKey() + "|" + e.getValue()).toList();
  }

  /** Mehrteilige Skills bleiben getrennt. Nur gleichlautende Varianten mit identischen Regeln sind eindeutig. */
  private static List<String> rules(Path data) throws IOException {
    var skills = new LinkedHashMap<String, Object>();
    for (String file : List.of("act_str", "act_dex", "act_int", "other", "sup_str", "sup_int", "sup_dex")) {
      // Nur Typfelder auf der ersten Ebene. Die Berechnungsfunktionen in statSets werden nie ausgeführt.
      var rows = new ArrayList<String>();
      for (String line : Files.readAllLines(data.resolve("Skills/" + file + ".lua"))) {
        if (line.startsWith("skills[") || line.startsWith("}")) rows.add(line);
        else if (line.matches("\t(skillTypes|requireSkillTypes|excludeSkillTypes|addSkillTypes|gemFamily) = .*")) {
          if (!line.contains("}")) throw new IOException("Mehrzeilige Skillregel in " + file);
          rows.add(line);
        }
      }
      skills.putAll(new Table(String.join("\n", rows)).lua());
    }
    var rows = new TreeMap<String, String>();
    for (var entry : lua(data.resolve("Gems.lua")).values()) {
      var gem = map(entry);
      var main = map(skills.get(gem.get("grantedEffectId")));
      if (main == null || gem.get("name") == null) continue;
      String name = gem.get("name").toString();
      var parts = new ArrayList<String>();
      for (var key : gem.keySet()) if (key.equals("grantedEffectId") || key.startsWith("additionalGrantedEffectId")) {
        var effect = map(skills.get(gem.get(key)));
        if (effect == null || effect.get("skillTypes") == null) continue;
        var tags = map(effect.get("skillTypes"));
        parts.add(String.join(",", tags.keySet().stream().filter(t -> Boolean.TRUE.equals(tags.get(t))).toList()));
      }
      String row = String.join("|", name, gem.getOrDefault("weaponRequirements", "").toString(), String.join(";", parts),
          words(main, "requireSkillTypes"), words(main, "excludeSkillTypes"), words(main, "addSkillTypes"), words(main, "gemFamily"));
      rows.merge(name, row, (a, b) -> a.equals(b) ? a : "");
    }
    return rows.values().stream().filter(s -> !s.isBlank()).toList();
  }

  private static List<String> gems(Path data) throws IOException {
    var skills = new LinkedHashMap<String, Object>();
    for (String name : List.of("act_str", "act_dex", "act_int", "other")) skills.putAll(lua(data.resolve("Skills/" + name + ".lua")));
    var lines = new TreeMap<String, String>();
    for (var entry : lua(data.resolve("Gems.lua")).entrySet()) {
      var gem = map(entry.getValue());
      int tier = whole(gem.get("Tier"));
      var skill = map(skills.get(gem.get("grantedEffectId")));
      var types = skill == null ? null : map(skill.get("skillTypes"));
      boolean isSupport = "Support".equals(gem.get("gemType"));
      boolean isSpirit = !isSupport && types != null && types.containsKey("HasReservation") && map(gem.get("tags")).containsKey("persistent");
      var levels = skill == null ? null : map(skill.get("levels"));
      var first = levels == null ? null : map(levels.get("" + tier));
      String line = "|" + gem.get("name") + "|" + tier + "|" + (isSupport ? "Support" : isSpirit ? "Spirit" : "Skill");
      if (isSpirit && first != null && first.get("spiritReservationFlat") != null) {
        int level = whole(first.get("levelRequirement"));
        String weapon = gem.get("weaponRequirements") == null ? "" : "|" + ((String) gem.get("weaponRequirements")).replaceFirst("^Any ", "");
        line += "|" + level + "|" + attributes(gem, level) + "|" + whole(first.get("spiritReservationFlat")) + weapon;
      }
      // Build-Dateien nennen manche Gems anders als Path of Building. Beide Kennungen führen zum selben Gem.
      for (var key : new String[] {entry.getKey(), (String) gem.get("gameId")}) {
        String id = key.substring(key.lastIndexOf('/') + 1);
        lines.put(id, id + line);
      }
    }
    return List.copyOf(lines.values());
  }

  private static String attributes(Map<String, Object> gem, int level) {
    var out = new ArrayList<String>();
    for (String name : List.of("Str", "Dex", "Int")) {
      double share = number(gem.get("req" + name));
      long need = share == 0 ? 0 : Math.round((5 + (level - 3) * 1.7) * Math.pow(share / 100, 0.9)) + 4;
      if (need >= 8) out.add(need + " " + name);
    }
    return String.join(", ", out);
  }

  // Passivbaum

  private static List<String> nodes(Map<String, Object> tree) {
    var all = map(tree.get("nodes"));
    var order = new LinkedHashMap<String, Integer>();
    for (var group : map(tree.get("groups")).values())
      for (var id : list(map(group).get("nodes"))) {
        var node = map(all.get((String) id));
        if (node != null && node.get("ascendancyId") == null && node.get("id") != null && !isBonus(node)) order.putIfAbsent((String) id, order.size());
      }
    var lines = new ArrayList<String>();
    for (String id : order.keySet()) {
      var node = map(all.get(id));
      var next = new ArrayList<Integer>();
      for (String side : List.of("out", "in")) if (node.get(side) != null) for (var other : list(node.get(side))) if (order.containsKey(other) && !other.equals(id)) next.add(order.get(other));
      String art = node.get("classStartIndex") != null ? "S" : node.get("isKeystone") != null ? "K" : node.get("isNotable") != null ? "N" : node.get("isJewelSocket") != null ? "J" : "";
      String stats = node.get("stats") == null ? "" : list(node.get("stats")).stream().map(s -> plain((String) s)).collect(Collectors.joining(" / "));
      lines.add(node.get("id") + "#" + id + "|" + plain((String) node.get("name")) + "|" + art + "|" + (int) Math.rint(number(node.get("x"))) + "," + (int) Math.rint(number(node.get("y"))) + "|"
          + next.stream().distinct().sorted().map(String::valueOf).collect(Collectors.joining(",")) + "|" + stats);
    }
    return lines;
  }

  /** Die Boni der Kampagne stehen im Ring um die Mitte. Sie kosten keinen Punkt und gehören nicht zum Baum. */
  private static boolean isBonus(Map<String, Object> node) {
    return ("" + node.get("id")).startsWith("QuestFlagRewardPassive");
  }

  private static List<String> bonuses(Map<String, Object> tree) {
    var lines = new TreeMap<Integer, String>();
    map(tree.get("nodes")).forEach((id, value) -> {
      var node = map(value);
      if (isBonus(node)) lines.put(Integer.parseInt(id), id + " | " + node.get("name") + " | " + (map(node.get("stats")).isEmpty() ? "nach Wahl" : list(node.get("stats")).stream().map(s -> plain((String) s)).collect(Collectors.joining(" / "))));
    });
    return List.copyOf(lines.values());
  }

  /** Aus „[Attack|Attacks]“ wird „Attacks“, aus „[Critical]“ wird „Critical“. */
  private static String plain(String text) {
    return text.replaceAll("\\[(?:[^\\]|]*\\|)?([^\\]]*)]", "$1").replace("\n", " ");
  }

  // Vergleichswerte

  private interface Fresh {
    String line(String[] old);
  }

  /** Dieselben Zeilen wie bisher, aber mit den Werten aus den Spieldaten. Was es dort nicht mehr gibt, wird gemeldet. */
  private static void check(String file, Fresh fresh, String version) throws IOException {
    var out = new ArrayList<String>();
    for (String line : Files.readAllLines(Path.of(file))) {
      if (line.startsWith("#")) {
        out.add(line.replaceFirst("Path of Building [\\d.]+", "Path of Building " + version));
        continue;
      }
      String now = fresh.line(line.split(" \\| "));
      if (now == null) System.out.println(file + ": gibt es nicht mehr: " + line);
      else out.add(now);
    }
    Files.write(Path.of(file), out);
  }

  private static void values(Path data, Map<String, Object> areas, String version) throws IOException {
    var file = Path.of("test/werte-pob.txt");
    var out = new ArrayList<>(Files.readAllLines(file).stream().filter(l -> l.startsWith("#")).map(l -> l.replaceFirst("Path of Building [\\d.]+", "Path of Building " + version)).toList());
    var speed = new TreeMap<Integer, Integer>();
    for (var entry : lua(data.resolve("ModItem.lua")).entrySet())
      if (entry.getKey().matches("MovementVelocity\\d")) {
        var mod = map(entry.getValue());
        speed.put(Integer.parseInt(((String) mod.get("1")).replaceAll("\\D.*", "")), whole(mod.get("level")));
      }
    speed.forEach((percent, level) -> out.add("stiefel | " + percent + " | " + level));
    for (var value : lua(data.resolve("Bases/flask.lua")).values()) if (((String) map(value).get("name")).matches("\\w+ (?:Life|Mana) Flask")) out.add("flasche | " + map(value).get("name") + " | " + (map(map(value).get("req")).get("level") == null ? 1 : whole(map(map(value).get("req")).get("level"))));
    var bosses = new TreeMap<String, String>();
    var known = new HashSet<String>();
    for (String line : Files.readAllLines(DATA.resolve("atlas.txt"))) if (!line.startsWith("#")) known.add(line.split(" \\| ")[0].strip());
    areas.forEach((id, value) -> {
      var area = map(value);
      if (!known.contains(id)) {
        if (Boolean.TRUE.equals(area.get("isMap"))) System.out.println("atlas.txt: fehlt vielleicht: " + id + " | " + area.get("baseName"));
      } else if (area.get("bossVarieties") != null && !map(area.get("bossVarieties")).isEmpty())
        bosses.put(id, map(area.get("bossVarieties")).values().stream().map(String::valueOf).distinct().collect(Collectors.joining("; ")));
    });
    bosses.forEach((id, names) -> out.add("boss | " + id + " | " + names));
    Files.write(file, out);
  }

  // Lesen und Schreiben

  private static void write(String name, List<String> head, List<String> lines) throws IOException {
    var out = new ArrayList<>(head);
    out.addAll(lines);
    Files.write(DATA.resolve(name), out);
    System.out.println(name + ": " + lines.size() + " Zeilen");
  }

  private static Map<String, Object> lua(Path file) throws IOException {
    return new Table(Files.readString(file)).lua();
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> map(Object value) {
    return (Map<String, Object>) value;
  }

  private static List<Object> list(Object value) {
    return List.copyOf(map(value).values());
  }

  private static double number(Object value) {
    return value == null ? 0 : (Double) value;
  }

  private static int whole(Object value) {
    return (int) number(value);
  }

  private static String tenth(double value) {
    return String.format(Locale.ROOT, "%.1f", value);
  }

  private static String short_(double value) {
    return ("" + value).replaceFirst("\\.0$", "");
  }

  /** Liest Tabellen aus Lua und aus JSON. Listen werden zu Tabellen mit den Schlüsseln 1, 2, 3. Aufrufe wie mod(…) zählen nicht. */
  private static final class Table {
    private static final Pattern ENTRY = Pattern.compile("\\w+\\[\"([^\"]+)\"] = (?=\\{)");
    private static final Pattern KEY = Pattern.compile("(?:\\[\"([^\"]*+)\"]|\\[(?:\\w+\\.)?(\\w+)]|(\\w+))\\s*=(?!=)|\"((?:[^\"\\\\]|\\\\.)*+)\"\\s*:");
    private final String text;
    private int at;

    Table(String text) {
      this.text = text;
    }

    Map<String, Object> json() {
      return map(value());
    }

    /** Alle Zuweisungen der Form name["Schlüssel"] = { … } oder die eine Tabelle hinter return. */
    Map<String, Object> lua() {
      var all = new LinkedHashMap<String, Object>();
      while (true) {
        skip();
        if (at >= text.length()) return all;
        if (text.startsWith("return {", at)) {
          at += 7;
          return map(value());
        }
        var start = ENTRY.matcher(text).region(at, text.length());
        if (!start.lookingAt()) {
          at = text.indexOf('\n', at) < 0 ? text.length() : text.indexOf('\n', at);
          continue;
        }
        at = start.end();
        all.put(start.group(1), value());
      }
    }

    private Object value() {
      skip();
      char c = text.charAt(at);
      if (c == '{' || c == '[') return table(c == '{' ? '}' : ']');
      if (c == '"') return string();
      int from = at;
      while (at < text.length() && (Character.isLetterOrDigit(text.charAt(at)) || "_.-+".indexOf(text.charAt(at)) >= 0)) at++;
      if (at == from) throw new IllegalStateException("Unbekanntes Zeichen: " + text.substring(at, Math.min(text.length(), at + 80)));
      String word = text.substring(from, at);
      if (word.equals("function")) {
        // Ein Stück Programm. Es endet mit dem „end“, das so weit eingerückt ist wie sein Anfang.
        int line = text.lastIndexOf('\n', from) + 1;
        String indent = text.substring(line, from).replaceAll("\\S.*", "");
        at = text.indexOf("\n" + indent + "end", at) + indent.length() + 4;
        return null;
      }
      skip();
      if (at < text.length() && text.charAt(at) == '(') {
        at++;
        while (peek() != ')') {
          value();
          skip();
          if (text.charAt(at) == ',') at++;
        }
        at++;
        return null;
      }
      Object value = word.matches("-?[\\d.]+(?:[eE][-+]?\\d+)?") ? (Object) Double.valueOf(word) : word.equals("true") ? Boolean.TRUE : word.equals("false") ? Boolean.FALSE : word.equals("nil") || word.equals("null") ? null : word;
      // Rechnungen wie „1 / 60“ stehen nur in Teilen, die hier niemand braucht.
      while (at < text.length() && "/*+-".indexOf(text.charAt(at)) >= 0) {
        at++;
        value();
        value = null;
        skip();
      }
      return value;
    }

    private Map<String, Object> table(char end) {
      var out = new LinkedHashMap<String, Object>();
      int number = 0;
      at++;
      while (peek() != end) {
        String key = key();
        Object value = value();
        if (key == null) key = "" + ++number;
        if (value != null) out.put(key, value);
        skip();
        if (text.charAt(at) == ',' || text.charAt(at) == ';') at++;
      }
      at++;
      return out;
    }

    /** Der Schlüssel vor einem Wert, oder null in einer Liste: ["name"] = , [SkillType.Buff] = , [1] = , name = , "name": */
    private String key() {
      var key = KEY.matcher(text).region(at, text.length());
      if (!key.lookingAt()) return null;
      at = key.end();
      for (int i = 1; i <= 4; i++) if (key.group(i) != null) return key.group(i);
      return null;
    }

    private char peek() {
      skip();
      return text.charAt(at);
    }

    private String string() {
      var out = new StringBuilder();
      for (at++; text.charAt(at) != '"'; at++) {
        char c = text.charAt(at);
        if (c != '\\') {
          out.append(c);
          continue;
        }
        char next = text.charAt(++at);
        if (next == 'u') {
          out.append((char) Integer.parseInt(text.substring(at + 1, at + 5), 16));
          at += 4;
        } else out.append(next == 'n' ? '\n' : next == 't' ? '\t' : next);
      }
      at++;
      return out.toString();
    }

    private void skip() {
      while (at < text.length()) {
        if (Character.isWhitespace(text.charAt(at))) at++;
        else if (text.startsWith("--[[", at)) at = text.indexOf("]]", at) + 2;
        else if (text.startsWith("--", at)) at = text.indexOf('\n', at) < 0 ? text.length() : text.indexOf('\n', at);
        else return;
      }
    }
  }
}
