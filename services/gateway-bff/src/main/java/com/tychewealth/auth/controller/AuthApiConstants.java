package com.tychewealth.auth.controller;

public final class AuthApiConstants {
  public static final String LOGIN_PATH = "/api/auth/login";
  public static final String REGISTER_PATH = "/api/auth/register";
  public static final String VERIFY_REGISTRATION_PATH = "/api/auth/verify-registration";
  public static final String VERIFY_LOGIN_DEVICE_PATH = "/api/auth/verify-login-device";
  public static final String FORGOT_PASSWORD_PATH = "/api/auth/forgot-password";
  public static final String RESET_PASSWORD_PATH = "/api/auth/reset-password";
  public static final String RESEND_VERIFICATION_PATH = "/api/auth/resend-verification";
  public static final String REFRESH_PATH = "/api/auth/refresh";
  public static final String LOGOUT_PATH = "/api/auth/logout";

  public static final String SESSION_COOKIE = "TYCHE_SESSION";
  public static final String TRUSTED_DEVICE_COOKIE = "trusted_device";

  private AuthApiConstants() {}
}
