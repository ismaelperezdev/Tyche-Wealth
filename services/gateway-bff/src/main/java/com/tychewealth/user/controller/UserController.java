package com.tychewealth.user.controller;

import static com.tychewealth.shared.logging.LogConstants.DELETE_ACTION;
import static com.tychewealth.shared.logging.LogConstants.DELETE_TRUSTED_DEVICE_ACTION;
import static com.tychewealth.shared.logging.LogConstants.REQUEST_START;
import static com.tychewealth.shared.logging.LogConstants.REQUEST_SUCCESS;
import static com.tychewealth.shared.logging.LogConstants.RETRIEVE_ACTION;
import static com.tychewealth.shared.logging.LogConstants.RETRIEVE_TRUSTED_DEVICES_ACTION;
import static com.tychewealth.shared.logging.LogConstants.UPDATE_ACTION;
import static com.tychewealth.shared.logging.LogConstants.UPDATE_PASSWORD_ACTION;
import static com.tychewealth.shared.logging.LogConstants.USER;

import com.tychewealth.auth.controller.AuthApiConstants;
import com.tychewealth.shared.session.BffSessionCookieHelper;
import com.tychewealth.user.dto.TrustedDeviceResponse;
import com.tychewealth.user.dto.UserPasswordUpdateRequest;
import com.tychewealth.user.dto.UserResponse;
import com.tychewealth.user.dto.UserUpdateRequest;
import com.tychewealth.user.mapper.UserMapper;
import com.tychewealth.user.service.BffUserService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Slf4j
public class UserController {
  private final BffUserService userService;
  private final UserMapper userMapper;
  private final BffSessionCookieHelper sessionCookieHelper;

  public UserController(
      BffUserService userService,
      UserMapper userMapper,
      BffSessionCookieHelper sessionCookieHelper) {
    this.userService = Objects.requireNonNull(userService);
    this.userMapper = Objects.requireNonNull(userMapper);
    this.sessionCookieHelper = Objects.requireNonNull(sessionCookieHelper);
  }

  @GetMapping(UserApiConstants.ME_PATH)
  public ResponseEntity<UserResponse> retrieveUser(HttpServletRequest servletRequest) {
    log.info(REQUEST_START, USER, RETRIEVE_ACTION);
    UserResponse response = userMapper.toUserResponse(userService.retrieveUser(servletRequest));
    log.info(REQUEST_SUCCESS, USER, RETRIEVE_ACTION);
    return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(response);
  }

  @GetMapping(UserApiConstants.TRUSTED_DEVICES_PATH)
  public ResponseEntity<List<TrustedDeviceResponse>> retrieveTrustedDevices(
      HttpServletRequest servletRequest) {
    log.info(REQUEST_START, USER, RETRIEVE_TRUSTED_DEVICES_ACTION);
    List<TrustedDeviceResponse> response =
        userService.retrieveTrustedDevices(servletRequest).stream()
            .map(userMapper::toTrustedDeviceResponse)
            .toList();
    log.info(REQUEST_SUCCESS, USER, RETRIEVE_TRUSTED_DEVICES_ACTION);
    return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(response);
  }

  @DeleteMapping(UserApiConstants.TRUSTED_DEVICE_PATH)
  public ResponseEntity<Void> deleteTrustedDevice(
      @PathVariable Long deviceId,
      @CookieValue(name = AuthApiConstants.TRUSTED_DEVICE_COOKIE, required = false)
          String trustedDeviceToken,
      HttpServletRequest servletRequest) {
    log.info(REQUEST_START, USER, DELETE_TRUSTED_DEVICE_ACTION);
    Optional<String> trustedDeviceCookie =
        userService.deleteTrustedDevice(servletRequest, deviceId, trustedDeviceToken);
    ResponseEntity.HeadersBuilder<?> result =
        ResponseEntity.noContent().cacheControl(CacheControl.noStore());
    trustedDeviceCookie.ifPresent(value -> result.header(HttpHeaders.SET_COOKIE, value));
    ResponseEntity<Void> response = result.build();
    log.info(REQUEST_SUCCESS, USER, DELETE_TRUSTED_DEVICE_ACTION);
    return response;
  }

  @PatchMapping(UserApiConstants.ME_PATH)
  public ResponseEntity<UserResponse> updateUser(
      @RequestBody UserUpdateRequest request, HttpServletRequest servletRequest) {
    log.info(REQUEST_START, USER, UPDATE_ACTION);
    UserResponse response =
        userMapper.toUserResponse(
            userService.updateUser(servletRequest, userMapper.toUserUpdateRequestDto(request)));
    log.info(REQUEST_SUCCESS, USER, UPDATE_ACTION);
    return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(response);
  }

  @PatchMapping(UserApiConstants.PASSWORD_PATH)
  public ResponseEntity<Void> updatePassword(
      @RequestBody UserPasswordUpdateRequest request, HttpServletRequest servletRequest) {
    log.info(REQUEST_START, USER, UPDATE_PASSWORD_ACTION);
    userService.updatePassword(servletRequest, userMapper.toUserPasswordUpdateRequestDto(request));
    log.info(REQUEST_SUCCESS, USER, UPDATE_PASSWORD_ACTION);
    return ResponseEntity.noContent()
        .cacheControl(CacheControl.noStore())
        .header(HttpHeaders.SET_COOKIE, sessionCookieHelper.expiredSessionCookie())
        .build();
  }

  @DeleteMapping(UserApiConstants.ME_PATH)
  public ResponseEntity<Void> deleteUser(HttpServletRequest servletRequest) {
    log.info(REQUEST_START, USER, DELETE_ACTION);
    userService.deleteUser(servletRequest);
    log.info(REQUEST_SUCCESS, USER, DELETE_ACTION);
    return ResponseEntity.noContent()
        .cacheControl(CacheControl.noStore())
        .header(HttpHeaders.SET_COOKIE, sessionCookieHelper.expiredSessionCookie())
        .build();
  }
}
