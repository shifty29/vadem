package vadem;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Alle eigenen Charaktere. Das Log nennt beim Einloggen keinen Namen. Erkannt wird der Charakter daran, dass
 * er wieder in demselben Gebiet mit derselben Kennzahl steht, sonst am letzten Aufenthaltsort. Der nächste
 * Levelaufstieg nennt den Namen und korrigiert eine falsche Zuordnung.
 */
final class Roster {
  private static final Pattern LOGIN = Pattern.compile("^Async connecting to \\S*login");
  private static final Pattern STRANGER = Pattern.compile("^: (\\S+) has (?:joined|left) the area");

  private final Guide guide;
  private final Set<String> strangers = new HashSet<>();
  private final List<Hero> heroes = new ArrayList<>();
  private Hero current;
  private int sessionStart;
  private boolean waiting = true;
  private boolean sure;

  Roster(Guide guide) {
    this.guide = guide;
    this.current = new Hero(guide, strangers);
  }

  Hero current() {
    return current;
  }

  /** Der Name des einzigen Charakters, leer, wenn es mehrere gibt oder der eine noch keinen hat. */
  String onlyName() {
    return heroes.size() == 1 ? heroes.getFirst().name() : "";
  }

  /** Bekannte Charaktere mit Namen, zuletzt gespielte zuerst. */
  List<Hero> named() {
    return heroes.reversed().stream().filter(h -> !h.name().isEmpty()).toList();
  }

  /** Verarbeitet einen Eintrag und meldet, ob er für den Spielstand zählt. */
  boolean accept(Entry entry) {
    String text = entry.text();
    if (text.startsWith("!charakter ")) {
      String name = text.substring(11);
      heroes.stream().filter(h -> h.name().equals(name)).findFirst().ifPresent(this::moveSession);
      sure = true;
      return true;
    }
    if (LOGIN.matcher(text).find()) {
      waiting = true;
      return true;
    }
    var stranger = STRANGER.matcher(text);
    if (stranger.find()) {
      String name = stranger.group(1);
      if (!strangers.add(name)) return false;
      heroes.forEach(h -> h.refresh(name));
      return heroes.stream().anyMatch(h -> h.mentions(name));
    }
    var up = Progress.LEVEL.matcher(text);
    boolean isLevel = up.find();
    if (isLevel && strangers.contains(up.group(1)) || !Progress.isRelevant(text, guide)) return false;
    var area = Progress.AREA.matcher(text);
    if (area.find() && waiting) start(area.group(2), area.group(3));
    current.add(entry);
    if (isLevel && !sure) {
      String name = up.group(1);
      heroes.stream().filter(h -> h != current && h.name().equals(name)).findFirst().ifPresent(this::moveSession);
      sure = name.equals(current.name());
    }
    return true;
  }

  private void start(String zone, String seed) {
    waiting = false;
    var recent = heroes.reversed();
    Hero found = seed.equals("1") ? null : recent.stream().filter(h -> h.knowsArea(zone, seed)).findFirst().orElse(null);
    sure = found != null;
    if (found == null && Atlas.isHideout(zone)) {
      // Ins Hideout geht es vor allem zwischen den Karten. Wer schon dort war, ist wahrscheinlicher gemeint.
      found = recent.stream().filter(h -> h.progress().act() == Atlas.ACT).findFirst().or(() -> recent.stream().findFirst()).orElse(null);
    } else if (found == null && !zone.equals(Progress.FIRST_ZONE)) {
      found = recent.stream().filter(h -> h.progress().zone.equals(zone)).findFirst()
          .or(() -> recent.stream().filter(h -> Guide.actOf(h.progress().zone) == Guide.actOf(zone)).findFirst()).orElse(null);
    }
    use(found != null ? found : new Hero(guide, strangers));
    sessionStart = current.size();
  }

  private void use(Hero hero) {
    heroes.remove(hero);
    heroes.add(hero);
    current = hero;
  }

  /** Ordnet alles seit dem Einloggen einem anderen Charakter zu. */
  private void moveSession(Hero target) {
    if (target == current) return;
    var moved = current.cut(sessionStart);
    if (current.size() == 0) heroes.remove(current);
    use(target);
    sessionStart = target.size();
    moved.forEach(target::add);
  }
}
