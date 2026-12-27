package dienst;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * Zählt Besuche, ohne jemanden wiederzuerkennen. Auf der Platte stehen nur Summen je Tag. Ob jemand heute schon da war, sagt eine
 * Prüfzahl aus Adresse, Browser und einer Zufallszahl. Beides liegt nur im Arbeitsspeicher und ist am nächsten Tag weg.
 */
final class Zaehler {
  static final ZoneId ZONE = ZoneId.of("Europe/Berlin");
  /** Mehr verschiedene Namen je Art und Tag gibt es nicht. Sonst könnte jemand die Liste mit Erfundenem füllen. */
  private static final int MAX_NAMES = 200;
  private static final Pattern MACHINE = Pattern.compile("bot|crawl|spider|slurp|preview|headless|python|curl|wget|scan|monitor|fetch|http", Pattern.CASE_INSENSITIVE);
  private static final Pattern HOST = Pattern.compile("^https?://(?:www\\.)?([a-z0-9-]{1,63}(?:\\.[a-z0-9-]{1,63}){1,6})(?::\\d+)?(?:/.*)?$");
  private static final Pattern SOURCE = Pattern.compile("(?:^|&)von=([a-z0-9-]{1,24})(?:&|$)");

  private final Path file;
  private final Set<String> pages;
  private final String own;
  /** Tag, dann „Art Tabulator Name“, dann Summe. */
  private final TreeMap<LocalDate, Map<String, Integer>> days = new TreeMap<>();
  private final Set<Long> seen = new HashSet<>();
  private final byte[] salt = new byte[32];
  private LocalDate today = LocalDate.MIN;
  private boolean changed;

  Zaehler(Path file, Set<String> pages, String own) throws IOException {
    this.file = file;
    this.pages = pages;
    this.own = own;
    if (Files.exists(file)) for (String line : Files.readAllLines(file)) {
      String[] parts = line.split("\t");
      if (parts.length == 4) days.computeIfAbsent(LocalDate.parse(parts[0]), d -> new LinkedHashMap<>()).put(parts[1] + "\t" + parts[2], Integer.parseInt(parts[3]));
    }
  }

  /** Was der Webserver über einen Aufruf weiß. Leere Angaben sind erlaubt. */
  record Call(String address, String query, String path, String agent, String referrer, String language, String mode) {}

  /** Zählt einen Aufruf. Suchmaschinen und andere Programme stehen getrennt, denn sie sind keine Besucher. */
  synchronized void visit(Call call) {
    boolean download = call.path().equals("/herunterladen");
    if (!download && !pages.contains(call.path())) return;
    // Jeder heutige Browser sagt dazu, dass jemand die Seite geöffnet hat. Programme tun das selten.
    if (!call.mode().equals("navigate") || call.agent().isEmpty() || MACHINE.matcher(call.agent()).find()) {
      add("automatisch", "Aufrufe");
      return;
    }
    boolean first = remember(call.address(), call.agent());
    if (first) {
      add("besucher", "alle");
      add("sprache", language(call.language()));
    }
    add(download ? "klick" : "seite", download ? "Herunterladen" : call.path());
    String from = source(call);
    if (!from.isEmpty()) add("herkunft", from);
  }

  synchronized void message(boolean withExcerpt) {
    add("klick", withExcerpt ? "Auszug geschickt" : "Nachricht geschickt");
  }

  /** Ein Zusatz wie ?von=discord geht vor, denn viele Programme sagen nicht, woher der Klick kam. */
  private String source(Call call) {
    var named = SOURCE.matcher(call.query());
    if (named.find()) return named.group(1);
    var host = HOST.matcher(call.referrer().toLowerCase());
    return host.matches() && !host.group(1).equals(own) ? host.group(1) : "";
  }

  private static String language(String header) {
    String code = header.strip().toLowerCase();
    return code.length() >= 2 && code.substring(0, 2).matches("[a-z]{2}") ? code.substring(0, 2) : "unbekannt";
  }

  private void add(String kind, String name) {
    startDay();
    var day = days.computeIfAbsent(today, d -> new LinkedHashMap<>());
    String key = kind + "\t" + name;
    if (!day.containsKey(key) && day.keySet().stream().filter(k -> k.startsWith(kind + "\t")).count() >= MAX_NAMES) return;
    day.merge(key, 1, Integer::sum);
    changed = true;
  }

  /** Damit die Prüfzahlen auch dann um Mitternacht verschwinden, wenn gerade niemand kommt. */
  synchronized void forget() {
    startDay();
  }

  private void startDay() {
    var now = LocalDate.now(ZONE);
    if (now.equals(today)) return;
    today = now;
    seen.clear();
    new SecureRandom().nextBytes(salt);
  }

  private boolean remember(String address, String agent) {
    startDay();
    return seen.size() < 200_000 && seen.add(check(address + "\n" + agent));
  }

  /** Dieselbe Prüfzahl für dieselbe Adresse, nur bis Mitternacht. Damit lässt sich auch begrenzen, wer wie oft schreibt. */
  synchronized long check(String text) {
    startDay();
    try {
      var digest = MessageDigest.getInstance("SHA-256");
      digest.update(salt);
      return java.nio.ByteBuffer.wrap(digest.digest(text.getBytes(StandardCharsets.UTF_8))).getLong();
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  synchronized void save() throws IOException {
    if (!changed) return;
    var lines = new ArrayList<String>();
    days.forEach((day, sums) -> sums.forEach((key, sum) -> lines.add(day + "\t" + key + "\t" + sum)));
    Path next = file.resolveSibling(file.getFileName() + ".neu");
    Files.write(next, lines);
    Files.move(next, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    changed = false;
  }

  // ---------- Für die Übersicht ----------

  /** Summe einer Art über die letzten Tage, heute eingeschlossen. */
  synchronized int sum(String kind, int lastDays) {
    return names(kind, lastDays).stream().mapToInt(Map.Entry::getValue).sum();
  }

  /** Alle Namen einer Art mit ihren Summen, der größte zuerst. */
  synchronized List<Map.Entry<String, Integer>> names(String kind, int lastDays) {
    var sums = new LinkedHashMap<String, Integer>();
    days.tailMap(LocalDate.now(ZONE).minusDays(lastDays - 1L)).values().forEach(day -> day.forEach((key, sum) -> {
      if (key.startsWith(kind + "\t")) sums.merge(key.substring(kind.length() + 1), sum, Integer::sum);
    }));
    return sums.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).toList();
  }

  synchronized int onDay(String kind, LocalDate day) {
    return days.getOrDefault(day, Map.of()).entrySet().stream().filter(e -> e.getKey().startsWith(kind + "\t")).mapToInt(Map.Entry::getValue).sum();
  }

  synchronized LocalDate firstDay() {
    return days.isEmpty() ? LocalDate.now(ZONE) : days.firstKey();
  }
}
