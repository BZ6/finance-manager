package fmanager.common;

import java.util.ArrayList;
import java.util.List;

public final class Tokenizer {
  private Tokenizer() { }

  public static List<String> tokenize(String line) {
    List<String> tokens = new ArrayList<>();
    StringBuilder cur = new StringBuilder();
    boolean quoted = false;
    boolean has = false;
    for (char c : line.toCharArray()) {
      if (c == '"') {
        quoted = !quoted;
        has = true;
      } else if (Character.isWhitespace(c) && !quoted) {
        if (has) {
          tokens.add(cur.toString());
          cur.setLength(0);
          has = false;
        }
      } else {
        cur.append(c);
        has = true;
      }
    }
    if (quoted) {
      throw new IllegalArgumentException("Unclosed quote in the command");
    }
    if (has) {
      tokens.add(cur.toString());
    }
    return tokens;
  }

  public static String join(List<String> tokens) {
    StringBuilder sb = new StringBuilder();
    for (String t : tokens) {
      if (sb.length() > 0) {
        sb.append(' ');
      }
      boolean quote = t.isEmpty() || t.chars().anyMatch(Character::isWhitespace);
      sb.append(quote ? "\"" + t + "\"" : t);
    }
    return sb.toString();
  }
}
