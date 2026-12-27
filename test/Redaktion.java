package vadem;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Was sich am redaktionellen Konzept (docs/redaktion.md) messen lässt. */
public class Redaktion {
  /** So viele Wörter darf eine Zeile höchstens haben. Warnungen dürfen länger sein, dann steht der Schritt unter LONGER. */
  private static final Map<String, Integer> MOST = Map.of("tun", 26, "weg", 34, "boss", 34);
  private static final List<String> LONGER = List.of("Horn am Sandsturm blasen");
  private static final List<String> PRETENDED = List.of("umhau", "knallt", "macht nichts", "keine sorge", "in ruhe", "nette ", "schnurgerade", "hakt sich selbst", "das gehört so");

  static int words(String text) {
    return (int) java.util.Arrays.stream(text.split("\\s+")).filter(w -> w.matches(".*[\\p{L}\\d].*")).count();
  }

  public static void main(String[] args) throws Exception {
    var guide = Guide.load(Path.of("programm/anleitung"));
    var bad = new ArrayList<String>();
    int lines = 0;
    for (var section : guide.sections()) for (var step : section.steps()) {
      String where = section.id() + "/" + step.title() + ": ";
      if (section.isPlace()) for (var limit : MOST.entrySet())
        if (words(step.get(limit.getKey())) > limit.getValue() && !LONGER.contains(step.title())) bad.add(where + limit.getKey() + " hat " + words(step.get(limit.getKey())) + " Wörter");
      if (step.title().endsWith("?") && step.get("dabei").isEmpty()) bad.add(where + "Titel ist eine Frage");
      // Die Belohnung steht neben dem Titel, dort muss sie nicht noch einmal stehen.
      if (step.title().matches(".*\\+\\d.*") && !step.get("lohn").isEmpty()) bad.add(where + "Belohnung im Titel");
      for (var field : step.fields().entrySet()) {
        if (List.of("hiess", "worte", "fertig", "wenn", "zwischen", "ansage").contains(field.getKey())) continue;
        lines++;
        for (String word : PRETENDED) if (field.getValue().toLowerCase().contains(word)) bad.add(where + "„" + word + "“");
        if (List.of("punkt", "genau").contains(field.getKey())) for (String line : field.getValue().split("\n")) if (line.split("\\|")[0].strip().endsWith("?")) bad.add(where + "Einzelpunkt als Frage: " + line);
      }
      // Wohin der Titel führt, sagt die Zeile darunter nicht noch einmal.
      if (section.isPlace() && step.get("tun").equals(step.title() + ".")) bad.add(where + "Zeile wiederholt den Titel");
    }
    if (!bad.isEmpty()) throw new AssertionError(String.join("\n", bad));
    System.out.println("ok  " + lines + " Texte nach dem redaktionellen Konzept");
    System.exit(0);
  }
}
