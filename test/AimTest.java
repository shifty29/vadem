package vadem;

import java.awt.EventQueue;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.zip.DeflaterOutputStream;

/**
 * Ein eigenes Ziel verfolgen, Teile prüfen, einlesen und nachfragen, so wie es ein Spieler in Akt 1 erlebt. Mit „zeigen“ dahinter steht zu
 * jeder Station der wirklich angezeigte Text beider Ansichten da.
 */
public final class AimTest {
  static final String CROWBELL = "G1_11/The Crowbell töten";
  static final String SKULL = "G1_12/Gembloom Skull benutzen";
  static final String FIND = "G1_13_1/Una's Lute holen";
  static final String LUTE = "G1_town/Una die Laute geben";
  static final String BENCH = "G1_town/Reforging Hammer zu Varric bringen";
  static final String FINN = "G1_town/Belohnung bei Finn holen";
  static final String GEM = "G1_town/Spirit Gem einsetzen";
  static final String RING = "G1_town/Una den Ring von Lachlann geben";
  private static final String BUILD = """
      {"name": "Probe", "ascendancy": "Mercenary1", "skills": [
        {"id": "Metadata/Items/Gem/SkillGemFragmentationRounds", "level_interval": [1, 100]},
        {"id": "Metadata/Items/Gems/SkillGemHeraldOfAsh", "level_interval": [10, 100]}]}
      """;
  private static final List<String> SIGNS = List.of("karte", "platz", "regler", "klein", "gross", "zu", "");
  private static boolean shows;

  public static void main(String[] args) throws Exception {
    shows = args.length > 0;
    Files.createDirectories(Shots.OUT);
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    EventQueue.invokeAndWait(() -> {
      try {
        crowbell();
        withoutAim();
        seen();
        lute();
        unclearDetour();
        twoBooks();
        stays();
        previews();
        herald();
        pieces();
        people();
        league();
        evening();
        places();
        everyAct();
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });
    System.exit(0);
  }

  // ---------- Handwerk ----------

  /** Eine Figur beim ersten Betreten der Hunting Grounds, der Weg bis dahin wie in einem echten Lauf. */
  private static Rig upTo(String name, int level) throws Exception {
    return upTo(name, level, Files.createTempDirectory("ziel"));
  }

  private static Rig upTo(String name, int level, Path data) throws Exception {
    var rig = new Rig(data, Files.createTempDirectory("log").resolve("Client.txt"), true);
    rig.app.allowUpdates(false);
    walk(rig, name, level, 5);
    return rig;
  }

  private static void walk(Rig rig, String name, int level, int seed) throws Exception {
    rig.zone("G1_1", 1, seed);
    rig.zone("G1_town", 1, 1);
    rig.rise(name, "Mercenary", 2, level);
    for (String zone : List.of("G1_2", "G1_4", "G1_5")) rig.zone(zone, 4, seed + 1);
    rig.line("The Rust King: More iron!");
    rig.zone("G1_town", 1, 1);
    rig.zone("G1_4", 4, seed + 1);
    rig.line("Una: Good. Now the others!");
    rig.zone("G1_6", 6, seed + 2);
    rig.line("Una: The old magicks still thrive!");
    for (String zone : List.of("G1_7", "G1_8", "G1_7", "G1_9", "G1_7")) rig.zone(zone, 7, seed + 3);
    rig.line("Count Lachlann: At last! It's open!");
    rig.line("Lachlann, the Lost: Together... at last...");
    rig.zone("G1_11", 10, seed + 4);
  }

  private static Rig again(Rig rig) throws Exception {
    var to = Files.createTempDirectory("ziel");
    for (String file : List.of("verlauf.txt", "einstellungen.txt")) if (Files.exists(rig.data.resolve(file))) Files.copy(rig.data.resolve(file), to.resolve(file));
    return new Rig(to, rig.log, true);
  }

  /** Beim Neustart sortiert Vadem eigene Einträge nach der Uhrzeit ein, auf die Sekunde genau. Im Test darf deshalb nicht alles in derselben liegen. */
  private static void nextSecond() throws Exception {
    Thread.sleep(1100);
  }

  private static List<String> read(Rig rig) {
    return rig.texts().stream().filter(t -> !SIGNS.contains(t)).toList();
  }

  private static List<String> small(Rig rig) {
    rig.click("klein");
    var out = read(rig);
    rig.click("gross");
    return out;
  }

  private static void show(Rig rig, String where) {
    rig.app.refresh();
    if (!shows) return;
    System.out.println("\n## " + where + "\nGROSS\n    " + String.join("\n    ", read(rig)) + "\nKLEIN\n    " + String.join("\n    ", small(rig)));
  }

  /** Überschrift und Titel in der großen Ansicht, dazu alle Zeilen der kleinen. */
  private static void station(Rig rig, String where, String heading, String title, String... small) {
    rig.app.refresh();
    var big = read(rig);
    // Den Namen des Ziels nennt die Überschrift nur, wenn ihn der Titel nicht schon nennt. Dahinter steht der Gewinn.
    if (heading.startsWith("Dein Ziel")) {
      String name = heading.substring("Dein Ziel: ".length());
      heading = big.stream().filter(t -> t.startsWith("Dein Ziel")).findFirst().orElse(heading);
      Checks.check0(heading.startsWith("Dein Ziel: " + name) != title.contains(name), where + ": Der Name steht nicht genau einmal da: " + heading + " / " + title);
    }
    int at = big.indexOf(heading);
    Checks.check(at >= 0 && big.get(at + 1).equals(title), where + ": " + heading + " / " + (at < 0 ? "fehlt in " + big : big.get(at + 1)));
    var brief = small(rig);
    Checks.check(brief.equals(List.of(small)), where + ", klein: " + brief);
    show(rig, where);
  }

  private static void is(boolean ok, String what) {
    Checks.check(ok, what);
  }

  private static Guide.Step step(Rig rig, String key) {
    return rig.app.guide().sections().stream().flatMap(s -> s.steps().stream()).filter(s -> s.key().equals(key)).findFirst().orElseThrow();
  }

  private static boolean done(Rig rig, String key) {
    return rig.app.progress().isDone(step(rig, key));
  }

  private static String aim(Rig rig) {
    var aim = rig.app.progress().aim();
    return aim == null ? "" : aim.key();
  }

  private static void book(Rig rig) throws Exception {
    rig.line(": You have received 2 Passive Skill Points.");
    rig.line(": You have received 2 Weapon Set Passive Skill Points.");
  }

  // ---------- 1: Crowbell ----------

  private static void crowbell() throws Exception {
    System.out.println("-- Ablauf 1: Crowbell verfolgen");
    var rig = upTo("Probe", 10);
    rig.app.remember("haken " + RING);
    station(rig, "Hunting Grounds, noch ohne Ziel", "Hauptweg", "Ausgang zu Ogham Farmlands finden",
        "Hunting Grounds  ·  Hauptweg", "Ausgang zu Ogham Farmlands finden", "Freiwillig hier: Crowbell · +2 Punkte");
    rig.click("The Crowbell töten");
    rig.click("Verfolgen");
    station(rig, "„Verfolgen“ geklickt", "Dein Ziel: Crowbell", "The Crowbell töten",
        "Hunting Grounds  ·  Dein Ziel", "The Crowbell töten · +2 Punkte", "Der Hauptweg führt hier auch nach Ogham Farmlands.");
    Shots.save(Shots.shot(rig.app, true), "ziel-crowbell");
    is(read(rig).contains("Buch benutzt") && !read(rig).contains("Erledigt"), "Der Knopf sagt, was er festhält: das Buch, nicht den Kampf");
    // Wer sich den Weg ausdrücklich aufklappt, sieht ihn auch klein. Das geht dem Hinweis zum Hauptweg vor.
    rig.click("Mehr dazu");
    is(small(rig).getLast().startsWith("Folge den Blutspuren"), "Der aufgeklappte Weg steht auch klein da");
    rig.has(true, "Nötig Nein. Der Bonus (+2 Punkte) bleibt dauerhaft. Nachholen geht jederzeit in Hunting Grounds.");
    rig.click("Weniger");
    rig.zone("G1_13_1", 12, 12);
    station(rig, "Ogham Farmlands kurz betreten", "Dein Ziel: Crowbell", "Wegpunkt mitnehmen",
        "Ogham Farmlands  ·  Dein Ziel", "Wegpunkt mitnehmen", "Für Crowbell zurück in die Hunting Grounds.");
    is(!read(rig).contains("Erledigt"), "Hier gibt es kein „Erledigt“, das versehentlich das Ziel abhakt");
    rig.click("Habe ich");
    station(rig, "„Habe ich“ beim Wegpunkt", "Dein Ziel: Crowbell", "Für Crowbell zurück in die Hunting Grounds",
        "Ogham Farmlands  ·  Dein Ziel", "Für Crowbell zurück in die Hunting Grounds", "Abstecher: Hier gibt es auch +2 Punkte: Unas Laute.");
    is(read(rig).contains("Buch schon benutzt"), "Auch von weiter weg geht es um das Buch");
    rig.zone("G1_11", 10, 9);
    station(rig, "Zurück in den Hunting Grounds", "Dein Ziel: Crowbell", "The Crowbell töten",
        "Hunting Grounds  ·  Dein Ziel", "The Crowbell töten · +2 Punkte", "Flieht er, folge ihm.");
    rig.line(": Probe has been slain.");
    is(aim(rig).equals(CROWBELL), "Ein Tod ändert das Ziel nicht");
    rig.zone("G1_12", 11, 13);
    station(rig, "Versehentlich Freythorn", "Dein Ziel: Crowbell", "Für Crowbell zurück in die Hunting Grounds",
        "Freythorn  ·  Dein Ziel", "Für Crowbell zurück in die Hunting Grounds", "Abstecher: Die Altäre hier bringen Spirit.");
    Shots.save(Shots.shot(rig.app, true), "ziel-freythorn");
    rig.click("klein");
    Shots.save(Shots.shot(rig.app, true), "ziel-freythorn-klein");
    rig.click("gross");
    rig.click("Zuerst mitnehmen, dann zurück zu Crowbell");
    station(rig, "„Spirit mitnehmen“ geklickt", "Abstecher für +30 Spirit", "Drei kleine Altäre erledigen",
        "Freythorn  ·  Abstecher für +30 Spirit", "Drei kleine Altäre erledigen", "Dem schwarzen Rauch folgen. Danach zurück zu Crowbell.");
    rig.click("Zurück zu Crowbell");
    rig.has(true, "Für Crowbell zurück in die Hunting Grounds");
    rig.click("klein");
    rig.click("Abstecher: Die Altäre hier bringen Spirit.");
    is(read(rig).contains("Drei kleine Altäre erledigen"), "Mitnehmen geht auch in der kleinen Ansicht: " + read(rig));
    rig.click("gross");
    rig.zone("G1_town", 1, 1);
    station(rig, "Mittendrin kurz im Lager", "Abstecher für +30 Spirit", "Für Spirit zurück nach Freythorn",
        "Clearfell Encampment  ·  Abstecher für +30 Spirit", "Für Spirit zurück nach Freythorn", "Danach zurück zu Crowbell.");
    rig.zone("G1_12", 11, 13);
    rig.line("The King in the Mists: You have your audience, traveller!");
    station(rig, "Der King steht bereit", "Abstecher für +30 Spirit", "The King in the Mists töten",
        "Freythorn  ·  Abstecher für +30 Spirit", "The King in the Mists töten", "Lila Kugeln am Boden umgehen. Bei lila Zeichen auf dir weiterlaufen.");
    rig.line("The King in the Mists: We will meet again...");
    station(rig, "Nach dem Sieg", "Abstecher für +30 Spirit", "Gembloom Skull benutzen",
        "Freythorn  ·  Abstecher für +30 Spirit", "Gembloom Skull benutzen", "Das gibt +30 Spirit und einen Uncut Spirit Gem.");
    rig.zone("G1_town", 1, 1);
    station(rig, "Im Lager, Schädel noch offen", "Abstecher für +30 Spirit", "Gembloom Skull benutzen", "Clearfell Encampment  ·  Abstecher für +30 Spirit", "Gembloom Skull benutzen",
        "Hast du den Gembloom Skull vom King in the Mists im Inventar mit rechts angeklickt?", "Ja", "Noch nicht");
    rig.has(false, "Offene Frage\nHast du den Gembloom Skull");
    rig.click("Erledigt");
    station(rig, "Im Lager, Schädel benutzt", "Dein Ziel: Crowbell", "Für Crowbell zurück in die Hunting Grounds",
        "Clearfell Encampment  ·  Dein Ziel", "Für Crowbell zurück in die Hunting Grounds");
    rig.has(true, "Belohnung bei Finn holen");
    rig.has(true, "Spirit Gem einsetzen");
    is(done(rig, SKULL) && rig.app.progress().detour() == null && aim(rig).equals(CROWBELL), "Der Abstecher ist zu Ende, das Ziel ist geblieben");
    rig.zone("G1_11", 10, 9);
    station(rig, "Wieder in den Hunting Grounds", "Dein Ziel: Crowbell", "The Crowbell töten",
        "Hunting Grounds  ·  Dein Ziel", "The Crowbell töten · +2 Punkte", "Flieht er, folge ihm.");
    book(rig);
    station(rig, "Buch am Fundort gelesen", "Hauptweg", "Eingang zu Ogham Village finden",
        "Hunting Grounds  ·  Hauptweg", "Zurück in die Ogham Farmlands", "Dort: Eingang zu Ogham Village finden");
    rig.has(true, "Ziel erreicht: Crowbell. Weiter auf dem Hauptweg.");
    is(done(rig, CROWBELL) && !done(rig, LUTE) && aim(rig).isEmpty() && rig.app.progress().freePoints() == 11, "Ein Buch, zwei Punkte, ein Haken");
    rig.zone("G1_13_1", 12, 12);
    rig.has(false, "Ziel erreicht");
    // Wieder geöffnet ist es nicht von selbst wieder das Ziel, aber wählbar.
    rig.app.remember("offen " + CROWBELL);
    is(aim(rig).isEmpty(), "Wieder öffnen wählt nichts");
    rig.app.remember("verfolgen " + CROWBELL);
    is(aim(rig).equals(CROWBELL), "und danach lässt es sich wieder verfolgen");
  }

  private static void withoutAim() throws Exception {
    System.out.println("-- Ablauf 1 ohne Ziel");
    var rig = upTo("Probe", 10);
    rig.app.remember("haken " + RING);
    rig.zone("G1_13_1", 12, 12);
    station(rig, "Ohne Ziel, Ogham Farmlands", "Hauptweg", "Eingang zu Ogham Village finden",
        "Ogham Farmlands  ·  Hauptweg", "Eingang zu Ogham Village finden", "Freiwillig hier: Unas Laute · +2 Punkte");
    rig.zone("G1_11", 10, 9);
    station(rig, "Ohne Ziel, zurück in den Hunting Grounds", "Hauptweg", "Eingang zu Ogham Village finden",
        "Hunting Grounds  ·  Hauptweg", "Zurück in die Ogham Farmlands", "Dort: Eingang zu Ogham Village finden", "Freiwillig hier: Crowbell · +2 Punkte");
    rig.zone("G1_12", 11, 13);
    station(rig, "Ohne Ziel, Freythorn", "Abstecher für +30 Spirit", "Drei kleine Altäre erledigen",
        "Freythorn  ·  Abstecher für +30 Spirit", "Drei kleine Altäre erledigen", "Dem schwarzen Rauch folgen. Hauptweg: Eingang zu Ogham Village finden");
    rig.has(false, "2 Punkte im Passivbaum");
    rig.line("The King in the Mists: We will meet again...");
    station(rig, "Ohne Ziel, nach dem Sieg", "Abstecher für +30 Spirit", "Gembloom Skull benutzen",
        "Freythorn  ·  Abstecher für +30 Spirit", "Gembloom Skull benutzen", "Das gibt +30 Spirit und einen Uncut Spirit Gem.");
    rig.app.remember("haken " + SKULL);
    rig.zone("G1_town", 1, 1);
    station(rig, "Ohne Ziel, im Lager", "Hauptweg", "Eingang zu Ogham Village finden",
        "Clearfell Encampment  ·  Hauptweg", "Zurück in die Ogham Farmlands", "Dort: Eingang zu Ogham Village finden");
    rig.has(true, "Belohnung bei Finn holen");
    rig.click("Belohnung bei Finn holen");
    rig.has(true, "Falls Finn dir noch einen Charm anbietet, such dir einen aus.");
    // Wer den Charm verfolgt, ist nicht schon deshalb fertig, weil er die Stadt verlässt.
    rig.click("Verfolgen");
    rig.zone("G1_11", 10, 9);
    is(aim(rig).equals("G1_town/Belohnung bei Finn holen"), "Losgehen allein beendet kein Ziel");
    rig.app.remember("verfolgen-aus");
    is(!done(rig, FINN) && rig.app.progress().isSeen(step(rig, FINN)), "Ohne Ziel ist der Tipp gesehen, aber nicht erledigt");
  }

  // ---------- Gesehen ist nicht erledigt ----------

  /** Was in der Stadt freiwillig ist und das Spiel nicht meldet, bleibt offen, bis der Spieler es abhakt. Vorn steht es nur beim ersten Mal. */
  private static void seen() throws Exception {
    System.out.println("-- Gesehen ist nicht erledigt");
    for (boolean aims : new boolean[] {false, true}) {
      String how = aims ? "Finn verfolgt: " : "Ohne Ziel: ";
      var rig = upTo("Probe", 10);
      rig.app.remember("haken " + RING);
      rig.zone("G1_12", 11, 13);
      rig.line("The King in the Mists: We will meet again...");
      rig.app.remember("haken " + SKULL);
      rig.app.remember("haken G1_8/Forged in Blood");
      rig.zone("G1_town", 1, 1);
      rig.app.refresh();
      rig.has(true, "Lohnt sich hier");
      rig.has(true, "Belohnung bei Finn holen");
      rig.has(true, "Spirit Gem einsetzen");
      if (aims) rig.app.remember("verfolgen " + FINN);
      rig.zone("G1_11", 10, 9);
      open(rig, how + "draußen");
      if (aims) {
        rig.app.refresh();
        rig.click("Ziel lösen");
        is(aim(rig).isEmpty(), "Das Ziel ist gelöst");
        open(rig, how + "„Ziel lösen“ ändert die Bilanz nicht");
      }
      ask(rig, "Finn", "Belohnung bei Finn holen Freiwillig: Charm");
      is(read(rig).indexOf("Belohnung bei Finn holen Freiwillig: Charm. Clearfell Encampment") < read(rig).indexOf("Schon geschafft"), how + "Nachgeschlagen steht Finn nicht unter „Schon geschafft“");
      rig.click("Belohnung bei Finn holen");
      rig.has(true, "Stand Ob du das schon gemacht hast, meldet das Spiel nicht.");
      rig.click("Jetzt");
      for (int visit = 2; visit <= 3; visit++) {
        rig.zone("G1_town", 1, 1);
        rig.app.refresh();
        rig.has(false, "Belohnung bei Finn holen");
        rig.has(false, "Spirit Gem einsetzen");
        rig.has(true, "Kann warten: 3");
        open(rig, how + "Besuch " + visit);
        rig.zone("G1_11", 10, 9);
      }
      open(again(rig), how + "nach dem Neustart");
      rig.zone("G1_town", 1, 1);
      rig.app.refresh();
      rig.click("Kann warten: 3");
      show(rig, how + "wieder im Lager, aufgeklappt");
      if (!aims) Shots.save(Shots.shot(rig.app, false), "gesehen-lager");
      rig.click("Belohnung bei Finn holen");
      nextSecond();
      rig.clickBelow("Belohnung bei Finn holen", "Erledigt");
      is(done(rig, FINN) && !done(rig, GEM) && !done(rig, BENCH), how + "Der eigene Haken gilt, und nur für Finn");
      rig.zone("G1_11", 10, 9);
      is(done(rig, FINN) && done(again(rig), FINN), how + "Er bleibt, auch nach dem Neustart");
      nextSecond();
      rig.app.remember("offen " + FINN);
      is(!done(rig, FINN) && !rig.app.progress().isSeen(step(rig, FINN)), how + "Wieder geöffnet");
      rig.zone("G1_town", 1, 1);
      rig.app.refresh();
      rig.has(true, "Belohnung bei Finn holen");
      rig.zone("G1_11", 10, 9);
      is(!done(rig, FINN) && rig.app.progress().isSeen(step(rig, FINN)), how + "Danach wartet es wieder still, und erledigt ist es nicht");
    }
  }

  private static void open(Rig rig, String where) {
    is(!done(rig, FINN) && !done(rig, GEM) && !done(rig, BENCH) && done(rig, SKULL), where + ": Finn, Spirit Gem und Hammer sind offen, der Schädel bleibt abgehakt");
  }

  // ---------- 2: Zwei Bücher ----------

  private static void lute() throws Exception {
    System.out.println("-- Ablauf 2: Unas Laute");
    var rig = upTo("Probe", 10);
    rig.app.remember("haken " + RING);
    rig.click("Charakter");
    rig.click("Dauerhafte Boni");
    show(rig, "Dauerhafte Boni");
    rig.has(true, "+2 Punkte im Passivbaum · Crowbell The Crowbell töten, Hunting Grounds");
    Shots.save(Shots.shot(rig.app, false), "ziel-boni");
    rig.click("Spätere Gebiete");
    rig.has(true, "+2 Punkte im Passivbaum · Unas Laute Una's Lute holen, Ogham Farmlands");
    rig.click("+2 Punkte im Passivbaum · Unas Laute");
    rig.has(true, "Stand Das liegt noch vor dir, hinter Hunting Grounds.");
    rig.click("Verfolgen");
    station(rig, "Laute gewählt, Farmlands noch nicht besucht", "Hauptweg", "Ausgang zu Ogham Farmlands finden",
        "Hunting Grounds  ·  Hauptweg", "Ausgang zu Ogham Farmlands finden", "Das führt auch zu deinem Ziel: Unas Laute.");
    rig.zone("G1_13_1", 12, 12);
    station(rig, "In den Farmlands", "Dein Ziel: Unas Laute", "Una's Lute holen",
        "Ogham Farmlands  ·  Dein Ziel", "Una's Lute holen · +2 Punkte", "Der Hauptweg führt hier auch nach Ogham Village.");
    rig.zone("G1_town", 1, 1);
    station(rig, "Im Lager, ob er die Laute hat, ist unklar", "Dein Ziel: Unas Laute", "Hast du Unas Laute dabei?",
        "Clearfell Encampment  ·  Dein Ziel", "Hast du Unas Laute dabei?", "Dein Inventar zeigt es.", "Ja", "Nein");
    rig.has(false, "Ogham Farmlands“");
    rig.has(true, "Wenn du es schon abgegeben hast, klick auch auf „Ja“.");
    is(rig.app.guideWindow().focus() == null, "Vor der Antwort hat auch die Karte keinen Ring");
    var has = again(rig);
    has.click("Ja");
    station(has, "„Ja“", "Dein Ziel: Unas Laute", "Una die Laute geben", "Clearfell Encampment  ·  Dein Ziel", "Una die Laute geben · +2 Punkte");
    is(done(has, FIND) && !done(has, LUTE), "„Ja“ sagt nur, dass er sie dabeihat");
    // Der Weg zum Fundort steht erst auf Wunsch da.
    rig.click("Mehr dazu");
    rig.has(true, "Falls freigeschaltet: Wegpunkt „Ogham Farmlands“");
    rig.click("Weniger");
    rig.has(true, "Du warst schon in Ogham Farmlands. Ob du es geholt hast, zeigt dein Inventar.");
    Shots.save(Shots.shot(rig.app, false), "ziel-laute");
    rig.click("Nein");
    station(rig, "„Nein“", "Dein Ziel: Unas Laute", "Für Unas Laute zurück in die Ogham Farmlands",
        "Clearfell Encampment  ·  Dein Ziel", "Für Unas Laute zurück in die Ogham Farmlands");
    rig.zone("G1_13_1", 12, 12);
    rig.click("Erledigt");
    station(rig, "Laute eingesteckt", "Dein Ziel: Unas Laute", "Una die Laute geben",
        "Ogham Farmlands  ·  Dein Ziel", "Una die Laute geben");
    rig.zone("G1_town", 1, 1);
    station(rig, "Mit der Laute im Lager", "Dein Ziel: Unas Laute", "Una die Laute geben",
        "Clearfell Encampment  ·  Dein Ziel", "Una die Laute geben · +2 Punkte");
    nextSecond();
    book(rig);
    // Crowbells Buch liegt im selben Bereich des Möglichen, denn dort war er auch schon. Das Ziel ist kein Beweis.
    is(!done(rig, LUTE) && !done(rig, CROWBELL) && aim(rig).equals(LUTE), "Das Ziel beweist nicht, welches Buch es war");
    station(rig, "Buch im Lager gelesen", "Dein Ziel: Unas Laute", "Unas Laute: erst nachsehen",
        "Clearfell Encampment  ·  Dein Ziel", "Unas Laute: erst nachsehen", "Du hast gerade 2 Punkte bekommen. Woher war das Buch?", "The Crowbell", "Una, für die Laute", "Weiß ich nicht");
    var other = again(rig);
    is(aim(other).equals(LUTE) && read(other).contains("Du hast gerade 2 Punkte bekommen. Woher war das Buch?"), "Nach dem Neustart steht beides noch da");
    other.click("Weiß ich nicht");
    station(other, "„Weiß ich nicht“", "Dein Ziel: Unas Laute", "Unas Laute: erst nachsehen",
        "Clearfell Encampment  ·  Dein Ziel", "Unas Laute: erst nachsehen", "Sprich Una im Clearfell Encampment an. Bietet sie The Lost Lute noch an, fehlt dir ihr Buch.");
    is(!done(other, LUTE) && !done(other, CROWBELL), "„Weiß ich nicht“ hakt nichts ab");
    other.click("Habe ich");
    is(done(other, LUTE) && !done(other, CROWBELL) && aim(other).isEmpty(), "Erst die Bestätigung beendet das Ziel");
    rig.click("Una, für die Laute");
    is(done(rig, LUTE) && !done(rig, CROWBELL) && aim(rig).isEmpty(), "Ebenso die Antwort auf die Frage");
    station(rig, "Antwort: von Una", "Hauptweg", "Eingang zu Ogham Village finden", "Clearfell Encampment  ·  Hauptweg", "Zurück in die Ogham Farmlands", "Dort: Eingang zu Ogham Village finden");
  }

  /** Dieselbe Regel für den Abstecher: Was er vielleicht schon hat, dafür schickt ihn niemand los. */
  private static void unclearDetour() throws Exception {
    System.out.println("-- Ablauf 2: Unas Laute als Abstecher");
    var rig = upTo("Probe", 10);
    rig.app.remember("haken " + RING);
    ask(rig, "Varric", "");
    rig.click("Reforging Hammer zu Varric bringen");
    rig.click("Verfolgen");
    rig.zone("G1_13_1", 12, 12);
    rig.app.refresh();
    rig.click("Habe ich");
    rig.click("klein");
    rig.click("Abstecher: Hier gibt es auch");
    rig.click("gross");
    is(aim(rig).equals(BENCH) && rig.app.progress().detour().key().equals(LUTE), "Ziel Werkbank, Abstecher Laute");
    station(rig, "Bei der Hütte", "Abstecher für +2 Punkte", "Una's Lute holen",
        "Ogham Farmlands  ·  Abstecher für +2 Punkte", "Una's Lute holen", "Danach zurück zu Varrics Werkbank.");
    is(marked(rig, "G1_13_1").contains("Una's Lute"), "Die Karte zeigt die Hütte");
    rig.zone("G1_town", 1, 1);
    station(rig, "Im Lager, noch kein Buch", "Abstecher für +2 Punkte", "Hast du Unas Laute dabei?",
        "Clearfell Encampment  ·  Abstecher für +2 Punkte", "Hast du Unas Laute dabei?", "Dein Inventar zeigt es.", "Ja", "Nein");
    nextSecond();
    book(rig);
    is(rig.app.progress().isUndecided(step(rig, LUTE)) && !done(rig, LUTE) && !done(rig, CROWBELL), "Woher das Buch war, ist offen");
    station(rig, "Vor der Antwort", "Abstecher für +2 Punkte", "Unas Laute: erst nachsehen",
        "Clearfell Encampment  ·  Abstecher für +2 Punkte", "Unas Laute: erst nachsehen", "Du hast gerade 2 Punkte bekommen. Woher war das Buch?", "The Crowbell", "Una, für die Laute", "Weiß ich nicht");
    unclear(rig, "Vor der Antwort");
    var una = again(rig);
    var crowbell = again(rig);
    nextSecond();
    rig.click("Weiß ich nicht");
    station(rig, "„Weiß ich nicht“", "Abstecher für +2 Punkte", "Unas Laute: erst nachsehen",
        "Clearfell Encampment  ·  Abstecher für +2 Punkte", "Unas Laute: erst nachsehen", "Sprich Una im Clearfell Encampment an. Bietet sie The Lost Lute noch an, fehlt dir ihr Buch.");
    unclear(rig, "„Weiß ich nicht“");
    Shots.save(Shots.shot(rig.app, false), "abstecher-unklar");
    unclear(again(rig), "Nach dem Neustart");
    // Auch draußen, wo eine Skizze da ist, zeigt kein Ring zur Hütte, nicht einmal in ihrem Gebiet.
    for (String zone : List.of("G1_12", "G1_13_1")) {
      rig.zone(zone, 12, 12);
      unclear(rig, "In " + zone);
      is(marked(rig, zone).isEmpty(), "Kein Ring in " + zone);
    }
    rig.zone("G1_town", 1, 1);
    rig.app.refresh();
    rig.click("Zurück zu Varrics Werkbank");
    is(aim(rig).equals(BENCH) && rig.app.progress().detour() == null && rig.app.route().lead().kind() == Lead.Kind.AIM && !done(rig, LUTE), "Der Abstecher lässt sich einzeln lösen, das Ziel bleibt");

    una.click("Una, für die Laute");
    is(done(una, LUTE) && !done(una, CROWBELL) && aim(una).equals(BENCH) && una.app.progress().detour() == null, "Von Una: Der Abstecher ist fertig, es geht zurück zur Werkbank");
    is(una.app.route().lead().title().equals("Für Varrics Werkbank zurück nach Clearfell"), "Danach: " + una.app.route().lead().title());
    crowbell.click("The Crowbell");
    is(!done(crowbell, LUTE) && done(crowbell, CROWBELL) && crowbell.app.progress().detour().key().equals(LUTE), "Von Crowbell: Die Laute bleibt offen und der Abstecher gemerkt");
    station(crowbell, "Von Crowbell", "Abstecher für +2 Punkte", "Hast du Unas Laute dabei?",
        "Clearfell Encampment  ·  Abstecher für +2 Punkte", "Hast du Unas Laute dabei?", "Dein Inventar zeigt es.", "Ja", "Nein");
    crowbell.click("Nein");
    station(crowbell, "Nicht dabei", "Abstecher für +2 Punkte", "Für Unas Laute zurück in die Ogham Farmlands",
        "Clearfell Encampment  ·  Abstecher für +2 Punkte", "Für Unas Laute zurück in die Ogham Farmlands", "Danach zurück zu Varrics Werkbank.");
    // Ist das Ziel unklar und der Abstecher nicht, geht der vor, solange man bei ihm steht.
    var both = upTo("Probe", 10);
    both.app.remember("haken " + RING);
    both.zone("G1_13_1", 12, 12);
    both.app.remember("verfolgen " + LUTE);
    both.app.remember("abstecher " + SKULL);
    both.zone("G1_12", 11, 13);
    nextSecond();
    book(both);
    is(both.app.progress().isUndecided(step(both, LUTE)) && both.app.route().lead().title().equals("Drei kleine Altäre erledigen"), "Beim Abstecher bleibt der Abstecher dran: " + both.app.route().lead().title());
    both.zone("G1_town", 1, 1);
    is(both.app.route().lead().title().equals("Unas Laute: erst nachsehen") && both.app.route().lead().kind() == Lead.Kind.AIM, "Im Lager ist erst das unklare Ziel dran");
  }

  /** Nirgends ein Weg zur Hütte, kein Haken, und der Weg zurück zum eigenen Ziel ist da. */
  private static void unclear(Rig rig, String where) {
    rig.app.refresh();
    rig.has(false, "zurück in die Ogham Farmlands");
    rig.has(false, "Wegpunkt „Ogham Farmlands“");
    rig.has(true, "Zurück zu Varrics Werkbank");
    is(small(rig).stream().noneMatch(t -> t.contains("Ogham Farmlands") && !t.contains("  ·  ")), where + ": auch klein kein Weg zur Hütte");
    is(rig.app.guideWindow().focus() == null && !done(rig, LUTE) && !done(rig, CROWBELL) && rig.app.progress().isUndecided(step(rig, LUTE)) && aim(rig).equals(BENCH), where + ": kein Ring, kein Haken, das Ziel bleibt");
  }

  /** Die Orte im goldenen Ring auf der ersten Skizze dieses Gebiets, bei einem Wegpunkt seine Art. */
  private static List<String> marked(Rig rig, String zone) {
    var sketch = rig.app.maps().of(zone).getFirst();
    return rig.app.route().goals(rig.app.guideWindow().focus(), sketch).stream().map(p -> p.name().isEmpty() ? p.type() : p.name()).sorted().toList();
  }

  /** Groß darf er sich alles ansehen. Verkleinert führen Fenster und Karte wieder zu dem, was er verfolgt. */
  private static void previews() throws Exception {
    System.out.println("-- Blättern und verkleinern");
    var rig = upTo("Probe", 10);
    rig.app.remember("haken " + RING);
    rig.app.refresh();
    rig.click("Eingang zu Freythorn finden");
    is(marked(rig, "G1_11").equals(List.of("Freythorn")), "Ohne Ziel zeigt die Karte, was aufgeklappt ist");
    rig.click("klein");
    is(marked(rig, "G1_11").equals(List.of("Freythorn")) && read(rig).get(1).equals("Eingang zu Freythorn finden"), "Ohne Ziel auch verkleinert, wie bisher: " + read(rig));
    rig.click("gross");
    rig.app.remember("verfolgen " + CROWBELL);
    rig.app.refresh();
    is(marked(rig, "G1_11").equals(List.of("Freythorn")), "Mit Ziel darf groß der andere Schritt erklärt werden");
    rig.click("klein");
    is(marked(rig, "G1_11").equals(List.of("The Crowbell")) && read(rig).get(1).equals("The Crowbell töten · +2 Punkte"), "Verkleinert führen Fenster und Karte zu Crowbell: " + marked(rig, "G1_11") + read(rig));
    rig.click("gross");
    is(marked(rig, "G1_11").equals(List.of("Freythorn")), "Wieder groß steht die Seite da wie vorher");
    rig.zone("G1_12", 11, 13);
    rig.app.refresh();
    rig.click("Zuerst mitnehmen, dann zurück zu Crowbell");
    rig.click("klein");
    is(rig.app.guideWindow().focus().title().equals("Drei kleine Altäre erledigen") && read(rig).get(1).equals("Drei kleine Altäre erledigen") && marked(rig, "G1_12").equals(List.of("kleiner Altar", "kleiner Altar", "kleiner Altar")), "Bewusst mitgenommen: Fenster und Karte zeigen den Abstecher: " + read(rig) + marked(rig, "G1_12"));
    rig.click("gross");
  }

  private static void twoBooks() throws Exception {
    System.out.println("-- Ablauf 2: beide Reihenfolgen");
    for (boolean luteFirst : new boolean[] {true, false}) {
      var rig = upTo("Probe", 10);
      rig.app.remember("verfolgen " + CROWBELL);
      nextSecond();
      if (luteFirst) {
        rig.zone("G1_13_1", 12, 12);
        rig.zone("G1_town", 1, 1);
        book(rig);
        is(aim(rig).equals(CROWBELL) && !done(rig, CROWBELL) && !done(rig, LUTE), "Laute zuerst: Das Ziel Crowbell macht aus dem Buch nicht seins");
        rig.click("Una, für die Laute");
        is(aim(rig).equals(CROWBELL) && done(rig, LUTE) && !done(rig, CROWBELL), "Laute zuerst: Una ist abgehakt, Crowbell bleibt das Ziel");
        rig.zone("G1_11", 10, 9);
        book(rig);
        is(aim(rig).isEmpty() && done(rig, CROWBELL), "Laute zuerst: Danach ist auch Crowbell geschafft");
      } else {
        book(rig);
        is(aim(rig).isEmpty() && done(rig, CROWBELL) && !done(rig, LUTE), "Crowbell zuerst: am Fundort klar");
        rig.zone("G1_13_1", 12, 12);
        rig.zone("G1_town", 1, 1);
        rig.app.remember("verfolgen " + LUTE);
        book(rig);
        is(aim(rig).isEmpty() && done(rig, LUTE), "Crowbell zuerst: Das zweite kann nur noch von Una sein");
      }
      is(rig.app.progress().freePoints() == 13, "Zwei Bücher, vier Punkte: " + rig.app.progress().freePoints());
      var other = again(rig);
      is(done(other, LUTE) && done(other, CROWBELL) && aim(other).isEmpty(), "Nach dem Neustart dasselbe");
    }
  }

  /** Neustart, andere Figur, Nachschlagen, neues Ziel, Lösen. */
  private static void stays() throws Exception {
    System.out.println("-- Ablauf 2: Das Ziel bleibt bei seiner Figur");
    var rig = upTo("Probe", 10);
    rig.app.remember("verfolgen " + CROWBELL);
    rig.zone("G1_12", 11, 13);
    rig.app.refresh();
    rig.click("Zuerst mitnehmen, dann zurück zu Crowbell");
    var other = again(rig);
    is(aim(other).equals(CROWBELL) && other.app.progress().detour().key().equals(SKULL), "Neustart: Ziel und Abstecher sind noch da");
    rig.line("Async connecting to fra.login.pathofexile2.com:21267");
    rig.zone("G1_1", 1, 71);
    rig.line(": Zweite (Ranger) is now level 2");
    is(aim(rig).isEmpty() && rig.app.hero().name().equals("Zweite"), "Die andere Figur hat kein Ziel");
    rig.app.remember("verfolgen G1_2/Beira töten und ihren Kopf benutzen");
    rig.line("Async connecting to fra.login.pathofexile2.com:21267");
    rig.zone("G1_12", 11, 13);
    is(rig.app.hero().name().equals("Probe") && aim(rig).equals(CROWBELL) && rig.app.progress().detour() != null, "Zurück bei der ersten: Ziel und Abstecher wie vorher");
    rig.app.refresh();
    rig.click("Nachschlagen");
    rig.click("Personen und Quests");
    rig.click("Finn");
    is(aim(rig).equals(CROWBELL), "Nachschlagen ändert das Ziel nicht");
    rig.click("Belohnung bei Finn holen");
    rig.click("Statt Crowbell verfolgen");
    is(aim(rig).equals("G1_town/Belohnung bei Finn holen") && rig.app.progress().detour() == null, "Ein neues Ziel ersetzt das alte, der Abstecher ist vorbei");
    is(!done(rig, CROWBELL), "Crowbell bleibt offen");
    rig.click("Ziel lösen");
    is(aim(rig).isEmpty() && !done(rig, "G1_12/The King in the Mists töten") && !done(rig, CROWBELL), "Lösen ändert keinen Fortschritt");
    rig.has(true, "Abstecher für +30 Spirit");
  }

  // ---------- 3: Herald of Ash ----------

  private static void herald() throws Exception {
    System.out.println("-- Ablauf 3: Herald of Ash");
    var data = Files.createTempDirectory("ziel");
    Files.createDirectories(data.resolve("Builds"));
    Files.writeString(data.resolve("Builds/Probe.build"), BUILD);
    var rig = upTo("Probe", 9, data);
    var app = rig.app;
    app.remember("haken " + RING);
    rig.click("Charakter");
    rig.has(false, "Herald of Ash einbauen");
    rig.line(": Probe (Mercenary) is now level 10");
    rig.click("Charakter");
    rig.click("Skills");
    show(rig, "Level 10, Freythorn noch nie betreten");
    rig.has(true, "Herald of Ash · ab Level 10\nSpirit Gem: In Freythorn bekommst du ihn mit dem Schädel vom King in the Mists.");
    rig.click("Mehr dazu");
    rig.has(true, "Level Die erste Stufe verlangt Level 10. Du bist Level 10.");
    rig.has(true, "Attribute 21 Stärke. Wie viel du hast, zeigt im Spiel die Taste C.");
    rig.has(true, "Waffe Er braucht eine Angriffswaffe, im Spiel „Martial Weapon“.");
    rig.has(true, "Freier Spirit 30 müssen frei sein.");
    rig.has(true, "Andere Wege Jeder Uncut Spirit Gem ab Level 4 passt.");
    Shots.save(Shots.shot(app, false), "ziel-herald");
    rig.click("Weniger");
    rig.click("Verfolgen");
    station(rig, "Spirit verfolgen, noch in den Hunting Grounds", "Dein Ziel: Spirit", "Eingang zu Freythorn finden",
        "Hunting Grounds  ·  Dein Ziel", "Eingang zu Freythorn finden · +30 Spirit", "Der Hauptweg führt hier auch nach Ogham Farmlands.");
    rig.zone("G1_12", 11, 13);
    rig.line("The King in the Mists: We will meet again...");
    rig.click("Charakter");
    rig.click("Skills");
    show(rig, "Nach dem Sieg, Schädel noch nicht benutzt");
    rig.has(true, "Spirit Gem: Schädel aufheben und im Inventar mit rechts anklicken.");
    app.remember("haken " + SKULL);
    app.refresh();
    show(rig, "Schädel benutzt");
    rig.has(true, "Einen Uncut Spirit Gem gab es schon bei „Gembloom Skull benutzen“. Sieh im Inventar und in der Truhe nach.");
    rig.has(false, "In Freythorn bekommst du ihn");
    rig.has(false, "Verfolgen");
    rig.zone("G1_town", 1, 1);
    rig.click("Jetzt");
    rig.click("Spirit Gem einsetzen");
    rig.has(true, "Rechtsklick auf den Uncut Spirit Gem (Level 4), den es zum Schädel gab");
    rig.has(false, "Der Boss hat einen");
    // Wer den Skill schon hat, wird nicht losgeschickt, auch wenn der Schädel noch offen ist.
    app.remember("offen " + SKULL);
    app.settings().set("gems.Probe", "Fragmentation Rounds>|Herald of Ash>");
    rig.click("Charakter");
    rig.click("Skills");
    show(rig, "Herald of Ash ist schon eingebaut");
    rig.has(true, "Herald of Ash Passt zu deinem Build.");
    rig.has(false, "Spirit Gem: ");
  }

  // ---------- 4: Teile und Path of Building ----------

  private static String code(String xml) throws Exception {
    var out = new ByteArrayOutputStream();
    try (var zip = new DeflaterOutputStream(out)) {
      zip.write(xml.getBytes(StandardCharsets.UTF_8));
    }
    return Base64.getUrlEncoder().encodeToString(out.toByteArray());
  }

  private static void pieces() throws Exception {
    System.out.println("-- Ablauf 4: Zwei Teile und zweimal einlesen");
    var rig = new Rig(Files.createTempDirectory("ziel"), Files.createTempDirectory("log").resolve("Client.txt"), true);
    var app = rig.app;
    app.allowUpdates(false);
    rig.zone("G1_1", 1, 5);
    rig.rise("Probe", "Ranger", 2, 14);
    rig.zone("G1_4", 4, 6);
    rig.click("Charakter");
    rig.has(true, "Ein Teil prüfen\nCharakter einlesen");
    rig.click("Ein Teil prüfen");
    show(rig, "Prüfung noch aus");
    rig.has(true, "Einschalten");
    rig.click("Einschalten");
    show(rig, "Prüfung eingeschaltet");
    rig.has(true, "Maus im Spiel aufs Teil halten › Strg+C › Tasten loslassen › F6.");
    app.showItem(Copied.of(GearTest.BOOTS));
    show(rig, "Erstes Teil kopiert");
    rig.has(true, "Stiefel erkannt, noch nicht gespeichert");
    is(app.own().worn(GearCheck.Place.BOOTS) == null, "Erkannt ist nicht gespeichert");
    Shots.save(Shots.shot(app, false), "ziel-teil");
    rig.click("Trage ich");
    show(rig, "„Trage ich“ geklickt");
    rig.has(true, "Für Probe als getragen gemerkt.");
    Shots.save(Shots.shot(app, false), "ziel-teil-gemerkt");
    app.showItem(Copied.of("Hallo, das ist eine private Nachricht"));
    show(rig, "Etwas anderes in der Zwischenablage");
    rig.has(true, "Kein Gegenstand erkannt. Maus im Spiel aufs Teil halten › Strg+C › Tasten loslassen › F6. Deine gemerkte Ausrüstung bleibt unverändert.");
    rig.has(false, "private Nachricht");
    app.showItem(Copied.LOCKED);
    show(rig, "Zwischenablage gerade gesperrt");
    rig.has(true, "Zugriff gerade nicht möglich. Drück im Spiel noch einmal F6.");
    is(app.own().worn(GearCheck.Place.BOOTS) != null, "Ein Fehlschlag ändert nichts an der Ausrüstung");
    app.showItem(Copied.of(GearTest.RING));
    rig.has(true, "Ring erkannt, noch nicht gespeichert");
    app.showItem(Copied.of(GearTest.RING));
    show(rig, "Derselbe Ring noch einmal");
    rig.has(true, "Noch dasselbe Teil wie eben. Für ein anderes im Spiel wieder Strg+C drücken.");
    rig.click("Trage ich, rechts");
    show(rig, "Ring rechts gemerkt");
    rig.has(true, "Ring rechts: ");
    app.showItem(Copied.of("Gegenstandsklasse: Ringe\nSeltenheit: Selten\n"));
    rig.has(true, "Der Gegenstand ist nicht auf Englisch.");
    app.showItem(Copied.of("Item Class: Boots\nRarity: Rare\nAdler Tritt\nFuturistic Moonboots\n--------\nItem Level: 14\n"));
    show(rig, "Grundtyp, den Vadem nicht kennt");
    rig.has(true, "Diesen Grundtyp kennt Vadem noch nicht");
    rig.has(false, "Trage ich");
    // Ohne Taste steht da, wie man eine wählt.
    while (app.keys().number("gegenstand") != 0) app.keys().change("gegenstand", -1);
    rig.click("Charakter");
    rig.click("Ein Teil prüfen");
    rig.has(true, "Für diese Prüfung ist keine Taste ausgewählt.");
    rig.click("Taste wählen");
    rig.has(true, "Tasten im Spiel");
    rig.click("regler");
    while (app.keys().number("gegenstand") != 6) app.keys().change("gegenstand", 1);

    String xml = Files.readString(Path.of("test/charakter.xml"));
    rig.click("Charakter");
    rig.click("Charakter einlesen");
    show(rig, "Erstes Einlesen");
    rig.has(true, "PoB Web · ohne Installation");
    rig.click("Auf deinem PC");
    rig.has(true, "1 In Path of Building einen neuen Build öffnen");
    app.showItem(Copied.of(code(xml)));
    rig.click("Für Probe übernehmen");
    rig.has(true, "Eingelesen und für Probe gespeichert.");
    rig.line(": Probe (Ranger) is now level 15");
    rig.click("Charakter");
    rig.click("Charakter einlesen");
    show(rig, "Zweites Einlesen");
    rig.has(true, "Zuletzt auf Level 14 eingelesen. Jetzt bist du Level 15.");
    rig.has(false, "1 In Path of Building einen neuen Build öffnen");
    Shots.save(Shots.shot(app, false), "ziel-einlesen");
    rig.click("Auf deinem PC");
    rig.has(true, "1 In Path of Building einen neuen Build öffnen");
    app.guideWindow().showCharacter(Copied.of(code(xml)));
    show(rig, "Derselbe Code noch einmal");
    rig.has(true, "Derselbe Code wie beim letzten Einlesen.");
    rig.has(true, "Vadem weiß schon alles, was im Code steht.");
    app.guideWindow().showCharacter(Copied.of(code(xml + "\n")));
    show(rig, "Neuer Code, gleiche Angaben");
    rig.has(true, "Der Code ist neu, aber Teile, Skills und Punkte sind dieselben.");
    rig.has(false, "genau der Code vom letzten Einlesen");
    app.guideWindow().showCharacter(Copied.of(code(xml.replaceFirst("level=\"14\"", "level=\"15\"").replaceFirst("\\+(\\d)(\\d)% to Cold Resistance", "+9$2% to Cold Resistance"))));
    show(rig, "Neuer Code, ein Teil ist anders");
    rig.has(true, "Ersetzt");
    rig.click("Für Probe übernehmen");
    is(app.own().takenAt() == 15, "Übernommen auf Level 15");
    rig.click("Charakter einlesen");
    rig.click("Letztes Einlesen zurücknehmen");
    is(app.own().takenAt() == 14, "Zurückgenommen, es gilt wieder der Stand davor");
  }

  // ---------- 5: Ein Lager, mehrere Ausrufezeichen ----------

  private static void people() throws Exception {
    System.out.println("-- Ablauf 5: Una, Finn und Varric");
    var rig = upTo("Probe", 10);
    rig.zone("G1_town", 1, 1);
    station(rig, "Ring noch offen, Hauptweg", "Hauptweg", "Una den Ring von Lachlann geben",
        "Clearfell Encampment  ·  Hauptweg", "Una den Ring von Lachlann geben");
    rig.has(true, "Für die Geschichte brauchst du Una: Gib ihr hier im Lager den Ring");
    ask(rig, "Una", "Es kommt darauf an, was sie will.", "Una den Ring von Lachlann geben Hauptquest, das brauchst du", "Hast du Unas Laute dabei? Freiwillig: +2 Punkte");
    ask(rig, "Finn", "Finn gehört zu den Altären in Freythorn, das ist freiwillig. Für Crowbells Buch brauchst du ihn nicht.", "Belohnung bei Finn holen Freiwillig: Charm");
    ask(rig, "Varric", "Varric gehört zur Liga. Für die Hauptgeschichte kannst du weitergehen", "Varric befreien Liga");
    Shots.save(Shots.shot(rig.app, false), "ziel-varric");
    ask(rig, "The Lost Lute", "", "Hast du Unas Laute dabei? Freiwillig: +2 Punkte");
    rig.click("Jetzt");
    rig.app.remember("verfolgen " + CROWBELL);
    station(rig, "Ring noch offen, Ziel Crowbell", "Dein Ziel: Crowbell", "Für Crowbell zurück in die Hunting Grounds",
        "Clearfell Encampment  ·  Dein Ziel", "Für Crowbell zurück in die Hunting Grounds");
    rig.has(true, "Hauptweg: Una den Ring von Lachlann geben");
    rig.app.remember("haken " + RING);
    rig.zone("G1_13_1", 12, 12);
    rig.zone("G1_town", 1, 1);
    station(rig, "Ring übergeben, Laute offen, Ziel Crowbell", "Dein Ziel: Crowbell", "Für Crowbell zurück in die Hunting Grounds",
        "Clearfell Encampment  ·  Dein Ziel", "Für Crowbell zurück in die Hunting Grounds");
    rig.app.remember("verfolgen-aus");
    station(rig, "Ring übergeben, Laute offen, Hauptweg", "Hauptweg", "Eingang zu Ogham Village finden",
        "Clearfell Encampment  ·  Hauptweg", "Zurück in die Ogham Farmlands", "Dort: Eingang zu Ogham Village finden");
    // Nur besucht: Weder der Wegpunkt noch der genaue Weg gilt als sicher.
    rig.has(true, "Hin Falls freigeschaltet: Wegpunkt „Ogham Farmlands“ auf der Weltkarte anklicken. Sonst zu Fuß über Hunting Grounds.");
    ask(rig, "Una", "", "Hast du Unas Laute dabei? Freiwillig: +2 Punkte", "Weiter in die Hunting Grounds\nUna den Ring von Lachlann geben");
    rig.click("Nachschlagen");
    rig.click("Personen und Quests");
    rig.click("Varric");
    rig.click("Forged in Blood");
    rig.click("Verfolgen");
    is(aim(rig).equals("G1_8/Forged in Blood"), "Die Ligaaufgabe lässt sich ausdrücklich wählen: " + aim(rig));
    rig.app.remember("verfolgen " + BENCH);
    station(rig, "Ziel Varrics Werkbank, Varric noch gefangen", "Dein Ziel: Varrics Werkbank", "Für Varrics Werkbank zurück nach Clearfell",
        "Clearfell Encampment  ·  Dein Ziel", "Für Varrics Werkbank zurück nach Clearfell");
    rig.has(true, "Dort Varric befreien.");
    rig.line("Varric: A word, if you have a moment...");
    station(rig, "Ziel Varrics Werkbank, Varric ist frei", "Dein Ziel: Varrics Werkbank", "Für Varrics Werkbank zurück ins Mausoleum of the Praetor",
        "Clearfell Encampment  ·  Dein Ziel", "Für Varrics Werkbank zurück ins Mausoleum of the Praetor");
    rig.has(true, "Dort Forged in Blood.");
    rig.app.remember("haken G1_8/Forged in Blood");
    station(rig, "Hammer in der Tasche", "Dein Ziel: Varrics Werkbank", "Reforging Hammer zu Varric bringen",
        "Clearfell Encampment  ·  Dein Ziel", "Reforging Hammer zu Varric bringen · Varrics Werkbank");
    rig.zone("G1_11", 10, 9);
    is(aim(rig).equals(BENCH), "Losgehen allein beendet auch dieses Ziel nicht");
  }

  /** Öffnet die Seite zu diesem Namen und sieht nach, was dort steht. */
  private static void ask(Rig rig, String name, String... texts) {
    rig.click("Nachschlagen");
    rig.click("Personen und Quests");
    rig.click(name);
    show(rig, "Nachgeschlagen: " + name);
    for (String text : texts) if (!text.isEmpty()) rig.has(true, text);
  }

  private static void league() throws Exception {
    System.out.println("-- Ligahinweise");
    var rig = new Rig(Files.createTempDirectory("ziel"), Files.createTempDirectory("log").resolve("Client.txt"), true);
    rig.app.allowUpdates(false);
    rig.zone("G1_1", 1, 5);
    rig.rise("Probe", "Mercenary", 2, 3);
    rig.zone("G1_2", 2, 6);
    rig.click("Kann warten: 3");
    rig.has(true, "Varric befreien Liga");
    rig.click("Ligahinweise ausblenden");
    rig.has(false, "Varric befreien");
    is(!done(rig, "G1_2/Varric befreien"), "Ausblenden erledigt nichts");
    ask(rig, "Varric", "Varric befreien");
    rig.click("Varric befreien");
    rig.click("Verfolgen");
    station(rig, "Ausgeblendet, aber ausdrücklich gewählt", "Dein Ziel: Varric", "Varric befreien", "Clearfell  ·  Dein Ziel", "Varric befreien", "Der Hauptweg führt hier auch nach The Grelwood.");
    is(again(rig).app.progress().isLeagueHidden(), "Die Wahl gilt auch nach dem Neustart");
    rig.line("Async connecting to fra.login.pathofexile2.com:21267");
    rig.zone("G1_1", 1, 71);
    rig.line(": Zweite (Ranger) is now level 2");
    is(!rig.app.progress().isLeagueHidden(), "und nur für diese Figur");
  }

  // ---------- Ein echter Abend ----------

  /**
   * Der Abend, aus dem dieser ganze Auftrag kommt, Zeile für Zeile. Nur die Wahl des Ziels und das Mitnehmen sind ergänzt. Mit „=“ steht dabei,
   * was klein zu sehen sein muss, mit „?“ ein Satz, der groß dasteht. Danach einmal alles ohne Ziel, dafür gelten die Zeilen mit „~“.
   */
  private static void evening() throws Exception {
    System.out.println("-- Ein echter Abend");
    for (boolean aims : new boolean[] {true, false}) {
      var log = Files.createTempDirectory("log").resolve("Client.txt");
      var data = Files.createTempDirectory("ziel");
      var game = new java.util.ArrayList<String>();
      var own = new java.util.ArrayList<String>();
      Files.writeString(log, "");
      var rig = new Rig(data, log, true);
      rig.app.allowUpdates(false);
      for (String line : Files.readAllLines(Path.of("test/abend.txt"))) {
        if (line.isBlank() || line.startsWith("#")) continue;
        String text = line.substring(Math.min(9, line.length()));
        if (line.startsWith("= ") || line.startsWith("? ") || line.startsWith("~ ")) {
          if (aims == line.startsWith("~ ")) continue;
          rig.app.refresh();
          if (line.startsWith("? ")) {
            rig.has(true, line.substring(2));
            continue;
          }
          String[] wanted = line.substring(2).split(" \\| ?", -1);
          var brief = small(rig);
          is(brief.get(0).contains("  ·  " + wanted[0]) && brief.get(1).startsWith(wanted[1]) && (wanted[2].isEmpty() ? brief.size() == 2 : brief.subList(2, wanted.length).equals(List.of(wanted).subList(2, wanted.length))), "Um " + game.getLast().substring(11, 19) + ": " + brief);
          continue;
        }
        if (text.startsWith("!")) {
          if (!aims && (text.startsWith("!verfolgen") || text.startsWith("!abstecher"))) continue;
          own.add("2026/12/20 " + line.substring(0, 8) + "\t" + text);
          rig.app.hero().add(new Entry("2026/12/20 " + line.substring(0, 8), text));
          continue;
        }
        String whole = "2026/12/20 " + line.substring(0, 8) + " 1 abc [INFO Client 1] " + text;
        game.add(whole);
        Files.writeString(log, whole + "\r\n", java.nio.file.StandardOpenOption.APPEND);
        rig.app.tick();
      }
      is(aim(rig).equals(aims ? CROWBELL : "") && done(rig, SKULL) && !done(rig, CROWBELL) && !done(rig, LUTE), "Am Ende des Abends: Schädel benutzt, beide Bücher offen, Ziel „" + aim(rig) + "“");
      if (!aims) is(rig.app.route().lead().title().equals("Eingang zu Ogham Village finden") && rig.app.route().lead().isMain(), "Ohne Ziel steht danach der Hauptweg da");
      show(rig, "Ende des Abends" + (aims ? "" : ", ohne Ziel"));
      // Beim nächsten Start liest Vadem denselben Abend aus dem Log und dem eigenen Verlauf.
      var later = Files.createTempDirectory("ziel");
      Files.write(later.resolve("verlauf.txt"), own);
      Files.copy(data.resolve("einstellungen.txt"), later.resolve("einstellungen.txt"));
      var next = new Rig(later, log, true);
      is(aim(next).equals(aim(rig)) && next.app.route().lead().title().equals(rig.app.route().lead().title()) && next.app.hero().level() == 10, "Am nächsten Tag geht es genauso weiter: " + next.app.route().lead().title());
    }
  }

  // ---------- Fenster ----------

  /** Unter Linux meldet der Bildschirm eine neue Lage erst kurz danach zurück. */
  private static boolean isAt(Rig rig, int x, int y) throws Exception {
    Thread.sleep(300);
    var at = rig.app.guideWindow().window().bounds();
    return at.x == x && at.y == y;
  }

  private static void drag(Rig rig, String place, int x, int y) throws Exception {
    rig.app.guideWindow().window().moveTo(new java.awt.Point(x, y));
    is(isAt(rig, x, y), "Verschoben nach " + x + ", " + y);
    rig.app.savePlace(place, rig.app.guideWindow().window());
  }

  private static void places() throws Exception {
    System.out.println("-- Zwei Plätze");
    var rig = upTo("Probe", 10);
    drag(rig, "anleitung", 40, 60);
    rig.click("platz");
    Thread.sleep(300);
    is(rig.app.guideWindow().window().bounds().x > 900, "Der zweite Platz ist am Anfang am rechten Rand");
    drag(rig, "anleitung2", 700, 300);
    rig.click("platz");
    is(isAt(rig, 40, 60), "Zurück am ersten Platz");
    rig.click("klein");
    rig.click("platz");
    is(isAt(rig, 700, 300), "Der zweite Platz ist gemerkt, auch verkleinert");
    is(isAt(again(rig), 700, 300), "Nach dem Neustart steht das Fenster, wo es zuletzt stand");
  }

  /** In jedem Akt: Alles Freiwillige lässt sich verfolgen, führt von überall her irgendwohin und klingt nie wie die Hauptquest. */
  private static void everyAct() throws Exception {
    System.out.println("-- Jedes Ziel in jedem Akt");
    var first = upTo("Probe", 10);
    int goals = 0;
    var lost = new java.util.ArrayList<String>();
    for (var goal : first.app.guide().sections().stream().flatMap(s -> s.steps().stream()).filter(Guide.Step::isChoice).map(first.app.guide()::goalOf).distinct().toList()) {
      goals++;
      var progress = new Progress(first.app.guide());
      var route = new Route(first.app.guide(), progress);
      progress.accept("2026/12/27 10:00:00", "Generating level 1 area \"G1_1\" with seed 5", "");
      progress.accept("2026/12/27 10:00:01", "!verfolgen " + goal.key(), "");
      int at = 0;
      boolean reached = false;
      for (var section : first.app.guide().sections()) {
        if (!section.isPlace() || section.act() >= Atlas.ACT || section.act() > goal.section().act()) continue;
        progress.accept("2026/12/27 10:" + String.format("%02d:%02d", ++at / 60, at % 60), "Generating level 5 area \"" + section.id() + "\" with seed 6", "");
        if (progress.aim() == null) break;
        var lead = route.lead();
        Checks.check0(lead != null && !lead.title().isBlank() && !lead.title().contains("  "), "Kein Titel für " + goal.key() + " in " + section.id());
        Checks.check0(lead.isMain() == lead.step().isStory(), goal.key() + " in " + section.id() + " klingt falsch: " + lead);
        reached |= lead.kind() == Lead.Kind.AIM;
        for (var one : first.app.guide().chain(goal)) if (section.id().equals(one.section().id()) && progress.isVisible(one)) reached = true;
      }
      if (!reached && progress.aim() != null) lost.add(goal.key());
      if (shows) System.out.println("    " + goal.key() + ": Für " + first.app.guide().nameOf(goal) + ", " + goal.gain());
    }
    is(lost.isEmpty(), "Vadem führt zu jedem davon, nur nicht zu: " + lost);
    is(goals > 100, goals + " Ziele von Akt 1 bis 6");
  }
}
