package com.tychewealth.shared.session;

import jakarta.servlet.http.HttpSession;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/** Records and checks the absolute lifetime of an authenticated BFF session. */
public class BffSessionLifetime {
  public static final String AUTHENTICATED_AT_ATTRIBUTE =
      BffSessionLifetime.class.getName() + ".authenticatedAt";

  private final Duration absoluteTimeout;
  private final Clock clock;

  public BffSessionLifetime(Duration absoluteTimeout, Clock clock) {
    if (absoluteTimeout.isNegative() || absoluteTimeout.isZero()) {
      throw new IllegalArgumentException("The absolute session timeout must be positive");
    }
    this.absoluteTimeout = absoluteTimeout;
    this.clock = clock;
  }

  /** Records the successful authentication time after the session has been authenticated. */
  public void recordAuthentication(HttpSession session) {
    session.setAttribute(AUTHENTICATED_AT_ATTRIBUTE, clock.instant());
  }

  public boolean hasExpired(HttpSession session) {
    Object authenticatedAt;
    try {
      authenticatedAt = session.getAttribute(AUTHENTICATED_AT_ATTRIBUTE);
    } catch (IllegalStateException exception) {
      return true;
    }
    if (!(authenticatedAt instanceof Instant authenticationTime)) {
      return true;
    }
    return !clock.instant().isBefore(authenticationTime.plus(absoluteTimeout));
  }
}
