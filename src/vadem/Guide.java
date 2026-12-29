package vadem;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Die Anleitung aus den Textdateien eines Ordners: Abschnitte in Reihenfolge der Story, darin die Schritte. */
record Guide(List<Section> sections, List<String> signals, List<Step> callers, List<String> bosses, List<String> people, Map<Step, Step> finds, Areas areas, Atlas atlas, Language language) {
  /** So heißt ein Gebiet, das weder in der Anleitung noch in den Daten steht, zum Beispiel nach einem Update des Spiels. Die Kennung daneben hilft niemandem weiter. */
  static final String UNKNOWN = "Unbekanntes Gebiet";
  /** So begannen bis Version 1.14 gemerkte Sätze, deren Sprecher die Anleitung nicht nannte. */
  private static final String UNNAMED = "?: ";
  /** So schreibt das Spiel einen Erfolg ins Log. */
  private static final String ACHIEVED = "Achivement stored: ";
  private static final String STOPS = ".!?…,";
  /** So hebt das Spiel einzelne Wörter hervor: You <i>{will} fall. */
  private static final Pattern MARKUP = Pattern.compile("<\\w+>\\{([^{}]*)}");
  static final String HELP = "HILFE";
  static final String MANUAL = "HANDBUCH";
  static final String ENDGAME = "ENDGAME";
  /** Zu wem oder welcher Quest es mehr zu sagen gibt als die Schritte, in denen sie vorkommen. */
  static final String PEOPLE = "PERSONEN";
  private static final List<String> PAGES = List.of(HELP, MANUAL, ENDGAME, PEOPLE);
  private static final Pattern ZONES = Pattern.compile("gebiet ([\\w,]+)");
  /** Ein Uncut Gem als Belohnung, zum Beispiel „Skill Gem (Level 5)“. */
  private static final Pattern GEM = Pattern.compile("(Skill|Support|Spirit) Gem(?: \\(Level (\\d+)\\))?");

  enum Kind { STORY, LOHNT, KANN, LIGA }

  record Section(int index, String id, String name, Map<String, String> fields, List<Step> steps) {
    String get(String key) {
      return fields.getOrDefault(key, "");
    }

    boolean isTown() {
      return id.toLowerCase().endsWith("_town");
    }

    int act() {
      return actOf(id);
    }

    int level() {
      return get("level").isEmpty() ? 0 : Integer.parseInt(get("level"));
    }

    /** Das Gebietslevel in Worten. Manche Gebiete werden schwerer, je mehr der anderen Wege schon geschafft sind (Feld „steigt“). */
    String levelText() {
      return level() == 0 ? "" : (get("steigt").equals("ja") ? "ab Level " : "Level ") + level();
    }

    /** Hilfe, Handbuch und die Seiten zum Endgame gehören zu keinem Gebiet. */
    boolean isPlace() {
      return !PAGES.contains(id);
    }

    /** Gilt dieser Abschnitt für jede Karte statt für eine bestimmte? */
    boolean isAnyMap() {
      return id.equals(Atlas.ANY);
    }

    boolean hasStory() {
      return steps.stream().anyMatch(s -> s.kind() == Kind.STORY);
    }

    /** Die Gebiete außer Städten, die unter „wenn“ stehen, also die, nach denen dieser Abschnitt erst drankommt. */
    private List<String> after() {
      return !get("wenn").contains("gebiet ") ? List.of() : ZONES.matcher(get("wenn")).results().flatMap(m -> Stream.of(m.group(1).split(","))).filter(z -> !z.equals(id) && !z.toLowerCase().endsWith("_town")).distinct().toList();
    }
  }

  /** Was der Boss sagt, wie der Angriff dazu heißt und was man dann tut. */
  record Cue(List<String> lines, String name, String advice) {
    boolean isIn(String text) {
      return !spoken(text).isEmpty();
    }

    /** Welcher der Sätze in dieser Zeile steht, sonst leer. */
    String spoken(String text) {
      return lines.stream().filter(text::contains).findFirst().orElse("");
    }
  }

  /** Ein Symbol im Ring um das Bild der Klasse: Nummer im Passivbaum und Name im Spiel. */
  record Mark(int node, String name) {}

  record Step(Section section, Kind kind, String title, Map<String, String> fields) {
    String get(String key) {
      return fields.getOrDefault(key, "");
    }

    /** So heißt der Schritt für Vadem selbst, in Haken und Verweisen. In einer Übersetzung bleibt das der deutsche Titel (Feld „kennung“). */
    String id() {
      return get("kennung").isEmpty() ? title : get("kennung");
    }

    String key() {
      return section.id() + "/" + id();
    }

    /** Das Gebiet dazu, leer, wenn es keins gibt oder der Titel es schon nennt. */
    String place() {
      return !section.isPlace() || section.isAnyMap() || title.contains(section.name().replaceFirst("^The ", "")) ? "" : section.name();
    }

    boolean isBench() {
      return id().equals("Renly das Werkzeug geben");
    }

    boolean isStory() {
      return kind == Kind.STORY;
    }

    /** So heißt der Schritt, wenn der Kampf gewonnen ist: nur noch das, was offen ist (Feld „danach“). */
    String left() {
      return get("danach");
    }

    /** Fragt Vadem hier erst nach dem Sieg und dann nach dem Rest? Nur wo „frage“ allein den Kampf meint: „Ist The Beast besiegt?“. Sonst meint sie gleich beides. */
    boolean isWonFirst() {
      return isStory() && !left().isEmpty() && get("frage").endsWith(" besiegt?");
    }

    /** Was noch zu tun bleibt, wenn der Kampf gewonnen und die Belohnung noch nicht sicher ist (Feld „dann“). */
    String then() {
      return get("dann").split(" \\| ")[0];
    }

    /** Wonach Vadem dann noch fragt. */
    String thenQuestion() {
      return get("dann").substring(get("dann").indexOf(" | ") + 3);
    }

    /** Geht es in diesem Schritt um den Kampf gegen diesen Boss? */
    boolean isAbout(String boss) {
      return !get("boss").isEmpty() && id().contains(boss.startsWith("The ") ? boss.substring(4) : boss);
    }

    boolean isBonus() {
      return get("bonus").equals("ja");
    }

    /** Sätze, mit denen ein Boss seine Angriffe ankündigt, aus dem Feld „ansage“. */
    List<Cue> cues() {
      var out = new ArrayList<Cue>();
      for (String line : get("ansage").split("\n")) if (!line.isEmpty()) {
        String[] parts = line.split("\\s*\\|\\s*", 3);
        out.add(new Cue(List.of(parts[0].split(";\\s*")), parts[1], parts[2]));
      }
      return out;
    }

    /** Lässt sich dieser Schritt verfolgen? Die Hauptquest braucht das nicht, sie ist der Weg, der sonst gilt. Ein bloßer Rat in der Stadt ist auch kein Ziel. */
    boolean isChoice() {
      return !isStory() && section.isPlace() && section.act() > 0 && section.act() < Atlas.ACT && !(section.isTown() && get("lohn").isEmpty() && get("ziel").isEmpty());
    }

    /** Was der Schritt bringt, so kurz, dass es in eine Zeile passt. */
    String gain() {
      return get("lohn").replaceFirst("^(?:Weg zu|danach|dort|später|führt zu) ", "").replace(" im Passivbaum", "").replace("Punkten", "Punkte");
    }

    /** Gibt der Schritt sicher ein Uncut Gem dieser Sorte, das hoch genug ist? Steht kein Level dabei, zählt es als das kleinste. */
    boolean givesGem(String type, int level) {
      return GEM.matcher(get("lohn") + ", " + get("gem")).results().anyMatch(m -> m.group(1).equals(type) && (m.group(2) == null ? 1 : Integer.parseInt(m.group(2))) >= level);
    }

    /** Gibt es für diesen Schritt ein Buch mit Punkten? Geschafft ist er erst, wenn es gelesen ist. */
    boolean isBook() {
      return isBonus() && Guide.isBook(get("fertig"));
    }

    /** So heißt dieses Buch mit Punkten, wenn Vadem fragt, woher ein gelesenes war. */
    String origin() {
      return get("herkunft").split(" \\| ")[0];
    }

    /** Woran man im Spiel sieht, ob ein gelesenes Buch dieses war, leer, wenn es kein Buch ist. */
    String proof() {
      return get("herkunft").replaceFirst("^[^|]*\\|\\s*", "");
    }

    /** Die Symbole im Ring des Passivbaums, die zu diesem Bonus gehören, aus dem Feld „ring“. */
    List<Mark> marks() {
      var out = new ArrayList<Mark>();
      for (String mark : get("ring").split(";\\s*")) if (!mark.isEmpty()) out.add(new Mark(Integer.parseInt(mark.substring(0, mark.indexOf(' '))), mark.substring(mark.indexOf(' ') + 1)));
      return out;
    }

    @Override public boolean equals(Object other) {
      return other instanceof Step s && s.key().equals(key());
    }

    @Override public int hashCode() {
      return key().hashCode();
    }

    /** Kurz, denn Schritt und Gebiet enthalten sich gegenseitig. */
    @Override public String toString() {
      return key();
    }
  }

  /** Nummer des Akts aus Kennungen wie G2_10_1, für Karten und ihre Stadt die nach dem letzten Akt, sonst 0. */
  static int actOf(String id) {
    if (id.equals(Atlas.TOWN) || id.equals(Atlas.ANY) || Atlas.isMap(id)) return Atlas.ACT;
    return id.length() > 1 && id.charAt(0) == 'G' && Character.isDigit(id.charAt(1)) ? id.charAt(1) - '0' : 0;
  }

  List<Step> pages(String id) {
    return sections.stream().filter(s -> s.id().equals(id)).flatMap(s -> s.steps().stream()).toList();
  }

  /**
   * Die Pflichtschritte, die vor diesem Abschnitt der Kampagne geschafft sein müssen: der jeweils letzte aus den
   * Gebieten unter „wenn“, meist ein Kampf.
   */
  List<Step> before(Section section) {
    if (section.act() < 1 || section.act() >= Atlas.ACT) return List.of();
    return section.after().stream().flatMap(zone -> sections.stream().filter(s -> s.id().equals(zone) && s.index() < section.index()).flatMap(s -> s.steps().stream()).filter(Step::isStory)
        .reduce((a, b) -> b).stream()).toList();
  }

  /** Der Schritt, in dem man holt, was man hier abgibt, oder null. */
  Step findOf(Step delivery) {
    return finds.get(delivery);
  }

  /** Wo man einen Bonus holt. Bei einer Abgabe ist das der Ort des Fundstücks. */
  Section placeOf(Step bonus) {
    return finds.getOrDefault(bonus, bonus).section();
  }

  /** Wo man abgibt, was man in diesem Schritt holt, oder null. */
  Step deliveryOf(Step find) {
    return finds.entrySet().stream().filter(e -> e.getValue().equals(find)).map(Map.Entry::getKey).findFirst().orElse(null);
  }

  /** Was vor diesem Schritt dran ist (Felder „vorher“ und „fund“) und zuletzt er selbst. */
  List<Step> chain(Step goal) {
    var out = new ArrayList<Step>();
    for (String title : goal.get("vorher").split(" \\| ")) if (!title.isEmpty()) out.add(titled(title, goal.section().act()));
    if (finds.containsKey(goal)) out.add(finds.get(goal));
    out.add(goal);
    return out;
  }

  private Step titled(String title, int act) {
    return sections.stream().filter(s -> s.act() == act).flatMap(s -> s.steps().stream()).filter(s -> s.id().equals(title)).findFirst().orElseThrow(() -> new IllegalStateException("Unbekannt unter „vorher“: " + title));
  }

  /** Worum es in diesem Schritt eigentlich geht: der Bonus oder die Abgabe, zu der er führt, sonst er selbst. */
  Step goalOf(Step step) {
    var delivery = deliveryOf(step);
    if (delivery != null) return delivery;
    return sections.stream().filter(s -> s.act() == step.section().act()).flatMap(s -> s.steps().stream()).filter(s -> s.isBonus() && !s.get("vorher").isEmpty() && chain(s).contains(step)).findFirst().orElse(step);
  }

  /** So heißt ein Ziel in einem Satz: das Feld „ziel“, sonst der Boss, sonst was es gibt, sonst der Titel in Anführungszeichen. */
  String nameOf(Step goal) {
    if (!goal.get("ziel").isEmpty()) return goal.get("ziel");
    String boss = boss(goal);
    return !boss.equals(goal.title()) ? boss : goal.gain().startsWith("+") ? goal.gain() : "„" + goal.title() + "“";
  }

  /** Die Liga, zu der alle Schritte der Art LIGA gehören, aus dem Feld „liga“. Beim Ligawechsel steht sie nur an dieser einen Stelle. */
  String league() {
    return pages(PEOPLE).stream().map(s -> s.get("liga")).filter(l -> !l.isEmpty()).findFirst().orElse("");
  }

  /** Steht unter „wenn“ auch ein Satz des Bosses, gilt der Kampf als gewonnen, solange man darin nicht gestorben ist. */
  static boolean trusts(Section section) {
    return spoken(section.get("wenn")).findAny().isPresent();
  }

  /** Reicht für das, was nach diesem Kampf kommt, schon ein Satz des Bosses? */
  boolean isTrusted(Step fight) {
    return sections.stream().anyMatch(s -> trusts(s) && before(s).contains(fight));
  }

  /** Hier fragt Vadem, wie ein Kampf ausging: in der Stadt und in Gebieten, von denen mehrere Kämpfe abgehen. */
  boolean asksIn(String zone) {
    return sections.stream().anyMatch(s -> s.id().equals(zone) && (s.isTown() || s.steps().stream().anyMatch(x -> x.isStory() && !x.get("mit").isEmpty())));
  }

  /** Kündigt ein Boss mit diesem Satz einen Angriff an? Es zählen nur seine eigenen Ansagen. */
  boolean isCue(String text) {
    String boss = speaker(text);
    return !boss.isEmpty() && callers.stream().anyMatch(s -> s.isAbout(boss) && s.cues().stream().anyMatch(c -> c.isIn(text)));
  }

  /** Gegen wen es in diesem Schritt geht, sonst sein Titel. */
  String boss(Step step) {
    return bosses.stream().filter(step::isAbout).findFirst().orElse(step.title());
  }

  /** Welcher Boss diese Zeile sagt, mit dem kurzen Namen aus der Anleitung, sonst leer. Im Log steht oft noch ein Beiname dahinter. */
  String speaker(String text) {
    int colon = text.indexOf(": ");
    if (colon < 1) return "";
    String name = text.substring(0, colon);
    return bosses.stream().filter(b -> isNamed(name, b)).findFirst().orElse("");
  }

  /** Heißt er so, vielleicht mit einem Beinamen dahinter? „Viperfan“ ist nicht „Viper“. */
  private static boolean isNamed(String name, String known) {
    return name.startsWith(known) && (name.length() == known.length() || " ,".indexOf(name.charAt(known.length())) >= 0);
  }

  /** Wie {@link #speaker(String)}, aber nur, wenn man in diesem Gebiet gegen ihn kämpft. Anderswo ist es ein Spieler, der so heißt. In einer Karte zählen alle Bosse des Endgames. */
  String speaker(String text, String zone) {
    String boss = speaker(text);
    if (boss.isEmpty()) return "";
    boolean here = sections.stream().filter(s -> s.id().equals(zone) || Atlas.isMap(zone) && s.act() == Atlas.ACT).flatMap(s -> s.steps().stream()).anyMatch(s -> s.isAbout(boss));
    return here ? boss : "";
  }

  /** Meldet das Spiel hier, dass ein Buch mit Punkten gelesen wurde? Dazu kommt noch eine Zeile für die Punkte der Waffensets, sie zählt nicht noch einmal. */
  static boolean isBook(String text) {
    return text.contains("You have received 2 Passive Skill Points");
  }

  /** Alle Bücher mit Punkten im Passivbaum. */
  Stream<Step> books() {
    return sections.stream().flatMap(s -> s.steps().stream()).filter(Step::isBook);
  }

  /** Fragt die Anleitung nach diesem Satz? */
  boolean asks(String text) {
    return signals.stream().anyMatch(s -> says(text, s));
  }

  /**
   * Steht dieses Signal in der Zeile? Nennt es einen Sprecher („Name: Satz“), muss er es auch sein, vielleicht mit einem Beinamen dahinter,
   * und der Satz darf nach dem Signal nicht weitergehen. Was früher ohne Namen gespeichert wurde, gilt weiter. Ein Signal ohne Sprecher
   * ist eine Meldung des Spiels und gilt nicht, wenn jemand es sagt.
   */
  static boolean says(String text, String signal) {
    int name = signal.indexOf(": ");
    text = MARKUP.matcher(text).replaceAll("$1");
    int colon = text.indexOf(": ");
    if (name < 1) return signal.endsWith(":") ? text.startsWith(signal) : (colon < 1 || text.startsWith(ACHIEVED)) && text.contains(signal);
    if (colon < 1) return false;
    String words = text.substring(colon + 2);
    String wanted = signal.substring(name + 2);
    if (text.startsWith(UNNAMED)) return hasClause(wanted, words);
    return isNamed(text.substring(0, colon), signal.substring(0, name)) && hasClause(words, wanted);
  }

  /** Kommt der gesuchte Teil als ganzer Satz oder Satzteil vor? „endures…“ ist nicht „endures within…“. */
  private static boolean hasClause(String words, String wanted) {
    for (int at = words.indexOf(wanted); at >= 0; at = words.indexOf(wanted, at + 1)) {
      int end = at + wanted.length();
      boolean opens = at == 0 || at > 1 && words.charAt(at - 1) == ' ' && STOPS.indexOf(words.charAt(at - 2)) >= 0;
      boolean closes = end == words.length() || wanted.isEmpty() || STOPS.indexOf(words.charAt(end)) >= 0 || STOPS.indexOf(words.charAt(end - 1)) >= 0 && words.charAt(end) == ' ';
      if (opens && closes) return true;
    }
    return false;
  }

  /**
   * Was eine Zeile sagt, nur mit Worten aus der Anleitung: wer von der Story sprach und nach welchem Satz sie fragt. Namen von
   * Spielern und alles, was Vadem nicht kennt, kommen darin nicht vor.
   */
  String outline(String text) {
    if (text.startsWith("#")) return text;
    String known = signals.stream().filter(s -> says(text, s)).max(Comparator.comparingInt(String::length)).orElse("andere Meldung");
    int colon = text.indexOf(": ");
    if (colon < 1 || known.contains(": ")) return known;
    String name = text.substring(0, colon).replaceFirst("^The ", "");
    return people.stream().filter(p -> isNamed(name, p)).max(Comparator.comparingInt(String::length)).map(p -> p + ": ").orElse("") + known;
  }

  /** Der heutige Schlüssel eines Schritts, auch wenn er beim Abhaken noch anders hieß (Feld „hiess“). Wurden aus einem Schritt mehrere, gilt der Klick für alle. */
  List<String> currentKeys(String key) {
    var out = sections.stream().filter(s -> key.startsWith(s.id() + "/")).flatMap(s -> s.steps().stream()).filter(s -> key.equals(s.section().id() + "/" + s.get("hiess"))).map(Step::key).toList();
    return out.isEmpty() ? List.of(key) : out;
  }

  /** Gehört dieses Gebiet zu einer Aufstiegsprüfung? Dort spielt ein Schritt, der sonst in der Stadt oder im Vorraum steht. */
  boolean isTrial(String zone) {
    String name = areas.name(zone);
    return !name.isEmpty() && sections.stream().flatMap(s -> s.steps().stream()).anyMatch(s -> s.get("ort").equals(name));
  }

  /** Der erste Abschnitt dieses Gebiets, null wenn die Anleitung es nicht kennt. */
  Section section(String id) {
    return sections.stream().filter(s -> s.id().equals(id)).findFirst().orElse(null);
  }

  String nameOf(String id) {
    String other = areas.name(id);
    return sections.stream().filter(s -> s.id().equals(id)).map(Section::name).findFirst().orElseGet(() -> !other.isEmpty() ? other : Atlas.isMap(id) ? atlas.chart(id).name() : id.isEmpty() ? "" : UNKNOWN);
  }

  /** Alle Seiten, die zu keinem Gebiet gehören: Handbuch, Hilfe und alles nach der Kampagne. */
  List<Step> allPages() {
    return Stream.of(MANUAL, HELP, ENDGAME).flatMap(id -> pages(id).stream()).toList();
  }

  static List<Path> files(Path folder) throws IOException {
    try (var list = Files.list(folder)) {
      return list.filter(f -> f.getFileName().toString().endsWith(".txt")).sorted().toList();
    }
  }

  static Guide load(Path folder) throws IOException {
    var sections = new ArrayList<Section>();
    for (Path file : files(folder)) {
      Section section = null;
      Step step = null;
      int number = 0;
      for (String raw : Files.readAllLines(file)) {
        number++;
        String line = raw.strip();
        if (line.isEmpty() || line.startsWith("#")) continue;
        String where = file.getFileName() + ", Zeile " + number + ": ";
        if (line.startsWith("== ")) {
          String[] parts = split(line.substring(3), where);
          section = new Section(sections.size(), parts[0], parts[1], new LinkedHashMap<>(), new ArrayList<>());
          sections.add(section);
          step = null;
        } else if (line.startsWith("- ") && section != null) {
          String[] parts = split(line.substring(2), where);
          step = new Step(section, kind(parts[0], where), parts[1], new LinkedHashMap<>());
          section.steps().add(step);
        } else {
          int colon = line.indexOf(':');
          if (colon < 0) throw new IOException(where + "nicht verstanden");
          String key = line.substring(0, colon).strip();
          String value = line.substring(colon + 1).strip();
          if (step != null) step.fields().merge(key, value, (a, b) -> a + "\n" + b);
          else if (section != null) section.fields().put(key, value);
          else throw new IOException(where + "gehört zu keinem Gebiet");
        }
      }
    }
    return new Guide(sections, signals(sections), sections.stream().flatMap(s -> s.steps().stream()).filter(s -> !s.get("ansage").isEmpty()).toList(), bosses(folder.resolveSibling("daten").resolve("namen.txt"), sections),
        people(folder.resolveSibling("daten").resolve("namen.txt")), finds(sections), new Areas(folder.resolveSibling("daten").resolve("gebiete.txt")), new Atlas(folder.resolveSibling("daten").resolve("atlas.txt")),
        new Language(folder.resolveSibling("daten").resolve("spielsprachen.txt")));
  }

  /** Zu jeder Abgabe der Schritt mit dem Fund, aus dem Feld „fund“. */
  private static Map<Step, Step> finds(List<Section> sections) throws IOException {
    var out = new LinkedHashMap<Step, Step>();
    for (var section : sections) for (var step : section.steps()) {
      String title = step.get("fund");
      if (title.isEmpty()) continue;
      out.put(step, sections.stream().filter(s -> s.index() <= section.index() && s.act() == section.act()).flatMap(s -> s.steps().stream()).filter(s -> s.id().equals(title)).findFirst()
          .orElseThrow(() -> new IOException("Zu „" + step.key() + "“ fehlt der Fund: " + title)));
    }
    return out;
  }

  /** Die kurzen Namen aller, gegen die man in einem Schritt kämpft, lange zuerst. Manche sind sonst eine Person der Story, bei ihnen muss es ausdrücklich dastehen. */
  private static List<String> bosses(Path file, List<Section> sections) throws IOException {
    var fights = sections.stream().flatMap(s -> s.steps().stream()).filter(s -> !s.get("boss").isEmpty()).toList();
    var out = new ArrayList<String>();
    for (String line : Files.readAllLines(file)) {
      boolean person = line.startsWith("person:");
      if (!person && !line.startsWith("boss:")) continue;
      for (String part : line.substring(line.indexOf(':') + 1).split(",")) {
        String name = part.strip();
        if (!name.isEmpty() && Character.isUpperCase(name.charAt(0)) && fights.stream().anyMatch(s -> s.isAbout(name) && (!person || s.id().contains(name + " töten")))) out.add(name);
      }
    }
    return out.stream().distinct().sorted(Comparator.comparingInt(String::length).reversed()).toList();
  }

  /** Alle Personen und Bosse der Story, ohne „The“ davor. */
  private static List<String> people(Path file) throws IOException {
    return Files.readAllLines(file).stream().filter(l -> l.startsWith("person:") || l.startsWith("boss:")).flatMap(l -> Stream.of(l.substring(l.indexOf(':') + 1).split(",")))
        .map(n -> n.strip().replaceFirst("^The ", "")).filter(n -> !n.isEmpty() && Character.isUpperCase(n.charAt(0))).distinct().toList();
  }

  /** Alle Sätze des Spiels, nach denen die Anleitung fragt. Was ein Boss ruft, kommt über seinen Namen dazu. */
  private static List<String> signals(List<Section> sections) {
    var fields = new ArrayList<String>();
    for (var section : sections) {
      fields.add(section.get("wenn"));
      fields.add(section.get("zaehlt"));
      for (var step : section.steps()) fields.addAll(List.of(step.get("wenn"), step.get("fertig"), step.get("zwischen"), step.get("zaehler")));
    }
    return fields.stream().flatMap(Guide::spoken).distinct().toList();
  }

  /** Die Sätze des Spiels in einem Signal, ohne betretene Gebiete, Stufen von Karten und andere Schritte. */
  private static Stream<String> spoken(String signals) {
    return Stream.of(signals.split("\\|\\||&&|->")).map(s -> s.strip().replaceFirst("^(?:hier |kampagne |in \\S+ )", "").replaceFirst("^\\d+x ", ""))
        .filter(s -> !s.isEmpty() && !s.startsWith("gebiet ") && !s.startsWith("stufe ") && !s.startsWith("geschafft "));
  }

  private static String[] split(String text, String where) throws IOException {
    String[] parts = text.split("\\|", 2);
    if (parts.length < 2) throw new IOException(where + "hier fehlt ein |");
    return new String[] {parts[0].strip(), parts[1].strip()};
  }

  private static Kind kind(String name, String where) throws IOException {
    for (Kind kind : Kind.values()) if (kind.name().equals(name)) return kind;
    throw new IOException(where + "unbekannte Art " + name);
  }
}
