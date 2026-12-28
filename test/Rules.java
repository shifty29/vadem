package vadem;

import java.io.IOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.constantpool.ClassEntry;
import java.lang.classfile.constantpool.MemberRefEntry;
import java.lang.classfile.constantpool.StringEntry;
import java.lang.classfile.instruction.InvokeInstruction;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * Prüft im fertigen Programm, dass es nur benutzt, was hier ausdrücklich erlaubt ist. Alles Neue fällt auf,
 * auch wenn niemand daran gedacht hat, es zu verbieten. Angabe: Vadem.jar oder der Ordner mit den Klassen.
 */
public class Rules {
  /** Pakete, aus denen alles erlaubt ist, außer dem, was in {@link #LIMITED} oder {@link #FORBIDDEN} steht. */
  private static final Set<String> PACKAGES = Set.of("java/awt", "java/awt/event", "java/awt/font", "java/awt/geom", "java/awt/image", "java/lang", "java/lang/invoke",
      "java/lang/runtime", "java/nio/charset", "java/nio/file", "java/nio/file/attribute", "java/time", "java/time/format", "java/time/temporal", "java/util", "java/util/function", "java/util/regex",
      "java/util/stream", "javax/swing", "javax/swing/filechooser");
  private static final Set<String> TYPES = Set.of("java/io/ByteArrayInputStream", "java/io/File", "java/io/IOException", "java/io/InputStream", "java/io/Serializable", "java/io/UncheckedIOException", "java/net/URI", "java/net/URL",
      "java/nio/channels/FileChannel", "java/nio/channels/FileLock", "java/util/zip/DataFormatException", "java/util/zip/Inflater", "java/util/zip/ZipEntry", "java/util/zip/ZipInputStream", "java/security/CodeSource", "java/security/MessageDigest", "java/security/NoSuchAlgorithmException", "java/security/ProtectionDomain");
  private static final Set<String> FORBIDDEN = Set.of("java/awt/Robot", "java/awt/Toolkit", "java/awt/MouseInfo", "java/lang/Process", "java/lang/ProcessBuilder", "java/lang/ProcessHandle", "java/lang/Runtime",
      "java/lang/ClassLoader", "java/lang/ModuleLayer", "java/util/ServiceLoader");
  /** Von diesen Klassen sind nur die genannten Funktionen erlaubt. */
  private static final Map<String, Set<String>> LIMITED = Map.of(
      "java/nio/file/Files", Set.of("exists", "isDirectory", "isRegularFile", "list", "newInputStream", "readAllBytes", "readAllLines", "readString", "size"),
      "java/io/File", Set.of("toPath"),
      "java/net/URL", Set.of("toURI"),
      "java/net/URI", Set.of("create"),
      "java/lang/Class", Set.of("getProtectionDomain", "desiredAssertionStatus"),
      "java/lang/System", Set.of("exit", "getProperty", "getenv"),
      "java/awt/Desktop", Set.of("browse", "getDesktop", "open"),
      "java/nio/channels/FileChannel", Set.of());
  /** Ins Internet darf nur Updates, und nur damit. Zum Hochladen fehlt ihm getOutputStream. */
  private static final Map<String, Set<String>> NETWORK = Map.of(
      "java/net/URI", Set.of("create", "toURL"),
      "java/net/URL", Set.of("openConnection", "getHost"),
      "java/net/HttpURLConnection", Set.of("getInputStream", "getURL", "setRequestMethod", "setInstanceFollowRedirects", "setConnectTimeout", "setReadTimeout", "getHeaderField", "disconnect"));
  /** Alle Texte in Updates: die Seite der neuesten Version, der Ordner mit dem Installationsprogramm und seine Prüfsumme. */
  private static final Set<String> UPDATES = Set.of("https://github.com/shifty29/vadem/releases/latest", "https://github.com/shifty29/vadem/releases/download/v", "/Vadem-Setup.exe", "/Vadem-Setup.exe.sha256", ".githubusercontent.com", "SHA-256", "\\s+",
      "Prüfsumme stimmt nicht", "Fremde Adresse", "Zu groß", "HEAD", "Location", "Update", "", "\\.", "/tag/v(\\d+(?:\\.\\d+){1,3})$");
  /** Die Zwischenablage liest nur Clip, nur mit diesen Aufrufen, und nur App ruft Clip auf. Hinein kommt nur ein Text, lauschen kann es nicht. */
  private static final Map<String, Set<String>> CLIPBOARD = Map.of(
      "java/awt/Toolkit", Set.of("getDefaultToolkit", "getSystemClipboard"),
      "java/awt/datatransfer/Clipboard", Set.of("getData", "setContents"),
      "java/awt/datatransfer/StringSelection", Set.of("<init>"),
      "java/awt/datatransfer/Transferable", Set.of(),
      "java/awt/datatransfer/ClipboardOwner", Set.of(),
      "java/awt/datatransfer/DataFlavor", Set.of("stringFlavor"),
      "java/awt/datatransfer/UnsupportedFlavorException", Set.of());
  /** Gelesen wird genau einmal je Taste oder Klick: In App gibt es nur diese drei Aufrufe: bei der Taste, beim Knopf „Einfügen“ und, wenn erlaubt, nach Strg+C im Spiel. Der vierte legt den Suchtext hinein. */
  private static final Map<String, Integer> READS = Map.of("onKey", 1, "pasteCharacter", 1, "readCopied", 1, "copySearch", 1);
  /** Schreiben darf nur Storage, und nur damit. */
  private static final Set<String> STORAGE = Set.of("copy", "createDirectories", "deleteIfExists", "move", "write", "open", "tryLock");
  /** Alle Texte in Native: die sieben Windows-Funktionen und was sonst noch darin steht. */
  private static final Set<String> WINDOWS = Set.of("RegisterHotKey", "UnregisterHotKey", "GetAsyncKeyState", "PeekMessageW", "FindWindowW", "GetWindowLongPtrW", "SetWindowLongPtrW",
      "user32", "os.name", "Windows", "Tasten", "Fenstereinstellung nicht möglich");

  private static final Pattern TYPE = Pattern.compile("L([^;]+);");

  private final List<String> bad = new ArrayList<>();
  private final Set<String> writers = new TreeSet<>();
  private final Map<String, Integer> reads = new TreeMap<>();
  private int classes;

  public static void main(String[] args) throws Exception {
    var rules = new Rules();
    Path program = Path.of(args.length > 0 ? args[0] : "out");
    if (Files.isDirectory(program)) rules.checkAll(program);
    else try (var jar = FileSystems.newFileSystem(program)) {
      rules.checkAll(jar.getPath("/"));
    }
    if (rules.classes == 0) rules.bad.add("Keine Klassen gefunden in " + program);
    if (!rules.reads.equals(READS)) rules.bad.add("Die Zwischenablage wird an anderen Stellen gelesen: " + rules.reads);
    rules.checkFolders();
    rules.checkFiles();
    System.out.println(rules.classes + " Klassen aus " + program + ", Schreibzugriffe: " + rules.writers);
    System.out.println(rules.bad.isEmpty() ? "Regeln eingehalten" : "VERSTOSS " + rules.bad);
    System.exit(rules.bad.isEmpty() ? 0 : 1);
  }

  private void checkAll(Path root) throws IOException {
    try (var files = Files.walk(root)) {
      for (Path file : files.filter(f -> f.toString().endsWith(".class")).sorted().toList()) check(ClassFile.of().parse(Files.readAllBytes(file)));
    }
  }

  private void check(ClassModel model) {
    classes++;
    String name = model.thisClass().asInternalName().replace("vadem/", "");
    for (var entry : model.constantPool()) {
      if (entry instanceof ClassEntry type) checkType(name, type.asInternalName().replaceFirst("^\\[+L?([^;]*);?$", "$1"));
      if (entry instanceof MemberRefEntry member) {
        checkMember(name, member.owner().asInternalName(), member.name().stringValue());
        TYPE.matcher(member.type().stringValue()).results().forEach(t -> checkType(name, t.group(1)));
      }
      if (entry instanceof StringEntry text && name.startsWith("Native") && !WINDOWS.contains(text.stringValue()))
        bad.add("Native kennt " + text.stringValue());
      // Setzt Java einen Text zusammen, steht im Programm an jeder Lücke ein Zeichen mit der Nummer 1.
      if (entry instanceof StringEntry text && name.startsWith("Updates") && !UPDATES.contains(text.stringValue().replace("\u0001", ""))) bad.add("Updates kennt " + text.stringValue());
    }
    if (!name.equals("Clip")) for (var method : model.methods()) method.code().ifPresent(code -> code.forEach(part -> {
      if (part instanceof InvokeInstruction call && call.owner().asInternalName().equals("vadem/Clip")) reads.merge(method.methodName().stringValue(), 1, Integer::sum);
    }));
  }

  private void checkType(String name, String type) {
    if (type.equals("vadem/Clip") && !name.equals("App") && !name.equals("Clip")) bad.add(name + " greift auf die Zwischenablage zu");
    if (type.startsWith("vadem/") || type.length() == 1) return;
    String home = type.contains("/") ? type.substring(0, type.lastIndexOf('/')) : "";
    boolean windows = home.equals("java/lang/foreign") && name.startsWith("Native");
    String outer = type.replaceFirst("\\$.*", "");
    if (name.equals("Clip") && CLIPBOARD.containsKey(outer)) return;
    if (name.equals("Updates") && (NETWORK.containsKey(outer) || outer.equals("java/net/URLConnection"))) return;
    if (FORBIDDEN.contains(outer) || !windows && !PACKAGES.contains(home) && !TYPES.contains(outer)) bad.add(name + " benutzt " + type);
  }

  private void checkMember(String name, String owner, String member) {
    if (name.equals("Clip") && CLIPBOARD.containsKey(owner)) {
      if (!CLIPBOARD.get(owner).contains(member)) bad.add("Clip ruft " + owner + "." + member + " auf");
      return;
    }
    if (name.equals("Updates") && NETWORK.containsKey(owner)) {
      if (!NETWORK.get(owner).contains(member)) bad.add("Updates ruft " + owner + "." + member + " auf");
      return;
    }
    var allowed = LIMITED.get(owner);
    if (allowed == null || allowed.contains(member)) return;
    if (name.equals("Storage") && STORAGE.contains(member)) writers.add(member);
    else bad.add(name + " ruft " + owner + "." + member + " auf");
  }

  private void checkFolders() {
    for (String folder : List.of("C:\\Program Files (x86)\\Steam\\steamapps\\common\\Path of Exile 2\\x", "C:\\Program Files\\Epic Games\\PathOfExile2", "/tmp/Path of Exile 2/logs")) {
      try {
        new Storage(Path.of(folder));
        bad.add("Schreibt in " + folder);
      } catch (IOException e) {
        System.out.println("ok  abgelehnt: " + e.getMessage());
      }
    }
  }

  private void checkFiles() throws IOException {
    try (var files = Files.walk(Path.of("programm"))) {
      for (Path file : files.filter(Files::isRegularFile).toList())
        if (!file.toString().matches(".*\\.(txt|ttf|jar|ico|md|png)")) bad.add("Unerwartete Datei " + file);
    }
    if (!GuideWindow.AFFILIATION.equals("This product isn't affiliated with or endorsed by Grinding Gear Games in any way.")) bad.add("Pflichthinweis fehlt");
  }
}
