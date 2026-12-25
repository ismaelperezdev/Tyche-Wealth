package com.tychewealth.user.controller;

import com.tychewealth.user.dto.TrustedDeviceResponse;
import com.tychewealth.user.dto.UserPasswordUpdateRequest;
import com.tychewealth.user.dto.UserResponse;
import com.tychewealth.user.dto.UserUpdateRequest;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

public interface UserApi {
  @GetMapping(UserApiConstants.ME_PATH)
  ResponseEntity<UserResponse> retrieveUser(HttpServletRequest servletRequest);

  @GetMapping(UserApiConstants.TRUSTED_DEVICES_PATH)
  ResponseEntity<List<TrustedDeviceResponse>> retrieveTrustedDevices(
      HttpServletRequest servletRequest);

  @DeleteMapping(UserApiConstants.TRUSTED_DEVICE_PATH)
  ResponseEntity<Void> deleteTrustedDevice(
      @PathVariable Long deviceId,
      @CookieValue(
              name = com.tychewealth.auth.controller.AuthApiConstants.TRUSTED_DEVICE_COOKIE,
              required = false)
          String trustedDeviceToken,
      HttpServletRequest servletRequest);

  @PatchMapping(UserApiConstants.ME_PATH)
  ResponseEntity<UserResponse> updateUser(
      @RequestBody UserUpdateRequest request, HttpServletRequest servletRequest);

  @PatchMapping(UserApiConstants.PASSWORD_PATH)
  ResponseEntity<Void> updatePassword(
      @RequestBody UserPasswordUpdateRequest request, HttpServletRequest servletRequest);

  @DeleteMapping(UserApiConstants.ME_PATH)
  ResponseEntity<Void> deleteUser(HttpServletRequest servletRequest);
}
