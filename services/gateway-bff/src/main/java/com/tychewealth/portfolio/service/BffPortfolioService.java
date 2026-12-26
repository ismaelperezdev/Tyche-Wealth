package com.tychewealth.portfolio.service;

import com.tychewealth.portfolioclient.dto.portfolio.request.PortfolioCreateRequestDto;
import com.tychewealth.portfolioclient.dto.portfolio.request.PortfolioUpdateRequestDto;
import com.tychewealth.portfolioclient.dto.portfolio.response.PortfolioResponseDto;
import com.tychewealth.portfolioclient.dto.portfolio.response.PortfolioValuationResponseDto;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;

public interface BffPortfolioService {
  PortfolioListResult listPortfolios(HttpServletRequest servletRequest, int page, int limit);

  PortfolioResponseDto retrievePortfolio(HttpServletRequest servletRequest, Long portfolioId);

  PortfolioValuationResponseDto getPortfolioValuation(
      HttpServletRequest servletRequest, Long portfolioId, Instant from, Instant to);

  PortfolioResponseDto createPortfolio(
      HttpServletRequest servletRequest, PortfolioCreateRequestDto request);

  PortfolioResponseDto updatePortfolio(
      HttpServletRequest servletRequest, Long portfolioId, PortfolioUpdateRequestDto request);

  void deletePortfolio(HttpServletRequest servletRequest, Long portfolioId);
}
