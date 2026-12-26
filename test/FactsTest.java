package vadem;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.regex.Pattern;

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
    System.out.println("Alles stimmt");
  }

  private static void none(List<String> bad, String what) {
    Checks.check(bad.isEmpty(), what + (bad.isEmpty() ? "" : " " + bad));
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
    String text = page(guide, "Zu wem muss ich in der Stadt?").get("punkt");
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
