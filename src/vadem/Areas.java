package vadem;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Gebiete, zu denen die Anleitung keine eigenen Schritte hat: wie sie heißen und was man dort wissen muss. Manche heißen
 * wie ein Gebiet der Anleitung. Sie zählen trotzdem nicht als Besuch dort, denn man kommt vor der eigentlichen Aufgabe hin.
 */
final class Areas {
  private record Area(String name, String hint) {}

  private final Map<String, Area> areas = new HashMap<>();

  Areas(Path file) throws IOException {
    for (String line : Files.readAllLines(file)) {
      if (line.isBlank() || line.startsWith("#")) continue;
      String[] parts = line.split("\\s*\\|\\s*");
      areas.put(parts[0], new Area(parts[1], parts.length > 2 ? parts[2] : ""));
    }
  }

  /** Leer, wenn das Gebiet nicht dabei ist. */
  String name(String id) {
    return areas.containsKey(id) ? areas.get(id).name() : "";
  }

  /** Alle Gebiete mit diesem Namen, zum Beispiel jeder Raum einer Prüfung. */
  List<String> ids(String name) {
    return areas.entrySet().stream().filter(e -> e.getValue().name().equals(name)).map(Map.Entry::getKey).toList();
  }

  /** Was man dort wissen muss, meistens leer. */
  String hint(String id) {
    return areas.containsKey(id) ? areas.get(id).hint() : "";
  }
}
