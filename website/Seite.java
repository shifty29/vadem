package vadem;

import java.awt.Color;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Baut die Website aus denselben Textdateien wie das Programm. Eine weitere Sprache braucht einen Ordner wie
 * website/de, eine übersetzte Anleitung und eine Zeile in {@link #main}.
 */
public final class Seite {
  /** Die erste Sprache liegt direkt unter /, weitere in einem eigenen Ordner wie /en/. */
  record Language(String code, String root, Path guide) {}

  private static final Path SITE = Path.of("website");
  private static final Path OUT = SITE.resolve("out");
  /** Name und Anschrift für das Impressum, eine Angabe pro Zeile. Die Datei liegt nur auf dem Server, nicht bei GitHub. */
  private static final Path ADDRESS = SITE.resolve("anschrift.txt");
  /** Welche Version man gerade herunterladen kann. Der Quelltext ist oft schon weiter. */
  private static final Path RELEASED = SITE.resolve("ausgabe.txt");
  /** Regeln für den Auszug aus einer Client.txt. Browser und Dienst lesen dieselbe Datei. */
  private static final Path RULES = SITE.resolve("auszug.txt");
  /** Öffentlicher Schlüssel für IndexNow. Damit sagt man Bing und anderen Suchmaschinen Bescheid, dass sich etwas geändert hat. */
  private static final String INDEX_KEY = "a30a796b6678d3cca5de98815288272d";
  private static final Map<Color, String> COLORS = Map.of(Theme.BOSS, "boss", Theme.ZONE, "gebiet", Theme.PERSON, "person", Theme.QUEST, "ding",
      Theme.FIRE, "feuer", Theme.COLD, "kaelte", Theme.LIGHTNING, "blitz", Theme.CHAOS, "chaos");
  /** Was in der Vorführung auf der Startseite passiert: Beschriftung des Knopfs und die Meldungen des Spiels. */
  private static final List<String[]> DEMO = List.of(
      new String[] {"", ": Talvi (Ranger) is now level 4", "Generating level 4 area \"G1_4\" with seed 7"},
      new String[] {"demo.redvale", "Generating level 5 area \"G1_5\" with seed 8"},
      new String[] {"demo.boss", "The Rust King: Interloper!", ": Talvi (Ranger) is now level 5"},
      new String[] {"demo.stadt", "Generating level 1 area \"G1_town\" with seed 1"},
      new String[] {"demo.wald", "Generating level 4 area \"G1_4\" with seed 7"});

  private final Language language;
  private final Map<String, String> texts = new LinkedHashMap<>();
  private final Guide guide;
  private final Names names;
  private final Maps maps;
  private final Route neutral;
  private final Terms terms;
  /** Alle Seiten, auch solche, die Suchmaschinen nicht zeigen sollen, und davon die öffentlichen. */
  private final List<String> pages = new ArrayList<>();
  private final List<String> listed = new ArrayList<>();

  public static void main(String[] args) throws IOException {
    var pages = new ArrayList<String>();
    var listed = new ArrayList<String>();
    var rules = new ArrayList<>(Files.readAllLines(RULES));
    for (var language : List.of(new Language("de", "/", Path.of("programm/anleitung")))) {
      var site = new Seite(language);
      site.write();
      pages.addAll(site.pages);
      listed.addAll(site.listed);
      site.speakers().stream().map(s -> "sprecher: " + s).filter(s -> !rules.contains(s)).forEach(rules::add);
    }
    try (var files = Files.list(SITE.resolve("statisch"))) {
      for (Path file : files.toList()) copy(file, OUT.resolve("statisch").resolve(file.getFileName()));
    }
    copy(SITE.resolve("favicon.svg"), OUT.resolve("favicon.svg"));
    Files.write(OUT.resolve("statisch/seiten.txt"), pages);
    Files.write(OUT.resolve("statisch/auszug.txt"), rules);
    Files.writeString(OUT.resolve("sitemap.xml"), listed.stream().map(p -> "<url><loc>" + App.WEBSITE + p + "</loc></url>\n").collect(Collectors.joining("", "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n", "</urlset>\n")));
    Files.writeString(OUT.resolve(INDEX_KEY + ".txt"), INDEX_KEY);
    Files.writeString(OUT.resolve("robots.txt"), "User-agent: *\nAllow: /\n\nSitemap: " + App.WEBSITE + "/sitemap.xml\n");
  }

  private Seite(Language language) throws IOException {
    this.language = language;
    for (String line : Files.readAllLines(folder().resolve("texte.txt"))) {
      if (line.isBlank() || line.startsWith("#")) continue;
      int colon = line.indexOf(": ");
      texts.put(line.substring(0, colon), line.substring(colon + 2).strip());
    }
    guide = Guide.load(language.guide());
    names = new Names(Path.of("programm/daten/namen.txt"), guide);
    maps = new Maps(Path.of("programm/daten/karten.txt"));
    neutral = new Route(guide, new Progress(guide));
    terms = new Terms(Path.of("programm/daten/begriffe.txt"), new Bases(Path.of("programm/daten/basen.txt"), Path.of("programm/daten/gegenstaende.txt")));
  }

  private Path folder() {
    return SITE.resolve(language.code());
  }

  private String text(String key) {
    String text = texts.get(key);
    if (text == null) throw new IllegalArgumentException("In texte.txt fehlt " + key);
    return text;
  }

  private void write() throws IOException {
    page("", "start", Map.of("vorfuehrung", demo()));
    page("kampagne/", "kampagne", Map.of("akte", acts(), "zeichen", signs()));
    for (int act = 1; act <= Atlas.ACT; act++) act(act);
    page("handbuch/", "handbuch", Map.of("handbuch", questions(Guide.MANUAL), "endgame", questions(Guide.ENDGAME), "begriffe", glossary(), "karten", charts()));
    page("hilfe/", "hilfe", Map.of("hilfe", questions(Guide.HELP)));
    page("mitmachen/", "mitmachen", Map.of());
    page("mitmachen/danke/", "danke", Map.of());
    page("impressum/", "impressum", Map.of());
    page("datenschutz/", "datenschutz", Map.of());
    page("404.html", "fehlt", Map.of());
    Files.writeString(OUT.resolve(language.root().substring(1) + "suche.json"), search());
  }

  // ---------- Rahmen ----------

  private void page(String address, String template, Map<String, String> parts) throws IOException {
    render(address, template, Files.readString(folder().resolve(template + ".html")), parts);
  }

  private void render(String address, String name, String body, Map<String, String> parts) throws IOException {
    for (var part : parts.entrySet()) body = body.replace("{{" + part.getKey() + "}}", part.getValue());
    int end = body.indexOf("-->");
    var head = new LinkedHashMap<String, String>();
    for (String line : body.substring(4, end).strip().split("\n")) head.put(line.substring(0, line.indexOf(':')).strip(), line.substring(line.indexOf(':') + 1).strip());
    String html = Files.readString(SITE.resolve("rahmen.html"))
        .replace("{{inhalt}}", body.substring(end + 3).strip())
        .replace("{{tab}}", escape(name.equals("start") ? App.NAME + ": " + head.get("titel") : head.get("titel") + " | " + App.NAME))
        .replace("{{titel}}", escape(head.get("titel")))
        .replace("{{beschreibung}}", escape(head.getOrDefault("beschreibung", "")))
        .replace("{{robots}}", head.containsKey("verborgen") ? "<meta name=\"robots\" content=\"noindex\">" : "")
        .replace("{{seite}}", name)
        .replace("{{sprache}}", language.code())
        .replace("{{wurzel}}", language.root())
        .replace("{{adresse}}", App.WEBSITE + language.root() + address)
        .replace("{{anschrift}}", Files.exists(ADDRESS) ? escape(Files.readString(ADDRESS).strip()).replace("\n", "<br>") : "website/anschrift.txt fehlt")
        .replace("{{ausgabe}}", Files.readString(RELEASED).strip())
        .replace("{{angaben}}", name.equals("start") ? about(head) : "")
        .replace("{{pflichthinweis}}", GuideWindow.AFFILIATION);
    for (var text : texts.entrySet()) html = html.replace("{{" + text.getKey() + "}}", text.getValue());
    html = html.replaceAll("/statisch/[\\w-]+\\.(?:css|js|svg|png|webp)", "$0?v=" + state());
    if (html.contains("{{")) throw new IOException(name + ": Platzhalter übrig bei " + html.substring(html.indexOf("{{"), html.indexOf("{{") + 40));
    Path file = OUT.resolve(language.root().substring(1) + address + (address.endsWith(".html") ? "" : "index.html"));
    Files.createDirectories(file.toAbsolutePath().getParent());
    Files.writeString(file, html);
    if (address.endsWith(".html")) return;
    pages.add(language.root() + address);
    if (!head.containsKey("verborgen")) listed.add(language.root() + address);
  }

  /** Dieselben Angaben noch einmal so, wie Suchmaschinen sie lesen. Nur, was auch auf der Seite steht. */
  private String about(Map<String, String> head) {
    var facts = new LinkedHashMap<String, String>();
    facts.put("@context", "https://schema.org");
    facts.put("@type", "SoftwareApplication");
    facts.put("name", App.NAME);
    facts.put("description", head.get("beschreibung"));
    facts.put("url", App.WEBSITE + language.root());
    facts.put("image", App.WEBSITE + "/statisch/vorschau.png");
    facts.put("applicationCategory", "GameApplication");
    facts.put("operatingSystem", "Windows");
    facts.put("inLanguage", language.code());
    return "<script type=\"application/ld+json\">{" + facts.entrySet().stream().map(f -> quote(f.getKey()) + ":" + quote(f.getValue())).collect(Collectors.joining(",")) + ",\"offers\":{\"@type\":\"Offer\",\"price\":\"0\",\"priceCurrency\":\"EUR\"}}</script>";
  }

  /**
   * Wer in der Geschichte spricht und nur ein Wort heißt. Sonst wäre er von einem Spieler nicht zu unterscheiden. Bosse zählen nur in
   * dem Gebiet, in dem man sie trifft, denn dort ist niemand Fremdes dabei.
   */
  private List<String> speakers() {
    var out = new java.util.TreeSet<>(names.people().stream().filter(n -> !n.contains(" ")).toList());
    for (var section : guide.sections()) if (section.isPlace() && !section.isTown() && section.act() < Atlas.ACT) for (var step : section.steps())
      for (var span : names.find(step.title())) {
        String name = step.title().substring(span.from(), span.to());
        if (span.color().equals(Theme.BOSS) && !name.contains(" ")) out.add(name + " @ " + section.id());
      }
    return List.copyOf(out);
  }

  /** Kennzahl aus dem Inhalt von statisch. Ändert sich dort etwas, lädt der Browser neu, statt Altes aus dem Speicher zu nehmen. */
  private static String state() throws IOException {
    var sum = new java.util.zip.CRC32();
    try (var files = Files.list(SITE.resolve("statisch"))) {
      for (Path file : files.sorted().toList()) sum.update(Files.readAllBytes(file));
    }
    return Long.toHexString(sum.getValue());
  }

  private static void copy(Path from, Path to) throws IOException {
    Files.createDirectories(to.getParent());
    Files.write(to, Files.readAllBytes(from));
  }

  // ---------- Kampagne ----------

  private String acts() {
    var out = new StringBuilder();
    for (int act = 1; act <= Atlas.ACT; act++) {
      var sections = sections(act);
      long story = sections.stream().flatMap(s -> s.steps().stream()).filter(Guide.Step::isStory).count();
      long zones = sections.stream().filter(s -> !s.isTown()).map(Guide.Section::id).distinct().count();
      out.append("<li><a href=\"").append(language.root()).append(address(act)).append("\"><span class=\"titel\">").append(title(act))
          .append("</span><span>").append(escape(sections.getFirst().name())).append(' ').append(text("bis")).append(' ').append(escape(sections.stream().filter(s -> !s.isTown() && s.hasStory()).toList().getLast().name()))
          .append("</span><span class=\"leise\" data-stand=\"").append(text("stand").replace("{alle}", "" + story)).append("\">").append(zones).append(' ').append(text("gebiete")).append(", ").append(story).append(' ').append(text("storyschritte")).append("</span></a></li>\n");
    }
    return out.toString();
  }

  private List<Guide.Section> sections(int act) {
    return guide.sections().stream().filter(s -> s.isPlace() && s.act() == act && !s.steps().isEmpty()).toList();
  }

  private void act(int act) throws IOException {
    String sketched = sections(act).stream().anyMatch(s -> !maps.of(s.id()).isEmpty()) ? text("mit.karten") : "";
    String zoneNames = sections(act).stream().filter(s -> !s.isTown() && s.hasStory()).map(Guide.Section::name).distinct().limit(4).collect(Collectors.joining(", ")) + " " + text("und.mehr");
    var body = new StringBuilder("<!--\ntitel: " + text(act < Atlas.ACT ? "akt.seite" : "endgame.seite").replace("{akt}", "" + act).replace("{karten}", sketched) + "\nbeschreibung: " + text(act < Atlas.ACT ? "akt.beschreibung" : "endgame.beschreibung").replace("{akt}", "" + act).replace("{gebiete}", zoneNames).replace("{karten}", sketched) + "\n-->\n");
    var list = new StringBuilder();
    var zones = new StringBuilder();
    var seen = new HashSet<String>();
    for (var section : sections(act)) {
      String id = anchor(section);
      list.append("<li><a href=\"#").append(id).append("\"").append(section.hasStory() ? "" : " class=\"nebenweg\"").append(">").append(escape(section.name())).append("</a></li>\n");
      zones.append("<section class=\"gebiet").append(section.hasStory() ? "" : " nebenweg").append("\" id=\"").append(id).append("\">\n<header><h2>").append(escape(section.name())).append("</h2>");
      if (section.level() > 0) zones.append("<p class=\"leise\">").append(text("gebietslevel")).append(section.get("steigt").equals("ja") ? " " + text("ab") + " " : " ").append(section.level()).append("</p>");
      zones.append("</header>\n");
      if (!section.get("hin").isEmpty()) zones.append("<p>").append(rich(section.get("hin"))).append("</p>\n");
      if (seen.add(section.id())) zones.append(sketches(section));
      zones.append("<ul class=\"schritte\">\n");
      for (var step : section.steps()) zones.append(step(step, true));
      zones.append("</ul>\n</section>\n");
    }
    String next = act < Atlas.ACT ? "<a class=\"weiter\" href=\"" + language.root() + address(act + 1) + "\">" + text("weiter") + " " + title(act + 1) + "</a>"
        : "<a class=\"weiter\" href=\"" + language.root() + "handbuch/#endgame\">" + text("weiter.endgame") + "</a>";
    render(address(act), "akt", body + Files.readString(folder().resolve("akt.html")), Map.of("akt.titel", title(act), "liste", list.toString(), "gebiete.inhalt", zones.toString(), "naechster", next));
  }

  /** Nach dem letzten Akt kommt das Endgame. */
  private String title(int act) {
    return act < Atlas.ACT ? text("akt") + " " + act : text("endgame");
  }

  private static String address(int act) {
    return act < Atlas.ACT ? "kampagne/akt-" + act + "/" : "kampagne/endgame/";
  }

  private static String anchor(Guide.Section section) {
    return section.id().toLowerCase().replace('_', '-') + "-" + section.index();
  }

  private static String anchor(Guide.Step step) {
    return anchor(step.section()) + "-" + (step.section().steps().indexOf(step) + 1);
  }

  /** Ein Schritt zum Aufklappen. Mit Zeichen zum Abhaken auf den Seiten der Kampagne, ohne in der Vorführung. */
  private String step(Guide.Step step, boolean tickable) {
    String kind = step.kind().name().toLowerCase();
    var out = new StringBuilder("<li class=\"schritt " + kind + "\"" + (tickable ? " id=\"" + anchor(step) + "\"" : "") + ">");
    if (tickable) out.append("<input type=\"checkbox\" data-schritt=\"").append(escape(step.key())).append("\" aria-label=\"").append(text("erledigt")).append(": ").append(escape(step.title())).append("\">");
    out.append("<details><summary><span>").append(rich(step.title())).append("</span>");
    if (!step.isStory()) out.append("<small>").append(text("art." + kind)).append("</small>");
    out.append("</summary>\n").append(body(step, tickable)).append("</details></li>\n");
    return out.toString();
  }

  /** Auf den Seiten zum Abhaken fehlt der Hinweis, dass sich ein Schritt selbst abhakt. Das kann nur das Programm. */
  private String body(Guide.Step step, boolean tickable) {
    var out = new StringBuilder();
    boolean place = step.section().isPlace();
    var parts = new LinkedHashMap<String, String>();
    parts.put(text("feld.gibt"), step.get("lohn"));
    if (place) parts.put(text("feld.weg"), step.get("weg"));
    parts.put(text("feld.boss"), step.get("boss"));
    if (place) parts.put(text("feld.versuche"), Atlas.isMap(step.section().id()) ? guide.atlas().chart(step.section().id()).tries() : "");
    if (!step.section().id().equals(Guide.MANUAL) && !step.section().id().equals(Guide.HELP)) parts.put(text("feld.fertig"), place ? tickable ? neutral.finish(step).replace(" ankommst, geht es hier weiter.", " bist.") : neutral.finish(step) : step.get("ende"));
    if (!place) parts.put(text("feld.tipp"), step.get("tipp"));
    if (!place) parts.put(text("feld.warum"), step.get("warum"));
    if (!step.get("tun").isEmpty()) out.append("<p>").append(rich(step.get("tun"))).append("</p>\n");
    if (!place && !step.get("weg").isEmpty()) out.append("<p>").append(rich(step.get("weg"))).append("</p>\n");
    var rows = new StringBuilder();
    for (String line : step.get("punkt").split("\n")) if (!line.isEmpty()) {
      String[] point = line.split("\\|", 2);
      rows.append(row(point[0].strip(), point[1].strip(), "punkt"));
    }
    parts.forEach((name, value) -> {
      if (!value.isEmpty()) rows.append(row(name, value, "feld"));
    });
    if (!rows.isEmpty()) out.append("<dl>\n").append(rows).append("</dl>\n");
    var more = new StringBuilder();
    if (place) for (String field : List.of("tipp", "versuche", "warum")) if (!step.get(field).isEmpty()) more.append(row(text("feld." + field), step.get(field), "feld"));
    if (!step.cues().isEmpty()) more.append(row(text("feld.ansagen"), text("ansagen"), "feld"));
    for (var cue : step.cues()) more.append(row(String.join(", ", cue.lines().stream().limit(2).map(l -> "„" + l + "“").toList()), cue.name().substring(0, 1).toUpperCase() + cue.name().substring(1) + ". " + cue.advice(), "punkt"));
    if (!more.isEmpty()) out.append("<details class=\"mehr\"><summary>").append(text("mehr")).append("</summary><dl>\n").append(more).append("</dl></details>\n");
    return out.toString();
  }

  private String row(String name, String value, String kind) {
    return "<div class=\"" + kind + "\"><dt>" + escape(name) + "</dt><dd>" + rich(value) + "</dd></div>\n";
  }

  private String questions(String id) {
    return guide.pages(id).stream().map(s -> "<li class=\"schritt frage\" id=\"" + anchor(s) + "\"><details><summary><span>" + escape(s.title()) + "</span></summary>\n" + body(s, false) + "</details></li>\n")
        .collect(Collectors.joining("", "<ul class=\"schritte\">\n", "</ul>\n"));
  }

  // ---------- Begriffe und Karten ----------

  /** Dieselben Begriffe wie im Programm unter „Begriffe von A bis Z“. Mehrere Namen für dieselbe Sache haben je einen Eintrag. */
  private String glossary() {
    var out = new StringBuilder("<ul class=\"schritte\">\n");
    for (int i = 0; i < terms.all().size(); i++) {
      var term = terms.all().get(i);
      out.append("<li class=\"schritt frage\" id=\"begriff-").append(i + 1).append("\"><details><summary><span>").append(rich(term.name())).append("</span></summary>\n<p>").append(rich(term.text())).append("</p>\n");
      var rows = new StringBuilder();
      if (term.thing() != null) {
        rows.append(row(text("feld.benutzen"), term.thing().now(), "feld"));
        if (!term.thing().never().isEmpty()) rows.append(row(text("feld.nicht"), term.thing().never(), "feld"));
        if (!term.thing().maps().isEmpty()) rows.append(row(text("feld.karten"), term.thing().maps(), "feld"));
      }
      if (!rows.isEmpty()) out.append("<dl>\n").append(rows).append("</dl>\n");
      guide.allPages().stream().filter(s -> s.title().equals(term.page())).findFirst()
          .ifPresent(s -> out.append("<p><a href=\"").append(language.root()).append(pageOf(s)).append('#').append(anchor(s)).append("\">").append(escape(s.title())).append("</a></p>\n"));
      out.append("</details></li>\n");
    }
    return out.append("</ul>\n").toString();
  }

  private static String pageOf(Guide.Step step) {
    return step.section().id().equals(Guide.HELP) ? "hilfe/" : "handbuch/";
  }

  private List<Atlas.Chart> maps() {
    return guide.atlas().named();
  }

  private String charts() {
    var out = new StringBuilder("<dl class=\"karten\">\n");
    var all = maps();
    for (int i = 0; i < all.size(); i++) out.append("<div id=\"karte-").append(i + 1).append("\"><dt>").append(escape(all.get(i).name())).append("</dt><dd>").append(rich(String.join(" ", about(all.get(i))))).append("</dd></div>\n");
    return out.append("</dl>\n").toString();
  }

  private List<String> about(Atlas.Chart chart) {
    var out = new ArrayList<String>();
    out.add(chart.bosses().isEmpty() ? text("karte.ohne") : text("feld.boss") + ": " + String.join(" / ", chart.bosses()) + ".");
    if (chart.hasBeacon()) out.add(text("karte.beacon"));
    if (chart.isSingleTry()) out.add(chart.tries());
    if (!chart.needsWaystone()) out.add(text("karte.fest"));
    return out;
  }

  private static String entry(String title, String place, String link, String words) {
    return "[" + quote(title) + "," + quote(place) + "," + quote(link) + "," + quote(words) + "]";
  }

  /** Schritte, Seiten, Begriffe und Karten. Was genau so heißt wie gesucht, holt das Skript der Seite nach vorn. */
  private String search() {
    var out = new ArrayList<String>();
    for (var step : guide.allPages()) out.add(entry(step.title(), text(step.section().id().equals(Guide.HELP) ? "hilfe" : "handbuch"), language.root() + pageOf(step) + "#" + anchor(step),
        String.join(" ", List.of(step.get("worte"), step.get("tun"), step.get("punkt"), step.get("tipp"))).replaceAll("[|\\s]+", " ")));
    for (int i = 0; i < terms.all().size(); i++) out.add(entry(terms.all().get(i).name(), text("begriff"), language.root() + "handbuch/#begriff-" + (i + 1), terms.all().get(i).text()));
    for (int i = 0; i < maps().size(); i++) out.add(entry(maps().get(i).name(), text("karte.endgame"), language.root() + "handbuch/#karte-" + (i + 1), String.join(" ", maps().get(i).bosses())));
    for (int act = 1; act <= Atlas.ACT; act++) for (var section : sections(act)) {
      String page = language.root() + address(act) + "#";
      for (var step : section.steps())
        out.add(entry(step.title(), section.name() + ", " + title(act), page + anchor(step), step.get("quest") + " " + step.get("lohn")));
    }
    return "[" + String.join(",\n", out) + "]\n";
  }

  private static String quote(String text) {
    return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
  }

  // ---------- Vorführung ----------

  /** Spielt die Meldungen aus DEMO durch das echte Programm und hält fest, was das Fenster jeweils zeigt. */
  private String demo() {
    var roster = new Roster(guide);
    var out = new StringBuilder();
    feed(roster, "Generating level 1 area \"G1_1\" with seed 3", ": Talvi (Ranger) is now level 2", "Generating level 1 area \"G1_town\" with seed 1", "Generating level 2 area \"G1_2\" with seed 5");
    for (int i = 0; i < DEMO.size(); i++) {
      String[] scene = DEMO.get(i);
      feed(roster, List.of(scene).subList(1, scene.length).toArray(String[]::new));
      var hero = roster.current();
      var route = new Route(guide, hero.progress());
      var zone = guide.sections().stream().filter(s -> s.id().equals(hero.progress().zone)).findFirst().orElseThrow();
      var story = new ArrayList<>(route.here(true));
      if (story.isEmpty()) story.addAll(route.elsewhere());
      var side = route.here(false).stream().filter(s -> s.kind() == Guide.Kind.LOHNT).toList();
      var first = story.getFirst();
      String next = i + 1 < DEMO.size() ? text(DEMO.get(i + 1)[0]) : text("demo.anfang");
      var after = route.after(Stream.concat(story.stream(), route.elsewhere().stream()).toList());
      out.append("<div class=\"szene\"").append(i > 0 ? " hidden" : "").append(" data-weiter=\"").append(next).append("\">\n<div class=\"fenster\">\n<div class=\"leiste\"><p class=\"ort\">").append(escape(zone.name()))
          .append("</p><p class=\"leise\">").append(hero.name()).append(", Level ").append(hero.level()).append(zone.level() > 0 ? ", " + text("gebietslevel") + " " + zone.level() : "").append("</p></div>\n")
          .append("<p class=\"rubrik\">").append(text("demo.naechstes")).append("</p>\n<div class=\"tat\"><p class=\"titel\">").append(rich(first.title())).append("</p>\n").append(body(first, false)).append("</div>\n");
      if (after != null) out.append("<p class=\"danach\">").append(text("demo.danach")).append(' ').append(escape(route.headline(after))).append("</p>\n");
      if (!side.isEmpty()) {
        out.append("<p class=\"rubrik\">").append(text("demo.lohnt")).append("</p>\n<ul class=\"schritte\">\n");
        for (var step : side) out.append(step(step, false));
        out.append("</ul>\n");
      }
      out.append("</div>\n");
      var sketches = maps.of(zone.id());
      if (!sketches.isEmpty()) {
        var sketch = sketches.getFirst();
        var goals = first.section().id().equals(zone.id()) ? route.targets(first, sketch) : route.wayTo(first, sketch);
        out.append("<figure class=\"skizze\">").append(drawing(zone.name(), sketch, goals)).append("</figure>\n");
      }
      out.append("</div>\n");
    }
    return out.toString();
  }

  private static void feed(Roster roster, String... messages) {
    for (String message : messages) roster.accept(new Entry("2026/12/22 12:00:00", message));
  }

  // ---------- Karten ----------

  private String sketches(Guide.Section section) {
    var all = maps.of(section.id());
    if (all.isEmpty()) return "";
    var goal = section.steps().stream().filter(Guide.Step::isStory).findFirst();
    var out = new StringBuilder("<div class=\"skizzen\">\n");
    for (int i = 0; i < all.size(); i++) {
      var sketch = all.get(i);
      out.append("<figure class=\"skizze\"").append(i > 0 ? " hidden" : "").append(">").append(drawing(section.name(), sketch, goal.map(g -> neutral.targets(g, sketch)).orElse(java.util.Set.of()))).append("</figure>\n");
    }
    if (all.size() > 1) out.append("<button type=\"button\" class=\"blaettern\" data-text=\"").append(text("fassung")).append("\">").append(text("fassung").replace("{n}", "1").replace("{alle}", "" + all.size())).append("</button>\n");
    return out.append("</div>\n").toString();
  }

  private String drawing(String zone, Maps.Sketch sketch, java.util.Collection<Maps.Place> goals) {
    var out = new StringBuilder();
    var places = sketch.places();
    for (int[] path : sketch.paths()) {
      var a = places.get(path[0]);
      var b = places.get(path[1]);
      out.append("<path class=\"pfad\" d=\"M").append(a.x()).append(' ').append(a.y()).append('L').append(b.x()).append(' ').append(b.y()).append("\"/>");
    }
    var taken = new ArrayList<int[]>();
    for (var place : places) taken.add(new int[] {place.x() - 40, place.y() - 40, place.x() + 40, place.y() + 40});
    for (var place : places) {
      boolean goal = goals.contains(place);
      if (goal) out.append("<circle class=\"ziel\" cx=\"").append(place.x()).append("\" cy=\"").append(place.y()).append("\" r=\"62\"/>");
      out.append("<use href=\"/statisch/zeichen.svg#").append(place.type().replace("+", "-bonus")).append("\" x=\"").append(place.x() - 40).append("\" y=\"").append(place.y() - 40).append("\" width=\"80\" height=\"80\"/>");
      if (!place.name().isEmpty()) out.append(label(place, goal, taken));
    }
    int left = taken.stream().mapToInt(b -> b[0]).min().orElse(0);
    int top = taken.stream().mapToInt(b -> b[1]).min().orElse(0);
    int width = taken.stream().mapToInt(b -> b[2]).max().orElse(0) - left;
    int height = taken.stream().mapToInt(b -> b[3]).max().orElse(0) - top;
    int full = Math.max(width + 120, 900);
    int tall = Math.max(height + 120, 560);
    return "<svg viewBox=\"" + (left - (full - width) / 2) + " " + (top - (tall - height) / 2) + " " + full + " " + tall + "\" role=\"img\" aria-label=\"" + escape(text("karte") + " " + zone) + "\">" + out + "</svg>";
  }

  /** Setzt die Beschriftung unter das Zeichen, oder darüber, wenn unten schon etwas steht. */
  private static String label(Maps.Place place, boolean goal, List<int[]> taken) {
    int width = place.name().length() * 23;
    int left = Math.clamp(place.x() - width / 2, -120, Math.max(-120, 1120 - width));
    int gap = goal ? 72 : 46;
    int below = place.y() + gap;
    int above = place.y() - gap - 48;
    int top = overlap(taken, left, below, width) <= overlap(taken, left, above, width) && below < 1060 ? below : above;
    taken.add(new int[] {left, top, left + width, top + 48});
    return "<text x=\"" + (left + width / 2) + "\" y=\"" + (top + 38) + "\"" + (goal ? " class=\"ziel\"" : "") + ">" + escape(place.name()) + "</text>";
  }

  private static int overlap(List<int[]> taken, int left, int top, int width) {
    int sum = 0;
    for (int[] box : taken) sum += Math.max(0, Math.min(box[2], left + width) - Math.max(box[0], left)) * Math.max(0, Math.min(box[3], top + 48) - Math.max(box[1], top));
    return sum;
  }

  private String signs() {
    return MapWindow.SIGNS.stream().map(s -> "<li><svg viewBox=\"0 0 80 80\" aria-hidden=\"true\"><use href=\"/statisch/zeichen.svg#" + s.type().replace("+", "-bonus") + "\" width=\"80\" height=\"80\"/></svg>" + text("zeichen." + s.type()) + "</li>\n")
        .collect(Collectors.joining());
  }

  // ---------- Text ----------

  private String rich(String text) {
    var out = new StringBuilder();
    int at = 0;
    for (var span : names.find(text).stream().sorted(java.util.Comparator.comparingInt(Names.Span::from)).toList()) {
      out.append(escape(text.substring(at, span.from()))).append("<b class=\"").append(COLORS.get(span.color())).append("\">").append(escape(text.substring(span.from(), span.to()))).append("</b>");
      at = span.to();
    }
    return out.append(escape(text.substring(at))).toString();
  }

  private static String escape(String text) {
    return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
  }
}
