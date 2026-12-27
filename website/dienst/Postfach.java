package dienst;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.zip.GZIPOutputStream;

/** Nachrichten von der Website, je eine in einem eigenen Ordner. Nach einem Jahr verschwinden sie von selbst. */
final class Postfach {
  static final Duration KEPT = Duration.ofDays(365);
  static final int MAX_TEXT = 5000;
  private static final int MAX_MESSAGES = 2000;
  private static final Pattern NUMBER = Pattern.compile("[A-Z2-9]{8}");
  private static final String SIGNS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  private static final SecureRandom RANDOM = new SecureRandom();

  record Message(String number, Instant time, String contact, String text, int lines) {}

  /** Wer eben geschrieben hat, darf zu genau dieser Nachricht einen Auszug nachreichen, zehn Minuten lang und einmal. */
  private record Ticket(String number, Instant until) {}

  private final Path folder;
  private final Map<String, Ticket> tickets = new HashMap<>();

  Postfach(Path folder) throws IOException {
    this.folder = Files.createDirectories(folder);
  }

  synchronized boolean isFull() throws IOException {
    try (var all = Files.list(folder)) {
      return all.count() >= MAX_MESSAGES;
    }
  }

  synchronized Message add(String text, String contact) throws IOException {
    var message = new Message(random(8), Instant.now(), oneLine(contact, 200), cut(text.strip(), MAX_TEXT), 0);
    Path place = Files.createDirectory(folder.resolve(message.number()));
    Files.writeString(place.resolve("nachricht.txt"), message.time() + "\n" + message.contact() + "\n" + message.text() + "\n");
    return message;
  }

  synchronized String ticket(String number) {
    tickets.values().removeIf(t -> t.until().isBefore(Instant.now()));
    String key = random(24);
    tickets.put(key, new Ticket(number, Instant.now().plus(Duration.ofMinutes(10))));
    return key;
  }

  /** Die Nummer der Nachricht, zu der dieser Schlüssel gehört, oder null. Danach gilt er nicht mehr. */
  synchronized String redeem(String key) {
    var ticket = tickets.remove(key);
    return ticket == null || ticket.until().isBefore(Instant.now()) ? null : ticket.number();
  }

  synchronized void attach(String number, List<String> lines) throws IOException {
    if (!Files.isDirectory(folder.resolve(number))) return;
    try (var out = new BufferedWriter(new OutputStreamWriter(new GZIPOutputStream(Files.newOutputStream(folder.resolve(number).resolve("auszug.txt.gz"))), StandardCharsets.UTF_8))) {
      for (String line : lines) out.write(line + "\n");
    }
    Files.writeString(folder.resolve(number).resolve("zeilen"), "" + lines.size());
  }

  /** Alle Nachrichten, die neueste zuerst. Eine beschädigte fehlt, die anderen bleiben. */
  synchronized List<Message> all() throws IOException {
    var out = new ArrayList<Message>();
    try (var places = Files.list(folder)) {
      for (Path place : places.toList()) {
        try {
          String[] parts = Files.readString(place.resolve("nachricht.txt")).split("\n", 3);
          Path lines = place.resolve("zeilen");
          out.add(new Message(place.getFileName().toString(), Instant.parse(parts[0]), parts[1], parts[2].strip(), Files.exists(lines) ? Integer.parseInt(Files.readString(lines)) : 0));
        } catch (IOException | RuntimeException e) {
          System.err.println("Nachricht nicht lesbar: " + place.getFileName());
        }
      }
    }
    out.sort(Comparator.comparing(Message::time).reversed());
    return out;
  }

  /** Der gepackte Auszug zu einer Nachricht, oder null. */
  synchronized byte[] excerpt(String number) throws IOException {
    if (!NUMBER.matcher(number).matches()) return null;
    Path file = folder.resolve(number).resolve("auszug.txt.gz");
    return Files.exists(file) ? Files.readAllBytes(file) : null;
  }

  synchronized void delete(String number) throws IOException {
    Path place = folder.resolve(number);
    if (!NUMBER.matcher(number).matches() || !Files.isDirectory(place)) return;
    try (var files = Files.list(place)) {
      for (Path file : files.toList()) Files.delete(file);
    }
    Files.delete(place);
  }

  synchronized void deleteOld() throws IOException {
    for (var message : all()) if (message.time().plus(KEPT).isBefore(Instant.now())) delete(message.number());
  }

  private static String random(int length) {
    var out = new StringBuilder();
    for (int i = 0; i < length; i++) out.append(SIGNS.charAt(RANDOM.nextInt(SIGNS.length())));
    return out.toString();
  }

  private static String oneLine(String text, int max) {
    return cut(text.replaceAll("\\s+", " ").strip(), max);
  }

  private static String cut(String text, int max) {
    return text.length() <= max ? text : text.substring(0, max);
  }
}
