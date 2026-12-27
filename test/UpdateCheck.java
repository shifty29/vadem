package vadem;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.TimeUnit;

/** Prüft die Frage nach einer neuen Version gegen einen eigenen kleinen Server. Mit der Angabe "echt" fragt sie GitHub. */
public class UpdateCheck {
  private static String answer = "";
  private static final List<String> requests = Collections.synchronizedList(new ArrayList<>());

  private static String ask(String address, String mine) throws Exception {
    var found = new SynchronousQueue<String>();
    Updates.look(address, mine, version -> found.offer(version));
    String version = found.poll(3, TimeUnit.SECONDS);
    return version == null ? "nichts" : version;
  }

  private static void expect(String wanted, String is, String what) {
    Checks.check(wanted.equals(is), what + ": " + is);
  }

  private static String fetch(String address, String version) throws Exception {
    var found = new SynchronousQueue<String>();
    Updates.fetch(address, version, setup -> found.offer("geladen: " + new String(setup)), () -> found.offer("nichts"));
    return found.poll(8, TimeUnit.SECONDS);
  }

  /** Das Installationsprogramm: Nur mit passender Prüfsumme, und nur von dort, wo gefragt wurde. */
  private static void load(HttpServer server) throws Exception {
    byte[] program = "Programm".getBytes();
    String sum = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(program));
    for (var file : java.util.Map.of("/v1.0.0/Vadem-Setup.exe", "Programm", "/v1.0.0/Vadem-Setup.exe.sha256", sum + "  Vadem-Setup.exe\r\n",
        "/v2.0.0/Vadem-Setup.exe", "Programn", "/v2.0.0/Vadem-Setup.exe.sha256", sum, "/v3.0.0/Vadem-Setup.exe", "Programm", "/v3.0.0/Vadem-Setup.exe.sha256", "x".repeat(2000)).entrySet())
      server.createContext(file.getKey(), exchange -> {
        exchange.sendResponseHeaders(200, file.getValue().length());
        try (var out = exchange.getResponseBody()) {
          out.write(file.getValue().getBytes());
        }
      });
    int port = server.getAddress().getPort();
    server.createContext("/v4.0.0", exchange -> {
      exchange.getResponseHeaders().add("Location", "http://localhost:" + port + exchange.getRequestURI().getPath().replace("v4", "v1"));
      exchange.sendResponseHeaders(302, -1);
      exchange.close();
    });
    String address = "http://127.0.0.1:" + port + "/v";
    expect("geladen: Programm", fetch(address, "1.0.0"), "Mit passender Prüfsumme");
    expect("nichts", fetch(address, "2.0.0"), "Ein beschädigtes Programm wird nicht gestartet");
    expect("nichts", fetch(address, "3.0.0"), "Eine unsinnige Prüfsumme auch nicht");
    expect("nichts", fetch(address, "4.0.0"), "Zu einer fremden Adresse folgt es nicht");
    answer = "";
    expect("nichts", fetch(address, "5.0.0"), "Gibt es die Datei nicht, geschieht nichts");
    var folder = Files.createTempDirectory("setup");
    var storage = new Storage(folder);
    var kept = storage.keepSetup(program);
    storage.keepSetup(program);
    Checks.check(Files.readString(kept).equals("Programm") && kept.startsWith(folder.toRealPath()), "Es liegt im eigenen Ordner: " + folder.toRealPath().relativize(kept));
    storage.dropSetup();
    Checks.check(!Files.exists(kept), "Beim nächsten Start ist es weg");
  }

  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    if (args.length > 0) {
      System.out.println("GitHub, von 1.0.0 aus gesehen: " + ask(Updates.LATEST, "1.0.0"));
      System.out.println("GitHub, von " + App.VERSION + " aus gesehen: " + ask(Updates.LATEST, App.VERSION));
      System.exit(0);
    }
    Checks.check(Updates.isNewer("1.10.0", "1.9.9") && Updates.isNewer("2.0", "1.9.9") && Updates.isNewer("1.3.0.1", "1.3.0"), "Neuere Versionen erkannt");
    Checks.check(!Updates.isNewer("1.3.0", "1.3.0") && !Updates.isNewer("1.3", "1.3.0") && !Updates.isNewer("1.1.1", "1.3.0") && !Updates.isNewer("", "1.3.0"), "Gleiche und ältere nicht");

    var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/", exchange -> {
      requests.add(exchange.getRequestMethod() + " " + exchange.getRequestURI() + " " + exchange.getRequestHeaders().keySet());
      if (!answer.isEmpty()) exchange.getResponseHeaders().add("Location", answer);
      exchange.sendResponseHeaders(answer.isEmpty() ? 404 : 302, -1);
      exchange.close();
    });
    server.start();
    String address = "http://127.0.0.1:" + server.getAddress().getPort() + "/latest";
    answer = "https://github.com/shifty29/vadem/releases/tag/v1.4.0";
    expect("1.4.0", ask(address, "1.3.0"), "Neue Version gemeldet");
    expect("nichts", ask(address, "1.4.0"), "Aktuell");
    Checks.check(requests.size() == 2 && requests.getFirst().startsWith("HEAD /latest"), "Eine Anfrage je Start, der Umleitung wird nicht gefolgt: " + requests.getFirst());
    for (String odd : List.of("https://github.com/shifty29/vadem/releases", "https://github.com/x/y/releases/tag/v1.4.0-beta", "https://github.com/x/y/releases/tag/v99999999999.0", "")) {
      answer = odd;
      expect("nichts", ask(address, "1.3.0"), "Seltsame Antwort \"" + odd + "\"");
    }
    load(server);
    server.stop(0);
    expect("nichts", ask(address, "1.3.0"), "Ohne Verbindung");

    var folder = Files.createTempDirectory("vadem");
    var waiting = new ArrayList<Rig>();
    java.awt.EventQueue.invokeAndWait(() -> {
      try {
        var log = folder.resolve("Client.txt");
        Rig.sample(log, java.time.LocalDateTime.now().minusMinutes(10));
        var rig = new Rig(folder.resolve("daten"), log, false);
        rig.has(false, "Darf Vadem beim Start bei GitHub nachsehen");
        rig.click("Einverstanden");
        rig.has(true, "Darf Vadem beim Start bei GitHub nachsehen");
        Checks.check(!rig.app.settings().mayLookForUpdates(), "Ohne Antwort wird nicht gefragt");
        Shots.save(Shots.shot(rig.app, false), "update-frage");
        rig.click("Nein");
        rig.has(false, "Darf Vadem beim Start bei GitHub nachsehen");
        Checks.check(!rig.app.settings().mayLookForUpdates(), "Nein gemerkt");
        rig.app.offerUpdate("9.9.9");
        rig.has(true, "Vadem 9.9.9 ist verfügbar");
        Shots.save(Shots.shot(rig.app, false), "update-hinweis");
        rig.has(true, "Aktualisieren");
        rig.app.update("http://127.0.0.1:1/v");
        rig.has(true, "Vadem 9.9.9 wird geladen");
        rig.has(false, "Aktualisieren");
        waiting.add(rig);
      } catch (Exception e) {
        throw new IllegalStateException(e);
      }
    });
    for (int i = 0; i < 100 && waiting.getFirst().app.isUpdating(); i++) Thread.sleep(50);
    java.awt.EventQueue.invokeAndWait(() -> {
      try {
        var log = folder.resolve("Client.txt");
        var rig = waiting.getFirst();
        rig.has(true, "Vadem ließ sich nicht laden.");
        rig.has(true, "Aktualisieren");
        rig.click("Später");
        rig.has(false, "Vadem 9.9.9 ist verfügbar");
        var again = new Rig(folder.resolve("daten2"), log, true);
        Checks.check(again.app.settings().isUpdateQuestionOpen(), "Wer schon zugestimmt hat, wird einmal gefragt");
      } catch (Exception e) {
        throw new IllegalStateException(e);
      }
    });
    System.exit(0);
  }
}
