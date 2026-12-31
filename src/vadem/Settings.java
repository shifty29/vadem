package vadem;

import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Die Einstellungen. Geht das Speichern schief, steht das im Fenster, und das Programm läuft weiter. */
final class Settings {
  private final Storage storage;
  private final Messages messages;
  /** Ein Widerruf gilt sofort, auch wenn erst der nächste Schreibversuch gelingt. */
  private final Map<String, String> revoked = new HashMap<>();
  /** Hier steht, was in einer Sitzung dazukam, bevor feststand, wer spielt: unter dem Eintrag das, was vorher dastand. */
  private static final String BEFORE = "vorlaeufig.";
  /** Hier steht dazu, wann diese Sitzung begann und wen Vadem vermutet. Der Name fehlt, solange Vadem gar keinen kennt. */
  private static final String SESSION = "sitzung";
  private static final int STAMP = 19;

  Settings(Storage storage, Messages messages) {
    this.storage = storage;
    this.messages = messages;
  }

  String get(String key, String standard) {
    return revoked.containsKey(key) ? "0" : storage.get(key, standard);
  }

  int get(String key, int standard) {
    return revoked.containsKey(key) ? 0 : storage.get(key, standard);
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
  boolean change(Map<String, String> changes) {
    return change(changes, null);
  }

  boolean change(Map<String, String> changes, Entry entry) {
    var all = new HashMap<>(changes);
    String guessed = guessed();
    if (!guessed.isEmpty()) for (String key : changes.keySet())
      if (keyFor(key, guessed, "") != null && storage.get(BEFORE + key, null) == null) all.put(BEFORE + key, mark(storage.get(key, null)));
    return save(all, entry);
  }

  /** Ändert Einträge, ohne dass sie als neu gelten, zum Beispiel weil ihre Form veraltet ist. */
  boolean save(Map<String, String> changes) {
    return save(changes, null);
  }

  private boolean save(Map<String, String> changes, Entry entry) {
    try {
      var next = new HashMap<>(revoked);
      next.putAll(changes);
      storage.change(next, entry);
      revoked.clear();
      return true;
    } catch (IOException e) {
      for (String key : List.of("gegenstaende", "kopiertes", "platzmachen", "updates"))
        if ("0".equals(changes.get(key))) revoked.put(key, "0");
      messages.notSaved(e);
      if (!revoked.isEmpty()) messages.hint("Freigabe für diese Sitzung aus. Prüfe die Einstellung vor dem nächsten Start.");
      return false;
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

  /** Wen Vadem in der offenen Sitzung vermutet, leer, wenn es noch gar keinen Namen kennt. */
  String guessed() {
    String session = get(SESSION, "");
    return session.length() > STAMP ? session.substring(STAMP).strip() : "";
  }

  /** Wann die Sitzung begann, in der noch nicht feststand, wer spielt. Leer, wenn es keine offene gibt. */
  String openSession() {
    String session = get(SESSION, "");
    return session.substring(0, Math.min(STAMP, session.length()));
  }

  private static String mark(String value) {
    return value == null ? "-" : "+" + value;
  }

  /** Alles Vorläufige dieser Sitzung. */
  private List<String> provisional() {
    return keys().stream().filter(k -> k.startsWith(BEFORE)).toList();
  }

  /**
   * Bis feststeht, wer spielt, bleibt vorläufig, was in der Sitzung seit since unter diesem Namen dazukommt. Das gilt auch
   * nach einem Neustart weiter. Beginnt eine andere Sitzung, bleibt das Ältere, wo es ist.
   */
  void guess(String since, String name) {
    String session = since + " " + name;
    if (get(SESSION, "").equals(session.strip())) return;
    settle(Collections.singletonMap(SESSION, session.strip()));
  }

  /** Es steht fest, wer spielt. Was vorläufig war, gilt. */
  void settle() {
    if (!openSession().isEmpty()) settle(Collections.singletonMap(SESSION, null));
  }

  private void settle(Map<String, String> more) {
    var changes = new HashMap<String, String>();
    for (String key : provisional()) changes.put(key, null);
    changes.putAll(more);
    change(changes);
  }

  /**
   * In der offenen Sitzung spielt jemand anderes als vermutet. Er bekommt, was seitdem dazukam, und beim Vermuteten steht
   * wieder, was vorher dastand. Alles geschieht in einem Schritt, damit ein Absturz nichts halb verschiebt.
   */
  void moveGuessed(String to) {
    String from = guessed();
    var changes = new HashMap<String, String>();
    if (from.isEmpty()) {
      for (String key : keys()) if (keyFor(key, "", to) != null) {
        changes.put(keyFor(key, "", to), get(key, null));
        changes.put(key, null);
      }
    } else for (String saved : provisional()) {
      String key = saved.substring(BEFORE.length());
      String before = get(saved, "-");
      changes.put(keyFor(key, from, to), get(key, null));
      changes.put(key, before.startsWith("+") ? before.substring(1) : null);
      changes.put(saved, null);
    }
    changes.put(SESSION, null);
    save(changes);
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

  /** Vor der Antwort sieht Vadem bei keiner Taste des Spiels nach. */
  boolean isKeyQuestionOpen() {
    return get("platzmachen", -1) < 0;
  }

  /** Rückt das Fenster zur Seite, wenn der Spieler im Spiel das Inventar oder ein anderes Fenster öffnet? */
  boolean makesRoom() {
    return get("platzmachen", -1) == 1;
  }

  /** Zusätzliche freie Breite neben dem Inventar in Prozent seiner geschätzten Breite. */
  int itemSpace() {
    return Math.clamp(get("inventar.abstand", 100), 0, 200);
  }

  /** Zeigt Vadem ein Teil gleich nach Strg+C, ohne eine zweite Taste? */
  boolean showsCopied() {
    return mayReadItems() && get("kopiertes", 0) == 1;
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
