package com.tychewealth.userclient.dto.user.response;

import java.time.Instant;

public record TrustedDeviceResponseDto(
    Long id, Instant createdAt, Instant lastUsedAt, Instant expiresAt) {}
