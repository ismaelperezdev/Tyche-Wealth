package com.tychewealth.marketdata.controller;

public final class PortfolioMarketDataApiConstants {
  public static final String PORTFOLIO_MARKET_DATA_PATH = "/api/portfolio/market-data";
  public static final String LATEST_PRICES_PATH = PORTFOLIO_MARKET_DATA_PATH + "/latest";
  public static final String PRICE_HISTORY_PATH = PORTFOLIO_MARKET_DATA_PATH + "/history";
  public static final String PORTFOLIO_IDS_PARAM = "portfolioIds";
  public static final String ASSET_IDS_PARAM = "assetIds";
  public static final String FROM_PARAM = "from";
  public static final String TO_PARAM = "to";

  private PortfolioMarketDataApiConstants() {}
}
