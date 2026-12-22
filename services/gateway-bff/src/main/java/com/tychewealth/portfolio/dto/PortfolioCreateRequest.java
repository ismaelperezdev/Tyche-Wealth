package com.tychewealth.portfolio.dto;

import java.math.BigDecimal;

public record PortfolioCreateRequest(
    String name,
    String description,
    String baseCurrency,
    String riskProfile,
    String investmentHorizon,
    String strategyType,
    BigDecimal maxRisk) {}
