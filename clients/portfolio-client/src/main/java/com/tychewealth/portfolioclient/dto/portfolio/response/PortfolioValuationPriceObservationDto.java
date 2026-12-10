package com.tychewealth.portfolioclient.dto.portfolio.response;

import java.time.Instant;

public record PortfolioValuationPriceObservationDto(
    String symbol, String source, Instant capturedAt) {}
