package vadem;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Kleiner JSON-Leser: Objekte werden Map, Listen werden List, Zahlen werden Double. */
final class Json {
  private static final Pattern NUMBER = Pattern.compile("-?(0|[1-9]\\d*)(\\.\\d+)?([eE][+-]?\\d+)?");
  /** So tief darf verschachtelt sein. Eine manipulierte Datei könnte das Programm sonst zum Absturz bringen. */
  private static final int MAX_DEPTH = 50;
  private final String text;
  private int at;

  private Json(String text) {
    this.text = text;
  }

  static Object parse(String text) {
    var json = new Json(text.startsWith("\uFEFF") ? text.substring(1) : text);
    Object value = json.value(MAX_DEPTH);
    json.space();
    if (json.at < json.text.length()) throw json.error();
    return value;
  }

  private Object value(int depth) {
    if (depth == 0) throw error();
    space();
    char c = peek();
    if (c == '{') return object(depth);
    if (c == '[') return list(depth);
    if (c == '"') return string();
    int start = at;
    while (at < text.length() && ",]} \t\r\n".indexOf(text.charAt(at)) < 0) at++;
    String word = text.substring(start, at);
    return switch (word) {
      case "true" -> true;
      case "false" -> false;
      case "null" -> null;
      default -> {
        if (!NUMBER.matcher(word).matches()) throw error();
        yield Double.valueOf(word);
      }
    };
  }

  private Map<String, Object> object(int depth) {
    var map = new LinkedHashMap<String, Object>();
    at++;
    if (skip('}')) return map;
    do {
      space();
      String key = string();
      if (!skip(':')) throw error();
      map.put(key, value(depth - 1));
    } while (skip(','));
    if (!skip('}')) throw error();
    return map;
  }

  private List<Object> list(int depth) {
    var list = new ArrayList<>();
    at++;
    if (skip(']')) return list;
    do list.add(value(depth - 1)); while (skip(','));
    if (!skip(']')) throw error();
    return list;
  }

  private String string() {
    if (peek() != '"') throw error();
    var out = new StringBuilder();
    for (at++; peek() != '"'; at++) {
      char c = peek();
      if (c == '\\') {
        at++;
        c = peek();
        switch (c) {
          case 'n' -> c = '\n';
          case 't' -> c = '\t';
          case 'r' -> c = '\r';
          case 'b' -> c = '\b';
          case 'f' -> c = '\f';
          case 'u' -> {
            if (at + 4 >= text.length()) throw error();
            c = (char) Integer.parseInt(text.substring(at + 1, at + 5), 16);
            at += 4;
          }
          case '"', '\\', '/' -> { }
          default -> throw error();
        }
      }
      out.append(c);
    }
    at++;
    return out.toString();
  }

  private boolean skip(char c) {
    space();
    if (at >= text.length() || text.charAt(at) != c) return false;
    at++;
    return true;
  }

  private void space() {
    while (at < text.length() && Character.isWhitespace(text.charAt(at))) at++;
  }

  private char peek() {
    if (at >= text.length()) throw error();
    return text.charAt(at);
  }

  private IllegalArgumentException error() {
    return new IllegalArgumentException("Kein gültiges JSON an Stelle " + at);
  }
}
