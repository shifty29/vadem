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
import java.util.stream.Stream;

/** Der Passivbaum: Knoten mit Namen, Werten und Nachbarn. */
final class Tree {
  record Node(String id, String name, String type, int x, int y, int[] neighbours, String stats) {
    boolean isBig() {
      return type.equals("N") || type.equals("K");
    }

    double distance(Node other) {
      return Math.hypot(x - other.x, y - other.y);
    }
  }

  private record Stop(int node, int cost) {}

  /** Ein Punkt zählt mehr als alle Attributpunkte eines Weges zusammen. */
  private static final int POINT = 1000;
  private final List<Node> nodes = new ArrayList<>();
  private final Map<String, Integer> index = new HashMap<>();
  /** Kennung im Log zu der Nummer, die Path of Building und die Schnittstelle von GGG benutzen. */
  private final Map<Integer, String> numbers = new HashMap<>();

  Tree(Path file) throws IOException {
    for (String line : Files.readAllLines(file)) {
      if (line.startsWith("#")) continue;
      String[] parts = line.split("\\|", 6);
      int[] spot = numbers(parts[3]);
      String[] id = parts[0].split("#");
      if (id.length > 1) numbers.put(Integer.parseInt(id[1]), id[0]);
      index.put(id[0], nodes.size());
      nodes.add(new Node(id[0], parts[1], parts[2], spot[0], spot[1], numbers(parts[4]), parts[5]));
    }
  }

  private static int[] numbers(String list) {
    return list.isEmpty() ? new int[0] : Stream.of(list.split(",")).mapToInt(Integer::parseInt).toArray();
  }

  List<Node> nodes() {
    return nodes;
  }

  /** Die Kennung zu einer Nummer, oder null bei Aufstiegsklassen und Boni. */
  String id(int number) {
    return numbers.get(number);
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

  /** Der verteilte Punkt, von dem ein Weg losgeht, oder null am Klassenstart. */
  Node startOf(List<Node> path, Set<String> owned) {
    for (int next : path.getFirst().neighbours()) if (owned.contains(nodes.get(next).id())) return nodes.get(next);
    return null;
  }

  /** Der kürzeste Weg zum nächsten Ziel, leer wenn es keins gibt. */
  List<Node> nextPath(Set<String> owned, Set<String> planned) {
    var paths = paths(owned, planned, 1);
    return paths.isEmpty() ? List.of() : paths.getFirst();
  }

  /**
   * Kürzeste Wege über geplante Punkte vom schon verteilten Teil des Baums zu den nächsten Zielen, der kürzeste
   * zuerst. Ziele sind die benannten großen Punkte. Ist keiner mehr offen, ist es der letzte übrige Punkt. Sind
   * zwei Wege gleich lang, gewinnt der mit weniger reinen Attributpunkten.
   */
  List<List<Node>> paths(Set<String> owned, Set<String> planned, int limit) {
    var found = new ArrayList<List<Node>>();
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
        if (node.isBig()) found.add(path(previous, i));
        if (found.size() == limit) return found;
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
    if (found.isEmpty() && fallback >= 0) found.add(path(previous, fallback));
    return found;
  }

  private List<Node> path(Map<Integer, Integer> previous, int end) {
    var path = new ArrayList<Node>();
    for (int i = end; previous.get(i) >= 0; i = previous.get(i)) path.add(nodes.get(i));
    Collections.reverse(path);
    return path;
  }
}
