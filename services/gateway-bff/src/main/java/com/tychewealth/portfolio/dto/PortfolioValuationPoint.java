package com.tychewealth.portfolio.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record PortfolioValuationPoint(
    Instant timestamp,
    BigDecimal unrealizedProfitLoss,
    BigDecimal acquisitionCost,
    List<PortfolioValuationPriceObservation> priceObservations) {}
