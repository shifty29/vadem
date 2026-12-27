package vadem;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Wofür eine Person oder eine Quest gut ist, für alle, die nur den Namen über dem Ausrufezeichen kennen. Das kommt aus den Schritten
 * der Anleitung, in denen der Name vorkommt. Bewertet wird immer die Aufgabe, nie die Person, denn dieselbe kann beides haben.
 */
record Purpose(Guide guide, Names names) {
  static final int ACTS = Atlas.ACT - 1;

  /** text ist die kurze Antwort, wenn es mehr zu sagen gibt als die Schritte, sonst leer. */
  record Topic(String name, boolean isPerson, String text, List<Guide.Step> steps) {}

  /** Alle Personen und Quests eines Akts, erst die Personen, beide von A bis Z. */
  List<Topic> all(int act) {
    var steps = guide.sections().stream().filter(s -> s.act() == act).flatMap(s -> s.steps().stream()).toList();
    var out = new ArrayList<Topic>();
    for (String person : names.people()) {
      if (!whole(person).equals(person)) continue;
      String all = names.people().stream().filter(p -> whole(p).equals(person)).map(Pattern::quote).collect(Collectors.joining("|"));
      var word = Pattern.compile("(?<![\\p{L}'])(?:" + all + ")(?![\\p{L}'])");
      // Zu einer Belohnung gehört auch, was man dafür vorher tut.
      var found = steps.stream().filter(s -> Stream.of(s.title(), s.get("tun")).anyMatch(t -> word.matcher(t).find())).flatMap(s -> s.isStory() ? Stream.of(s) : guide.chain(s).stream()).distinct()
          .sorted(Comparator.comparing(steps::indexOf)).toList();
      if (!found.isEmpty()) out.add(new Topic(person, true, text(person), found));
    }
    for (String quest : steps.stream().map(s -> s.get("quest")).filter(q -> !q.isEmpty()).distinct().toList())
      out.add(new Topic(quest, false, text(quest), steps.stream().filter(s -> s.get("quest").equals(quest)).toList()));
    return out.stream().sorted(Comparator.comparing(Topic::isPerson).reversed().thenComparing(Topic::name)).toList();
  }

  /** Die Datei nennt manche mehrfach: mit und ohne Titel und im Genitiv. Hier zählt der längste Name, der ohne das s am Ende. */
  private String whole(String person) {
    String plain = person.endsWith("s") && names.people().contains(person.substring(0, person.length() - 1)) ? person.substring(0, person.length() - 1) : person;
    return names.people().stream().filter(p -> p.endsWith(" " + plain)).findFirst().orElse(plain);
  }

  private String text(String name) {
    return guide.pages(Guide.PEOPLE).stream().filter(s -> s.title().equals(name)).map(s -> s.get("tun")).findFirst().orElse("");
  }

  /** In einer Zeile: Muss es sein, und was gibt es dafür? */
  String label(Guide.Step step) {
    var goal = guide.goalOf(step);
    String gain = goal.gain();
    return switch (step.kind()) {
      case STORY -> "Hauptquest, das brauchst du";
      case LOHNT -> "Freiwillig" + (gain.isEmpty() ? "" : ": " + gain);
      case KANN -> "Freiwillig, nur Beute" + (gain.isEmpty() ? "" : ": " + gain);
      case LIGA -> "Liga, für die Hauptquest nicht nötig" + (gain.isEmpty() ? "" : ". Gibt: " + gain);
    } + (step.place().isEmpty() ? "" : ". " + step.place());
  }
}
