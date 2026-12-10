package com.tychewealth.portfolioclient.dto.portfolio.response;

import java.time.LocalDate;

public record PortfolioValuationExchangeRateDto(
    String baseCurrency, String quoteCurrency, LocalDate effectiveDate) {}
