package vadem;

import java.io.IOException;

/** Die Einstellungen. Geht das Speichern schief, steht das im Fenster, und das Programm läuft weiter. */
final class Settings {
  private final Storage storage;
  private final Messages messages;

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

  void set(String key, Object value) {
    try {
      storage.set(key, value);
    } catch (IOException e) {
      messages.notSaved(e);
    }
  }

  void forget(String key) {
    try {
      storage.remove(key);
    } catch (IOException e) {
      messages.notSaved(e);
    }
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
