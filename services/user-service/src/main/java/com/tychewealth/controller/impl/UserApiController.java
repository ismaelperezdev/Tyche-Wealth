package com.tychewealth.controller.impl;

import static com.tychewealth.constants.AuthConstants.AUTHORIZATION_HEADER;
import static com.tychewealth.constants.SecurityConstants.CACHE_CONTROL_NO_STORE_HEADER_VALUE;
import static com.tychewealth.constants.SecurityConstants.PRAGMA_NO_CACHE_HEADER_VALUE;
import static org.springframework.http.HttpHeaders.SET_COOKIE;

import com.tychewealth.constants.LogConstants;
import com.tychewealth.controller.UserApi;
import com.tychewealth.dto.user.TrustedDeviceResponseDto;
import com.tychewealth.dto.user.UserResponseDto;
import com.tychewealth.dto.user.request.UserPasswordUpdateRequestDto;
import com.tychewealth.dto.user.request.UserUpdateRequestDto;
import com.tychewealth.enums.UserMetricEnum;
import com.tychewealth.monitoring.UserMetrics;
import com.tychewealth.ratelimit.RateLimited;
import com.tychewealth.service.UserService;
import com.tychewealth.utils.LogContextFactory;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Optional;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST adapter for the authenticated user-account endpoints declared by {@link UserApi}.
 *
 * <p>Delegates account operations to {@link UserService}, records request and success metrics, and
 * produces the corresponding HTTP responses. Sensitive operations such as password changes and
 * account deletion preserve no-store response headers and pass the authorization header to the
 * service layer for token invalidation.
 */
@Slf4j
@RestController
@AllArgsConstructor
public class UserApiController implements UserApi {

  private final UserService userService;
  private final UserMetrics userMetrics;

  @Override
  @RateLimited("USER_RETRIEVE")
  public ResponseEntity<UserResponseDto> retrieve(@AuthenticationPrincipal Long userId) {
    userMetrics.incrementMetric(UserMetricEnum.RETRIEVE_REQUESTS);
    log.info(LogConstants.REQUEST_START, LogConstants.USER, LogConstants.RETRIEVE_ACTION);

    UserResponseDto response = userService.retrieve(userId);
    userMetrics.incrementMetric(UserMetricEnum.RETRIEVE_SUCCESS);

    log.info(
        LogConstants.REQUEST_SUCCESS + LogConstants.USER_ID,
        LogConstants.USER,
        LogConstants.RETRIEVE_ACTION,
        response.getId());

    return ResponseEntity.status(HttpStatus.OK).body(response);
  }

  @Override
  @RateLimited("USER_RETRIEVE_TRUSTED_DEVICES")
  public ResponseEntity<List<TrustedDeviceResponseDto>> retrieveTrustedDevices(
      @AuthenticationPrincipal Long userId) {
    log.info(
        LogConstants.REQUEST_START + LogConstants.USER_ID,
        LogConstants.USER,
        LogConstants.RETRIEVE_TRUSTED_DEVICES_ACTION,
        userId);

    List<TrustedDeviceResponseDto> response = userService.retrieveTrustedDevices(userId);

    log.info(
        LogConstants.REQUEST_SUCCESS + LogConstants.USER_ID,
        LogConstants.USER,
        LogConstants.RETRIEVE_TRUSTED_DEVICES_ACTION,
        userId);

    return ResponseEntity.ok(response);
  }

  @Override
  @RateLimited("USER_DELETE_TRUSTED_DEVICE")
  public ResponseEntity<Void> deleteTrustedDevice(
      @AuthenticationPrincipal Long userId, Long deviceId) {
    log.info(
        LogConstants.REQUEST_START + LogConstants.USER_ID,
        LogConstants.USER,
        LogConstants.DELETE_TRUSTED_DEVICE_ACTION,
        userId);

    Optional<ResponseCookie> revokedDeviceCookie =
        userService.deleteTrustedDevice(userId, deviceId);

    log.info(
        LogConstants.REQUEST_SUCCESS + LogConstants.USER_ID,
        LogConstants.USER,
        LogConstants.DELETE_TRUSTED_DEVICE_ACTION,
        userId);

    ResponseEntity.HeadersBuilder<?> response =
        ResponseEntity.noContent()
            .header(HttpHeaders.CACHE_CONTROL, CACHE_CONTROL_NO_STORE_HEADER_VALUE)
            .header(HttpHeaders.PRAGMA, PRAGMA_NO_CACHE_HEADER_VALUE);
    revokedDeviceCookie.ifPresent(cookie -> response.header(SET_COOKIE, cookie.toString()));
    return response.build();
  }

  @Override
  @RateLimited("USER_UPDATE")
  public ResponseEntity<UserResponseDto> update(
      @AuthenticationPrincipal Long userId,
      @Valid @RequestBody UserUpdateRequestDto updateRequest) {
    userMetrics.incrementMetric(UserMetricEnum.UPDATE_REQUESTS);
    log.info(
        LogConstants.REQUEST_START + LogConstants.UPDATE_REQUEST_FIELDS,
        LogConstants.USER,
        LogConstants.UPDATE_ACTION,
        LogContextFactory.mask(updateRequest.getUsername()));

    UserResponseDto response = userService.update(userId, updateRequest);
    userMetrics.incrementMetric(UserMetricEnum.UPDATE_SUCCESS);

    log.info(
        LogConstants.REQUEST_SUCCESS + LogConstants.USER_ID,
        LogConstants.USER,
        LogConstants.UPDATE_ACTION,
        response.getId());

    return ResponseEntity.status(HttpStatus.OK).body(response);
  }

  @Override
  @RateLimited("USER_UPDATE_PASSWORD")
  public ResponseEntity<Void> updatePassword(
      @AuthenticationPrincipal Long userId,
      @RequestHeader(value = AUTHORIZATION_HEADER, required = false) String authorizationHeader,
      @Valid @RequestBody UserPasswordUpdateRequestDto updatePasswordRequest) {
    userMetrics.incrementMetric(UserMetricEnum.UPDATE_PASSWORD_REQUESTS);
    log.info(LogConstants.REQUEST_START, LogConstants.USER, LogConstants.UPDATE_PASSWORD_ACTION);

    Long updatedUserId =
        userService.updatePassword(userId, authorizationHeader, updatePasswordRequest);
    userMetrics.incrementMetric(UserMetricEnum.UPDATE_PASSWORD_SUCCESS);

    log.info(
        LogConstants.REQUEST_SUCCESS + LogConstants.USER_ID,
        LogConstants.USER,
        LogConstants.UPDATE_PASSWORD_ACTION,
        updatedUserId);

    return ResponseEntity.status(HttpStatus.NO_CONTENT)
        .header(HttpHeaders.CACHE_CONTROL, CACHE_CONTROL_NO_STORE_HEADER_VALUE)
        .header(HttpHeaders.PRAGMA, PRAGMA_NO_CACHE_HEADER_VALUE)
        .build();
  }

  @Override
  @RateLimited("USER_DELETE")
  public ResponseEntity<Void> delete(
      @AuthenticationPrincipal Long userId,
      @RequestHeader(value = AUTHORIZATION_HEADER, required = false) String authorizationHeader) {
    userMetrics.incrementMetric(UserMetricEnum.DELETE_REQUESTS);
    log.info(LogConstants.REQUEST_START, LogConstants.USER, LogConstants.DELETE_ACTION);

    Long deletedUserId = userService.delete(userId, authorizationHeader);
    userMetrics.incrementMetric(UserMetricEnum.DELETE_SUCCESS);

    log.info(
        LogConstants.REQUEST_SUCCESS + LogConstants.USER_ID,
        LogConstants.USER,
        LogConstants.DELETE_ACTION,
        deletedUserId);

    return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
  }
}
