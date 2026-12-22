package vadem;

import java.nio.file.*;
import javax.imageio.ImageIO;

/** Das Programmzeichen in allen Größen für vadem.ico. */
public class Logo {
  public static void main(String[] args) throws Exception {
    Files.createDirectories(Shots.OUT);
    for (int size : new int[] {16, 24, 32, 48, 64, 128, 256}) ImageIO.write(Icons.logo(size), "png", Shots.OUT.resolve("logo-" + size + ".png").toFile());
  }
}
