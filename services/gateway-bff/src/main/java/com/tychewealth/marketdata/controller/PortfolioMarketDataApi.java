package com.tychewealth.marketdata.controller;

import static com.tychewealth.marketdata.controller.PortfolioMarketDataApiConstants.ASSET_IDS_PARAM;
import static com.tychewealth.marketdata.controller.PortfolioMarketDataApiConstants.FROM_PARAM;
import static com.tychewealth.marketdata.controller.PortfolioMarketDataApiConstants.LATEST_PRICES_PATH;
import static com.tychewealth.marketdata.controller.PortfolioMarketDataApiConstants.PORTFOLIO_IDS_PARAM;
import static com.tychewealth.marketdata.controller.PortfolioMarketDataApiConstants.PRICE_HISTORY_PATH;
import static com.tychewealth.marketdata.controller.PortfolioMarketDataApiConstants.TO_PARAM;

import com.tychewealth.marketdata.dto.AssetMarketPrice;
import com.tychewealth.marketdata.dto.AssetPriceCheckpoint;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

public interface PortfolioMarketDataApi {
  @GetMapping(LATEST_PRICES_PATH)
  ResponseEntity<List<AssetMarketPrice>> getLatestPrices(
      @RequestParam(name = PORTFOLIO_IDS_PARAM, required = false) List<Long> portfolioIds,
      @RequestParam(name = ASSET_IDS_PARAM, required = false) List<Long> assetIds,
      HttpServletRequest servletRequest);

  @GetMapping(PRICE_HISTORY_PATH)
  ResponseEntity<List<AssetPriceCheckpoint>> getPriceHistory(
      @RequestParam(name = PORTFOLIO_IDS_PARAM, required = false) List<Long> portfolioIds,
      @RequestParam(name = ASSET_IDS_PARAM, required = false) List<Long> assetIds,
      @RequestParam(name = FROM_PARAM, required = false) Instant from,
      @RequestParam(name = TO_PARAM, required = false) Instant to,
      HttpServletRequest servletRequest);
}
