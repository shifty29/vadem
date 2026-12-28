package vadem;

import java.awt.EventQueue;
import java.awt.event.MouseWheelEvent;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.EnumMap;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.zip.DeflaterOutputStream;

/**
 * Gegenproben aus einer Prüfung von außen, entstanden für Vadem 1.9.1 am 25.12.2026. Seit 1.10.0 laufen sie bei jedem Bau mit.
 *
 * Nur eine Gruppe: ./test.sh Gegenproben E04
 *
 * Alle Figuren, Logs und Gegenstände sind erfunden.
 * Es wird kein Spiel, kein Bildschirm und keine Zwischenablage gelesen.
 *
 * OFFEN    Der beschriebene Fehler ist zu sehen.
 * BEHOBEN  Das gewünschte Ergebnis ist zu sehen.
 * PRÜFEN   Der alte falsche Text ist weg, das gewünschte Ergebnis aber nicht erkannt. Ein Mensch muss den gezeigten Text lesen.
 * SCHUTZ   Ein Weg, der am 25.12.2026 funktioniert hat und funktionieren muss.
 * NICHT PRÜFBAR  Die Lage kam gar nicht zustande. Das ist nie eine Abnahme, sondern ein Grund nachzusehen.
 *
 * Ende mit 0: alles behoben und geschützt, bis auf die Befunde in BEKANNT_OFFEN. 1: Es ist mehr offen, oder einer davon ist behoben
 * und muss aus der Liste. 2: Schutz verletzt oder etwas nicht prüfbar.
 */
public final class Gegenproben {
  enum Stand { OFFEN, BEHOBEN, PRÜFEN, SCHUTZ_OK, SCHUTZ_VERLETZT, NICHT_PRÜFBAR }

  record Befund(Stand stand, String gesehen) {}

  interface Probe { Befund run() throws Exception; }

  private static final EnumMap<Stand, Integer> SUMME = new EnumMap<>(Stand.class);
  /** E24: Zu Akt 5 und 6 gibt es keine Quelle für Kartenskizzen. */
  private static final Set<String> BEKANNT_OFFEN = Set.of("E24");
  private static final Set<String> OFFENE = new TreeSet<>();
  private static String nur = "";

  // ---------- Erfundene Gegenstände ----------

  private static String waffe(String klasse, String name, String basis, String schaden, String tempo, int level, String mehr) {
    return "Item Class: " + klasse + "\nRarity: Rare\n" + name + "\n" + basis + "\n--------\nPhysical Damage: " + schaden + "\nCritical Hit Chance: 5.00%\nAttacks per Second: " + tempo
        + "\n--------\nRequires: Level " + level + ", 60 Str\n--------\nItem Level: 24\n--------\n" + mehr;
  }

  private static final String SCHWERT = waffe("One Hand Swords", "Rune Edge", "Shortsword", "20-35", "1.55", 11, "+15 to Strength\n");
  private static final String SCHWERT2 = waffe("One Hand Swords", "Dusk Bite", "Shortsword", "30-45", "1.55", 11, "");
  private static final String ZWEIHAENDER = waffe("Two Hand Maces", "Gale Song", "Forge Maul", "70-120", "1.10", 11, "61% increased Physical Damage\n");
  private static final String BOGEN = waffe("Bows", "Storm Wing", "Shortbow", "20-32", "1.25", 5, "");
  private static final String SCHILD = "Item Class: Shields\nRarity: Rare\nDoom Ward\nEffigial Tower Shield\n--------\nBlock chance: 26%\nArmour: 90\n--------\nRequires: Level 16, 20 Str\n--------\nItem Level: 18\n--------\n+18% to Fire Resistance\n+30 to maximum Life\n";
  private static final String SCEPTRE = "Item Class: Sceptres\nRarity: Magic\nRattling Sceptre of the Tutor\n--------\nSpirit: 100\n--------\nRequires: Level 1\n--------\nItem Level: 12\n--------\nGrants Skill: Level 3 Skeletal Warrior Minion\n--------\nMinions have 26% increased maximum Life\n";
  private static final String KAELTERING = "Item Class: Rings\nRarity: Rare\nRune Loop\nSapphire Ring\n--------\nRequires: Level 12\n--------\nItem Level: 14\n--------\n+25% to Cold Resistance (implicit)\n--------\n+20 to maximum Life\n";
  private static final String AMULETT = "Item Class: Amulets\nRarity: Rare\nBrood Locket\nGold Amulet\n--------\nItem Level: 15\n--------\n+30 to maximum Life\n+20% to Fire Resistance\n";
  private static final String UNBEKANNT_ALT = "Item Class: Rings\nRarity: Magic\nSapphire Ring\n--------\nItem Level: 54\n--------\n+23% to Cold Resistance (implicit)\n--------\nUnidentified\n";
  private static final String UNBEKANNT_STUFE = UNBEKANNT_ALT.replace("Unidentified", "Unidentified (Tier 4)");
  private static final String WAYSTONE = "Item Class: Waystones\nRarity: Rare\nGrim Vector\nWaystone (Tier 14)\n--------\nMonster Level: 78\nRevives Available: 2\n--------\nItem Level: 82\n--------\n20% more Monster Life\n--------\nCan be used in a Map Device, allowing you to enter a Map. Waystones can only be used once.\n";

  private static String teil(String klasse, String basis, String schutz) {
    return "Item Class: " + klasse + "\nRarity: Rare\nGale Song\n" + basis + "\n--------\n" + schutz + "\n--------\nItem Level: 16\n--------\n+40 to maximum Life\n+30% to Cold Resistance\n+12% to Fire Resistance\n";
  }

  private static String code(String xml) throws Exception {
    var out = new ByteArrayOutputStream();
    try (var zip = new DeflaterOutputStream(out)) {
      zip.write(xml.getBytes(StandardCharsets.UTF_8));
    }
    return Base64.getUrlEncoder().encodeToString(out.toByteArray());
  }

  private static String xml(boolean baum, boolean teile) throws Exception {
    String xml = Files.readString(Path.of("test/charakter.xml"));
    if (!baum) xml = xml.replaceAll("nodes=\"[^\"]*\"", "nodes=\"\"");
    if (!teile) xml = xml.replaceAll("(?s)<Items\\b.*</Items>", "<Items/>").replaceAll("(?s)<Skills\\b.*</Skills>", "<Skills/>");
    return xml;
  }

  // ---------- Das echte Programm mit eigenem Log und eigenem Datenordner ----------

  static final class Spiel {
    private static final DateTimeFormatter ZEIT = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss");
    final Path ordner;
    final Path log;
    final Path daten;
    App app;
    private LocalDateTime uhr = LocalDateTime.now().minusHours(3);

    Spiel() throws Exception {
      this(null);
    }

    Spiel(Path fremdesLog) throws Exception {
      ordner = Files.createTempDirectory("gegenprobe");
      log = fremdesLog != null ? fremdesLog : ordner.resolve("Client.txt");
      daten = ordner.resolve("daten");
      if (fremdesLog == null) Files.writeString(log, "");
      app = new App(Path.of("programm").toAbsolutePath(), new Storage(daten), log);
      app.agree();
      app.allowUpdates(false);
      app.refresh();
    }

    void roh(String text) throws Exception {
      Files.writeString(log, text, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    void zeile(String text) throws Exception {
      uhr = uhr.plusSeconds(1);
      roh(uhr.format(ZEIT) + " 1 abc [INFO Client 1] " + text + "\r\n");
      app.tick();
    }

    void warte(int sekunden) {
      uhr = uhr.plusSeconds(sekunden);
    }

    void login() throws Exception {
      zeile("Async connecting to fra.login.pathofexile2.com:21267");
    }

    void gebiet(String id, int level, int seed) throws Exception {
      zeile("Generating level " + level + " area \"" + id + "\" with seed " + seed);
    }

    void level(String name, String klasse, int level) throws Exception {
      zeile(": " + name + " (" + klasse + ") is now level " + level);
    }

    void klick(String name) {
      Shots.tap(app, name);
    }

    void klickUnter(String zeile, String name) {
      var stelle = app.guideWindow().board().find(zeile, name);
      if (stelle == null) throw new IllegalStateException("Kein „" + name + "“ unter „" + zeile + "“: " + texte());
      Shots.click(app.guideWindow().board(), stelle);
    }

    List<String> texte() {
      return app.guideWindow().board().texts();
    }

    /** Der Schritt in der kleinen Ansicht. Davor stehen Ort und Wofür und die Zeichen zum Bedienen. */
    String klein() {
      return texte().stream().filter(t -> !List.of("karte", "platz", "regler", "gross", "zu", "").contains(t)).skip(1).findFirst().orElse("");
    }

    String alles() {
      return String.join("\n", texte());
    }

    boolean steht(String text) {
      return alles().contains(text);
    }

    /** Die Texte unter „Zurück“, also die Seite selbst ohne Kopf und Reiter. */
    List<String> seite() {
      return texte().stream().dropWhile(t -> !t.contains("Zurück")).skip(1).toList();
    }

    String dran() {
      var schritt = app.route().next();
      return schritt == null ? "(nichts)" : schritt.title();
    }

    String dranIn() {
      var schritt = app.route().next();
      return schritt == null ? "" : schritt.section().id();
    }

    List<String> ring() {
      var skizzen = app.maps().of(app.progress().zone);
      if (skizzen.isEmpty()) return List.of("keine Karte");
      var skizze = skizzen.getFirst();
      var schritt = app.guideWindow().focus();
      var ziele = schritt != null && schritt.section().id().equals(app.progress().zone) ? app.route().targets(schritt, skizze) : app.route().wayTo(schritt, skizze);
      return ziele.stream().map(o -> o.name().isEmpty() ? o.type() : o.name()).sorted().toList();
    }

    Guide.Step schritt(String gebiet, Predicate<String> titel) {
      return app.guide().sections().stream().filter(s -> s.id().equals(gebiet)).flatMap(s -> s.steps().stream()).filter(s -> titel.test(s.title())).findFirst()
          .orElseThrow(() -> new IllegalStateException("Kein passender Schritt in " + gebiet));
    }

    List<String> verlauf() throws Exception {
      return Files.readAllLines(daten.resolve("verlauf.txt"));
    }
  }

  /** Eine Figur, die alle Gebiete vor dem Ziel der Reihe nach betreten hat. */
  private static Spiel bis(String ziel, int level) throws Exception {
    var s = new Spiel();
    int seed = 10;
    s.gebiet("G1_1", 1, seed++);
    s.level("Talvi", "Ranger", level);
    for (var abschnitt : s.app.guide().sections()) {
      if (abschnitt.act() < 1 || abschnitt.act() > 6) continue;
      if (abschnitt.id().equals(ziel) && s.app.progress().isVisible(abschnitt)) break;
      if (abschnitt.isTown()) {
        if (s.app.progress().isVisible(abschnitt)) s.gebiet(abschnitt.id(), 30, 1);
      } else s.gebiet(abschnitt.id(), Math.max(1, abschnitt.level()), seed++);
    }
    return s;
  }

  private static Spiel figur(String klasse, int level) throws Exception {
    var s = new Spiel();
    s.gebiet("G1_1", 1, 5);
    s.level("Talvi", klasse, level);
    s.gebiet("G2_town", 30, 1);
    s.app.allowItems(true);
    return s;
  }

  // ---------- Auswertung ----------

  private static Befund offen(Object gesehen) { return new Befund(Stand.OFFEN, "" + gesehen); }

  private static Befund behoben(Object gesehen) { return new Befund(Stand.BEHOBEN, "" + gesehen); }

  private static Befund lesen(Object gesehen) { return new Befund(Stand.PRÜFEN, "" + gesehen); }

  /** falsch: der alte Fehler ist zu sehen, gut: das gewünschte Ergebnis ist zu sehen. */
  private static Befund je(boolean falsch, boolean gut, Object gesehen) {
    return falsch ? offen(gesehen) : gut ? behoben(gesehen) : lesen(gesehen);
  }

  private static Befund schutz(boolean gut, Object gesehen) {
    return new Befund(gut ? Stand.SCHUTZ_OK : Stand.SCHUTZ_VERLETZT, "" + gesehen);
  }

  private static void voraussetzung(boolean da, String was) {
    if (!da) throw new IllegalStateException("Voraussetzung fehlt: " + was);
  }

  private static boolean passt(String text, String muster) {
    return Pattern.compile(muster, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE).matcher(text).find();
  }

  private static void probe(String id, String soll, Probe body) {
    if (!nur.isEmpty() && !id.startsWith(nur)) return;
    Befund befund;
    try {
      befund = body.run();
    } catch (Exception | AssertionError e) {
      befund = new Befund(Stand.NICHT_PRÜFBAR, e.toString());
    }
    SUMME.merge(befund.stand(), 1, Integer::sum);
    if (befund.stand() == Stand.OFFEN || befund.stand() == Stand.PRÜFEN) OFFENE.add(id);
    String gesehen = befund.gesehen().replace("\n", " / ");
    System.out.printf("%-15s %-8s %s%n%26szu sehen: %s%n", befund.stand().name().replace('_', ' '), id, soll, "", gesehen.length() > 420 ? gesehen.substring(0, 420) + " …" : gesehen);
  }

  public static void main(String[] args) throws Exception {
    nur = args.length > 0 ? args[0] : "";
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
      e.printStackTrace();
      System.exit(3);
    });
    EventQueue.invokeAndWait(() -> {
      System.out.println("Vadem " + App.VERSION + "\n");
      route();
      boni();
      gegenstaende();
      figuren();
      einlesen();
      kampf();
      nachschlagen();
      betrieb();
      schutz();
    });
    System.out.println("\n" + SUMME);
    int schlimm = SUMME.getOrDefault(Stand.SCHUTZ_VERLETZT, 0) + SUMME.getOrDefault(Stand.NICHT_PRÜFBAR, 0);
    boolean wieBekannt = nur.isEmpty() ? OFFENE.equals(BEKANNT_OFFEN) : BEKANNT_OFFEN.containsAll(OFFENE);
    if (!wieBekannt) System.out.println("Offen sind " + OFFENE + ", bekannt ist das nur von " + BEKANNT_OFFEN + ".");
    System.exit(schlimm > 0 ? 2 : wieBekannt ? 0 : 1);
  }

  // ---------- Route ----------

  private static final String[][] BOSSGEBIETE = {{"G1_15", "G1_town"}, {"G2_10_2", "G2_town"}, {"G2_3", "G2_town"}, {"G2_5_2", "G2_town"}, {"G2_4_3", "G2_town"}, {"G2_7", "G2_town"},
      {"G2_9_2", "G2_town"}, {"G2_12", "G2_town"}, {"G3_2_2", "G3_town"}, {"G3_11", "G3_town"}, {"G3_12", "G3_town"}, {"G3_17", "G3_town"}, {"G4_10", "G4_town"}, {"G4_11_2", "G4_town"}};

  /** Hier meldet das Spiel den Sieg, und die Stadt wartet heute schon darauf. */
  private static final List<String> GEMELDET = List.of("G1_15", "G4_11_2");

  private static void route() {
    for (String[] g : BOSSGEBIETE) if (!GEMELDET.contains(g[0])) probe("E01-" + g[0], "Wer ohne Sieg in die Stadt geht, liest groß den offenen Kampf oder eine Frage danach, nicht den Schritt danach.", () -> {
      var s = bis(g[0], 30);
      s.gebiet(g[0], 40, 900);
      var kampf = s.app.route().next();
      voraussetzung(kampf != null && kampf.section().id().equals(g[0]), "offener Schritt in " + g[0]);
      s.gebiet(g[1], 40, 1);
      String wort = kampf.title().split(" töten|,| erledigen| finden| benutzen")[0].strip();
      var texte = s.texte();
      int kampfZeile = ersteMit(texte, wort);
      int stadtZeile = ersteMit(texte, s.dran());
      boolean richtig = s.dranIn().equals(g[0]) || kampfZeile >= 0 && kampfZeile < stadtZeile;
      return je(!richtig, richtig, "offen war „" + kampf.title() + "“, in der Stadt steht groß „" + s.dran() + "“");
    });
    probe("E01-klein", "Die kleine Ansicht behauptet ohne Sieg nicht den Schritt danach.", () -> {
      var s = bis("G2_12", 30);
      s.gebiet("G2_12", 31, 900);
      s.gebiet("G2_town", 30, 1);
      s.klick("klein");
      // Der Kampf liegt in einem anderen Gebiet. Klein steht deshalb erst der Weg dorthin und darunter, was dort zu tun ist.
      String klein = s.alles();
      return je(klein.contains("Hooded One im Schrein"), klein.contains("Jamanra"), klein);
    });
    probe("E01-frage", "Nach einem Kampf, dessen Sieg das Spiel nicht meldet, fragt Vadem in der Stadt einmal danach.", () -> {
      var s = bis("G2_12", 30);
      s.gebiet("G2_12", 31, 900);
      s.warte(600);
      s.zeile("Jamanra, the Abomination: Ten thousand spears!");
      s.warte(120);
      s.gebiet("G2_town", 30, 1);
      var fragen = fragenNach(s, "G2_12");
      return je(fragen.isEmpty(), !fragen.isEmpty(), fragen.isEmpty() ? "keine Frage, groß steht „" + s.dran() + "“" : fragen);
    });
    probe("E02-a", "Nach der ersten von drei Inseln führt Vadem zur nächsten Insel.", () -> {
      var s = inseln();
      return je(s.dran().contains("drei Waffenteilen"), s.app.route().next() != null && !s.dranIn().equals("G4_town"), s.dran());
    });
    probe("E02-b", "Nie besuchte Inseln stehen nicht unter „Noch nicht abgehakt“.", () -> {
      var s = inseln();
      var texte = s.texte();
      int liste = ersteMit(texte, "Noch nicht abgehakt");
      boolean falsch = liste >= 0 && texte.stream().skip(liste).anyMatch(t -> t.contains("The Prisoner") || t.contains("Solitary Confinement"));
      return je(falsch, !falsch, falsch ? texte.stream().skip(liste).limit(12).toList() : "nicht in der Liste");
    });
    probe("E02-c", "Ein Boss gilt nach einem Tod und der Fahrt zur nächsten Insel nicht als besiegt.", () -> {
      var s = bis("G4_3_1", 46);
      s.gebiet("G4_town", 46, 1);
      s.gebiet("G4_3_1", 47, 901);
      s.gebiet("G4_3_2", 48, 902);
      s.zeile(": Talvi has been slain.");
      s.gebiet("G4_town", 46, 1);
      s.gebiet("G4_5_1", 47, 903);
      var diamora = s.schritt("G4_3_2", t -> t.contains("Diamora"));
      boolean gilt = s.app.progress().isDone(diamora);
      return je(gilt, !gilt, "Diamora gilt als besiegt: " + gilt);
    });
    probe("E02-d", "Fehlt noch eine Insel, führt Vadem zu ihr zurück und nicht schon weiter.", () -> {
      var s = bis("G4_3_1", 46);
      s.gebiet("G4_town", 46, 1);
      s.gebiet("G4_3_1", 47, 901);
      s.gebiet("G4_3_2", 48, 902);
      s.zeile(": Talvi has been slain.");
      s.gebiet("G4_town", 46, 1);
      s.app.remember("fehlt " + letzter(s, "G4_3_2").key());
      s.gebiet("G4_7", 46, 903);
      s.app.remember("haken " + letzter(s, "G4_7").key());
      s.gebiet("G4_town", 46, 1);
      s.gebiet("G4_5_1", 47, 904);
      s.gebiet("G4_5_2", 48, 905);
      s.app.remember("haken " + letzter(s, "G4_5_2").key());
      s.gebiet("G4_town", 46, 1);
      boolean zurueck = List.of("G4_3_1", "G4_3_2").contains(s.dranIn());
      return je(!zurueck, zurueck, "Diamora lebt noch, in der Stadt steht groß „" + s.dran() + "“");
    });
    for (String g : new String[] {"G2_5_2", "G2_7"}) probe("E02-e-" + g, "Auch in Akt 2 gilt ein Kampf nicht als gewonnen, nur weil man danach woanders hinreist.", () -> {
      var s = bis(g, 30);
      s.gebiet(g, 24, 900);
      s.zeile(": Talvi has been slain.");
      s.gebiet("G2_town", 30, 1);
      s.gebiet("G2_4_1", 24, 901);
      var kampf = letzter(s, g);
      boolean gilt = s.app.progress().isDone(kampf);
      return je(gilt, !gilt, "„" + kampf.title() + "“ gilt als geschafft: " + gilt);
    });
    probe("E03-a", "Nach dem gemeldeten Sieg über Geonor heißt es noch im Schloss: zurück in die Stadt.", () -> {
      var s = geonor();
      s.zeile("The Hooded One: Allow me to clear your mind.");
      voraussetzung(s.app.progress().isDone(s.schritt("G1_15", t -> t.startsWith("Count Geonor"))), "Sieg erkannt");
      String hin = s.texte().stream().filter(t -> t.startsWith("Hin ")).findFirst().orElse("");
      return je(!s.dranIn().equals("G1_town"), s.dranIn().equals("G1_town"), "groß: „" + s.dran() + "“, " + hin);
    });
    for (String weg : new String[] {"G2_1", "G3_1", "G3_14", "G4_town", "G5_1"}) probe("E03-" + weg, "Der Hinweis „Hin“ nennt den echten Übergang (Hooded One, Asala, Zeitportal, Schiff) statt Fußweg oder Portal.", () -> {
      var s = new Spiel();
      s.gebiet("G1_1", 1, 5);
      s.level("Talvi", "Ranger", 14);
      s.gebiet("G1_town", 15, 1);
      var ziel = s.app.guide().sections().stream().filter(a -> a.id().equals(weg)).findFirst().orElseThrow(() -> new IllegalStateException("Gebiet fehlt"));
      String hin = s.app.route().travel(ziel);
      boolean falsch = passt(hin, "zu Fuß|Portal in die Stadt");
      return je(falsch, !falsch, ziel.name() + ": " + hin);
    });
    probe("E03-b", "Auch nach dem ersten Besuch nennt „Hin“ für Ziele der Desert Map und der Inseln keinen Fußweg.", () -> {
      var falsch = new ArrayList<String>();
      for (String[] g : new String[][] {{"G2_12", "G2_town"}, {"G4_7", "G4_town"}}) {
        var s = bis(g[0], 46);
        s.gebiet(g[0], 40, 900);
        s.gebiet(g[1], 40, 1);
        var ziel = s.app.guide().sections().stream().filter(x -> x.id().equals(g[0])).findFirst().orElseThrow();
        String hin = s.app.route().travel(ziel);
        if (hin.contains("zu Fuß")) falsch.add(ziel.name() + ": " + hin);
      }
      return je(!falsch.isEmpty(), falsch.isEmpty(), falsch.isEmpty() ? "kein Fußweg mehr" : falsch);
    });
    probe("E19", "Auch Nebengebiete ohne eigene Schritte haben einen Namen statt einer Kennung.", () -> {
      var falsch = new ArrayList<String>();
      for (String id : new String[] {"G2_13", "G2_11", "G2_3a", "G3_10_Airlock", "G3_10", "G4_8a", "G4_11_1a", "G4_13", "G4_14", "G3_15", "G1_10", "Abyss_Intro"}) {
        var s = figur("Mercenary", 24);
        s.gebiet(id, 24, 99);
        if (s.klein().equals(id)) falsch.add(id);
      }
      return je(!falsch.isEmpty(), falsch.isEmpty(), "Kennung als Überschrift: " + falsch);
    });
  }

  private static int ersteMit(List<String> texte, String wort) {
    for (int i = 0; i < texte.size(); i++) if (texte.get(i).contains(wort)) return i;
    return -1;
  }

  /** Der letzte Pflichtschritt eines Gebiets, meist der Kampf. */
  private static Guide.Step letzter(Spiel s, String gebiet) {
    return s.app.guide().sections().stream().filter(a -> a.id().equals(gebiet)).flatMap(a -> a.steps().stream()).filter(Guide.Step::isStory).reduce((a, b) -> b)
        .orElseThrow(() -> new IllegalStateException("Kein Pflichtschritt in " + gebiet));
  }

  /** Sätze mit Fragezeichen in „Jetzt“, die diesen Kampf beim Namen nennen. */
  private static List<String> fragenNach(Spiel s, String gebiet) {
    String wort = letzter(s, gebiet).title().split(" töten|,| erledigen| finden| benutzen")[0].strip();
    return s.texte().stream().filter(t -> t.contains("?") && t.contains(wort)).map(t -> gebiet + ": " + t).toList();
  }

  private static Spiel inseln() throws Exception {
    var s = bis("G4_3_1", 46);
    s.gebiet("G4_town", 46, 1);
    s.gebiet("G4_7", 46, 900);
    s.gebiet("G4_town", 46, 1);
    voraussetzung(s.app.progress().wasVisited("G4_7") && !s.app.progress().wasVisited("G4_5_2"), "eine von drei Inseln besucht");
    return s;
  }

  /** Geonor in der zweiten Hälfte des Kampfs, als Wolf. */
  private static Spiel wolf() throws Exception {
    var s = geonor();
    s.zeile("Count Geonor: No noose this time. I'll remove your head myself!");
    return s;
  }

  /** Satz, Tod kurz danach und Wiederbeleben. Das Spiel lädt dabei dasselbe Gebiet mit derselben Nummer noch einmal. */
  private static void stirb(Spiel s, String satz, String gebiet, int level) throws Exception {
    s.warte(30);
    s.zeile(satz);
    s.warte(4);
    s.zeile(": Talvi has been slain.");
    s.warte(6);
    s.gebiet(gebiet, level, 900);
  }

  private static Spiel geonor() throws Exception {
    var s = bis("G1_15", 15);
    s.gebiet("G1_15", 15, 900);
    s.zeile("Count Geonor: Keep digging!");
    voraussetzung(s.dran().startsWith("Count Geonor"), "Geonor ist dran, dran ist aber " + s.dran());
    return s;
  }

  // ---------- Boni ----------

  private static void boni() {
    probe("E17", "Alle zwölf Quellen von je zwei Punkten stehen in der Boniliste.", () -> {
      var s = new Spiel();
      long n = s.app.route().bonuses().stream().filter(b -> b.get("lohn").contains("+2 Punkte im Passivbaum")).count();
      return je(n < 12, n >= 12, n + " von 12, es fehlen: " + s.app.guide().sections().stream().flatMap(a -> a.steps().stream())
          .filter(b -> b.isStory() && b.get("lohn").contains("+2 Punkte im Passivbaum") && !s.app.route().bonuses().contains(b)).map(b -> b.title() + " (" + b.section().name() + ")").toList());
    });
    probe("E18", "Die Anleitung kennt alle vier Aufstiegsprüfungen.", () -> {
      var s = new Spiel();
      var alle = s.app.guide().sections().stream().flatMap(a -> a.steps().stream()).filter(b -> passt(b.get("lohn"), "Punkte in der Aufstiegsklasse|Aufstiegsklasse und 2 Punkte")).map(b -> b.title() + " (" + b.section().name() + ")").toList();
      return je(alle.size() < 4, alle.size() >= 4, alle);
    });
    for (String[] fund : new String[][] {{"G1_13_1", "Una's Lute holen", "G2_2"}, {"G2_8", "Final Letter finden", "G3_1"}}) probe("E33-" + fund[0], "Ein gefundenes Questteil zählt erst als Bonus, wenn die Punkte da sind.", () -> {
      var s = bis(fund[0], 14);
      s.gebiet(fund[0], 14, 900);
      s.klick(fund[1]);
      s.klickUnter(fund[1], "Erledigt");
      s.gebiet(fund[2], 16, 901);
      var schritt = s.schritt(fund[0], fund[1]::equals);
      s.app.guideWindow().show(GuideWindow.Tab.HERO, "boni");
      var texte = s.texte();
      int hast = texte.indexOf("Hast du");
      int da = ersteMit(texte, fund[1]);
      boolean gilt = s.app.progress().isDone(schritt) && s.app.route().missedBonuses().stream().noneMatch(b -> b.get("quest").equals(schritt.get("quest")) || b.title().equals(schritt.title()));
      return je(gilt, !gilt, "abgehakt, nie abgegeben, schon im nächsten Akt. Gilt als geholt: " + gilt + ", steht unter der Überschrift „Hast du“: " + (hast >= 0 && da > hast));
    });
    probe("E33-Abgabe", "Solange die Laute nicht gefunden ist, steht in der Stadt nicht „Una die Laute geben“ als lohnender Schritt.", () -> {
      var s = bis("G1_13_1", 12);
      s.gebiet("G1_13_1", 12, 900);
      s.gebiet("G1_town", 15, 1);
      voraussetzung(s.app.progress().isOpen(s.schritt("G1_13_1", "Una's Lute holen"::equals)), "Laute nicht gefunden");
      boolean da = s.steht("Una die Laute geben");
      return je(da, !da, "steht da: " + da + ", zugleich offen: Una's Lute holen (Ogham Farmlands)");
    });
    probe("E08", "Beginnt das Log erst in Akt 3, behauptet Vadem nichts über Boni aus Akt 1 und 2.", () -> {
      var s = new Spiel();
      s.login();
      s.gebiet("G3_town", 33, 1);
      s.gebiet("G3_3", 34, 5);
      s.level("Talvi", "Deadeye", 36);
      var tipps = s.app.advice().tips().stream().filter(t -> t.title().contains("nachholen")).map(t -> t.title() + ": " + t.where()).toList();
      return je(!tipps.isEmpty(), tipps.isEmpty(), tipps);
    });
    probe("E37", "Der Endsatz jeder Prüfung in Akt 4 wirkt, aber nur von Hinekora und nur in den Halls of the Dead. Ein Todessatz von Jamanra hakt nichts ab.", () -> {
      var falsch = new ArrayList<String>();
      for (String[] paar : new String[][] {{"Tawhoa", "The cycle of life continues. The lone traveller journeys on."}, {"Tasalio", "The sea holds many secrets for those who seek."}, {"Ngamahu", "The warrior emerges from the caldera, born anew."}}) {
        var s = bis("G4_4_1", 47);
        s.gebiet("G4_4_2", 47, 900);
        var schritt = s.app.guide().sections().stream().flatMap(a -> a.steps().stream()).filter(x -> x.title().startsWith(paar[0] + "'s Test")).findFirst().orElseThrow();
        s.zeile(paar[0] + ": " + paar[1]);
        if (s.app.progress().isHalfway(schritt)) falsch.add(paar[0] + " selbst zählt als Sprecher");
        s.zeile("Hinekora: " + paar[1]);
        if (!s.app.progress().isHalfway(schritt)) falsch.add("Hinekoras Satz zu " + paar[0] + " bewirkt nichts");
        if (s.app.progress().isDone(schritt)) falsch.add(paar[0] + ": Tattoo gilt als gewählt");
      }
      var s = bis("G2_12", 30);
      s.gebiet("G2_12", 30, 900);
      var vorher = s.dran();
      s.zeile("Jamanra, the Abomination: Die... foolish <i>{Sekhema}!");
      if (!s.dran().equals(vorher)) falsch.add("Jamanra gilt nach einem Satz als besiegt");
      return je(!falsch.isEmpty(), falsch.isEmpty(), falsch.isEmpty() ? "alle drei wirken, Jamanra bleibt eine Frage" : falsch);
    });
    probe("E37-b", "Spricht ein Boss nach dem Satz weiter, der als Sieg gilt, lebt er noch.", () -> {
      var s = bis("G2_4_3", 23);
      s.gebiet("G2_4_3", 23, 900);
      s.zeile("Azarian, the Forsaken Son: You left a child to die. He holds a new loyalty now.");
      s.warte(3);
      s.zeile("Azarian, the Forsaken Son: She didn't... want me...");
      s.warte(100);
      s.zeile("Azarian, the Forsaken Son: My King nears!");
      boolean gilt = s.app.progress().isDone(s.schritt("G2_4_3", "Azarian töten"::equals));
      return je(gilt, !gilt, "Azarian spricht noch und gilt als besiegt: " + gilt + ", groß steht „" + s.dran() + "“");
    });
    probe("E15", "Meldet das Spiel den Sieg, gilt das auch nach einem früheren „Wieder öffnen“.", () -> {
      var s = geonor();
      s.klick("Erledigt");
      s.klick("Erledigt: ");
      s.klick("Count Geonor töten");
      s.klickUnter("Count Geonor töten", "Wieder öffnen");
      voraussetzung(s.dran().startsWith("Count Geonor"), "wieder geöffnet");
      s.warte(60);
      s.zeile("The Hooded One: Allow me to clear your mind.");
      s.gebiet("G1_town", 15, 1);
      boolean offen = s.dran().startsWith("Count Geonor");
      return je(offen, !offen, "in der Stadt steht groß „" + s.dran() + "“");
    });
  }

  // ---------- Gegenstände ----------

  private static void gegenstaende() {
    probe("E04-a", "Zweihänder statt Schwert und Schild: Der Vergleich nennt den Schild und die 18 % Feuer.", () -> {
      var s = figur("Warrior", 20);
      s.app.own().wear(GearCheck.Place.WEAPON, new Item(SCHWERT));
      s.app.own().wear(GearCheck.Place.OFFHAND, new Item(SCHILD));
      s.app.showItem(Copied.of(ZWEIHAENDER));
      voraussetzung(s.steht("Gale Song"), "Vergleich offen");
      boolean nennt = passt(s.alles(), "Schild|Zweithand|zweite Hand|Doom Ward") && s.steht("18");
      return je(!nennt, nennt, s.seite());
    });
    probe("E04-b", "Ist der Schild unbekannt, sagt der Vergleich, dass dieser Verlust noch offen ist.", () -> {
      var s = figur("Warrior", 20);
      s.app.own().wear(GearCheck.Place.WEAPON, new Item(SCHWERT));
      s.app.showItem(Copied.of(ZWEIHAENDER));
      boolean nennt = passt(s.alles(), "Schild|Zweithand|zweite Hand");
      return je(!nennt, nennt, s.seite());
    });
    probe("E04-c", "Die Anforderung (60 Stärke) steht da oder wird geprüft.", () -> {
      var s = figur("Sorceress", 20);
      s.app.showItem(Copied.of(ZWEIHAENDER));
      boolean nennt = passt(s.alles(), "Stärke|\\bStr\\b|Anforderung|brauchst");
      return je(!nennt, nennt, s.seite());
    });
    probe("E05", "Eine fremde Waffenart heißt nicht einfach „besser“: Bogenschütze mit Zweihänder.", () -> {
      var s = figur("Ranger", 20);
      s.app.own().wear(GearCheck.Place.WEAPON, new Item(BOGEN));
      s.app.showItem(Copied.of(ZWEIHAENDER));
      return je(s.steht("Besser als dein jetziges Teil"), passt(s.alles(), "Waffenart|andere Waffe|Skills|Bow"), s.seite());
    });
    probe("E06-a", "Ein Sceptre wird nicht an Zauberschaden gemessen, sein Spirit kommt vor.", () -> {
      var s = figur("Witch", 14);
      s.gebiet("G1_town", 15, 1);
      s.app.own().wear(GearCheck.Place.WEAPON, new Item(SCEPTRE));
      s.app.showItem(Copied.of(SCEPTRE));
      boolean ersetzen = s.app.advice().tips().stream().anyMatch(t -> t.title().contains("ersetzen"));
      return je(ersetzen || s.steht("stärkt deine Zauber nicht"), s.steht("Spirit"), s.seite() + ", Tipp „ersetzen“: " + ersetzen);
    });
    probe("E06-b", "Jede Klasse hat eine übliche Waffe für die Kauftipps, auch Druid.", () -> {
      var s = figur("Druid", 14);
      String waffe = s.app.own().weapon();
      return je(waffe.isEmpty(), !waffe.isEmpty(), "„" + waffe + "“");
    });
    probe("E07", "„Unidentified (Tier 4)“ gilt als noch nicht identifiziert.", () -> {
      var s = figur("Ranger", 40);
      s.app.showItem(Copied.of(UNBEKANNT_STUFE));
      return je(!s.steht("noch nicht identifiziert"), s.steht("noch nicht identifiziert"), s.seite());
    });
    probe("E26", "Ein Waystone im Endgame bekommt mehr als „in die Truhe legen“.", () -> {
      var s = figur("Ranger", 66);
      s.gebiet("G_Endgame_Town", 65, 1);
      s.gebiet("MapBluff", 65, 5);
      s.gebiet("G_Endgame_Town", 65, 1);
      s.app.showItem(Copied.of(WAYSTONE));
      boolean nutzt = passt(s.alles(), "Stufe 14|Tier 14|Gebietslevel 7\\d|Monster Level|2 Versuche|Versuche");
      return je(!nutzt, nutzt, s.seite());
    });
  }

  // ---------- Figuren und Speicherstand ----------

  private static void figuren() {
    probe("E09", "Springt das Level ohne Punktemeldungen von 14 auf 31, ist die Zahl der freien Punkte nicht mehr sicher.", () -> {
      var s = new Spiel();
      s.gebiet("G1_1", 1, 5);
      s.level("Talvi", "Ranger", 14);
      for (int i = 1; i <= 13; i++) s.zeile("Successfully allocated passive skill id: projectiles" + i + ", name: Projectile Damage");
      s.login();
      s.gebiet("G2_town", 30, 1);
      s.level("Talvi", "Ranger", 31);
      var frei = s.texte().stream().filter(t -> t.contains("frei")).toList();
      return je(frei.contains("17 Punkte frei"), frei.stream().allMatch(t -> passt(t, "etwa|vielleicht|unsicher|nachsehen|\\?")), frei);
    });
    probe("E10", "Eine unbekannte zweite Figur wird eine eigene Figur oder es wird gefragt.", () -> {
      var s = new Spiel();
      s.login();
      s.gebiet("G1_1", 1, 5);
      s.level("Talvi", "Ranger", 20);
      s.gebiet("G2_town", 30, 1);
      s.gebiet("G2_10_1", 17, 9);
      s.login();
      s.gebiet("G2_town", 30, 1);
      s.gebiet("G2_8", 28, 44);
      s.level("Korben", "Witch", 33);
      var namen = s.app.session().roster().named().stream().map(h -> h.name() + " " + h.level()).toList();
      boolean da = namen.stream().anyMatch(n -> n.startsWith("Korben")) || s.steht("Korben");
      return je(!da, da, "bekannt: " + namen + ", Talvi steht jetzt in " + s.app.progress().zone);
    });
    probe("E11", "Eine Figur von Hand zu wählen nimmt einer anderen nichts weg.", () -> {
      var s = new Spiel();
      s.login();
      s.gebiet("G1_1", 1, 5);
      s.level("Talvi", "Ranger", 2);
      s.login();
      s.gebiet("G1_1", 1, 6);
      s.level("Korben", "Witch", 3);
      s.gebiet("G1_town", 15, 1);
      s.gebiet("G1_2", 2, 7);
      s.login();
      s.app.remember("charakter Talvi");
      s.app.refresh();
      var namen = s.app.session().roster().named().stream().map(Hero::name).toList();
      return je(!namen.contains("Korben"), namen.contains("Korben"), "danach bekannt: " + namen);
    });
    probe("E12", "Eine neue Figur mit altem Namen beginnt in Akt 1.", () -> {
      var s = new Spiel();
      s.login();
      s.gebiet("G1_1", 1, 5);
      s.level("Talvi", "Ranger", 2);
      int seed = 20;
      for (var a : s.app.guide().sections()) if (a.act() >= 1 && a.act() <= 3 && !a.isTown()) s.gebiet(a.id(), Math.max(1, a.level()), seed++);
      s.level("Talvi", "Ranger", 45);
      s.login();
      s.gebiet("G1_1", 1, 999);
      s.level("Talvi", "Ranger", 2);
      boolean anfang = s.app.route().next() != null && s.app.route().next().section().act() == 1;
      return je(!anfang, anfang, "Level 2 in The Riverbank, groß steht „" + s.dran() + "“");
    });
    probe("E13-b", "Ist nur die Waffe bekannt, steht bei den Resistenzen keine Zahl, die wie gemessen aussieht.", () -> {
      var s = figur("Warrior", 19);
      s.app.own().wear(GearCheck.Place.WEAPON, new Item(SCHWERT));
      s.app.guideWindow().show(GuideWindow.Tab.HERO, "teile");
      var zahlen = s.texte().stream().filter(t -> passt(t, "^(Feuer|Kälte|Blitz) etwa")).toList();
      return je(!zahlen.isEmpty(), zahlen.isEmpty(), zahlen);
    });
    probe("E13-a", "Die geschätzte Resistenz hängt am Fortschritt, nicht am Ort des Besuchs.", () -> {
      var s = new Spiel();
      s.gebiet("G1_1", 1, 5);
      s.level("Talvi", "Ranger", 36);
      s.gebiet("G3_town", 33, 1);
      s.app.own().wear(GearCheck.Place.RING, new Item(KAELTERING));
      int akt3 = s.app.advice().resistance(GearCheck.ELEMENTS[1]);
      s.gebiet("G1_town", 15, 1);
      int akt1 = s.app.advice().resistance(GearCheck.ELEMENTS[1]);
      return je(akt3 != akt1, akt3 == akt1, "in Akt 3 etwa " + akt3 + " %, zu Besuch in Akt 1 etwa " + akt1 + " %");
    });
    probe("E32", "Vermutet Vadem die Figur nur, steht das da, bevor „Trage ich“ etwas speichert.", () -> {
      var s = new Spiel();
      s.app.allowItems(true);
      s.login(); s.gebiet("G1_1", 1, 11); s.level("Talvi", "Ranger", 2); s.gebiet("G1_town", 1, 1); s.gebiet("G1_2", 2, 12); s.level("Talvi", "Ranger", 3);
      s.login(); s.gebiet("G1_1", 1, 21); s.level("Korben", "Warrior", 2); s.gebiet("G1_town", 1, 1); s.gebiet("G1_2", 2, 22); s.level("Korben", "Warrior", 7); s.gebiet("G1_town", 1, 1);
      s.login(); s.gebiet("G1_town", 1, 1);
      s.app.showItem(Copied.of(KAELTERING));
      boolean sagt = passt(s.alles(), "Bist du|gerade Korben|spielst du|unsicher|vermut|Andere Figur|falsche Figur");
      return je(!sagt, sagt, s.texte().stream().filter(t -> t.contains("Korben") || t.contains("Talvi")).toList() + ", Knopf: " + s.texte().stream().filter(t -> t.startsWith("Trage ich")).toList());
    });
  }

  // ---------- Path of Building ----------

  private static void einlesen() {
    probe("E16", "Ein älterer Code löscht nichts Neueres, oder die Vorschau nennt es vorher beim Namen.", () -> {
      var s = new Spiel();
      s.gebiet("G1_1", 1, 5);
      s.level("Talvi", "Ranger", 14);
      s.gebiet("G1_15", 15, 7);
      s.zeile(": Talvi has received +20 to maximum Life.");
      s.gebiet("G1_town", 15, 1);
      var candlemass = s.schritt("G1_15", t -> t.startsWith("Candlemass"));
      voraussetzung(s.app.progress().isDone(candlemass), "Candlemass laut Log erledigt");
      for (int i = 1; i <= 17; i++) s.zeile("Successfully allocated passive skill id: projectiles" + i + ", name: Projectile Damage");
      s.app.own().wear(GearCheck.Place.AMULET, new Item(AMULETT));
      s.app.guideWindow().showCharacter(Copied.of(code(xml(true, true))));
      String vorschau = s.alles();
      s.klick("Für Talvi übernehmen");
      boolean bonusWeg = !s.app.progress().isDone(candlemass);
      boolean amulettWeg = s.app.own().worn(GearCheck.Place.AMULET) == null;
      boolean gewarnt = passt(vorschau, "Candlemass|Leben") && passt(vorschau, "Amulett|Brood Locket");
      return je((bonusWeg || amulettWeg) && !gewarnt, !bonusWeg && !amulettWeg || gewarnt,
          "Bonus weg: " + bonusWeg + ", Amulett weg: " + amulettWeg + ", Punkte 17 zu " + s.app.progress().passives().size() + ", Vorschau nennt es: " + gewarnt);
    });
  }

  // ---------- Kampf ----------

  private static void kampf() {
    probe("E38-a", "Vadem erkennt jeden Satz, den Geonor im Nebel sagt, auch die aus dem dritten Gedicht.", () -> {
      var s = new Spiel();
      var fremd = new ArrayList<String>();
      for (String vers : new String[] {"The air grows colder...", "Your pulse quickens...", "You are hunted...", "Tortured under the moon...", "No tales were told..."}) if (!s.app.guide().isCue("Geonor, the Putrid Wolf: " + vers)) fremd.add(vers);
      return je(!fremd.isEmpty(), fremd.isEmpty(), fremd.isEmpty() ? "alle bekannt" : "unbekannt: " + fremd);
    });
    probe("E38-b", "Auch zu The King in the Mists und The Executioner gibt es Ansagen mit Bedeutung und Rat.", () -> {
      var s = new Spiel();
      var bosse = s.app.guide().sections().stream().filter(a -> a.act() >= 1 && a.act() <= 6).flatMap(a -> a.steps().stream()).filter(b -> !b.get("boss").isEmpty()).toList();
      long mit = bosse.stream().filter(b -> !b.cues().isEmpty()).count();
      var ohne = bosse.stream().filter(b -> b.cues().isEmpty()).map(Guide.Step::title).filter(List.of("The King in the Mists töten", "The Executioner töten")::contains).toList();
      return je(!ohne.isEmpty(), ohne.isEmpty(), mit + " von " + bosse.size() + " Schritten mit Boss-Hinweis haben Ansagen, ohne: " + ohne);
    });
    probe("E39", "Nach einem Tod bei einem freiwilligen Boss steht die Erklärung da, ohne dass man etwas aufklappt.", () -> {
      var s = bis("G1_12", 12);
      s.gebiet("G1_12", 11, 900);
      stirb(s, "The King in the Mists: Oblivion awaits!", "G1_12", 11);
      boolean gleich = s.steht("Oblivion awaits");
      if (!gleich) s.klick("The King in the Mists töten");
      voraussetzung(s.steht("Oblivion awaits"), "Erklärung überhaupt vorhanden");
      return je(!gleich, gleich, "ohne Klick zu sehen: " + gleich + ", nach dem Aufklappen: " + s.texte().stream().filter(t -> t.contains("Oblivion awaits")).toList());
    });
    probe("E14", "„Bereit“ steht nur da, wenn Waffe und Flaschen bekannt sind.", () -> {
      var s = new Spiel();
      s.gebiet("G1_1", 1, 5);
      s.level("Talvi", "Mercenary", 15);
      for (int i = 1; i <= 14; i++) s.zeile("Successfully allocated passive skill id: projectiles" + i + ", name: Projectile Damage");
      s.gebiet("G1_town", 15, 1);
      s.gebiet("G1_15", 15, 8);
      for (var b : s.app.route().bonuses()) if (b.section().act() == 1) s.app.remember("haken " + b.key());
      var own = s.app.own();
      own.wear(GearCheck.Place.HELMET, new Item(teil("Helmets", "Visored Helm", "Armour: 60")));
      own.wear(GearCheck.Place.BODY, new Item(teil("Body Armours", "Fur Plate", "Armour: 120")));
      own.wear(GearCheck.Place.GLOVES, new Item(teil("Gloves", "Ringmail Gauntlets", "Armour: 40")));
      own.wear(GearCheck.Place.BELT, new Item(teil("Belts", "Rawhide Belt", "")));
      own.wear(GearCheck.Place.RING, new Item(teil("Rings", "Iron Ring", "")));
      own.wear(GearCheck.Place.RING2, new Item(teil("Rings", "Iron Ring", "")));
      s.app.refresh();
      s.zeile("Count Geonor: Keep digging!");
      voraussetzung(s.app.advice().missing().contains(GearCheck.Place.WEAPON), "Waffe unbekannt");
      return je(s.steht("bist du bereit"), !s.steht("bereit"), s.texte().stream().filter(t -> t.contains("bereit") || t.contains("kennt Vadem")).toList() + ", unbekannt: " + s.app.advice().missing());
    });
    probe("E27-a", "Zweimal dieselbe bekannte Ansage vor dem Tod: Das steht so da.", () -> {
      var s = zweiTode();
      var zuletzt = s.texte().stream().filter(t -> t.contains("Ten thousand spears")).toList();
      voraussetzung(!zuletzt.isEmpty(), "Ansage wird nach dem Tod gezeigt");
      boolean sagt = zuletzt.stream().anyMatch(t -> passt(t, "beiden|zweimal|2-mal|wieder|jedes Mal|schon"));
      return je(!sagt, sagt, zuletzt);
    });
    probe("E27-b", "Der Hinweis auf die unbekannte Blitz-Resistenz bleibt nach dem zweiten Tod bei Jamanra stehen.", () -> {
      var s = zweiTode();
      boolean da = passt(s.alles(), "Resistenz gegen Blitz|Blitz-Resistenz");
      return je(!da, da, s.texte().stream().filter(t -> t.contains("Resistenz") || t.contains("Das hilft")).toList());
    });
    probe("E27-c", "Zweimal derselbe Angriff, angekündigt mit zwei verschiedenen Sätzen: Das steht so da.", () -> {
      var s = wolf();
      stirb(s, "Geonor, the Putrid Wolf: Requiem on high.", "G1_15", 15);
      stirb(s, "Geonor, the Putrid Wolf: Solstice of pain.", "G1_15", 15);
      var zuletzt = s.texte().stream().filter(t -> t.contains("Strahlen von oben") || t.contains("Solstice of pain")).toList();
      voraussetzung(!zuletzt.isEmpty(), "Ansage wird nach dem Tod gezeigt");
      boolean sagt = zuletzt.stream().anyMatch(t -> passt(t, "beiden|zweimal|2-mal|wieder|jedes Mal|schon|derselbe"));
      return je(!sagt, sagt, zuletzt);
    });
    probe("E27-d", "Nach einem Tod ohne Ansage gilt nicht der Satz vom Tod davor als „kurz vor deinem Tod“.", () -> {
      var s = bis("G1_13_2", 13);
      s.gebiet("G1_13_2", 13, 900);
      stirb(s, "The Executioner: Your time is up!", "G1_13_2", 13);
      voraussetzung(s.steht("Your time is up"), "Satz nach dem ersten Tod gezeigt");
      s.warte(120);
      s.zeile(": Talvi has been slain.");
      s.warte(6);
      s.gebiet("G1_13_2", 13, 900);
      var alt = s.texte().stream().filter(t -> t.contains("Your time is up")).toList();
      boolean falsch = alt.stream().anyMatch(t -> t.contains("Kurz vor deinem Tod"));
      return je(falsch, !falsch, "zweiter Tod, davor zwei Minuten kein Satz: " + alt);
    });
  }

  private static Spiel zweiTode() throws Exception {
    var s = bis("G2_12", 30);
    for (int i = 0; i < 2; i++) {
      s.gebiet("G2_12", 31, 900);
      s.zeile("Jamanra, the Abomination: Ten thousand spears!");
      s.warte(3);
      s.zeile(": Talvi has been slain.");
      s.warte(60);
    }
    voraussetzung(s.app.progress().deaths() == 2, "zwei Tode gezählt, gezählt sind " + s.app.progress().deaths());
    return s;
  }

  // ---------- Nachschlagen und Rückweg ----------

  private static int stelle(Spiel s) throws Exception {
    var feld = Board.class.getDeclaredField("scroll");
    feld.setAccessible(true);
    return feld.getInt(s.app.guideWindow().board());
  }

  private static void nachschlagen() {
    probe("E20-a", "Eine offene Handbuchseite überlebt den Wechsel ins nächste Gebiet.", () -> {
      var s = figur("Ranger", 14);
      s.gebiet("G1_town", 15, 1);
      s.app.guideWindow().show(GuideWindow.Tab.LOOKUP, "handbuch");
      s.klick("Währung");
      voraussetzung(s.steht("Macht aus weiß blau."), "Handbuchseite offen");
      s.gebiet("G1_2", 2, 6);
      return je(!s.steht("Macht aus weiß blau."), s.steht("Macht aus weiß blau."), "Seite noch offen: " + s.steht("Macht aus weiß blau."));
    });
    probe("E20-b", "„Zurück“ führt an die Lesestelle, an der man war.", () -> {
      var s = figur("Ranger", 14);
      // Ohne Kästen passt die Liste bei 100 % ganz ins Fenster. Mit größerer Schrift gibt es wieder etwas zu rollen.
      s.app.setScale(150);
      s.app.guideWindow().show(GuideWindow.Tab.LOOKUP, "akt 2");
      var b = s.app.guideWindow().board();
      b.dispatchEvent(new MouseWheelEvent(b, MouseWheelEvent.MOUSE_WHEEL, 0, 0, 50, 300, 0, false, MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, 12));
      int vorher = stelle(s);
      voraussetzung(vorher > 0, "Liste lässt sich rollen");
      s.klick("The Titan Grotto");
      s.klick("‹ Zurück");
      int nachher = stelle(s);
      return je(nachher != vorher, nachher == vorher, "vorher " + vorher + ", nachher " + nachher);
    });
    probe("E20-c", "Ein aufgeklappter Schritt bleibt offen, wenn man kurz nachschlägt.", () -> {
      var s = bis("G1_11", 12);
      s.gebiet("G1_11", 10, 900);
      s.klick("The Crowbell töten");
      voraussetzung(s.steht("Schwingtür"), "Schritt aufgeklappt");
      s.klick("Nachschlagen");
      s.klick("Jetzt");
      return je(!s.steht("Schwingtür"), s.steht("Schwingtür"), "noch offen: " + s.steht("Schwingtür"));
    });
    probe("E20-d", "Der letzte Vergleich lässt sich nach einem Gebietswechsel wieder öffnen.", () -> {
      var s = figur("Ranger", 20);
      s.app.showItem(Copied.of(ZWEIHAENDER));
      voraussetzung(s.steht("Gale Song"), "Vergleich offen");
      s.gebiet("G2_10_1", 17, 6);
      boolean gleich = s.steht("Gale Song");
      s.app.guideWindow().show(GuideWindow.Tab.HERO, "teile");
      boolean seite = s.steht("Gale Song") || passt(s.alles(), "Zuletzt gezeigt|Letzter Vergleich");
      return je(!gleich && !seite, gleich || seite, "noch offen: " + gleich + ", unter „Ausrüstung“ wieder zu finden: " + seite);
    });
    probe("E21", "Im Verzeichnis von A bis Z lässt sich ein Begriff öffnen, und „Zurück“ führt wieder an dieselbe Stelle.", () -> {
      var s = figur("Ranger", 14);
      String vorher = s.dran();
      s.klick("Nachschlagen");
      s.klick("Begriffe von A bis Z");
      var liste = s.app.guideWindow().board();
      liste.dispatchEvent(new MouseWheelEvent(liste, MouseWheelEvent.MOUSE_WHEEL, 0, 0, 50, 300, 0, false, MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, 4));
      int stelle = s.app.guideWindow().board().scroll();
      s.klick("Uncut Support Gem");
      boolean offen = s.steht("Daraus machst du mit Rechtsklick ein Support Gem");
      s.klick("‹ Zurück");
      boolean zurueck = s.steht("Begriffe von A bis Z") && s.app.guideWindow().board().scroll() == stelle && stelle > 0;
      s.klick("Jetzt");
      return je(!offen, offen && zurueck && s.dran().equals(vorher), "geöffnet: " + offen + ", zurück an Stelle " + stelle + ": " + zurueck + ", Schritt danach: " + s.dran());
    });
    probe("E24", "Es gibt Kartenskizzen für Akt 5 und 6.", () -> {
      var s = new Spiel();
      var gebiete = s.app.guide().sections().stream().filter(a -> a.act() >= 5 && a.act() <= 6 && !a.isTown()).map(Guide.Section::id).distinct().toList();
      long mit = gebiete.stream().filter(g -> !s.app.maps().of(g).isEmpty()).count();
      return je(mit == 0, mit == gebiete.size(), mit + " von " + gebiete.size());
    });
    probe("E28", "Ein späteres Gebiet im Nachschlagen ist als Vorschau zu erkennen.", () -> {
      var s = bis("G1_11", 12);
      s.gebiet("G1_11", 10, 900);
      s.app.guideWindow().show(GuideWindow.Tab.LOOKUP, "akt 3");
      s.klick("Utzaal");
      boolean sagt = passt(s.alles(), "Vorschau|noch nicht erreicht|Kommt später|so weit bist du");
      return je(!sagt, sagt, s.seite());
    });
  }

  // ---------- Log, Speicher, Unterlagen ----------

  private static void betrieb() {
    probe("E22-a", "Gesprochenes anderer Spieler landet nie im eigenen Verlauf, auch wenn sie wie ein Boss heißen.", () -> {
      var s = new Spiel();
      s.gebiet("G1_1", 1, 5);
      s.level("Talvi", "Mercenary", 10);
      s.zeile("Magnus: hat jemand einen Exalted fuer mich? schreib mir auf Discord");
      s.zeile("Viper: verkaufe Account");
      var da = s.verlauf().stream().filter(z -> z.contains("Discord") || z.contains("Account")).map(z -> z.substring(z.indexOf('\t') + 1)).toList();
      return je(!da.isEmpty(), da.isEmpty(), da);
    });
    probe("E22-b", "Namen fremder Spieler werden nicht dauerhaft gespeichert.", () -> {
      var s = new Spiel();
      s.gebiet("G1_1", 1, 5);
      s.level("Talvi", "Mercenary", 10);
      s.level("Unbekannte", "Witch", 23);
      s.zeile(": Unbekannte has been slain.");
      var da = s.verlauf().stream().filter(z -> z.contains("Unbekannte")).map(z -> z.substring(z.indexOf('\t') + 1)).toList();
      return je(!da.isEmpty(), da.isEmpty(), da);
    });
    probe("E23", "Wird das Log vorn gekürzt, zählt nichts doppelt.", () -> {
      var s = new Spiel();
      s.gebiet("G1_1", 1, 5);
      s.level("Talvi", "Mercenary", 10);
      s.gebiet("G1_town", 15, 1);
      s.gebiet("G1_11", 10, 9);
      s.zeile(": You have received 2 Passive Skill Points.");
      s.zeile(": Talvi has been slain.");
      int frei = s.app.progress().freePoints();
      int eintraege = s.verlauf().size();
      var zeilen = Files.readAllLines(s.log);
      Files.write(s.log, zeilen.subList(2, zeilen.size()));
      s.app.tick();
      int danach = s.app.progress().freePoints();
      return je(danach != frei, danach == frei, "freie Punkte " + frei + " zu " + danach + ", Einträge " + eintraege + " zu " + s.verlauf().size());
    });
    probe("E31", "Der Sprachhinweis kommt auch, wenn das Log mitten in der Kampagne beginnt.", () -> {
      var s = new Spiel();
      s.gebiet("G3_town", 33, 1);
      s.gebiet("G3_3", 34, 5);
      s.zeile(": Talvi (Jägerin) ist jetzt Stufe 36");
      s.gebiet("G3_2_1", 34, 6);
      s.gebiet("G3_5", 35, 7);
      s.gebiet("G3_6_1", 36, 8);
      return je(!s.steht("nicht auf Englisch"), s.steht("nicht auf Englisch"), s.texte().stream().skip(5).limit(6).toList());
    });
    probe("E35", "Eine falsch ausgewählte Logdatei führt zu einem Hinweis.", () -> {
      var datei = Files.createTempDirectory("falsch").resolve("brief.txt");
      Files.writeString(datei, "Liebe Oma,\nwie geht es dir?\n");
      var s = new Spiel(datei);
      boolean sagt = passt(s.alles(), "Logdatei|Client\\.txt|andere Datei");
      return je(!sagt, sagt, s.texte().getLast());
    });
    probe("E25-a", "GGG-PRUEFUNG.md nennt die Version, die geprüft wird.", () -> {
      String text = Files.readString(Path.of("GGG-PRUEFUNG.md"));
      boolean passt = text.contains("Version " + App.VERSION);
      return je(!passt, passt, text.lines().filter(z -> z.startsWith("Stand:")).findFirst().orElse(""));
    });
    probe("E25-b", "Website und Fehlervorlage nennen die heutigen Reiter.", () -> {
      var alt = new ArrayList<String>();
      for (String datei : new String[] {"website/de/hilfe.html", "website/de/handbuch.html", ".github/ISSUE_TEMPLATE/stimmt-nicht.yml"})
        if (Files.readString(Path.of(datei)).contains("„Mehr")) alt.add(datei);
      return je(!alt.isEmpty(), alt.isEmpty(), "nennt noch „Mehr“: " + alt);
    });
    probe("V09", "„Kann weg“ und „Questding“ stehen nirgends mehr, wo der Spieler sie liest.", () -> {
      var alt = new ArrayList<String>();
      for (String datei : new String[] {"website/de/texte.txt", "src/vadem/MapWindow.java"})
        for (String wort : new String[] {"Kann weg", "\"Questding\"", ": Questding"}) if (Files.readString(Path.of(datei)).contains(wort)) alt.add(datei + ": " + wort);
      return je(!alt.isEmpty(), alt.isEmpty(), alt);
    });
  }

  // ---------- Was heute funktioniert und bleiben muss ----------

  /**
   * Ein erfundener Weg durch Akt 1, so umständlich, wie Spieler wirklich gehen: Umwege, Tode, Rückwege und eine zweite Figur.
   * Zeilen mit + sind Ereignisse, die anderen Zeilen sind Gebiet, Level, Kennzahl und der Schritt, der dort groß stehen soll.
   * Beim zweiten Besuch im Lager nach Lachlann stand hier früher noch einmal die Abgabe des Rings. Seit der Prüfung von
   * 1.10.0 fragt Vadem dort nur noch danach (N20), und groß steht der Weg.
   */
  private static final String WEG_AKT_1 = """
      + login
      G1_1 1 411 | The Bloated Miller töten
      + level 2
      + Mortimer: Well done! Please come inside.
      G1_town 15 1 | Mit Renly reden, dann nach Clearfell
      G1_2 2 418 | Ausgang zu The Grelwood finden
      G1_3 3 425 | Ausgang zu The Grelwood finden
      + level 3
      + : Talvi has been slain.
      G1_3 3 425 | Ausgang zu The Grelwood finden
      G1_2 2 418 | Ausgang zu The Grelwood finden
      + level 4
      G1_town 15 1 | Ausgang zu The Grelwood finden
      G1_2 2 418 | Ausgang zu The Grelwood finden
      G1_4 4 432 | Eingang zu The Red Vale finden
      G1_5 5 439 | Drei Obelisks of Rust erledigen
      + level 5
      + The Rust King: Interloper!
      + : Talvi has been slain.
      G1_5 5 439 | The Rust King töten, dann in die Stadt
      + The Rust King: Interloper!
      G1_town 15 1 | Runen zu Renly bringen
      G1_4 4 432 | Drei Siegel am Tree of Souls zerstören
      + Una: Good. Now the others!
      + level 6
      G1_6 6 446 | Una rufen, damit sie die Wurzeln wegräumt
      + Una: The old magicks still thrive! The way is open. Please, hurry.
      G1_7 7 453 | Wegpunkt holen und mit Lachlann reden
      G1_9 9 460 | Asinia finden
      + level 8
      G1_7 7 453 | Gruft 1: Mausoleum of the Praetor
      G1_town 15 1 | Gruft 1: Mausoleum of the Praetor
      G1_7 7 453 | Gruft 1: Mausoleum of the Praetor
      G1_8 8 467 | Draven finden
      + level 9
      G1_7 7 453 | Memorial Gate öffnen
      + Lachlann the Lost: At last! It's open! Praise the First Ones!
      + Lachlann of Endless Lament: Together... at last...
      G1_town 15 1 | Una den Ring von Lachlann geben
      G1_7 7 453 | Weiter in die Hunting Grounds
      G1_11 10 474 | Ausgang zu Ogham Farmlands finden
      G1_12 11 481 | Ausgang zu Ogham Farmlands finden
      + level 11
      + The King in the Mists: We will meet again...
      G1_11 10 474 | Ausgang zu Ogham Farmlands finden
      + : You have received 2 Passive Skill Points.
      G1_13_1 12 488 | Eingang zu Ogham Village finden
      + level 12
      G1_13_2 13 495 | The Executioner töten
      G1_town 15 1 | The Executioner töten
      G1_13_2 13 495 | The Executioner töten
      + level 13
      + : Talvi has been slain.
      G1_13_2 13 495 | The Executioner töten
      G1_14 14 502 | Eingang zu Ogham Manor finden
      + login
      G1_1 1 509 | The Bloated Miller töten
      + login
      G1_14 14 502 | Eingang zu Ogham Manor finden
      G1_15 15 516 | Durch zwei Stockwerke nach unten
      + level 14
      + Count Geonor: You can rest when you're dead. Keep digging!
      + : Talvi has been slain.
      G1_15 15 516 | Count Geonor töten
      G1_town 15 1 | Count Geonor töten
      G1_13_1 12 523 | Count Geonor töten
      G1_town 15 1 | Count Geonor töten
      G1_15 15 516 | Count Geonor töten
      """;

  private static void schutz() {
    for (String[] g : BOSSGEBIETE) probe("S01-" + g[0], "Ist der Kampf abgehakt, kommt in der Stadt der Schritt danach.", () -> {
      var s = bis(g[0], 30);
      s.gebiet(g[0], 40, 900);
      for (int i = 0; i < 6 && s.app.route().next() != null && s.dranIn().equals(g[0]); i++) s.app.remember("haken " + s.app.route().next().key());
      s.app.refresh();
      s.gebiet(g[1], 40, 1);
      return schutz(s.dranIn().equals(g[1]), "groß: „" + s.dran() + "“");
    });
    probe("S02", "Meldet das Spiel den Sieg über Geonor, kommt in der Stadt die Abreise.", () -> {
      var s = geonor();
      s.zeile("The Hooded One: Allow me to clear your mind.");
      s.gebiet("G1_town", 15, 1);
      return schutz(s.dranIn().equals("G1_town"), "groß: „" + s.dran() + "“");
    });
    probe("S03", "Vor dem Sieg über Geonor schickt die Stadt nicht fort.", () -> {
      var s = geonor();
      s.gebiet("G1_town", 15, 1);
      return schutz(s.dran().startsWith("Count Geonor"), "groß: „" + s.dran() + "“");
    });
    probe("S20", "Vor dem Sieg über Tavakai schickt die Stadt nicht fort, danach geht es nach Oriath.", () -> {
      var s = bis("G4_11_2", 53);
      s.gebiet("G4_11_2", 53, 900);
      s.gebiet("G4_town", 46, 1);
      boolean wartet = s.dranIn().equals("G4_11_2");
      s.gebiet("G4_11_2", 53, 901);
      s.zeile("Tavakai: What... what have I done?");
      s.gebiet("G4_town", 46, 1);
      return schutz(wartet && s.dranIn().equals("G4_town"), "vorher wartet die Stadt: " + wartet + ", danach groß: „" + s.dran() + "“");
    });
    probe("S21", "Beide Grüfte nur betreten: Der Text nennt beide Schlüsselteile und unter „Mehr dazu“, bei wem eins fehlen kann.", () -> {
      var s = bis("G1_7", 8);
      s.gebiet("G1_7", 7, 700);
      s.gebiet("G1_8", 8, 701);
      s.gebiet("G1_7", 7, 700);
      s.gebiet("G1_9", 8, 702);
      s.gebiet("G1_7", 7, 700);
      boolean teile = s.steht("beiden Schlüsselteilen");
      s.klick("Mehr dazu");
      return schutz(teile && s.steht("Draven oder Asinia"), "groß: „" + s.dran() + "“, nennt beide Teile: " + teile);
    });
    probe("S04-V01", "Halber Import: Was der Code nicht enthält, bleibt.", () -> {
      var s = figur("Ranger", 14);
      s.app.guideWindow().showCharacter(Copied.of(code(xml(true, true))));
      s.klick("Für Talvi übernehmen");
      int punkte = s.app.progress().passives().size();
      s.app.guideWindow().showCharacter(Copied.of(code(xml(true, false))));
      boolean gewarnt = s.steht("bleiben");
      s.klick("Für Talvi übernehmen");
      boolean stiefel = s.app.own().worn(GearCheck.Place.BOOTS) != null;
      s.app.guideWindow().showCharacter(Copied.of(code(xml(false, true))));
      s.klick("Für Talvi übernehmen");
      return schutz(gewarnt && stiefel && punkte > 0 && s.app.progress().passives().size() == punkte, "gewarnt: " + gewarnt + ", Stiefel da: " + stiefel + ", Punkte " + punkte + " zu " + s.app.progress().passives().size());
    });
    probe("S05-V02", "Nach dem Wechsel auf den Zweihänder zählt der Schild nicht mehr, vorher ändert Ansehen nichts.", () -> {
      var s = figur("Warrior", 20);
      s.app.own().wear(GearCheck.Place.WEAPON, new Item(SCHWERT));
      s.app.own().wear(GearCheck.Place.OFFHAND, new Item(SCHILD));
      int vorher = s.app.advice().resistance(GearCheck.ELEMENTS[0]);
      s.app.showItem(Copied.of(ZWEIHAENDER));
      int angesehen = s.app.advice().resistance(GearCheck.ELEMENTS[0]);
      s.klick("Trage ich");
      int danach = s.app.advice().resistance(GearCheck.ELEMENTS[0]);
      return schutz(angesehen == vorher && danach == vorher - 18, "Feuer " + vorher + ", nach dem Ansehen " + angesehen + ", nach „Trage ich“ " + danach);
    });
    probe("S06-V02", "Mit Giant's Blood bleibt der Schild neben dem Zweihänder.", () -> {
      var s = figur("Warrior", 20);
      s.zeile("Successfully allocated passive skill id: passive_keystone_giants_blood, name: Giant's Blood");
      s.app.own().wear(GearCheck.Place.OFFHAND, new Item(SCHILD));
      s.app.own().wear(GearCheck.Place.WEAPON, new Item(ZWEIHAENDER));
      return schutz(s.app.own().worn(GearCheck.Place.OFFHAND) != null, "Schild da: " + (s.app.own().worn(GearCheck.Place.OFFHAND) != null));
    });
    probe("S07", "Schwert gegen Schwert: kein Wort über einen Schild, der bleibt.", () -> {
      var s = figur("Warrior", 20);
      s.app.own().wear(GearCheck.Place.WEAPON, new Item(SCHWERT));
      s.app.own().wear(GearCheck.Place.OFFHAND, new Item(SCHILD));
      s.app.showItem(Copied.of(SCHWERT2));
      return schutz(!passt(s.alles(), "Schild ab|verlierst|fällt (?:er|es) weg|beide Hände"), s.seite());
    });
    probe("S08-V04", "Ogham Village: erst The Executioner, dann Leitis bei ihm, dann The Manor Ramparts.", () -> {
      var s = new Spiel();
      s.gebiet("G1_1", 1, 3);
      s.level("Talvi", "Ranger", 13);
      s.gebiet("G1_13_1", 12, 4);
      s.gebiet("G1_13_2", 13, 5);
      var folge = new ArrayList<String>();
      for (int i = 0; i < 3; i++) {
        folge.add(s.dran() + " -> " + s.ring());
        s.klick("Erledigt");
      }
      return schutz(folge.equals(List.of("The Executioner töten -> [The Executioner]", "Hebel ziehen und Leitis befreien -> [The Executioner]", "Weiter zu The Manor Ramparts -> [The Manor Ramparts]")), folge);
    });
    probe("S09-V05", "Aufgeklappte Aufgabe, Kartenring und kleine Ansicht meinen dasselbe.", () -> {
      var s = bis("G1_13_1", 13);
      s.gebiet("G1_13_1", 12, 900);
      s.klick("Una's Lute holen");
      var ring = s.ring();
      s.klick("klein");
      return schutz(ring.equals(List.of("Una's Lute")) && s.klein().equals("Una's Lute holen"), "Ring " + ring + ", klein „" + s.klein() + "“");
    });
    probe("S10-V06", "Spätere Schritte zählen im Nachschlagen nicht als offen.", () -> {
      var s = new Spiel();
      s.gebiet("G1_1", 1, 3);
      s.gebiet("G1_town", 15, 1);
      s.gebiet("G1_2", 2, 4);
      s.app.guideWindow().show(GuideWindow.Tab.LOOKUP, "akt 1");
      String zeile = s.texte().stream().filter(t -> t.startsWith("Clearfell Encampment") && t.length() > 22).findFirst().orElse("");
      return schutz(zeile.contains("später") && !zeile.contains("offen"), zeile);
    });
    probe("S11-V07", "Immer nur eine Aufgabe ist aufgeklappt.", () -> {
      var s = bis("G1_11", 12);
      s.gebiet("G1_11", 10, 900);
      s.klick("The Crowbell töten");
      s.klick("Eingang zu Freythorn finden");
      return schutz(!s.steht("Schwingtür") && s.steht("Heuschrecken"), "erste offen: " + s.steht("Schwingtür") + ", zweite offen: " + s.steht("Heuschrecken"));
    });
    probe("S12-V08", "Überlange, halbe und abgebrochene Zeilen halten die nächste Meldung nicht auf.", () -> {
      var s = new Spiel();
      s.gebiet("G1_1", 1, 5);
      s.roh("2026/12/25 10:00:00 1 abc [INFO Client 1] " + "x".repeat(3_000_000) + "\r\n");
      for (int i = 0; i < 4; i++) s.app.tick();
      s.gebiet("G1_town", 15, 1);
      String a = s.app.progress().zone;
      s.roh("2026/12/25 10:00:01 1 abc [DEBUG Client 1] Generating level 2 ar");
      s.app.tick();
      String b = s.app.progress().zone;
      s.roh("ea \"G1_2\" with seed 7\r\n");
      s.app.tick();
      String c = s.app.progress().zone;
      s.roh("2026/12/25 10:00:02 1 abc [INFO Cli");
      s.app.tick();
      s.roh("2026/12/25 10:00:03 1 abc [DEBUG Client 1] Generating level 4 area \"G1_4\" with seed 8\r\n");
      s.app.tick();
      return schutz(a.equals("G1_town") && b.equals("G1_town") && c.equals("G1_2") && s.app.progress().zone.equals("G1_4"), List.of(a, b, c, s.app.progress().zone));
    });
    probe("S13-V08", "Client.txt entsteht erst nach dem Start.", () -> {
      var datei = Files.createTempDirectory("spaeter").resolve("Client.txt");
      var s = new Spiel(datei);
      Files.writeString(datei, "");
      s.gebiet("G1_2", 2, 4);
      for (int i = 0; i < 100; i++) s.app.tick();
      return schutz(s.app.progress().zone.equals("G1_2"), "Gebiet „" + s.app.progress().zone + "“");
    });
    probe("S14", "Eine fremde Vorlage mit Level 92 wird vor dem Übernehmen angezweifelt.", () -> {
      var s = figur("Ranger", 14);
      s.app.guideWindow().showCharacter(Copied.of(code(xml(true, true).replaceFirst("level=\"14\"", "level=\"92\""))));
      return schutz(s.steht("92") && s.steht("14"), s.seite());
    });
    probe("S15", "Ein späteres Gebiet nachzuschlagen ändert weder Schritt noch Ring.", () -> {
      var s = bis("G1_11", 12);
      s.gebiet("G1_11", 10, 900);
      String vorher = s.dran() + s.ring();
      s.app.guideWindow().show(GuideWindow.Tab.LOOKUP, "akt 3");
      s.klick("Utzaal");
      s.klick("Viper Napuatzi töten");
      return schutz((s.dran() + s.ring()).equals(vorher), s.dran() + " " + s.ring());
    });
    probe("S16", "Die Kurzfrage nach Beiras Wolfskopf lässt sich mit „Weiß ich nicht“ beantworten und erklärt dann, wo man nachsieht.", () -> {
      var s = bis("G1_town", 5);
      s.gebiet("G1_2", 2, 900);
      s.gebiet("G1_town", 15, 1);
      if (!s.steht("Weiß ich nicht")) s.klick("Offene Frage: 1 anzeigen");
      voraussetzung(s.steht("Weiß ich nicht"), "Frage nach dem Wolfskopf da, zu sehen ist " + s.texte());
      s.klick("Weiß ich nicht");
      return schutz(s.steht("Head of the Winter Wolf") && s.steht("Später"), s.texte().stream().filter(t -> t.contains("Nachsehen")).toList());
    });
    probe("S17", "„Unidentified“ ohne Stufe wird erkannt.", () -> {
      var s = figur("Ranger", 40);
      s.app.showItem(Copied.of(UNBEKANNT_ALT));
      return schutz(s.steht("noch nicht identifiziert"), s.seite());
    });
    probe("S18", "Nach einem Tod erklärt Vadem die bekannte Ansage und sagt nur „kurz vor deinem Tod“.", () -> {
      var s = zweiTode();
      return schutz(s.steht("Kurz vor deinem Tod") || s.steht("Vor deinen letzten"), s.texte().stream().filter(t -> t.contains("Ten thousand spears")).toList());
    });
    probe("S22", "„Verwerfen“ in der Vorschau eines Codes ändert nichts.", () -> {
      var s = figur("Ranger", 14);
      s.app.own().wear(GearCheck.Place.AMULET, new Item(AMULETT));
      s.zeile("Successfully allocated passive skill id: projectiles1, name: Projectile Damage");
      s.app.guideWindow().showCharacter(Copied.of(code(xml(true, true))));
      s.klick("Verwerfen");
      boolean gleich = s.app.progress().passives().size() == 1 && s.app.own().worn(GearCheck.Place.AMULET) != null && s.app.own().worn(GearCheck.Place.BOOTS) == null;
      return schutz(gleich, "Punkte " + s.app.progress().passives().size() + ", Amulett da: " + (s.app.own().worn(GearCheck.Place.AMULET) != null));
    });
    probe("S23", "Ein Tod ohne Ansage behauptet keine Ursache.", () -> {
      var s = bis("G2_12", 30);
      s.gebiet("G2_12", 31, 900);
      s.zeile(": Talvi has been slain.");
      return schutz(s.app.progress().deaths() == 1 && !s.steht("vor deinem Tod"), "Tode " + s.app.progress().deaths() + ", „vor deinem Tod“ steht da: " + s.steht("vor deinem Tod"));
    });
    probe("S24", "Nach dem gemeldeten Sieg sind Ansage und „Das hilft“ weg.", () -> {
      var s = geonor();
      String angriff = s.schritt("G1_15", "Count Geonor töten"::equals).cues().stream().filter(c -> c.isIn("Easy prey!")).findFirst().orElseThrow().name();
      for (int i = 0; i < 2; i++) {
        s.zeile("Count Geonor: Easy prey!");
        s.zeile(": Talvi has been slain.");
        s.warte(60);
      }
      voraussetzung(s.steht("Das hilft") && s.steht(angriff), "vorher ist die Hilfe da, zu sehen ist " + s.texte());
      s.zeile("The Hooded One: Allow me to clear your mind.");
      s.gebiet("G1_town", 15, 1);
      return schutz(!s.steht("Das hilft") && !s.steht(angriff), "groß: „" + s.dran() + "“");
    });
    probe("S25", "Nach zwei verschiedenen Ansagen erklärt Vadem die letzte und behauptet keine Wiederholung.", () -> {
      var s = bis("G2_12", 30);
      s.gebiet("G2_12", 31, 900);
      s.zeile("Jamanra, the Abomination: Ten thousand spears!");
      s.zeile(": Talvi has been slain.");
      s.warte(60);
      s.zeile("Jamanra, the Abomination: You will be forgotten!");
      s.zeile(": Talvi has been slain.");
      var zuletzt = s.texte().stream().filter(t -> t.startsWith("Zuletzt")).toList();
      return schutz(zuletzt.size() == 1 && !zuletzt.getFirst().contains("Ten thousand spears") && !passt(zuletzt.getFirst(), "beiden|zweimal|2-mal"), zuletzt);
    });
    probe("S28", "Nach dem Wiederbeleben steht der Rat zum letzten Tod noch da, und eine geöffnete Erklärung bleibt offen.", () -> {
      var s = wolf();
      s.zeile("Geonor, the Putrid Wolf: Requiem on high.");
      s.warte(4);
      s.zeile(": Talvi has been slain.");
      s.klick("Mehr dazu");
      voraussetzung(s.steht("Er kündigt viele Angriffe"), "Erklärung offen");
      s.warte(6);
      s.gebiet("G1_15", 15, 900);
      boolean rat = s.steht("Strahlen von oben"), offen = s.steht("Er kündigt viele Angriffe");
      return schutz(rat && offen, "Rat da: " + rat + ", Erklärung noch offen: " + offen);
    });
    probe("S29", "Zeilen, wie sie im echten Log stehen: Punkte, Gembloom Skull, neue Figur und Rückkehr zur alten.", () -> {
      var s = new Spiel();
      s.login();
      s.gebiet("G1_1", 1, 5);
      s.level("Talvi", "Ranger", 2);
      for (String g : new String[] {"G1_town", "G1_2", "G1_4", "G1_6", "G1_7", "G1_11"}) s.gebiet(g, 10, g.endsWith("_town") ? 1 : 100 + g.hashCode() % 50);
      s.zeile(": You have received 2 Passive Skill Points.");
      s.zeile(": You have received 2 Weapon Set Passive Skill Points.");
      s.gebiet("G1_12", 11, 7);
      s.zeile("The King in the Mists: We will meet again...");
      s.gebiet("G1_town", 15, 1);
      s.zeile("Achivement stored: FRGemSkull1");
      s.level("Talvi", "Ranger", 14);
      for (int i = 1; i <= 10; i++) s.zeile("Successfully allocated passive skill id: strength" + i + ", name: Attribute");
      s.gebiet("G1_15", 15, 2617);
      s.login();
      s.gebiet("G1_1", 1, 31);
      s.zeile(": Neuling has been slain.");
      s.login();
      s.gebiet("G1_15", 15, 2617);
      var p = s.app.progress();
      boolean crowbell = p.isDone(s.schritt("G1_11", t -> t.contains("Crowbell"))), skull = p.isDone(s.schritt("G1_12", t -> t.contains("Gembloom Skull")));
      return schutz(crowbell && skull && p.freePoints() == 5 && s.app.hero().name().equals("Talvi") && p.deaths() == 0,
          "Crowbell " + crowbell + ", Gembloom Skull " + skull + ", freie Punkte " + p.freePoints() + ", Figur " + s.app.hero().name() + ", Tode " + p.deaths());
    });
    probe("S30", "Azarian wirklich besiegt, dann spricht die Göttin: Alle Schritte in Buried Shrines sind fertig.", () -> {
      var s = bis("G2_4_3", 23);
      s.gebiet("G2_4_3", 23, 900);
      s.zeile("Azarian, the Forsaken Son: You left a child to die. He holds a new loyalty now.");
      s.warte(50);
      s.zeile("Azarian, the Forsaken Son: She didn't... want me...");
      s.warte(30);
      s.zeile("The Water Goddess: At last... death... Thank you...");
      var offen = s.app.guide().sections().stream().filter(a -> a.id().equals("G2_4_3")).flatMap(a -> a.steps().stream()).filter(b -> b.isStory() && s.app.progress().isOpen(b)).map(Guide.Step::title).toList();
      return schutz(offen.isEmpty(), "offen: " + offen);
    });
    probe("S31", "Ein Weg durch Akt 1 mit Umwegen, Toden und einer zweiten Figur: An jeder Station steht groß der Schritt, der als Nächstes kommt.", () -> {
      var s = new Spiel();
      var falsch = new ArrayList<String>();
      int stationen = 0;
      for (String z : WEG_AKT_1.lines().toList()) {
        s.warte(40);
        if (z.equals("+ login")) s.login();
        else if (z.startsWith("+ level ")) s.level("Talvi", "Ranger", Integer.parseInt(z.substring(8)));
        else if (z.startsWith("+ ")) s.zeile(z.substring(2));
        else {
          String[] teile = z.split(" [|] ");
          String[] ort = teile[0].split(" ");
          s.gebiet(ort[0], Integer.parseInt(ort[1]), Integer.parseInt(ort[2]));
          stationen++;
          if (!s.dran().equals(teile[1])) falsch.add(ort[0] + " zeigt „" + s.dran() + "“ statt „" + teile[1] + "“");
        }
      }
      return schutz(falsch.isEmpty() && stationen == 40, falsch.isEmpty() ? stationen + " Stationen, alle richtig" : falsch);
    });
    probe("S26", "In der Stadt fragt Vadem nie nach einem Kampf, dessen Gebiet noch nicht betreten wurde.", () -> {
      var falsch = new ArrayList<String>();
      for (String[] g : BOSSGEBIETE) {
        var s = bis(g[0], 30);
        s.gebiet(g[1], 40, 1);
        falsch.addAll(fragenNach(s, g[0]));
      }
      return schutz(falsch.isEmpty(), falsch.isEmpty() ? "keine Frage vor der Zeit, " + BOSSGEBIETE.length + " Gebiete geprüft" : falsch);
    });
    probe("S27", "Wer in der Hauptquest schon weiter war, wird nach dem alten Kampf nicht mehr gefragt.", () -> {
      var falsch = new ArrayList<String>();
      for (String[] g : BOSSGEBIETE) {
        var s = bis(g[0], 30);
        s.gebiet(g[0], 40, 900);
        s.gebiet(g[1], 40, 1);
        var kampf = letzter(s, g[0]).section();
        var weiter = s.app.guide().sections().stream().filter(a -> a.index() > kampf.index() && !a.isTown() && a.hasStory() && !Progress.isSide(a) && (kampf.get("gruppe").isEmpty() || !a.get("gruppe").equals(kampf.get("gruppe")))).findFirst().orElseThrow();
        s.gebiet(weiter.id(), 41, 901);
        s.gebiet(g[1], 40, 1);
        falsch.addAll(fragenNach(s, g[0]));
      }
      return schutz(falsch.isEmpty(), falsch.isEmpty() ? "keine Frage danach, " + BOSSGEBIETE.length + " Gebiete geprüft" : falsch);
    });
    probe("S32", "Meldet das Spiel den Sieg von selbst, wie bei Geonor, fragt Vadem nicht auch noch danach.", () -> {
      var s = wolf();
      s.warte(300);
      s.zeile(": Talvi has been slain.");
      s.gebiet("G1_town", 15, 1);
      var fragen = fragenNach(s, "G1_15");
      return schutz(fragen.isEmpty() && s.dran().startsWith("Count Geonor"), fragen.isEmpty() ? "keine Frage, groß steht „" + s.dran() + "“" : fragen);
    });
    probe("S33", "Wer nur kurz in ein Bossgebiet hineinsieht, ohne Kampf, wird in der Stadt nicht nach dem Sieg gefragt.", () -> {
      var falsch = new ArrayList<String>();
      for (String[] g : BOSSGEBIETE) {
        var s = bis(g[0], 30);
        s.gebiet(g[0], 40, 900);
        s.warte(28);
        s.gebiet(g[1], 40, 1);
        falsch.addAll(fragenNach(s, g[0]));
      }
      return schutz(falsch.isEmpty(), falsch.isEmpty() ? "keine Frage, " + BOSSGEBIETE.length + " Gebiete geprüft" : falsch);
    });
    probe("S19", "Alle drei Inseln besucht und die Bosse abgehakt: Dann geht es mit drei Waffenteilen zum Hooded One.", () -> {
      var s = bis("G4_3_1", 46);
      s.gebiet("G4_town", 46, 1);
      for (String g : new String[] {"G4_3_1", "G4_3_2", "G4_5_1", "G4_5_2", "G4_7"}) {
        s.gebiet(g, 47, 910 + g.hashCode() % 50);
        for (int i = 0; i < 6 && s.app.route().next() != null && s.dranIn().equals(g); i++) s.app.remember("haken " + s.app.route().next().key());
        s.app.refresh();
      }
      s.gebiet("G4_town", 46, 1);
      return schutz(s.dran().contains("drei Waffenteilen"), "groß: „" + s.dran() + "“");
    });
  }
}
