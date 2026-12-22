package com.tychewealth.shared.session;

import com.tychewealth.auth.controller.AuthApiConstants;
import java.time.Duration;
import org.springframework.http.ResponseCookie;

/** Builds the browser-facing BFF session cookie. */
public class BffSessionCookieHelper {
  private final boolean secure;

  public BffSessionCookieHelper(boolean secure) {
    this.secure = secure;
  }

  public String expiredSessionCookie() {
    return ResponseCookie.from(AuthApiConstants.SESSION_COOKIE, "")
        .httpOnly(true)
        .secure(secure)
        .sameSite("Lax")
        .path("/")
        .maxAge(Duration.ZERO)
        .build()
        .toString();
  }
}
