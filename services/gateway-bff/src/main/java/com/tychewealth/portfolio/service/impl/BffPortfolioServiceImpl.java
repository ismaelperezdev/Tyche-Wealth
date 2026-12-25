package com.tychewealth.portfolio.service.impl;

import com.tychewealth.auth.session.BffAuthentication;
import com.tychewealth.portfolio.service.BffPortfolioService;
import com.tychewealth.portfolio.service.PortfolioListResult;
import com.tychewealth.portfolioclient.PortfolioClient;
import com.tychewealth.portfolioclient.dto.portfolio.request.PortfolioCreateRequestDto;
import com.tychewealth.portfolioclient.dto.portfolio.request.PortfolioUpdateRequestDto;
import com.tychewealth.portfolioclient.dto.portfolio.response.PortfolioResponseDto;
import com.tychewealth.portfolioclient.dto.portfolio.response.PortfolioValuationResponseDto;
import com.tychewealth.shared.session.BffSessionHelper;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

@Service
public class BffPortfolioServiceImpl implements BffPortfolioService {
  private static final String PORTFOLIO_SERVICE_RESPONSE_BODY_REQUIRED =
      "Portfolio Service response body is required";
  private static final String X_TOTAL_COUNT = "X-Total-Count";
  private static final String X_PAGE = "X-Page";
  private static final String X_LIMIT = "X-Limit";
  private static final String X_HAS_NEXT = "X-Has-Next";

  private final PortfolioClient portfolioClient;
  private final BffSessionHelper sessionHelper;

  public BffPortfolioServiceImpl(PortfolioClient portfolioClient, BffSessionHelper sessionHelper) {
    this.portfolioClient = Objects.requireNonNull(portfolioClient);
    this.sessionHelper = Objects.requireNonNull(sessionHelper);
  }

  @Override
  public PortfolioListResult listPortfolios(
      HttpServletRequest servletRequest, int page, int limit) {
    var session = sessionHelper.requireSession(servletRequest);
    synchronized (session) {
      BffAuthentication authentication = sessionHelper.requireAuthentication(session);
      var response = portfolioClient.listPortfolios(authentication.accessToken(), page, limit);
      return new PortfolioListResult(
          requireResponseBody(response.getBody()),
          response.getHeaders().getFirst(X_TOTAL_COUNT),
          response.getHeaders().getFirst(X_PAGE),
          response.getHeaders().getFirst(X_LIMIT),
          response.getHeaders().getFirst(X_HAS_NEXT));
    }
  }

  @Override
  public PortfolioResponseDto retrievePortfolio(
      HttpServletRequest servletRequest, Long portfolioId) {
    var session = sessionHelper.requireSession(servletRequest);
    synchronized (session) {
      BffAuthentication authentication = sessionHelper.requireAuthentication(session);
      return requireResponseBody(
          portfolioClient.retrievePortfolio(authentication.accessToken(), portfolioId).getBody());
    }
  }

  @Override
  public PortfolioValuationResponseDto getPortfolioValuation(
      HttpServletRequest servletRequest, Long portfolioId, Instant from, Instant to) {
    var session = sessionHelper.requireSession(servletRequest);
    synchronized (session) {
      BffAuthentication authentication = sessionHelper.requireAuthentication(session);
      return requireResponseBody(
          portfolioClient
              .getPortfolioValuation(authentication.accessToken(), portfolioId, from, to)
              .getBody());
    }
  }

  @Override
  public PortfolioResponseDto createPortfolio(
      HttpServletRequest servletRequest, PortfolioCreateRequestDto request) {
    var session = sessionHelper.requireSession(servletRequest);
    synchronized (session) {
      BffAuthentication authentication = sessionHelper.requireAuthentication(session);
      return requireResponseBody(
          portfolioClient.createPortfolio(authentication.accessToken(), request).getBody());
    }
  }

  @Override
  public PortfolioResponseDto updatePortfolio(
      HttpServletRequest servletRequest, Long portfolioId, PortfolioUpdateRequestDto request) {
    var session = sessionHelper.requireSession(servletRequest);
    synchronized (session) {
      BffAuthentication authentication = sessionHelper.requireAuthentication(session);
      return requireResponseBody(
          portfolioClient
              .updatePortfolio(authentication.accessToken(), portfolioId, request)
              .getBody());
    }
  }

  @Override
  public void deletePortfolio(HttpServletRequest servletRequest, Long portfolioId) {
    var session = sessionHelper.requireSession(servletRequest);
    synchronized (session) {
      BffAuthentication authentication = sessionHelper.requireAuthentication(session);
      portfolioClient.deletePortfolio(authentication.accessToken(), portfolioId);
    }
  }

  private <T> T requireResponseBody(T body) {
    if (body == null) {
      throw new RestClientException(PORTFOLIO_SERVICE_RESPONSE_BODY_REQUIRED);
    }
    return body;
  }
}
