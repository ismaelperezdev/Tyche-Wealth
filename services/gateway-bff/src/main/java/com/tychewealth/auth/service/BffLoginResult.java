package com.tychewealth.auth.service;

import com.tychewealth.userclient.dto.auth.response.LoginResponseDto;
import java.util.Optional;

public record BffLoginResult(LoginResponseDto response, Optional<String> trustedDeviceCookie) {}
