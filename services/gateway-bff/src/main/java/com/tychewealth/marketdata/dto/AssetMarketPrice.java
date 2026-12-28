package com.tychewealth.marketdata.dto;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import java.math.BigDecimal;
import java.time.Instant;

public record AssetMarketPrice(
    Long assetId,
    Long portfolioId,
    String symbol,
    @JsonSerialize(using = ToStringSerializer.class) BigDecimal quantity,
    @JsonSerialize(using = ToStringSerializer.class) BigDecimal averagePrice,
    BigDecimal marketPrice,
    Instant capturedAt) {}
