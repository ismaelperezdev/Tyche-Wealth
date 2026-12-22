package com.tychewealth.portfolio.dto;

import java.time.LocalDate;

public record PortfolioValuationExchangeRate(
    String baseCurrency, String quoteCurrency, LocalDate effectiveDate) {}
