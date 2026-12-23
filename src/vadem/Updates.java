package vadem;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Fragt GitHub nach der neuesten Version, einmal beim Start und nur, wenn der Spieler es erlaubt hat. Die einzige
 * Klasse, die ins Internet geht. Sie schickt nichts mit und lädt nichts herunter.
 */
final class Updates {
  static final String LATEST = "https://github.com/shifty29/vadem/releases/latest";
  private static final Pattern VERSION = Pattern.compile("/tag/v(\\d+(?:\\.\\d+){1,3})$");
  private static final int PATIENCE = 5000;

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
