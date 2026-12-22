package com.tychewealth.portfolio.controller;

public final class PortfolioApiConstants {
  public static final String PORTFOLIO_PATH = "/api/portfolio";
  public static final String ME_PATH = PORTFOLIO_PATH + "/me";
  public static final String PORTFOLIO_PATH_VARIABLE = ME_PATH + "/{portfolioId}";
  public static final String VALUATION_PATH = PORTFOLIO_PATH_VARIABLE + "/valuation";
  public static final String PAGE_PARAM = "page";
  public static final String LIMIT_PARAM = "limit";

  private PortfolioApiConstants() {}
}
