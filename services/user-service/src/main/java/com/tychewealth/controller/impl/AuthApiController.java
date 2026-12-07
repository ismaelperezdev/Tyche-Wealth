package com.tychewealth.controller.impl;

import static com.tychewealth.constants.AuthConstants.AUTHORIZATION_HEADER;
import static com.tychewealth.constants.LogConstants.*;
import static com.tychewealth.constants.SecurityConstants.CACHE_CONTROL_NO_STORE_HEADER_VALUE;
import static com.tychewealth.constants.SecurityConstants.PRAGMA_NO_CACHE_HEADER_VALUE;
import static com.tychewealth.utils.LogContextFactory.mask;
import static org.springframework.http.HttpHeaders.CACHE_CONTROL;
import static org.springframework.http.HttpHeaders.PRAGMA;
import static org.springframework.http.HttpHeaders.SET_COOKIE;
import static org.springframework.http.ResponseEntity.status;

import com.tychewealth.controller.AuthApi;
import com.tychewealth.dto.auth.LoginResponseDto;
import com.tychewealth.dto.auth.RefreshTokenResponseDto;
import com.tychewealth.dto.auth.request.ForgotPasswordRequestDto;
import com.tychewealth.dto.auth.request.LoginRequestDto;
import com.tychewealth.dto.auth.request.RefreshTokenRequestDto;
import com.tychewealth.dto.auth.request.RegisterRequestDto;
import com.tychewealth.dto.auth.request.ResendVerificationEmailRequestDto;
import com.tychewealth.dto.auth.request.ResetPasswordRequestDto;
import com.tychewealth.dto.auth.request.VerificationTokenRequestDto;
import com.tychewealth.dto.user.UserResponseDto;
import com.tychewealth.service.AuthLoginResult;
import com.tychewealth.service.AuthService;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST adapter for the authentication endpoints declared by {@link AuthApi}.
 *
 * <p>Delegates authentication workflows to {@link AuthService}, translates their results into HTTP
 * responses, and applies security-related response headers to token and verification flows. The
 * controller also logs request boundaries using masked identity data where applicable, while
 * leaving authentication and token lifecycle decisions to the application service.
 */
@Slf4j
@RestController
@AllArgsConstructor
public class AuthApiController implements AuthApi {

  private final AuthService authService;

  @Override
  public ResponseEntity<Void> verifyRegistration(
      @Valid @RequestBody VerificationTokenRequestDto requestDto) {
    log.info(REQUEST_START, AUTH, VERIFY_REGISTRATION_ACTION);

    var trustedDeviceCookie = authService.verifyEmail(requestDto.token());
    return ResponseEntity.noContent()
        .header(CACHE_CONTROL, CACHE_CONTROL_NO_STORE_HEADER_VALUE)
        .header(PRAGMA, PRAGMA_NO_CACHE_HEADER_VALUE)
        .header(SET_COOKIE, trustedDeviceCookie.toString())
        .build();
  }

  @Override
  public ResponseEntity<Void> verifyLoginDevice(
      @Valid @RequestBody VerificationTokenRequestDto requestDto) {
    log.info(REQUEST_START, AUTH, VERIFY_LOGIN_DEVICE_ACTION);

    var trustedDeviceCookie = authService.verifyLoginDevice(requestDto.token());
    return ResponseEntity.noContent()
        .header(CACHE_CONTROL, CACHE_CONTROL_NO_STORE_HEADER_VALUE)
        .header(PRAGMA, PRAGMA_NO_CACHE_HEADER_VALUE)
        .header(SET_COOKIE, trustedDeviceCookie.toString())
        .build();
  }

  @Override
  public ResponseEntity<Void> forgotPassword(ForgotPasswordRequestDto requestDto) {
    log.info(REQUEST_START, AUTH, FORGOT_PASSWORD_ACTION);

    authService.forgotPassword(requestDto);
    return ResponseEntity.noContent()
        .header(CACHE_CONTROL, CACHE_CONTROL_NO_STORE_HEADER_VALUE)
        .header(PRAGMA, PRAGMA_NO_CACHE_HEADER_VALUE)
        .build();
  }

  @Override
  public ResponseEntity<Void> resetPassword(ResetPasswordRequestDto requestDto) {
    log.info(REQUEST_START, AUTH, RESET_PASSWORD_ACTION);
    authService.resetPassword(requestDto);
    return ResponseEntity.noContent()
        .header(CACHE_CONTROL, CACHE_CONTROL_NO_STORE_HEADER_VALUE)
        .header(PRAGMA, PRAGMA_NO_CACHE_HEADER_VALUE)
        .build();
  }

  @Override
  public ResponseEntity<UserResponseDto> register(@Valid @RequestBody RegisterRequestDto register) {
    log.info(
        REQUEST_START + REGISTER_REQUEST_FIELDS,
        AUTH,
        REGISTER_ACTION,
        mask(register.getUsername()),
        mask(register.getEmail()));

    UserResponseDto response = authService.register(register);
    return withNoStoreHeaders(status(HttpStatus.CREATED)).body(response);
  }

  @Override
  public ResponseEntity<LoginResponseDto> login(@Valid @RequestBody LoginRequestDto login) {
    log.info(REQUEST_START + LOGIN_REQUEST_FIELDS, AUTH, LOGIN_ACTION, mask(login.getEmail()));

    AuthLoginResult loginResult = authService.login(login);
    ResponseEntity.BodyBuilder response = withNoStoreHeaders(status(HttpStatus.OK));
    loginResult
        .trustedDeviceCookie()
        .ifPresent(cookie -> response.header(SET_COOKIE, cookie.toString()));
    return response.body(loginResult.response());
  }

  @Override
  public ResponseEntity<Void> resendVerificationEmail(
      @Valid @RequestBody ResendVerificationEmailRequestDto resendVerificationEmailRequestDto) {
    log.info(
        REQUEST_START,
        AUTH,
        VERIFY_REGISTRATION_ACTION,
        mask(resendVerificationEmailRequestDto.getEmail()));

    authService.resendVerificationEmail(resendVerificationEmailRequestDto);
    return ResponseEntity.noContent()
        .header(CACHE_CONTROL, CACHE_CONTROL_NO_STORE_HEADER_VALUE)
        .header(PRAGMA, PRAGMA_NO_CACHE_HEADER_VALUE)
        .build();
  }

  @Override
  public ResponseEntity<RefreshTokenResponseDto> refresh(
      @Valid @RequestBody RefreshTokenRequestDto refreshTokenRequestDto) {
    log.info(REQUEST_START, AUTH, REFRESH_TOKEN_ACTION);

    RefreshTokenResponseDto response = authService.refresh(refreshTokenRequestDto);
    return withNoStoreHeaders(status(HttpStatus.OK)).body(response);
  }

  @Override
  public ResponseEntity<Void> logout(
      @RequestHeader(value = AUTHORIZATION_HEADER, required = false) String authorizationHeader,
      @Valid @RequestBody RefreshTokenRequestDto refreshTokenRequestDto) {
    log.info(REQUEST_START, AUTH, LOGOUT_ACTION);

    authService.logout(authorizationHeader, refreshTokenRequestDto);
    return ResponseEntity.noContent()
        .header(CACHE_CONTROL, CACHE_CONTROL_NO_STORE_HEADER_VALUE)
        .header(PRAGMA, PRAGMA_NO_CACHE_HEADER_VALUE)
        .build();
  }

  private ResponseEntity.BodyBuilder withNoStoreHeaders(ResponseEntity.BodyBuilder builder) {
    return builder
        .header(CACHE_CONTROL, CACHE_CONTROL_NO_STORE_HEADER_VALUE)
        .header(PRAGMA, PRAGMA_NO_CACHE_HEADER_VALUE);
  }
}
