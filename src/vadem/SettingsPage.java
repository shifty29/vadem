package vadem;

import java.util.List;

/** Die Einstellungen: Aussehen von Fenster und Karte, Tasten und Programm. */
final class SettingsPage {
  private final App app;
  private final Settings settings;
  private final Board board;
  private final GuideWindow window;

  SettingsPage(App app, Board board, GuideWindow window) {
    this.app = app;
    settings = app.settings();
    this.board = board;
    this.window = window;
  }

  void build() {
    board.heading("Dieses Fenster");
    percent("Hintergrund", "anleitung.sichtbar", 88, 0, 100);
    board.slider("Schriftgröße", settings.get("schrift", 100) + " %", settings.get("schrift", 100), 80, 150, v -> {
      int step = Math.round(v / 5f) * 5;
      if (step == settings.get("schrift", 100)) return;
      app.setScale(step);
      app.refresh();
    });
    board.stepper("Schriftdicke", Theme.weightName(settings.get("schriftdicke", 0)), () -> app.changeWeight(-1), () -> app.changeWeight(1));
    board.toggle("Namen farbig markieren", settings.isColored(), () -> app.toggle("farben"));
    board.heading("Karte");
    board.toggle("Karte anzeigen", settings.isMapOn(), app::toggleMap);
    percent("Hintergrund", "karte.sichtbar", 45, 0, 100);
    percent("Linien, Zeichen", "karte.zeichen", 100, 20, 100);
    board.slider("Größe", settings.get("karte.groesse", 260) + "", settings.get("karte.groesse", 260), MapWindow.SMALLEST, 480, v -> {
      settings.set("karte.groesse", Math.round(v / 10f) * 10);
      app.refresh();
    });
    board.gap(3);
    board.text("Klicks auf die Karte gehen ins Spiel. Verschieben und eigene Zeichen:", 12.5, false, Theme.SOFT);
    board.gap(5);
    boolean editing = app.mapWindow().isEditing();
    board.buttons(List.of(new Board.Button(editing ? "Fertig" : "Karte bearbeiten", editing ? Board.Look.MAIN : Board.Look.SECOND, window.then(() -> app.mapWindow().setEditing(!editing)))));
    board.heading("Tasten im Spiel");
    key("Karte ein oder aus", "karte");
    key("Fenster ein oder aus", "anleitung");
    if (settings.mayReadItems()) key("Gegenstand prüfen", "gegenstand");
    key("Fenster an den anderen Platz", "platz");
    board.gap(3);
    var refused = app.keys().refused();
    board.text(!refused.isEmpty() ? String.join(" und ", refused) + (refused.size() == 1 ? " ist blockiert, ein anderes Programm benutzt sie" : " sind blockiert, andere Programme benutzen sie") + " schon. Nimm eine andere."
        : "Gelten nur, solange das Spiel im Vordergrund ist, und sollten dort frei sein.", 12.5, false, refused.isEmpty() ? Theme.SOFT : Theme.WARN);
    board.heading("Fenster des Spiels");
    board.toggle("Zur Seite rücken, wenn du sie öffnest", settings.makesRoom(), () -> app.toggleKeys("platzmachen"));
    if (settings.makesRoom()) {
      board.gap(3);
      board.stepper("Platz für Itemtext", settings.itemSpace() + " %", itemSpace(-25), itemSpace(25));
      board.gap(3);
      board.text("100 % hält neben dem Inventar eine weitere Inventarbreite frei, soweit Platz ist. Vadem sieht den Text im Spiel nicht. Bei Bedarf „Nur Leiste“ wählen, danach „Weiterlesen“.", 12.5, false, Theme.SOFT);
      board.gap(5);
      board.text("Wähle die Tasten wie im Spiel (A–Z oder 0–9). Weitere Menüs nach Seite zuordnen. Bei Vollbild bleibt die Mitte frei. Nach dem Schließen per Maus „Wie vorher“ oder Esc wählen.", 12.5, false, Theme.SOFT);
      board.gap(3);
      for (var panel : Panels.ALL) {
        int letter = app.keys().letter(panel);
        board.stepper(panel.name(), letter == 0 ? "keine" : "" + (char) letter, () -> app.keys().changeLetter(panel, -1), () -> app.keys().changeLetter(panel, 1));
        board.gap(3);
      }
    }
    board.heading("Programm");
    board.toggle("Gegenstände auf Tastendruck prüfen", settings.mayReadItems(), () -> app.allowItems(!settings.mayReadItems()));
    board.gap(3);
    if (settings.mayReadItems()) {
      board.toggle("Kopiertes Teil gleich zeigen", settings.showsCopied(), () -> app.toggleKeys("kopiertes"));
      board.gap(3);
    }
    board.toggle("Beim Start nach neuer Version sehen", settings.mayLookForUpdates(), () -> app.allowUpdates(!settings.mayLookForUpdates()));
    board.gap(3);
    board.toggle("Nur zeigen, wenn das Spiel im Vordergrund ist", settings.isOnlyInGame(), () -> app.toggle("nurimspiel"));
    board.text("Ohne das Spiel: Zeichen neben der Uhr, „Anzeigen“, oder Vadem noch einmal starten.", 12.5, false, Theme.SOFT);
    board.gap(4);
    board.text("Log: " + (app.session().logFile() == null ? "nicht gefunden" : app.session().logFile()), 12, false, Theme.SOFT);
    board.gap(6);
    board.buttons(List.of(new Board.Button("Fenster zurücksetzen", Board.Look.SECOND, app::resetWindows),
        new Board.Button("Andere Logdatei", Board.Look.QUIET, app::chooseLog)));
  }

  private Runnable itemSpace(int step) {
    return window.then(() -> settings.set("inventar.abstand", Math.clamp(settings.itemSpace() + step, 0, 200)));
  }

  private void percent(String name, String key, int standard, int min, int max) {
    int value = settings.get(key, standard);
    board.slider(name, value + " %", value, min, max, v -> {
      settings.set(key, v);
      app.refresh();
    });
  }

  private void key(String name, String action) {
    int key = app.keys().number(action);
    board.stepper(name, key == 0 ? "keine" : "F" + key, () -> app.keys().change(action, -1), () -> app.keys().change(action, 1));
    board.gap(3);
  }
}
