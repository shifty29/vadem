package vadem;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Findet die Logdatei des Spiels an den üblichen Orten. */
final class GameLog {
  private static final Pattern LIBRARY = Pattern.compile("\"path\"\\s+\"([^\"]+)\"");

  private GameLog() {}

  static Path find() {
    var games = new ArrayList<Path>();
    for (String root : List.of("C:\\Program Files (x86)", "C:\\Program Files")) {
      Path steam = Path.of(root, "Steam");
      games.add(steam.resolve("steamapps/common/Path of Exile 2"));
      for (Path library : libraries(steam)) games.add(library.resolve("steamapps/common/Path of Exile 2"));
      games.add(Path.of(root, "Grinding Gear Games", "Path of Exile 2"));
      games.add(Path.of(root, "Epic Games", "PathOfExile2"));
    }
    return games.stream().map(g -> g.resolve("logs/Client.txt")).filter(Files::isRegularFile).findFirst().orElse(null);
  }

  /** Steam merkt sich weitere Spieleordner in einer eigenen Datei. */
  private static List<Path> libraries(Path steam) {
    var out = new ArrayList<Path>();
    try {
      var match = LIBRARY.matcher(Files.readString(steam.resolve("steamapps/libraryfolders.vdf")));
      while (match.find()) out.add(Path.of(match.group(1).replace("\\\\", "\\")));
    } catch (IOException e) {
      return List.of();
    }
    return out;
  }
}
