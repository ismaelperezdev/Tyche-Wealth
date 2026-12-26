package com.tychewealth.asset.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AssetResponse(
    Long id,
    String currency,
    String name,
    String symbol,
    String assetType,
    BigDecimal quantity,
    BigDecimal averagePrice,
    LocalDateTime createdAt,
    LocalDateTime updatedAt) {}
