package com.tychewealth.user.controller;

public final class UserApiConstants {
  public static final String ME_PATH = "/api/user/me";
  public static final String TRUSTED_DEVICES_PATH = ME_PATH + "/trusted-devices";
  public static final String TRUSTED_DEVICE_PATH = TRUSTED_DEVICES_PATH + "/{deviceId}";
  public static final String PASSWORD_PATH = ME_PATH + "/password";

  private UserApiConstants() {}
}
