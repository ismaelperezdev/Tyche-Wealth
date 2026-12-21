package com.tychewealth.auth.mapper;

import com.tychewealth.auth.dto.ForgotPasswordRequest;
import com.tychewealth.auth.dto.LoginRequest;
import com.tychewealth.auth.dto.LoginResponse;
import com.tychewealth.auth.dto.RegisterRequest;
import com.tychewealth.auth.dto.ResendVerificationEmailRequest;
import com.tychewealth.auth.dto.ResetPasswordRequest;
import com.tychewealth.auth.dto.VerificationTokenRequest;
import com.tychewealth.userclient.dto.auth.request.ForgotPasswordRequestDto;
import com.tychewealth.userclient.dto.auth.request.LoginRequestDto;
import com.tychewealth.userclient.dto.auth.request.RegisterRequestDto;
import com.tychewealth.userclient.dto.auth.request.ResendVerificationEmailRequestDto;
import com.tychewealth.userclient.dto.auth.request.ResetPasswordRequestDto;
import com.tychewealth.userclient.dto.auth.request.VerificationTokenRequestDto;
import com.tychewealth.userclient.dto.auth.response.LoginResponseDto;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface AuthMapper {
  LoginRequestDto toLoginRequestDto(LoginRequest request);

  RegisterRequestDto toRegisterRequestDto(RegisterRequest request);

  VerificationTokenRequestDto toVerificationTokenRequestDto(VerificationTokenRequest request);

  ForgotPasswordRequestDto toForgotPasswordRequestDto(ForgotPasswordRequest request);

  ResetPasswordRequestDto toResetPasswordRequestDto(ResetPasswordRequest request);

  ResendVerificationEmailRequestDto toResendVerificationEmailRequestDto(
      ResendVerificationEmailRequest request);

  LoginResponse toLoginResponse(LoginResponseDto response);
}
