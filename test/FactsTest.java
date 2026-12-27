package vadem;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Vergleicht Angaben in der Anleitung mit den Spieldaten und mit dem, womit das Programm rechnet. */
public class FactsTest {
  /** Hier steht in der Anleitung noch das Level aus einem Guide. Welches stimmt, zeigt erst das Spiel. */
  private static final String UNSURE_LEVEL = "MapUberBoss_StoneCitadel_Quest";
  private static final Pattern WAY = Pattern.compile("^(?:Eingang|Ausgang|Abstieg|Weiter|Durch) (?:zu|zum|zur|zu den|in die|ins) (.+?)(?: finden)?$");

  public static void main(String[] args) throws Exception {
    var guide = Guide.load(Path.of("programm/anleitung"));
    var tiers = new Tiers(Path.of("programm/daten/stufen.txt"));
    areas(guide);
    ways(guide);
    hints(guide);
    signals(guide);
    resistances(guide, tiers);
    merchants(guide, tiers);
    numbers(guide);
    gems(guide);
    values(guide, tiers);
    bonuses(guide);
    waystones(guide);
    finishes(guide);
    keys();
    places(guide);
    words(guide);
    System.out.println("Alles stimmt");
  }

  private static void none(List<String> bad, String what) {
    Checks.check(bad.isEmpty(), what + (bad.isEmpty() ? "" : " " + bad));
  }

  /** Die Zeilen einer Vergleichsdatei, schon in ihre Teile zerlegt. */
  private static List<String[]> table(String file) throws Exception {
    return Files.readAllLines(Path.of("test", file)).stream().filter(l -> !l.isBlank() && !l.startsWith("#")).map(l -> l.split(" \\| ")).toList();
  }

  /** Bosse der Karten, Stufen der Flaschen und Lauftempo der Stiefel gegen die Spieldaten. */
  private static void values(Guide guide, Tiers tiers) throws Exception {
    var bad = new ArrayList<String>();
    int bosses = 0;
    for (var line : table("werte-pob.txt")) switch (line[0]) {
      case "boss" -> {
        bosses++;
        var known = guide.atlas().chart(line[1]).bosses().stream().map(String::toLowerCase).sorted().toList();
        var real = Stream.of(line[2].split(";")).map(b -> b.strip().toLowerCase()).distinct().sorted().toList();
        if (!known.equals(real)) bad.add(line[1] + " hat " + line[2] + " statt " + known);
      }
      case "flasche" -> {
        int level = Integer.parseInt(line[2]);
        String name = line[1].split(" ")[0];
        if (!tiers.flaskName(level).equals(name) || level > 1 && tiers.flaskName(level - 1).equals(name)) bad.add(line[1] + " ab Level " + level + ", hier " + tiers.flaskName(level));
      }
      case "stiefel" -> {
        int level = Integer.parseInt(line[2]);
        int percent = Integer.parseInt(line[1]);
        // Die letzte Stufe braucht Gegenstandslevel 82. So hoch sind die Karten der Hauptquest nicht, deshalb nennt Vadem sie nicht.
        if (level <= 65 && (tiers.bootSpeed(level) != percent || level > 1 && tiers.bootSpeed(level - 1) >= percent)) bad.add(percent + " % Lauftempo ab Level " + level + ", hier " + tiers.bootSpeed(level) + " %");
      }
      default -> bad.add("Unbekannte Zeile: " + line[0]);
    }
    Checks.check(bosses > 150, bosses + " Karten zum Vergleichen");
    none(bad, "Bosse, Flaschen und Lauftempo wie in den Spieldaten");
  }

  /** Jeder Bonus im Ring des Passivbaums, den GGG nennt, steht in der Anleitung, unter derselben Nummer und mit derselben Zahl. */
  private static void bonuses(Guide guide) throws Exception {
    var bad = new ArrayList<String>();
    var rings = new HashMap<String, Guide.Step>();
    for (var section : guide.sections()) for (var step : section.steps()) for (String ring : step.get("ring").split(";")) if (!ring.isBlank()) rings.put(ring.strip(), step);
    String pages = guide.pages(Guide.ENDGAME).stream().map(s -> s.fields().toString()).toList().toString();
    var real = table("boni-ggg.txt");
    for (var line : real) {
      var step = rings.remove(line[0] + " " + line[1]);
      String number = line[2].replaceFirst("^\\D*(\\d+).*$", "$1");
      if (step == null ? !pages.contains(line[1]) || !pages.contains(number) : !line[2].equals("nach Wahl") && !step.get("lohn").contains("+" + number + " ")) bad.add(String.join(" | ", line));
    }
    for (String left : rings.keySet()) bad.add("nur in der Anleitung: " + left);
    none(bad, real.size() + " Boni im Ring wie bei GGG");
  }

  /** Jeder verlangte Waystone steht mit Quelle in der Liste, und der Satz nennt dieselbe Stufe wie die Angabe, mit der Vadem rechnet. */
  private static void waystones(Guide guide) throws Exception {
    var known = new HashMap<String, String>();
    for (var line : table("waystones.txt")) if (line[2].contains(".")) known.put(line[0], line[1]);
    var bad = new ArrayList<String>();
    var asked = guide.sections().stream().filter(s -> !s.get("waystone").isEmpty()).toList();
    for (var section : asked) {
      if (!section.get("waystone").equals(known.get(section.id()))) bad.add(section.name() + ": " + section.get("waystone") + " statt " + known.get(section.id()));
      if (!section.get("hin").contains("Waystone ab Stufe " + section.get("waystone") + ".")) bad.add(section.name() + ": " + section.get("hin"));
    }
    Checks.check(asked.size() == known.size(), asked.size() + " Karten verlangen eine Stufe");
    none(bad, "Verlangte Waystones wie in den Quellen");
  }

  /** An einem Ausgang steht nichts Überflüssiges. */
  private static void finishes(Guide guide) {
    var route = new Route(guide, new Progress(guide));
    var bad = new ArrayList<String>();
    int compared = 0;
    for (var section : guide.sections()) for (var step : section.steps()) {
      if (!Route.isWayOut(step)) continue;
      compared++;
      // Der Schritt endet im nächsten Gebiet. Das versteht sich, außer es gibt vorher noch etwas zu sehen.
      String text = route.finish(step);
      if (text.startsWith("Sobald du in ") || text.startsWith("Rechts in der Questliste")) bad.add(step.key() + ": " + text);
    }
    Checks.check(compared > 30, compared + " Ausgänge");
    none(bad, "Kein Ausgang erklärt, dass er in das nächste Gebiet führt");
  }

  /** Die Website nennt die Tasten, die ohne eigene Wahl gelten. */
  private static void keys() throws Exception {
    var settings = new Settings(new Storage(Files.createTempDirectory("vadem-tasten")), new Messages());
    var keys = new Keys(settings, k -> { }, p -> { }, () -> { });
    String help = Files.readString(Path.of("website/de/hilfe.html"));
    String wanted = "F" + keys.number("karte") + " für die Karte, F" + keys.number("anleitung") + " für die Anleitung";
    Checks.check(help.contains(wanted), "Hilfe auf der Website: " + wanted);
    String manual = String.join(" ", Files.readAllLines(Path.of("programm/anleitung/handbuch.txt"))) + String.join(" ", Files.readAllLines(Path.of("programm/anleitung/hilfe.txt")));
    Checks.check(Pattern.compile("F(\\d+)").matcher(manual).results().allMatch(m -> List.of("gegenstand", "karte", "anleitung").stream().anyMatch(k -> m.group(1).equals("" + keys.number(k)))), "Handbuch und Hilfe nennen nur die voreingestellten Tasten");
    Checks.check(manual.contains("F" + keys.number("anleitung") + " blendet das Fenster aus und ein, F" + keys.number("karte") + " die Karte, F" + keys.number("gegenstand") + " prüft"), "und jede für das Richtige");
  }

  /** Orte, die auf einer Skizze anders heißen dürfen als ein Gebiet, weil sie kein eigenes sind. */
  private static final List<String> OWN_NAMES = List.of("", "Treppe", "Treppe 2", "Memorial Gate", "The Heart of Keth", "Seitentür", "Passageway", "Lightless Passage");

  /** Ein Ausgang heißt wie das Gebiet dahinter, sonst findet ihn der goldene Ring nicht. Und zu jedem benannten Ort sagt die Anleitung etwas. */
  private static void places(Guide guide) throws Exception {
    var maps = new Maps(Path.of("programm/daten/karten.txt"));
    var names = guide.sections().stream().map(Guide.Section::name).toList();
    var route = new Route(guide, new Progress(guide));
    var bad = new ArrayList<String>();
    var silent = new ArrayList<String>();
    int exits = 0;
    int others = 0;
    for (String id : guide.sections().stream().map(Guide.Section::id).distinct().toList()) {
      var steps = guide.pages(id);
      String text = steps.stream().map(s -> s.title() + " " + String.join(" ", s.fields().values())).collect(Collectors.joining(" "));
      for (var sketch : maps.of(id)) for (var place : sketch.places()) {
        if (List.of("eingang", "treppe").contains(place.type())) {
          exits++;
          if (!names.contains(place.name()) && !OWN_NAMES.contains(place.name())) bad.add(guide.nameOf(id) + ": " + place.name());
        } else if (!List.of("start", "wegpunkt", "checkpoint", "punkt").contains(place.type())) {
          others++;
          boolean told = !place.name().isEmpty() && text.contains(place.name().replaceFirst("^The ", ""));
          if (!told && steps.stream().noneMatch(s -> route.targets(s, sketch).contains(place))) silent.add(guide.nameOf(id) + ": " + place.type() + " " + place.name());
        }
      }
    }
    none(bad, exits + " Ausgänge auf den Skizzen heißen wie ihr Gebiet");
    none(silent, others + " Orte auf den Skizzen, zu jedem sagt die Anleitung etwas");
  }

  /** Was es in Gebieten und Karten gibt, erklärt „Begriffe von A bis Z“, und die Legende erklärt ein Wort nicht mit sich selbst. */
  private static void words(Guide guide) throws Exception {
    var terms = new Terms(Path.of("programm/daten/begriffe.txt"), new Bases(Path.of("programm/daten/basen.txt"), Path.of("programm/daten/gegenstaende.txt"))).all();
    var missing = Stream.of("Abyss", "Breach", "Delirium", "Expedition", "Honour", "Ritual", "Shrine", "Strongbox", "Verisium").filter(w -> terms.stream().noneMatch(t -> t.name().equals(w))).toList();
    none(missing, "Mechaniken stehen im Verzeichnis");
    String legend = MapWindow.SIGNS.stream().filter(s -> s.type().equals("spalte")).map(MapWindow.Sign::meaning).findFirst().orElseThrow();
    Checks.check(legend.matches("Abyss: .{15,}"), "Die Legende sagt, was ein Abyss ist: " + legend);
    Checks.check(Files.readString(Path.of("website/de/texte.txt")).contains("zeichen.spalte: " + legend), "Auf der Website steht dasselbe");
  }

  private static void areas(Guide guide) throws Exception {
    var names = new HashMap<String, String[]>();
    for (String line : Files.readAllLines(Path.of("test/gebiete-pob.txt"))) if (!line.startsWith("#")) names.put(line.split(" \\| ")[0], line.split(" \\| "));
    var bad = new ArrayList<String>();
    int compared = 0;
    for (var section : guide.sections()) {
      var data = names.get(section.id());
      if (data == null) continue;
      compared++;
      if (!section.name().replaceFirst("^The ", "").equals(data[1].replaceFirst("^The ", ""))) bad.add(section.id() + " heißt " + data[1]);
      if (section.level() > 0 && section.level() != Integer.parseInt(data[2]) && !section.id().equals(UNSURE_LEVEL)) bad.add(section.name() + " hat Level " + data[2]);
    }
    for (var section : guide.sections()) if (section.act() > 0 && section.isPlace() && !section.isAnyMap() && !names.containsKey(section.id()) && !section.id().equals(Atlas.TOWN)) bad.add(section.id() + " fehlt in den Spieldaten");
    none(bad, compared + " Abschnitte: Namen und Level wie in den Spieldaten");
  }

  /** Nennt ein Schritt ein anderes Gebiet als Ziel, muss es dort auch hingehen. */
  private static void ways(Guide guide) {
    var bad = new ArrayList<String>();
    int compared = 0;
    for (var section : guide.sections()) for (var step : section.steps()) {
      var way = WAY.matcher(step.title());
      if (!way.find()) continue;
      var target = guide.sections().stream().filter(s -> s.name().replaceFirst("^The ", "").equals(way.group(1).replaceFirst("^The ", ""))).toList();
      if (target.isEmpty()) continue;
      compared++;
      boolean leads = target.stream().anyMatch(t -> t.id().equals(section.get("weiter")) || t.get("von").equals(section.id()));
      if (!leads || step.isStory() && !section.get("weiter").isEmpty() && target.stream().noneMatch(t -> t.id().equals(section.get("weiter")))) bad.add(step.key() + " führt nach " + guide.nameOf(section.get("weiter")));
    }
    for (var section : guide.sections()) if (!section.get("weiter").isEmpty() && !section.isTown()) {
      var next = guide.sections().stream().filter(s -> s.id().equals(section.get("weiter"))).toList();
      if (next.stream().allMatch(s -> !s.isTown() && !s.get("von").equals(section.id()) && !s.get("von").endsWith("_town"))) bad.add(section.id() + " und " + section.get("weiter") + " passen nicht zusammen");
    }
    none(bad, compared + " Ausgänge führen in das Gebiet, das im Schritt steht");
  }

  /** Wer nicht weiß, wohin, findet die Karte oder einen Satz dazu. Zu Akt 5 und 6 gibt es keine Skizzen, dort muss der Satz da sein. */
  private static void hints(Guide guide) throws Exception {
    var maps = new Maps(Path.of("programm/daten/karten.txt"));
    var bad = new ArrayList<String>();
    int compared = 0;
    for (var section : guide.sections()) if (section.act() >= 1 && section.act() < Atlas.ACT && section.isPlace() && !section.isTown()) for (var step : section.steps()) if (step.isStory()) {
      compared++;
      if (maps.of(section.id()).isEmpty() && step.get("weg").isEmpty()) bad.add(step.key());
    }
    none(bad, compared + " Pflichtschritte: überall Skizze oder Weghinweis");
  }

  /** Dieselbe Meldung kommt bei vielen Quests. Ohne das Gebiet dazu würde eine den Bonus einer anderen abhaken. */
  private static void signals(Guide guide) {
    var bad = new ArrayList<String>();
    int compared = 0;
    for (var section : guide.sections()) for (var step : section.steps()) for (String signal : step.get("fertig").split("\\|\\|")) if (signal.contains("Passive Skill Points")) {
      compared++;
      if (!signal.strip().matches("(?:hier|in \\S+) .*")) bad.add(step.key());
    }
    none(bad, compared + " Punktemeldungen gelten nur in ihrem Gebiet");
    var places = new java.util.HashSet<String>();
    for (var book : guide.books().toList()) if (!places.add(book.section().id()) || book.origin().isEmpty() || !book.get("herkunft").contains(" | ")) bad.add(book.key());
    none(bad, places.size() + " Bücher, jedes in einem eigenen Gebiet, mit Namen und Kontrollweg");
  }

  private static Guide.Step page(Guide guide, String title) {
    return guide.allPages().stream().filter(s -> s.title().equals(title)).findFirst().orElseThrow();
  }

  private static void resistances(Guide guide, Tiers tiers) throws Exception {
    String text = String.join(" ", page(guide, "Resistenzen").fields().values());
    var bad = new ArrayList<String>();
    for (int act = 2; act <= Atlas.ACT; act++) {
      String name = act == Atlas.ACT ? "Karten" : "Akt " + act;
      int loss = Advice.lossAt(act);
      if (loss != 10 * (act - 1) || !text.contains(name + ": " + loss)) bad.add(name + " " + loss);
    }
    if (Advice.lossAt(1) != 0) bad.add("Akt 1");
    none(bad, "Abzug nach jedem Akt: Handbuch und Rechnung sind gleich");
    for (var section : guide.sections()) for (var step : section.steps()) if (!step.get("check").isEmpty()) {
      String first = tiers.act(section.act()).resistance();
      for (String element : step.get("check").split(", ")) if (!first.contains(element) && !first.contains("Alle drei")) bad.add(step.title() + ": " + element);
      if (step.get("check").split(", ").length < 3 && !(step.get("boss") + step.get("punkt") + step.get("tipp") + step.get("ansage") + first).contains(step.get("check").split(", ")[0])) bad.add(step.title());
    }
    none(bad, "Die Endbosse prüfen die Resistenz, die in ihrem Akt zählt");
    Checks.check(tiers.act(6).wanted() == 75 && tiers.act(Atlas.ACT).wanted() == 75 && text.contains("75 %"), "75 % sind am Ende das Ziel");
  }

  /** Händler stehen im Handbuch, im Begriffsverzeichnis und in den Tipps. Alle drei müssen dasselbe sagen. */
  private static void merchants(Guide guide, Tiers tiers) throws Exception {
    String text = page(guide, "Händler in der Stadt").get("punkt");
    var terms = new Terms(Path.of("programm/daten/begriffe.txt"), new Bases(Path.of("programm/daten/basen.txt"), Path.of("programm/daten/gegenstaende.txt"))).all();
    var bad = new ArrayList<String>();
    for (int act = 1; act <= 5; act++) {
      var tier = tiers.act(act);
      if (!text.contains("Akt " + act + " " + tier.smith()) || !text.contains("Akt " + act + " " + tier.mage())) bad.add("Handbuch Akt " + act);
      for (var pair : List.of(List.of(tier.smith(), "Waffen und Rüstung"), List.of(tier.mage(), "Flaschen, Charms und Schmuck")))
        if (terms.stream().noneMatch(t -> t.name().equals(pair.getFirst()) && t.text().contains("" + pair.getLast()) && t.text().contains("Akt ")) || !termSays(terms, pair.getFirst(), act)) bad.add("Begriff " + pair.getFirst());
    }
    none(bad, "Händler in Handbuch, Begriffen und Tipps gleich");
  }

  private static boolean termSays(List<Terms.Term> terms, String name, int act) {
    return terms.stream().filter(t -> t.name().equals(name)).anyMatch(t -> t.text().contains("Akt " + act));
  }

  /** Eine Quelle zählt nur, wenn Sorte und Level reichen. Ein Gem mit Level 4 hilft niemandem, der Level 5 braucht. */
  private static void gems(Guide guide) {
    var steps = guide.sections().stream().flatMap(s -> s.steps().stream()).toList();
    var leitis = steps.stream().filter(s -> s.title().equals("Vom Wegpunkt kurz in die Stadt")).findFirst().orElseThrow();
    Checks.check(leitis.givesGem("Skill", 5) && !leitis.givesGem("Skill", 6) && !leitis.givesGem("Support", 1), "Skill Gem (Level 5) reicht bis Level 5 und nur für Skills");
    long bare = steps.stream().filter(s -> s.get("lohn").matches(".*(Skill|Support|Spirit) Gem(?! \\(Level).*")).filter(s -> s.section().act() < Atlas.ACT).count();
    Checks.check(bare <= 2, "Quellen ohne Angabe des Levels: " + bare);
  }

  private static void numbers(Guide guide) {
    int spirit = 0;
    int points = 0;
    for (var section : guide.sections()) for (var step : section.steps()) {
      var match = Pattern.compile("^\\+(\\d+) (Spirit|Punkte im Passivbaum)$").matcher(step.get("lohn"));
      if (!match.find()) continue;
      if (match.group(2).equals("Spirit")) spirit += Integer.parseInt(match.group(1));
      else points += Integer.parseInt(match.group(1));
    }
    Checks.check(spirit == 100 && page(guide, "Skills, Support Gems und Spirit").get("punkt").contains("insgesamt " + spirit), "Spirit aus der Kampagne: " + spirit);
    Checks.check(points == 24, "Skillpunkte aus der Kampagne: " + points);
    Checks.check(page(guide, "Waystones: Stufe, Zeilen und Versuche").get("tun").contains("Stufe 1 hat Gebietslevel " + Atlas.level(1)), "Gebietslevel der ersten Stufe: " + Atlas.level(1));
    Checks.check(Advice.LEVELS_FINE == 3 && page(guide, "Gebietslevel und dein Level").get("punkt").contains("Bis zu drei Level"), "Level Abstand: " + Advice.LEVELS_FINE);
  }
}
