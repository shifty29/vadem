package vadem;

import java.awt.EventQueue;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Spielt ein echtes Client.txt durch das Programm, Gebiet für Gebiet, als würde gerade jemand spielen, und schreibt auf,
 * was Vadem dabei zeigt: test.sh Mitschnitt Client.txt. Am Ende steht, was offen blieb. Der Mitschnitt selbst gehört nie
 * ins Projekt, darin stehen Namen und Chat anderer Spieler.
 */
public class Mitschnitt {
  private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss");

  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    var lines = Files.readAllLines(Path.of(args[0]), StandardCharsets.UTF_8).stream().filter(l -> l.matches("\\d{4}/\\d\\d/\\d\\d \\d\\d:.*")).toList();
    var shift = Duration.between(Hero.time(lines.getLast().substring(0, 19)), LocalDateTime.now());
    var folder = Files.createTempDirectory("mitschnitt");
    var log = folder.resolve("Client.txt");
    EventQueue.invokeAndWait(() -> {
      try (var out = new PrintStream(Files.newOutputStream(log), true, StandardCharsets.UTF_8)) {
        var rig = new Rig(folder.resolve("daten"), log, true);
        var done = new HashSet<String>();
        for (String line : lines) {
          boolean moves = line.contains("Generating level ");
          if (moves) show(rig, done);
          out.print(Hero.time(line.substring(0, 19)).plus(shift).format(TIME) + line.substring(19) + "\r\n");
          if (!moves) continue;
          rig.app.tick();
        }
        show(rig, done);
        var progress = rig.app.progress();
        long books = rig.app.guide().sections().stream().flatMap(g -> g.steps().stream()).filter(b -> b.get("lohn").equals("+2 Punkte im Passivbaum") && progress.isDone(b)).count();
        System.out.println("\n" + rig.app.hero().type() + ", Level " + rig.app.hero().level() + ", " + progress.passives().size() + " Punkte verteilt, " + progress.freePoints() + " frei, " + books + " Bücher abgehakt, "
            + lines.stream().filter(l -> l.contains("] : You have received 2 Passive Skill Points")).count() + " im Log, unklar: " + rig.app.route().unclearBonuses().stream().map(Guide.Step::title).toList());
        System.out.println("\nOffen geblieben:");
        for (var section : rig.app.guide().sections()) if (section.act() > 0) for (var step : section.steps())
          if (!rig.app.progress().isDone(step)) System.out.println("  " + step.kind() + " | " + section.name() + " | " + step.title());
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });
    System.exit(0);
  }

  /** Was im letzten Gebiet dazukam, und was Vadem dort am Ende groß zeigt. */
  private static void show(Rig rig, Set<String> done) throws Exception {
    rig.app.tick();
    var progress = rig.app.progress();
    if (progress.zone.isEmpty()) return;
    System.out.println(progress.zone + " " + rig.app.guide().nameOf(progress.zone) + " (Level " + progress.level + ")  >> " + rig.lead());
    for (var section : rig.app.guide().sections()) for (var step : section.steps())
      if (progress.isDone(step) && done.add(step.key())) System.out.println("    fertig: " + section.name() + " | " + step.title());
    var question = rig.app.route().unsure();
    if (question != null) System.out.println("    Frage: " + question.title());
  }
}
