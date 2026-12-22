package com.tychewealth.portfolio.dto;

import java.util.List;

public record PortfolioValuationResponse(
    String baseCurrency,
    List<PortfolioValuationPoint> points,
    List<PortfolioValuationExchangeRate> fxRates) {}
