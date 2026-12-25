package com.tychewealth.auth.controller;

import com.tychewealth.auth.dto.ForgotPasswordRequest;
import com.tychewealth.auth.dto.LoginRequest;
import com.tychewealth.auth.dto.LoginResponse;
import com.tychewealth.auth.dto.RegisterRequest;
import com.tychewealth.auth.dto.ResendVerificationEmailRequest;
import com.tychewealth.auth.dto.ResetPasswordRequest;
import com.tychewealth.auth.dto.VerificationTokenRequest;
import com.tychewealth.userclient.dto.user.response.UserResponseDto;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

public interface AuthApi {
  @PostMapping(AuthApiConstants.LOGIN_PATH)
  ResponseEntity<LoginResponse> login(
      @RequestBody LoginRequest request,
      HttpServletRequest servletRequest,
      HttpServletResponse servletResponse);

  @PostMapping(AuthApiConstants.REGISTER_PATH)
  ResponseEntity<UserResponseDto> register(@RequestBody RegisterRequest request);

  @PostMapping(AuthApiConstants.VERIFY_REGISTRATION_PATH)
  ResponseEntity<Void> verifyRegistration(@RequestBody VerificationTokenRequest request);

  @PostMapping(AuthApiConstants.VERIFY_LOGIN_DEVICE_PATH)
  ResponseEntity<Void> verifyLoginDevice(
      @RequestBody VerificationTokenRequest request, HttpServletRequest servletRequest);

  @PostMapping(AuthApiConstants.FORGOT_PASSWORD_PATH)
  ResponseEntity<Void> forgotPassword(@RequestBody ForgotPasswordRequest request);

  @PostMapping(AuthApiConstants.RESET_PASSWORD_PATH)
  ResponseEntity<Void> resetPassword(@RequestBody ResetPasswordRequest request);

  @PostMapping(AuthApiConstants.RESEND_VERIFICATION_PATH)
  ResponseEntity<Void> resendVerification(@RequestBody ResendVerificationEmailRequest request);

  @PostMapping(AuthApiConstants.REFRESH_PATH)
  ResponseEntity<Void> refresh(HttpServletRequest servletRequest);

  @PostMapping(AuthApiConstants.LOGOUT_PATH)
  ResponseEntity<Void> logout(HttpServletRequest servletRequest);
}
