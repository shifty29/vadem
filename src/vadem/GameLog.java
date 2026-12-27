package vadem;

import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/** Findet die Logdatei des Spiels an den üblichen Orten. */
final class GameLog {
  private static final Pattern LIBRARY = Pattern.compile("\"path\"\\s+\"([^\"]+)\"");

  private static final String IN_STEAM = "steamapps/common/Path of Exile 2";
  /** Darin liegen Spiele üblicherweise. Leer heißt direkt auf dem Laufwerk. */
  private static final List<String> FOLDERS = List.of("Program Files (x86)", "Program Files", "Games", "Spiele", "");

  private GameLog() {}

  static Path find() {
    var drives = new ArrayList<Path>();
    FileSystems.getDefault().getRootDirectories().forEach(drives::add);
    // Das Systemlaufwerk zuerst. Ein Netzlaufwerk ohne Verbindung hält sonst jeden Start auf, auch wenn das Spiel auf C: liegt.
    drives.sort(Comparator.comparing(d -> !d.toString().startsWith("C")));
    return drives.stream().map(GameLog::on).filter(Objects::nonNull).findFirst().orElse(null);
  }

  /** Sucht auf einem Laufwerk. */
  static Path on(Path drive) {
    var games = new ArrayList<Path>();
    for (String folder : FOLDERS) {
      Path root = drive.resolve(folder);
      for (Path steam : List.of(root.resolve("Steam"), root.resolve("SteamLibrary"))) {
        games.add(steam.resolve(IN_STEAM));
        for (Path library : libraries(steam)) games.add(library.resolve(IN_STEAM));
      }
      games.add(root.resolve("Grinding Gear Games/Path of Exile 2"));
      games.add(root.resolve("Epic Games/PathOfExile2"));
      games.add(root.resolve("Path of Exile 2"));
    }
    // LatestClient.txt fängt mit jedem Spielstart neu an. Sie reicht nur, wenn die ganze fehlt.
    for (String name : List.of("logs/Client.txt", "logs/LatestClient.txt"))
      for (Path game : games) if (Files.isRegularFile(game.resolve(name))) return game.resolve(name);
    return null;
  }

  /** Steam merkt sich weitere Spieleordner in einer eigenen Datei. */
  private static List<Path> libraries(Path steam) {
    var out = new ArrayList<Path>();
    try {
      var match = LIBRARY.matcher(Files.readString(steam.resolve("steamapps/libraryfolders.vdf")));
      while (match.find()) out.add(Path.of(match.group(1).replace("\\\\", "\\")));
    } catch (IOException | InvalidPathException e) {
      return List.of();
    }
    return out;
  }
}
