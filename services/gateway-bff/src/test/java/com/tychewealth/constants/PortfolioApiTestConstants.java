package com.tychewealth.constants;

import java.time.Instant;
import java.time.LocalDateTime;

public final class PortfolioApiTestConstants {
  public static final Long TEST_PORTFOLIO_ID = 17L;
  public static final String TEST_PORTFOLIO_NAME = "Long term";
  public static final String TEST_PORTFOLIO_UPDATED_NAME = "Updated";
  public static final String TEST_PORTFOLIO_BASE_CURRENCY = "USD";
  public static final String TEST_PORTFOLIO_TOTAL_COUNT = "8";
  public static final String TEST_PORTFOLIO_PAGE = "1";
  public static final String TEST_PORTFOLIO_LIMIT = "5";
  public static final String TEST_PORTFOLIO_HAS_NEXT = "true";
  public static final Instant TEST_PORTFOLIO_VALUATION_FROM = Instant.parse("2026-01-01T00:00:00Z");
  public static final Instant TEST_PORTFOLIO_VALUATION_TO = Instant.parse("2026-02-01T00:00:00Z");
  public static final LocalDateTime TEST_PORTFOLIO_CREATED_AT = LocalDateTime.of(2026, 1, 1, 0, 0);
  public static final LocalDateTime TEST_PORTFOLIO_UPDATED_AT = LocalDateTime.of(2026, 1, 2, 0, 0);

  private PortfolioApiTestConstants() {}
}
