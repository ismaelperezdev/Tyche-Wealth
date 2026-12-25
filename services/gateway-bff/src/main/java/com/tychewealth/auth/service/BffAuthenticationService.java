package com.tychewealth.auth.service;

import com.tychewealth.userclient.dto.auth.request.ForgotPasswordRequestDto;
import com.tychewealth.userclient.dto.auth.request.LoginRequestDto;
import com.tychewealth.userclient.dto.auth.request.RegisterRequestDto;
import com.tychewealth.userclient.dto.auth.request.ResendVerificationEmailRequestDto;
import com.tychewealth.userclient.dto.auth.request.ResetPasswordRequestDto;
import com.tychewealth.userclient.dto.auth.request.VerificationTokenRequestDto;
import com.tychewealth.userclient.dto.user.response.UserResponseDto;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Optional;

public interface BffAuthenticationService {
  BffLoginResult login(
      LoginRequestDto request,
      String trustedDeviceToken,
      HttpServletRequest servletRequest,
      HttpServletResponse servletResponse);

  UserResponseDto register(RegisterRequestDto request);

  Optional<String> verifyRegistration(VerificationTokenRequestDto request);

  Optional<String> verifyLoginDevice(
      VerificationTokenRequestDto request, String trustedDeviceToken);

  void forgotPassword(ForgotPasswordRequestDto request);

  void resetPassword(ResetPasswordRequestDto request);

  void resendVerificationEmail(ResendVerificationEmailRequestDto request);

  void refresh(HttpServletRequest servletRequest);

  void logout(HttpServletRequest servletRequest);
}
