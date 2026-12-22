package vadem;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/** Der Passivbaum: Knoten mit Namen, Werten und Nachbarn. */
final class Tree {
  record Node(String id, String name, String type, int[] neighbours, String stats) {
    boolean isBig() {
      return type.equals("N") || type.equals("K");
    }
  }

  private record Stop(int node, int cost) {}

  /** Ein Punkt zählt mehr als alle Attributpunkte eines Weges zusammen. */
  private static final int POINT = 1000;
  private final List<Node> nodes = new ArrayList<>();
  private final Map<String, Integer> index = new HashMap<>();

  Tree(Path file) throws IOException {
    for (String line : Files.readAllLines(file)) {
      if (line.startsWith("#")) continue;
      String[] parts = line.split("\\|", 5);
      int[] neighbours = parts[3].isEmpty() ? new int[0]
          : List.of(parts[3].split(",")).stream().mapToInt(Integer::parseInt).toArray();
      index.put(parts[0], nodes.size());
      nodes.add(new Node(parts[0], parts[1], parts[2], neighbours, parts[4]));
    }
  }

  Node node(String id) {
    Integer i = index.get(id);
    return i == null ? null : nodes.get(i);
  }

  /** Kostet dieser Knoten einen Punkt im Passivbaum? Startpunkte und Aufstiegsklassen nicht. */
  boolean isPoint(String id) {
    var node = node(id);
    return node != null && !node.type().equals("S");
  }

  /**
   * Kürzester Weg über geplante Punkte vom schon verteilten Teil des Baums zum nächsten Ziel. Ziele sind
   * zuerst die benannten großen Punkte, danach jeder andere geplante Punkt. Sind zwei Ziele gleich weit weg,
   * gewinnt der Weg mit weniger reinen Attributpunkten.
   */
  List<Node> nextPath(Set<String> owned, Set<String> planned) {
    var previous = new HashMap<Integer, Integer>();
    var cost = new HashMap<Integer, Integer>();
    var queue = new PriorityQueue<Stop>(Comparator.comparingInt(Stop::cost));
    var from = new ArrayList<Integer>();
    for (String id : owned) if (index.containsKey(id)) from.add(index.get(id));
    if (from.isEmpty())
      for (int i = 0; i < nodes.size(); i++) if (nodes.get(i).type().equals("S")) from.add(i);
    for (int i : from) {
      previous.put(i, -1);
      cost.put(i, 0);
      queue.add(new Stop(i, 0));
    }
    int fallback = -1;
    while (!queue.isEmpty()) {
      var stop = queue.remove();
      int i = stop.node();
      if (stop.cost() > cost.get(i)) continue;
      var node = nodes.get(i);
      if (previous.get(i) >= 0) {
        if (node.isBig()) return path(previous, i);
        fallback = i;
      }
      for (int next : node.neighbours()) {
        int total = stop.cost() + POINT + (nodes.get(next).name().equals("Attribute") ? 1 : 0);
        if (!planned.contains(nodes.get(next).id()) || total >= cost.getOrDefault(next, Integer.MAX_VALUE)) continue;
        cost.put(next, total);
        previous.put(next, i);
        queue.add(new Stop(next, total));
      }
    }
    return fallback < 0 ? List.of() : path(previous, fallback);
  }

  private List<Node> path(Map<Integer, Integer> previous, int end) {
    var path = new ArrayList<Node>();
    for (int i = end; previous.get(i) >= 0; i = previous.get(i)) path.add(nodes.get(i));
    Collections.reverse(path);
    return path;
  }
}
