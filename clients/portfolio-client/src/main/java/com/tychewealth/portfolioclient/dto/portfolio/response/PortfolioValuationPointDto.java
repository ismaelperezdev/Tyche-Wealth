package com.tychewealth.portfolioclient.dto.portfolio.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record PortfolioValuationPointDto(
    Instant timestamp,
    BigDecimal unrealizedProfitLoss,
    BigDecimal acquisitionCost,
    List<PortfolioValuationPriceObservationDto> priceObservations) {}
