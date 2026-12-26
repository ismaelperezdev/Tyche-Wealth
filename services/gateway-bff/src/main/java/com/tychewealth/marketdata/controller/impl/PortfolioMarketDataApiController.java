package com.tychewealth.marketdata.controller.impl;

import static com.tychewealth.marketdata.controller.PortfolioMarketDataApiConstants.ASSET_IDS_PARAM;
import static com.tychewealth.marketdata.controller.PortfolioMarketDataApiConstants.FROM_PARAM;
import static com.tychewealth.marketdata.controller.PortfolioMarketDataApiConstants.PORTFOLIO_IDS_PARAM;
import static com.tychewealth.marketdata.controller.PortfolioMarketDataApiConstants.TO_PARAM;
import static com.tychewealth.shared.logging.LogConstants.LATEST_PRICES_ACTION;
import static com.tychewealth.shared.logging.LogConstants.MARKET_DATA;
import static com.tychewealth.shared.logging.LogConstants.PRICE_HISTORY_ACTION;
import static com.tychewealth.shared.logging.LogConstants.REQUEST_START;
import static com.tychewealth.shared.logging.LogConstants.REQUEST_SUCCESS;

import com.tychewealth.marketdata.controller.PortfolioMarketDataApi;
import com.tychewealth.marketdata.dto.AssetMarketPrice;
import com.tychewealth.marketdata.dto.AssetPriceCheckpoint;
import com.tychewealth.marketdata.mapper.PortfolioMarketDataMapper;
import com.tychewealth.marketdata.service.PortfolioMarketDataService;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Slf4j
public class PortfolioMarketDataApiController implements PortfolioMarketDataApi {
  private final PortfolioMarketDataService marketDataService;
  private final PortfolioMarketDataMapper marketDataMapper;

  public PortfolioMarketDataApiController(
      PortfolioMarketDataService marketDataService, PortfolioMarketDataMapper marketDataMapper) {
    this.marketDataService = Objects.requireNonNull(marketDataService);
    this.marketDataMapper = Objects.requireNonNull(marketDataMapper);
  }

  @Override
  public ResponseEntity<List<AssetMarketPrice>> getLatestPrices(
      @RequestParam(name = PORTFOLIO_IDS_PARAM, required = false) List<Long> portfolioIds,
      @RequestParam(name = ASSET_IDS_PARAM, required = false) List<Long> assetIds,
      HttpServletRequest servletRequest) {
    log.info(REQUEST_START, MARKET_DATA, LATEST_PRICES_ACTION);
    var response =
        marketDataService.getLatestPrices(servletRequest, portfolioIds, assetIds).stream()
            .map(marketDataMapper::toAssetMarketPrice)
            .toList();
    log.info(REQUEST_SUCCESS, MARKET_DATA, LATEST_PRICES_ACTION);
    return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(response);
  }

  @Override
  public ResponseEntity<List<AssetPriceCheckpoint>> getPriceHistory(
      @RequestParam(name = PORTFOLIO_IDS_PARAM, required = false) List<Long> portfolioIds,
      @RequestParam(name = ASSET_IDS_PARAM, required = false) List<Long> assetIds,
      @RequestParam(name = FROM_PARAM, required = false) Instant from,
      @RequestParam(name = TO_PARAM, required = false) Instant to,
      HttpServletRequest servletRequest) {
    log.info(REQUEST_START, MARKET_DATA, PRICE_HISTORY_ACTION);
    var response =
        marketDataService.getPriceHistory(servletRequest, portfolioIds, assetIds, from, to).stream()
            .map(marketDataMapper::toAssetPriceCheckpoint)
            .toList();
    log.info(REQUEST_SUCCESS, MARKET_DATA, PRICE_HISTORY_ACTION);
    return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(response);
  }
}
