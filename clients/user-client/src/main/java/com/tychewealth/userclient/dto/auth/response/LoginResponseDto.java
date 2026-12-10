package com.tychewealth.userclient.dto.auth.response;

import com.tychewealth.userclient.dto.user.response.UserResponseDto;

public record LoginResponseDto(
    String tokenType,
    String accessToken,
    String refreshToken,
    long expiresIn,
    UserResponseDto user) {}
