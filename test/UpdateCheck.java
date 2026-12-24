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
    server.stop(0);
    expect("nichts", ask(address, "1.3.0"), "Ohne Verbindung");

    var folder = Files.createTempDirectory("vadem");
    java.awt.EventQueue.invokeAndWait(() -> {
      try {
        var log = folder.resolve("Client.txt");
        Rig.sample(log, java.time.LocalDateTime.now().minusMinutes(10));
        var rig = new Rig(folder.resolve("daten"), log, false);
        rig.has(false, "Darf Vadem beim Start nachsehen");
        rig.click("Einverstanden");
        rig.has(true, "Darf Vadem beim Start nachsehen");
        Checks.check(!rig.app.settings().mayLookForUpdates(), "Ohne Antwort wird nicht gefragt");
        Shots.save(Shots.shot(rig.app, false), "update-frage");
        rig.click("Nein");
        rig.has(false, "Darf Vadem beim Start nachsehen");
        Checks.check(!rig.app.settings().mayLookForUpdates(), "Nein gemerkt");
        rig.app.offerUpdate("9.9.9");
        rig.has(true, "Vadem 9.9.9 ist da");
        Shots.save(Shots.shot(rig.app, false), "update-hinweis");
        rig.click("Später");
        rig.has(false, "Vadem 9.9.9 ist da");
        var again = new Rig(folder.resolve("daten2"), log, true);
        Checks.check(again.app.settings().isUpdateQuestionOpen(), "Wer schon zugestimmt hat, wird einmal gefragt");
      } catch (Exception e) {
        throw new IllegalStateException(e);
      }
    });
    System.exit(0);
  }
}
