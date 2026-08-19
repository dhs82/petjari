package org.example.petjari.util;

public final class KmpMatcher {
  private KmpMatcher() {}

  public static boolean containsIgnoreCase(String text, String pattern) {
    String safeText = text == null ? "" : text.toLowerCase();
    String safePattern = pattern == null ? "" : pattern.toLowerCase();
    return contains(safeText, safePattern);
  }

  public static boolean contains(String text, String pattern) {
    if (pattern == null || pattern.isEmpty()) {
      return true;
    }
    if (text == null || text.isEmpty()) {
      return false;
    }

    int[] table = makeTable(pattern);
    int j = 0;
    for (int i = 0; i < text.length(); i++) {
      while (j > 0 && text.charAt(i) != pattern.charAt(j)) {
        j = table[j - 1];
      }
      if (text.charAt(i) == pattern.charAt(j)) {
        if (j == pattern.length() - 1) {
          return true;
        }
        j++;
      }
    }
    return false;
  }

  private static int[] makeTable(String pattern) {
    int[] table = new int[pattern.length()];
    int j = 0;
    for (int i = 1; i < pattern.length(); i++) {
      while (j > 0 && pattern.charAt(i) != pattern.charAt(j)) {
        j = table[j - 1];
      }
      if (pattern.charAt(i) == pattern.charAt(j)) {
        table[i] = ++j;
      }
    }
    return table;
  }
}
