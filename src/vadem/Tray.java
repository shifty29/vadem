package vadem;

import java.awt.AWTException;
import java.awt.MenuItem;
import java.awt.PopupMenu;
import java.awt.SystemTray;
import java.awt.TrayIcon;

/** Das Zeichen neben der Uhr mit seinem Menü. */
final class Tray {
  private Tray() {}

  static void add(App app) {
    if (!SystemTray.isSupported()) return;
    var menu = new PopupMenu();
    menu.add(item("Anzeigen", app::showAgain));
    menu.add(item("Karte ein oder aus", app::toggleMap));
    menu.addSeparator();
    menu.add(item("Beenden", App::quit));
    var size = SystemTray.getSystemTray().getTrayIconSize();
    var icon = new TrayIcon(Icons.logo(size.width), App.NAME, menu);
    icon.addActionListener(e -> app.showAgain());
    try {
      SystemTray.getSystemTray().add(icon);
    } catch (AWTException e) {
      app.messages().problem("Das Zeichen neben der Uhr ließ sich nicht anlegen.");
    }
  }

  private static MenuItem item(String name, Runnable action) {
    var item = new MenuItem(name);
    item.addActionListener(e -> action.run());
    return item;
  }
}
