package com.tychewealth.portfolio.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PortfolioResponse(
    Long id,
    String name,
    String description,
    String baseCurrency,
    String riskProfile,
    String investmentHorizon,
    String strategyType,
    BigDecimal maxRisk,
    LocalDateTime createdAt,
    LocalDateTime updatedAt) {}
