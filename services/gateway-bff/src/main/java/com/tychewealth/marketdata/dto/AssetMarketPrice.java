package com.tychewealth.marketdata.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record AssetMarketPrice(
    Long assetId,
    Long portfolioId,
    String symbol,
    BigDecimal quantity,
    BigDecimal averagePrice,
    BigDecimal marketPrice,
    Instant capturedAt) {}
