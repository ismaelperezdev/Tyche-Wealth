package com.tychewealth.auth.controller;

import static com.tychewealth.shared.logging.LogConstants.AUTH;
import static com.tychewealth.shared.logging.LogConstants.FORGOT_PASSWORD_ACTION;
import static com.tychewealth.shared.logging.LogConstants.LOGIN_ACTION;
import static com.tychewealth.shared.logging.LogConstants.LOGOUT_ACTION;
import static com.tychewealth.shared.logging.LogConstants.REFRESH_ACTION;
import static com.tychewealth.shared.logging.LogConstants.REGISTER_ACTION;
import static com.tychewealth.shared.logging.LogConstants.REQUEST_START;
import static com.tychewealth.shared.logging.LogConstants.REQUEST_SUCCESS;
import static com.tychewealth.shared.logging.LogConstants.RESEND_VERIFICATION_ACTION;
import static com.tychewealth.shared.logging.LogConstants.RESET_PASSWORD_ACTION;
import static com.tychewealth.shared.logging.LogConstants.VERIFY_LOGIN_DEVICE_ACTION;
import static com.tychewealth.shared.logging.LogConstants.VERIFY_REGISTRATION_ACTION;

import com.tychewealth.auth.dto.ForgotPasswordRequest;
import com.tychewealth.auth.dto.LoginRequest;
import com.tychewealth.auth.dto.LoginResponse;
import com.tychewealth.auth.dto.RegisterRequest;
import com.tychewealth.auth.dto.ResendVerificationEmailRequest;
import com.tychewealth.auth.dto.ResetPasswordRequest;
import com.tychewealth.auth.dto.VerificationTokenRequest;
import com.tychewealth.auth.mapper.AuthMapper;
import com.tychewealth.auth.service.BffAuthenticationService;
import com.tychewealth.auth.service.BffLoginResult;
import com.tychewealth.shared.session.BffSessionCookieHelper;
import com.tychewealth.userclient.dto.user.response.UserResponseDto;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Objects;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Slf4j
public class AuthController {
  private final BffAuthenticationService authenticationService;
  private final AuthMapper authMapper;
  private final BffSessionCookieHelper sessionCookieHelper;

  public AuthController(
      BffAuthenticationService authenticationService,
      AuthMapper authMapper,
      BffSessionCookieHelper sessionCookieHelper) {
    this.authenticationService = Objects.requireNonNull(authenticationService);
    this.authMapper = Objects.requireNonNull(authMapper);
    this.sessionCookieHelper = Objects.requireNonNull(sessionCookieHelper);
  }

  @PostMapping(AuthApiConstants.LOGIN_PATH)
  public ResponseEntity<LoginResponse> login(
      @RequestBody LoginRequest request,
      HttpServletRequest servletRequest,
      HttpServletResponse servletResponse) {
    log.info(REQUEST_START, AUTH, LOGIN_ACTION);
    BffLoginResult loginResult =
        authenticationService.login(
            authMapper.toLoginRequestDto(request),
            trustedDeviceToken(servletRequest.getHeader(HttpHeaders.COOKIE)),
            servletRequest,
            servletResponse);
    ResponseEntity.BodyBuilder result = ResponseEntity.ok().cacheControl(CacheControl.noStore());
    addTrustedDeviceCookie(result, loginResult.trustedDeviceCookie());
    ResponseEntity<LoginResponse> response =
        result.body(authMapper.toLoginResponse(loginResult.response()));
    log.info(REQUEST_SUCCESS, AUTH, LOGIN_ACTION);
    return response;
  }

  @PostMapping(AuthApiConstants.REGISTER_PATH)
  public ResponseEntity<UserResponseDto> register(@RequestBody RegisterRequest request) {
    log.info(REQUEST_START, AUTH, REGISTER_ACTION);
    UserResponseDto registeredUser =
        authenticationService.register(authMapper.toRegisterRequestDto(request));
    ResponseEntity<UserResponseDto> response =
        ResponseEntity.status(HttpStatus.CREATED)
            .cacheControl(CacheControl.noStore())
            .body(registeredUser);
    log.info(REQUEST_SUCCESS, AUTH, REGISTER_ACTION);
    return response;
  }

  @PostMapping(AuthApiConstants.VERIFY_REGISTRATION_PATH)
  public ResponseEntity<Void> verifyRegistration(@RequestBody VerificationTokenRequest request) {
    log.info(REQUEST_START, AUTH, VERIFY_REGISTRATION_ACTION);
    Optional<String> trustedDeviceCookie =
        authenticationService.verifyRegistration(authMapper.toVerificationTokenRequestDto(request));
    ResponseEntity<Void> response = noContentWithTrustedDeviceCookie(trustedDeviceCookie);
    log.info(REQUEST_SUCCESS, AUTH, VERIFY_REGISTRATION_ACTION);
    return response;
  }

  @PostMapping(AuthApiConstants.VERIFY_LOGIN_DEVICE_PATH)
  public ResponseEntity<Void> verifyLoginDevice(
      @RequestBody VerificationTokenRequest request, HttpServletRequest servletRequest) {
    log.info(REQUEST_START, AUTH, VERIFY_LOGIN_DEVICE_ACTION);
    Optional<String> trustedDeviceCookie =
        authenticationService.verifyLoginDevice(
            authMapper.toVerificationTokenRequestDto(request),
            trustedDeviceToken(servletRequest.getHeader(HttpHeaders.COOKIE)));
    ResponseEntity<Void> response = noContentWithTrustedDeviceCookie(trustedDeviceCookie);
    log.info(REQUEST_SUCCESS, AUTH, VERIFY_LOGIN_DEVICE_ACTION);
    return response;
  }

  @PostMapping(AuthApiConstants.FORGOT_PASSWORD_PATH)
  public ResponseEntity<Void> forgotPassword(@RequestBody ForgotPasswordRequest request) {
    log.info(REQUEST_START, AUTH, FORGOT_PASSWORD_ACTION);
    authenticationService.forgotPassword(authMapper.toForgotPasswordRequestDto(request));
    ResponseEntity<Void> response = noContent();
    log.info(REQUEST_SUCCESS, AUTH, FORGOT_PASSWORD_ACTION);
    return response;
  }

  @PostMapping(AuthApiConstants.RESET_PASSWORD_PATH)
  public ResponseEntity<Void> resetPassword(@RequestBody ResetPasswordRequest request) {
    log.info(REQUEST_START, AUTH, RESET_PASSWORD_ACTION);
    authenticationService.resetPassword(authMapper.toResetPasswordRequestDto(request));
    ResponseEntity<Void> response = noContent();
    log.info(REQUEST_SUCCESS, AUTH, RESET_PASSWORD_ACTION);
    return response;
  }

  @PostMapping(AuthApiConstants.RESEND_VERIFICATION_PATH)
  public ResponseEntity<Void> resendVerification(
      @RequestBody ResendVerificationEmailRequest request) {
    log.info(REQUEST_START, AUTH, RESEND_VERIFICATION_ACTION);
    authenticationService.resendVerificationEmail(
        authMapper.toResendVerificationEmailRequestDto(request));
    ResponseEntity<Void> response = noContent();
    log.info(REQUEST_SUCCESS, AUTH, RESEND_VERIFICATION_ACTION);
    return response;
  }

  @PostMapping(AuthApiConstants.REFRESH_PATH)
  public ResponseEntity<Void> refresh(HttpServletRequest servletRequest) {
    log.info(REQUEST_START, AUTH, REFRESH_ACTION);
    authenticationService.refresh(servletRequest);
    ResponseEntity<Void> response =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).build();
    log.info(REQUEST_SUCCESS, AUTH, REFRESH_ACTION);
    return response;
  }

  @PostMapping(AuthApiConstants.LOGOUT_PATH)
  public ResponseEntity<Void> logout(HttpServletRequest servletRequest) {
    log.info(REQUEST_START, AUTH, LOGOUT_ACTION);
    authenticationService.logout(servletRequest);
    ResponseEntity<Void> response =
        ResponseEntity.noContent()
            .cacheControl(CacheControl.noStore())
            .header(HttpHeaders.SET_COOKIE, sessionCookieHelper.expiredSessionCookie())
            .build();
    log.info(REQUEST_SUCCESS, AUTH, LOGOUT_ACTION);
    return response;
  }

  private ResponseEntity<Void> noContent() {
    return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
  }

  private ResponseEntity<Void> noContentWithTrustedDeviceCookie(Optional<String> setCookie) {
    ResponseEntity.HeadersBuilder<?> response =
        ResponseEntity.noContent().cacheControl(CacheControl.noStore());
    setCookie.ifPresent(value -> response.header(HttpHeaders.SET_COOKIE, value));
    return response.build();
  }

  private void addTrustedDeviceCookie(
      ResponseEntity.BodyBuilder response, Optional<String> setCookie) {
    setCookie.ifPresent(value -> response.header(HttpHeaders.SET_COOKIE, value));
  }

  private static String trustedDeviceToken(String cookieHeader) {
    if (cookieHeader == null) {
      return null;
    }
    for (String cookie : cookieHeader.split(";")) {
      String[] parts = cookie.trim().split("=", 2);
      if (parts.length == 2 && AuthApiConstants.TRUSTED_DEVICE_COOKIE.equals(parts[0])) {
        return parts[1];
      }
    }
    return null;
  }
}
