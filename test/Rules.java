package vadem;

import java.lang.classfile.ClassFile;
import java.lang.classfile.constantpool.ClassEntry;
import java.lang.classfile.constantpool.MemberRefEntry;
import java.lang.classfile.constantpool.StringEntry;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** Prüft im fertigen Programm, dass keine Funktion benutzt wird, die GGGs Regeln verletzen könnte. */
public class Rules {
  private static final List<String> FORBIDDEN = List.of("java/awt/Robot", "java/awt/datatransfer", "java/net/", "java/net/http", "javax/net", "java/rmi",
      "java/lang/Process", "java/lang/ProcessBuilder", "java/lang/ProcessHandle", "java/nio/channels/SocketChannel", "java/io/FileOutputStream",
      "java/io/FileWriter", "java/io/RandomAccessFile", "java/io/PrintWriter", "sun/misc/Unsafe", "java/util/prefs", "java/lang/instrument", "com/sun/");
  private static final Set<String> ALLOWED = Set.of("java/net/URL", "java/net/URI");
  private static final Set<String> WRITES = Set.of("write", "writeString", "newOutputStream", "newBufferedWriter", "copy", "move", "delete", "deleteIfExists",
      "createFile", "createDirectory", "createDirectories", "createTempFile", "createTempDirectory", "createLink", "createSymbolicLink", "setLastModifiedTime", "setAttribute", "newByteChannel");
  private static final Set<String> NATIVE = Set.of("RegisterHotKey", "UnregisterHotKey", "PeekMessageW", "FindWindowW", "GetWindowLongPtrW", "SetWindowLongPtrW");

  public static void main(String[] args) throws Exception {
    var bad = new ArrayList<String>();
    var writers = new TreeSet<String>();
    var functions = new TreeSet<String>();
    int classes = 0;
    try (var files = Files.list(Path.of("out/vadem"))) {
      for (Path file : files.sorted().toList()) {
        classes++;
        var model = ClassFile.of().parse(file);
        String name = file.getFileName().toString().replace(".class", "");
        for (var entry : model.constantPool()) {
          if (entry instanceof ClassEntry c) {
            String type = c.asInternalName();
            if (!ALLOWED.contains(type) && FORBIDDEN.stream().anyMatch(type::startsWith)) bad.add(name + " benutzt " + type);
            if (type.startsWith("java/lang/foreign") && !name.startsWith("Native")) bad.add(name + " ruft Windows auf");
          }
          if (entry instanceof MemberRefEntry m) {
            String owner = m.owner().asInternalName();
            String method = m.name().stringValue();
            if (owner.equals("java/nio/file/Files") && WRITES.contains(method) || owner.equals("java/nio/channels/FileChannel") && method.equals("open")) writers.add(name + "." + method);
            if (owner.equals("java/lang/Runtime") && method.equals("exec")) bad.add(name + " startet Programme");
            if (owner.equals("java/net/URL") && !method.equals("toURI")) bad.add(name + " " + owner + "." + method);
            if (owner.equals("java/io/File") && Set.of("delete", "createNewFile", "mkdir", "mkdirs", "renameTo").contains(method)) bad.add(name + " File." + method);
          }
          if (entry instanceof StringEntry s && name.equals("Native") && s.stringValue().matches("[A-Z][a-z]+[A-Za-z]+") && !Set.of("Windows", "Tasten").contains(s.stringValue()))
            functions.add(s.stringValue());
        }
      }
    }
    for (String writer : writers) if (!writer.startsWith("Storage.")) bad.add(writer + " schreibt außerhalb von Storage");
    functions.removeAll(NATIVE);
    functions.forEach(f -> bad.add("Windows-Funktion " + f));
    System.out.println(classes + " Klassen, Schreibzugriffe: " + writers);
    for (String folder : List.of("C:\\Program Files (x86)\\Steam\\steamapps\\common\\Path of Exile 2\\x", "/tmp/Path of Exile 2/logs")) {
      try {
        new Storage(Path.of(folder));
        bad.add("Schreibt in " + folder);
      } catch (java.io.IOException e) {
        System.out.println("ok  abgelehnt: " + e.getMessage());
      }
    }
    try (var files = Files.walk(Path.of("programm"))) {
      for (Path file : files.filter(Files::isRegularFile).toList())
        if (!file.toString().matches(".*\\.(txt|ttf|jar|ico|md)")) bad.add("Unerwartete Datei " + file);
    }
    if (!GuideWindow.AFFILIATION.equals("This product isn't affiliated with or endorsed by Grinding Gear Games in any way.")) bad.add("Pflichthinweis fehlt");
    System.out.println(bad.isEmpty() ? "Regeln eingehalten" : "VERSTOSS " + bad);
    System.exit(bad.isEmpty() ? 0 : 1);
  }
}
