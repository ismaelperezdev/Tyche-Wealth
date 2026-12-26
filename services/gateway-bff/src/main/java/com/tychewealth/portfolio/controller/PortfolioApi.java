package com.tychewealth.portfolio.controller;

import static com.tychewealth.portfolio.controller.PortfolioApiConstants.LIMIT_PARAM;
import static com.tychewealth.portfolio.controller.PortfolioApiConstants.ME_PATH;
import static com.tychewealth.portfolio.controller.PortfolioApiConstants.PAGE_PARAM;
import static com.tychewealth.portfolio.controller.PortfolioApiConstants.PORTFOLIO_PATH_VARIABLE;
import static com.tychewealth.portfolio.controller.PortfolioApiConstants.VALUATION_PATH;

import com.tychewealth.portfolio.dto.PortfolioCreateRequest;
import com.tychewealth.portfolio.dto.PortfolioResponse;
import com.tychewealth.portfolio.dto.PortfolioUpdateRequest;
import com.tychewealth.portfolio.dto.PortfolioValuationResponse;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

public interface PortfolioApi {
  @GetMapping(ME_PATH)
  ResponseEntity<List<PortfolioResponse>> listPortfolios(
      @RequestParam(name = PAGE_PARAM, defaultValue = "0") int page,
      @RequestParam(name = LIMIT_PARAM, defaultValue = "10") int limit,
      HttpServletRequest servletRequest);

  @GetMapping(PORTFOLIO_PATH_VARIABLE)
  ResponseEntity<PortfolioResponse> retrievePortfolio(
      @PathVariable Long portfolioId, HttpServletRequest servletRequest);

  @GetMapping(VALUATION_PATH)
  ResponseEntity<PortfolioValuationResponse> getPortfolioValuation(
      @PathVariable Long portfolioId,
      @RequestParam(required = false) Instant from,
      @RequestParam(required = false) Instant to,
      HttpServletRequest servletRequest);

  @PostMapping(ME_PATH)
  ResponseEntity<PortfolioResponse> createPortfolio(
      @RequestBody PortfolioCreateRequest request, HttpServletRequest servletRequest);

  @PatchMapping(PORTFOLIO_PATH_VARIABLE)
  ResponseEntity<PortfolioResponse> updatePortfolio(
      @PathVariable Long portfolioId,
      @RequestBody PortfolioUpdateRequest request,
      HttpServletRequest servletRequest);

  @DeleteMapping(PORTFOLIO_PATH_VARIABLE)
  ResponseEntity<Void> deletePortfolio(
      @PathVariable Long portfolioId, HttpServletRequest servletRequest);
}
