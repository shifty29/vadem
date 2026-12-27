package dienst;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;

/**
 * Welche Zeilen einer Client.txt hier ankommen dürfen. Der Browser schneidet alles andere vorher weg, und hier gilt dieselbe
 * Regeldatei noch einmal: Was nicht ausdrücklich erlaubt ist, wird nicht gespeichert, egal wer es schickt.
 */
final class Auszug {
  static final int MAX_LINES = 60_000;
  private static final int MAX_LINE = 600;
  /** So schreibt der Browser jede Zeile neu: Die Zeit beginnt bei null, Kennungen und Name des PCs fehlen. */
  private static final Pattern SHAPE = Pattern.compile("^200\\d/\\d\\d/\\d\\d \\d\\d:\\d\\d:\\d\\d 1 a \\[INFO Client 1] (.+)$");
  private static final Pattern ALIAS = Pattern.compile("Figur\\d{1,4}");
  private static final Pattern AREA = Pattern.compile("^Generating level \\d+ area \"([^\"]+)\"");

  private final List<Pattern> patterns = new ArrayList<>();
  private final Set<String> speakers = new HashSet<>();
  private Pattern speech;
  private Pattern never;

  Auszug(Path rules) throws IOException {
    for (String line : Files.readAllLines(rules)) {
      if (line.isBlank() || line.startsWith("#")) continue;
      String value = line.substring(line.indexOf(": ") + 2);
      switch (line.substring(0, line.indexOf(": "))) {
        case "muster" -> patterns.add(Pattern.compile(value));
        case "satz" -> speech = Pattern.compile(value);
        case "nie" -> never = Pattern.compile(value);
        case "sprecher" -> speakers.add(value);
        case "ab" -> { } // Das Datum kennt nur der Browser. Hier kommt es nicht mehr an.
        default -> throw new IOException("Unbekannte Regel: " + line);
      }
    }
    if (patterns.isEmpty() || speech == null || never == null) throw new IOException("Regeln unvollständig: " + rules);
  }

  /** Wo jemand nach dieser Zeile ist. */
  private static String area(String line, String before) {
    var shape = SHAPE.matcher(line);
    var area = shape.matches() ? AREA.matcher(shape.group(1)) : null;
    return area != null && area.find() ? area.group(1) : before;
  }

  /** Darf diese Zeile in diesem Gebiet bleiben? In einer Meldung des Spiels steht ein Spielername immer in der ersten Gruppe, und dort muss er schon ersetzt sein. */
  boolean isAllowed(String line, String area) {
    var shape = SHAPE.matcher(line);
    if (line.length() > MAX_LINE || !shape.matches()) return false;
    String text = shape.group(1);
    for (var pattern : patterns) {
      var match = pattern.matcher(text);
      if (match.matches()) return match.groupCount() == 0 || ALIAS.matcher(match.group(1)).matches();
    }
    var said = speech.matcher(text);
    return said.matches() && (said.group(1).contains(" ") || speakers.contains(said.group(1)) || speakers.contains(said.group(1) + " @ " + area)) && !never.matcher(said.group(2)).find();
  }

  /** Liest einen gepackten Auszug und behält nur erlaubte Zeilen. Wird er entpackt zu groß, ist er keiner von uns. */
  List<String> read(InputStream packed) throws IOException {
    var kept = new ArrayList<String>();
    try (var in = new BufferedReader(new InputStreamReader(new Limited(new GZIPInputStream(packed), 16_000_000), StandardCharsets.UTF_8))) {
      String area = "";
      for (String line; (line = in.readLine()) != null && kept.size() < MAX_LINES;) {
        area = area(line, area);
        if (isAllowed(line, area)) kept.add(line);
      }
    }
    return kept;
  }

  /** Bricht nach einer festen Menge ab, damit ein kleines Paket nicht riesig entpackt. */
  private static final class Limited extends InputStream {
    private final InputStream in;
    private long left;

    Limited(InputStream in, long left) {
      this.in = in;
      this.left = left;
    }

    @Override
    public int read() throws IOException {
      if (left-- <= 0) throw new IOException("Zu groß");
      return in.read();
    }

    @Override
    public int read(byte[] buffer, int from, int length) throws IOException {
      if (left <= 0) throw new IOException("Zu groß");
      int n = in.read(buffer, from, (int) Math.min(length, left));
      left -= Math.max(0, n);
      return n;
    }

    @Override
    public void close() throws IOException {
      in.close();
    }
  }
}
