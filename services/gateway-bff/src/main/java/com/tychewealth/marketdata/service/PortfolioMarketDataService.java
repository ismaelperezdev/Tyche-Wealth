package com.tychewealth.marketdata.service;

import com.tychewealth.portfolioclient.dto.marketdata.response.AssetMarketPriceDto;
import com.tychewealth.portfolioclient.dto.marketdata.response.AssetPriceCheckpointDto;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.List;

public interface PortfolioMarketDataService {
  List<AssetMarketPriceDto> getLatestPrices(
      HttpServletRequest servletRequest, List<Long> portfolioIds, List<Long> assetIds);

  List<AssetPriceCheckpointDto> getPriceHistory(
      HttpServletRequest servletRequest,
      List<Long> portfolioIds,
      List<Long> assetIds,
      Instant from,
      Instant to);
}
