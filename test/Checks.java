package vadem;

import java.nio.file.*;
import java.util.*;

/** Prüft Regeln, die für jede Anleitung gelten müssen, und Sonderfälle beim Lesen. */
public final class Checks {
  static void check(boolean ok, String what) {
    if (!ok) throw new AssertionError(what);
    System.out.println("ok  " + what);
  }

  /** Wie check, aber still, wenn alles stimmt. Für viele gleiche Prüfungen. */
  static void check0(boolean ok, String what) {
    if (!ok) throw new AssertionError(what);
  }

  static String line(String t) { return "2026/12/22 12:00:00 1 abc [INFO Client 1] " + t; }
  static final Path SAMPLE = Path.of("test/beispiel-log.txt");
  static String zone(String id, int seed) { return "2026/12/22 12:00:00 1 abc [DEBUG Client 1] Generating level 5 area \"" + id + "\" with seed " + seed; }
  static Guide.Step first(Guide g) { return g.sections().getFirst().steps().getFirst(); }
  static void feed(Roster r, String... lines) {
    for (String l : lines) {
      var e = Entry.fromLog(l);
      if (e != null) r.accept(e);
    }
  }

  /** Hält ein anderes Programm die Datei kurz fest, klappt das Speichern trotzdem. Ein Ordner mit Inhalt an ihrer Stelle verhindert den Tausch genauso. */
  private static void held() throws Exception {
    var folder = Files.createTempDirectory("fest");
    var storage = new Storage(folder);
    var file = folder.resolve("einstellungen.txt");
    storage.set("a", 1);
    for (boolean isShort : new boolean[] {true, false}) {
      Files.delete(file);
      Files.createDirectory(file);
      Files.writeString(file.resolve("x"), "x");
      var free = Thread.ofPlatform().start(() -> {
        try {
          Thread.sleep(isShort ? 60 : 600);
          Files.delete(file.resolve("x"));
          Files.delete(file);
        } catch (Exception e) {
          throw new IllegalStateException(e);
        }
      });
      boolean saved = true;
      try {
        storage.set("a", isShort ? 2 : 3);
      } catch (java.io.IOException e) {
        saved = false;
      }
      check(saved == isShort, isShort ? "Kurz festgehalten: gespeichert" : "Lange festgehalten: Der Fehler kommt an");
      free.join();
      if (!isShort) return;
      check(Files.readString(file).contains("a=2"), "Der neue Wert steht in der Datei");
    }
  }

  public static void main(String[] a) throws Exception {
    held();
    var g = Guide.load(Path.of("programm/anleitung"));
    var fields = Set.of("tun", "weg", "ende", "boss", "check", "warum", "tipp", "quest", "lohn", "bonus", "wenn", "fertig", "zaehler", "bleibt", "vorschnell", "karte", "punkt", "frage", "nachsehen", "hiess", "herkunft", "ring", "ansage", "mit", "fund", "dabei", "ort", "versuche", "worte", "zwischen", "dann", "danach", "zusammen", "rest",
        "vorher", "ziel", "kurz", "ueberall", "ausgang", "gem", "quelle", "genau", "liga", "kennung");
    var zoneFields = Set.of("von", "weiter", "wp", "wenn", "zaehlt", "seite", "gruppe", "reise", "erstmals", "hin", "level", "steigt", "waystone", "nach", "abstecher");
    var ids = new HashSet<String>();
    g.sections().forEach(s -> ids.add(s.id()));
    var bad = new ArrayList<String>();
    int steps = 0;
    var charts = new HashSet<String>();
    for (String l : Files.readAllLines(Path.of("programm/daten/atlas.txt"))) if (!l.isBlank() && !l.startsWith("#")) {
      String[] parts = l.split(" \\| ?", -1);
      if (parts.length < 2 || parts.length > 4 || parts[1].isBlank() || !charts.add(parts[0]) || !Atlas.isMap(parts[0]) && !parts[0].startsWith("EndgameDoodad")) bad.add("atlas.txt " + l);
      if (parts.length == 4) for (String sign : parts[3].split(", ")) if (!Set.of("turm", "einmal", "fest").contains(sign)) bad.add("atlas.txt Zeichen " + l);
    }
    var areas = new HashSet<String>();
    for (String l : Files.readAllLines(Path.of("programm/daten/gebiete.txt"))) if (!l.isBlank() && !l.startsWith("#")) {
      String[] parts = l.split(" \\| ", -1);
      if (parts.length < 2 || parts.length > 3 || parts[1].isBlank() || !areas.add(parts[0]) || ids.contains(parts[0]) || charts.contains(parts[0])) bad.add("gebiete.txt " + l);
      if (!g.nameOf(parts[0]).equals(parts[1])) bad.add("Name " + l);
    }
    var pages = g.allPages().stream().map(Guide.Step::title).toList();
    var known = new HashSet<String>();
    for (var term : new Terms(Path.of("programm/daten/begriffe.txt"), new Bases(Path.of("programm/daten/basen.txt"), Path.of("programm/daten/gegenstaende.txt"))).all())
      if (!known.add(term.name()) || !term.text().endsWith(".") || !term.page().isEmpty() && !pages.contains(term.page())) bad.add("Begriff " + term.name());
    for (var place : GearCheck.Place.values()) if (!Advice.pageFor(place.icon).isEmpty() && !pages.contains(Advice.pageFor(place.icon))) bad.add("Seite zu " + place);
    for (var topic : Advice.Topic.values()) {
      String page = new Advice.Tip(topic, "helm", "", "", "", List.of(), 0, false, null).page();
      if (!page.isEmpty() && !pages.contains(page)) bad.add("Seite zu " + topic);
    }
    for (var s : g.sections()) if (Atlas.isMap(s.id()) && (!charts.contains(s.id()) || s.get("hin").isEmpty())) bad.add(s.id() + " fehlt in atlas.txt oder ohne hin");
    var keys = new HashMap<String, String>();
    for (var s : g.sections()) {
      for (var k : s.fields().keySet()) if (!zoneFields.contains(k)) bad.add(s.id() + " Feld " + k);
      var tier = java.util.regex.Pattern.compile("Waystone ab Stufe (\\d+)").matcher(s.get("hin"));
      if (!s.get("waystone").equals(tier.find() ? tier.group(1) : "")) bad.add(s.id() + " waystone passt nicht zu hin");
      for (var k : List.of("von", "weiter")) if (!s.get(k).isEmpty() && !ids.contains(s.get(k))) bad.add(s.id() + " " + k + " " + s.get(k));
      for (var x : s.steps()) {
        steps++;
        for (var k : x.fields().keySet()) if (!fields.contains(k)) bad.add(x.key() + " Feld " + k);
        if (x.get("tun").isEmpty() && x.get("punkt").isEmpty()) bad.add(x.key() + " ohne tun");
        if (keys.put(x.key(), "") != null) bad.add("doppelt " + x.key());
        if (x.get("fund").isEmpty() ? !x.get("dabei").isEmpty() : !x.isBonus() || !x.get("dabei").endsWith("?") || g.findOf(x).isBonus()) bad.add("Abgabe " + x.key());
        for (var f : x.fields().values()) if (f.contains("—") || f.contains("–")) bad.add("Strich " + x.key());
        // „Kurze Frage? Dann …“ und „hakt sich selbst ab“ waren Angewohnheiten, die überall gleich klangen. In ganzen Sätzen steht mehr.
        for (String field : List.of("tun", "weg", "tipp", "boss", "warum", "ende", "lohn"))
          if (x.get(field).matches("(?s).*(^|[.!:] )[^.!?:„]{3,45}\\? [A-ZÄÖÜ].*") || x.get(field).contains("hakt sich selbst ab")) bad.add("Kurzfrage " + x.key() + ": " + x.get(field));
        for (var sig : (x.get("fertig") + " || " + x.get("wenn") + " || " + s.get("wenn") + " || " + s.get("zaehlt")).split("\\|\\||&&|->"))
          if (sig.contains("gebiet ")) for (var id : sig.strip().replaceFirst("^.*gebiet ", "").split(","))
            if (!ids.contains(id) && !areas.contains(id) && !id.equals("hideout") && !charts.contains(id)) bad.add(x.key() + " Gebiet " + id);
      }
    }
    // Was unter „vorher“ steht, gibt es im selben Akt genau einmal, und es kommt vor dem Ziel. Sonst führt Vadem im Kreis.
    for (var s : g.sections()) for (var x : s.steps()) {
      if (!x.get("vorher").isEmpty()) for (var title : x.get("vorher").split(" \\| "))
        if (g.sections().stream().filter(o -> o.act() == s.act() && o.index() <= s.index()).flatMap(o -> o.steps().stream()).filter(o -> o.title().equals(title)).count() != 1) bad.add(x.key() + " vorher " + title);
      if (!x.get("genau").isEmpty() && java.util.Arrays.stream(x.get("genau").split("\n")).anyMatch(l -> !l.contains(" | "))) bad.add(x.key() + " genau");
      if (!x.get("quelle").isEmpty() && x.get("gem").isEmpty()) bad.add(x.key() + " quelle ohne gem");
    }
    for (var s : g.sections()) if (!Set.of("", "nein", "nah").contains(s.get("wp"))) bad.add(s.id() + " wp " + s.get("wp"));
    check(!g.league().isEmpty(), "Die Liga hat einen Namen: " + g.league());
    var titles = g.sections().stream().flatMap(s -> s.steps().stream()).map(Guide.Step::title).toList();
    for (var s : g.sections()) for (var x : s.steps()) for (var sig : (x.get("fertig") + " || " + x.get("wenn") + " || " + s.get("wenn")).split("\\|\\||&&|->"))
      if (sig.contains("geschafft ") && java.util.Collections.frequency(titles, sig.strip().replaceFirst("^.*geschafft ", "")) != 1) bad.add(x.key() + " verweist auf keinen oder mehrere Schritte: " + sig.strip());
    check(bad.isEmpty(), steps + " Schritte in " + g.sections().size() + " Abschnitten geprüft " + bad);

    var r = new Roster(g);
    feed(r, zone("G1_1", 77));
    check(Entry.fromLog(line("#Fremder: The Rust King: hallo")) == null && Entry.fromLog(line("%Freund: hi")) == null && Entry.fromLog(line("@From X: hi")) == null, "Chat wird verworfen");
    check(!r.accept(Entry.fromLog(line("Fremder: hallo zusammen"))), "Gespräche ohne Bezug zur Anleitung zählen nicht");
    feed(r, line(": ICH (Ranger) is now level 5"), line(": KUMPEL (Sorceress) is now level 9"));
    check(r.current().name().equals("ICH") && r.current().level() == 5, "Level nur vom eigenen Charakter");
    feed(r, line(": You have received 2 Passive Skill Points."), line(": You have received 2 Weapon Set Passive Skill Points."),
        line("Successfully allocated passive skill id: dexterity17, name: Attribute"), line("Successfully allocated passive skill id: AscendancyRanger1Notable, name: X"));
    check(r.current().progress().freePoints() == 5, "Freie Punkte: 4 + 2 - 1, Aufstieg zählt nicht");
    var trial = g.sections().stream().flatMap(s -> s.steps().stream()).filter(s -> s.title().startsWith("Aufstiegsprüfung")).findFirst().orElseThrow();
    check(r.current().progress().isDone(trial), "Punkt in der Aufstiegsklasse: Prüfung ist geschafft");
    var named = new Roster(g);
    feed(named, zone("G1_1", 78), line(": ICH (Ranger) is now level 22"), line(": KUMPEL (Witchhunter) is now level 40"));
    check(!named.current().progress().isDone(trial), "Die Aufstiegsklasse eines Mitspielers zählt nicht");
    feed(named, line(": ICH (Deadeye) is now level 23"));
    check(named.current().progress().isDone(trial), "Neuer Name der Klasse: Prüfung ist geschafft");
    feed(r, line("Successfully unallocated passive skill id: dexterity17, name: Attribute"));
    check(r.current().progress().freePoints() == 6, "Zurückgenommener Punkt zählt wieder als frei");
    for (int i = 0; i < 3; i++) feed(r, line(": ICH has been slain."), line(": KUMPEL has been slain."));
    check(r.current().progress().deaths() == 3, "Nur eigene Tode gezählt");
    feed(r, zone("G1_2", 78));
    check(r.current().progress().deaths() == 0, "Tode zählen je Gebiet");

    // Kumpel steigt zuerst auf, wird später als Mitspieler erkannt
    var m = new Roster(g);
    feed(m, zone("G1_1", 5), line(": KUMPEL (Monk) is now level 2"), line(": ICH (Ranger) is now level 2"), line(": KUMPEL has left the area."));
    check(m.current().name().equals("ICH"), "Mitspieler wird nicht für mich gehalten");

    // Spiel nicht auf Englisch: keine Levelmeldung, Gebiete gehen trotzdem
    var foreign = new Roster(g);
    feed(foreign, zone("G1_1", 5));
    check(foreign.current().level() == 1 && !foreign.current().isForeign(), "Am Anfang gilt Level 1");
    feed(foreign, zone("G1_town", 1), zone("G1_2", 6), zone("G1_4", 7));
    check(foreign.current().level() == 0 && foreign.current().isForeign() && foreign.current().progress().zone.equals("G1_4"), "Ohne Levelmeldung kein erfundenes Level");
    feed(foreign, line(": ICH (Ranger) is now level 4"));
    check(foreign.current().level() == 4 && !foreign.current().isForeign(), "Mit der ersten Meldung stimmt es wieder");

    // Zwei Charaktere
    String login = line("Async connecting to fra.login.pathofexile2.com:21267");
    feed(r, login, zone("G1_1", 99), line(": ZWEI (Monk) is now level 2"));
    check(r.current().name().equals("ZWEI") && r.current().progress().isOpen(first(g)) && r.current().progress().freePoints() == 1, "Neuer Charakter fängt bei null an");
    feed(r, login, zone("G1_2", 78));
    check(r.current().name().equals("ICH") && r.current().level() == 5, "Alter Charakter am Gebiet wiedererkannt");
    feed(r, login, zone("G1_1", 99));
    check(r.current().name().equals("ZWEI"), "Zweiter Charakter am Gebiet wiedererkannt");
    feed(r, zone("G1_town", 1), login, zone("G1_2", 78), zone("G1_town", 1), login, zone("G1_town", 1));
    check(r.current().name().equals("ICH"), "In der Stadt: zuletzt gespielter Charakter");
    feed(r, zone("G1_4", 500), line(": ZWEI (Monk) is now level 3"));
    check(r.current().name().equals("ZWEI") && r.current().progress().zone.equals("G1_4"), "Levelaufstieg korrigiert die Zuordnung");
    feed(r, login, zone("G1_town", 1));
    check(r.current().name().equals("ICH") && !r.current().knowsArea("G1_4", "500"), "Der andere Charakter bekam nichts davon ab");
    r.accept(new Entry("2026/12/22 12:00:00", "!charakter ZWEI"));
    check(r.current().name().equals("ZWEI") && r.named().size() == 2, "Von Hand gewechselt");

    // Beispiel aus einem Spielabend zu zweit
    var sample = new Roster(g);
    for (String l : Files.readAllLines(SAMPLE)) feed(sample, l);
    sample.named().forEach(h -> System.out.println("    " + h.name() + " (" + h.type() + ") Level " + h.level() + " in " + g.nameOf(h.progress().zone) + ", frei " + h.progress().freePoints()));
    check(sample.current().name().equals("Talvi") && sample.named().size() == 2, "Beispiel-Log: beide Charaktere getrennt");

    var tree = new Tree(Path.of("programm/daten/baum.txt"));
    check(tree.nextPath(Set.of(), Set.of("projectiles15")).size() == 1, "Erster Punkt ab Klassenstart gefunden");
    check(tree.nextPath(Set.of("projectiles15"), Set.of("gibtsnicht")).isEmpty(), "Unbekannte Punkte stören nicht");
    var near = tree.paths(Set.of("projectiles15"), Set.of("projectiles8", "projectiles14", "projectiles22", "dexterity17", "ranger_huntress_notable2", "exploiting_elemental_ailments8", "exploiting_elemental_ailments10"), 9);
    check(near.size() == 2 && near.get(0).size() <= near.get(1).size(), "Alle Ziele gefunden, das nächste zuerst: " + near.stream().map(w -> w.getLast().name()).toList());
    check(tree.nodes().stream().filter(n -> n.neighbours().length > 0).allMatch(n -> n.x() != 0 || n.y() != 0), "Jeder Punkt hat einen Ort im Baum");
    System.out.println(Json.parse("{\"a\":[1,-2.5e3,\"\\u00e4\\n\",null,true,{}],\"b\":[]}"));
    for (String s : List.of("", "{", "{\"a\":}", "[1,]", "{\"a\":1}x")) {
      boolean thrown = false;
      try { Json.parse(s); } catch (IllegalArgumentException e) { thrown = true; }
      check(thrown, "Kaputtes JSON abgelehnt: " + s);
    }
    // Karten
    var maps = new Maps(Path.of("programm/daten/karten.txt"));
    var types = new HashSet<String>();
    MapWindow.SIGNS.forEach(s -> types.add(s.type()));
    for (var s : g.sections()) for (var sketch : maps.of(s.id())) {
      for (var p : sketch.places()) if (!types.contains(p.type()) || p.x() < 0 || p.x() > 1000 || p.y() < 0 || p.y() > 1000) bad.add(s.id() + " " + p);
      for (int[] way : sketch.paths()) if (way[0] >= sketch.places().size() || way[1] >= sketch.places().size()) bad.add(s.id() + " Weg");
      for (var x : s.steps()) if (!x.get("karte").isEmpty() && !x.get("karte").equals("-") && new Route(g, new Progress(g)).targets(x, sketch).isEmpty()) bad.add("karte: " + x.key());
    }
    for (var s : g.sections()) if (s.act() > 0 && !s.isTown() && s.level() == 0) System.out.println("    ohne Level: " + s.id() + " " + s.name());
    check(bad.isEmpty(), "Karten passen zur Anleitung " + bad);
    var names = new Names(Path.of("programm/daten/namen.txt"), g);
    var all = new StringBuilder();
    for (var s : g.sections()) for (var x : s.steps()) all.append(x.title()).append(' ').append(String.join(" ", x.fields().values())).append(' ');
    var unused = new ArrayList<String>();
    for (String l : Files.readAllLines(Path.of("programm/daten/namen.txt"))) if (l.matches("\\w+: .*"))
      for (String n : l.substring(l.indexOf(':') + 1).split(", ")) if (!all.toString().contains(n.strip())) unused.add(n.strip());
    System.out.println("    Namen ohne Vorkommen: " + unused);
    var spans = names.find("Gerung, the Brambleghast bei Una's Lute Box, Feuer und Blitz");
    check(spans.size() == 4 && spans.getFirst().to() == 24, "Namen gefunden, der längste gewinnt");
    var tiers = new Tiers(Path.of("programm/daten/stufen.txt"));
    System.out.println("    " + tiers.flask(12) + " " + tiers.weapon("Ranger", 12) + " " + tiers.boots(12) + " neu 9 bis 12: " + tiers.news("Ranger", 9, 12));
    check(tiers.news("Bow", 12, 12).isEmpty() && tiers.news("Bow", 9, 12).equals(List.of("Bow", "Flaschen")) && tiers.flask(100).endsWith("."), "Stufen");
    for (var h : List.of("Witch", "Ranger", "Duelist", "Shadow", "Warrior", "Sorceress", "Huntress", "Mercenary", "Monk", "Druid")) if (tiers.weapon(h, 20).isEmpty()) System.out.println("    keine Waffe für " + h);

    // Pause
    var h = new Hero(g, new HashSet<>(), 1);
    h.add(new Entry("2026/12/21 20:00:00", "Generating level 1 area \"G1_1\" with seed 5"));
    var later = Hero.time("2026/12/22 10:00:00");
    check(h.pauseSince(Hero.time("2026/12/21 21:00:00")).isEmpty() && h.pauseSince(later).equals("2026/12/21 20:00:00"), "Pause erkannt");
    h.add(new Entry("2026/12/22 10:00:10", "Generating level 2 area \"G1_2\" with seed 6"));
    check(h.pauseSince(later.plusMinutes(1)).equals("2026/12/21 20:00:00"), "Nach dem Einloggen steht sie noch da");
    var h2 = new Hero(g, new HashSet<>(), 1);
    for (String l : List.of("2026/12/21 20:00:00G1_1", "2026/12/22 10:00:10G1_2", "2026/12/22 10:01:10G1_3", "2026/12/22 10:02:10G1_2"))
      h2.add(new Entry(l.substring(0, 19), "Generating level 2 area \"" + l.substring(19) + "\" with seed 6"));
    check(h2.pauseSince(later.plusMinutes(9)).isEmpty(), "Nach zwei weiteren Gebieten verschwindet sie von selbst");
    h.add(new Entry("2026/12/22 10:05:00", "!weiter"));
    check(h.pauseSince(later.plusMinutes(9)).isEmpty(), "Weggeklickt bleibt weg");

    // Großes Log
    var big = Files.createTempFile("log", ".txt");
    String noise = "2026/12/22 12:00:00 1 abc [DEBUG Client 1] [SCENE] Set Source [(null)]\r\n".repeat(20);
    try (var out = Files.newBufferedWriter(big)) {
      for (int i = 0; i < 700; i++) for (String l : Files.readAllLines(SAMPLE)) out.write(l + "\r\n" + noise);
    }
    long t = System.nanoTime();
    var tail = new LogTail(big);
    var q = new Roster(g);
    for (var l = tail.readNewLines(); !l.isEmpty(); l = tail.readNewLines()) for (String s : l) feed(q, s);
    System.out.println(Files.size(big) / 1_000_000 + " MB Log in " + (System.nanoTime() - t) / 1_000_000 + " ms");
    Files.delete(big);
  }
}
