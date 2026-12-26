package vadem;

import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Die Einstellungen. Geht das Speichern schief, steht das im Fenster, und das Programm läuft weiter. */
final class Settings {
  private final Storage storage;
  private final Messages messages;
  /** Der Charakter, den Vadem nur vermutet, sonst leer. Was unter seinem Namen geändert wurde, und was vorher dastand, null für nichts. */
  private String guessed = "";
  private final Map<String, String> provisional = new LinkedHashMap<>();

  Settings(Storage storage, Messages messages) {
    this.storage = storage;
    this.messages = messages;
  }

  String get(String key, String standard) {
    return storage.get(key, standard);
  }

  int get(String key, int standard) {
    return storage.get(key, standard);
  }

  List<String> keys() {
    return storage.keys();
  }

  void set(String key, Object value) {
    change(Map.of(key, value.toString()));
  }

  void forget(String key) {
    change(Collections.singletonMap(key, null));
  }

  /** Ändert mehreres auf einmal, null entfernt etwas. */
  void change(Map<String, String> changes) {
    if (!guessed.isEmpty()) for (String key : changes.keySet()) if (keyFor(key, guessed, "") != null && !provisional.containsKey(key)) provisional.put(key, storage.get(key, null));
    try {
      storage.change(changes);
    } catch (IOException e) {
      messages.notSaved(e);
    }
  }

  // ---------- Was zu einem Charakter gehört ----------

  /** Derselbe Eintrag für einen anderen Charakter, null, wenn er nicht zu dem einen gehört. */
  private static String keyFor(String key, String from, String to) {
    return Belongings.KINDS.stream().filter(k -> key.equals(k + from) || key.startsWith(k + from + ".")).map(k -> k + to + key.substring(k.length() + from.length())).findFirst().orElse(null);
  }

  /** Alles, was unter dem einen Namen gemerkt ist, gilt ab jetzt für den anderen. Ist es neuer, ersetzt es, was dieser schon hat. */
  void rename(String from, String to, boolean isNewer) {
    var changes = new HashMap<String, String>();
    for (String key : storage.keys()) {
      String other = keyFor(key, from, to);
      if (other == null) continue;
      if (isNewer || storage.get(other, null) == null) changes.put(other, storage.get(key, null));
      changes.put(key, null);
    }
    if (!changes.isEmpty()) change(changes);
  }

  /** Bis feststeht, wer spielt, bleibt vorläufig, was unter diesem Namen dazukommt. Leer heißt, es steht fest. */
  void guess(String name) {
    if (name.equals(guessed)) return;
    guessed = name;
    provisional.clear();
  }

  /** Es spielt jemand anderes als vermutet. Er bekommt, was seitdem dazukam, und beim Vermuteten steht wieder, was vorher dastand. */
  void moveGuessed(String to) {
    var changes = new HashMap<String, String>();
    for (var before : provisional.entrySet()) {
      changes.put(keyFor(before.getKey(), guessed, to), storage.get(before.getKey(), null));
      changes.put(before.getKey(), before.getValue());
    }
    guess("");
    change(changes);
  }

  /** Schaltet etwas um, das von Anfang an eingeschaltet ist. */
  void toggle(String key) {
    set(key, 1 - get(key, 1));
  }

  /** Darf Vadem die Logdatei lesen? */
  boolean isAgreed() {
    return get("einverstanden", "").equals("ja");
  }

  /** Solange niemand gefragt wurde, ist die Antwort weder ja noch nein. */
  boolean isUpdateQuestionOpen() {
    return get("updates", -1) < 0;
  }

  boolean mayLookForUpdates() {
    return get("updates", -1) == 1;
  }

  /** Erst wenn der Spieler zugestimmt hat, gibt es die Taste, und nur sie löst das Lesen aus. */
  boolean mayReadItems() {
    return get("gegenstaende", 0) == 1;
  }

  boolean isMapOn() {
    return get("karte", 1) == 1;
  }

  boolean isOnlyInGame() {
    return get("nurimspiel", 1) == 1;
  }

  boolean isColored() {
    return get("farben", 1) == 1;
  }
}
