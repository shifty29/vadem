package dienst;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Die Seiten hinter der Anmeldung und die kurzen Antworten an jemanden ohne JavaScript. */
final class Uebersicht {
  private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d. MMMM", Locale.GERMAN);
  private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("d. MMMM yyyy, HH:mm", Locale.GERMAN);
  private static final int DAYS = 30;

  private Uebersicht() {}

  static String signIn(String hint) {
    return page("Postfach", "<section class=\"seitenkopf\"><h1>Postfach</h1>" + (hint.isEmpty() ? "" : "<p class=\"hinweis\">" + escape(hint) + "</p>")
        + "<form class=\"brief\" method=\"post\" action=\"/postfach/anmelden\"><label for=\"code\">Zugangscode</label><input id=\"code\" name=\"code\" type=\"password\" autocomplete=\"current-password\" required autofocus>"
        + "<p><button class=\"knopf\">Anmelden</button></p></form></section>");
  }

  static String notice(String title, String text) {
    return page(title, "<section class=\"seitenkopf\"><h1>" + escape(title) + "</h1><p>" + escape(text) + "</p><p><a href=\"/mitmachen/\">Zurück</a></p></section>");
  }

  static String overview(Zaehler counts, List<Postfach.Message> messages, List<Downloads.Release> releases) {
    var out = new StringBuilder("<section class=\"seitenkopf\"><h1>Postfach</h1>");
    out.append("<dl class=\"zahlen\">").append(figure("Besucher heute", counts.sum("besucher", 1))).append(figure("in 7 Tagen", counts.sum("besucher", 7))).append(figure("in 30 Tagen", counts.sum("besucher", DAYS)))
        .append(figure("Klicks auf Herunterladen, 30 Tage", counts.names("klick", DAYS).stream().filter(e -> e.getKey().equals("Herunterladen")).mapToInt(Map.Entry::getValue).sum())).append("</dl></section>");
    out.append("<section class=\"reihen\"><h2>Besucher je Tag</h2>").append(chart(counts)).append("<p class=\"leise\">Gezählt wird seit ").append(counts.firstDay().format(DAY))
        .append(". Wer an zwei Tagen kommt, zählt zweimal. Deine eigenen Besuche zählen nicht, solange du hier angemeldet bist.</p></section>");
    out.append("<section class=\"tafeln\">").append(table("Woher", counts.names("herkunft", DAYS), "Noch hat keine andere Seite jemanden geschickt.")).append(table("Seiten", counts.names("seite", DAYS), "Noch nichts."))
        .append(table("Sprache des Browsers", counts.names("sprache", DAYS), "Noch nichts.")).append(table("Was sie getan haben", counts.names("klick", DAYS), "Noch nichts."))
        .append(table("Geladen bei GitHub, insgesamt", releases.stream().map(r -> Map.entry(r.name(), r.count())).toList(), "GitHub antwortet gerade nicht."))
        .append(table("Suchmaschinen und Programme", counts.names("automatisch", DAYS), "Noch nichts.")).append("</section>");
    out.append("<section class=\"reihen\" id=\"nachrichten\"><h2>").append(messages.isEmpty() ? "Noch keine Nachricht" : messages.size() == 1 ? "1 Nachricht" : messages.size() + " Nachrichten").append("</h2>");
    for (var message : messages) out.append(message(message));
    return page("Postfach", out.append("<form method=\"post\" action=\"/postfach/abmelden\"><button class=\"knopf still\">Abmelden</button></form></section>").toString());
  }

  private static String message(Postfach.Message message) {
    String number = message.number();
    return "<article class=\"nachricht\"><p class=\"leise\">" + ZonedDateTime.ofInstant(message.time(), Zaehler.ZONE).format(TIME) + " Uhr, Nummer " + number
        + (message.contact().isEmpty() ? ", ohne Kontakt" : ", Antwort an <b>" + escape(message.contact()) + "</b>") + "</p><p class=\"text\">" + escape(message.text()) + "</p>"
        + (message.lines() == 0 ? "" : "<p><a href=\"/postfach/auszug?nr=" + number + "\">Auszug aus der Client.txt laden</a>, " + message.lines() + " Zeilen</p>")
        + "<details><summary>Löschen</summary><form method=\"post\" action=\"/postfach/loeschen\"><input type=\"hidden\" name=\"nr\" value=\"" + number + "\"><button class=\"knopf still\">Endgültig löschen</button></form></details></article>";
  }

  private static String figure(String name, int value) {
    return "<div><dt>" + name + "</dt><dd>" + value + "</dd></div>";
  }

  /** Ein Balken je Tag. Die Zahl steht am Balken, wenn man darauf zeigt, und für Vorleseprogramme in der Beschreibung. */
  private static String chart(Zaehler counts) {
    var today = LocalDate.now(Zaehler.ZONE);
    int most = 1;
    for (int i = 0; i < DAYS; i++) most = Math.max(most, counts.onDay("besucher", today.minusDays(i)));
    var bars = new StringBuilder();
    for (int i = 0; i < DAYS; i++) {
      var day = today.minusDays(DAYS - 1L - i);
      int value = counts.onDay("besucher", day);
      int height = value == 0 ? 2 : Math.max(4, Math.round(150f * value / most));
      bars.append("<g><title>").append(day.format(DAY)).append(": ").append(value).append("</title><rect class=\"").append(value == 0 ? "leer" : "voll").append("\" x=\"").append(i * 20 + 2).append("\" y=\"").append(170 - height)
          .append("\" width=\"16\" height=\"").append(height).append("\" rx=\"3\"/></g>");
      if (value > 0 && (value == most || i == DAYS - 1)) bars.append("<text x=\"").append(i * 20 + 10).append("\" y=\"").append(163 - height).append("\">").append(value).append("</text>");
    }
    return "<svg class=\"balken\" viewBox=\"0 0 600 196\" role=\"img\" aria-label=\"Besucher je Tag, höchstens " + most + "\">" + bars + "<text class=\"anfang\" x=\"2\" y=\"190\">" + today.minusDays(DAYS - 1L).format(DAY)
        + "</text><text class=\"ende\" x=\"598\" y=\"190\">heute</text></svg>";
  }

  private static String table(String title, List<Map.Entry<String, Integer>> rows, String empty) {
    var out = new StringBuilder("<div><h2>").append(title).append("</h2>");
    if (rows.isEmpty()) return out.append("<p class=\"leise\">").append(empty).append("</p></div>").toString();
    out.append("<table>");
    for (var row : rows.subList(0, Math.min(12, rows.size()))) out.append("<tr><td>").append(escape(row.getKey())).append("</td><td>").append(row.getValue()).append("</td></tr>");
    return out.append("</table></div>").toString();
  }

  private static String page(String title, String body) {
    return "<!DOCTYPE html><html lang=\"de\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width, initial-scale=1\"><title>" + escape(title) + " | Vadem</title><meta name=\"robots\" content=\"noindex\">"
        + "<link rel=\"icon\" href=\"/favicon.svg\" type=\"image/svg+xml\"><link rel=\"stylesheet\" href=\"/statisch/stil.css\"></head><body><header class=\"kopf\"><a class=\"marke\" href=\"/\"><img src=\"/statisch/vadem.svg\" alt=\"Vadem\" width=\"162\" height=\"45\"></a></header><main>"
        + body + "</main></body></html>";
  }

  static String escape(String text) {
    return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
  }
}
