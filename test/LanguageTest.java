package vadem;

import java.awt.EventQueue;
import java.nio.file.*;
import java.util.*;

/** Eine Übersetzung der Anleitung ändert nur, was dasteht. Haken, Antworten, Ziel und nächster Schritt bleiben in beide Richtungen gleich. */
public class LanguageTest {
  /** Damit steht jeder übersetzte Titel anders da als der deutsche. */
  private static final String MARK = "XX ";

  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    var folder = Files.createTempDirectory("sprache");
    var foreign = translated(folder.resolve("programm"));
    EventQueue.invokeAndWait(() -> {
      try {
        var data = folder.resolve("daten");
        var log = folder.resolve("Client.txt");
        Rig.sample(log, java.time.LocalDateTime.now().minusMinutes(5));
        var german = new Rig(data, log, true);
        german.app.allowUpdates(false);
        var steps = german.app.guide().sections().stream().filter(s -> s.act() > 0).flatMap(s -> s.steps().stream()).toList();
        for (int i = 0; i < steps.size(); i += 7) if (!steps.get(i).isStory()) german.app.remember("haken " + steps.get(i).key());
        for (int i = 3; i < steps.size(); i += 11) if (steps.get(i).isBonus() && !german.app.progress().isDone(steps.get(i))) german.app.remember("fehlt " + steps.get(i).key());
        german.app.remember("verfolgen " + steps.stream().filter(s -> s.isBonus() && !german.app.progress().isDone(s)).findFirst().orElseThrow().key());
        german.app.refresh();
        String before = state(german);
        System.out.println("    " + before.lines().count() + " Zeilen Stand, zum Beispiel " + before.lines().skip(2).findFirst().orElse(""));
        var other = new Rig(foreign, copy(german, folder.resolve("fremd")), log, true);
        other.app.refresh();
        Checks.check(other.lead().startsWith(MARK) || other.texts().stream().anyMatch(t -> t.contains(MARK)), "Die Übersetzung steht wirklich da: " + other.lead());
        Checks.check(state(other).equals(before), "Nach dem Wechsel der Sprache ist der Stand derselbe");
        var extra = other.app.guide().sections().stream().filter(s -> s.act() > 0).flatMap(s -> s.steps().stream()).filter(s -> !s.isStory() && !other.app.progress().isDone(s)).findFirst().orElseThrow();
        other.app.remember("haken " + extra.key());
        String after = state(other);
        var back = new Rig(copy(other, folder.resolve("zurueck")), log, true);
        back.app.refresh();
        Checks.check(!after.equals(before) && state(back).equals(after), "Und zurück, samt einem Haken aus der Übersetzung");
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });
    System.out.println("Alles stimmt");
    System.exit(0);
  }

  /** Alles, was Vadem über den Spieler weiß, ohne ein Wort, das übersetzt würde. */
  private static String state(Rig rig) {
    var progress = rig.app.progress();
    var out = new StringBuilder("Schritt " + rig.app.route().lead().step().key() + "\nZiel " + (progress.aim() == null ? "" : progress.aim().key()) + "\n");
    for (var section : rig.app.guide().sections()) for (var step : section.steps())
      if (section.act() > 0) out.append(step.key()).append(progress.isDone(step) ? " ja" : "").append(progress.isDenied(step) ? " fehlt" : "").append(progress.isVisible(step) ? " da" : "").append(progress.isHalfway(step) ? " halb" : "").append("\n");
    return out.toString();
  }

  /** Neu gestartet mit einer Kopie der Daten, denn der alte Vadem hält seinen Ordner noch fest. */
  private static Path copy(Rig old, Path to) throws Exception {
    Files.createDirectories(to);
    for (String file : List.of("verlauf.txt", "einstellungen.txt")) Files.copy(old.data.resolve(file), to.resolve(file));
    return to;
  }

  /** Eine Kopie des Programms, in der jeder Titel anders lautet und der deutsche unter „kennung“ steht. */
  private static Path translated(Path to) throws Exception {
    var from = Path.of("programm");
    try (var files = Files.walk(from)) {
      for (var file : files.toList()) {
        var target = to.resolve(from.relativize(file).toString());
        if (Files.isDirectory(file)) Files.createDirectories(target);
        else if (!file.getParent().endsWith("anleitung")) Files.copy(file, target);
        else {
          var out = new ArrayList<String>();
          for (String line : Files.readAllLines(file)) {
            var title = java.util.regex.Pattern.compile("- (\\w+) \\| (.+)").matcher(line);
            if (title.matches()) out.addAll(List.of("- " + title.group(1) + " | " + MARK + title.group(2), "  kennung: " + title.group(2)));
            else out.add(line);
          }
          Files.write(target, out);
        }
      }
    }
    return to;
  }
}
