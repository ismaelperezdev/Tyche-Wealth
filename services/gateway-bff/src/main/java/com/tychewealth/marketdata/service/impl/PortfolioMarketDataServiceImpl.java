package com.tychewealth.marketdata.service.impl;

import com.tychewealth.auth.session.BffAuthentication;
import com.tychewealth.marketdata.service.PortfolioMarketDataService;
import com.tychewealth.portfolioclient.PortfolioClient;
import com.tychewealth.portfolioclient.dto.marketdata.response.AssetMarketPriceDto;
import com.tychewealth.portfolioclient.dto.marketdata.response.AssetPriceCheckpointDto;
import com.tychewealth.shared.session.BffSessionHelper;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

@Service
public class PortfolioMarketDataServiceImpl implements PortfolioMarketDataService {
  private static final String PORTFOLIO_SERVICE_RESPONSE_BODY_REQUIRED =
      "Portfolio Service response body is required";

  private final PortfolioClient portfolioClient;
  private final BffSessionHelper sessionHelper;

  public PortfolioMarketDataServiceImpl(
      PortfolioClient portfolioClient, BffSessionHelper sessionHelper) {
    this.portfolioClient = Objects.requireNonNull(portfolioClient);
    this.sessionHelper = Objects.requireNonNull(sessionHelper);
  }

  @Override
  public List<AssetMarketPriceDto> getLatestPrices(
      HttpServletRequest servletRequest, List<Long> portfolioIds, List<Long> assetIds) {
    var session = sessionHelper.requireSession(servletRequest);
    synchronized (session) {
      BffAuthentication authentication = sessionHelper.requireAuthentication(session);
      return requireResponseBody(
          portfolioClient
              .getLatestPrices(authentication.accessToken(), portfolioIds, assetIds)
              .getBody());
    }
  }

  @Override
  public List<AssetPriceCheckpointDto> getPriceHistory(
      HttpServletRequest servletRequest,
      List<Long> portfolioIds,
      List<Long> assetIds,
      Instant from,
      Instant to) {
    var session = sessionHelper.requireSession(servletRequest);
    synchronized (session) {
      BffAuthentication authentication = sessionHelper.requireAuthentication(session);
      return requireResponseBody(
          portfolioClient
              .getPriceHistory(authentication.accessToken(), portfolioIds, assetIds, from, to)
              .getBody());
    }
  }

  private <T> T requireResponseBody(T body) {
    if (body == null) {
      throw new RestClientException(PORTFOLIO_SERVICE_RESPONSE_BODY_REQUIRED);
    }
    return body;
  }
}
