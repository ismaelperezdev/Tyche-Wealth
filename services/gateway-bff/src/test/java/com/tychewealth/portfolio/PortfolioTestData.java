package com.tychewealth.portfolio;

import static com.tychewealth.constants.PortfolioApiTestConstants.TEST_PORTFOLIO_BASE_CURRENCY;
import static com.tychewealth.constants.PortfolioApiTestConstants.TEST_PORTFOLIO_CREATED_AT;
import static com.tychewealth.constants.PortfolioApiTestConstants.TEST_PORTFOLIO_ID;
import static com.tychewealth.constants.PortfolioApiTestConstants.TEST_PORTFOLIO_NAME;
import static com.tychewealth.constants.PortfolioApiTestConstants.TEST_PORTFOLIO_UPDATED_AT;
import static com.tychewealth.constants.PortfolioApiTestConstants.TEST_PORTFOLIO_UPDATED_NAME;

import com.tychewealth.portfolio.dto.PortfolioCreateRequest;
import com.tychewealth.portfolio.dto.PortfolioResponse;
import com.tychewealth.portfolio.dto.PortfolioUpdateRequest;
import com.tychewealth.portfolio.dto.PortfolioValuationResponse;
import com.tychewealth.portfolioclient.dto.portfolio.request.PortfolioCreateRequestDto;
import com.tychewealth.portfolioclient.dto.portfolio.request.PortfolioUpdateRequestDto;
import com.tychewealth.portfolioclient.dto.portfolio.response.PortfolioResponseDto;
import com.tychewealth.portfolioclient.dto.portfolio.response.PortfolioValuationExchangeRateDto;
import com.tychewealth.portfolioclient.dto.portfolio.response.PortfolioValuationPointDto;
import com.tychewealth.portfolioclient.dto.portfolio.response.PortfolioValuationPriceObservationDto;
import com.tychewealth.portfolioclient.dto.portfolio.response.PortfolioValuationResponseDto;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class PortfolioTestData {

  private PortfolioTestData() {}

  public static PortfolioResponseDto portfolioResponseDto() {
    return new PortfolioResponseDto(
        TEST_PORTFOLIO_ID,
        TEST_PORTFOLIO_NAME,
        null,
        TEST_PORTFOLIO_BASE_CURRENCY,
        null,
        null,
        null,
        BigDecimal.ZERO,
        TEST_PORTFOLIO_CREATED_AT,
        TEST_PORTFOLIO_UPDATED_AT);
  }

  public static PortfolioResponse portfolioResponse() {
    return new PortfolioResponse(
        TEST_PORTFOLIO_ID,
        TEST_PORTFOLIO_NAME,
        null,
        TEST_PORTFOLIO_BASE_CURRENCY,
        null,
        null,
        null,
        BigDecimal.ZERO,
        TEST_PORTFOLIO_CREATED_AT,
        TEST_PORTFOLIO_UPDATED_AT);
  }

  public static PortfolioCreateRequestDto portfolioCreateRequestDto() {
    return new PortfolioCreateRequestDto(
        TEST_PORTFOLIO_NAME, null, TEST_PORTFOLIO_BASE_CURRENCY, null, null, null, null);
  }

  public static PortfolioCreateRequest portfolioCreateRequest() {
    return new PortfolioCreateRequest(
        TEST_PORTFOLIO_NAME, null, TEST_PORTFOLIO_BASE_CURRENCY, null, null, null, null);
  }

  public static PortfolioUpdateRequestDto portfolioUpdateRequestDto() {
    return new PortfolioUpdateRequestDto(
        TEST_PORTFOLIO_UPDATED_NAME, null, null, null, null, null, null);
  }

  public static PortfolioUpdateRequest portfolioUpdateRequest() {
    return new PortfolioUpdateRequest(
        TEST_PORTFOLIO_UPDATED_NAME, null, null, null, null, null, null);
  }

  public static PortfolioValuationResponseDto portfolioValuationResponseDto() {
    var observation =
        new PortfolioValuationPriceObservationDto(
            "AAPL", "market-data", TEST_PORTFOLIO_CREATED_AT.toInstant(java.time.ZoneOffset.UTC));
    var point =
        new PortfolioValuationPointDto(
            TEST_PORTFOLIO_CREATED_AT.toInstant(java.time.ZoneOffset.UTC),
            new BigDecimal("125.50"),
            new BigDecimal("1000.00"),
            List.of(observation));
    var exchangeRate =
        new PortfolioValuationExchangeRateDto(
            TEST_PORTFOLIO_BASE_CURRENCY, "EUR", LocalDate.of(2026, 1, 1));
    return new PortfolioValuationResponseDto(
        TEST_PORTFOLIO_BASE_CURRENCY, List.of(point), List.of(exchangeRate));
  }

  public static PortfolioValuationResponse portfolioValuationResponse() {
    return new PortfolioValuationResponse(TEST_PORTFOLIO_BASE_CURRENCY, List.of(), List.of());
  }
}
