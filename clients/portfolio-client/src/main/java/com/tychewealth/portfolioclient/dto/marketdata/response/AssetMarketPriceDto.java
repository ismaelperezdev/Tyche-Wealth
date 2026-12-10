package com.tychewealth.portfolioclient.dto.marketdata.response;

import java.math.BigDecimal;
import java.time.Instant;

public record AssetMarketPriceDto(
    Long assetId,
    Long portfolioId,
    String symbol,
    BigDecimal quantity,
    BigDecimal averagePrice,
    BigDecimal marketPrice,
    Instant capturedAt) {}
