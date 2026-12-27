package vadem;

import java.awt.EventQueue;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Der Weg durch die Kampagne: Nach einer Niederlage, bei freier Reihenfolge und nach dem Sieg muss der nächste Schritt stimmen. */
public class RouteTest {
  private static final List<List<Integer>> ORDERS = List.of(List.of(0, 1, 2), List.of(0, 2, 1), List.of(1, 0, 2), List.of(1, 2, 0), List.of(2, 0, 1), List.of(2, 1, 0));
  private static final List<String> FAILED = new ArrayList<>();
  private static Path folder;
  private static int rigs;

  public static void main(String[] args) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { e.printStackTrace(); System.exit(1); });
    folder = Files.createTempDirectory("route");
    EventQueue.invokeAndWait(() -> {
      part("Jeden Kampf erst verlieren, dann gewinnen, und dabei nur Vadem folgen", () -> new Player(true).playAll());
      part("Dasselbe ohne Niederlagen", () -> new Player(false).playAll());
      part("Drei Wege in Akt 2 in jeder Reihenfolge", () -> anyOrder("G2_5_1", "G2_8", List.of(List.of("G2_5_1", "G2_5_2"), List.of("G2_4_1", "G2_4_2", "G2_4_3"), List.of("G2_6", "G2_7")), "G2_town", "Horn am Sandsturm blasen"));
      part("Drei Inseln in Akt 4 in jeder Reihenfolge", () -> anyOrder("G4_3_1", "G4_8b", List.of(List.of("G4_3_1", "G4_3_2"), List.of("G4_7"), List.of("G4_5_1", "G4_5_2")), "G4_town", "Mit drei Waffenteilen zum Hooded One, dann nach Arastas"));
      part("Drei Träume in Akt 6 in jeder Reihenfolge", () -> anyOrder("G6_1", "G6_5", List.of(List.of("G6_2"), List.of("G6_3"), List.of("G6_4")), "G6_1", "Nach allen drei Träumen: Oriana's Dream"));
      part("Frage nach dem Kampf", RouteTest::question);
      part("Gemeldeter Sieg: noch im Gebiet zurück in die Stadt", RouteTest::told);
      part("Wieder öffnen", RouteTest::reopened);
      part("The Rust King und Zicoatl", RouteTest::between);
      part("Der Boss spricht nach seinem Siegsatz weiter", RouteTest::speaksOn);
      part("Wege", RouteTest::ways);
      part("Text und Ring", RouteTest::rings);
      part("Ein Spieler, der nie etwas anklickt", RouteTest::silent);
      part("Die Abgabe von Lachlanns Ring", RouteTest::handover);
      part("In eine Stadt aus einem anderen Akt", RouteTest::otherTown);
    });
    System.out.println(FAILED.isEmpty() ? "Alles stimmt" : "FEHLER in: " + String.join(", ", FAILED));
    System.exit(FAILED.isEmpty() ? 0 : 1);
  }

  private interface Part {
    void run() throws Exception;
  }

  private static void part(String name, Part part) {
    System.out.println("-- " + name);
    try {
      part.run();
    } catch (Exception | AssertionError e) {
      String text = String.valueOf(e.getMessage());
      System.out.println("FEHLER " + text.substring(0, Math.min(700, text.length())));
      if (!(e instanceof AssertionError)) e.printStackTrace(System.out);
      FAILED.add(name);
    }
  }

  private static void same(Object wanted, Object found, String what) {
    Checks.check(wanted.equals(found), what + ": " + found);
  }

  private static void same0(Object wanted, Object found, String what) {
    Checks.check0(wanted.equals(found), what + ": " + found + " statt " + wanted);
  }

  // ---------- Ein Spieler, der nur tut, was Vadem sagt ----------

  /** Kennt den wirklichen Stand und vergleicht ihn mit dem, was Vadem als Nächstes nennt. */
  private static final class Player {
    final Rig rig;
    final boolean loses;
    /** Was im Spiel wirklich geschafft ist. */
    final Set<Guide.Step> won = new HashSet<>();
    final Set<Guide.Step> lost = new HashSet<>();
    final List<String> way = new ArrayList<>();
    int seed = 100;

    Player(boolean loses) throws Exception {
      this.loses = loses;
      String name = "spieler" + ++rigs;
      rig = new Rig(folder.resolve(name), folder.resolve(name + ".txt"), true);
      rig.app.allowUpdates(false);
      enter("G1_1");
      rig.line(": Talvi (Ranger) is now level 2");
    }

    /** Geht in ein anderes Gebiet, nachdem hier genug Zeit für einen Kampf war. */
    void enter(String id) throws Exception {
      if (rig.app.progress().zone.equals(id)) return;
      rig.pass(120);
      go(id);
    }

    void go(String id) throws Exception {
      var section = rig.app.guide().sections().stream().filter(s -> s.id().equals(id)).findFirst().orElseThrow();
      rig.zone(id, Math.max(1, section.level()), section.isTown() ? 1 : seed++);
    }

    Guide.Step next() {
      var next = rig.app.route().next();
      if (next == null) throw new AssertionError("Kein nächster Schritt in " + rig.app.progress().zone + " nach " + way);
      return next;
    }

    String town(Guide.Step step) {
      return "G" + step.section().act() + "_town";
    }

    boolean isFight(Guide.Step step) {
      return !step.get("boss").isEmpty() || !step.get("frage").isEmpty();
    }

    void playAll() throws Exception {
      playUntil("G_Endgame_Town");
      System.out.println("    " + way.size() + " Schritte, " + lost.size() + " Niederlagen");
      Checks.check(loses ? lost.size() > 25 : lost.isEmpty(), "Von The Riverbank bis The Ziggurat Refuge, jeder Schritt zur richtigen Zeit");
    }

    void playUntil(String zone) throws Exception {
      for (int i = 0; !next().section().id().equals(zone); i++) {
        if (i > 400) throw new AssertionError("Kommt nicht weiter: " + way.subList(way.size() - 8, way.size()));
        play(next());
      }
    }

    /** Der letzte Pflichtschritt seines Gebiets, meist der Kampf. */
    boolean isLast(Guide.Step step) {
      return step.equals(step.section().steps().stream().filter(Guide.Step::isStory).reduce((a, b) -> b).orElseThrow());
    }

    /** Einmal hingehen und tun, was dasteht. */
    void play(Guide.Step step) throws Exception {
      check(step);
      enter(step.section().id());
      if (!step.get("mit").isEmpty()) {
        // Der Kampf dazu liegt in einem Nebengebiet.
        enter(rig.app.guide().sections().stream().filter(s -> s.steps().stream().anyMatch(x -> x.title().equals(step.get("mit")))).findFirst().orElseThrow().id());
        play(next());
        return;
      }
      var here = next();
      // Unterwegs ist manchmal erst etwas anderes dran, zum Beispiel der Weg dorthin.
      if (!here.equals(step)) check(here);
      if (!here.section().id().equals(step.section().id())) return;
      if (loses && isFight(here) && lost.add(here)) lose(here);
      else win(here);
    }

    private void check(Guide.Step step) {
      way.add(step.key());
      Checks.check0(!won.contains(step), "Schon geschafft und trotzdem dran: " + step.key() + " nach " + tail());
      for (var before : rig.app.guide().before(step.section())) Checks.check0(won.contains(before), "„" + step.key() + "“ kommt vor dem Sieg in „" + before.key() + "“, nach " + tail());
    }

    private List<String> tail() {
      return way.subList(Math.max(0, way.size() - 6), way.size());
    }

    void lose(Guide.Step step) throws Exception {
      rig.line(": Talvi has been slain.");
      // In manche Stadt kommt man erst nach dem Sieg. Dort steht man am letzten Checkpoint wieder auf.
      if (Progress.isSide(step.section())) enter(step.section().get("von"));
      else if (!step.get("fertig").contains(town(step))) enter(town(step));
      if (rig.app.route().unsure() != null) rig.click("Noch nicht");
      Checks.check0(rig.app.route().unsure() == null, "Fragt gleich noch einmal nach " + step.key());
      // Was in der Stadt schon vorher zu tun war, geht vor.
      for (var here = next(); here.section().isTown() && here.section().id().equals(rig.app.progress().zone) && here.section().index() < step.section().index(); here = next()) {
        check(here);
        win(here);
      }
      var next = next();
      boolean free = !step.section().get("gruppe").isEmpty() && next.section().get("gruppe").equals(step.section().get("gruppe"));
      boolean hub = Progress.isSide(step.section()) && next.section().id().equals(step.section().get("von"));
      Checks.check0(next.section().id().equals(step.section().id()) || free || hub, "Nach der Niederlage bei „" + step.key() + "“ steht „" + next.key() + "“ da");
      check(next);
    }

    void win(Guide.Step step) throws Exception {
      won.add(step);
      String signals = step.get("fertig");
      if (step.section().isTown()) {
        rig.app.remember("haken " + step.key());
      } else if (!signals.isEmpty()) {
        tell(signals.split("\\|\\|")[0]);
        step.section().steps().stream().filter(s -> s.isStory() && s.get("fertig").equals(signals)).forEach(won::add);
      } else if (!step.get("frage").isEmpty()) {
        var section = step.section();
        enter(Progress.isSide(section) ? section.get("von") : town(step));
        Checks.check0(step.equals(rig.app.route().unsure()), "Nach „" + step.key() + "“ kommt keine Frage, sondern " + rig.app.route().unsure());
        rig.click("Ja, weiter");
        // Der Kampf ist aus, der Schritt aber nicht: Es fehlt noch, was danach zu tun ist.
        if (!step.get("danach").isEmpty()) {
          Checks.check0(!rig.app.progress().isDone(step), "Nach dem Sieg fehlt noch etwas: " + step.key());
          rig.app.remember("haken " + step.key());
        }
        section.steps().subList(0, section.steps().indexOf(step) + 1).stream().filter(Guide.Step::isStory).forEach(won::add);
        for (var s : rig.app.guide().sections()) for (var x : s.steps()) if (x.get("mit").equals(step.title())) won.add(x);
      } else rig.app.remember("haken " + step.key());
      rig.app.refresh();
      Checks.check0(rig.app.progress().isDone(step), "Nach dem Sieg noch offen: " + step.key());
    }

    /** Lässt das Spiel melden, was in der Anleitung unter „fertig“ steht. */
    void tell(String way) throws Exception {
      for (String signal : way.split("->|&&")) {
        String text = signal.strip().replaceFirst("^hier ", "").replaceFirst("^in \\S+ ", "").replaceFirst("^\\d+x ", "");
        if (text.startsWith("gebiet ")) enter(text.substring(7).split(",")[0]);
        else if (text.startsWith("You have")) rig.line(": " + text + ".");
        else if (text.endsWith(":")) rig.line(text + " Hm.");
        else rig.line(text.contains(": ") ? text : "Jemand: " + text);
      }
    }
  }

  // ---------- Freie Reihenfolge ----------

  /** Spielt drei Wege in jeder Reihenfolge und verliert dabei den ersten Kampf. Erst nach allen dreien darf der Schritt danach kommen. */
  private static void anyOrder(String start, String after, List<List<String>> ways, String hub, String then) throws Exception {
    for (var order : ORDERS) {
      var player = new Player(false);
      player.playUntil(start);
      var app = player.rig.app;
      boolean first = true;
      for (int number : order) {
        var zones = ways.get(number);
        for (String zone : zones) {
          player.enter(zone);
          while (player.next().section().id().equals(zone) && (!zone.equals(zones.getLast()) || !player.isLast(player.next()))) {
            var step = player.next();
            player.win(step);
            if (!app.progress().zone.equals(zone)) break;
          }
        }
        var fight = app.guide().sections().stream().filter(s -> s.id().equals(zones.getLast())).flatMap(s -> s.steps().stream()).filter(Guide.Step::isStory).reduce((a, b) -> b).orElseThrow();
        if (first) {
          player.rig.line(": Talvi has been slain.");
          player.enter(hub);
          if (app.route().unsure() != null) player.rig.click("Noch nicht");
          Checks.check0(app.progress().isOpen(fight) && !player.rig.texts().contains(then), "Nach der Niederlage schon weiter, Reihenfolge " + order);
          player.enter(zones.getLast());
        }
        first = false;
        player.win(fight);
        player.enter(hub);
        boolean last = number == order.getLast();
        var here = app.route().here(true).stream().map(Guide.Step::title).toList();
        same0(last, here.contains(then), "Nach dem Sieg über „" + fight.title() + "“ in der Reihenfolge " + order + " steht da " + here + ". Schritt danach");
        // Was man mitbringt, wird gleich abgegeben, egal in welcher Reihenfolge.
        for (var town : app.guide().sections()) if (town.id().equals(hub) && !town.get("gruppe").isEmpty())
          for (var step : town.steps()) if (step.isStory()) same0(app.guide().before(town).contains(fight), here.contains(step.title()), "„" + step.title() + "“ nach „" + fight.title() + "“ in der Reihenfolge " + order);
      }
      player.playUntil(after);
    }
    System.out.println("ok  " + ORDERS.size() + " Reihenfolgen, danach immer: " + then);
  }

  // ---------- Einzelne Lagen ----------

  private static void question() throws Exception {
    var player = new Player(false);
    player.playUntil("G2_12");
    var rig = player.rig;
    player.enter("G2_12");
    rig.has(false, "Ist Jamanra besiegt?");
    rig.line(": Talvi has been slain.");
    player.enter("G2_town");
    rig.has(true, "Ist Jamanra besiegt?");
    rig.has(true, "Daran erkennst du es: Rechts in der Questliste steht bei „The Trail of Corruption“ ein neuer Satz.");
    rig.has(false, "Mit dem Hooded One im Schrein reden\n");
    rig.click("klein");
    same("Jamanra, the Abomination töten", rig.brief(), "Kleine Ansicht vor der Antwort");
    rig.click("gross");
    rig.click("Noch nicht");
    rig.has(false, "Ist Jamanra besiegt?");
    same("Jamanra, the Abomination töten", rig.app.route().next().title(), "Nach „Noch nicht“");
    player.enter("G1_town");
    rig.has(false, "Ist Jamanra besiegt?");
    player.enter("G2_12");
    rig.pass(28);
    player.go("G2_town");
    rig.has(false, "Ist Jamanra besiegt?");
    same("Jamanra, the Abomination töten", rig.app.route().next().title(), "Nur kurz hineingesehen");
    player.enter("G2_12");
    rig.pass(28);
    rig.line("Jamanra, the Abomination: Ten thousand spears!");
    player.go("G2_town");
    rig.has(true, "Ist Jamanra besiegt?");
    rig.click("Ja, weiter");
    rig.has(false, "Ist Jamanra besiegt?");
    same("Mit dem Hooded One im Schrein reden", rig.app.route().next().title(), "Nach „Ja, weiter“");
    rig.click("Erledigt: ");
    rig.click("Jamanra, the Abomination töten");
    rig.clickBelow("Jamanra, the Abomination töten", "Wieder öffnen");
    rig.has(true, "Ist Jamanra besiegt?");
    same("Jamanra, the Abomination töten", rig.app.route().next().title(), "Verklickt und zurückgenommen");

    var silent = new Player(false);
    silent.playUntil("G2_12");
    silent.enter("G2_12");
    silent.enter("G2_town");
    silent.enter("G3_1");
    same("Das Ziggurat Encampment finden", silent.next().title(), "Wer nicht antwortet und weiterzieht");
    silent.enter("G2_town");
    Checks.check(silent.rig.app.route().unsure() == null, "Danach wird nicht mehr gefragt");

    // Jeder Stadtabschnitt, der auf einen Kampf wartet, muss auch erfahren können, wie er ausging.
    var guide = rig.app.guide();
    for (var town : guide.sections()) if (guide.asksIn(town.id()) && town.hasStory())
      for (var fight : guide.before(town)) {
        boolean told = !fight.get("fertig").isEmpty() && !fight.get("fertig").contains("gebiet ");
        Checks.check0(told || fight.get("frage").endsWith("?"), "Weder Meldung noch Frage: " + fight.key());
        Checks.check0(!town.get("wenn").contains("->"), "Wartet zusätzlich auf die Stadt: " + town.name() + ", " + town.get("wenn"));
      }
    System.out.println("ok  Zu jedem Kampf vor einem Stadtabschnitt gibt es eine Meldung oder eine Frage");
  }

  private static void told() throws Exception {
    for (String[] boss : new String[][] {{"G1_15", "The Hooded One: Allow me to clear your mind, if only for a moment.", "Mit dem Hooded One reden und abreisen"}, {"G2_3", "Jamanra, the Risen King: We will finish this, but not today.", "Zarka und Asala ansprechen"},
        {"G2_4_3", "The Water Goddess: At last... death... Thank you...", "Essence of Water zu Zarka"}, {"G4_11_2", "Tavakai: What... what have I done?", "Hooded One, dann mit Makoru nach Oriath"}}) {
      var player = new Player(false);
      player.playUntil(boss[0]);
      player.enter(boss[0]);
      var app = player.rig.app;
      if (boss[0].equals("G2_4_3")) player.rig.line("Azarian, the Forsaken Son: She didn't... want me...");
      Checks.check0(player.next().section().id().equals(boss[0]), "Vor dem Sieg: " + player.next().key());
      player.rig.line("Jemand: " + boss[1].substring(boss[1].indexOf(": ") + 2));
      Checks.check0(player.next().section().id().equals(boss[0]), "Schreibt ein Spieler den Satz, zählt er nicht: " + boss[1]);
      player.rig.line(boss[1]);
      same(boss[2], player.next().title(), "Gleich nach dem Sieg in " + app.route().placeName());
      player.rig.has(true, "Portal in die Stadt, nach ");
      Checks.check0(app.route().unsure() == null, "Fragt trotz Meldung");
    }
  }

  private static void reopened() throws Exception {
    var player = new Player(false);
    player.playUntil("G1_15");
    player.enter("G1_15");
    var rig = player.rig;
    rig.line("Count Geonor: Keep digging!");
    var geonor = player.next();
    rig.line("The Hooded One: Allow me to clear your mind.");
    rig.app.remember("offen " + geonor.key());
    Checks.check(rig.app.progress().isOpen(geonor), "Wieder geöffnet, die alte Meldung zählt nicht mehr");
    rig.line("The Hooded One: Allow me to clear your mind.");
    Checks.check(rig.app.progress().isDone(geonor), "Eine neue Meldung zählt");
    rig.app.remember("offen " + geonor.key());
    player.enter("G1_town");
    Checks.check(rig.app.progress().isOpen(geonor), "Die Stadt beweist keinen Sieg");
    player.enter("G2_1");
    Checks.check(rig.app.progress().isDone(geonor), "Wer danach in Akt 2 ankommt, hat gewonnen");

    var crowbell = rig.app.guide().sections().stream().filter(s -> s.id().equals("G1_11")).flatMap(s -> s.steps().stream()).filter(s -> s.title().startsWith("The Crowbell")).findFirst().orElseThrow();
    rig.app.remember("haken " + crowbell.key());
    rig.app.remember("offen " + crowbell.key());
    Checks.check(rig.app.progress().isOpen(crowbell), "Ein Bonus bleibt offen, nur weil man weitergezogen ist");
    player.enter("G1_11");
    rig.line(": You have received 2 Passive Skill Points.");
    Checks.check(rig.app.progress().isDone(crowbell), "Die Punktemeldung danach zählt");
  }

  private static void between() throws Exception {
    var player = new Player(false);
    player.playUntil("G1_5");
    var rig = player.rig;
    player.enter("G1_5");
    rig.line("The Rust King: Interloper!");
    player.enter("G1_town");
    same("Runen zu Renly bringen", player.next().title(), "Nach dem Kampf ohne Niederlage in der Stadt");
    rig.has(false, "Ist The Rust King besiegt?");
    rig.has(true, "The Rust King töten, dann in die Stadt");
    player.enter("G1_5");
    rig.line("The Rust King: Interloper!");
    rig.line(": Talvi has been slain.");
    rig.line("The Rust King: For the clan!");
    player.enter("G1_town");
    same("The Rust King töten, dann in die Stadt", player.next().title(), "Nach der Niederlage in der Stadt");
    rig.click("Noch nicht");
    player.enter("G1_4");
    same("The Rust King töten, dann in die Stadt", player.next().title(), "Auf dem Rückweg durch The Grelwood");
    player.enter("G1_5");
    rig.line("The Rust King: Interloper!");
    player.enter("G1_town");
    same("Runen zu Renly bringen", player.next().title(), "Nach dem Sieg");
    player.enter("G1_4");
    same("Drei Siegel am Tree of Souls zerstören", player.next().title(), "Danach in The Grelwood");

    var second = new Player(false);
    second.playUntil("G3_6_2");
    second.enter("G3_6_2");
    second.enter("G3_town");
    Checks.check(second.rig.app.route().unsure() == null, "Generatoren noch aus: Nach Zicoatl wird nicht gefragt");
    second.enter("G3_6_2");
    second.rig.line("Alva: The Soul Core is charged! Why don't you do the honours?");
    second.enter("G3_town");
    second.rig.has(true, "Hast du den Large Soul Core von Zicoatl?");
    second.rig.click("Noch nicht");
    second.enter("G3_3");
    same("Zicoatl töten, Large Soul Core nehmen", second.next().title(), "Ohne Kern in den Jungle Ruins");
    second.enter("G3_6_2");
    second.enter("G3_3");
    same("Large Soul Core in den Steinaltar setzen", second.next().title(), "Gleich nach dem Kampf per Wegpunkt zurück");
  }

  private static void speaksOn() throws Exception {
    var player = new Player(false);
    player.playUntil("G2_4_3");
    player.enter("G2_4_3");
    var rig = player.rig;
    var azarian = rig.app.guide().sections().stream().filter(s -> s.id().equals("G2_4_3")).flatMap(s -> s.steps().stream()).filter(s -> s.title().equals("Azarian töten")).findFirst().orElseThrow();
    rig.line("Azarian, the Forsaken Son: You left a child to die. He holds a new loyalty now.");
    rig.line("Azarian, the Forsaken Son: She didn't... want me...");
    Checks.check(rig.app.progress().isDone(azarian), "Der Satz am Ende gilt als Sieg");
    rig.line("Azarian, the Forsaken Son: My King nears!");
    Checks.check(rig.app.progress().isOpen(azarian), "Spricht er danach weiter, ist der Kampf wieder offen");
    rig.line("Azarian, the Forsaken Son: She didn't... want me...");
    Checks.check(rig.app.progress().isDone(azarian), "Der Satz kommt noch einmal, und er schweigt");
    player.enter("G2_town");
    player.enter("G2_4_3");
    rig.line("Azarian, the Forsaken Son: My King nears!");
    Checks.check(rig.app.progress().isDone(azarian), "Bei einem späteren Besuch zu hören, ändert nichts mehr");
  }

  /**
   * Der Satz unter „Hin“ und der goldene Ring meinen dieselbe Stelle, von jedem gezeichneten Gebiet in jedes andere, vor
   * dem ersten Besuch und nach der ganzen Kampagne.
   */
  private static void rings() throws Exception {
    for (boolean toured : new boolean[] {false, true}) {
      var player = new Player(false);
      if (toured) player.playUntil("G_Endgame_Town");
      var app = player.rig.app;
      var route = app.route();
      int compared = 0;
      for (var from : app.guide().sections()) {
        if (from.act() < 1 || from.act() > 6 || app.maps().of(from.id()).isEmpty()) continue;
        player.enter(from.id());
        var sketch = app.maps().of(from.id()).getFirst();
        for (var target : app.guide().sections()) {
          if (target.act() < 1 || target.act() > 6 || target.id().equals(from.id())) continue;
          String text = route.travel(target);
          String way = from.name() + " nach " + target.name() + ": " + text;
          for (var place : route.wayTo(target.steps().getFirst(), sketch)) {
            compared++;
            if (place.type().equals("wegpunkt")) Checks.check0(text.matches("(?s)(?:Falls freigeschaltet: )?Wegpunkt.*") || !text.startsWith("Von hier") && !text.startsWith("Portal") && !text.contains(from.name()), "Ring am Wegpunkt, " + way);
            else Checks.check0(text.contains(place.name().replaceFirst("^The ", "")), "Ring auf " + place.name() + ", " + way);
          }
        }
        if (!toured) break;
      }
      System.out.println("ok  Text und goldener Ring gleich, " + (toured ? "nach der Kampagne" : "am Anfang") + ": " + compared);
    }
    var sailor = new Player(false);
    sailor.playUntil("G4_town");
    sailor.enter("G4_town");
    ring(sailor, "G4_3_1", "Makoru");
    var caravan = new Player(false);
    caravan.playUntil("G2_town");
    caravan.enter("G2_town");
    ring(caravan, "G2_10_1", "Desert Map");
    caravan.enter("G2_1");
    ring(caravan, "G2_town", "");
  }

  /** Worauf der goldene Ring zeigt, wenn es in dieses Gebiet geht. */
  private static void ring(Player player, String target, String wanted) {
    var app = player.rig.app;
    var step = app.guide().section(target).steps().getFirst();
    same(wanted.isEmpty() ? List.of() : List.of(wanted), app.route().wayTo(step, app.maps().of(app.progress().zone).getFirst()).stream().map(Maps.Place::name).toList(), app.route().travel(step.section()) + " Ring");
  }

  /**
   * Er geht den Hauptweg, kehrt nach jedem Gebiet in die Stadt zurück und klickt nie auf „Erledigt“. Vadem erfährt nur,
   * was im Log steht. Trotzdem steht nie groß da, was er schon getan hat: Eine Abgabe nur beim ersten Besuch, und ist
   * offen, wie es im Gebiet ausging, fragt Vadem danach.
   */
  private static void silent() throws Exception {
    var player = new Player(false);
    var rig = player.rig;
    var app = rig.app;
    var shown = new HashSet<Guide.Step>();
    int stops = 0;
    int asked = 0;
    for (var section : app.guide().sections()) {
      if (section.act() < 1 || section.act() > 6 || section.isTown() || !section.hasStory()) continue;
      player.enter(section.id());
      rig.pass(120);
      for (var step : section.steps()) if (step.isStory()) for (String signal : step.get("fertig").split("\\|\\|")[0].split("->|&&")) if (!signal.isBlank() && !signal.contains("gebiet ")) player.tell(signal);
      player.enter("G" + section.act() + "_town");
      stops++;
      var big = player.next();
      var question = app.route().unsure();
      if (question != null) asked++;
      boolean exit = big.title().matches("(Ausgang|Eingang) zu .*") && !app.progress().wasVisited(big.section().get("weiter"));
      boolean waysOut = exit || app.route().finish(big).startsWith("Sobald du in ") || !big.get("mit").isEmpty();
      // Nach diesem Kampf kommt man von selbst in die nächste Stadt. Wer in der alten steht, hat ihn noch vor sich.
      boolean ahead = big.section().index() > section.index() || big.section().get("weiter").endsWith("_town") && !big.section().isTown();
      if (big.section().isTown()) Checks.check0(shown.add(big), "Steht zum zweiten Mal groß da: " + big.key() + " nach " + section.name());
      else Checks.check0(ahead || waysOut || question != null && question.section().index() >= big.section().index(), "Nach " + section.name() + " steht „" + big.key() + "“ groß da, und Vadem fragt " + (question == null ? "nichts" : question.get("frage")));
    }
    Checks.check(stops > 60 && asked > 25, stops + " Halte ohne einen Klick, " + asked + "-mal gefragt, nie etwas Erledigtes groß");
  }

  /** Beim ersten Besuch nach Lachlann steht die Abgabe groß, danach fragt Vadem nur noch und zeigt groß den Weg. */
  private static void handover() throws Exception {
    var player = new Player(false);
    player.playUntil("G1_7");
    player.enter("G1_7");
    var rig = player.rig;
    var app = rig.app;
    player.enter("G1_8");
    player.enter("G1_9");
    player.enter("G1_7");
    rig.line("Lachlann the Lost: At last! It's open! Praise the First Ones!");
    rig.line("Lachlann of Endless Lament: Together... at last...");
    player.enter("G1_town");
    same("Una den Ring von Lachlann geben", player.next().title(), "Beim ersten Besuch steht die Abgabe groß");
    Checks.check(app.route().unsure() == null, "Und Vadem fragt noch nicht");
    player.enter("G1_11");
    player.enter("G1_town");
    same("Ausgang zu Ogham Farmlands finden", player.next().title(), "Beim zweiten Besuch steht groß der Weg");
    rig.has(true, "Hat Una den Ring von Lachlann schon?");
    rig.has(true, "Er kann dir jetzt Gegenstände identifizieren.");
    rig.click("Noch nicht");
    same("Una den Ring von Lachlann geben", player.next().title(), "„Noch nicht“: Una steht gleich daneben");
    rig.has(false, "Hat Una den Ring von Lachlann schon?");
    player.enter("G1_11");
    same("Ausgang zu Ogham Farmlands finden", player.next().title(), "Unterwegs geht der Weg vor");
    rig.has(true, "Noch nicht abgehakt: 1");
    player.enter("G1_town");
    rig.click("Ja, weiter");
    same("Ausgang zu Ogham Farmlands finden", player.next().title(), "„Ja“ hakt die Abgabe ab");
    player.enter("G1_11");
    player.enter("G1_town");
    rig.has(false, "Lachlann");
  }

  /** Ein Portal führt in die Stadt des Akts, in dem man ist. In eine andere geht es über den Wegpunkt. */
  private static void otherTown() throws Exception {
    var player = new Player(false);
    player.playUntil("G3_3");
    var app = player.rig.app;
    var caravan = app.guide().section("G2_town");
    player.enter("G3_town");
    same("Wegpunkt „The Ardura Caravan“ auf der Weltkarte anklicken.", app.route().travel(caravan), "Von Stadt zu Stadt");
    player.enter("G3_3");
    same("Portal in die Stadt, dort über den Wegpunkt nach The Ardura Caravan.", app.route().travel(caravan), "Von draußen in eine andere Stadt");
    same("Portal in die Stadt, nach Ziggurat Encampment.", app.route().travel(app.guide().section("G3_town")), "Von draußen in die Stadt des Akts");
    player.enter("G2_5_1");
    same("Portal in die Stadt, nach The Ardura Caravan.", app.route().travel(caravan), "Wer zurück in Akt 2 ist, landet dort");
  }

  private static void ways() throws Exception {
    var player = new Player(false);
    var app = player.rig.app;
    var route = app.route();
    for (var section : app.guide().sections()) {
      if (section.act() < 1 || section.act() > 6) continue;
      String way = route.travel(section);
      boolean special = !section.get("reise").isEmpty() || !section.get("erstmals").isEmpty();
      Checks.check0(!special || !way.contains("zu Fuß") && !way.contains("Portal in die Stadt"), "Vor dem ersten Besuch: " + section.name() + ": " + way);
      Checks.check0(!way.contains("Portal in die Stadt") || section.id().equals("G1_town"), "Portal in eine Stadt, in der man noch nie war: " + section.name() + ": " + way);
      for (var from : app.guide().sections()) if (from.get("wp").equals("nein")) Checks.check0(!way.contains("Wegpunkt „" + from.name() + "“"), "Wegpunkt, den es nicht gibt: " + way);
    }
    player.playUntil("G_Endgame_Town");
    for (var section : app.guide().sections()) {
      if (section.act() < 1 || section.act() > 6 || !app.progress().wasVisited(section.id())) continue;
      String way = route.travel(section);
      boolean special = !section.get("reise").isEmpty() || !section.get("erstmals").isEmpty();
      Checks.check0(!special || !way.contains("zu Fuß"), "Nach dem ersten Besuch: " + section.name() + ": " + way);
      Checks.check0(!section.isTown() || way.startsWith(app.route().isInTown() ? "Wegpunkt „" + section.name() : "Portal in die Stadt") || section.id().equals(app.progress().zone), "Stadt nach dem ersten Besuch: " + way);
    }
    System.out.println("ok  Wege vor und nach dem ersten Besuch");
  }
}
