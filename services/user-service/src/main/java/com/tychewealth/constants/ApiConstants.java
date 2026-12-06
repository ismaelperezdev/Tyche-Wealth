package com.tychewealth.constants;

import org.springframework.http.MediaType;

public class ApiConstants {
  public static final String URL_FOLDER = "/tyche-wealth/user-service";
  public static final String VERSION_1 = "/v1";
  public static final String URL_FOLDER_V1 = URL_FOLDER + VERSION_1;

  public static final String AUTH_BASE_URL = URL_FOLDER_V1 + "/auth";
  public static final String AUTH_REGISTER_URL = AUTH_BASE_URL + "/register";
  public static final String AUTH_LOGIN_URL = AUTH_BASE_URL + "/login";
  public static final String AUTH_REFRESH_URL = AUTH_BASE_URL + "/refresh";
  public static final String AUTH_LOGOUT_URL = AUTH_BASE_URL + "/logout";
  public static final String AUTH_VERIFY_REGISTRATION_URL = AUTH_BASE_URL + "/verify-registration";
  public static final String AUTH_VERIFY_LOGIN_DEVICE_URL = AUTH_BASE_URL + "/verify-login-device";
  public static final String AUTH_FORGOT_PASSWORD_URL = AUTH_BASE_URL + "/forgot-password";
  public static final String AUTH_RESET_PASSWORD_URL = AUTH_BASE_URL + "/reset-password";
  public static final String AUTH_RESEND_VERIFICATION_URL = AUTH_BASE_URL + "/resend-verification";

  public static final String USER_BASE_URL = URL_FOLDER_V1 + "/user";
  public static final String USER_ME_URL = USER_BASE_URL + "/me";
  public static final String USER_ME_PASSWORD_URL = USER_ME_URL + "/password";
  public static final String USER_ME_TRUSTED_DEVICES_PATH = "/me/trusted-devices";
  public static final String USER_ME_TRUSTED_DEVICE_PATH =
      USER_ME_TRUSTED_DEVICES_PATH + "/{deviceId}";
  public static final String USER_ME_TRUSTED_DEVICES_URL =
      USER_BASE_URL + USER_ME_TRUSTED_DEVICES_PATH;

  public static final String REQUEST_PRODUCES = MediaType.APPLICATION_JSON_VALUE + ";charset=UTF-8";
  public static final String REQUEST_CONSUMES = MediaType.APPLICATION_JSON_VALUE + ";charset=UTF-8";
  public static final String RESEND_EMAILS_PATH = "/emails";

  ApiConstants() {}
}
