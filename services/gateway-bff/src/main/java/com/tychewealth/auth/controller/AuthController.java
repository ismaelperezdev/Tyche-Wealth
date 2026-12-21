package com.tychewealth.auth.controller;

import com.tychewealth.auth.dto.ForgotPasswordRequest;
import com.tychewealth.auth.dto.LoginRequest;
import com.tychewealth.auth.dto.LoginResponse;
import com.tychewealth.auth.dto.RegisterRequest;
import com.tychewealth.auth.dto.ResendVerificationEmailRequest;
import com.tychewealth.auth.dto.ResetPasswordRequest;
import com.tychewealth.auth.dto.VerificationTokenRequest;
import com.tychewealth.auth.mapper.AuthMapper;
import com.tychewealth.auth.service.BffAuthenticationService;
import com.tychewealth.userclient.dto.user.response.UserResponseDto;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthController {
  private final BffAuthenticationService authenticationService;
  private final AuthMapper authMapper;
  private final boolean secureSessionCookie;

  public AuthController(
      BffAuthenticationService authenticationService,
      AuthMapper authMapper,
      @Value("${server.servlet.session.cookie.secure:true}") boolean secureSessionCookie) {
    this.authenticationService = Objects.requireNonNull(authenticationService);
    this.authMapper = Objects.requireNonNull(authMapper);
    this.secureSessionCookie = secureSessionCookie;
  }

  @PostMapping(AuthApiConstants.LOGIN_PATH)
  public ResponseEntity<LoginResponse> login(
      @RequestBody LoginRequest request,
      HttpServletRequest servletRequest,
      HttpServletResponse servletResponse) {
    ResponseEntity<com.tychewealth.userclient.dto.auth.response.LoginResponseDto> response =
        authenticationService.login(
            authMapper.toLoginRequestDto(request),
            trustedDeviceToken(servletRequest.getHeader(HttpHeaders.COOKIE)),
            servletRequest,
            servletResponse);
    var body = Objects.requireNonNull(response.getBody());
    return ResponseEntity.status(response.getStatusCode())
        .headers(response.getHeaders())
        .body(authMapper.toLoginResponse(body));
  }

  @PostMapping(AuthApiConstants.REGISTER_PATH)
  public ResponseEntity<UserResponseDto> register(@RequestBody RegisterRequest request) {
    return authenticationService.register(authMapper.toRegisterRequestDto(request));
  }

  @PostMapping(AuthApiConstants.VERIFY_REGISTRATION_PATH)
  public ResponseEntity<Void> verifyRegistration(@RequestBody VerificationTokenRequest request) {
    return authenticationService.verifyRegistration(
        authMapper.toVerificationTokenRequestDto(request));
  }

  @PostMapping(AuthApiConstants.VERIFY_LOGIN_DEVICE_PATH)
  public ResponseEntity<Void> verifyLoginDevice(
      @RequestBody VerificationTokenRequest request, HttpServletRequest servletRequest) {
    return authenticationService.verifyLoginDevice(
        authMapper.toVerificationTokenRequestDto(request),
        trustedDeviceToken(servletRequest.getHeader(HttpHeaders.COOKIE)));
  }

  @PostMapping(AuthApiConstants.FORGOT_PASSWORD_PATH)
  public ResponseEntity<Void> forgotPassword(@RequestBody ForgotPasswordRequest request) {
    return authenticationService.forgotPassword(authMapper.toForgotPasswordRequestDto(request));
  }

  @PostMapping(AuthApiConstants.RESET_PASSWORD_PATH)
  public ResponseEntity<Void> resetPassword(@RequestBody ResetPasswordRequest request) {
    return authenticationService.resetPassword(authMapper.toResetPasswordRequestDto(request));
  }

  @PostMapping(AuthApiConstants.RESEND_VERIFICATION_PATH)
  public ResponseEntity<Void> resendVerification(
      @RequestBody ResendVerificationEmailRequest request) {
    return authenticationService.resendVerificationEmail(
        authMapper.toResendVerificationEmailRequestDto(request));
  }

  @PostMapping(AuthApiConstants.REFRESH_PATH)
  public ResponseEntity<Void> refresh(HttpServletRequest servletRequest) {
    return authenticationService.refresh(servletRequest);
  }

  @PostMapping(AuthApiConstants.LOGOUT_PATH)
  public ResponseEntity<Void> logout(HttpServletRequest servletRequest) {
    ResponseCookie expiredSessionCookie =
        ResponseCookie.from(AuthApiConstants.SESSION_COOKIE, "")
            .httpOnly(true)
            .secure(secureSessionCookie)
            .sameSite("Lax")
            .path("/")
            .maxAge(Duration.ZERO)
            .build();
    return ResponseEntity.noContent()
        .headers(authenticationService.logout(servletRequest).getHeaders())
        .header(HttpHeaders.SET_COOKIE, expiredSessionCookie.toString())
        .build();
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
