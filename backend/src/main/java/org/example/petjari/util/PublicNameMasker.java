package org.example.petjari.util;

import org.springframework.util.StringUtils;

/** 공개 API에 표시하는 개인 이름의 식별 가능성을 낮추는 공통 마스킹 정책. */
public final class PublicNameMasker {

  private PublicNameMasker() {}

  public static String mask(String name, String blankFallback) {
    if (!StringUtils.hasText(name)) {
      return blankFallback;
    }

    int[] codePoints = name.trim().codePoints().toArray();
    if (codePoints.length == 1) {
      return "*";
    }

    StringBuilder masked = new StringBuilder().appendCodePoint(codePoints[0]);
    if (codePoints.length == 2) {
      return masked.append('*').toString();
    }
    return masked
        .append("*".repeat(codePoints.length - 2))
        .appendCodePoint(codePoints[codePoints.length - 1])
        .toString();
  }
}
