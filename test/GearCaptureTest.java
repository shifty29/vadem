package vadem;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import vadem.GearCheck.Place;
import static vadem.Checks.check;

final class GearCaptureTest {
  private static final String CHARM = "Item Class: Charms\nRarity: Normal\nRuby Charm\n--------\nItem Level: 14";
  private static final String LOGIN = "Async connecting to fra.login.pathofexile2.com:21267";

  static void run() throws Exception {
    hands();
    charms();
    history();
    interrupted();
    oldItem();
    revoke();
    imported();
    orderedUndo();
    interruptedImport();
  }

  private static Rig start() throws Exception {
    var dir = Files.createTempDirectory("erfassung");
    var rig = new Rig(dir.resolve("daten"), dir.resolve("Client.txt"), true);
    rig.app.allowUpdates(false);
    rig.app.allowKeys(false);
    rig.app.allowItems(true);
    rig.zone("G1_1", 1, 1);
    rig.rise("Talvi", "Ranger", 13, 14);
    rig.line("[WINDOW] Gained focus");
    rig.app.guideWindow().show(GuideWindow.Tab.HERO, "teile");
    return rig;
  }

  private static String belt(String slots) {
    return "Item Class: Belts\nRarity: Normal\nRawhide Belt\n--------\nItem Level: 14\n--------\n" + slots;
  }

  private static void hands() throws Exception {
    var rig = start();
    var app = rig.app;
    var own = app.own();
    own.wear(Place.WEAPON, new Item(GearTest.CROSSBOW));
    own.wear(Place.WEAPON2, new Item(GearTest.CLUB));
    own.wear(Place.OFFHAND2, new Item(GearTest.SHIELD));
    rig.click("Mehrere Teile erfassen");
    rig.click("Waffensatz rechts");
    app.showItem(Copied.of(GearTest.OLD_CROSSBOW));
    rig.has(true, "Doom Ward");
    rig.has(false, "Alle übernehmen");
    rig.click("Zweithand in Satz II ist jetzt leer");
    rig.click("Waffensatz rechts");
    rig.click("Waffe für rechts");
    app.showItem(Copied.of(GearTest.SCEPTRE));
    rig.click("Waffe für links");
    app.showItem(Copied.of(GearTest.CLUB.replace("Iron Song", "New Song")));
    rig.has(true, "Vorschau · 4");
    rig.click("Großansicht");
    rig.click("Nur Leiste");
    rig.click("Weiterlesen");
    rig.has(true, "Zweithand in Satz III");
    check(own.worn(Place.OFFHAND2) != null && own.worn(Place.WEAPON3) == null, "Vorschau ändert noch keine Hand");
    rig.click("Alle übernehmen");
    check(own.worn(Place.WEAPON).damage() > 50 && own.worn(Place.WEAPON2).damage() < 30 && own.isBare(Place.OFFHAND2), "Nur Satz II verliert den Schild");
    check(own.worn(Place.WEAPON3).name().equals("New Song") && own.worn(Place.OFFHAND3).spirit() == 100, "Satz III mit zwei Waffen");
    rig.click("Letzte Erfassung zurücknehmen");
    check(own.worn(Place.OFFHAND2).name().equals("Doom Ward") && own.worn(Place.WEAPON3) == null && !own.isBare(Place.WEAPON3), "Schild und unbekannter Platz wiederhergestellt");
    var rules = app.gearCheck();
    var giant = Set.of("passive_keystone_giants_blood");
    var hammer = new Item(GearTest.HAMMER);
    check(rules.fits(hammer, hammer, giant) && !rules.fits(hammer, hammer, Set.of()), "Zwei Zweihandkeulen nur mit passender Ausnahme");
    check(!rules.fits(hammer, new Item(GearTest.BOW), giant), "Kein Bogen in der Zweithand");
  }

  private static void charms() throws Exception {
    var rig = start();
    var app = rig.app;
    var own = app.own();
    var belt = new Item(belt("Charm Slots: 3 (augmented)\nHas 2 Charm Slots (implicit)\n+1 Charm Slot"));
    check(belt.charmLimit() == 3 && new Item(belt("Has 2 Charm Slots\n+1 Charm Slot")).charmLimit() == 3, "Kopfzeile zählt nur einmal");
    check(new Item(belt("Charm Slots: 3\nCharm Slots: 1")).charmLimit() < 0 && new Item(belt("")).charmLimit() < 0, "Widerspruch und fehlende Zahl bleiben offen");
    check(GearPlan.capacity(belt, false, Set.of("charms8")) == 4 && GearPlan.capacity(belt, false, Set.of("charms8", "passive_keystone_oasis")) == 0, "Zusatzplatz und Sperre");
    check(GearPlan.capacity(new Item(belt("Has 7 Charm Slots")), false, List.of()) == 6, "Höchstens sechs Plätze");
    rig.click("Mehrere Teile erfassen");
    rig.click("Charm-Platz links");
    app.showItem(Copied.of(CHARM));
    rig.has(false, "Alle übernehmen");
    rig.has(true, "Kopiere den Gürtel");
    app.showItem(Copied.of(belt("Has 6 Charm Slots")));
    rig.click("Charm-Platz rechts");
    app.showItem(Copied.of(CHARM));
    rig.has(true, "Schon erfasst");
    rig.click("Weiteres Exemplar bestätigen");
    rig.click("Alle übernehmen");
    check(own.worn(Place.CHARM) != null && own.worn(Place.CHARM6) != null, "Zwei gleiche Charms nach Bestätigung");
    app.showItem(Copied.of(CHARM.replace("Ruby", "Stone")));
    rig.has(true, "Trage ich, Platz 6");
    app.showItem(Copied.of(belt("Has 1 Charm Slot")));
    rig.has(false, "Trage ich");
    rig.click("Mehrere Teile erfassen");
    app.showItem(Copied.of(belt("Has 1 Charm Slot")));
    rig.has(false, "Alle übernehmen");
    rig.click("Gürtel · Rawhide Belt");
    rig.has(false, "Sechster Charm ist jetzt leer");
    app.showItem(Copied.of(belt("Has 1 Charm Slot")));
    rig.click("Sechster Charm ist jetzt leer");
    rig.click("Alle übernehmen");
    check(own.charmLimit() == 1 && own.isBare(Place.CHARM6) && own.worn(Place.CHARM) != null, "Nur ausdrücklich entfernte Charms verschwinden");
    rig.click("Letzte Erfassung zurücknehmen");
    check(own.charmLimit() == 6 && own.worn(Place.CHARM6) != null, "Gürtel und Charms gemeinsam zurück");
  }

  private static void history() throws Exception {
    var rig = start();
    var app = rig.app;
    var own = app.own();
    own.wearAll(java.util.Collections.singletonMap(Place.RING, null));
    rig.click("Mehrere Teile erfassen");
    app.showItem(Copied.of(GearTest.RING));
    app.showItem(Copied.of(GearTest.RING));
    rig.click("Weiteres Exemplar bestätigen");
    app.showItem(Copied.of(GearTest.CLUB));
    rig.click("Alle übernehmen");
    own.wear(Place.RING2, new Item(GearTest.RING.replace("Rune Loop", "Other Ring")));
    own.wear(Place.BOOTS, new Item(GearTest.BOOTS));
    var again = new Rig(Rig.copy(rig.data), rig.log, true);
    again.app.guideWindow().show(GuideWindow.Tab.HERO, "teile");
    again.click("Letzte Erfassung zurücknehmen");
    var restored = again.app.own();
    check(restored.isBare(Place.RING) && restored.worn(Place.WEAPON) == null && !restored.isBare(Place.WEAPON), "Leer und unbekannt bleiben getrennt");
    check(restored.worn(Place.RING2).name().equals("Other Ring") && restored.worn(Place.BOOTS) != null, "Spätere Einzeländerungen bleiben nach Neustart");
    check(!restored.canUndoCapture(), "Rücknahme nur einmal");
  }

  private static void interrupted() throws Exception {
    var rig = start();
    var app = rig.app;
    var own = app.own();
    rig.click("Mehrere Teile erfassen");
    app.showItem(Copied.of(GearTest.BOOTS));
    var blocked = Files.createDirectory(rig.data.resolve("einstellungen.neu"));
    rig.click("Alle übernehmen");
    check(own.worn(Place.BOOTS) == null && !own.canUndoCapture(), "Schreibfehler ändert weder Ausrüstung noch Rücknahme");
    rig.has(true, "Vorschau · 1");
    Files.delete(blocked);
    rig.click("Alle übernehmen");
    check(own.worn(Place.BOOTS) != null && own.canUndoCapture(), "Erneuter Versuch gelingt");
    rig.click("Mehrere Teile erfassen");
    app.showItem(Copied.of(GearTest.CLUB));
    rig.write(LOGIN);
    rig.write("Generating level 1 area \"G1_1\" with seed 1");
    rig.write(": Talvi (Ranger) is now level 15");
    rig.click("Alle übernehmen");
    rig.has(false, "Alle übernehmen");
    check(own.worn(Place.WEAPON) == null && own.worn(Place.BOOTS) != null, "Anmeldung direkt vor dem Klick beendet die alte Vorschau");
  }

  private static void oldItem() throws Exception {
    var rig = start();
    var app = rig.app;
    app.showItem(Copied.of(GearTest.CLUB));
    rig.click("Für diese Sitzung merken");
    rig.write(LOGIN);
    rig.write("Generating level 1 area \"G1_1\" with seed 1");
    rig.write(": Talvi (Ranger) is now level 15");
    rig.click("Trage ich");
    app.tick();
    check(app.own().worn(Place.WEAPON) == null, "Ein offener Fund gehört zur vorherigen Anmeldung");
    app.guideWindow().show(GuideWindow.Tab.HERO, "teile");
    rig.has(false, "Gemerkte Funde");
    rig.has(false, "Zuletzt gezeigt");
    app.showItem(Copied.of(GearTest.CLUB));
    rig.click("Trage ich");
    check(app.own().worn(Place.WEAPON) != null, "Neue Kopie lässt sich bestätigen");
  }

  private static void revoke() throws Exception {
    var rig = start();
    var app = rig.app;
    rig.click("Mehrere Teile erfassen");
    app.showItem(Copied.of(GearTest.BOOTS));
    var blocked = Files.createDirectory(rig.data.resolve("einstellungen.neu"));
    app.allowItems(false);
    check(!app.settings().mayReadItems(), "Widerruf gilt auch bei gesperrter Datei");
    rig.has(false, "Alle übernehmen");
    Files.delete(blocked);
    app.settings().set("inventar.abstand", 90);
    var again = new Rig(Rig.copy(rig.data), rig.log, true);
    check(!again.app.settings().mayReadItems(), "Erster gelungener Schreibvorgang sichert den Widerruf");
    app.allowItems(true);
    rig.line(LOGIN);
    rig.zone("G1_town", 14, 1);
    app.guideWindow().show(GuideWindow.Tab.HERO, "teile");
    rig.click("Mehrere Teile erfassen");
    rig.has(true, "Spielst du gerade Talvi?");
    rig.click("Ja");
    rig.has(true, "Vorschau · 0");
    app.showItem(Copied.of(GearTest.CLUB));
    rig.click("Alle übernehmen");
    check(app.own().canUndoCapture(), "Bestätigte Figur hat eine eigene Rücknahme");
    rig.line(LOGIN);
    rig.zone("G1_town", 14, 2);
    rig.line(": Nova (Ranger) is now level 4");
    rig.click("Ja");
    check(!app.own().canUndoCapture() && app.own().worn(Place.WEAPON) == null, "Andere Figur erhält keine fremde Rücknahme");
  }

  private static void imported() throws Exception {
    var rig = start();
    var app = rig.app;
    var own = app.own();
    var bases = app.gearCheck().bases();
    String xml = Files.readString(Path.of("test/charakter.xml")).replace("Charm Slots: 0", "Charm Slots: 6")
        .replace("</Build>", "<PlayerStat stat=\"Str\" value=\"90\"/>\n<PlayerStat stat=\"FireResist\" value=\"0\"/><PlayerStat stat=\"ColdResist\" value=\"0\"/><PlayerStat stat=\"LightningResist\" value=\"0\"/>\n</Build>")
        .replace("<Item id=\"7\">", "<Item id=\"800\">\nRarity: NORMAL\nRuby Charm\nItem Level: 12\nImplicits: 0\n</Item><Item id=\"7\">")
        .replace("name=\"Charm 6\"/>", "name=\"Charm 6\"/><Slot name=\"Charm 6\" itemId=\"800\"/>");
    var snap = Snapshot.parse(xml, bases);
    check(snap.gear().get(Place.CHARM6) != null && snap.gear().get(Place.BELT).charmLimit() == 6, "Platz sechs und Gürtelkopf eingelesen");
    app.importer().take(app.importer().plan(snap, true), xml);
    var broken = Snapshot.parse(xml.replace("itemId=\"800\"", "itemId=\"801\""), bases);
    check(broken.broken().contains(Place.CHARM6) && !app.importer().plan(broken, true).bare().contains(Place.CHARM6), "Fehlende Referenz überschreibt keinen belegten Platz");
    var partial = Snapshot.parse(xml.replace("Charm Slots: 6", "Charm Slots: 2").replaceAll("<Slot[^>]*name=\"Charm 6\"[^>]*/>", ""), bases);
    var blocked = app.importer().plan(partial, true);
    check(blocked.held().contains(Place.BELT) && !blocked.gear().containsKey(Place.BELT) && !blocked.bare().contains(Place.CHARM6), "Teilimport lässt Gürtel und ausgelassenen Charm zusammen");
    var smaller = Snapshot.parse(xml.replace("Charm Slots: 6", "Charm Slots: 2").replace("<Slot name=\"Charm 6\" itemId=\"800\"/>", ""), bases);
    var change = app.importer().plan(smaller, true);
    check(change.gear().containsKey(Place.BELT) && change.bare().contains(Place.CHARM6), "Ausdrücklich leerer Platz erlaubt den kleineren Gürtel");
    var club = new Item(GearTest.CLUB + "+11 to Strength\n");
    check(own.capture(Map.of(Place.WEAPON, club)) && own.now("Str") == 101, "Aktive Waffe erhöht die Stärke um elf");
    check(own.undoCapture() && own.now("Str") == 90 && !own.changedGear(), "Rücknahme stellt die ursprünglichen Werte wieder her");
    check(own.capture(Map.of(Place.WEAPON, club, Place.RING2, new Item(GearTest.RING))), "Waffe und Ring übernehmen");
    own.wear(Place.RING2, new Item(GearTest.RING + "+4 to Strength\n"));
    check(own.now("Str") == 105 && own.undoCapture() && own.now("Str") == 94 && own.changedGear(), "Nur die elf Punkte der Waffe zurücknehmen");
    check(own.capture(Map.of(Place.WEAPON3, club)) && own.now("Str") == 94, "Reserve ändert die aktive Stärke nicht");
    check(own.undoCapture() && own.canUndo() && own.worn(Place.CHARM6) != null, "Einlesen behält die eigene Rücknahme");
    var file = Files.createDirectory(rig.data.resolve("einstellungen.neu"));
    check(!app.importer().undo() && own.canUndo() && own.worn(Place.CHARM6) != null, "Fehlgeschlagene Rücknahme bleibt wiederholbar");
    Files.delete(file);
    app.importer().undo();
    check(own.worn(Place.CHARM6) == null && own.worn(Place.BELT) == null, "Zustand vor dem Einlesen");
  }

  private static void orderedUndo() throws Exception {
    var rig = start();
    var app = rig.app;
    var own = app.own();
    own.wear(Place.BELT, new Item(belt("Has 1 Charm Slot")));
    String xml = Files.readString(Path.of("test/charakter.xml")).replace("Charm Slots: 0", "Charm Slots: 6");
    var snap = Snapshot.parse(xml, app.gearCheck().bases());
    check(app.importer().take(app.importer().plan(snap, true), xml), "Größeren Gürtel einlesen");
    check(own.capture(Map.of(Place.CHARM6, new Item(CHARM))), "Sechsten Platz nach dem Einlesen belegen");
    app.guideWindow().show(GuideWindow.Tab.HERO, GuideWindow.IMPORT);
    rig.click("Letztes Einlesen zurücknehmen");
    rig.has(true, "Sechster Charm");
    rig.has(true, "Nimm zuerst die letzte Erfassung zurück");
    check(own.charmLimit() == 6 && own.canUndoCapture() && own.canUndo(), "Beide Rückwege bleiben erhalten");
    var again = new Rig(Rig.copy(rig.data), rig.log, true);
    var saved = again.app.own();
    check(saved.worn(Place.CHARM6) != null && !again.app.importer().undo(), "Auch nach dem Neustart kein Charm außerhalb des Gürtels");
    check(saved.undoCapture() && again.app.importer().undo(), "Erst Erfassung und dann Einlesen zurücknehmen");
    var last = new Rig(Rig.copy(again.data), rig.log, true).app;
    check(last.own().charmLimit() == 1 && last.own().worn(Place.CHARM6) == null && !last.importer().undo(),
        "Nach dem zweiten Neustart gilt der alte Gürtel und die Rücknahme ist verbraucht");
    check(own.undoCapture() && own.capture(Map.of(Place.RING, new Item(GearTest.RING))), "Unabhängigen Ring erfassen");
    check(app.importer().undo() && own.charmLimit() == 1 && own.worn(Place.RING).name().equals(new Item(GearTest.RING).name()),
        "Ein späterer Ring verhindert die Rückkehr zum alten Gürtel nicht");
    own.wear(Place.WEAPON, new Item(GearTest.CROSSBOW));
    var other = Snapshot.parse(xml.replace("Tense Crossbow", "Wooden Club"), app.gearCheck().bases());
    check(app.importer().take(app.importer().plan(other, true), xml) && own.capture(Map.of(Place.OFFHAND, new Item(GearTest.SHIELD))),
        "Schild nach dem Wechsel auf eine Einhandwaffe");
    check(!app.importer().undo() && own.worn(Place.OFFHAND) != null && own.undoCapture() && app.importer().undo(),
        "Die frühere Armbrust darf den späteren Schild nicht verdecken");
  }

  private static void interruptedImport() throws Exception {
    var rig = start();
    var app = rig.app;
    var own = app.own();
    var journal = rig.data.resolve("verlauf.txt");
    var original = rig.data.resolve("alt.txt");
    String xml = Files.readString(Path.of("test/charakter.xml"));
    var code = Snapshot.parse(xml, app.gearCheck().bases());
    var plan = app.importer().plan(code, true);
    Files.move(journal, original);
    Files.createDirectory(journal);
    check(!app.importer().take(plan, xml) && !own.canUndo() && own.worn(Place.WEAPON) == null,
        "Kein erfolgreicher Import bei blockiertem Verlauf");
    Files.delete(journal);
    Files.move(original, journal);
    var lock = Files.createDirectory(rig.data.resolve("einstellungen.neu"));
    String before = Files.readString(journal);
    check(!app.importer().take(plan, xml) && Files.readString(journal).equals(before), "Ohne Einstellungen bleibt auch der Verlauf alt");
    Files.delete(lock);
    check(app.importer().take(plan, xml), "Einlesen erneut versuchen");
    Files.move(journal, original);
    Files.createDirectory(journal);
    check(!app.importer().undo() && own.canUndo() && own.worn(Place.WEAPON) != null, "Die Rücknahme wartet auf den Verlauf");
    Files.delete(journal);
    Files.move(original, journal);
    var again = new Rig(Rig.copy(rig.data), rig.log, true);
    check(again.app.importer().undo() && again.app.own().worn(Place.WEAPON) == null, "Nach Neustart Rücknahme wiederholen");

    for (String end : List.of("", "\n", "\r\n")) {
      var dir = Files.createTempDirectory("einlesen");
      String prefix = "2026/01/01 10:00:00\t!weiter\n";
      String entry = "2026/01/01 10:00:01\t!einlesen-weg";
      Files.writeString(dir.resolve("verlauf.txt"), prefix + (end.isEmpty() ? "" : entry + end));
      Files.write(dir.resolve("einstellungen.txt"), List.of("# Einlesen\t" + prefix.length() + "\t1\t" + entry, "teil=alt", "teil=neu"));
      String expected = end.isEmpty() ? "alt" : "neu";
      check(new Storage(dir).get("teil", "").equals(expected) && new Storage(Rig.copy(dir)).get("teil", "").equals(expected),
          "Unterbrochene Rücknahme nach zwei Neustarts · " + expected);
    }
  }
}
