package com.tychewealth.shared.logging;

public final class LogConstants {
  public static final String AUTH = "[auth]";
  public static final String LOGOUT_ACTION = "[logout]";
  public static final String REFRESH_ACTION = "[refresh]";
  public static final String REQUEST_FAILURE = "{} {} Request failed: {} ({})";
  public static final String TOKEN_REVOCATION_FAILURE_MESSAGE =
      "User Service token revocation failed";
  public static final String SESSION_ALREADY_INVALIDATED = "{} {} Session was already invalidated";

  private LogConstants() {}
}
