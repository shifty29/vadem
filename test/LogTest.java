package vadem;

import java.awt.EventQueue;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Die Logdatei: Was andere Spieler sagen, bleibt draußen, gekürzt zählt nichts doppelt, und eine falsche Datei oder Sprache fällt auf. */
public class LogTest {
  private static Path folder;
  private static int rigs;

  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    Files.createDirectories(Shots.OUT);
    folder = Files.createTempDirectory("logdatei");
    EventQueue.invokeAndWait(() -> {
      try {
        chat();
        cleaned();
        twice();
        shortened();
        language();
        wrongFile();
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });
    System.out.println("Alles stimmt");
    System.exit(0);
  }

  private static void same(Object wanted, Object found, String what) {
    Checks.check(wanted.equals(found), what + ": " + found);
  }

  private static Rig rig() throws Exception {
    String name = "rig" + ++rigs;
    return start(folder.resolve(name), folder.resolve(name + ".txt"));
  }

  private static Rig start(Path data, Path log) throws Exception {
    var rig = new Rig(data, log, true);
    rig.app.allowUpdates(false);
    return rig;
  }

  private static String journal(Rig rig) throws Exception {
    return Files.readString(rig.data.resolve("verlauf.txt"));
  }

  private static void chat() throws Exception {
    System.out.println("-- Gesprochenes anderer Spieler");
    var rig = rig();
    rig.zone("G1_1", 1, 5);
    rig.rise("Talvi", "Ranger", 2, 10);
    rig.line("Magnus: hat jemand einen Exalted fuer mich?");
    rig.line("Viper: verkaufe alles");
    rig.line("Tavakai, der Zweite: wer hilft mir?");
    rig.line("Kundin: Allow me to clear your mind. haha");
    Checks.check(!journal(rig).contains("Exalted") && !journal(rig).contains("verkaufe") && !journal(rig).contains("hilft"), "Wer nur wie ein Boss heißt, wird nicht gemerkt");
    Checks.check(!journal(rig).contains("Kundin") && !journal(rig).contains("haha"), "Von einem unbekannten Sprecher bleibt nichts, auch wenn er einen Satz des Spiels schreibt");
    rig.line(": Freundin has joined the area.");
    rig.line("Freundin: We will meet again");
    rig.line("Talvi: Utopia demands...");
    Checks.check(!journal(rig).contains("We will meet again") && !journal(rig).contains("Utopia"), "Spieler, die Vadem kennt, zählen gar nicht, auch man selbst nicht");
    rig.zone("G3_14", 43, 8);
    rig.line("Viper Napuatzi: Kneel!");
    Checks.check(journal(rig).contains("Viper Napuatzi: Kneel!"), "Im eigenen Gebiet zählt der Satz des Bosses");
    rig.zone("G1_15", 15, 9);
    rig.line("The Hooded One: Allow me to clear your mind.");
    Checks.check(journal(rig).contains("The Hooded One: Allow me to clear your mind."), "Bekannte Personen bleiben, wie sie sind");
  }

  private static void cleaned() throws Exception {
    System.out.println("-- Ein Verlauf aus einer älteren Version");
    var data = folder.resolve("alt");
    Files.createDirectories(data);
    var lines = List.of("Generating level 1 area \"G1_1\" with seed 5", ": Talvi (Ranger) is now level 2", ": Talvi (Ranger) is now level 3", ": Unbekannte (Witch) is now level 23", "Magnus: schreib mir",
        "Generating level 15 area \"G1_town\" with seed 1", "Generating level 10 area \"G1_11\" with seed 9", ": You have received 2 Passive Skill Points.", "Nachbar: Desolation is so bad", ": Unbekannte has been slain.",
        "Generating level 11 area \"G1_12\" with seed 9", "The King in the Mists: We will meet again...", "Kundin: We will meet again...", "Generating level 45 area \"G4_8b\" with seed 9", "?: Utopia demands...");
    var old = new ArrayList<String>();
    for (int i = 0; i < lines.size(); i++) old.add("2026/12/20 18:%02d:00\t%s".formatted(i, lines.get(i)));
    Files.write(data.resolve("verlauf.txt"), old);
    Files.write(data.resolve("einstellungen.txt"), List.of("einverstanden=ja"));
    var rig = start(data, folder.resolve("alt.txt"));
    var progress = rig.app.progress();
    same(4, progress.freePoints(), "Punkte zählen weiter");
    Checks.check(rig.app.guide().pages("G1_12").stream().filter(s -> s.title().equals("The King in the Mists töten")).allMatch(progress::isDone), "Der Sieg zählt weiter");
    Checks.check(rig.app.guide().pages("G4_8b").stream().filter(s -> s.title().equals("Torvian, Hand of the Saviour töten")).allMatch(progress::isDone), "Auch ein Satz, der bis 1.14 ohne Namen gespeichert wurde");
    for (String gone : List.of("Unbekannte", "Magnus", "Nachbar", "Kundin", "Desolation")) Checks.check(!journal(rig).contains(gone), "Nicht mehr im Verlauf: " + gone);
    Checks.check(journal(rig).contains("The King in the Mists: We will meet again..."), "Der Satz des Bosses bleibt");
    String now = journal(rig);
    var copy = folder.resolve("alt2");
    Files.createDirectories(copy);
    for (String file : List.of("verlauf.txt", "einstellungen.txt")) Files.copy(data.resolve(file), copy.resolve(file));
    Checks.check(now.equals(journal(start(copy, folder.resolve("alt3.txt")))), "Beim nächsten Start ändert sich nichts mehr");
  }

  /** Dieselben Zeilen stehen noch im Log und schon im alten Verlauf, dort mit dem Namen dahinter. */
  private static void twice() throws Exception {
    System.out.println("-- Verlauf und Log überschneiden sich");
    var data = folder.resolve("beides");
    Files.createDirectories(data);
    var lines = List.of("Generating level 1 area \"G1_1\" with seed 5", ": Talvi (Ranger) is now level 2", "Generating level 10 area \"G1_11\" with seed 9", ": You have received 2 Passive Skill Points.", "Mortimer: Well done! Please come inside.");
    var saved = new ArrayList<String>();
    var log = new ArrayList<String>();
    for (int i = 0; i < lines.size(); i++) {
      saved.add("2026/12/20 18:%02d:00\t%s".formatted(i, lines.get(i)));
      log.add("2026/12/20 18:%02d:00 1 abc [INFO Client 1] %s".formatted(i, lines.get(i)));
    }
    Files.write(data.resolve("verlauf.txt"), saved);
    Files.write(data.resolve("einstellungen.txt"), List.of("einverstanden=ja"));
    Files.write(folder.resolve("beides.txt"), log);
    var rig = start(data, folder.resolve("beides.txt"));
    var kept = journal(rig).lines().toList();
    Checks.check(kept.size() == kept.stream().distinct().count() && kept.stream().filter(l -> l.contains("Please come inside")).count() == 1, "Keine Zeile steht doppelt im Verlauf " + kept.size());
    same(3, rig.app.progress().freePoints(), "Punkte zählen einmal");
  }

  private static void shortened() throws Exception {
    System.out.println("-- Die Datei wird kürzer");
    var rig = rig();
    rig.zone("G1_1", 1, 5);
    rig.rise("Talvi", "Ranger", 2, 10);
    rig.zone("G1_11", 10, 9);
    rig.line(": You have received 2 Passive Skill Points.");
    rig.pass(5);
    rig.line("The Crowbell: Hngh!");
    rig.line(": Talvi has been slain.");
    int free = rig.app.progress().freePoints();
    int deaths = rig.app.progress().deaths();
    String before = journal(rig);
    for (int cut : new int[] {2, 5}) {
      var lines = Files.readAllLines(rig.log);
      Files.write(rig.log, lines.subList(cut, lines.size()));
      rig.app.tick();
      same(List.of(free, deaths), List.of(rig.app.progress().freePoints(), rig.app.progress().deaths()), "Vorn " + cut + " Zeilen weg, Punkte und Tode bleiben");
      Checks.check(before.equals(journal(rig)), "Der Verlauf auch");
    }
    rig.pass(5);
    rig.line(": You have received 2 Passive Skill Points.");
    same(free + 2, rig.app.progress().freePoints(), "Neues danach zählt");
    Files.writeString(rig.log, "");
    rig.app.tick();
    rig.pass(5);
    rig.zone("G1_13_1", 12, 44);
    same("G1_13_1", rig.app.progress().zone, "Ein geleertes Log geht einfach weiter");
    Files.delete(rig.log);
    Files.writeString(rig.log, "");
    rig.pass(5);
    rig.line(": You have received 2 Passive Skill Points.");
    same(free + 4, rig.app.progress().freePoints(), "Ein neu angelegtes auch");
  }

  private static void language() throws Exception {
    System.out.println("-- Sprache des Spiels");
    var german = rig();
    german.zone("G3_town", 33, 1);
    german.zone("G3_3", 34, 5);
    german.has(false, "Dein Spiel läuft nicht auf Englisch.");
    german.line(": Talvi (Jägerin) ist jetzt Stufe 36");
    german.has(true, "Dein Spiel läuft nicht auf Englisch.");
    Checks.check(!journal(german).contains("Talvi"), "Die fremde Meldung wird nicht gemerkt");
    german.line(": Talvi (Ranger) is now level 37");
    german.has(false, "Dein Spiel läuft nicht auf Englisch.");
    german.line(": Talvi (Jägerin) ist jetzt Stufe 38");
    german.has(true, "Dein Spiel läuft nicht auf Englisch.");
    // So klingt es in anderen Sprachen. Erfundene Namen, der Satzbau stammt aus offenen Projekten für Path of Exile 1.
    for (String line : List.of(": Talvi (Chasseuse) a atteint le niveau 36", ": Talvi (Cazadora) es ahora nivel 36", ": Talvi (Caçadora) chegou no nível 36", ": Talvi (Охотница) достигает 36 уровня", ": Talvi（ハントレス）は現在レベル36です")) {
      var other = rig();
      other.zone("G3_town", 33, 1);
      other.line(line);
      other.has(true, "Dein Spiel läuft nicht auf Englisch.");
      Checks.check(other.app.hero().level() == 0, "Kein Level aus einer Sprache, die Vadem nicht liest");
    }
    // Deutsch versteht Vadem zum Teil: Level, Klasse und Tod ja, Quests und Bosse nicht. Darauf weist es hin.
    var known = rig();
    known.zone("G1_2", 2, 1);
    known.line(": Talvi (Söldner) hat Stufe 3 erreicht.");
    Checks.check(known.app.hero().level() == 3 && known.app.hero().type().equals("Mercenary") && known.app.hero().name().equals("Talvi"), "Level, Klasse und Name aus dem deutschen Spiel");
    known.has(true, "Dein Spiel läuft nicht auf Englisch.");
    known.line(": Talvi wurde getötet.");
    known.line(": Mira wurde getötet.");
    Checks.check(known.app.progress().deaths() == 1, "Der eigene Tod zählt, der von anderen nicht");
    known.line("Mira: Talvi (Hexe) hat Stufe 9 erreicht.");
    known.line("#Mira: : Talvi (Hexe) hat Stufe 9 erreicht.");
    Checks.check(known.app.hero().level() == 3, "Im Gespräch steht der Satz nicht am Anfang und zählt nicht");
    Checks.check(journal(known).contains("is now level 3"), "Gemerkt wird der englische Wortlaut");
    var plain = rig();
    plain.zone("G3_town", 33, 1);
    for (String line : List.of(": Talvi (Huntress) is now level 36", ": Mira has joined the area.", ": Talvi has been slain.", ": 3 Death Crystals remaining")) plain.line(line);
    plain.has(false, "Dein Spiel läuft nicht auf Englisch.");
    var zones = List.of("G3_1", "G3_3", "G3_2_1", "G3_5", "G3_6_1", "G3_6_2", "G3_7");
    var silent = rig();
    for (int i = 0; i < 5; i++) silent.zone(zones.get(i), 35, 10 + i);
    silent.has(false, "Dein Level stand noch nicht im Log.");
    silent.zone(zones.get(5), 35, 15);
    silent.has(true, "Dein Level stand noch nicht im Log.");
    silent.has(false, "nicht auf Englisch");
    var english = rig();
    english.zone(zones.get(0), 35, 10);
    english.line(": Freundin has joined the area.");
    for (int i = 1; i < zones.size(); i++) english.zone(zones.get(i), 35, 10 + i);
    english.has(false, "Dein Spiel läuft nicht auf Englisch.");
    english.has(false, "Dein Level stand noch nicht im Log.");
  }

  private static void wrongFile() throws Exception {
    System.out.println("-- Die falsche Datei");
    var letter = folder.resolve("brief.txt");
    Files.writeString(letter, "Liebe Oma,\nwie geht es dir?\n");
    var rig = start(folder.resolve("falsch1"), letter);
    rig.has(true, "In der ausgewählten Datei „brief.txt“ steht nichts von Path of Exile 2.");
    rig.has(true, "Andere Datei auswählen");
    rig.has(false, "Starte Path of Exile 2");
    Shots.save(Shots.shot(rig.app, false), "log-falsch");
    var first = folder.resolve("Client.txt");
    Files.writeString(first, "2026/12/20 18:00:00 123 abc [INFO Client 1] [STARTUP] Game Start\n2026/12/20 18:01:00 124 abc [DEBUG Client 1] Generating level 1 area \"1_1_1\" with seed 5\n2026/12/20 18:02:00 125 abc [INFO Client 1] : Talvi (Ranger) is now level 2\n");
    rig = start(folder.resolve("falsch2"), first);
    rig.has(true, "Die ausgewählte Datei „Client.txt“ gehört zu Path of Exile 1.");
    same("", rig.app.progress().zone, "Kein Gebiet aus dem ersten Teil");
    var empty = rig();
    empty.has(true, "Starte Path of Exile 2 und lade deinen Charakter.");
    empty.has(false, "Andere Datei auswählen");
    empty.line("[STARTUP] Game Start");
    empty.has(true, "Starte Path of Exile 2 und lade deinen Charakter.");
    empty.has(false, "Andere Datei auswählen");
    empty.zone("G1_1", 1, 5);
    empty.has(true, "Hauptweg");
  }
}
