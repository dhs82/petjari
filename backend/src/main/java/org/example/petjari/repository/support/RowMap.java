package org.example.petjari.repository.support;

import java.math.BigDecimal;
import java.sql.Clob;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

public final class RowMap {

  private RowMap() {}

  public static Object object(Map<String, Object> row, String key) {
    return value(row, key);
  }

  public static String string(Map<String, Object> row, String key) {
    Object value = value(row, key);
    return value == null ? null : normalizeValue(value).toString();
  }

  public static long longValue(Map<String, Object> row, String key) {
    Long value = longObject(row, key);
    return value == null ? 0L : value;
  }

  public static Long longObject(Map<String, Object> row, String key) {
    Object value = value(row, key);
    if (value == null) {
      return null;
    }
    if (value instanceof Number number) {
      return number.longValue();
    }
    return Long.parseLong(value.toString());
  }

  public static int intValue(Map<String, Object> row, String key) {
    Integer value = intObject(row, key);
    return value == null ? 0 : value;
  }

  public static Integer intObject(Map<String, Object> row, String key) {
    Object value = value(row, key);
    if (value == null) {
      return null;
    }
    if (value instanceof Number number) {
      return number.intValue();
    }
    return Integer.parseInt(value.toString());
  }

  public static Double doubleObject(Map<String, Object> row, String key) {
    Object value = value(row, key);
    if (value == null) {
      return null;
    }
    if (value instanceof BigDecimal decimal) {
      return decimal.doubleValue();
    }
    if (value instanceof Number number) {
      return number.doubleValue();
    }
    return Double.parseDouble(value.toString());
  }

  public static boolean booleanValue(Map<String, Object> row, String key) {
    Boolean value = booleanObject(row, key);
    return value != null && value;
  }

  public static Boolean booleanObject(Map<String, Object> row, String key) {
    Object value = value(row, key);
    if (value == null) {
      return null;
    }
    if (value instanceof Boolean bool) {
      return bool;
    }
    if (value instanceof Number number) {
      return number.intValue() != 0;
    }
    return Boolean.parseBoolean(value.toString());
  }

  public static String timestampString(Map<String, Object> row, String key) {
    Object value = value(row, key);
    if (value == null) {
      return null;
    }
    if (value instanceof LocalDateTime localDateTime) {
      return localDateTime.toString();
    }
    return value.toString().replace(' ', 'T');
  }

  public static Map<String, Object> lowercaseKeys(Map<String, Object> row) {
    Map<String, Object> normalized = new LinkedHashMap<>();
    row.forEach((key, value) -> normalized.put(key.toLowerCase(), normalizeValue(value)));
    return normalized;
  }

  private static Object value(Map<String, Object> row, String key) {
    if (row.containsKey(key)) {
      return row.get(key);
    }
    String normalizedKey = normalize(key);
    for (Map.Entry<String, Object> entry : row.entrySet()) {
      if (normalize(entry.getKey()).equals(normalizedKey)) {
        return entry.getValue();
      }
    }
    return null;
  }

  private static String normalize(String key) {
    return key.replace("_", "").toLowerCase();
  }

  private static Object normalizeValue(Object value) {
    if (value instanceof Clob clob) {
      try {
        return clob.getSubString(1, Math.toIntExact(clob.length()));
      } catch (SQLException e) {
        return value.toString();
      }
    }
    return value;
  }
}
