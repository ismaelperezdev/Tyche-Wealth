package com.tychewealth.asset.dto;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AssetResponse(
    Long id,
    String currency,
    String name,
    String symbol,
    String assetType,
    @JsonSerialize(using = ToStringSerializer.class) BigDecimal quantity,
    @JsonSerialize(using = ToStringSerializer.class) BigDecimal averagePrice,
    LocalDateTime createdAt,
    LocalDateTime updatedAt) {}
