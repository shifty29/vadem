package vadem;

import java.util.List;
import java.util.stream.Stream;

/**
 * Der Weg von einem Gebiet in ein anderes: der Satz unter „Hin“ und woran er auf der Kartenskizze beginnt. Beides kommt
 * aus derselben Regel, damit der goldene Ring nie etwas anderes zeigt als der Text.
 */
record Travel(Guide guide, Progress progress, String from) {
  /** Kein Ort mit Namen, sondern der Wegpunkt auf der Skizze. */
  static final String WAYPOINT = "wegpunkt";

  /**
   * Der Satz und die Stellen, an denen es losgeht. Es zählt die erste, die auf der Skizze steht. Steht keine darauf, gibt es keinen Ring.
   * brief ist derselbe Weg in wenigen Worten, leer, wenn es gleich nebenan liegt.
   */
  record Way(String text, List<String> starts, String brief) {}

  Way to(Guide.Section target) {
    String name = target.name();
    if (!target.get("hin").isEmpty()) return new Way(target.get("hin"), List.of(), target.get("hin"));
    boolean known = progress.wasVisited(target.id()) || target.isTown() && target.index() < progress.reached();
    if (known && target.isTown()) return toTown(target);
    boolean tagged = known && hasWaypoint(target);
    if (isNextDoor(target)) return new Way("Von hier zu Fuß nach " + name + (tagged ? ", oder über den Wegpunkt." : "."), List.of(name), "");
    var before = guide.section(target.get("von"));
    if (!tagged) return firstTime(target, before);
    // Dass man dort war, heißt nicht, dass man den Wegpunkt freigeschaltet hat. Das meldet das Spiel nicht.
    String otherwise = before == null ? "" : isOnFoot(target) ? " Sonst zu Fuß über " + before.name() + "." : " Sonst: " + firstTime(target, before).text();
    if (progress.hasWaypoint(target.id())) return new Way("Wegpunkt „" + name + "“ auf der Weltkarte anklicken.", List.of(WAYPOINT), "Über den Wegpunkt.");
    String brief = before == null ? "Über den Wegpunkt." : isOnFoot(target) ? "Über den Wegpunkt oder " + before.name() + "." : "Über den Wegpunkt, falls freigeschaltet.";
    return new Way((before == null ? "Wegpunkt „" : "Falls freigeschaltet: Wegpunkt „") + name + "“ auf der Weltkarte anklicken." + otherwise, before == null ? List.of(WAYPOINT) : List.of(WAYPOINT, before.name()), brief);
  }

  /** Ein Portal führt immer in die Stadt des Akts, in dem man steht. In jede andere geht es über den Wegpunkt. */
  private Way toTown(Guide.Section town) {
    if (town.act() == progress.act()) return new Way("Portal in die Stadt, nach " + town.name() + ".", List.of(), "Mit einem Portal.");
    return Progress.isTown(from) ? new Way("Wegpunkt „" + town.name() + "“ auf der Weltkarte anklicken.", List.of(WAYPOINT), "Über den Wegpunkt.")
        : new Way("Portal in die Stadt, dort über den Wegpunkt nach " + town.name() + ".", List.of(), "Mit einem Portal, dann über den Wegpunkt.");
  }

  /** Ohne eigenen Wegpunkt: Jemand bringt einen hin, mit Karte oder Schiff, oder zu Fuß aus dem Gebiet davor. */
  private Way firstTime(Guide.Section target, Guide.Section before) {
    String name = target.name();
    if (!isOnFoot(target)) {
      String text = target.get("erstmals").isEmpty() ? target.get("reise") + ", Ziel " + name + "." : target.get("erstmals");
      String here = guide.nameOf(from);
      // Steht man schon dort, wo es losgeht, führt der Wegpunkt nur weg. Der Name dieses Orts ist dann auch kein Ausgang.
      return new Way(text, text.contains(here) ? List.of(text.replace(here, "")) : List.of(text, WAYPOINT), text);
    }
    if (before == null) return new Way("Nach " + name + ".", List.of(name, WAYPOINT), "");
    if (isNextDoor(before)) return new Way("Von hier zu Fuß über " + before.name() + " nach " + name + ".", List.of(before.name()), "Über " + before.name() + ".");
    if (hasWaypoint(before)) return new Way("Wegpunkt „" + before.name() + "“, von dort zu Fuß nach " + name + ".", List.of(WAYPOINT, before.name()), "Über den Wegpunkt „" + before.name() + "“.");
    return new Way("Zu Fuß über " + before.name() + " nach " + name + ".", List.of(before.name(), WAYPOINT), "Über " + before.name() + ".");
  }

  /** Liegt es gleich nebenan, mit einem Ausgang von hier oder hierher? */
  private boolean isNextDoor(Guide.Section target) {
    boolean out = target.get("von").equals(from) || here().anyMatch(s -> s.get("weiter").equals(target.id()));
    return isOnFoot(target) && out || here().anyMatch(s -> isOnFoot(s) && s.get("von").equals(target.id()));
  }

  private Stream<Guide.Section> here() {
    return guide.sections().stream().filter(s -> s.id().equals(from));
  }

  /** Ein Gebiet kann mehrere Abschnitte haben, und nur einer nennt, dass ihm der Wegpunkt fehlt. */
  private boolean hasWaypoint(Guide.Section place) {
    return guide.sections().stream().noneMatch(s -> s.id().equals(place.id()) && s.get("wp").equals("nein"));
  }

  private static boolean isOnFoot(Guide.Section target) {
    return target.get("erstmals").isEmpty() && target.get("reise").isEmpty();
  }
}
