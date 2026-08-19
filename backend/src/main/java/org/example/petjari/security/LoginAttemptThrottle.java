package org.example.petjari.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 로그인 식별자별 실패 횟수를 제한하는 단일 애플리케이션 인스턴스용 임시 잠금 장치.
 *
 * <p>원문 이메일은 보관하지 않고 SHA-256 키만 메모리에 둔다. 접근 순서 기반 상한과 보존 기한을 함께 적용해 공격자가 임의 식별자를 계속 보내도 메모리가 무한히
 * 늘어나지 않는다. 여러 인스턴스를 운영할 때는 이 경계를 Redis/DB 기반 공용 저장소로 교체해야 한다.
 */
@Component
public final class LoginAttemptThrottle {

  private static final int CLEANUP_INTERVAL = 64;

  private final Clock clock;
  private final int maxFailures;
  private final Duration lockDuration;
  private final Duration retention;
  private final int maxEntries;
  private final LinkedHashMap<String, Attempt> attempts = new LinkedHashMap<>(16, 0.75f, true);
  private long operationCount;

  @Autowired
  public LoginAttemptThrottle(
      @Value("${petjari.auth.login-throttle.max-failures:5}") int maxFailures,
      @Value("${petjari.auth.login-throttle.lock-seconds:300}") long lockSeconds,
      @Value("${petjari.auth.login-throttle.retention-seconds:1800}") long retentionSeconds,
      @Value("${petjari.auth.login-throttle.max-tracked-identifiers:10000}") int maxEntries) {
    this(
        Clock.systemUTC(),
        maxFailures,
        Duration.ofSeconds(lockSeconds),
        Duration.ofSeconds(retentionSeconds),
        maxEntries);
  }

  LoginAttemptThrottle(
      Clock clock, int maxFailures, Duration lockDuration, Duration retention, int maxEntries) {
    if (maxFailures < 1
        || lockDuration.isNegative()
        || lockDuration.isZero()
        || retention.compareTo(lockDuration) < 0
        || maxEntries < 1) {
      throw new IllegalArgumentException("로그인 시도 제한 설정이 올바르지 않습니다.");
    }
    this.clock = clock;
    this.maxFailures = maxFailures;
    this.lockDuration = lockDuration;
    this.retention = retention;
    this.maxEntries = maxEntries;
  }

  /** 현재 잠금 상태인지 확인한다. 잠금 시간이 끝났다면 이전 실패 횟수도 폐기한다. */
  public synchronized boolean isBlocked(String loginId) {
    Instant now = clock.instant();
    cleanIfNeeded(now);
    String key = key(loginId);
    Attempt attempt = attempts.get(key);
    if (attempt == null) {
      return false;
    }
    if (isRetainedTooLong(attempt, now)) {
      attempts.remove(key);
      return false;
    }
    if (attempt.lockedUntil() == null) {
      return false;
    }
    if (!now.isBefore(attempt.lockedUntil())) {
      attempts.remove(key);
      return false;
    }
    return true;
  }

  /** 실패를 기록하고, 이번 실패로 잠금 임계값에 도달했는지 반환한다. */
  public synchronized boolean recordFailure(String loginId) {
    Instant now = clock.instant();
    cleanIfNeeded(now);
    String key = key(loginId);
    Attempt previous = attempts.get(key);
    if (previous != null && isRetainedTooLong(previous, now)) {
      attempts.remove(key);
      previous = null;
    }
    if (previous != null
        && previous.lockedUntil() != null
        && now.isBefore(previous.lockedUntil())) {
      attempts.put(key, new Attempt(previous.failures(), previous.lockedUntil(), now));
      return true;
    }

    int failures = previous == null || previous.lockedUntil() != null ? 1 : previous.failures() + 1;
    Instant lockedUntil = failures >= maxFailures ? now.plus(lockDuration) : null;
    attempts.put(key, new Attempt(failures, lockedUntil, now));
    trimToBound();
    return lockedUntil != null;
  }

  /** 인증 성공 시 해당 식별자의 실패 기록을 즉시 지운다. */
  public synchronized void recordSuccess(String loginId) {
    attempts.remove(key(loginId));
  }

  public long retryAfterSeconds() {
    return lockDuration.toSeconds();
  }

  synchronized int trackedEntries() {
    return attempts.size();
  }

  private void cleanIfNeeded(Instant now) {
    operationCount++;
    if (attempts.size() < maxEntries && operationCount % CLEANUP_INTERVAL != 0) {
      return;
    }
    Iterator<Map.Entry<String, Attempt>> iterator = attempts.entrySet().iterator();
    while (iterator.hasNext()) {
      Attempt attempt = iterator.next().getValue();
      if (isRetainedTooLong(attempt, now)) {
        iterator.remove();
      }
    }
  }

  private void trimToBound() {
    Iterator<String> iterator = attempts.keySet().iterator();
    while (attempts.size() > maxEntries && iterator.hasNext()) {
      iterator.next();
      iterator.remove();
    }
  }

  private boolean isRetainedTooLong(Attempt attempt, Instant now) {
    return !now.isBefore(attempt.lastTouched().plus(retention));
  }

  private String key(String loginId) {
    String normalized = loginId == null ? "" : loginId.trim().toLowerCase(Locale.ROOT);
    try {
      byte[] digest =
          MessageDigest.getInstance("SHA-256").digest(normalized.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256을 사용할 수 없습니다.", e);
    }
  }

  private record Attempt(int failures, Instant lockedUntil, Instant lastTouched) {}
}
