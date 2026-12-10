package com.tychewealth.portfolioclient.dto.asset.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AssetResponseDto(
    Long id,
    String currency,
    String name,
    String symbol,
    String assetType,
    BigDecimal quantity,
    BigDecimal averagePrice,
    LocalDateTime createdAt,
    LocalDateTime updatedAt) {}
