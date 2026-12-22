package com.tychewealth.portfolio.dto;

import java.math.BigDecimal;

public record PortfolioUpdateRequest(
    String name,
    String description,
    String baseCurrency,
    String riskProfile,
    String investmentHorizon,
    String strategyType,
    BigDecimal maxRisk) {}
