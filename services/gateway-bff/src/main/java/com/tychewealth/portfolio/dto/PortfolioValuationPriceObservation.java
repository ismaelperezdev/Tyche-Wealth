package com.tychewealth.portfolio.dto;

import java.time.Instant;

public record PortfolioValuationPriceObservation(
    String symbol, String source, Instant capturedAt) {}
