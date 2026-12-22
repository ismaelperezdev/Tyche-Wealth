package com.tychewealth.portfolio.controller;

import static com.tychewealth.portfolio.controller.PortfolioApiConstants.LIMIT_PARAM;
import static com.tychewealth.portfolio.controller.PortfolioApiConstants.ME_PATH;
import static com.tychewealth.portfolio.controller.PortfolioApiConstants.PAGE_PARAM;
import static com.tychewealth.portfolio.controller.PortfolioApiConstants.PORTFOLIO_PATH_VARIABLE;
import static com.tychewealth.portfolio.controller.PortfolioApiConstants.VALUATION_PATH;
import static com.tychewealth.shared.logging.LogConstants.CREATE_PORTFOLIO_ACTION;
import static com.tychewealth.shared.logging.LogConstants.DELETE_PORTFOLIO_ACTION;
import static com.tychewealth.shared.logging.LogConstants.LIST_PORTFOLIOS_ACTION;
import static com.tychewealth.shared.logging.LogConstants.PORTFOLIO;
import static com.tychewealth.shared.logging.LogConstants.PORTFOLIO_VALUATION_ACTION;
import static com.tychewealth.shared.logging.LogConstants.REQUEST_START;
import static com.tychewealth.shared.logging.LogConstants.REQUEST_SUCCESS;
import static com.tychewealth.shared.logging.LogConstants.RETRIEVE_PORTFOLIO_ACTION;
import static com.tychewealth.shared.logging.LogConstants.UPDATE_PORTFOLIO_ACTION;

import com.tychewealth.portfolio.dto.PortfolioCreateRequest;
import com.tychewealth.portfolio.dto.PortfolioResponse;
import com.tychewealth.portfolio.dto.PortfolioUpdateRequest;
import com.tychewealth.portfolio.dto.PortfolioValuationResponse;
import com.tychewealth.portfolio.mapper.PortfolioMapper;
import com.tychewealth.portfolio.service.BffPortfolioService;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Slf4j
public class PortfolioController {
  private final BffPortfolioService portfolioService;
  private final PortfolioMapper portfolioMapper;

  public PortfolioController(
      BffPortfolioService portfolioService, PortfolioMapper portfolioMapper) {
    this.portfolioService = Objects.requireNonNull(portfolioService);
    this.portfolioMapper = Objects.requireNonNull(portfolioMapper);
  }

  @GetMapping(ME_PATH)
  public ResponseEntity<java.util.List<PortfolioResponse>> listPortfolios(
      @RequestParam(name = PAGE_PARAM, defaultValue = "0") int page,
      @RequestParam(name = LIMIT_PARAM, defaultValue = "10") int limit,
      HttpServletRequest servletRequest) {
    log.info(REQUEST_START, PORTFOLIO, LIST_PORTFOLIOS_ACTION);
    var result = portfolioService.listPortfolios(servletRequest, page, limit);
    var response = result.portfolios().stream().map(portfolioMapper::toPortfolioResponse).toList();
    ResponseEntity.BodyBuilder responseBuilder =
        ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .header(HttpHeaders.PRAGMA, "no-cache");
    addHeader(responseBuilder, "X-Total-Count", result.totalCount());
    addHeader(responseBuilder, "X-Page", result.page());
    addHeader(responseBuilder, "X-Limit", result.limit());
    addHeader(responseBuilder, "X-Has-Next", result.hasNext());
    ResponseEntity<java.util.List<PortfolioResponse>> httpResponse = responseBuilder.body(response);
    log.info(REQUEST_SUCCESS, PORTFOLIO, LIST_PORTFOLIOS_ACTION);
    return httpResponse;
  }

  @GetMapping(PORTFOLIO_PATH_VARIABLE)
  public ResponseEntity<PortfolioResponse> retrievePortfolio(
      @PathVariable Long portfolioId, HttpServletRequest servletRequest) {
    log.info(REQUEST_START, PORTFOLIO, RETRIEVE_PORTFOLIO_ACTION);
    var response =
        portfolioMapper.toPortfolioResponse(
            portfolioService.retrievePortfolio(servletRequest, portfolioId));
    ResponseEntity<PortfolioResponse> httpResponse =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(response);
    log.info(REQUEST_SUCCESS, PORTFOLIO, RETRIEVE_PORTFOLIO_ACTION);
    return httpResponse;
  }

  @GetMapping(VALUATION_PATH)
  public ResponseEntity<PortfolioValuationResponse> getPortfolioValuation(
      @PathVariable Long portfolioId,
      @RequestParam(required = false) Instant from,
      @RequestParam(required = false) Instant to,
      HttpServletRequest servletRequest) {
    log.info(REQUEST_START, PORTFOLIO, PORTFOLIO_VALUATION_ACTION);
    var response =
        portfolioMapper.toPortfolioValuationResponse(
            portfolioService.getPortfolioValuation(servletRequest, portfolioId, from, to));
    ResponseEntity<PortfolioValuationResponse> httpResponse =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(response);
    log.info(REQUEST_SUCCESS, PORTFOLIO, PORTFOLIO_VALUATION_ACTION);
    return httpResponse;
  }

  @PostMapping(ME_PATH)
  public ResponseEntity<PortfolioResponse> createPortfolio(
      @RequestBody PortfolioCreateRequest request, HttpServletRequest servletRequest) {
    log.info(REQUEST_START, PORTFOLIO, CREATE_PORTFOLIO_ACTION);
    var response =
        portfolioMapper.toPortfolioResponse(
            portfolioService.createPortfolio(
                servletRequest, portfolioMapper.toPortfolioCreateRequestDto(request)));
    ResponseEntity<PortfolioResponse> httpResponse =
        ResponseEntity.status(HttpStatus.CREATED)
            .cacheControl(CacheControl.noStore())
            .body(response);
    log.info(REQUEST_SUCCESS, PORTFOLIO, CREATE_PORTFOLIO_ACTION);
    return httpResponse;
  }

  @PatchMapping(PORTFOLIO_PATH_VARIABLE)
  public ResponseEntity<PortfolioResponse> updatePortfolio(
      @PathVariable Long portfolioId,
      @RequestBody PortfolioUpdateRequest request,
      HttpServletRequest servletRequest) {
    log.info(REQUEST_START, PORTFOLIO, UPDATE_PORTFOLIO_ACTION);
    var response =
        portfolioMapper.toPortfolioResponse(
            portfolioService.updatePortfolio(
                servletRequest, portfolioId, portfolioMapper.toPortfolioUpdateRequestDto(request)));
    ResponseEntity<PortfolioResponse> httpResponse =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(response);
    log.info(REQUEST_SUCCESS, PORTFOLIO, UPDATE_PORTFOLIO_ACTION);
    return httpResponse;
  }

  @DeleteMapping(PORTFOLIO_PATH_VARIABLE)
  public ResponseEntity<Void> deletePortfolio(
      @PathVariable Long portfolioId, HttpServletRequest servletRequest) {
    log.info(REQUEST_START, PORTFOLIO, DELETE_PORTFOLIO_ACTION);
    portfolioService.deletePortfolio(servletRequest, portfolioId);
    ResponseEntity<Void> httpResponse =
        ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    log.info(REQUEST_SUCCESS, PORTFOLIO, DELETE_PORTFOLIO_ACTION);
    return httpResponse;
  }

  private void addHeader(ResponseEntity.BodyBuilder responseBuilder, String name, String value) {
    if (value != null) {
      responseBuilder.header(name, value);
    }
  }
}
