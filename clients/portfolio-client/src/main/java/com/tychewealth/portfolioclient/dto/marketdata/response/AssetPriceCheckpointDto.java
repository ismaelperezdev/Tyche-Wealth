package com.tychewealth.portfolioclient.dto.marketdata.response;

import java.math.BigDecimal;
import java.time.Instant;

public record AssetPriceCheckpointDto(
    Long assetId,
    Long portfolioId,
    String symbol,
    BigDecimal price,
    Instant capturedAt,
    Instant bucketStart) {}
