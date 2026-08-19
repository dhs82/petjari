package org.example.petjari.ingest;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 의존성 없는 최소 RFC4180 CSV 파서. 공공데이터 파일(따옴표·필드 내 콤마·BOM)을 읽기 위한 용도.
 *
 * <p>큰따옴표로 감싼 필드, 필드 내부의 콤마/개행, {@code ""} 이스케이프, 선행 BOM(UTF-8)을 처리한다. 헤더 행을 키로 사용해 각 행을 {@code
 * Map<헤더, 값>} 으로 돌려준다.
 */
public final class SimpleCsvParser {

  private SimpleCsvParser() {}

  /** 파일을 읽어 헤더 기준 Map 리스트로. 인코딩 미상이면 UTF-8 우선, 실패 시 CP949(EUC-KR) 재시도. */
  public static List<Map<String, String>> readFile(Path path) throws IOException {
    byte[] bytes = Files.readAllBytes(path);
    Charset charset = looksUtf8(bytes) ? StandardCharsets.UTF_8 : Charset.forName("MS949");
    try (Reader reader = new java.io.StringReader(new String(bytes, charset))) {
      return read(reader);
    }
  }

  /** Reader에서 헤더 기준 Map 리스트로. */
  public static List<Map<String, String>> read(Reader reader) throws IOException {
    List<String[]> rows = parse(reader);
    List<Map<String, String>> result = new ArrayList<>();
    if (rows.isEmpty()) {
      return result;
    }
    String[] header = rows.get(0);
    if (header.length > 0) {
      header[0] = stripBom(header[0]); // 첫 헤더 셀의 선행 BOM 제거
    }
    for (int r = 1; r < rows.size(); r++) {
      String[] cells = rows.get(r);
      Map<String, String> row = new LinkedHashMap<>();
      for (int c = 0; c < header.length; c++) {
        row.put(header[c].trim(), c < cells.length ? cells[c] : "");
      }
      result.add(row);
    }
    return result;
  }

  /** 원시 파싱: 각 행을 String[] 로. */
  static List<String[]> parse(Reader reader) throws IOException {
    List<String[]> rows = new ArrayList<>();
    List<String> field = new ArrayList<>();
    StringBuilder cur = new StringBuilder();
    boolean inQuotes = false;
    int ch;
    while ((ch = reader.read()) != -1) {
      if (inQuotes) {
        if (ch == '"') {
          int next = reader.read();
          if (next == '"') {
            cur.append('"'); // 이스케이프된 따옴표
          } else {
            inQuotes = false;
            // 닫는 따옴표 뒤 문자(구분자/개행)는 일반 처리로 흘려보낸다
            if (next == -1) {
              break;
            }
            handleChar(next, field, cur, rows);
          }
        } else {
          cur.append((char) ch);
        }
      } else if (ch == '"') {
        inQuotes = true;
      } else {
        handleChar(ch, field, cur, rows);
      }
    }
    // 마지막 필드/행 마감
    if (cur.length() > 0 || !field.isEmpty()) {
      field.add(cur.toString());
      rows.add(field.toArray(new String[0]));
    }
    return rows;
  }

  private static void handleChar(
      int ch, List<String> field, StringBuilder cur, List<String[]> rows) {
    if (ch == ',') {
      field.add(cur.toString());
      cur.setLength(0);
    } else if (ch == '\n' || ch == '\r') {
      if (ch == '\r') {
        return; // CRLF 의 CR 은 무시, LF 에서 행 마감
      }
      field.add(cur.toString());
      cur.setLength(0);
      rows.add(field.toArray(new String[0]));
      field.clear();
    } else {
      cur.append((char) ch);
    }
  }

  private static String stripBom(String s) {
    return (!s.isEmpty() && s.charAt(0) == '﻿') ? s.substring(1) : s;
  }

  /** 바이트열이 유효한 UTF-8 로 디코딩되는지 가벼운 추정. */
  private static boolean looksUtf8(byte[] bytes) {
    if (bytes.length >= 3
        && (bytes[0] & 0xFF) == 0xEF
        && (bytes[1] & 0xFF) == 0xBB
        && (bytes[2] & 0xFF) == 0xBF) {
      return true; // UTF-8 BOM
    }
    int i = 0;
    while (i < bytes.length) {
      int b = bytes[i] & 0xFF;
      int trailing;
      if (b <= 0x7F) {
        trailing = 0;
      } else if ((b & 0xE0) == 0xC0) {
        trailing = 1;
      } else if ((b & 0xF0) == 0xE0) {
        trailing = 2;
      } else if ((b & 0xF8) == 0xF0) {
        trailing = 3;
      } else {
        return false;
      }
      for (int t = 0; t < trailing; t++) {
        if (++i >= bytes.length || (bytes[i] & 0xC0) != 0x80) {
          return false;
        }
      }
      i++;
    }
    return true;
  }
}
