package vadem;

import java.awt.EventQueue;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.zip.DeflaterOutputStream;

/** Mehrere Charaktere und das Einlesen: Niemand bekommt, was einem anderen gehört, und nichts verschwindet unbemerkt. */
public class RosterTest {
  private static final String LOGIN = "Async connecting to fra.login.pathofexile2.com:21267";
  private static final String AMULET = "Item Class: Amulets\nRarity: Rare\nBrood Locket\nAmber Amulet\n--------\nItem Level: 15\n--------\n+30 to maximum Life\n";
  private static Path folder;
  private static int rigs;

  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    Files.createDirectories(Shots.OUT);
    folder = Files.createTempDirectory("figuren");
    EventQueue.invokeAndWait(() -> {
      try {
        unknown();
        denied();
        chosen();
        sameName();
        guessed();
        restarted();
        lateName();
        strangers();
        points();
        preview();
        undo();
        gaps();
        nothingWorn();
        foreign();
        notes();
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
    var rig = new Rig(folder.resolve(name), folder.resolve(name + ".txt"), true);
    rig.app.allowUpdates(false);
    rig.app.allowItems(true);
    return rig;
  }

  /** Dasselbe Log und derselbe Datenordner nach einem Neustart. Der alte Ordner bleibt gesperrt, deshalb eine Kopie. */
  private static Rig again(Rig rig) throws Exception {
    String name = "rig" + ++rigs;
    var from = rig.data;
    var to = folder.resolve(name);
    Files.createDirectories(to);
    for (String file : List.of("verlauf.txt", "einstellungen.txt")) if (Files.exists(from.resolve(file))) Files.copy(from.resolve(file), to.resolve(file));
    return new Rig(to, rig.log, true);
  }

  private static List<String> journal(Rig rig) throws Exception {
    return Files.readAllLines(rig.data.resolve("verlauf.txt"));
  }

  private static String names(Rig rig) {
    return String.join(", ", rig.app.session().roster().named().stream().map(h -> h.name() + " " + h.level()).toList());
  }

  /** Talvi spielt sich durch Akt 1 und steht am Ende in Akt 2 in der Stadt. */
  private static Rig talvi() throws Exception {
    var rig = rig();
    rig.line(LOGIN);
    rig.zone("G1_1", 1, 5);
    rig.rise("Talvi", "Ranger", 2, 20);
    rig.zone("G1_15", 15, 6);
    rig.zone("G2_1", 16, 7);
    rig.zone("G2_town", 30, 1);
    return rig;
  }

  // ---------- Wer spielt? ----------

  private static void unknown() throws Exception {
    System.out.println("-- Eine Figur, die Vadem noch nie gesehen hat");
    var rig = talvi();
    rig.app.own().wear(GearCheck.Place.AMULET, new Item(AMULET));
    rig.line(LOGIN);
    rig.zone("G2_town", 30, 1);
    rig.zone("G2_8", 28, 44);
    rig.app.own().setGoal("projectiles15");
    rig.has(false, "Spielst du jetzt");
    rig.line(": Korben (Blood Mage) is now level 33");
    rig.has(true, "Spielst du jetzt Korben? Korben ist gerade auf Level 33 aufgestiegen. Vadem kennt den Namen noch nicht und rechnet mit Talvi.");
    Shots.save(Shots.shot(rig.app, false), "figur-frage");
    same("Talvi 20", names(rig), "Vor der Antwort gibt es keine neue Figur");
    Checks.check(journal(rig).stream().noneMatch(l -> l.contains("Korben")), "Der Name steht noch nirgends");
    Checks.check(again(rig).texts().toString().contains("Spielst du jetzt Korben?"), "Nach einem Neustart steht die Frage wieder da");
    rig.click("Ja");
    rig.has(false, "Spielst du jetzt");
    same("Korben 33, Talvi 20", names(rig), "Danach sind es zwei");
    same("Blood Mage", rig.app.hero().type(), "Klasse mit Leerzeichen");
    same("G2_8", rig.app.progress().zone, "Die Sitzung gehört jetzt Korben");
    same("projectiles15", rig.app.own().goal(), "Was in der Sitzung gewählt wurde, auch");
    Checks.check(rig.app.own().worn(GearCheck.Place.AMULET) == null, "Talvis Amulett bleibt bei ihr");
    for (var one : List.of(rig, again(rig))) {
      one.line(LOGIN);
      one.zone("G2_1", 16, 7);
      same("Talvi", one.app.hero().name(), "Zurück bei Talvi");
      same("G2_1", one.app.progress().zone, "Sie weiß nichts von Korbens Gebieten");
      Checks.check(!one.app.progress().wasVisited("G2_8") && one.app.own().goal().isEmpty() && one.app.own().worn(GearCheck.Place.AMULET) != null, "und nichts von seinem Ziel, das Amulett ist da");
      one.line(LOGIN);
      one.zone("G2_8", 28, 44);
      same("Korben 33", one.app.hero().name() + " " + one.app.hero().level(), "Und wieder bei Korben");
    }
    // Das Spiel hat sein Log geleert: Alles steht noch im eigenen Verlauf.
    Files.writeString(rig.log, "");
    same("Korben 33, Talvi 20", names(again(rig)), "Auch ohne das alte Log");
  }

  private static void denied() throws Exception {
    System.out.println("-- Es war ein Mitspieler");
    var rig = talvi();
    rig.line(LOGIN);
    rig.zone("G2_town", 30, 1);
    rig.line(": Mitspieler (Monk) is now level 12");
    rig.click("Nein, ein Mitspieler");
    rig.has(false, "Spielst du jetzt");
    rig.line(": Mitspieler (Monk) is now level 13");
    rig.has(false, "Spielst du jetzt");
    same("Talvi 20", names(rig), "Es bleibt bei Talvi");
    Checks.check(journal(rig).stream().noneMatch(l -> l.contains("Mitspieler")), "Sein Name wird nicht gespeichert");
    rig.rise("Talvi", "Ranger", 21, 21);
    rig.line(": Mitspieler (Monk) is now level 14");
    same("Talvi 21", names(rig), "Talvi steigt auf, der andere zählt nicht");

    var other = talvi();
    other.line(LOGIN);
    other.zone("G2_town", 30, 1);
    other.line(": Mitspieler (Monk) is now level 12");
    other.has(true, "Spielst du jetzt Mitspieler?");
    other.line(": Mitspieler has left the area.");
    other.has(false, "Spielst du jetzt");
    var sure = talvi();
    sure.line(": Mitspieler (Monk) is now level 12");
    sure.has(false, "Spielst du jetzt");
  }

  private static void chosen() throws Exception {
    System.out.println("-- Von Hand gewählt");
    var rig = rig();
    rig.line(LOGIN);
    rig.zone("G1_1", 1, 5);
    rig.rise("Talvi", "Ranger", 2, 2);
    rig.line(LOGIN);
    rig.zone("G1_1", 1, 6);
    rig.rise("Korben", "Witch", 2, 3);
    rig.zone("G1_town", 15, 1);
    rig.zone("G1_2", 2, 7);
    rig.line(LOGIN);
    rig.app.remember("charakter Talvi");
    rig.app.refresh();
    same("Talvi 2, Korben 3", names(rig), "Vor dem ersten Gebiet zieht nichts um");
    same("G1_1", rig.app.progress().zone, "Talvi steht, wo sie war");
    rig.zone("G1_town", 15, 1);
    same("Talvi", rig.app.hero().name(), "Die Wahl gilt auch für das erste Gebiet");
    rig.has(false, "Vermutlich");
    rig.app.remember("charakter Korben");
    rig.app.refresh();
    same("Korben, G1_town", rig.app.hero().name() + ", " + rig.app.progress().zone, "Danach verschiebt die Wahl die laufende Sitzung");
    Checks.check(rig.app.progress().wasVisited("G1_2"), "Korbens frühere Sitzung ist noch da");
    same("Korben 3, Talvi 2", names(again(rig)), "Nach dem Neustart dasselbe");
  }

  private static void sameName() throws Exception {
    System.out.println("-- Gelöscht und mit demselben Namen neu angelegt");
    var rig = talvi();
    rig.app.own().wear(GearCheck.Place.AMULET, new Item(AMULET));
    // Mit Level 20 zurück nach The Riverbank ist noch dieselbe.
    rig.line(LOGIN);
    rig.zone("G1_1", 1, 800);
    rig.line(": Talvi (Ranger) is now level 21");
    same("Talvi 21", names(rig), "Zu Besuch in The Riverbank ist sie noch dieselbe");
    Checks.check(rig.app.progress().wasVisited("G2_1") && rig.app.own().worn(GearCheck.Place.AMULET) != null, "Ihr Stand ist da");
    rig.line(LOGIN);
    rig.zone("G1_1", 1, 999);
    rig.line(": Talvi (Ranger) is now level 2");
    for (var one : List.of(rig, again(rig))) {
      same("The Bloated Miller töten", one.app.route().next().title(), "Die neue Talvi fängt vorn an");
      same("Talvi 2", names(one), "Die alte gibt es nicht mehr");
      Checks.check(one.app.own().worn(GearCheck.Place.AMULET) == null, "Und nichts von deren Ausrüstung");
      same(1, one.app.progress().pointsToSpend(), "Freie Punkte");
    }
  }

  private static void guessed() throws Exception {
    System.out.println("-- Nur vermutet");
    var rig = rig();
    rig.line(LOGIN);
    rig.zone("G1_1", 1, 5);
    rig.rise("Talvi", "Ranger", 2, 3);
    rig.zone("G1_2", 2, 6);
    rig.line(LOGIN);
    rig.zone("G1_1", 1, 7);
    rig.rise("Korben", "Warrior", 2, 7);
    rig.zone("G1_town", 15, 1);
    rig.has(false, "Vermutlich");
    rig.line(LOGIN);
    rig.zone("G1_town", 15, 1);
    rig.has(true, "Vermutlich Korben, Level 7");
    rig.app.own().setGoal("projectiles15");
    rig.app.showItem(Copied.of(AMULET));
    rig.click("Trage ich");
    rig.has(true, "Spielst du gerade Korben? Das Spiel nennt beim Einloggen keinen Namen, deshalb vermutet Vadem es nur.");
    Checks.check(rig.app.own().worn(GearCheck.Place.AMULET) == null, "Vor der Antwort ist nichts gespeichert");
    Shots.save(Shots.shot(rig.app, false), "figur-vermutet");
    rig.click("Nein, Talvi");
    same("Talvi", rig.app.hero().name(), "Jetzt steht fest, wer spielt");
    rig.has(false, "Vermutlich");
    Checks.check(rig.app.own().worn(GearCheck.Place.AMULET) != null && rig.app.own().goal().equals("projectiles15"), "Amulett und Ziel gehören Talvi");
    rig.app.remember("charakter Korben");
    Checks.check(rig.app.own().worn(GearCheck.Place.AMULET) == null && rig.app.own().goal().isEmpty(), "Korben hat davon nichts");

    // Ohne Antwort klärt es der nächste Aufstieg, und was dazukam, zieht mit um.
    rig.line(LOGIN);
    rig.zone("G1_town", 15, 1);
    rig.has(true, "Vermutlich Korben");
    rig.app.own().changeWeapon(1);
    String chosen = rig.app.own().weapon();
    rig.line(": Talvi (Ranger) is now level 4");
    same("Talvi, " + chosen, rig.app.hero().name() + ", " + rig.app.own().weapon(), "Der Aufstieg nennt den Namen, die Wahl zieht mit");
    // Auch ein Tod nennt ihn.
    rig.line(LOGIN);
    rig.zone("G1_town", 15, 1);
    rig.has(true, "Vermutlich Talvi");
    rig.line(": Korben has been slain.");
    rig.has(true, "Korben, Level 7");
    rig.has(false, "Vermutlich");
    // Ein Klick in der Kopfzeile bestätigt es auch.
    rig.line(LOGIN);
    rig.zone("G1_town", 15, 1);
    rig.click("Vermutlich Korben");
    rig.click("Ja, ich spiele Korben");
    rig.has(false, "Vermutlich");

    var alone = talvi();
    alone.line(LOGIN);
    alone.zone("G2_town", 30, 1);
    alone.has(false, "Vermutlich");
    alone.app.showItem(Copied.of(AMULET));
    alone.click("Trage ich");
    Checks.check(alone.app.own().worn(GearCheck.Place.AMULET) != null, "Bei nur einer bekannten Figur fragt Vadem nicht");
  }

  private static Item boots(Rig rig) {
    return rig.app.own().worn(GearCheck.Place.BOOTS);
  }

  /** Zwischen zwei Sitzungen vergeht hier echte Zeit, denn eigene Einträge bekommen die Uhrzeit des PCs. Alba trägt schon ein Paar Stiefel. In einer neuen Sitzung, in der noch kein Name fiel, bestätigt der Spieler ein anderes. */
  private static Rig newBoots() throws Exception {
    var rig = rig();
    rig.zone("G1_1", 1, 11);
    rig.line(": Alba (Ranger) is now level 5");
    rig.zone("G1_town", 15, 1);
    rig.app.own().wear(GearCheck.Place.BOOTS, new Item(GearTest.BARE_BOOTS));
    Thread.sleep(1100);
    rig.line(LOGIN);
    rig.zone("G1_town", 15, 1);
    rig.app.showItem(Copied.of(GearTest.BOOTS));
    rig.click("Trage ich");
    return rig;
  }

  /** Bestätigt, neu gestartet, und erst dann nennt das Spiel einen Namen. */
  private static void restarted() throws Exception {
    System.out.println("-- Zwischen Bestätigung und Name liegt ein Neustart");
    String fresh = new Item(GearTest.BOOTS).name();
    String old = new Item(GearTest.BARE_BOOTS).name();
    for (int restarts = 0; restarts < 3; restarts++) {
      var yes = newBoots();
      for (int i = 0; i < restarts; i++) yes = again(yes);
      yes.line(": Beta (Monk) is now level 6");
      yes.click("Ja");
      yes = again(yes);
      same("Beta " + fresh, yes.app.hero().name() + " " + boots(yes).name(), "Ja nach " + restarts + " Neustarts: Die Stiefel gehören Beta");
      yes.line(LOGIN);
      yes.zone("G1_1", 1, 11);
      same("Alba " + old, yes.app.hero().name() + " " + boots(yes).name(), "Alba trägt wieder ihre alten");

      var no = newBoots();
      for (int i = 0; i < restarts; i++) no = again(no);
      no.line(": Beta (Monk) is now level 6");
      no.click("Nein, ein Mitspieler");
      no.line(": Alba (Ranger) is now level 6");
      no = again(no);
      same("Alba 6 " + fresh, names(no) + " " + boots(no).name(), "Nein: Es war Alba, sie trägt die neuen");
      String settings = Files.readString(no.data.resolve("einstellungen.txt"));
      Checks.check(!settings.contains("Beta") && !settings.contains("vorlaeufig.") && !settings.contains("sitzung="), "Vom Mitspieler steht nichts in den Einstellungen, und nichts ist mehr vorläufig");
    }

    // Beta stieg auf, während Vadem aus war. Die Frage und die Antwort kommen erst danach.
    var off = newBoots();
    Files.writeString(off.log, Hero.TIME.format(java.time.LocalDateTime.now().plusSeconds(1)) + " 1 abc [INFO Client 1] : Beta (Monk) is now level 6\r\n", java.nio.file.StandardOpenOption.APPEND);
    off = again(off);
    off.click("Ja");
    same("Beta " + fresh, off.app.hero().name() + " " + boots(off).name(), "Aufgestiegen, während Vadem aus war");

    // Kein Name bis zum nächsten Einloggen: Es bleibt bei der Vermutung, und die nächste Sitzung nimmt nichts davon mit.
    var none = newBoots();
    Thread.sleep(1100);
    none.line(LOGIN);
    none.zone("G1_town", 15, 1);
    none.app.own().setGoal("projectiles15");
    none = again(none);
    none.line(": Beta (Monk) is now level 6");
    none.click("Ja");
    Checks.check(boots(none) == null && none.app.own().goal().equals("projectiles15"), "Beta bekommt nur, was in der eigenen Sitzung dazukam");
    none.line(LOGIN);
    none.zone("G1_1", 1, 11);
    Checks.check(boots(none).name().equals(fresh) && none.app.own().goal().isEmpty(), "Was in der Sitzung davor war, bleibt bei Alba");

    // Abgebrochen: angesehen, aber nicht bestätigt.
    var look = newBoots();
    look.app.showItem(Copied.of(RosterTest.AMULET));
    look = again(look);
    look.line(": Beta (Monk) is now level 6");
    look.click("Ja");
    Checks.check(look.app.own().worn(GearCheck.Place.AMULET) == null, "Nur angesehen zählt für niemanden");

    // Noch gar kein Name: Der neue Charakter ist einer von mehreren, und Vadem kennt ihn erst nach dem Neustart.
    var nameless = talvi();
    nameless.line(LOGIN);
    nameless.zone("G1_1", 1, 77);
    nameless.app.own().wear(GearCheck.Place.BOOTS, new Item(GearTest.BOOTS));
    nameless = again(nameless);
    nameless.rise("Beta", "Monk", 2, 2);
    nameless = again(nameless);
    same("Beta " + fresh, nameless.app.hero().name() + " " + boots(nameless).name(), "Ohne Namen gezeigt, nach dem Neustart benannt");
  }

  /** Vor dem ersten Namen loggt sich der Spieler noch einmal in dieselbe Instanz ein. Danach darf Vadem nicht sicher sein, dass Alba spielt. */
  private static void lateName() throws Exception {
    System.out.println("-- Der Name fällt erst nach dem zweiten Einloggen");
    String fresh = new Item(GearTest.BOOTS).name();
    for (boolean restart : new boolean[] {false, true}) {
      var rig = newBoots();
      rig.zone("G1_4", 5, 222);
      Thread.sleep(1100);
      rig.line(LOGIN);
      rig.zone("G1_4", 5, 222);
      if (restart) rig = again(rig);
      rig.line(": Beta (Monk) is now level 6");
      rig.has(true, "Spielst du jetzt Beta?");
      rig.click("Ja");
      same("Beta " + fresh, rig.app.hero().name() + " " + boots(rig).name(), "Beide Sitzungen gehören Beta");
      Checks.check(rig.app.progress().wasVisited("G1_4"), "Auch das Gebiet");
      rig.line(LOGIN);
      rig.zone("G1_1", 1, 11);
      Checks.check(!rig.app.progress().wasVisited("G1_4"), "Alba weiß davon nichts");
      // Gegenprobe: Kennt Vadem die Instanz aus einer sicheren Sitzung, bleibt es sicher.
      rig.line(LOGIN);
      rig.zone("G1_1", 1, 11);
      rig.line(": Mitspieler (Witch) is now level 40");
      rig.has(false, "Spielst du jetzt Mitspieler?");
    }
  }

  private static void strangers() throws Exception {
    System.out.println("-- Namen anderer Spieler");
    var rig = rig();
    rig.zone("G1_1", 1, 5);
    rig.line(": Kumpel (Monk) is now level 2");
    rig.line(": Talvi (Ranger) is now level 2");
    same("Kumpel", rig.app.hero().name(), "Steigt ein Mitspieler zuerst auf, hält Vadem ihn für die eigene Figur");
    rig.line(": Kumpel has left the area.");
    same("Talvi 2", names(rig), "Bis er das Gebiet verlässt");
    rig.line(": Kumpel has been slain.");
    rig.line(": Fremde (Witch) is now level 40");
    Checks.check(journal(rig).stream().noneMatch(l -> l.contains("Kumpel") || l.contains("Fremde")) && journal(rig).stream().anyMatch(l -> l.contains("Talvi")), "Im Verlauf steht nur Talvi");
    Files.writeString(rig.log, "");
    same("Talvi 2", names(again(rig)), "Auch der Verlauf allein kennt sie");

    // Ein Verlauf aus Version 1.9 wird beim ersten Start sauber.
    var data = folder.resolve("alt");
    Files.createDirectories(data);
    var log = Files.writeString(folder.resolve("alt.txt"), "2026/12/22 13:00:00 1 abc [DEBUG Client 1] Generating level 2 area \"G1_2\" with seed 9\r\n");
    Files.write(data.resolve("verlauf.txt"), List.of("2026/12/22 12:00:00\tGenerating level 1 area \"G1_1\" with seed 5", "2026/12/22 12:01:00\t: Talvi (Ranger) is now level 2",
        "2026/12/22 12:02:00\t: Fremde (Witch) is now level 9", "2026/12/22 12:03:00\t: Fremde has been slain.", "2026/12/22 12:04:00\t: Talvi has been slain.", "2026/12/22 12:05:00\t!haken G1_1/The Bloated Miller töten"));
    var old = new Rig(data, log, true);
    same("Talvi 2", names(old), "Alter Verlauf");
    same(5, journal(old).size(), "Ohne die Fremde, sonst fehlt nichts");
    Checks.check(journal(old).stream().noneMatch(l -> l.contains("Fremde")), "Ihr Name ist weg");
  }

  private static void points() throws Exception {
    System.out.println("-- Freie Punkte nach einer Lücke");
    var rig = rig();
    rig.zone("G1_1", 1, 5);
    rig.rise("Talvi", "Ranger", 2, 5);
    rig.has(true, "4 Punkte frei");
    rig.line(": Talvi (Ranger) is now level 9");
    rig.has(true, "Punkte unklar");
    rig.has(false, "Punkte frei");
    Checks.check(rig.app.advice().tips().stream().noneMatch(t -> t.topic() == Advice.Topic.TREE), "Kein Tipp mit einer falschen Zahl");
    rig.click("Punkte unklar");
    rig.has(true, "Im Spiel zeigt es dir die Taste P.");
    Shots.save(Shots.shot(rig.app, false), "punkte-unklar");
    rig.click("Alle verteilt");
    rig.has(false, "Punkte unklar");
    rig.has(false, "Punkte frei");
    rig.line(": Talvi (Ranger) is now level 10");
    rig.has(true, "1 Punkt frei");
    rig.line("Successfully allocated passive skill id: projectiles15, name: Projectile Damage");
    rig.has(false, "Punkt frei");
    rig.has(false, "Punkte unklar");
    same(0, again(rig).app.progress().freePoints(), "Nach dem Neustart noch richtig");
    // Eine zweite Lücke darf die Punkte der ersten nicht noch einmal abziehen.
    rig.line(": Talvi (Ranger) is now level 14");
    rig.click("Punkte unklar");
    rig.click("Alle verteilt");
    rig.line(": Talvi (Ranger) is now level 15");
    rig.has(true, "1 Punkt frei");

    System.out.println("-- Punkte, die nur für ein Waffenset gelten");
    var sets = rig();
    sets.zone("G1_1", 1, 5);
    sets.rise("Talvi", "Ranger", 2, 4);
    sets.line(": You have received 2 Passive Skill Points.");
    sets.line(": You have received 2 Weapon Set Passive Skill Points.");
    same(5, sets.app.progress().freePoints(), "Drei Level und ein Buch");
    var ids = sets.app.tree().nodes().stream().filter(n -> n.type().isEmpty()).limit(8).map(Tree.Node::id).toList();
    for (String id : ids.subList(0, 7)) sets.line("Successfully allocated passive skill id: " + id + ", name: Attribute");
    same(0, sets.app.progress().freePoints(), "Zwei davon gelten nur für ein Waffenset, frei ist keiner mehr");
    sets.line(": Talvi (Ranger) is now level 5");
    same(1, sets.app.progress().freePoints(), "Der nächste Aufstieg bringt trotzdem wieder einen");
    same(1, again(sets).app.progress().freePoints(), "Auch nach einem Neustart");
    sets.line("Successfully allocated passive skill id: " + ids.getLast() + ", name: Attribute");
    same(0, sets.app.progress().freePoints(), "Verteilt ist er weg");
  }

  // ---------- Einlesen ----------

  private static String code(int level) throws Exception {
    var out = new ByteArrayOutputStream();
    try (var zip = new DeflaterOutputStream(out)) {
      zip.write(Files.readString(Path.of("test/charakter.xml")).replaceFirst("level=\"14\"", "level=\"" + level + "\"").getBytes(StandardCharsets.UTF_8));
    }
    return Base64.getUrlEncoder().encodeToString(out.toByteArray());
  }

  /** Level 16, 17 verteilte Punkte, ein Bonus vom Spiel gemeldet und einer selbst abgehakt, ein Amulett gezeigt. */
  private static Rig known() throws Exception {
    var rig = rig();
    rig.zone("G1_1", 1, 5);
    rig.rise("Talvi", "Ranger", 2, 16);
    rig.zone("G1_15", 15, 7);
    rig.line(": Talvi has received +20 to maximum Life.");
    for (int i = 1; i <= 17; i++) rig.line("Successfully allocated passive skill id: projectiles" + i + ", name: Projectile Damage");
    rig.app.own().wear(GearCheck.Place.AMULET, new Item(AMULET));
    return rig;
  }

  private static Guide.Step bonus(Rig rig, String title) {
    return rig.app.route().bonuses().stream().filter(s -> s.title().contains(title)).findFirst().orElseThrow();
  }

  private static void preview() throws Exception {
    System.out.println("-- Vorschau: neu, ersetzt, fällt weg, bleibt");
    var rig = known();
    var app = rig.app;
    app.guideWindow().showCharacter(Copied.of(code(16)));
    rig.has(true, "Seitdem kann sich etwas geändert haben. Was gilt, wo sich beide widersprechen?");
    rig.has(true, "Neu 9 Teile deiner Ausrüstung");
    rig.has(true, "Fällt weg Amulett: Brood Locket. Im Code ist der Platz leer.");
    rig.has(true, "Ersetzt Passivbaum: bisher 17 Punkte, im Code 15");
    rig.has(true, "Das Spiel hat den Bonus gemeldet.");
    Shots.save(Shots.shot(app, true), "einlesen-gruppen");
    rig.click("Was Vadem weiß");
    rig.has(false, "Fällt weg");
    rig.has(false, "Ersetzt");
    rig.has(true, "Bleibt Amulett: Brood Locket");
    rig.has(true, "Passivbaum mit 17 Punkten");
    Shots.save(Shots.shot(app, true), "einlesen-behalten");
    rig.click("Für Talvi übernehmen");
    Checks.check(app.own().worn(GearCheck.Place.AMULET) != null && app.own().worn(GearCheck.Place.BOOTS) != null, "Das Amulett ist noch da, die Stiefel sind neu");
    same(17, app.progress().passives().size(), "Der Baum bleibt, Punkte");
    Checks.check(app.progress().isDone(bonus(rig, "Candlemass")) && app.progress().isDone(bonus(rig, "Beira")), "Ein Bonus bleibt, einer kommt dazu");

    // Ein älterer Code füllt von selbst nur Lücken, ein neuerer gilt ohne Rückfrage.
    var older = known();
    older.app.guideWindow().showCharacter(Copied.of(code(14)));
    older.has(true, "Er ist von Level 14, du bist schon Level 16.");
    older.has(true, "Bleibt Amulett: Brood Locket");
    older.click("Der Code");
    older.has(true, "Fällt weg Amulett: Brood Locket.");
    older.click("Verwerfen");
    Checks.check(older.app.own().worn(GearCheck.Place.AMULET) != null && older.app.own().takenAt() == 0 && older.app.progress().passives().size() == 17, "Verwerfen ändert nichts");
    var newer = known();
    newer.app.guideWindow().showCharacter(Copied.of(code(18)));
    newer.has(false, "Was gilt, wo sich beide widersprechen?");
    newer.has(true, "Fällt weg Amulett: Brood Locket.");
    newer.click("Für Talvi übernehmen");
    Checks.check(newer.app.own().isBare(GearCheck.Place.AMULET) && newer.app.progress().passives().size() == 15, "Ein Code vom anderen PC ersetzt, was hier noch alt war");
    Checks.check(newer.app.progress().isDone(bonus(newer, "Candlemass")), "Nur was das Spiel gemeldet hat, bleibt immer");

    // Ein eigener Haken kann falsch gewesen sein, aber auch das steht vorher da.
    var ticked = rig();
    ticked.zone("G1_1", 1, 5);
    ticked.rise("Talvi", "Ranger", 2, 14);
    ticked.zone("G1_15", 15, 7);
    ticked.app.remember("haken " + bonus(ticked, "Candlemass").key());
    ticked.app.guideWindow().showCharacter(Copied.of(code(14)));
    ticked.has(true, "gilt wieder als offen. Im Code fehlt er.");
    ticked.click("Für Talvi übernehmen");
    Checks.check(ticked.app.progress().isOpen(bonus(ticked, "Candlemass")), "Danach ist er offen");
    ticked.zone("G1_town", 15, 1);
    ticked.zone("G1_15", 15, 8);
    ticked.line(": Talvi has received +20 to maximum Life.");
    Checks.check(ticked.app.progress().isDone(bonus(ticked, "Candlemass")), "Meldet das Spiel ihn später, zählt er wieder");

    var same = rig();
    same.zone("G1_4", 5, 1);
    same.line(": Talvi (Ranger) is now level 14");
    same.app.guideWindow().showCharacter(Copied.of(code(14)));
    same.click("Für Talvi übernehmen");
    same.app.guideWindow().showCharacter(Copied.of(code(14)));
    same.has(true, "Vadem weiß schon alles, was im Code steht.");
    same.has(false, "Was gilt, wo sich beide widersprechen?");
  }

  private static void undo() throws Exception {
    System.out.println("-- Letztes Einlesen zurücknehmen");
    var rig = known();
    var app = rig.app;
    var beira = bonus(rig, "Beira");
    app.own().changeWeapon(1);
    String weapon = app.own().weapon();
    app.guideWindow().show(GuideWindow.Tab.HERO, GuideWindow.IMPORT);
    rig.has(false, "zurücknehmen");
    app.guideWindow().showCharacter(Copied.of(code(18)));
    rig.click("Für Talvi übernehmen");
    Checks.check(app.progress().isDone(beira) && app.progress().passives().size() == 15 && !app.own().skills().isEmpty(), "Übernommen");
    // Danach zeigt der Spieler neue Stiefel und steigt auf. Beides muss bleiben.
    app.own().wear(GearCheck.Place.BOOTS, new Item(GearTest.BOOTS));
    rig.line(": Talvi (Ranger) is now level 17");
    var restarted = again(rig);
    for (var one : List.of(rig, restarted)) {
      one.app.guideWindow().show(GuideWindow.Tab.HERO, GuideWindow.IMPORT);
      one.has(true, "Zuletzt auf Level 18 eingelesen.");
      if (one == rig) Shots.save(Shots.shot(app, false), "einlesen-zurueck");
      one.click("Letztes Einlesen zurücknehmen");
      same("Brood Locket", one.app.own().worn(GearCheck.Place.AMULET).name(), "Das Amulett ist wieder da");
      same(new Item(GearTest.BOOTS).name(), one.app.own().worn(GearCheck.Place.BOOTS).name(), "Die danach gezeigten Stiefel bleiben");
      Checks.check(one.app.own().worn(GearCheck.Place.HELMET) == null && !one.app.own().isBare(GearCheck.Place.HELMET), "Der Helm ist wieder unbekannt");
      Checks.check(one.app.own().skills().isEmpty() && one.app.own().weapon().equals(weapon), "Skills und Waffenart wie vorher");
      same(17, one.app.progress().passives().size(), "Punkte im Passivbaum");
      Checks.check(!one.app.progress().isDone(beira), "Der Haken aus dem Code ist weg");
      same(17, one.app.hero().level(), "Das Level danach bleibt");
      one.app.guideWindow().show(GuideWindow.Tab.HERO, GuideWindow.IMPORT);
      one.has(false, "zurücknehmen");
    }
    same(17, again(rig).app.progress().passives().size(), "Auch nach dem Neustart, Punkte");
  }

  // ---------- Lücken im Code ----------

  private static String code(String xml) throws Exception {
    var out = new ByteArrayOutputStream();
    try (var zip = new DeflaterOutputStream(out)) {
      zip.write(xml.getBytes(StandardCharsets.UTF_8));
    }
    return Base64.getUrlEncoder().encodeToString(out.toByteArray());
  }

  private static final String BOOTS_SLOT = "<Slot itemId=\"4\" itemPbURL=\"\" name=\"Boots\"/>";

  private static String change(String xml, String from, String to) {
    if (!xml.contains(from)) throw new AssertionError("Vorlage geändert: " + from);
    return xml.replace(from, to);
  }

  /** Was die Vorschau sagt, was nach dem Klick gilt und was nach dem Neustart gilt, muss dasselbe sein. */
  private static void gaps() throws Exception {
    System.out.println("-- Fehlend, kaputt, ausdrücklich leer und belegt sind vier verschiedene Dinge");
    String full = Files.readString(Path.of("test/charakter.xml"));
    record Case(String what, String xml, String line, boolean stays) {}
    for (var one : List.of(new Case("Platz fehlt", change(full, BOOTS_SLOT, ""), "Der Code sagt nichts zu diesem Platz.", true), new Case("Verweis ins Leere", change(full, BOOTS_SLOT, BOOTS_SLOT.replace("4", "9999")), "Der Code verweist auf ein Teil, das darin fehlt.", true),
        new Case("Ohne Nummer", change(full, BOOTS_SLOT, "<Slot itemPbURL=\"\" name=\"Boots\"/>"), "Der Code verweist auf ein Teil, das darin fehlt.", true), new Case("Ausdrücklich leer", change(full, BOOTS_SLOT, BOOTS_SLOT.replace("4", "0")), "Im Code ist der Platz leer.", false), new Case("Belegt", full, "", true))) {
      var rig = rig();
      rig.zone("G1_1", 1, 5);
      rig.rise("Talvi", "Ranger", 2, 14);
      rig.app.guideWindow().showCharacter(Copied.of(code(full)));
      rig.click("Für Talvi übernehmen");
      String worn = boots(rig).name();
      String before = Files.readString(rig.data.resolve("einstellungen.txt")) + journal(rig);
      rig.app.guideWindow().showCharacter(Copied.of(code(one.xml())));
      rig.has(!one.line().isEmpty(), "Stiefel: " + worn + ". " + one.line());
      if (one.stays()) rig.has(false, "Im Code ist der Platz leer.");
      rig.has(one.what().startsWith("Verweis") || one.what().startsWith("Ohne"), "Im Code fehlt das Teil zu: Stiefel.");
      rig.click("Verwerfen");
      same(before, Files.readString(rig.data.resolve("einstellungen.txt")) + journal(rig), one.what() + ", Verwerfen ändert nichts");
      rig.app.guideWindow().showCharacter(Copied.of(code(one.xml())));
      rig.click("Für Talvi übernehmen");
      for (var now : List.of(rig, again(rig))) Checks.check(one.stays() ? boots(now) != null && boots(now).name().equals(worn) && !now.app.own().isBare(GearCheck.Place.BOOTS) : boots(now) == null && now.app.own().isBare(GearCheck.Place.BOOTS), one.what() + ": Stiefel " + (one.stays() ? "bleiben" : "sind weg"));
      if (one.stays()) continue;
      rig.app.importer().undo();
      for (var now : List.of(rig, again(rig))) same(worn, boots(now).name(), "Zurückgenommen sind sie wieder da");
    }

    // Skills: einer fehlt, einer ist nicht lesbar
    String gem = "nameSpec=\"Permafrost Bolts\"";
    var rig = rig();
    rig.zone("G1_1", 1, 5);
    rig.rise("Talvi", "Ranger", 2, 14);
    rig.app.guideWindow().showCharacter(Copied.of(code(full)));
    rig.click("Für Talvi übernehmen");
    rig.app.guideWindow().showCharacter(Copied.of(code(change(full, gem, "nameSpec=\"\""))));
    rig.has(true, "Skills: Permafrost Bolts. Im Code ist ein Skill nicht lesbar, vielleicht dieser.");
    rig.has(false, "Fällt weg Skills");
    rig.click("Für Talvi übernehmen");
    Checks.check(again(rig).app.own().skills().keySet().equals(java.util.Set.of("Rapid Shot", "Permafrost Bolts")), "Ein unlesbarer Skill löscht keinen bekannten");
    rig.app.guideWindow().showCharacter(Copied.of(code(change(full, gem, gem + " enabled=\"false\"").replaceFirst("enabled=\"true\"( gemId=\"Metadata/Items/Gem/SkillGemPermafrostBolts\")", "enabled=\"false\"$1"))));
    rig.has(true, "Fällt weg Skills: Permafrost Bolts");
    rig.click("Für Talvi übernehmen");
    Checks.check(again(rig).app.own().skills().keySet().equals(java.util.Set.of("Rapid Shot")), "Ein ausgeschalteter fällt weg, und das stand vorher da");

    // Passivbaum: Nummern, die Vadem nicht kennt
    rig.app.guideWindow().showCharacter(Copied.of(code(change(full, "nodes=\"4313,", "nodes=\"999999,4313,"))));
    rig.has(true, "1 Punkt im Passivbaum des Codes kennt Vadem nicht. Er zählt nicht mit.");
    rig.click("Verwerfen");

    // Ein Haken geht nur weg, wenn die Vorschau es sagt
    var beira = bonus(rig, "Beira");
    Checks.check(rig.app.progress().isDone(beira), "Beira kam aus dem ersten Code");
    rig.app.guideWindow().showCharacter(Copied.of(code(change(full, "34570,", ""))));
    rig.has(true, "gilt wieder als offen. Im Code fehlt er.");
    rig.click("Was Vadem weiß");
    rig.click("Für Talvi übernehmen");
    Checks.check(again(rig).app.progress().isDone(beira), "Mit „Was Vadem weiß“ bleibt er");
    rig.app.guideWindow().showCharacter(Copied.of(code(change(full, "34570,", ""))));
    rig.click("Für Talvi übernehmen");
    Checks.check(!again(rig).app.progress().isDone(beira), "Mit „Der Code“ ist er offen, auch nach dem Neustart");
  }

  private static void nothingWorn() throws Exception {
    System.out.println("-- Jeder Platz ist leer");
    String full = Files.readString(Path.of("test/charakter.xml"));
    String none = full.replaceAll("itemId=\"\\d+\"", "itemId=\"0\"");
    var rig = rig();
    rig.zone("G1_1", 1, 5);
    rig.rise("Talvi", "Ranger", 2, 14);
    rig.app.guideWindow().showCharacter(Copied.of(code(full)));
    rig.click("Für Talvi übernehmen");
    rig.app.guideWindow().showCharacter(Copied.of(code(none)));
    rig.has(true, "Im Code ist jeder Platz leer. Meistens heißt das nur, dass „Items and Skills“ in Path of Building noch nicht angeklickt war.");
    rig.has(false, "Fällt weg");
    rig.click("Für Talvi übernehmen");
    Checks.check(boots(rig) != null && boots(again(rig)) != null, "Ohne Bestätigung bleibt alles");
    rig.app.guideWindow().showCharacter(Copied.of(code(none)));
    rig.click("Ich trage nichts");
    rig.has(true, "Fällt weg");
    rig.click("Für Talvi übernehmen");
    Checks.check(boots(rig) == null && again(rig).app.own().isBare(GearCheck.Place.BOOTS), "Bestätigt gilt es");
  }

  private static void foreign() throws Exception {
    System.out.println("-- Der Code einer anderen Klasse");
    String full = Files.readString(Path.of("test/charakter.xml"));
    String monk = full.replaceAll("(?s)<Items .*?</Items>|<Skills .*?</Skills>", "").replace("className=\"Ranger\"", "className=\"Monk\"").replace("level=\"14\"", "level=\"6\"");
    var rig = rig();
    rig.zone("G1_1", 1, 5);
    rig.rise("Alba", "Ranger", 2, 14);
    String before = Files.readString(rig.data.resolve("einstellungen.txt")) + journal(rig);
    rig.app.guideWindow().showCharacter(Copied.of(code(monk)));
    rig.has(true, "Alba ist Ranger, der Code gehört zu Monk. Ist es der richtige Charakter?");
    rig.has(true, "Der Code ist älter: Er ist von Level 6, Alba ist schon Level 14.");
    rig.has(true, "Deine Ausrüstung und deine Skills fehlen im Code. Klick in Path of Building noch auf „Items and Skills“, dann auf „Generate“ und „Copy“.");
    Shots.save(Shots.shot(rig.app, false), "einlesen-fremd");
    rig.click("Für Alba übernehmen");
    rig.has(true, "Wirklich einen Monk als Alba (Ranger) speichern?");
    same(before, Files.readString(rig.data.resolve("einstellungen.txt")) + journal(rig), "Der erste Klick ändert noch nichts");
    rig.click("Nein, verwerfen");
    same(0, rig.app.progress().passives().size(), "Verworfen, Punkte");
    rig.app.guideWindow().showCharacter(Copied.of(code(monk)));
    rig.click("Für Alba übernehmen");
    rig.click("Ja, trotzdem übernehmen");
    same(15, rig.app.progress().passives().size(), "Nach der zweiten Antwort gilt er, Punkte");
    // Gegenprobe: Mit Aufstiegsklasse im Log und ohne im Code ist es dieselbe Klasse.
    var same = rig();
    same.zone("G1_1", 1, 5);
    same.rise("Alba", "Deadeye", 2, 14);
    same.app.guideWindow().showCharacter(Copied.of(code(full)));
    same.has(false, "Ist es der richtige Charakter?");
    same.click("Für Alba übernehmen");
    Checks.check(boots(same) != null, "Passt der Code, reicht ein Klick");
  }

  /** Eine Notiz steht nur auf dem Gegenstand im Spiel. In Vadem taucht sie nirgends auf, auch nicht in dem, was sich zurücknehmen lässt. */
  private static void notes() throws Exception {
    System.out.println("-- Private Notiz am Gegenstand");
    var rig = rig();
    rig.zone("G1_1", 1, 5);
    rig.rise("Talvi", "Ranger", 2, 14);
    rig.app.showItem(Copied.of(GearTest.BOOTS + "--------\r\nNote: TESTNOTIZ ~b/o 5 exalted\r\n"));
    rig.click("Trage ich");
    Checks.check(boots(rig).speed() == 10 && boots(rig).life() == 22 && boots(rig).resistance("Cold") == 14, "Alle Werte sind da");
    rig.app.guideWindow().showCharacter(Copied.of(code(Files.readString(Path.of("test/charakter.xml")))));
    rig.click("Für Talvi übernehmen");
    rig.app.importer().undo();
    for (var file : List.of("einstellungen.txt", "verlauf.txt")) Checks.check(!Files.readString(rig.data.resolve(file)).contains("TESTNOTIZ"), "Nicht in " + file);
    // Aus einer älteren Version steht sie noch da, auch in der Rücknahme.
    var old = folder.resolve("notiz-alt");
    Files.createDirectories(old);
    String line = "Item Class: Boots ¶ Rarity: Rare ¶ Gale Track ¶ Laced Boots ¶ -------- ¶ 10% increased Movement Speed ¶ -------- ¶ Note: TESTNOTIZ mit = und | Zeichen";
    Files.write(old.resolve("einstellungen.txt"), List.of("einverstanden=ja", "updates=0", "teil.Talvi.boots=" + line, "vorher.Talvi.teil.*.boots=+" + line + "\t+" + line + " ¶ +5 to maximum Life"));
    var later = new Rig(old, folder.resolve("notiz-alt.txt"), true);
    String cleaned = Files.readString(old.resolve("einstellungen.txt"));
    Checks.check(!cleaned.contains("TESTNOTIZ") && cleaned.contains("+5 to maximum Life") && cleaned.contains("10% increased Movement Speed"), "Beim Start der neuen Version verschwindet sie, der Rest bleibt");
    Checks.check(later.app.settings().isAgreed(), "Die Zustimmung bleibt");
  }
}
