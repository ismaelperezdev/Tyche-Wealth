package com.tychewealth.shared.session;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

class BffSessionLifetimeTest {
  private static final Instant AUTHENTICATED_AT = Instant.parse("2026-01-01T10:00:00Z");
  private static final Duration ABSOLUTE_TIMEOUT = Duration.ofHours(8);

  @Test
  void recordsAuthenticationTimeInSession() {
    BffSessionLifetime lifetime =
        new BffSessionLifetime(ABSOLUTE_TIMEOUT, Clock.fixed(AUTHENTICATED_AT, ZoneOffset.UTC));
    MockHttpSession session = new MockHttpSession();

    lifetime.recordAuthentication(session);

    assertThat(session.getAttribute(BffSessionLifetime.AUTHENTICATED_AT_ATTRIBUTE))
        .isEqualTo(AUTHENTICATED_AT);
  }

  @Test
  void sessionIsValidBeforeAbsoluteDeadline() {
    BffSessionLifetime lifetime =
        new BffSessionLifetime(
            ABSOLUTE_TIMEOUT,
            Clock.fixed(AUTHENTICATED_AT.plus(ABSOLUTE_TIMEOUT).minusNanos(1), ZoneOffset.UTC));

    assertThat(lifetime.hasExpired(sessionAuthenticatedAt(AUTHENTICATED_AT))).isFalse();
  }

  @Test
  void sessionExpiresAtAbsoluteDeadline() {
    BffSessionLifetime lifetime =
        new BffSessionLifetime(
            ABSOLUTE_TIMEOUT, Clock.fixed(AUTHENTICATED_AT.plus(ABSOLUTE_TIMEOUT), ZoneOffset.UTC));

    assertThat(lifetime.hasExpired(sessionAuthenticatedAt(AUTHENTICATED_AT))).isTrue();
  }

  @Test
  void sessionWithMissingOrInvalidAuthenticationTimeIsExpired() {
    BffSessionLifetime lifetime =
        new BffSessionLifetime(ABSOLUTE_TIMEOUT, Clock.fixed(AUTHENTICATED_AT, ZoneOffset.UTC));
    MockHttpSession missingTimestamp = new MockHttpSession();
    MockHttpSession invalidTimestamp = new MockHttpSession();
    invalidTimestamp.setAttribute(BffSessionLifetime.AUTHENTICATED_AT_ATTRIBUTE, "not-an-instant");

    assertThat(lifetime.hasExpired(missingTimestamp)).isTrue();
    assertThat(lifetime.hasExpired(invalidTimestamp)).isTrue();
  }

  @Test
  void rejectsNonPositiveAbsoluteTimeout() {
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new BffSessionLifetime(Duration.ZERO, Clock.systemUTC()));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new BffSessionLifetime(Duration.ofSeconds(-1), Clock.systemUTC()));
  }

  private MockHttpSession sessionAuthenticatedAt(Instant authenticatedAt) {
    MockHttpSession session = new MockHttpSession();
    session.setAttribute(BffSessionLifetime.AUTHENTICATED_AT_ATTRIBUTE, authenticatedAt);
    return session;
  }
}
