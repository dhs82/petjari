package org.example.petjari.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class LoginAttemptThrottleTest {

  @Test
  void locksAtThresholdAndSuccessfulLoginResetsFailures() {
    MutableClock clock = new MutableClock(Instant.parse("2026-08-19T00:00:00Z"));
    LoginAttemptThrottle throttle =
        new LoginAttemptThrottle(clock, 3, Duration.ofMinutes(5), Duration.ofMinutes(30), 100);

    assertThat(throttle.recordFailure("User@Example.com")).isFalse();
    assertThat(throttle.recordFailure(" user@example.com ")).isFalse();
    throttle.recordSuccess("USER@example.com");
    assertThat(throttle.recordFailure("user@example.com")).isFalse();
    assertThat(throttle.recordFailure("user@example.com")).isFalse();
    assertThat(throttle.recordFailure("user@example.com")).isTrue();
    assertThat(throttle.isBlocked("user@example.com")).isTrue();
  }

  @Test
  void expiredLockAllowsACompleteNewAttemptWindow() {
    MutableClock clock = new MutableClock(Instant.parse("2026-08-19T00:00:00Z"));
    LoginAttemptThrottle throttle =
        new LoginAttemptThrottle(clock, 2, Duration.ofMinutes(5), Duration.ofMinutes(30), 100);

    throttle.recordFailure("locked@example.com");
    assertThat(throttle.recordFailure("locked@example.com")).isTrue();
    clock.advance(Duration.ofMinutes(5));

    assertThat(throttle.isBlocked("locked@example.com")).isFalse();
    assertThat(throttle.recordFailure("locked@example.com")).isFalse();
  }

  @Test
  void identifierMapNeverExceedsConfiguredBound() {
    MutableClock clock = new MutableClock(Instant.parse("2026-08-19T00:00:00Z"));
    LoginAttemptThrottle throttle =
        new LoginAttemptThrottle(clock, 5, Duration.ofMinutes(5), Duration.ofMinutes(30), 3);

    for (int index = 0; index < 20; index++) {
      throttle.recordFailure("generated-" + index + "@example.com");
    }

    assertThat(throttle.trackedEntries()).isEqualTo(3);
  }

  @Test
  void staleFailuresAreDiscardedAfterRetentionWindow() {
    MutableClock clock = new MutableClock(Instant.parse("2026-08-19T00:00:00Z"));
    LoginAttemptThrottle throttle =
        new LoginAttemptThrottle(clock, 3, Duration.ofMinutes(5), Duration.ofMinutes(30), 100);

    assertThat(throttle.recordFailure("stale@example.com")).isFalse();
    clock.advance(Duration.ofMinutes(30));

    assertThat(throttle.recordFailure("stale@example.com")).isFalse();
    assertThat(throttle.recordFailure("stale@example.com")).isFalse();
    assertThat(throttle.isBlocked("stale@example.com")).isFalse();
  }

  private static final class MutableClock extends Clock {
    private Instant instant;

    private MutableClock(Instant instant) {
      this.instant = instant;
    }

    private void advance(Duration duration) {
      instant = instant.plus(duration);
    }

    @Override
    public ZoneId getZone() {
      return ZoneId.of("UTC");
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return Clock.fixed(instant, zone);
    }

    @Override
    public Instant instant() {
      return instant;
    }
  }
}
