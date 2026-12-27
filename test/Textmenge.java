package vadem;

import java.nio.file.*;
import java.util.*;

/** Zählt, wie viele Wörter in jeder Ansicht zu sehen sind: jeden Schritt der Kampagne groß, klein und aufgeklappt, dazu die übrigen Seiten. */
public class Textmenge {
  private static final Set<String> SIGNS = Set.of("karte", "platz", "regler", "klein", "gross", "zu");
  /** So viele Wörter dürfen auf der Hauptansicht im Schnitt stehen, Kopfzeile und Knöpfe eingeschlossen. */
  private static final int MOST = 80;
  private static final Map<String, List<Integer>> SUMS = new LinkedHashMap<>();
  private static final List<String> DUMP = new ArrayList<>();

  static int words(List<String> texts) {
    return texts.stream().filter(t -> !SIGNS.contains(t)).mapToInt(t -> (int) Arrays.stream(t.split("\\s+")).filter(w -> w.matches(".*[\\p{L}\\d].*")).count()).sum();
  }

  private static void count(String kind, String where, Rig rig) {
    rig.app.refresh();
    var texts = rig.texts();
    SUMS.computeIfAbsent(kind, k -> new ArrayList<>()).add(words(texts));
    DUMP.add("== " + kind + " | " + where + " | " + words(texts) + "\n" + String.join("\n", texts.stream().filter(t -> !SIGNS.contains(t)).toList()));
  }

  private static void tryClick(Rig rig, String name) {
    if (rig.app.guideWindow().board().find(name) != null) rig.click(name);
  }

  public static void main(String[] args) throws Exception {
    java.awt.EventQueue.invokeAndWait(() -> {
      try {
        var d = Files.createTempDirectory("menge");
        var rig = new Rig(d.resolve("d"), d.resolve("Client.txt"), true);
        var app = rig.app;
        app.allowUpdates(false);
        app.allowKeys(false);
        app.allowItems(true);
        rig.zone("G1_1", 1, 5);
        rig.rise("Talvi", "Mercenary", 2, 10);
        app.remember("verteilt");
        app.hero();
        int seed = 10;
        for (var section : app.guide().sections()) {
          if (!section.isPlace() || section.act() >= Atlas.ACT || section.isAnyMap()) continue;
          rig.pass(120);
          rig.zone(section.id(), section.isTown() ? 15 : Math.max(1, section.level()), section.isTown() ? 1 : ++seed);
          for (var step : section.steps()) if (step.isStory() && app.progress().isOpen(step)) {
            app.refresh();
            count("Jetzt groß", section.name() + ", " + step.title(), rig);
            tryClick(rig, "klein");
            count("Jetzt klein", section.name() + ", " + step.title(), rig);
            tryClick(rig, "gross");
            if (app.guideWindow().board().find("Mehr dazu") != null) {
              rig.click("Mehr dazu");
              count("Jetzt groß mit „Mehr dazu“", section.name() + ", " + step.title(), rig);
              tryClick(rig, "Weniger");
            }
            app.remember("haken " + step.key());
          }
        }
        // Ziel und Abstecher
        var two = new Rig(d.resolve("e"), d.resolve("C2.txt"), true);
        app = two.app;
        app.allowUpdates(false); app.allowKeys(false); app.allowItems(true);
        two.zone("G1_1", 1, 5); two.rise("Talvi", "Mercenary", 2, 10); app.remember("verteilt");
        two.zone("G1_4", 5, 2); two.zone("G1_11", 10, 3);
        app.remember("verfolgen " + AimTest.CROWBELL);
        count("Ziel und Abstecher", "Ziel am Ort", two);
        two.click("klein"); count("Ziel und Abstecher klein", "Ziel am Ort", two); two.click("gross");
        app.remember("abstecher " + AimTest.SKULL);
        two.zone("G1_12", 11, 4);
        count("Ziel und Abstecher", "Abstecher am Ort", two);
        two.click("klein"); count("Ziel und Abstecher klein", "Abstecher am Ort", two); two.click("gross");
        two.zone("G1_town", 15, 1);
        count("Ziel und Abstecher", "Abstecher von der Stadt aus", two);
        app.guideWindow().show(GuideWindow.Tab.HERO, "");
        count("Charakter", "Übersicht", two);
        for (String page : new String[] {"teile", "boni", "build", "einlesen"}) { app.guideWindow().show(GuideWindow.Tab.HERO, page); count("Charakter", page, two); }
        app.own().wear(GearCheck.Place.BOOTS, new Item(GearTest.BARE_BOOTS));
        app.showItem(Copied.of(GearTest.BOOTS));
        count("Teil prüfen", "Stiefel gegen Stiefel", two);
        for (String page : new String[] {"", "wozu", "hilfe", "handbuch", "endgame", "ueber"}) { app.guideWindow().show(GuideWindow.Tab.LOOKUP, page); count("Nachschlagen", page, two); }
        app.guideWindow().openSettings();
        count("Einstellungen", "", two);
        SUMS.forEach((k, v) -> System.out.printf("%-30s %4d Ansichten, Wörter gesamt %6d, je Ansicht %5.1f, höchstens %d%n", k, v.size(), v.stream().mapToInt(i -> i).sum(), v.stream().mapToInt(i -> i).average().orElse(0), Collections.max(v)));
        double main = SUMS.get("Jetzt groß").stream().mapToInt(i -> i).average().orElse(0);
        if (main > MOST) throw new AssertionError("Auf der Hauptansicht stehen im Schnitt " + main + " Wörter, vereinbart sind höchstens " + MOST);
        if (args.length > 0) Files.writeString(Path.of(args[0]), String.join("\n\n", DUMP));
      } catch (Throwable e) { e.printStackTrace(); System.exit(1); }
    });
    System.exit(0);
  }
}
