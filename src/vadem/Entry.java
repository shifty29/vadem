package vadem;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.regex.Pattern;

/** Eine Meldung mit Zeitpunkt: entweder aus dem Log des Spiels oder ein eigener Eintrag mit ! am Anfang. */
record Entry(String time, String text) {
  private static final Pattern LINE = Pattern.compile("^(\\d{4}/\\d\\d/\\d\\d \\d\\d:\\d\\d:\\d\\d) .*?\\[(?:INFO|DEBUG) Client \\d+] (.*)$");

  /** Streng: Den 30. Februar oder 25 Uhr gibt es nicht. */
  private static final DateTimeFormatter STRICT = DateTimeFormatter.ofPattern("uuuu/MM/dd HH:mm:ss").withResolverStyle(ResolverStyle.STRICT);

  boolean isOwn() {
    return text.startsWith("!");
  }

  /** Liest eine Logzeile. Chat, technische Zeilen und alles andere ergeben null. */
  static Entry fromLog(String line) {
    var match = LINE.matcher(line);
    if (!match.find()) return null;
    String text = match.group(2).strip();
    return text.isEmpty() || "#$%&@[!".indexOf(text.charAt(0)) >= 0 || !isTime(match.group(1)) ? null : new Entry(match.group(1), text);
  }

  /** Meldet das Spiel hier selbst diesen Text, etwa „[WINDOW] Lost focus“? In einem Gespräch steht davor noch der Kanal oder ein Name. */
  static boolean isSystem(String line, String text) {
    if (!line.contains(text)) return false;
    var match = LINE.matcher(line);
    return match.find() && match.group(2).startsWith(text);
  }

  /** Ist das ein Zeitpunkt, den es gibt? Eine beschädigte Zeile nennt manchmal einen, an dem alles Rechnen scheitert. */
  static boolean isTime(String text) {
    try {
      LocalDateTime.parse(text, STRICT);
      return true;
    } catch (DateTimeParseException e) {
      return false;
    }
  }
}
