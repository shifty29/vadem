package vadem;

import java.util.regex.Pattern;

/** Eine Meldung mit Zeitpunkt: entweder aus dem Log des Spiels oder ein eigener Eintrag mit ! am Anfang. */
record Entry(String time, String text) {
  private static final Pattern LINE = Pattern.compile("^(\\d{4}/\\d\\d/\\d\\d \\d\\d:\\d\\d:\\d\\d) .*?\\[(?:INFO|DEBUG) Client \\d+] (.*)$");

  boolean isOwn() {
    return text.startsWith("!");
  }

  /** Liest eine Logzeile. Chat, technische Zeilen und alles andere ergeben null. */
  static Entry fromLog(String line) {
    var match = LINE.matcher(line);
    if (!match.find()) return null;
    String text = match.group(2).strip();
    return text.isEmpty() || "#$%&@[!".indexOf(text.charAt(0)) >= 0 ? null : new Entry(match.group(1), text);
  }
}
