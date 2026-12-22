package com.tychewealth.constants;

import java.time.LocalDateTime;

public final class UserApiTestConstants {
  public static final Long TEST_USER_ID = 1L;
  public static final LocalDateTime TEST_USER_CREATED_AT = LocalDateTime.of(2026, 1, 1, 0, 0);
  public static final String TEST_USER_ACCESS_TOKEN = "access-token";
  public static final String TEST_USER_REFRESH_TOKEN = "refresh-token";
  public static final String TEST_TRUSTED_DEVICE_TOKEN = "trusted-token";
  public static final String TEST_USER_UPDATED_USERNAME = "updated-investor";
  public static final String TEST_CURRENT_PASSWORD = "old-password";
  public static final String TEST_USER_PASSWORD = "NewPassword1!";

  private UserApiTestConstants() {}
}
