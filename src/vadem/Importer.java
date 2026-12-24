package vadem;

import java.util.List;

/** Übernimmt einen Charakter aus Path of Building. Danach gilt, was dort steht, bis der Spieler etwas Neueres zeigt. */
final class Importer {
  private final App app;

  Importer(App app) {
    this.app = app;
  }

  /** Die verteilten Punkte im Passivbaum, ohne Aufstiegsklasse und Boni. */
  List<String> points(Snapshot snapshot) {
    return snapshot.nodes().stream().map(app.tree()::id).filter(id -> id != null && app.tree().isPoint(id)).toList();
  }

  /** Die dauerhaften Boni der Kampagne, die im Passivbaum schon eingetragen sind. */
  List<Guide.Step> bonuses(Snapshot snapshot) {
    return app.route().bonuses().stream().filter(s -> !s.marks().isEmpty() && s.marks().stream().allMatch(m -> snapshot.nodes().contains(m.node()))).toList();
  }

  void take(Snapshot snapshot) {
    app.own().take(snapshot);
    var points = points(snapshot);
    if (!points.isEmpty()) app.remember("punkte " + String.join(" ", points));
    if (!snapshot.ascendancy().isEmpty()) app.remember("aufstieg");
    tickBonuses(bonuses(snapshot));
    app.refresh();
  }

  /** Ein älteres Path of Building kennt die Boni nicht. Steht kein einziger im Code, sagt das nichts darüber, welche fehlen. */
  private void tickBonuses(List<Guide.Step> has) {
    if (has.isEmpty()) return;
    for (var step : has) if (!app.progress().isDone(step)) app.remember("haken " + step.key());
    for (var step : app.route().bonuses()) {
      if (step.marks().isEmpty() || has.contains(step)) continue;
      if (app.progress().isDone(step)) app.remember("offen " + step.key());
      if (app.route().unclearBonuses().contains(step)) app.remember("fehlt " + step.key());
    }
  }
}
