package com.tychewealth.portfolioclient.dto.portfolio.response;

import java.util.List;

public record PortfolioValuationResponseDto(
    String baseCurrency,
    List<PortfolioValuationPointDto> points,
    List<PortfolioValuationExchangeRateDto> fxRates) {}
