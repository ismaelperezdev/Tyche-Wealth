package com.tychewealth.portfolioclient.dto.portfolio.request;

import java.math.BigDecimal;

public record PortfolioCreateRequestDto(
    String name,
    String description,
    String baseCurrency,
    String riskProfile,
    String investmentHorizon,
    String strategyType,
    BigDecimal maxRisk) {}
