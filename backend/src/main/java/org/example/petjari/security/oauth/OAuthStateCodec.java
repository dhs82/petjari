package org.example.petjari.security.oauth;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;

public final class OAuthStateCodec {

  private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
  private static final Base64.Decoder DECODER = Base64.getUrlDecoder();
  private static final SecureRandom SECURE_RANDOM = new SecureRandom();

  private OAuthStateCodec() {}

  public static String issue(String redirectPath) {
    byte[] nonce = new byte[24];
    SECURE_RANDOM.nextBytes(nonce);
    return ENCODER.encodeToString(nonce) + "." + encode(safeRedirectPath(redirectPath));
  }

  public static String redirectPath(String state) {
    if (state == null) {
      return "/";
    }

    int separator = state.indexOf('.');
    if (separator < 0 || separator == state.length() - 1) {
      return "/";
    }

    try {
      return safeRedirectPath(
          new String(DECODER.decode(state.substring(separator + 1)), StandardCharsets.UTF_8));
    } catch (IllegalArgumentException e) {
      return "/";
    }
  }

  private static String encode(String value) {
    return ENCODER.encodeToString(value.getBytes(StandardCharsets.UTF_8));
  }

  private static String safeRedirectPath(String redirectPath) {
    if (redirectPath == null || redirectPath.isBlank()) {
      return "/";
    }
    String trimmed = redirectPath.trim();
    return trimmed.startsWith("/") && !trimmed.startsWith("//") ? trimmed : "/";
  }
}
