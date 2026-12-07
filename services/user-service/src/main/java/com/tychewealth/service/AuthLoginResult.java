package com.tychewealth.service;

import com.tychewealth.dto.auth.LoginResponseDto;
import java.util.Optional;
import org.springframework.http.ResponseCookie;

public record AuthLoginResult(
    LoginResponseDto response, Optional<ResponseCookie> trustedDeviceCookie) {}
