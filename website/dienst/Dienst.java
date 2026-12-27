package dienst;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Läuft neben dem Webserver: zählt Besuche, nimmt Nachrichten an und zeigt beides nach der Anmeldung. Die Seiten selbst liefert der
 * Webserver aus. Fällt dieser Dienst aus, bleibt die Website trotzdem da.
 */
public final class Dienst {
  private static final int MAX_FORM = 40_000;
  private static final int MAX_EXCERPT = 4_000_000;
  private static final int MESSAGES_PER_HOUR = 5;
  private static final int MESSAGES_PER_DAY = 300;

  /** Woher eine Einstellung kommt, damit die Prüfung andere nehmen kann als der Server. */
  record Setup(int port, Path data, Path site, String address, String code, String releases) {}

  private final Setup setup;
  private final Zaehler counts;
  private final Postfach post;
  private final Auszug rules;
  private final Zugang access;
  private final Downloads downloads;
  private final HttpServer server;
  private final Map<Long, Integer> sent = new HashMap<>();
  private int sentToday;
  private Instant hour = Instant.now();
  private Instant day = Instant.now();

  public static void main(String[] args) throws IOException {
    var env = System.getenv();
    var service = new Dienst(new Setup(Integer.parseInt(env.getOrDefault("PORT", "8080")), Path.of(env.getOrDefault("DATEN", "/daten")), Path.of(env.getOrDefault("SEITEN", "/srv")),
        env.getOrDefault("ADRESSE", "https://" + env.getOrDefault("DOMAIN", "localhost")), env.get("ZUGANG"), env.getOrDefault("RELEASES", "")));
    Runtime.getRuntime().addShutdownHook(new Thread(service::stop));
    service.start();
    System.out.println("Bereit");
  }

  Dienst(Setup setup) throws IOException {
    this.setup = setup;
    counts = new Zaehler(setup.data().resolve("zahlen.tsv"), new HashSet<>(Files.readAllLines(setup.site().resolve("statisch/seiten.txt"))), setup.address().replaceFirst("^https?://(?:www\\.)?", ""));
    post = new Postfach(setup.data().resolve("post"));
    rules = new Auszug(setup.site().resolve("statisch/auszug.txt"));
    access = new Zugang(setup.code());
    downloads = new Downloads(setup.releases());
    server = HttpServer.create(new InetSocketAddress(setup.port()), 0);
    server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
    server.createContext("/", this::handle);
  }

  void start() {
    server.start();
    Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().daemon().factory()).scheduleWithFixedDelay(this::tidy, 1, 1, TimeUnit.MINUTES);
  }

  void stop() {
    server.stop(0);
    save();
  }

  int port() {
    return server.getAddress().getPort();
  }

  private void tidy() {
    counts.forget();
    access.isBlocked(0);
    forgetSenders();
    save();
    try {
      post.deleteOld();
    } catch (IOException | RuntimeException e) {
      System.err.println("Aufräumen ging nicht: " + e);
    }
  }

  void save() {
    try {
      counts.save();
    } catch (IOException | RuntimeException e) {
      System.err.println("Zahlen nicht gespeichert: " + e);
    }
  }

  // ---------- Anfragen ----------

  /** Fehler nennen nur ihre Art. Was jemand geschickt hat, steht nie im Protokoll. */
  private void handle(HttpExchange call) {
    try (call) {
      try {
        route(call, call.getRequestMethod() + " " + call.getRequestURI().getPath());
      } catch (IOException | RuntimeException e) {
        System.err.println(call.getRequestURI().getPath() + ": " + e.getClass().getSimpleName());
        if (call.getResponseCode() == -1) html(call, 500, Uebersicht.notice("Das hat nicht geklappt", "Bitte versuch es später noch einmal."));
      }
    } catch (IOException e) {
      // Die Gegenseite ist weg. Dann gibt es niemanden mehr, dem man antworten könnte.
    }
  }

  private void route(HttpExchange call, String wanted) throws IOException {
    switch (wanted) {
      case "GET /zaehlen" -> count(call);
      case "GET /gesund" -> answer(call, 200, "text/plain", "ok");
      case "POST /mitmachen/senden" -> receive(call);
      case "POST /mitmachen/auszug" -> receiveExcerpt(call);
      case "GET /postfach" -> redirect(call, "/postfach/");
      case "GET /postfach/" -> html(call, 200, isSignedIn(call) ? Uebersicht.overview(counts, post.all(), downloads.all()) : Uebersicht.signIn(""));
      case "POST /postfach/anmelden" -> signIn(call);
      case "POST /postfach/abmelden" -> {
        call.getResponseHeaders().add("Set-Cookie", cookie("", 0));
        redirect(call, "/postfach/");
      }
      case "GET /postfach/auszug" -> excerpt(call);
      case "POST /postfach/loeschen" -> {
        var form = form(call);
        if (form != null && isSignedIn(call)) post.delete(form.getOrDefault("nr", ""));
        redirect(call, "/postfach/#nachrichten");
      }
      default -> html(call, 404, Uebersicht.notice("Hier ist nichts", "Die Adresse gibt es nicht."));
    }
  }

  /** Der Webserver fragt hier vor jeder Seite nach und schickt mit, was der Browser ohnehin mitgeschickt hat. */
  private void count(HttpExchange call) throws IOException {
    if (!isSignedIn(call)) {
      String[] target = header(call, "X-Forwarded-Uri").split("\\?", 2);
      counts.visit(new Zaehler.Call(address(call), target.length > 1 ? target[1] : "", target[0], header(call, "User-Agent"), header(call, "Referer"), header(call, "Accept-Language"), header(call, "Sec-Fetch-Mode")));
    }
    call.sendResponseHeaders(204, -1);
  }

  // ---------- Nachrichten ----------

  private void receive(HttpExchange call) throws IOException {
    var form = form(call);
    if (form == null) {
      reply(call, 400, "Das hat nicht geklappt", "Die Nachricht ist zu lang oder unvollständig.");
      return;
    }
    // Das Feld sieht kein Mensch. Wer es ausfüllt, ist ein Programm und bekommt dieselbe Antwort wie alle.
    if (!form.getOrDefault("betreff", "").isEmpty()) {
      done(call, "", "");
      return;
    }
    String text = form.getOrDefault("text", "");
    if (text.isBlank()) {
      reply(call, 400, "Es fehlt noch etwas", "Schreib bitte ein paar Worte dazu.");
      return;
    }
    if (!mayWrite(call) || post.isFull()) {
      reply(call, 429, "Gerade nicht möglich", "Es sind schon sehr viele Nachrichten angekommen. Versuch es bitte in einer Stunde noch einmal oder schreib auf GitHub.");
      return;
    }
    var message = post.add(text, form.getOrDefault("kontakt", ""));
    counts.message(false);
    done(call, message.number(), post.ticket(message.number()));
  }

  private void receiveExcerpt(HttpExchange call) throws IOException {
    String number = isFromHere(call) ? post.redeem(header(call, "X-Schluessel")) : null;
    byte[] body = number == null ? null : body(call, MAX_EXCERPT);
    if (body == null) {
      answer(call, 400, "text/plain", "Der Auszug kam nicht an.");
      return;
    }
    List<String> lines;
    try {
      lines = rules.read(new java.io.ByteArrayInputStream(body));
    } catch (IOException e) {
      answer(call, 400, "text/plain", "Der Auszug kam nicht an.");
      return;
    }
    if (!lines.isEmpty()) {
      post.attach(number, lines);
      counts.message(true);
    }
    answer(call, 200, "text/plain", "" + lines.size());
  }

  /** Mit JavaScript bekommt die Seite Nummer und Schlüssel, ohne geht es auf eine eigene Seite. */
  private void done(HttpExchange call, String number, String key) throws IOException {
    if (isScript(call)) answer(call, 200, "text/plain", number + " " + key);
    else redirect(call, "/mitmachen/danke/");
  }

  private void reply(HttpExchange call, int status, String title, String text) throws IOException {
    if (isScript(call)) answer(call, status, "text/plain", text);
    else html(call, status, Uebersicht.notice(title, text));
  }

  private synchronized void forgetSenders() {
    if (hour.plus(Duration.ofHours(1)).isAfter(Instant.now())) return;
    hour = Instant.now();
    sent.clear();
  }

  private synchronized boolean mayWrite(HttpExchange call) {
    forgetSenders();
    if (day.plus(Duration.ofDays(1)).isBefore(Instant.now())) {
      day = Instant.now();
      sentToday = 0;
    }
    return sent.merge(counts.check(address(call)), 1, Integer::sum) <= MESSAGES_PER_HOUR && ++sentToday <= MESSAGES_PER_DAY;
  }

  // ---------- Anmeldung ----------

  private void signIn(HttpExchange call) throws IOException {
    var form = form(call);
    long who = counts.check(address(call));
    String session = form == null ? null : access.signIn(who, form.getOrDefault("code", ""));
    if (session == null) {
      html(call, 401, Uebersicht.signIn(access.isBlocked(who) ? "Zu viele Versuche. In einer Viertelstunde geht es weiter." : "Der Code stimmt nicht."));
      return;
    }
    call.getResponseHeaders().add("Set-Cookie", cookie(session, Zugang.VALID.toSeconds()));
    redirect(call, "/postfach/");
  }

  private void excerpt(HttpExchange call) throws IOException {
    String query = call.getRequestURI().getQuery();
    byte[] packed = isSignedIn(call) && query != null && query.startsWith("nr=") ? post.excerpt(query.substring(3)) : null;
    if (packed == null) {
      html(call, 404, Uebersicht.notice("Hier ist nichts", "Diesen Auszug gibt es nicht."));
      return;
    }
    try (var in = new java.util.zip.GZIPInputStream(new java.io.ByteArrayInputStream(packed))) {
      call.getResponseHeaders().set("Content-Disposition", "attachment; filename=\"Auszug-" + query.substring(3) + ".txt\"");
      answer(call, 200, "text/plain", new String(in.readAllBytes(), StandardCharsets.UTF_8));
    }
  }

  private boolean isSignedIn(HttpExchange call) {
    for (String part : header(call, "Cookie").split(";\\s*")) if (part.startsWith(Zugang.COOKIE + "=") && access.isValid(part.substring(Zugang.COOKIE.length() + 1))) return true;
    return false;
  }

  /** Lax, damit auch ein Besuch über einen Link von außen als eigener erkannt wird. Geschrieben wird nur von der eigenen Seite aus. */
  private static String cookie(String value, long seconds) {
    return Zugang.COOKIE + "=" + value + "; Path=/; Max-Age=" + seconds + "; HttpOnly; Secure; SameSite=Lax";
  }

  // ---------- Kleinkram ----------

  private boolean isFromHere(HttpExchange call) {
    String origin = header(call, "Origin");
    return origin.isEmpty() || origin.equals(setup.address());
  }

  private static boolean isScript(HttpExchange call) {
    return !header(call, "X-Skript").isEmpty();
  }

  /** Die Adresse setzt der Webserver davor. Was ein Fremder selbst hineinschreibt, wirft er weg. */
  private static String address(HttpExchange call) {
    return header(call, "X-Forwarded-For");
  }

  private static String header(HttpExchange call, String name) {
    String value = call.getRequestHeaders().getFirst(name);
    return value == null ? "" : value;
  }

  /** Die Felder eines Formulars, oder null, wenn es zu groß ist oder von einer anderen Seite kommt. */
  private Map<String, String> form(HttpExchange call) throws IOException {
    byte[] body = isFromHere(call) ? body(call, MAX_FORM) : null;
    if (body == null) return null;
    var out = new HashMap<String, String>();
    for (String pair : new String(body, StandardCharsets.UTF_8).split("&")) {
      int equals = pair.indexOf('=');
      if (equals > 0) out.put(decode(pair.substring(0, equals)), decode(pair.substring(equals + 1)));
    }
    return out;
  }

  private static String decode(String text) {
    try {
      return URLDecoder.decode(text, StandardCharsets.UTF_8).replace("\r\n", "\n");
    } catch (IllegalArgumentException e) {
      return "";
    }
  }

  private static byte[] body(HttpExchange call, int max) throws IOException {
    byte[] body = call.getRequestBody().readNBytes(max + 1);
    return body.length > max ? null : body;
  }

  private static void redirect(HttpExchange call, String to) throws IOException {
    call.getResponseHeaders().set("Location", to);
    call.sendResponseHeaders(303, -1);
  }

  private static void html(HttpExchange call, int status, String text) throws IOException {
    answer(call, status, "text/html", text);
  }

  private static void answer(HttpExchange call, int status, String type, String text) throws IOException {
    byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
    call.getResponseHeaders().set("Content-Type", type + "; charset=utf-8");
    call.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
    call.getResponseBody().write(bytes);
  }
}
