package org.example.petjari.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;

/** 탈퇴 뒤 원문 이메일을 보관하지 않고 재가입 충돌을 판별하기 위한 정규화 해시. */
public final class EmailIdentityHash {

  private EmailIdentityHash() {}

  public static String sha256(String email) {
    if (email == null || email.isBlank()) {
      throw new IllegalArgumentException("이메일 해시를 만들 수 없습니다.");
    }
    String normalized = email.trim().toLowerCase(Locale.ROOT);
    try {
      byte[] digest =
          MessageDigest.getInstance("SHA-256").digest(normalized.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256을 사용할 수 없습니다.", e);
    }
  }
}
