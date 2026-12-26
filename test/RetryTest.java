package vadem;

import java.awt.EventQueue;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Der zweite Versuch am selben Boss: Was vor dem Tod zu hören war, muss stimmen, dastehen und nach dem Sieg wieder weg sein. */
public class RetryTest {
  private static final String[] COLD = GearCheck.ELEMENTS[1];
  private static final String RING = "Item Class: Rings\nRarity: Rare\nRune Loop\nSapphire Ring\n--------\nItem Level: 14\n--------\n+25% to Cold Resistance (implicit)\n--------\n+20 to maximum Life\n";
  private static final String BOW = "Item Class: Bows\nRarity: Rare\nStorm Wing\nShortbow\n--------\nPhysical Damage: 60-90\nCritical Hit Chance: 5.00%\nAttacks per Second: 1.25\n--------\nItem Level: 16\n--------\n+20 to maximum Life\n";
  private static final String BEAMS = "Vor deinen letzten beiden Toden kam derselbe Angriff: Strahlen von oben, angekündigt mit „Requiem on high“ und „Solstice of pain“.";
  private static Path folder;
  private static int rigs;

  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    Files.createDirectories(Shots.OUT);
    folder = Files.createTempDirectory("versuch");
    EventQueue.invokeAndWait(() -> {
      try {
        king();
        geonor();
        echo();
        between();
        strangers();
        executioner();
        ready();
        estimate();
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

  /** Eine Figur auf dem Weg durch die Hauptquest bis kurz vor dieses Gebiet, mit dem passenden Level. */
  private static Rig upTo(String zone, int level) throws Exception {
    String name = "rig" + ++rigs;
    var rig = new Rig(folder.resolve(name), folder.resolve(name + ".txt"), true);
    rig.app.allowUpdates(false);
    go(rig, "G1_1");
    rig.rise("Talvi", "Ranger", 2, level);
    for (var section : rig.app.guide().sections()) {
      if (section.id().equals(zone)) break;
      if (section.act() < 1 || section.isTown() && !rig.app.progress().isVisible(section)) continue;
      go(rig, section.id());
    }
    go(rig, zone);
    return rig;
  }

  private static void go(Rig rig, String zone) throws Exception {
    var section = rig.app.guide().sections().stream().filter(s -> s.id().equals(zone)).findFirst().orElseThrow();
    rig.pass(90);
    rig.zone(zone, Math.max(1, section.level()), section.isTown() ? 1 : 100 + Math.abs(zone.hashCode() % 90));
  }

  /** Der Boss spricht, kurz danach ist man tot und wacht am Checkpoint auf. Ohne Satz kommt der Tod aus heiterem Himmel. */
  private static void die(Rig rig, String words) throws Exception {
    String zone = rig.app.progress().zone;
    rig.pass(40);
    if (!words.isEmpty()) rig.line(words);
    rig.pass(4);
    rig.line(": Talvi has been slain.");
    rig.pass(6);
    var section = rig.app.guide().sections().stream().filter(s -> s.id().equals(zone)).findFirst().orElseThrow();
    rig.zone(zone, Math.max(1, section.level()), 100 + Math.abs(zone.hashCode() % 90));
  }

  private static Guide.Step step(Rig rig, String title) {
    return rig.app.guide().sections().stream().flatMap(s -> s.steps().stream()).filter(s -> s.title().equals(title)).findFirst().orElseThrow();
  }

  private static void picture(Rig rig, String name) throws Exception {
    Shots.save(Shots.shot(rig.app, false), "versuch-" + name);
  }

  private static void king() throws Exception {
    System.out.println("-- The King in the Mists: Rat ohne Klick, die Hauptquest bleibt groß");
    var rig = upTo("G1_12", 12);
    String big = rig.app.route().next().title();
    rig.has(false, "Zuletzt");
    die(rig, "The King in the Mists: Oblivion awaits!");
    same(big, rig.app.route().next().title(), "Der große Schritt bleibt");
    rig.has(true, "Zuletzt Kurz vor deinem Tod rief er „Oblivion awaits“. Das ist: Stoß mit dem Stab.");
    picture(rig, "king");
    rig.click("The King in the Mists töten");
    same(1L, rig.texts().stream().filter(t -> t.contains("Oblivion awaits") && t.startsWith("Zuletzt")).count(), "Aufgeklappt steht es nur einmal da");
    rig.click("The King in the Mists töten");
    die(rig, "The King in the Mists: Whispers in the rot!");
    rig.has(true, "Kurz vor deinem Tod war „Whispers in the rot!“ zu hören. Vielleicht kündigt das einen Angriff an.");
    die(rig, "");
    rig.has(false, "Zuletzt");
    die(rig, "The King in the Mists: Rith!");
    rig.has(true, "Bei Lila weiterlaufen, bei Rot stehen bleiben");
    go(rig, "G1_town");
    rig.has(false, "Zuletzt");
    go(rig, "G1_12");
    rig.has(true, "Zuletzt");
    rig.line("The King in the Mists: We will meet again...");
    rig.has(false, "Zuletzt");
  }

  private static void geonor() throws Exception {
    System.out.println("-- Count Geonor: zweimal in den Strahlen, dann einkaufen und siegen");
    var rig = upTo("G1_15", 15);
    rig.line("Count Geonor: Keep digging!");
    rig.line("Count Geonor: No noose this time. I'll remove your head myself!");
    die(rig, "Geonor, the Putrid Wolf: Requiem on high.");
    rig.has(true, "Kurz vor deinem Tod rief er „Requiem on high“. Das ist: Strahlen von oben.");
    rig.has(false, "derselbe Angriff");
    rig.has(true, "Deine Resistenz gegen Kälte kennt Vadem noch nicht.");
    die(rig, "Geonor, the Putrid Wolf: Solstice of pain.");
    rig.has(true, BEAMS);
    rig.has(true, "Es kommen mehrere Salven kurz nacheinander.");
    rig.has(true, "Deine Resistenz gegen Kälte kennt Vadem noch nicht.");
    rig.has(true, "2-mal gestorben: Das hilft");
    picture(rig, "geonor");
    rig.click("Mehr dazu");
    rig.has(true, "Welcher Treffer dich getötet hat, meldet das Spiel nicht.");
    rig.has(true, "„Requiem on high“, „Solstice of pain“");
    picture(rig, "geonor-mehr");
    go(rig, "G1_town");
    rig.has(true, "Deine Resistenz gegen Kälte kennt Vadem noch nicht.");
    rig.click("Mehr dazu");
    rig.has(true, BEAMS);
    go(rig, "G1_15");
    var data = Files.createTempDirectory("neustart");
    for (String file : List.of("verlauf.txt", "einstellungen.txt")) Files.copy(rig.data.resolve(file), data.resolve(file));
    System.out.println("   Neustart, das Log ist leer");
    new Rig(data, folder.resolve("leer.txt"), true).has(true, BEAMS);
    die(rig, "Geonor, the Putrid Wolf: Tortured under the moon...");
    rig.has(true, "Kurz vor deinem Tod rief er „Tortured under the moon“. Das ist: der Nebel.");
    rig.has(false, "derselbe Angriff");
    rig.line("The Hooded One: Allow me to clear your mind.");
    go(rig, "G1_town");
    rig.has(false, "Zuletzt");
    rig.has(false, "Das hilft");
  }

  /** Ein Satz zählt zehn Sekunden lang. Danach hat er mit dem Tod nichts mehr zu tun. */
  private static void echo() throws Exception {
    System.out.println("-- Wie lange ein Satz zählt");
    for (int seconds : new int[] {9, 13}) {
      var rig = upTo("G1_15", 15);
      rig.line("Count Geonor: Easy prey!");
      rig.pass(seconds);
      rig.line(": Talvi has been slain.");
      rig.has(seconds < 10, "Kurz vor deinem Tod rief er „Easy prey“.");
    }
  }

  private static void between() throws Exception {
    System.out.println("-- Ein Tod woanders dazwischen");
    var rig = upTo("G1_15", 15);
    rig.line("Count Geonor: Keep digging!");
    die(rig, "Count Geonor: Easy prey!");
    rig.has(true, "Kurz vor deinem Tod rief er „Easy prey“.");
    go(rig, "G1_13_1");
    rig.has(false, "Kurz vor deinem Tod");
    go(rig, "G1_15");
    rig.has(true, "Kurz vor deinem Tod rief er „Easy prey“.");
    go(rig, "G1_13_1");
    die(rig, "");
    go(rig, "G1_15");
    rig.has(false, "Kurz vor deinem Tod");
    die(rig, "Count Geonor: Easy prey!");
    rig.has(true, "Kurz vor deinem Tod rief er „Easy prey“.");
    rig.has(false, "derselbe Angriff");
  }

  private static void strangers() throws Exception {
    System.out.println("-- Nur die eigenen Ansagen des Bosses zählen");
    var rig = upTo("G1_15", 15);
    var guide = rig.app.guide();
    Checks.check(guide.isCue("Geonor, the Putrid Wolf: Requiem on high."), "Geonors Satz ist eine Ansage");
    Checks.check(guide.isCue("The King in the Mists: Grow!"), "Der Satz des Königs auch");
    Checks.check(!guide.isCue("The King in the Mists: Requiem on high."), "Aus einem anderen Mund ist es keine");
    for (String chat : List.of("Viperfan: Grow!", "Viperfan: Requiem on high", "Viperfan: Desolation is so bad lol")) Checks.check(!guide.isCue(chat) && !Progress.isRelevant(chat, guide, "G1_15"), "Chat zählt nicht: " + chat.substring(10));
  }

  private static void executioner() throws Exception {
    System.out.println("-- The Executioner: drei Sätze für denselben Schlag");
    var rig = upTo("G1_13_2", 13);
    die(rig, "The Executioner: Nowhere to run!");
    rig.has(true, "Das ist: aufgeladener Schlag, vor ihm bricht der Boden auf.");
    die(rig, "The Executioner: Justice will be served!");
    rig.has(true, "angekündigt mit „Nowhere to run“ und „Justice will be served“.");
    die(rig, "The Executioner: Cut asunder!");
    rig.has(false, "derselbe Angriff");
    rig.has(true, "Das ist: Hieb mit der Axt.");
    picture(rig, "executioner");
  }

  /** „Bereit“ nur, wenn Vadem die Waffe und beide Flaschen kennt. */
  private static void ready() throws Exception {
    System.out.println("-- Bereit oder nicht");
    var rig = upTo("G1_15", 15);
    for (var bonus : rig.app.route().bonuses()) if (bonus.section().act() == 1) rig.app.remember("haken " + bonus.key());
    for (int i = 1; i <= 14; i++) rig.line("Successfully allocated passive skill id: projectiles" + i + ", name: Projectile Damage");
    var own = rig.app.own();
    var worn = List.of(new Object[] {GearCheck.Place.HELMET, "Helmets", "Visored Helm", "Armour: 60"}, new Object[] {GearCheck.Place.BODY, "Body Armours", "Fur Plate", "Armour: 120"},
        new Object[] {GearCheck.Place.GLOVES, "Gloves", "Ringmail Gauntlets", "Armour: 40"}, new Object[] {GearCheck.Place.BOOTS, "Boots", "Rough Greaves", "Armour: 40"},
        new Object[] {GearCheck.Place.BELT, "Belts", "Rawhide Belt", "Charm Slots: 1"}, new Object[] {GearCheck.Place.RING, "Rings", "Iron Ring", "Item Level: 9"});
    for (Object[] part : worn) own.wear((GearCheck.Place) part[0], new Item("Item Class: " + part[1] + "\nRarity: Rare\nGale Song\n" + part[2] + "\n--------\n" + part[3] + "\n--------\nItem Level: 16\n--------\n+40 to maximum Life\n+30% to Cold Resistance\n+12% to Fire Resistance\n10% increased Movement Speed\n"));
    rig.line("Count Geonor: Keep digging!");
    same(List.of(), rig.app.advice().beforeBoss().stream().map(Advice.Tip::title).toList(), "Kein Tipp mehr offen");
    rig.has(true, "Deine Kälte-Resistenz reicht. Waffe und Flaschen kennt Vadem noch nicht.");
    rig.has(false, "bist du bereit");
    picture(rig, "bereit-offen");
    own.wear(GearCheck.Place.WEAPON, new Item(BOW));
    own.wear(GearCheck.Place.MANA_FLASK, new Item(GearTest.FLASK.replace("Medium", "Greater")));
    rig.app.refresh();
    rig.has(true, "Deine Kälte-Resistenz reicht. Flaschen kennt Vadem noch nicht.");
    own.wear(GearCheck.Place.LIFE_FLASK, new Item(GearTest.FLASK.replace("Medium", "Greater").replace("Mana", "Life")));
    rig.app.refresh();
    rig.has(true, "Soweit Vadem deinen Charakter kennt, bist du bereit für diesen Kampf.");
  }

  private static void estimate() throws Exception {
    System.out.println("-- Geschätzte Resistenzen");
    var rig = upTo("G3_town", 33);
    rig.app.allowItems(true);
    rig.app.own().wear(GearCheck.Place.WEAPON, new Item(BOW));
    rig.app.guideWindow().show(GuideWindow.Tab.HERO, "teile");
    rig.has(true, "Noch unbekannt. Im Spiel zeigt Taste C den Wert.");
    rig.has(false, "etwa");
    picture(rig, "resistenz-unbekannt");
    rig.app.own().wear(GearCheck.Place.RING, new Item(RING));
    int here = rig.app.advice().resistance(COLD);
    rig.app.refresh();
    rig.has(true, "etwa " + here + " %");
    go(rig, "G1_town");
    same(here, rig.app.advice().resistance(COLD), "Zu Besuch in Akt 1 gleich viel");
  }
}
