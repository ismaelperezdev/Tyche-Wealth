package com.tychewealth.marketdata.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record AssetPriceCheckpoint(
    Long assetId,
    Long portfolioId,
    String symbol,
    BigDecimal price,
    Instant capturedAt,
    Instant bucketStart) {}
