package dienst;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.zip.GZIPOutputStream;

/** Prüft den Dienst der Website so, wie Browser und Webserver mit ihm reden. */
public final class Probe {
  private static final String CODE = "probe-code-1234567";
  private static final String FIREFOX = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0";
  private static final HttpClient CLIENT = HttpClient.newHttpClient();
  private static String root;

  public static void main(String[] args) {
    try {
      run(args);
      System.out.println("Alles in Ordnung");
      System.exit(0);
    } catch (Throwable e) {
      e.printStackTrace();
      System.exit(1);
    }
  }

  private static void run(String[] args) throws Exception {
    Path data = Files.createTempDirectory("dienst");
    var setup = new Dienst.Setup(0, data, Path.of("website/out"), "https://vadem.example", CODE, "");
    var service = new Dienst(setup);
    service.start();
    root = "http://localhost:" + service.port();

    counting(service, data);
    messages(data);
    excerpts(Files.readAllBytes(Path.of(args[0])), data);
    access();
    service.stop();
    restart(setup);
    small();
  }

  private static void counting(Dienst service, Path data) throws Exception {
    visit("/", "198.51.100.1", FIREFOX, "https://www.reddit.com/", "navigate");
    visit("/kampagne/akt-1/", "198.51.100.1", FIREFOX, "https://vadem.example/", "navigate");
    visit("/?von=discord", "198.51.100.2", FIREFOX, "", "navigate");
    visit("/herunterladen", "198.51.100.2", FIREFOX, "", "navigate");
    visit("/", "198.51.100.3", "Mozilla/5.0 (compatible; Googlebot/2.1)", "", "navigate");
    visit("/", "198.51.100.4", FIREFOX, "", "");
    visit("/wp-admin/", "198.51.100.5", FIREFOX, "", "navigate");
    visit("/", "198.51.100.6", FIREFOX, "https://<script>alert(1)</script>/", "navigate");
    service.save();
    String saved = Files.readString(data.resolve("zahlen.tsv"));
    String day = LocalDate.now(Zaehler.ZONE) + "\t";
    for (String line : List.of("besucher\talle\t3", "seite\t/\t3", "seite\t/kampagne/akt-1/\t1", "klick\tHerunterladen\t1", "herkunft\treddit.com\t1", "herkunft\tdiscord\t1", "automatisch\tAufrufe\t2", "sprache\tde\t3"))
      check(saved.contains(day + line + "\n"), "Gezählt: " + line.replace('\t', ' '));
    check(!saved.contains("198.51") && !saved.contains("Mozilla") && !saved.contains("wp-admin") && !saved.contains("script") && !saved.contains("vadem.example"), "Keine Adresse, kein Browser und nichts Erfundenes auf der Platte");
  }

  private static void messages(Path data) throws Exception {
    var sent = post("/mitmachen/senden", "text=Hallo+%3Cb%3EWelt%3C%2Fb%3E%0AZeile+2&kontakt=ich%40example.org&betreff=", "198.51.100.10", "https://vadem.example", true);
    check(sent.statusCode() == 200 && sent.body().matches("[A-Z2-9]{8} [A-Z2-9]{24}"), "Eine Nachricht bekommt eine Nummer");
    String saved = Files.readString(data.resolve("post").resolve(sent.body().substring(0, 8)).resolve("nachricht.txt"));
    check(saved.contains("Hallo <b>Welt</b>\nZeile 2") && saved.contains("ich@example.org") && !saved.contains("198.51"), "Gespeichert sind Text und Kontakt, nicht die Adresse");
    check(post("/mitmachen/senden", "text=ohne+Skript", "198.51.100.10", "https://vadem.example", false).headers().firstValue("location").orElse("").equals("/mitmachen/danke/"), "Ohne JavaScript geht es auf die Dankeseite");
    int before = count(data);
    check(post("/mitmachen/senden", "text=Werbung&betreff=x", "198.51.100.11", "", true).statusCode() == 200 && count(data) == before, "Wer das versteckte Feld ausfüllt, wird nicht gespeichert");
    check(post("/mitmachen/senden", "text=+++", "198.51.100.11", "", true).statusCode() == 400 && count(data) == before, "Leer geht nicht");
    check(post("/mitmachen/senden", "text=fremd", "198.51.100.11", "https://boese.example", true).statusCode() == 400 && count(data) == before, "Von einer anderen Website geht nicht");
    check(post("/mitmachen/senden", "text=" + "x".repeat(50_000), "198.51.100.11", "", true).statusCode() == 400 && count(data) == before, "Viel zu lang geht nicht");
    for (int i = 0; i < 3; i++) post("/mitmachen/senden", "text=noch+eine", "198.51.100.10", "", true);
    check(post("/mitmachen/senden", "text=zu+viele", "198.51.100.10", "", true).statusCode() == 429, "Nach fünf in einer Stunde ist Pause");
    check(post("/mitmachen/senden", "text=ein+anderer", "198.51.100.12", "", true).statusCode() == 200, "Andere dürfen weiter schreiben");
  }

  private static void excerpts(byte[] fromBrowser, Path data) throws Exception {
    String[] sent = post("/mitmachen/senden", "text=mit+Auszug", "198.51.100.20", "", true).body().split(" ");
    Path file = data.resolve("post").resolve(sent[0]).resolve("auszug.txt.gz");
    check(upload(fromBrowser, "falsch").statusCode() == 400 && !Files.exists(file), "Ohne Schlüssel kommt kein Auszug an");
    var done = upload(fromBrowser, sent[1]);
    check(done.statusCode() == 200 && done.body().equals("12"), "Alles, was der Browser übrig lässt, lässt auch der Dienst durch: " + done.body());
    check(upload(fromBrowser, sent[1]).statusCode() == 400, "Der Schlüssel gilt nur einmal");
    String key = post("/mitmachen/senden", "text=gefaelscht", "198.51.100.20", "", true).body().split(" ")[1];
    String line = "2000/01/01 00:00:00 1 a [INFO Client 1] ";
    String forged = String.join("\n", "irgendein Text", line + "Heldin: ich wohne hier", line + ": Heldin (Ranger) is now level 3", line + "#Fremder: hallo", line + "Magnus: im falschen Gebiet", line + "Boese Person: schau https://example.org", line + ": Figur1 (Ranger) is now level 3",
        "2026/12/20 18:00:00 1 a [INFO Client 1] Una: echtes Datum", line + "The Rust King: " + "x".repeat(900)) + "\n";
    check(upload(pack(forged), key).body().equals("1"), "Von einem gefälschten Auszug bleibt nur die eine erlaubte Zeile");
    key = post("/mitmachen/senden", "text=kaputt", "198.51.100.20", "", true).body().split(" ")[1];
    check(upload("kein gzip".getBytes(StandardCharsets.UTF_8), key).statusCode() == 400, "Etwas anderes als ein Auszug wird abgelehnt");
    key = post("/mitmachen/senden", "text=bombe", "198.51.100.21", "", true).body().split(" ")[1];
    check(upload(pack("0".repeat(40_000_000)), key).statusCode() == 400, "Entpackt es sich riesig, bricht der Dienst ab");
  }

  private static void access() throws Exception {
    check(get("/postfach/", "").body().contains("Zugangscode") && !get("/postfach/", "").body().contains("Welt"), "Ohne Anmeldung steht im Postfach nichts");
    for (String forged : List.of("x", "9999999999.00", "9999999999.", ".", "99999999999999999999.aa")) check(get("/postfach/", Zugang.COOKIE + "=" + forged).body().contains("Zugangscode"), "Ein erfundenes Cookie hilft nicht: " + forged);
    var in = post("/postfach/anmelden", "code=" + CODE, "198.51.100.30", "https://vadem.example", false);
    String set = in.headers().firstValue("set-cookie").orElse("");
    check(in.statusCode() == 303 && set.contains("HttpOnly") && set.contains("Secure") && set.contains("SameSite=Lax"), "Mit dem Code geht es hinein");
    String cookie = set.substring(0, set.indexOf(';'));
    String page = get("/postfach/", cookie).body();
    check(page.contains("Hallo &lt;b&gt;Welt&lt;/b&gt;") && !page.contains("<b>Welt"), "Was andere schreiben, bleibt Text");
    check(page.contains("reddit.com") && page.contains("Besucher heute") && page.contains("12 Zeilen"), "Zahlen und Auszug stehen da");
    var number = java.util.regex.Pattern.compile("auszug\\?nr=([A-Z2-9]{8})").matcher(page).results().map(m -> m.group(1)).toList().getLast();
    check(get("/postfach/auszug?nr=" + number, cookie).body().lines().count() == 12 && get("/postfach/auszug?nr=" + number, "").statusCode() == 404, "Den Auszug gibt es nur angemeldet");
    for (String wrong : List.of("../../etc", "..", "", "AAAAAAAA", "%2e%2e")) check(get("/postfach/auszug?nr=" + wrong, cookie).statusCode() == 404, "Eine falsche Nummer führt nirgends hin: " + wrong);
    send("/postfach/loeschen", "nr=" + number, "", "https://vadem.example");
    check(get("/postfach/", cookie).body().contains(number), "Löschen geht nur angemeldet");
    send("/postfach/loeschen", "nr=" + number, cookie, "https://boese.example");
    check(get("/postfach/", cookie).body().contains(number), "und nicht von einer anderen Website aus");
    send("/postfach/loeschen", "nr=" + number, cookie, "https://vadem.example");
    check(!get("/postfach/", cookie).body().contains(number), "Gelöscht ist gelöscht");
    String before = get("/postfach/", cookie).body().replaceAll("(?s).*Besucher heute</dt><dd>(\\d+)<.*", "$1");
    CLIENT.send(HttpRequest.newBuilder(URI.create(root + "/zaehlen")).header("X-Forwarded-For", "198.51.100.99").header("X-Forwarded-Uri", "/").header("User-Agent", FIREFOX).header("Sec-Fetch-Mode", "navigate").header("Cookie", cookie).build(), HttpResponse.BodyHandlers.ofString());
    check(get("/postfach/", cookie).body().contains("Besucher heute</dt><dd>" + before + "<"), "Eigene Besuche zählen nicht");
    for (int i = 0; i < 8; i++) check0(post("/postfach/anmelden", "code=falsch" + i, "198.51.100.31", "", false).statusCode() == 401, "Falscher Code");
    check(post("/postfach/anmelden", "code=" + CODE, "198.51.100.31", "", false).body().contains("Zu viele Versuche"), "Nach acht falschen Codes ist Pause");
    check(post("/postfach/anmelden", "code=" + CODE, "198.51.100.32", "", false).statusCode() == 303, "aber nur für diesen Absender");
  }

  private static void restart(Dienst.Setup setup) throws Exception {
    var again = new Dienst(setup);
    again.start();
    root = "http://localhost:" + again.port();
    String cookie = post("/postfach/anmelden", "code=" + CODE, "198.51.100.40", "", false).headers().firstValue("set-cookie").orElse("").replaceAll(";.*", "");
    String page = get("/postfach/", cookie).body();
    check(page.contains("Besucher heute</dt><dd>3<") && page.contains("Hallo &lt;b&gt;"), "Nach einem Neustart sind Zahlen und Nachrichten noch da");
    again.stop();
  }

  private static void small() throws Exception {
    check(Downloads.read("[{\"tag_name\": \"v2.0\",\"assets\":[{\"name\":\"Vadem-Setup.exe.sha256\",\"download_count\":9},{\"name\":\"Vadem-Setup.exe\",\"size\":5,\"download_count\":7}]},{\"tag_name\":\"v1.0\",\"assets\":[]}]").equals(List.of(new Downloads.Release("v2.0", 7))), "Downloads aus der Antwort von GitHub");
    var counts = new Zaehler(Files.createTempDirectory("leer").resolve("zahlen.tsv"), Set.of("/"), "vadem.example");
    for (int i = 0; i < 500; i++) counts.visit(new Zaehler.Call("a" + i, "von=quelle" + i, "/", FIREFOX, "", "de", "navigate"));
    check(counts.names("herkunft", 1).size() == 200 && counts.sum("besucher", 1) == 500, "Mit Erfundenem lässt sich die Liste nicht füllen");
    check(Uebersicht.overview(counts, List.of(), List.of()).contains("Noch keine Nachricht"), "Ein leeres Postfach");
  }

  // ---------- Werkzeug ----------

  private static void visit(String uri, String address, String agent, String referrer, String mode) throws Exception {
    var request = HttpRequest.newBuilder(URI.create(root + "/zaehlen")).header("X-Forwarded-For", address).header("X-Forwarded-Uri", uri).header("User-Agent", agent).header("Accept-Language", "de-DE,de;q=0.9");
    if (!referrer.isEmpty()) request.header("Referer", referrer);
    if (!mode.isEmpty()) request.header("Sec-Fetch-Mode", mode);
    check0(CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString()).statusCode() == 204, "Zählen antwortet immer gleich");
  }

  private static HttpResponse<String> post(String path, String body, String address, String origin, boolean script) throws Exception {
    var request = HttpRequest.newBuilder(URI.create(root + path)).header("X-Forwarded-For", address).POST(HttpRequest.BodyPublishers.ofString(body));
    if (!origin.isEmpty()) request.header("Origin", origin);
    if (script) request.header("X-Skript", "1");
    return CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString());
  }

  private static void send(String path, String body, String cookie, String origin) throws Exception {
    CLIENT.send(HttpRequest.newBuilder(URI.create(root + path)).header("Cookie", cookie).header("Origin", origin).POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
  }

  private static HttpResponse<String> upload(byte[] body, String key) throws Exception {
    return CLIENT.send(HttpRequest.newBuilder(URI.create(root + "/mitmachen/auszug")).header("X-Schluessel", key).POST(HttpRequest.BodyPublishers.ofByteArray(body)).build(), HttpResponse.BodyHandlers.ofString());
  }

  private static HttpResponse<String> get(String path, String cookie) throws Exception {
    return CLIENT.send(HttpRequest.newBuilder(URI.create(root + path)).header("Cookie", cookie).build(), HttpResponse.BodyHandlers.ofString());
  }

  private static byte[] pack(String text) throws Exception {
    var out = new ByteArrayOutputStream();
    try (var zip = new GZIPOutputStream(out)) {
      new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)).transferTo(zip);
    }
    return out.toByteArray();
  }

  private static int count(Path data) throws Exception {
    try (var all = Files.list(data.resolve("post"))) {
      return (int) all.count();
    }
  }

  private static void check(boolean ok, String what) {
    check0(ok, what);
    System.out.println("ok  " + what);
  }

  private static void check0(boolean ok, String what) {
    if (!ok) throw new AssertionError(what);
  }
}
