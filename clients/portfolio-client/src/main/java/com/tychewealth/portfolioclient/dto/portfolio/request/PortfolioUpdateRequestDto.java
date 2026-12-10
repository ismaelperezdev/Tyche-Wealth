package com.tychewealth.portfolioclient.dto.portfolio.request;

import java.math.BigDecimal;

public record PortfolioUpdateRequestDto(
    String name,
    String description,
    String baseCurrency,
    String riskProfile,
    String investmentHorizon,
    String strategyType,
    BigDecimal maxRisk) {}
