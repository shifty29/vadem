package vadem;

import java.awt.EventQueue;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.Callable;

/** Kaputte Dateien, fehlendes Log, Verweise ins Spiel, riesiges Log: Das Programm muss trotzdem starten oder klar ablehnen. */
public class Damage {
  private static final byte[] GARBAGE = {(byte) 0xC3, 0x28, (byte) 0xFF, 0, '\n', '=', '\n', '!', '\t', '\n'};
  private static int errors;

  public static void main(String[] args) throws Exception {
    Path log = Files.createTempFile("log", ".txt");
    Rig.sample(log, LocalDateTime.now().minusMinutes(10));
    builds();
    for (String file : List.of("einstellungen.txt", "verlauf.txt", "stimmt-nicht.txt")) {
      Path data = data();
      Files.write(data.resolve(file), GARBAGE, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
      check("Startet trotz beschädigter " + file, () -> start(data, log).hero().level() == 12);
    }
    Path torn = data();
    Files.writeString(torn.resolve("verlauf.txt"), "2026/01/01 10:00:00\t!karte G1_2\n2026/01/01 10:00:01\t!karte G1_2 x\n2026/01/01 10:00:02\t!marke G1");
    check("Startet mit abgebrochenem Verlauf", () -> start(torn, log).hero().level() == 12);
    check("Der nächste Eintrag beginnt auf einer neuen Zeile", () -> Files.readAllLines(torn.resolve("verlauf.txt")).contains("2026/01/01 10:00:02\t!marke G1"));
    times(log);
    Path odd = data();
    Files.writeString(odd.resolve("einstellungen.txt"), "einverstanden=ja\nlogdatei=\0\nschrift=99999999\nanleitung.x=x\ntaste.karte=77\n");
    check("Startet mit unsinnigen Einstellungen", () -> start(odd, null) != null);
    Path bomb = data();
    Files.createDirectories(bomb.resolve("Builds"));
    Files.writeString(bomb.resolve("Builds/x.build"), "[".repeat(200_000));
    check("Startet mit kaputtem Build", () -> start(bomb, log).builds().problem().startsWith("x.build lässt sich nicht lesen"));
    held();
    settings();
    missingLog(log);
    links();
    largeLog(log);
    System.out.println(errors == 0 ? "Alles übersteht es" : errors + " FEHLER");
    System.exit(errors == 0 ? 0 : 1);
  }

  /** Hält ein anderes Programm die Einstellungen kurz fest, klappt das Speichern trotzdem. Hier versperrt ein Ordner den Platz, unter Windows wäre es ein Virenscanner. */
  private static void held() throws Exception {
    Path data = data();
    var app = start(data, null);
    Path file = data.resolve("einstellungen.txt");
    Files.deleteIfExists(file);
    Files.createDirectories(file.resolve("x"));
    Thread.ofPlatform().start(() -> {
      try {
        Thread.sleep(70);
        Files.delete(file.resolve("x"));
        Files.delete(file);
      } catch (Exception e) {
        throw new IllegalStateException(e);
      }
    });
    app.settings().set("schrift", 110);
    check("Eine kurz gesperrte Datei kostet keine Einstellung", () -> Files.isRegularFile(file) && Files.readString(file).contains("schrift=110") && app.messages().problem().isEmpty());
  }

  /** Zeilen mit einem Zeitpunkt, den es nicht gibt, zwischen gültigen Nachbarn, dazu Zeilen in falscher Reihenfolge und ein leerer Verlauf. */
  private static void times(Path log) throws Exception {
    Path empty = Files.createTempDirectory("leer").resolve("Client.txt");
    Files.writeString(empty, "");
    for (String time : List.of("2026/99/99 25:00:00", "2026/02/30 10:00:00", "2025/02/29 10:00:00", "2026/01/01 24:00:01", "                   ", "zzzz/zz/zz zz:zz:zz")) {
      Path data = data();
      String text = "2026/01/01 10:00:00\tGenerating level 1 area \"G1_1\" with seed 3\n" + time + "\tGenerating level 2 area \"G1_2\" with seed 4\n2026/01/01 10:00:05\t: Talvi (Ranger) is now level 2\n2026/01/01 10:00:06\t!haken G1_1/Zur Stadt\n";
      Files.writeString(data.resolve("verlauf.txt"), text);
      check("Startet mit dem Zeitpunkt „" + time + "“, die Nachbarn zählen", () -> {
        var app = start(data, empty);
        return app.hero().level() == 2 && app.progress().zone.equals("G1_1") && app.messages().hint().contains("1 Zeile beschädigt") && Files.readString(data.resolve("verlauf.txt")).equals(text);
      });
      Path second = data();
      Files.copy(data.resolve("verlauf.txt"), second.resolve("verlauf.txt"));
      check("Auch beim zweiten Start", () -> start(second, empty).hero().level() == 2);
    }
    // Muss der Verlauf neu geschrieben werden, bleibt die beschädigte Zeile in einer eigenen Datei liegen.
    Path rewritten = data();
    Files.writeString(rewritten.resolve("verlauf.txt"), "2026/01/01 10:00:00\tGenerating level 1 area \"G1_1\" with seed 3\n2026/99/99 25:00:00\tkaputt\n2026/01/01 10:00:05\t: Talvi (Ranger) is now level 2\n2026/01/01 10:00:06\t: Fremder (Monk) is now level 9\n");
    check("Beim Aufräumen geht keine beschädigte Zeile verloren", () -> {
      start(rewritten, empty);
      return !Files.readString(rewritten.resolve("verlauf.txt")).contains("Fremder") && Files.readString(rewritten.resolve("verlauf-beschaedigt.txt")).equals("2026/99/99 25:00:00\tkaputt\n");
    });
    Path mixed = data();
    Files.writeString(mixed.resolve("verlauf.txt"), "2026/01/01 10:00:09\tGenerating level 2 area \"G1_2\" with seed 4\n2026/01/01 10:00:00\tGenerating level 1 area \"G1_1\" with seed 3\n2026/01/01 10:00:05\t: Talvi (Ranger) is now level 2\n");
    check("Eine falsche Reihenfolge wird nach der Zeit geordnet", () -> start(mixed, empty).progress().zone.equals("G1_2"));
    Path nothing = data();
    Files.writeString(nothing.resolve("verlauf.txt"), "");
    check("Ein leerer Verlauf ist kein Schaden", () -> start(nothing, empty).messages().hint().isEmpty());
    check("Eine unmögliche Zeit im Log zählt nicht", () -> Entry.fromLog("2026/99/99 25:00:00 1 abc [INFO Client 1] : Talvi (Ranger) is now level 2") == null
        && Entry.fromLog("2026/12/20 23:59:59 1 abc [INFO Client 1] : Talvi (Ranger) is now level 2") != null);
    Path numbers = data();
    Files.writeString(numbers.resolve("verlauf.txt"), "2026/01/01 10:00:00\tGenerating level 99999999999 area \"G1_1\" with seed 3\n2026/01/01 10:00:01\t: Talvi (Ranger) is now level 99999999999\n2026/01/01 10:00:02\t!neu 99999999999 Talvi Ranger\n2026/01/01 10:00:03\t: You have received 99999999999 Passive Skill Points.\n2026/01/01 10:00:04\tGenerating level 2 area \"G1_2\" with seed 4294967295\n");
    check("Riesige Zahlen halten den Start nicht auf", () -> start(numbers, empty).progress().zone.equals("G1_2"));
  }

  private static void builds() throws Exception {
    for (String text : List.of("[".repeat(200_000), "{\"name\":" + "[".repeat(60) + "]".repeat(60) + "}", "NaN", "1d", "0x1p3", "{\"a\":01}", "[1,2", "\"\\q\"", "{\"a\" 1}", ""))
      check("Abgelehnt: " + text.substring(0, Math.min(12, text.length())), () -> {
        try {
          Json.parse(text);
          return false;
        } catch (IllegalArgumentException e) {
          return true;
        }
      });
    check("Gelesen: viele leere Listen nebeneinander", () -> ((List<?>) Json.parse("[" + "[],{},".repeat(500) + "1]")).size() == 1001);
    check("Gelesen: gewöhnliches JSON", () -> Json.parse("{\"a\":[-1.5e3,\"\\u00e4\\n\\\"\",true,null]}").toString().equals("{a=[-1500.0, ä\n\", true, null]}"));
  }

  private static void settings() throws Exception {
    Path data = data();
    onScreen(() -> {
      var storage = new Storage(data);
      storage.set("schrift", 120);
      return null;
    });
    check("Einstellungen ganz geschrieben, nichts übrig", () -> Files.readAllLines(data.resolve("einstellungen.txt")).equals(List.of("einverstanden=ja", "schrift=120"))
        && !Files.exists(data.resolve("einstellungen.neu")));
  }

  private static void missingLog(Path sample) throws Exception {
    Path log = Files.createTempDirectory("spiel").resolve("Client.txt");
    var app = start(data(), log);
    check("Fehlendes Log wird gemeldet", () -> app.messages().problem().startsWith("Das Log lässt sich gerade nicht lesen"));
    Files.copy(sample, log);
    check("Sobald es da ist, geht es weiter", () -> {
      for (int i = 0; i < 20; i++) app.tick();
      return app.messages().problem().isEmpty() && app.hero().level() == 12;
    });
  }

  private static void links() throws Exception {
    Path game = Files.createDirectories(Files.createTempDirectory("s").resolve("Path of Exile 2/logs"));
    Path other = Files.createDirectories(Files.createTempDirectory("s").resolve("Spiele/P2/logs"));
    Files.writeString(other.resolve("Client.txt"), "");
    for (Path target : List.of(game, other)) {
      Path link = Files.createSymbolicLink(Files.createTempDirectory("v").resolve("daten"), target);
      for (Path folder : List.of(link, link.resolve("neu/tiefer"), target)) check("Abgelehnt: " + folder, () -> {
        try {
          new Storage(folder);
          return false;
        } catch (java.io.IOException e) {
          try (var files = Files.list(target)) {
            return files.allMatch(f -> f.endsWith("Client.txt"));
          }
        }
      });
    }
  }

  private static void largeLog(Path sample) throws Exception {
    Path log = Files.createTempFile("gross", ".txt");
    String noise = "2026/12/22 12:00:00 1 abc [DEBUG Client 1] [SCENE] Set Source [(null)]\r\n".repeat(300);
    try (var out = Files.newBufferedWriter(log)) {
      while (Files.size(log) < 60_000_000) for (int i = 0; i < 40; i++) out.write(noise);
      for (String line : Files.readAllLines(sample)) out.write(line + "\r\n");
    }
    Path data = data();
    long begin = System.nanoTime();
    var app = start(data, log);
    long shown = (System.nanoTime() - begin) / 1_000_000;
    check("Großes Log: Fenster sofort da und sagt, was es tut", () -> app.session().isReading() && String.join(" ", app.guideWindow().board().texts()).contains("Vadem liest das Log"));
    while (onScreen(app.session()::isReading)) Thread.sleep(20);
    System.out.println("    Fenster nach " + shown + " ms, gelesen nach " + (System.nanoTime() - begin) / 1_000_000 + " ms");
    check("Danach stimmt der Stand", () -> app.hero().level() == 12 && app.hero().name().equals("Talvi"));
    Files.delete(log);
  }

  private static Path data() throws Exception {
    Path data = Files.createTempDirectory("daten");
    Files.writeString(data.resolve("einstellungen.txt"), "einverstanden=ja\n");
    return data;
  }

  private static App start(Path data, Path log) throws Exception {
    return onScreen(() -> {
      var app = new App(Path.of("programm").toAbsolutePath(), new Storage(data), log);
      app.refresh();
      return app;
    });
  }

  private static <T> T onScreen(Callable<T> action) throws Exception {
    if (EventQueue.isDispatchThread()) return action.call();
    var out = new java.util.concurrent.FutureTask<>(action);
    EventQueue.invokeAndWait(out);
    return out.get();
  }

  private static void check(String what, Callable<Boolean> test) {
    String result;
    try {
      result = onScreen(test) ? "ok  " : "FEHLER ";
    } catch (Throwable e) {
      result = "FEHLER " + (e.getCause() != null ? e.getCause() : e) + " ";
    }
    if (result.startsWith("FEHLER")) errors++;
    System.out.println(result + what);
  }
}
