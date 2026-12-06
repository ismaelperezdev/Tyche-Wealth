package com.tychewealth.controller;

import static com.tychewealth.constants.ApiConstants.REQUEST_CONSUMES;
import static com.tychewealth.constants.ApiConstants.REQUEST_PRODUCES;
import static com.tychewealth.constants.ApiConstants.USER_BASE_URL;
import static com.tychewealth.constants.ApiConstants.USER_ME_TRUSTED_DEVICES_PATH;
import static com.tychewealth.constants.ApiConstants.USER_ME_TRUSTED_DEVICE_PATH;
import static com.tychewealth.constants.AuthConstants.AUTHORIZATION_HEADER;

import com.tychewealth.dto.user.TrustedDeviceResponseDto;
import com.tychewealth.dto.user.UserResponseDto;
import com.tychewealth.dto.user.request.UserPasswordUpdateRequestDto;
import com.tychewealth.dto.user.request.UserUpdateRequestDto;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * HTTP contract for authenticated user-account operations.
 *
 * <p>Defines the endpoints for retrieving, updating, and deleting the current user, as well as
 * changing the account password. The authenticated principal and authorization header are declared
 * at the contract boundary because they are required by the service layer for identity and
 * token-revocation handling.
 */
@RequestMapping(value = USER_BASE_URL)
@Tag(name = "User")
public interface UserApi {

  @GetMapping(value = "/me")
  ResponseEntity<UserResponseDto> retrieve(@AuthenticationPrincipal Long userId);

  @GetMapping(value = USER_ME_TRUSTED_DEVICES_PATH)
  ResponseEntity<List<TrustedDeviceResponseDto>> retrieveTrustedDevices(
      @AuthenticationPrincipal Long userId);

  @DeleteMapping(value = USER_ME_TRUSTED_DEVICE_PATH)
  ResponseEntity<Void> deleteTrustedDevice(
      @AuthenticationPrincipal Long userId, @PathVariable Long deviceId);

  @PatchMapping(value = "/me", consumes = REQUEST_CONSUMES, produces = REQUEST_PRODUCES)
  ResponseEntity<UserResponseDto> update(
      @AuthenticationPrincipal Long userId, @Valid @RequestBody UserUpdateRequestDto updateRequest);

  @PatchMapping(value = "/me/password", consumes = REQUEST_CONSUMES)
  ResponseEntity<Void> updatePassword(
      @AuthenticationPrincipal Long userId,
      @RequestHeader(value = AUTHORIZATION_HEADER, required = false) String authorizationHeader,
      @Valid @RequestBody UserPasswordUpdateRequestDto updatePasswordRequest);

  @DeleteMapping(value = "/me")
  ResponseEntity<Void> delete(
      @AuthenticationPrincipal Long userId,
      @RequestHeader(value = AUTHORIZATION_HEADER, required = false) String authorizationHeader);
}
