package vadem;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Begriffe von A bis Z: Fachwörter, Werte, Orte und Händler, dazu alle Gegenstände, die Vadem erklären kann. */
final class Terms {
  /** page ist der Titel der Seite, auf der mehr steht, oft leer. thing ist gesetzt, wenn der Begriff ein Gegenstand ist, sonst null. */
  record Term(String name, String text, String page, Bases.Thing thing) {
    String letter() {
      return name.substring(0, 1).toUpperCase(Locale.GERMAN);
    }
  }

  private final List<Term> all = new ArrayList<>();

  Terms(Path file, Bases bases) throws IOException {
    for (String line : Files.readAllLines(file)) {
      if (line.isBlank() || line.startsWith("#")) continue;
      String[] parts = line.split("\\s*\\|\\s*");
      for (String name : parts[0].split(";\\s*")) all.add(new Term(name.strip(), parts[1], parts.length > 2 ? parts[2] : "", null));
    }
    for (var thing : bases.things()) all.add(new Term(thing.name(), thing.does(), "", thing));
    all.sort(Comparator.comparing(t -> inDictionary(t.name())));
  }

  /** So steht ein Wort im Wörterbuch: ohne Punkte auf den Buchstaben und ohne Unterschied zwischen groß und klein. */
  private static String inDictionary(String name) {
    return name.toLowerCase(Locale.GERMAN).replace('ä', 'a').replace('ö', 'o').replace('ü', 'u').replace("ß", "ss");
  }

  List<Term> all() {
    return all;
  }

  List<String> letters() {
    return all.stream().map(Term::letter).distinct().toList();
  }
}
