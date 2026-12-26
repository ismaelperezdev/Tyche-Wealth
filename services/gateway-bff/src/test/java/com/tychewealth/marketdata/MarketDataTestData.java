package com.tychewealth.marketdata;

import com.tychewealth.marketdata.dto.AssetMarketPrice;
import com.tychewealth.marketdata.dto.AssetPriceCheckpoint;
import com.tychewealth.portfolioclient.dto.marketdata.response.AssetMarketPriceDto;
import com.tychewealth.portfolioclient.dto.marketdata.response.AssetPriceCheckpointDto;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class MarketDataTestData {
  public static final Long PORTFOLIO_ID = 17L;
  public static final Long ASSET_ID = 71L;
  public static final String SYMBOL = "AAPL";
  public static final Instant CAPTURED_AT = Instant.parse("2026-01-01T12:00:00Z");
  public static final Instant HISTORY_FROM = Instant.parse("2026-01-01T00:00:00Z");
  public static final Instant HISTORY_TO = Instant.parse("2026-01-31T23:59:59Z");

  private MarketDataTestData() {}

  public static AssetMarketPriceDto assetMarketPriceDto() {
    return new AssetMarketPriceDto(
        ASSET_ID,
        PORTFOLIO_ID,
        SYMBOL,
        new BigDecimal("2.50"),
        new BigDecimal("100.00"),
        new BigDecimal("125.50"),
        CAPTURED_AT);
  }

  public static AssetMarketPrice assetMarketPrice() {
    return new AssetMarketPrice(
        ASSET_ID,
        PORTFOLIO_ID,
        SYMBOL,
        new BigDecimal("2.50"),
        new BigDecimal("100.00"),
        new BigDecimal("125.50"),
        CAPTURED_AT);
  }

  public static AssetPriceCheckpointDto assetPriceCheckpointDto() {
    return new AssetPriceCheckpointDto(
        ASSET_ID, PORTFOLIO_ID, SYMBOL, new BigDecimal("125.50"), CAPTURED_AT, HISTORY_FROM);
  }

  public static AssetPriceCheckpoint assetPriceCheckpoint() {
    return new AssetPriceCheckpoint(
        ASSET_ID, PORTFOLIO_ID, SYMBOL, new BigDecimal("125.50"), CAPTURED_AT, HISTORY_FROM);
  }

  public static List<Long> portfolioIds() {
    return List.of(PORTFOLIO_ID);
  }

  public static List<Long> assetIds() {
    return List.of(ASSET_ID);
  }
}
