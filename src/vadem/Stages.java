package vadem;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ein Build in mehreren Stufen, für jeden Abschnitt des Spiels eine eigene Datei. So liefern viele Guides sie, oft zusammen in einem ZIP.
 * Vadem macht daraus einen einzigen Build, in dem jeder Eintrag nur für die Level seiner Stufe gilt. Ab wann eine Stufe gilt, steht in ihrem
 * Namen: „Level 15-28 (Act 2)“. Nennt eine kein Level, wechselt der Spieler selbst.
 */
record Stages(List<Stage> all) {
  /** Eine Stufe. from ist 0, wenn ihr Name kein Level verrät. */
  record Stage(String name, int from, Build build) {}

  /** Der Spieler nimmt ab diesem Level eine andere Stufe, als ihr Name sagt. */
  record Choice(int stage, int level) {}

  /** Ab diesem Level geht ein Akt los, wenn der Name nur ihn nennt. So teilen Guides für die Kampagne sie ein, und zu den Gebieten passt es auch. */
  private static final int[] ACTS = {0, 1, 15, 29, 45, 55, 60};
  private static final int MAPS = 65;
  private static final Pattern LEVEL = Pattern.compile("(?i)(?<![a-z])(?:levels?|lvls?|lv|l)[ .:]*(\\d{1,3})(?: *(?:-|–|to|bis) *(?:levels?|lvl|l)? *(\\d{1,3}))?");
  /** Nur die Zahlen, ganz vorn: „31-65 - Frozen Tipper“ oder „23+ Unarmed“. Eine Version wie „0.5“ ist kein Level. */
  private static final Pattern BARE = Pattern.compile("^([1-9]\\d{0,2})(?: *[-–] *([1-9]\\d{0,2})(?![\\d.])|\\+)");
  private static final Pattern ACT = Pattern.compile("(?i)(?<![a-z])(?:acts?|akte?) *([1-6])(?!\\d)");
  private static final Pattern LATE = Pattern.compile("(?i)interlude");
  private static final Pattern MAPS_TOO = Pattern.compile("(?i)end ?game|maps|mapping");
  private static final Pattern FIRST_MAPS = Pattern.compile("(?i)early.{0,3}(?:end ?game|maps|mapping)");

  /** Zwei Dateien gehören zusammen, wenn sie dieselbe Seite nennen, für dieselbe Klasse sind und jede sagt, welche Stufe sie ist. */
  static boolean belong(Build one, Build other) {
    return !one.link().isEmpty() && one.link().equals(other.link()) && one.type().equals(other.type()) && isStage(one) && isStage(other);
  }

  /** Warum diese Dateien kein gemeinsamer Build sein können: verschiedene Klassen oder verschiedene Guides. Fehlt die Angabe in einer, spricht nichts dagegen. Sonst leer. */
  static String clash(List<Build> parts) {
    var types = parts.stream().map(Build::type).filter(t -> !t.isEmpty()).distinct().toList();
    if (types.size() > 1) return "Builds für verschiedene Klassen: " + String.join(", ", types);
    var pages = parts.stream().map(b -> page(b.link())).filter(p -> !p.isEmpty()).distinct().toList();
    return pages.size() > 1 ? "Builds aus " + pages.size() + " verschiedenen Guides" : "";
  }

  /** Dieselbe Seite, egal mit welchem Anhang sie verlinkt ist. */
  private static String page(String link) {
    return link.replaceFirst("[?#].*$", "").replaceFirst("^https://www\\.", "https://").replaceFirst("/+$", "").toLowerCase();
  }

  static boolean isStage(Build build) {
    return from(build.name()) > 0 || MAPS_TOO.matcher(build.name()).find();
  }

  /** Bringt die Stufen in die Reihenfolge, in der man sie spielt. Was kein Level nennt, steht hinten und behält seine Reihenfolge. */
  static Stages of(List<Build> parts) {
    var sorted = parts.stream().sorted(Comparator.comparingInt((Build b) -> from(b.name()) == 0 ? Integer.MAX_VALUE : from(b.name())).thenComparingInt(b -> to(b.name()))).toList();
    var out = new ArrayList<Stage>();
    int last = 0;
    for (var part : sorted) {
      int from = from(part.name());
      // Zwei Fassungen desselben Abschnitts: Es gilt die erste, die andere nimmt nur, wer sie auswählt.
      boolean isTwin = from > 0 && !out.isEmpty() && from == from(sorted.get(out.size() - 1).name()) && to(part.name()) == to(sorted.get(out.size() - 1).name());
      if (isTwin) from = 0;
      // Zwei Stufen ab demselben Level: Die zweite folgt, wenn die erste zu Ende ist.
      if (from > 0 && from <= last) from = Math.max(last + 1, to(sorted.get(out.size() - 1).name()) + 1);
      if (from > 0) last = from;
      String label = label(part.name());
      out.add(new Stage(out.stream().anyMatch(s -> s.name().equals(label)) ? part.name() : label, from, part));
    }
    return new Stages(List.copyOf(out));
  }

  /** Die Stufe, die auf diesem Level gilt. Was der Spieler gewählt hat, gilt, bis nach ihrem Namen eine spätere dran ist. */
  int at(int level, Choice choice) {
    int now = named(level);
    if (choice == null || level < choice.level() || choice.stage() >= all.size()) return now;
    return now > Math.max(choice.stage(), named(choice.level())) ? now : choice.stage();
  }

  private int named(int level) {
    int now = 0;
    for (int i = 1; i < all.size(); i++) if (all.get(i).from() > 0 && all.get(i).from() <= level) now = i;
    return now;
  }

  /** Alle Stufen in einem Build. Einträge, die ihre Stufe nicht erreicht, fallen weg. */
  Build merged(Path file, String name, Choice choice) {
    var first = all.getFirst().build();
    var passives = new ArrayList<Build.Entry>();
    var skills = new ArrayList<Build.Entry>();
    var gear = new ArrayList<Build.Entry>();
    for (int from = 0; from <= Build.MAX_LEVEL; ) {
      int stage = at(from, choice);
      int to = from;
      while (to < Build.MAX_LEVEL && at(to + 1, choice) == stage) to++;
      var part = all.get(stage).build();
      int end = to == Build.MAX_LEVEL ? Integer.MAX_VALUE : to;
      passives.addAll(within(part.passives(), from, end));
      skills.addAll(within(part.skills(), from, end));
      gear.addAll(within(part.gear(), from, end));
      from = to + 1;
    }
    String type = all.stream().map(s -> s.build().type()).filter(t -> !t.isEmpty()).findFirst().orElse("");
    return new Build(file, name.isEmpty() ? title(first.name()) : name, first.author(), type, first.description(), first.link(), passives, skills, gear, this);
  }

  private static List<Build.Entry> within(List<Build.Entry> entries, int from, int to) {
    return entries.stream().filter(e -> e.from() <= to && e.to() >= from)
        .map(e -> new Build.Entry(e.id(), Math.max(from, e.from()), Math.min(to, e.to()), e.text(), e.set(), within(e.supports(), from, to))).toList();
  }

  /** Das erste Level, das der Name nennt, sonst der Anfang des Akts, sonst 0. */
  static int from(String name) {
    var level = level(name);
    if (level != null) return Math.clamp(Integer.parseInt(level.group(1)), 1, Build.MAX_LEVEL);
    var act = ACT.matcher(name);
    if (act.find()) return ACTS[Integer.parseInt(act.group(1))];
    return LATE.matcher(name).find() ? ACTS[5] : FIRST_MAPS.matcher(name).find() ? MAPS : 0;
  }

  private static Matcher level(String name) {
    for (var pattern : List.of(LEVEL, BARE)) {
      var match = pattern.matcher(name);
      if (match.find()) return match;
    }
    return null;
  }

  /** Wo der Name der Stufe aufhört: am ersten Strich, der nicht in einer Klammer steht. */
  private static int cut(String name) {
    int depth = 0;
    for (int i = 0; i < name.length(); i++) {
      if (name.charAt(i) == '(') depth++;
      if (name.charAt(i) == ')') depth--;
      if (depth <= 0 && i > 0 && name.startsWith(" - ", i)) return i;
    }
    return -1;
  }

  /** Das letzte Level, das der Name nennt, sonst das erste. */
  private static int to(String name) {
    var level = level(name);
    return level != null && level.group(2) != null ? Integer.parseInt(level.group(2)) : from(name);
  }

  /** „Level 15-28 (Act 2)“ aus „Level 15-28 (Act 2) - Ice Strike Monk“. */
  private static String label(String name) {
    int cut = cut(name);
    return cut < 1 ? name : name.substring(0, cut).strip();
  }

  /** Und „Ice Strike Monk“, ohne die Stufe und ohne die Version davor. */
  private static String title(String name) {
    int cut = cut(name);
    if (cut < 1) return name;
    String rest = name.substring(cut + 3).strip();
    while (cut(rest) > 0 && from(rest.substring(0, cut(rest))) > 0) rest = rest.substring(cut(rest) + 3).strip();
    rest = rest.replaceFirst("^\\[[^\\]]*] *", "");
    return rest.isEmpty() ? name : rest;
  }
}
