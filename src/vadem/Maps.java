package vadem;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Die Kartenskizzen: pro Gebiet eine oder mehrere Fassungen. */
final class Maps {
  /** Lage von 0 bis 1000, links oben ist 0 0. */
  record Place(String type, String name, int x, int y) {}

  /** zone ist das Gebiet, das sie zeigt. */
  record Sketch(String zone, String note, List<Place> places, List<int[]> paths) {}

  private final Map<String, List<Sketch>> sketches = new HashMap<>();

  Maps(Path file) throws IOException {
    String zone = "";
    String note = "";
    var places = new ArrayList<Place>();
    var paths = new ArrayList<int[]>();
    var lines = new ArrayList<>(Files.readAllLines(file));
    lines.add("== ");
    for (String line : lines) {
      if (line.startsWith("== ")) {
        if (!places.isEmpty())
          sketches.computeIfAbsent(zone, z -> new ArrayList<>()).add(new Sketch(zone, note, List.copyOf(places), List.copyOf(paths)));
        zone = line.substring(3).split("\\|")[0].strip();
        note = "";
        places.clear();
        paths.clear();
      } else if (line.startsWith("notiz:")) {
        note = line.substring(6).strip();
      } else if (line.startsWith("weg:")) {
        for (String path : line.substring(4).strip().split(" ")) {
          String[] ends = path.split("-");
          paths.add(new int[] {Integer.parseInt(ends[0]), Integer.parseInt(ends[1])});
        }
      } else if (!line.isBlank() && !line.startsWith("#")) {
        String[] parts = line.split("\\|");
        String[] spot = parts[2].strip().split(" ");
        places.add(new Place(parts[0].strip(), parts[1].strip(), Integer.parseInt(spot[0]), Integer.parseInt(spot[1])));
      }
    }
  }

  List<Sketch> of(String zone) {
    return sketches.getOrDefault(zone, List.of());
  }
}
