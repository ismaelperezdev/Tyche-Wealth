package com.tychewealth.userclient.dto.auth.response;

public record RefreshTokenResponseDto(
    String tokenType, String accessToken, long expiresIn, String refreshToken) {}
