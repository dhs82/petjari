package org.example.petjari.security;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.example.petjari.model.UserSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class JwtTokenProvider {

  private static final String TOKEN_TYPE = "Bearer";
  private static final String HMAC_ALGORITHM = "HmacSHA256";
  private static final Base64.Encoder BASE64_ENCODER = Base64.getUrlEncoder().withoutPadding();
  private static final Base64.Decoder BASE64_DECODER = Base64.getUrlDecoder();
  private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
  private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

  private final byte[] secret;
  private final String issuer;
  private final long ttlSeconds;
  private final Clock clock;

  @Autowired
  public JwtTokenProvider(
      @Value("${petjari.auth.jwt.secret:${PETJARI_JWT_SECRET:}}") String secret,
      @Value("${petjari.auth.jwt.issuer:petjari}") String issuer,
      @Value("${petjari.auth.jwt.access-token-ttl-minutes:720}") long ttlMinutes) {
    this(secret, issuer, ttlMinutes, Clock.systemUTC());
  }

  JwtTokenProvider(String secret, String issuer, long ttlMinutes, Clock clock) {
    if (secret == null || secret.length() < 24) {
      throw new IllegalArgumentException("JWT secret must be at least 24 characters.");
    }
    this.secret = secret.getBytes(StandardCharsets.UTF_8);
    this.issuer = issuer;
    this.ttlSeconds = ttlMinutes * 60;
    this.clock = clock;
  }

  public IssuedToken issue(UserSession user) {
    Instant issuedAt = clock.instant();
    Instant expiresAt = issuedAt.plusSeconds(ttlSeconds);
    Map<String, Object> header = Map.of("alg", "HS256", "typ", "JWT");
    Map<String, Object> payload =
        Map.of(
            "iss", issuer,
            "sub", user.getId(),
            "name", user.getName(),
            "roles", user.getRoles() == null ? List.of() : user.getRoles(),
            "iat", issuedAt.getEpochSecond(),
            "exp", expiresAt.getEpochSecond());
    String unsignedToken = encodeJson(header) + "." + encodeJson(payload);
    return new IssuedToken(
        unsignedToken + "." + sign(unsignedToken), TOKEN_TYPE, ttlSeconds, expiresAt);
  }

  public JwtUser parse(String token) {
    String[] parts = token == null ? new String[0] : token.split("\\.");
    if (parts.length != 3) {
      throw new IllegalArgumentException("Invalid JWT format.");
    }

    String unsignedToken = parts[0] + "." + parts[1];
    String expectedSignature = sign(unsignedToken);
    if (!MessageDigest.isEqual(
        expectedSignature.getBytes(StandardCharsets.UTF_8),
        parts[2].getBytes(StandardCharsets.UTF_8))) {
      throw new IllegalArgumentException("Invalid JWT signature.");
    }

    Map<String, Object> payload = decodeJson(parts[1]);
    if (!issuer.equals(payload.get("iss"))) {
      throw new IllegalArgumentException("Invalid JWT issuer.");
    }
    long expiresAt = numberClaim(payload, "exp");
    if (expiresAt <= clock.instant().getEpochSecond()) {
      throw new IllegalArgumentException("Expired JWT.");
    }

    return new JwtUser(
        stringClaim(payload, "sub"),
        stringClaim(payload, "name"),
        stringListClaim(payload, "roles"));
  }

  private String encodeJson(Map<String, Object> value) {
    try {
      return BASE64_ENCODER.encodeToString(OBJECT_MAPPER.writeValueAsBytes(value));
    } catch (JsonProcessingException e) {
      throw new IllegalStateException("Unable to encode JWT.", e);
    }
  }

  private Map<String, Object> decodeJson(String value) {
    try {
      return OBJECT_MAPPER.readValue(BASE64_DECODER.decode(value), MAP_TYPE);
    } catch (Exception e) {
      throw new IllegalArgumentException("Invalid JWT payload.", e);
    }
  }

  private String sign(String unsignedToken) {
    try {
      Mac mac = Mac.getInstance(HMAC_ALGORITHM);
      mac.init(new SecretKeySpec(secret, HMAC_ALGORITHM));
      return BASE64_ENCODER.encodeToString(
          mac.doFinal(unsignedToken.getBytes(StandardCharsets.UTF_8)));
    } catch (Exception e) {
      throw new IllegalStateException("Unable to sign JWT.", e);
    }
  }

  private static String stringClaim(Map<String, Object> payload, String key) {
    Object value = payload.get(key);
    if (value == null || value.toString().isBlank()) {
      throw new IllegalArgumentException("Missing JWT claim: " + key);
    }
    return value.toString();
  }

  private static long numberClaim(Map<String, Object> payload, String key) {
    Object value = payload.get(key);
    if (value instanceof Number number) {
      return number.longValue();
    }
    throw new IllegalArgumentException("Missing numeric JWT claim: " + key);
  }

  private static List<String> stringListClaim(Map<String, Object> payload, String key) {
    Object value = payload.get(key);
    if (value instanceof List<?> list) {
      return list.stream().map(Object::toString).toList();
    }
    return List.of();
  }

  public record IssuedToken(
      String accessToken, String tokenType, long expiresIn, Instant expiresAt) {}

  public record JwtUser(String id, String name, List<String> roles) {}
}
