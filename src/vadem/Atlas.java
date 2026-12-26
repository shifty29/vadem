package vadem;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** Die Karten im Endgame: wie sie heißen, wer dort der Boss ist und was an ihnen besonders ist. */
final class Atlas {
  /** Kennung der Abschnitte in der Anleitung, die für jede Karte gelten statt für eine bestimmte. */
  static final String ANY = "Atlas";
  /** Zählt wie ein siebter Akt. */
  static final int ACT = 7;
  static final String TOWN = "G_Endgame_Town";
  private static final int BEFORE_FIRST_TIER = 64;
  private static final int MOST_TIERS = 16;

  record Chart(String id, String name, List<String> bosses, List<String> signs) {
    /** Steht hier ein Precursor Beacon? */
    boolean hasBeacon() {
      return signs.contains("turm");
    }

    /** Ist nach einem Tod Schluss? */
    boolean isSingleTry() {
      return signs.contains("einmal");
    }

    /** Wie oft man hier sterben darf, in Worten. Leer, wenn das nur auf dem Waystone steht. */
    String tries() {
      return isSingleTry() ? "Du hast nur einen Versuch. Stirbst du dort, ist die Karte verloren, egal was auf dem Waystone steht." : "";
    }

    /** Wird sie mit einem Waystone geöffnet? Nur dann sagt das Gebietslevel etwas über seine Stufe. */
    boolean needsWaystone() {
      return !signs.contains("fest");
    }
  }

  private final Map<String, Chart> charts = new HashMap<>();

  Atlas(Path file) throws IOException {
    for (String line : Files.readAllLines(file)) {
      if (line.isBlank() || line.startsWith("#")) continue;
      String[] parts = line.split("\\|", -1);
      charts.put(parts[0].strip(), new Chart(parts[0].strip(), parts[1].strip(), list(parts, 2, ";"), list(parts, 3, ",")));
    }
  }

  private static List<String> list(String[] parts, int index, String separator) {
    return parts.length <= index || parts[index].isBlank() ? List.of() : List.of(parts[index].strip().split(separator + "\\s*"));
  }

  /** Die Bosse aller Karten. */
  List<String> bosses() {
    return charts.values().stream().flatMap(c -> c.bosses().stream()).distinct().toList();
  }

  static boolean isHideout(String id) {
    return id.toLowerCase(Locale.ROOT).contains("hideout") && !id.startsWith("Map");
  }

  /** Alle Karten von A bis Z. Kommt dieselbe zweimal vor, etwa in der Hauptquest und danach, steht sie nur einmal da. */
  List<Chart> named() {
    var out = new TreeMap<String, Chart>();
    for (var chart : charts.values()) out.merge(chart.name(), chart, (a, b) -> a.id().length() <= b.id().length() ? a : b);
    return List.copyOf(out.values());
  }

  /** Steht dieses Gebiet in der Liste? Sonst sind Name und Stufe nur abgeleitet. */
  boolean isKnown(String id) {
    return charts.containsKey(id);
  }

  /** Die Karten, die beim ersten Tod verloren sind, mit ihrem Namen. */
  List<String> singleTries() {
    return charts.values().stream().filter(Chart::isSingleTry).map(Chart::name).distinct().sorted().toList();
  }

  /** Eine Karte, auch wenn sie nach einem Update des Spiels noch nicht in der Liste steht. */
  static boolean isMap(String id) {
    return id.startsWith("Map") || id.startsWith("EndgameDoodad_") || id.startsWith("Conquerors_") && id.contains("Endgame") || id.equals("IncursionHubEndgame");
  }

  /** Eine Kennung aus Path of Exile 1. Dort beginnen Gebiete mit einer Ziffer und Karten mit MapWorlds. */
  static boolean isFromFirstGame(String id) {
    return Character.isDigit(id.charAt(0)) || id.startsWith("MapWorlds");
  }

  /** Die Karte zu dieser Kennung. Zu einer unbekannten entsteht der Name aus der Kennung, etwa „Bone Pit“ aus MapBonePit_2. */
  Chart chart(String id) {
    var known = charts.get(id);
    if (known != null) return known;
    String name = id.replaceFirst("^(?:Map|Conquerors)_?", "").replaceFirst("_.*$", "").replaceAll("(?<=[a-z])(?=[A-Z])", " ");
    return new Chart(id, name.isEmpty() ? id : name, List.of(), List.of());
  }

  /** Das Gebietslevel einer Karte, die ein Waystone dieser Stufe öffnet. */
  static int level(int tier) {
    return BEFORE_FIRST_TIER + tier;
  }

  /** Die Stufe des Waystones, mit dem diese Karte geöffnet wurde, 0 wenn sie sich nicht sagen lässt. */
  int tier(String id, int level) {
    int tier = level - BEFORE_FIRST_TIER;
    return !isMap(id) || !chart(id).needsWaystone() || tier < 1 ? 0 : Math.min(tier, MOST_TIERS);
  }
}
