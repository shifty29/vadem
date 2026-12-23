package vadem;

import java.nio.file.Path;

/** Welche Orte auf der Skizze zu welchem Schritt gehören. */
public class Targets {
  public static void main(String[] args) throws Exception {
    var guide = Guide.load(Path.of("programm/anleitung"));
    var maps = new Maps(Path.of("programm/daten/karten.txt"));
    var seen = new java.util.HashSet<String>();
    for (var section : guide.sections()) {
      var sketches = maps.of(section.id());
      if (sketches.isEmpty()) {
        if (section.isPlace() && !section.isTown() && section.act() < 5) System.out.println("KEINE KARTE " + section.id() + " " + section.name());
        continue;
      }
      if (seen.add(section.id())) System.out.println("== " + section.id() + " " + section.name() + ": " + sketches.getFirst().places().stream().map(p -> p.type() + " " + p.name()).toList());
      var progress = new Progress(guide);
      progress.accept("2026/01/01 10:00:00", "Generating level 1 area \"" + section.id() + "\" with seed 5", "");
      for (var step : section.steps()) {
        var hits = new Route(guide, progress).targets(step, sketches.getFirst()).stream().map(Maps.Place::name).toList();
        System.out.println("   " + (hits.isEmpty() && step.isStory() ? "!! " : "") + step.kind() + " " + step.title() + " -> " + hits);
      }
    }
  }
}
