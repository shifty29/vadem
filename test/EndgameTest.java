package vadem;

import java.awt.EventQueue;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;

/** Spielt nach der Kampagne weiter: Karten, Hideout, Portale, die Hauptquest bis zum Ende und was dabei schiefgehen kann. */
public class EndgameTest {
  private static Rig rig;
  private static int seed = 100;

  static void ok(boolean ok, String what) {
    if (!ok) throw new AssertionError(what + "\n" + (rig == null ? "" : String.join("\n", rig.texts())));
    System.out.println("ok  " + what);
  }

  static String next() {
    var step = rig.app.route().next();
    return step == null ? "" : step.title();
  }

  static void map(String id, int tier) throws Exception {
    rig.zone(id, 64 + tier, ++seed);
  }

  static void home() throws Exception {
    rig.zone("HideoutFelled", 65, 7);
  }

  static void town() throws Exception {
    rig.zone("G_Endgame_Town", 65, 1);
  }

  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    EventQueue.invokeAndWait(() -> {
      try {
        play();
        accounts();
        manyMaps();
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });
    System.exit(0);
  }

  private static void play() throws Exception {
    var log = Files.createTempDirectory("log").resolve("Client.txt");
    rig = new Rig(Files.createTempDirectory("stand"), log, true);
    rig.app.allowUpdates(false);
    rig.zone("G1_1", 1, 5);
    rig.line(": ICH (Ranger) is now level 2");
    rig.zone("G6_town", 60, 6);
    rig.zone("G6_6_2", 64, 7);
    rig.line(": ICH (Deadeye) is now level 65");
    ok(next().startsWith("The Beast"), "Letzter Boss der Kampagne ist dran");
    town();
    ok(next().startsWith("Mit Doryani reden und Buch"), "In der Stadt zuerst das Buch");
    rig.line(": You have received 2 Weapon Set Passive Skill Points.");
    ok(next().startsWith("Waystone holen"), "Buch wird auch als Punkte für Waffensets erkannt, dann der Waystone");
    rig.has(true, "The Ziggurat Refuge");
    rig.has(false, "Renly");
    rig.has(false, "Noch nicht abgehakt");
    rig.has(true, "Lohnt sich hier");

    // Erste Karte
    map("MapBluff", 1);
    ok(next().equals("Die erste Karte schaffen"), "In der ersten Karte: sie schaffen");
    rig.has(true, "Bluff");
    rig.has(true, "Gebietslevel 65, Stufe 1");
    rig.has(true, "Gressor-Kul");
    rig.has(true, "Diese Karte");
    rig.has(false, "Keine Karte für dieses Gebiet");
    rig.has(false, "MapBluff");
    home();
    rig.has(true, "Hideout");
    ok(next().equals("Mit Doryani und Farrow reden"), "Zurück im Hideout: mit beiden reden");
    ok(rig.app.route().isInTown(), "Das Hideout zählt wie die Stadt");
    rig.zone("MapBluff", 65, seed);
    ok(rig.app.progress().mapsOpened() == 1, "Durch das Portal zurück ist keine neue Karte");
    town();
    map("MapKarst", 1);
    ok(next().equals("Precursor Tower schaffen") && rig.app.progress().mapsOpened() == 2, "Zweite Karte: weiter mit dem Turm");
    rig.has(true, "Hauptquest");
    rig.has(true, "Lohnt sich nebenbei");
    rig.has(true, "Spiel dich mit ein paar Karten");

    // Karten der Hauptquest: fragen statt raten
    map("MapUniqueInitialTower", 2);
    ok(next().equals("Precursor Tower schaffen"), "Im Turm steht der Schritt selbst da");
    rig.has(false, "Diese Karte");
    rig.has(false, "Beacon aktiviert?");
    home();
    rig.has(true, "Hast du im Precursor Tower den Beacon aktiviert?");
    rig.click("Noch nicht");
    rig.has(false, "Hast du im Precursor Tower");
    ok(next().equals("Precursor Tower schaffen"), "Noch nicht: Der Turm bleibt dran");
    map("MapUniqueInitialTower", 2);
    home();
    rig.has(true, "Hast du im Precursor Tower");
    rig.click("Ja");
    ok(next().equals("Ancient Gateway öffnen"), "Ja: weiter zum Ancient Gateway");
    map("MapUniqueReactor_02", 2);
    map("MapUberBoss_Monolith", 10);
    ok(next().equals("Burning Monolith ansehen"), "Wer weiter ist, hat das Tor davor geschafft");
    rig.has(false, "Stufe 10");
    ok(rig.app.progress().bestTier() == 2, "Der Burning Monolith zählt nicht als Stufe 10");
    home();
    ok(next().equals("Karten bis Stufe 5 spielen"), "Nach dem Umsehen: Stufe 5");
    rig.has(false, "Hast du ");
    map("MapWillow", 4);
    ok(next().equals("Karten bis Stufe 5 spielen"), "Stufe 4 reicht nicht");
    rig.has(true, "Connal, the Tormented");
    map("MapNeueKarte_2", 5);
    rig.has(true, "Neue Karte");
    ok(next().startsWith("Western Gateway"), "Stufe 5 erreicht: weiter zum Western Gateway");
    rig.has(true, "Geht auch zuerst");
    rig.has(false, "Count Geonor töten");
    rig.has(true, "Eastern Gateway");

    // Freie Reihenfolge
    map("MapUniqueReactor_03", 5);
    ok(next().startsWith("Eastern Gateway"), "Zuerst das andere Tor geht auch");
    home();
    rig.click("Ja");
    ok(next().startsWith("Western Gateway"), "Danach fehlt das westliche");
    map("MapUberBoss_StoneCitadel_Quest", 11);
    home();
    rig.click("Ja");
    ok(next().startsWith("Western Gateway") && rig.app.progress().bestTier() == 11, "Eine Kammer vor dem zweiten Tor: Das Tor bleibt offen");
    map("MapUniqueReactor_01", 6);
    home();
    rig.click("Ja");
    ok(next().startsWith("Western Enigma"), "Stufe 10 ist schon geschafft, also gleich zur Kammer");
    map("MapUberBoss_IronCitadel_Quest", 11);
    rig.has(true, "Count Geonor");
    home();
    rig.click("Ja");
    ok(next().equals("The Arbiter of Ash töten"), "Beide Fragmente: zurück zum Burning Monolith");
    rig.has(false, "Hast du ");
    map("MapUberBoss_Monolith", 10);
    rig.has(true, "Leuchtet ein Kreis");
    for (int i = 0; i < 2; i++) rig.line(": ICH has been slain.");
    rig.has(true, "2-mal gestorben: Das hilft");
    home();
    rig.click("Ja");
    ok(next().equals("Origin Tower ansehen"), "Dann der Origin Tower");
    map("MapUberBoss_Divinity", 15);
    town();
    ok(next().equals("Karten bis Stufe 15 spielen"), "Und hoch bis Stufe 15");

    // Tode in einer gewöhnlichen Karte
    map("MapWillow", 12);
    rig.line(": ICH has been slain.");
    rig.has(true, "Einer in dieser Karte.");
    rig.line(": ICH has been slain.");
    rig.has(true, "2-mal gestorben: Das hilft");
    rig.has(true, "Leichtere Karten spielen");
    rig.has(true, "Waystone Stufe 11 oder niedriger");
    home();
    rig.has(true, "2-mal gestorben in Willow");
    map("MapWillow", 12);
    rig.has(false, "gestorben");
    rig.has(false, "in dieser Karte.");

    // Die Halls und das Ende
    map("MapMothersoul_Female_Quest", 15);
    rig.has(true, "Phya");
    town();
    rig.click("Ja");
    ok(next().startsWith("Patriarch Halls"), "Die zweite Halle fehlt noch");
    map("MapMothersoul_Male_Quest", 15);
    town();
    rig.click("Ja");
    ok(next().equals("Origin Core zusammensetzen"), "Beide Schlüssel: Origin Core");
    map("MapUberBoss_Divinity", 15);
    rig.has(true, "Danach in diesem Gebiet");
    rig.line("The Arbiter of Divinity: Valediction!");
    rig.line(": ICH has been slain.");
    rig.clickBelow("Als Nächstes", "Erledigt");
    ok(next().equals("The Arbiter of Divinity töten"), "Dann der letzte Boss");
    rig.has(true, "Er springt auf dich");
    town();
    rig.has(true, "Hast du The Arbiter of Divinity getötet?");
    rig.click("Ja");
    ok(next().isEmpty(), "Alles geschafft");
    rig.has(true, "Die Hauptquest ist geschafft");
    rig.click("Nachschlagen");
    rig.click("Nach der Kampagne");
    rig.has(true, "Hauptquest");
    rig.has(true, "höchste Stufe 15");
    rig.has(true, "Welche Mechanik wofür?");

    // Neustart: derselbe Stand aus dem Gespeicherten
    var before = rig.texts();
    ok(!before.isEmpty() && rig.app.progress().bestTier() == 15, "Höchste Stufe 15");
    var kept = rig.app.progress().mapsOpened();
    map("MapUberBoss_IronCitadel", 16);
    ok(rig.app.progress().bestTier() == 16 && rig.app.progress().mapsOpened() == kept + 1, "Citadel zählt als Stufe 16");
    rig.click("Jetzt");
    rig.has(true, "The Iron Citadel");
  }

  /** Wer lange spielt, hat Tausende Karten im Verlauf. Das Fenster muss trotzdem sofort da sein. */
  private static void manyMaps() throws Exception {
    var log = Files.createTempDirectory("log").resolve("Client.txt");
    var lines = new ArrayList<String>(List.of(Checks.zone("G1_1", 5), Checks.line(": ICH (Ranger) is now level 90"), Checks.zone("G_Endgame_Town", 1)));
    var ids = List.of("MapBluff", "MapWillow", "MapMesa", "MapUberBoss_Monolith", "MapPort");
    for (int i = 0; i < 3000; i++) lines.addAll(List.of(Checks.zone(ids.get(i % ids.size()), 1000 + i).replace("level 5 ", "level 79 "), Checks.line(": ICH has been slain."), Checks.zone("HideoutFelled", 3)));
    Files.write(log, lines);
    long start = System.nanoTime();
    rig = new Rig(Files.createTempDirectory("stand"), log, true);
    while (rig.app.progress().mapsOpened() < 2400) rig.app.tick();
    long read = System.nanoTime();
    rig.app.refresh();
    rig.app.refresh();
    long shown = (System.nanoTime() - read) / 2_000_000;
    System.out.println("    3000 Karten gelesen in " + (read - start) / 1_000_000 + " ms, Anzeige " + shown + " ms");
    ok(shown < 250, "Auch nach 3000 Karten ist die Anzeige sofort da");
  }

  /** Beim Einloggen ins Hideout nennt das Log keinen Charakter. */
  private static void accounts() throws Exception {
    var guide = Guide.load(Path.of("programm/anleitung"));
    String login = Checks.line("Async connecting to fra.login.pathofexile2.com:21267");
    var roster = new Roster(guide);
    Checks.feed(roster, Checks.zone("G1_1", 5), Checks.line(": EINS (Ranger) is now level 2"), Checks.zone("G_Endgame_Town", 1), Checks.line(": EINS (Ranger) is now level 66"),
        login, Checks.zone("G1_1", 6), Checks.line(": ZWEI (Monk) is now level 2"), Checks.zone("G1_4", 9));
    ok(roster.current().name().equals("ZWEI"), "Zweiter Charakter im ersten Akt");
    Checks.feed(roster, login, Checks.zone("HideoutFelled", 44));
    ok(roster.current().name().equals("EINS"), "Im Hideout: der Charakter, der schon Karten spielt");
    var campaign = new Roster(guide);
    Checks.feed(campaign, Checks.zone("G1_1", 5), Checks.line(": EINS (Ranger) is now level 40"), Checks.zone("G4_town", 1), Checks.zone("G4_2", 8), login, Checks.zone("HideoutShoreline", 44));
    ok(campaign.current().progress().zone.equals("G4_2") && !campaign.current().progress().isInTown(), "Ein Abstecher ins Hideout ändert in der Kampagne nichts");
    Checks.feed(campaign, Checks.zone("Sanctum_1_1", 45));
    ok(campaign.current().progress().act() == 4, "Orte ohne eigenen Akt zählen zum letzten");
    Checks.feed(campaign, Checks.zone("G4_town", 1));
    ok(campaign.current().name().equals("EINS") && campaign.named().size() == 1, "Hideout in der Kampagne: kein neuer Charakter");
    ok(campaign.current().progress().zone.equals("G4_town") && !campaign.current().progress().isInHideout(), "Und danach geht es normal weiter");
    ok(Atlas.isMap("MapHideoutFelled_Claimable") && !Atlas.isHideout("MapHideoutFelled_Claimable"), "Ein Hideout zum Freispielen ist eine Karte");
    ok(!guide.asks("stufe 5") && !guide.asks("gebiet G1_1"), "Eigene Signale sind keine Sätze des Spiels");
    ok(guide.nameOf("MapBonePit_2").equals("Bone Pit"), "Unbekannte Karten bekommen einen lesbaren Namen");
    ok(guide.atlas().tier("MapWillow", 64) == 0 && guide.atlas().tier("MapWillow", 65) == 1 && guide.atlas().tier("MapWillow", 82) == 16, "Stufen aus dem Gebietslevel");
    ok(List.of(1, 6, 7).equals(List.of(Guide.actOf("G1_1"), Guide.actOf("G6_town"), Guide.actOf("G_Endgame_Town"))), "Das Endgame zählt wie ein siebter Akt");
  }
}
