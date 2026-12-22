package com.tychewealth.user.dto;

import java.time.Instant;

public record TrustedDeviceResponse(
    Long id, Instant createdAt, Instant lastUsedAt, Instant expiresAt) {}
