package com.tychewealth.portfolioclient.dto.portfolio.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PortfolioResponseDto(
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
