package vadem;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/** Die gespeicherten Build-Dateien und welche davon gerade gilt. Jeder Charakter hat seinen eigenen Build. */
final class Builds {
  private final Storage storage;
  private final Settings settings;
  private final Messages messages;
  private final Tiers tiers;
  private final Supplier<Hero> hero;
  private final Runnable changed;
  private List<Build> all = List.of();
  private Build current;
  private String problem = "";
  /** Für welchen Charakter der Build ausgesucht ist. */
  private String owner = "";
  /** Der bisherige Build dieses Charakters, der genauso heißt wie der zuletzt geladene. Vielleicht ist der neue nur eine neuere Fassung davon. Sonst null. */
  private Build older;

  Builds(Storage storage, Settings settings, Messages messages, Tiers tiers, Supplier<Hero> hero, Runnable changed) {
    this.storage = storage;
    this.settings = settings;
    this.messages = messages;
    this.tiers = tiers;
    this.hero = hero;
    this.changed = changed;
    read();
  }

  /** Der Build des Charakters, null wenn es keinen gibt. */
  Build current() {
    return current;
  }

  List<Build> all() {
    return all;
  }

  /** Welche Datei sich nicht lesen ließ, leer wenn alles in Ordnung ist. */
  String problem() {
    return problem;
  }

  /** Sucht neu aus, wenn inzwischen ein anderer Charakter spielt. */
  void update() {
    if (owner.equals(owner())) return;
    older = null;
    read();
  }

  private String owner() {
    return hero.get().key() + "/" + hero.get().type();
  }

  /** Hat der Charakter noch keinen Build, gilt der zuletzt geladene für seine Klasse, sonst irgendeiner, der passt. */
  private void read() {
    owner = owner();
    problem = "";
    var found = new ArrayList<Build>();
    try {
      for (Path file : storage.builds()) {
        try {
          found.add(Build.load(file));
        } catch (IOException | RuntimeException e) {
          problem = e instanceof Build.Mixed ? mixed(file, e) : file.getFileName() + " lässt sich nicht lesen. Wähl die Datei noch einmal aus.";
        }
      }
    } catch (IOException e) {
      problem = "Die gespeicherten Builds lassen sich nicht lesen.";
    }
    all = found;
    keepOldChoice();
    current = named(ownKey()).or(() -> named("klassenbuild." + tiers.baseClass(hero.get().type())))
        .or(() -> found.stream().filter(this::fits).findFirst()).map(this::staged).orElse(null);
  }

  /** Hat der Build mehrere Stufen, gilt für jedes Level die passende. Einzelne Dateien gehören dafür zusammen, wenn sie vom selben Guide stammen. */
  private Build staged(Build build) {
    var parts = build.stages() != null ? build.stages() : Stages.of(all.stream().filter(b -> b == build || b.stages() == null && !b.name().equals(build.name()) && Stages.belong(b, build)).toList());
    return parts.all().size() < 2 ? build : parts.merged(build.file(), build.stages() != null ? build.name() : "", choice());
  }

  private String stageKey() {
    return "stufe." + hero.get().key();
  }

  private Stages.Choice choice() {
    String[] parts = settings.get(stageKey(), "").split(" ");
    return parts.length == 2 && parts[0].matches("\\d{1,3}") && parts[1].matches("\\d{1,3}") ? new Stages.Choice(Integer.parseInt(parts[0]), Integer.parseInt(parts[1])) : null;
  }

  /** Die Stufe, die gerade gilt, oder -1, wenn der Build nur eine hat. */
  int stage() {
    return current == null || current.stages() == null ? -1 : current.stages().at(hero.get().level(), choice());
  }

  /** Der Spieler wechselt selbst in eine andere Stufe, weil er schneller oder langsamer ist als der Guide. */
  void chooseStage(int stage) {
    settings.set(stageKey(), stage + " " + hero.get().level());
    read();
    changed.run();
  }

  private String ownKey() {
    return "build." + hero.get().key();
  }

  /** Bis Version 1.7 gab es nur einen Build für alle. Er bleibt dem Charakter, zu dessen Klasse er passt. */
  private void keepOldChoice() {
    var old = named("build").filter(this::fits);
    if (old.isEmpty()) return;
    if (settings.get(ownKey(), "").isEmpty()) settings.set(ownKey(), old.get().file().getFileName());
    if (!hero.get().name().isEmpty()) settings.forget("build");
  }

  /** Der Build, dessen Datei unter diesem Schlüssel in den Einstellungen steht. */
  private Optional<Build> named(String key) {
    String file = settings.get(key, "");
    return all.stream().filter(b -> b.file().getFileName().toString().equals(file)).findFirst();
  }

  /** Gehört der Build zur Klasse des Charakters? Ist eine von beiden unbekannt, spricht nichts dagegen. */
  boolean fits(Build build) {
    String mine = tiers.baseClass(hero.get().type());
    return mine.isEmpty() || build.type().isEmpty() || mine.equals(build.type());
  }

  void use(Build chosen) {
    settings.forget(stageKey());
    settings.set(ownKey(), chosen.file().getFileName());
    read();
    changed.run();
  }

  /** Eine Datei, die der Spieler ausgewählt hat. */
  void add(Path chosen) {
    try {
      keep(chosen);
    } catch (IOException | RuntimeException e) {
      problem = e instanceof Build.Mixed ? mixed(chosen, e) : chosen.getFileName() + " lässt sich nicht lesen. Lade die Datei noch einmal herunter.";
    }
    changed.run();
  }

  private static String mixed(Path file, Exception e) {
    return "In " + file.getFileName() + " liegen " + e.getMessage() + ". Entpack das ZIP und wähl nur die Dateien aus, die zu deinem Charakter gehören.";
  }

  /** Speichert eine Build-Datei neben den anderen. Passt sie nicht zur Klasse, wartet sie auf einen Charakter, zu dem sie passt. */
  void keep(Path chosen) throws IOException {
    var fresh = Build.load(chosen);
    var broken = Build.broken(chosen);
    var before = current;
    var file = storage.keepBuild(chosen).getFileName();
    var hero = this.hero.get();
    if (!fresh.type().isEmpty()) settings.set("klassenbuild." + fresh.type(), file);
    if (fits(fresh)) {
      settings.forget(stageKey());
      settings.set(ownKey(), file);
    }
    else messages.hint("„" + fresh.name() + "“ ist gespeichert, aber für " + fresh.type() + ". " + hero.name() + " ist " + hero.type() + ". Spielst du einen Charakter dieser Klasse, nimmt Vadem den Build automatisch.");
    if (!broken.isEmpty()) messages.hint("In " + chosen.getFileName() + " lässt sich nicht lesen: " + String.join(", ", broken) + ". Für diesen Abschnitt gilt die Stufe davor.");
    boolean again = before != null && !before.file().getFileName().equals(file) && before.name().equals(fresh.name()) && before.type().equals(fresh.type()) && fits(fresh);
    older = again ? before : null;
    read();
  }

  /** Der bisherige Build, wenn der neue vielleicht nur eine neuere Fassung davon ist, sonst null. */
  Build older() {
    return older;
  }

  /** Beide bleiben gespeichert. */
  void keepBoth() {
    older = null;
    changed.run();
  }

  /** Die neue Fassung tritt an die Stelle der alten. Spielt noch jemand anderes nach der alten, bleibt sie für ihn. */
  void replaceOlder() {
    var old = older;
    var fresh = current;
    older = null;
    if (old == null || fresh == null) return;
    String was = old.file().getFileName().toString();
    String is = fresh.file().getFileName().toString();
    if (settings.keys().stream().anyMatch(k -> k.startsWith("build.") && !k.equals(ownKey()) && settings.get(k, "").equals(was)))
      messages.hint("Ein anderer Charakter spielt noch nach der alten Fassung. Sie bleibt für ihn gespeichert.");
    else try {
      storage.replaceBuild(old.file(), fresh.file());
      settings.set(ownKey(), was);
      // Die neue Datei gibt es unter ihrem alten Namen nicht mehr. Wer sie sonst noch benutzt, behält sie unter dem neuen, auch vorläufige Einträge.
      var moved = new HashMap<String, String>();
      for (String key : settings.keys()) if (key.contains("build.")) {
        String value = settings.get(key, "");
        if (value.equals(is)) moved.put(key, was);
        else if (value.equals("+" + is)) moved.put(key, "+" + was);
      }
      if (!moved.isEmpty()) settings.save(moved);
    } catch (IOException e) {
      messages.notSaved(e);
    }
    read();
    changed.run();
  }

  /** Woran man Builds mit demselben Namen auseinanderhält: am Namen der Datei. Leer, wenn der Name nur einmal vorkommt. */
  String fileOf(Build build) {
    return all.stream().filter(b -> b.name().equals(build.name())).count() < 2 ? "" : build.file().getFileName().toString();
  }
}
