package com.tychewealth.userclient;

import com.tychewealth.userclient.dto.auth.request.ForgotPasswordRequestDto;
import com.tychewealth.userclient.dto.auth.request.LoginRequestDto;
import com.tychewealth.userclient.dto.auth.request.RefreshTokenRequestDto;
import com.tychewealth.userclient.dto.auth.request.RegisterRequestDto;
import com.tychewealth.userclient.dto.auth.request.ResendVerificationEmailRequestDto;
import com.tychewealth.userclient.dto.auth.request.ResetPasswordRequestDto;
import com.tychewealth.userclient.dto.auth.request.VerificationTokenRequestDto;
import com.tychewealth.userclient.dto.auth.response.LoginResponseDto;
import com.tychewealth.userclient.dto.auth.response.RefreshTokenResponseDto;
import com.tychewealth.userclient.dto.user.request.UserPasswordUpdateRequestDto;
import com.tychewealth.userclient.dto.user.request.UserUpdateRequestDto;
import com.tychewealth.userclient.dto.user.response.TrustedDeviceResponseDto;
import com.tychewealth.userclient.dto.user.response.UserResponseDto;
import java.util.List;
import java.util.Objects;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;

/** HTTP client for the public user-service account and authentication endpoints. */
public class UserClient {

  private static final String AUTH_PATH = "/tyche-wealth/user-service/v1/auth";
  private static final String USER_PATH = "/tyche-wealth/user-service/v1/user";
  private static final String VERIFY_REGISTRATION_PATH = AUTH_PATH + "/verify-registration";
  private static final String VERIFY_LOGIN_DEVICE_PATH = AUTH_PATH + "/verify-login-device";
  private static final String FORGOT_PASSWORD_PATH = AUTH_PATH + "/forgot-password";
  private static final String RESET_PASSWORD_PATH = AUTH_PATH + "/reset-password";
  private static final String REGISTER_PATH = AUTH_PATH + "/register";
  private static final String LOGIN_PATH = AUTH_PATH + "/login";
  private static final String RESEND_VERIFICATION_PATH = AUTH_PATH + "/resend-verification";
  private static final String REFRESH_PATH = AUTH_PATH + "/refresh";
  private static final String LOGOUT_PATH = AUTH_PATH + "/logout";
  private static final String ME_PATH = USER_PATH + "/me";
  private static final String TRUSTED_DEVICES_PATH = ME_PATH + "/trusted-devices";
  private static final String PASSWORD_PATH = ME_PATH + "/password";
  private static final String TRUSTED_DEVICE_COOKIE_NAME = "trusted_device";

  private final RestClient restClient;

  public UserClient(RestClient restClient) {
    this.restClient = Objects.requireNonNull(restClient, "restClient must not be null");
  }

  public ResponseEntity<Void> verifyRegistration(VerificationTokenRequestDto request) {
    return restClient
        .post()
        .uri(VERIFY_REGISTRATION_PATH)
        .body(request)
        .retrieve()
        .toBodilessEntity();
  }

  public ResponseEntity<Void> verifyLoginDevice(
      VerificationTokenRequestDto request, String trustedDeviceToken) {
    return restClient
        .post()
        .uri(VERIFY_LOGIN_DEVICE_PATH)
        .headers(headers -> addTrustedDeviceCookie(headers, trustedDeviceToken))
        .body(request)
        .retrieve()
        .toBodilessEntity();
  }

  public ResponseEntity<Void> forgotPassword(ForgotPasswordRequestDto request) {
    return restClient.post().uri(FORGOT_PASSWORD_PATH).body(request).retrieve().toBodilessEntity();
  }

  public ResponseEntity<Void> resetPassword(ResetPasswordRequestDto request) {
    return restClient.post().uri(RESET_PASSWORD_PATH).body(request).retrieve().toBodilessEntity();
  }

  public ResponseEntity<UserResponseDto> register(RegisterRequestDto request) {
    return restClient
        .post()
        .uri(REGISTER_PATH)
        .body(request)
        .retrieve()
        .toEntity(UserResponseDto.class);
  }

  /**
   * Authenticates credentials and optionally forwards the trusted-device token issued by a
   * verification flow.
   *
   * @param request login credentials
   * @param trustedDeviceToken value of the {@code trusted_device} cookie, or {@code null} when the
   *     current device has not yet been verified
   */
  public ResponseEntity<LoginResponseDto> login(
      LoginRequestDto request, String trustedDeviceToken) {
    return restClient
        .post()
        .uri(LOGIN_PATH)
        .headers(headers -> addTrustedDeviceCookie(headers, trustedDeviceToken))
        .body(request)
        .retrieve()
        .toEntity(LoginResponseDto.class);
  }

  public ResponseEntity<Void> resendVerificationEmail(ResendVerificationEmailRequestDto request) {
    return restClient
        .post()
        .uri(RESEND_VERIFICATION_PATH)
        .body(request)
        .retrieve()
        .toBodilessEntity();
  }

  public ResponseEntity<RefreshTokenResponseDto> refresh(RefreshTokenRequestDto request) {
    return restClient
        .post()
        .uri(REFRESH_PATH)
        .body(request)
        .retrieve()
        .toEntity(RefreshTokenResponseDto.class);
  }

  public ResponseEntity<Void> logout(String accessToken, RefreshTokenRequestDto request) {
    return restClient
        .post()
        .uri(LOGOUT_PATH)
        .headers(headers -> addBearerToken(headers, accessToken))
        .body(request)
        .retrieve()
        .toBodilessEntity();
  }

  public ResponseEntity<UserResponseDto> retrieveUser(String accessToken) {
    return restClient
        .get()
        .uri(ME_PATH)
        .headers(headers -> addBearerToken(headers, accessToken))
        .retrieve()
        .toEntity(UserResponseDto.class);
  }

  public ResponseEntity<List<TrustedDeviceResponseDto>> retrieveTrustedDevices(String accessToken) {
    return restClient
        .get()
        .uri(TRUSTED_DEVICES_PATH)
        .headers(headers -> addBearerToken(headers, accessToken))
        .retrieve()
        .toEntity(new ParameterizedTypeReference<>() {});
  }

  public ResponseEntity<Void> deleteTrustedDevice(
      String accessToken, Long deviceId, String trustedDeviceToken) {
    return restClient
        .delete()
        .uri(TRUSTED_DEVICES_PATH + "/{deviceId}", deviceId)
        .headers(
            headers -> {
              addBearerToken(headers, accessToken);
              addTrustedDeviceCookie(headers, trustedDeviceToken);
            })
        .retrieve()
        .toBodilessEntity();
  }

  public ResponseEntity<UserResponseDto> updateUser(
      String accessToken, UserUpdateRequestDto request) {
    return restClient
        .patch()
        .uri(ME_PATH)
        .headers(headers -> addBearerToken(headers, accessToken))
        .body(request)
        .retrieve()
        .toEntity(UserResponseDto.class);
  }

  public ResponseEntity<Void> updatePassword(
      String accessToken, UserPasswordUpdateRequestDto request) {
    return restClient
        .patch()
        .uri(PASSWORD_PATH)
        .headers(headers -> addBearerToken(headers, accessToken))
        .body(request)
        .retrieve()
        .toBodilessEntity();
  }

  public ResponseEntity<Void> deleteUser(String accessToken) {
    return restClient
        .delete()
        .uri(ME_PATH)
        .headers(headers -> addBearerToken(headers, accessToken))
        .retrieve()
        .toBodilessEntity();
  }

  private static void addBearerToken(HttpHeaders headers, String accessToken) {
    if (accessToken != null && !accessToken.isBlank()) {
      headers.setBearerAuth(accessToken);
    }
  }

  private static void addTrustedDeviceCookie(HttpHeaders headers, String trustedDeviceToken) {
    if (trustedDeviceToken != null && !trustedDeviceToken.isBlank()) {
      headers.set(HttpHeaders.COOKIE, TRUSTED_DEVICE_COOKIE_NAME + "=" + trustedDeviceToken);
    }
  }
}
