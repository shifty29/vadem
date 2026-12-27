package vadem;

import java.io.IOException;

/** Was gerade nicht geht. Jeder Teil des Programms kann es hier melden, das Fenster zeigt es an. */
final class Messages {
  private String problem = "";
  private String hint = "";
  private String done = "";

  /** Eine Störung, die bleibt, bis sie vorbei ist, leer wenn es keine gibt. */
  String problem() {
    return problem;
  }

  void problem(String text) {
    problem = text;
  }

  void notSaved(IOException e) {
    problem = "Speichern ging nicht: " + e.getMessage();
  }

  /** Was beim letzten Klick nicht ging. Der nächste Klick räumt es weg. */
  String hint() {
    return hint;
  }

  void hint(String text) {
    hint = text;
    done = "";
  }

  /** Was der letzte Klick bewirkt hat, wenn man es sonst nicht sicher sieht. Der nächste Klick räumt es weg. */
  String done() {
    return done;
  }

  void done(String text) {
    done = text;
  }
}
