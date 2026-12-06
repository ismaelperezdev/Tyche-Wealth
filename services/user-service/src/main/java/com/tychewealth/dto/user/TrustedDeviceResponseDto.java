package com.tychewealth.dto.user;

import java.time.Instant;

/** Public metadata for a trusted device; never contains its authentication token or hash. */
public record TrustedDeviceResponseDto(
    Long id, Instant createdAt, Instant lastUsedAt, Instant expiresAt) {}
