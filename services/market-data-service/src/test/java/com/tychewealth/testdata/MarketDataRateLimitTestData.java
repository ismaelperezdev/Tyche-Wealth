package com.tychewealth.testdata;

import static com.tychewealth.constants.ApiConstants.EXCHANGE_RATES_RETRIEVE_URL;
import static com.tychewealth.constants.ApiConstants.LATEST_PRICES_URL;
import static com.tychewealth.constants.ApiConstants.PRICE_HISTORY_URL;
import static com.tychewealth.constants.ApiConstants.SAMPLED_PRICE_HISTORY_URL;
import static com.tychewealth.constants.TestConstants.TEST_SYMBOL;

import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.params.provider.Arguments;

public final class MarketDataRateLimitTestData {

  private static final String FROM = "2026-01-01T00:00:00Z";
  private static final String TO = "2026-01-02T00:00:00Z";

  private MarketDataRateLimitTestData() {}

  public static Stream<Arguments> rateLimitedEndpoints() {
    return Stream.of(
        Arguments.of(
            new MarketDataRateLimitScenario(
                "latest prices", LATEST_PRICES_URL, Map.of("symbol.in", TEST_SYMBOL))),
        Arguments.of(
            new MarketDataRateLimitScenario(
                "checkpoints", PRICE_HISTORY_URL, Map.of("symbol.in", TEST_SYMBOL))),
        Arguments.of(
            new MarketDataRateLimitScenario(
                "sampled history",
                SAMPLED_PRICE_HISTORY_URL,
                Map.of("symbol.in", TEST_SYMBOL, "capturedAt.gte", FROM, "capturedAt.lte", TO))),
        Arguments.of(
            new MarketDataRateLimitScenario(
                "exchange rates",
                EXCHANGE_RATES_RETRIEVE_URL,
                Map.of("baseCurrency", "EUR", "quoteCurrency", "USD"))));
  }
}
