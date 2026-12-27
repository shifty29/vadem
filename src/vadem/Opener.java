package vadem;

import java.awt.Desktop;
import java.awt.FileDialog;
import java.awt.Frame;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.swing.filechooser.FileSystemView;

/** Öffnet auf einen Klick hin Ordner, Webseiten und die Dateiauswahl von Windows. */
final class Opener {
  private final Path programFolder;
  private final Path ownFolder;
  private final Messages messages;
  private final Runnable changed;

  Opener(Path programFolder, Path ownFolder, Messages messages, Runnable changed) {
    this.programFolder = programFolder;
    this.ownFolder = ownFolder;
    this.messages = messages;
    this.changed = changed;
  }

  /** Die ausgewählte Datei, null wenn der Spieler abbricht. */
  static Path choose(String title, String pattern, Path folder) {
    var dialog = new FileDialog((Frame) null, title, FileDialog.LOAD);
    dialog.setAlwaysOnTop(true);
    dialog.setFile(pattern);
    if (folder != null && Files.isDirectory(folder)) dialog.setDirectory(folder.toString());
    dialog.setVisible(true);
    File[] files = dialog.getFiles();
    dialog.dispose();
    return files.length == 0 ? null : files[0].toPath();
  }

  /** Der Ordner des Spiels für Build-Dateien. Hineinlegen muss der Spieler die Datei selbst. */
  void gameBuilds() {
    folder(FileSystemView.getFileSystemView().getDefaultDirectory().toPath().resolve("My Games/Path of Exile 2/BuildPlanner"));
  }

  void ownFolder() {
    folder(ownFolder);
  }

  void licenses() {
    folder(programFolder.resolve("lizenzen"));
  }

  private void folder(Path folder) {
    try {
      if (!Files.isDirectory(folder)) throw new IOException("Den Ordner gibt es noch nicht: " + folder);
      Desktop.getDesktop().open(folder.toFile());
    } catch (IOException e) {
      messages.hint(e.getMessage());
      changed.run();
    }
  }

  /** Startet das geladene Installationsprogramm, so als hätte der Spieler es selbst doppelt angeklickt. */
  void start(Path program) throws IOException {
    Desktop.getDesktop().open(program.toFile());
  }

  /** Eine Seite im Browser des Spielers. Das Programm selbst lädt sie nicht. */
  void page(String address) {
    try {
      Desktop.getDesktop().browse(URI.create(address));
    } catch (IOException | IllegalArgumentException | UnsupportedOperationException e) {
      messages.hint("Der Browser ließ sich nicht öffnen. Die Adresse ist " + address);
      changed.run();
    }
  }
}
