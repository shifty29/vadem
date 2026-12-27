package vadem;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Fragt GitHub nach der neuesten Version, einmal beim Start und nur, wenn der Spieler es erlaubt hat. Klickt er auf „Aktualisieren“,
 * lädt sie das Installationsprogramm von dort. Die einzige Klasse, die ins Internet geht. Sie schickt nichts mit.
 */
final class Updates {
  static final String LATEST = "https://github.com/shifty29/vadem/releases/latest";
  private static final Pattern VERSION = Pattern.compile("/tag/v(\\d+(?:\\.\\d+){1,3})$");
  /** Darunter liegen je Version das Installationsprogramm und seine Prüfsumme. */
  static final String DOWNLOADS = "https://github.com/shifty29/vadem/releases/download/v";
  static final String SETUP = "/Vadem-Setup.exe";
  private static final int PATIENCE = 5000;
  private static final int LARGEST_SUM = 1000;
  private static final int LARGEST_SETUP = 200_000_000;

  private Updates() {}

  /** Meldet eine neuere Version. Ohne Internet oder bei Fehlern passiert nichts. */
  static void look(String address, String mine, Consumer<String> found) {
    Thread.ofPlatform().daemon().name("Update").start(() -> {
      try {
        String latest = latest(address);
        if (isNewer(latest, mine)) found.accept(latest);
      } catch (IOException | RuntimeException e) {
        // Beim nächsten Start klappt es vielleicht wieder. Zum Spielen braucht es das nicht.
      }
    });
  }

  /** GitHub leitet diese Adresse auf die neueste Version um. Das Ziel der Umleitung genügt, die Seite wird nicht geladen. */
  private static String latest(String address) throws IOException {
    var connection = (HttpURLConnection) URI.create(address).toURL().openConnection();
    connection.setRequestMethod("HEAD");
    connection.setInstanceFollowRedirects(false);
    connection.setConnectTimeout(PATIENCE);
    connection.setReadTimeout(PATIENCE);
    String target = connection.getHeaderField("Location");
    connection.disconnect();
    var match = VERSION.matcher(target == null ? "" : target);
    return match.find() ? match.group(1) : "";
  }

  /** Lädt das Installationsprogramm dieser Version. Weitergereicht wird es nur, wenn die Prüfsumme stimmt, also alles heil angekommen ist. */
  static void fetch(String address, String version, Consumer<byte[]> done, Runnable failed) {
    Thread.ofPlatform().daemon().name("Update").start(() -> {
      try {
        String wanted = new String(load(address + version + SETUP + ".sha256", LARGEST_SUM), StandardCharsets.US_ASCII).strip().split("\\s+")[0];
        byte[] setup = load(address + version + SETUP, LARGEST_SETUP);
        if (!HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(setup)).equalsIgnoreCase(wanted)) throw new IOException("Prüfsumme stimmt nicht");
        done.accept(setup);
      } catch (IOException | RuntimeException | NoSuchAlgorithmException e) {
        failed.run();
      }
    });
  }

  /** GitHub leitet auf seinen Speicher um. Woandershin folgt es nicht. */
  private static byte[] load(String address, int largest) throws IOException {
    var connection = (HttpURLConnection) URI.create(address).toURL().openConnection();
    String home = connection.getURL().getHost();
    connection.setConnectTimeout(PATIENCE);
    connection.setReadTimeout(PATIENCE);
    try (var stream = connection.getInputStream()) {
      String host = connection.getURL().getHost();
      if (!host.equals(home) && !host.endsWith(".githubusercontent.com")) throw new IOException("Fremde Adresse");
      byte[] data = stream.readNBytes(largest + 1);
      if (data.length > largest) throw new IOException("Zu groß");
      return data;
    } finally {
      connection.disconnect();
    }
  }

  static boolean isNewer(String other, String mine) {
    if (other.isEmpty()) return false;
    String[] a = other.split("\\.");
    String[] b = mine.split("\\.");
    for (int i = 0; i < Math.max(a.length, b.length); i++) {
      int difference = Integer.compare(i < a.length ? Integer.parseInt(a[i]) : 0, i < b.length ? Integer.parseInt(b[i]) : 0);
      if (difference != 0) return difference > 0;
    }
    return false;
  }
}
