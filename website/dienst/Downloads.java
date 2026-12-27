package dienst;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Wie oft die Setup-Datei jeder Version geladen wurde. Das zählt GitHub selbst, gefragt wird höchstens einmal in der Stunde. */
final class Downloads {
  record Release(String name, int count) {}

  private static final Pattern RELEASE = Pattern.compile("\"tag_name\":\\s*\"([^\"]{1,40})\"");
  private static final Pattern FILE = Pattern.compile("\"name\":\\s*\"Vadem-Setup\\.exe\".*?\"download_count\":\\s*(\\d+)", Pattern.DOTALL);

  private final URI address;
  private List<Release> known = List.of();
  private Instant next = Instant.MIN;

  Downloads(String address) {
    this.address = address.isEmpty() ? null : URI.create(address);
  }

  /** Leer, wenn GitHub gerade nicht antwortet und noch nie geantwortet hat. */
  synchronized List<Release> all() {
    if (address == null || Instant.now().isBefore(next)) return known;
    next = Instant.now().plus(Duration.ofHours(1));
    try (var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build()) {
      var answer = client.send(HttpRequest.newBuilder(address).timeout(Duration.ofSeconds(5)).header("Accept", "application/vnd.github+json").build(), HttpResponse.BodyHandlers.ofString());
      if (answer.statusCode() == 200) known = read(answer.body());
    } catch (IOException e) {
      System.err.println("GitHub antwortet nicht: " + e.getClass().getSimpleName());
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
    return known;
  }

  static List<Release> read(String json) {
    var out = new ArrayList<Release>();
    var tags = RELEASE.matcher(json).results().toList();
    for (int i = 0; i < tags.size(); i++) {
      var file = FILE.matcher(json).region(tags.get(i).end(), i + 1 < tags.size() ? tags.get(i + 1).start() : json.length());
      if (file.find()) out.add(new Release(tags.get(i).group(1), Integer.parseInt(file.group(1))));
    }
    return out;
  }
}
