package com.tychewealth.portfolio.controller;

import static com.tychewealth.constants.PortfolioApiTestConstants.TEST_PORTFOLIO_HAS_NEXT;
import static com.tychewealth.constants.PortfolioApiTestConstants.TEST_PORTFOLIO_ID;
import static com.tychewealth.constants.PortfolioApiTestConstants.TEST_PORTFOLIO_LIMIT;
import static com.tychewealth.constants.PortfolioApiTestConstants.TEST_PORTFOLIO_PAGE;
import static com.tychewealth.constants.PortfolioApiTestConstants.TEST_PORTFOLIO_TOTAL_COUNT;
import static com.tychewealth.constants.PortfolioApiTestConstants.TEST_PORTFOLIO_VALUATION_FROM;
import static com.tychewealth.constants.PortfolioApiTestConstants.TEST_PORTFOLIO_VALUATION_TO;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tychewealth.portfolio.PortfolioTestData;
import com.tychewealth.portfolio.controller.impl.PortfolioApiController;
import com.tychewealth.portfolio.dto.PortfolioResponse;
import com.tychewealth.portfolio.mapper.PortfolioMapper;
import com.tychewealth.portfolio.service.BffPortfolioService;
import com.tychewealth.portfolio.service.PortfolioListResult;
import com.tychewealth.portfolioclient.dto.portfolio.request.PortfolioUpdateRequestDto;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class PortfolioControllerTest {
  private final ObjectMapper objectMapper = new ObjectMapper();
  private final BffPortfolioService portfolioService = mock(BffPortfolioService.class);
  private final PortfolioMapper portfolioMapper = mock(PortfolioMapper.class);
  private final PortfolioApiController controller =
      new PortfolioApiController(portfolioService, portfolioMapper);
  private final HttpServletRequest servletRequest = mock(HttpServletRequest.class);

  @Test
  void listPortfoliosMapsBodyAndForwardsPaginationHeaders() {
    var upstream = PortfolioTestData.portfolioResponseDto();
    var mapped = PortfolioTestData.portfolioResponse();
    when(portfolioService.listPortfolios(
            servletRequest,
            Integer.parseInt(TEST_PORTFOLIO_PAGE),
            Integer.parseInt(TEST_PORTFOLIO_LIMIT)))
        .thenReturn(
            new PortfolioListResult(
                List.of(upstream),
                TEST_PORTFOLIO_TOTAL_COUNT,
                TEST_PORTFOLIO_PAGE,
                TEST_PORTFOLIO_LIMIT,
                TEST_PORTFOLIO_HAS_NEXT));
    when(portfolioMapper.toPortfolioResponse(upstream)).thenReturn(mapped);

    ResponseEntity<List<PortfolioResponse>> response =
        controller.listPortfolios(
            Integer.parseInt(TEST_PORTFOLIO_PAGE),
            Integer.parseInt(TEST_PORTFOLIO_LIMIT),
            servletRequest);

    verify(portfolioMapper).toPortfolioResponse(upstream);
    assertResponse(response, HttpStatus.OK);
    assertThat(response.getBody()).containsExactly(mapped);
    assertThat(response.getHeaders().getFirst("X-Total-Count"))
        .isEqualTo(TEST_PORTFOLIO_TOTAL_COUNT);
    assertThat(response.getHeaders().getFirst("X-Page")).isEqualTo(TEST_PORTFOLIO_PAGE);
    assertThat(response.getHeaders().getFirst("X-Limit")).isEqualTo(TEST_PORTFOLIO_LIMIT);
    assertThat(response.getHeaders().getFirst("X-Has-Next")).isEqualTo(TEST_PORTFOLIO_HAS_NEXT);
    assertThat(response.getHeaders().getFirst(HttpHeaders.PRAGMA)).isEqualTo("no-cache");
  }

  @Test
  void retrievePortfolioMapsResponse() {
    var upstream = PortfolioTestData.portfolioResponseDto();
    var mapped = PortfolioTestData.portfolioResponse();
    when(portfolioService.retrievePortfolio(servletRequest, TEST_PORTFOLIO_ID))
        .thenReturn(upstream);
    when(portfolioMapper.toPortfolioResponse(upstream)).thenReturn(mapped);

    var response = controller.retrievePortfolio(TEST_PORTFOLIO_ID, servletRequest);

    assertResponse(response, HttpStatus.OK);
    assertThat(response.getBody()).isSameAs(mapped);
  }

  @Test
  void getPortfolioValuationMapsResponseAndForwardsRange() {
    var from = TEST_PORTFOLIO_VALUATION_FROM;
    var to = TEST_PORTFOLIO_VALUATION_TO;
    var upstream = PortfolioTestData.portfolioValuationResponseDto();
    var mapped = PortfolioTestData.portfolioValuationResponse();
    when(portfolioService.getPortfolioValuation(servletRequest, TEST_PORTFOLIO_ID, from, to))
        .thenReturn(upstream);
    when(portfolioMapper.toPortfolioValuationResponse(upstream)).thenReturn(mapped);

    var response = controller.getPortfolioValuation(TEST_PORTFOLIO_ID, from, to, servletRequest);

    assertResponse(response, HttpStatus.OK);
    assertThat(response.getBody()).isSameAs(mapped);
  }

  @Test
  void createPortfolioMapsRequestAndReturnsCreated() {
    var request = PortfolioTestData.portfolioCreateRequest();
    var upstreamRequest = PortfolioTestData.portfolioCreateRequestDto();
    var upstreamResponse = PortfolioTestData.portfolioResponseDto();
    var mapped = PortfolioTestData.portfolioResponse();
    when(portfolioMapper.toPortfolioCreateRequestDto(request)).thenReturn(upstreamRequest);
    when(portfolioService.createPortfolio(servletRequest, upstreamRequest))
        .thenReturn(upstreamResponse);
    when(portfolioMapper.toPortfolioResponse(upstreamResponse)).thenReturn(mapped);

    var response = controller.createPortfolio(request, servletRequest);

    assertResponse(response, HttpStatus.CREATED);
    assertThat(response.getBody()).isSameAs(mapped);
  }

  @Test
  void updatePortfolioMapsRequestAndResponse() {
    var request = PortfolioTestData.portfolioUpdateRequest();
    var upstreamRequest = PortfolioTestData.portfolioUpdateRequestDto();
    var upstreamResponse = PortfolioTestData.portfolioResponseDto();
    var mapped = PortfolioTestData.portfolioResponse();
    when(portfolioMapper.toPortfolioUpdateRequestDto(request)).thenReturn(upstreamRequest);
    when(portfolioService.updatePortfolio(servletRequest, TEST_PORTFOLIO_ID, upstreamRequest))
        .thenReturn(upstreamResponse);
    when(portfolioMapper.toPortfolioResponse(upstreamResponse)).thenReturn(mapped);

    var response = controller.updatePortfolio(TEST_PORTFOLIO_ID, request, servletRequest);

    assertResponse(response, HttpStatus.OK);
    assertThat(response.getBody()).isSameAs(mapped);
  }

  @Test
  void updateRequestPreservesExplicitNullPresenceThroughClientDtoSerialization() throws Exception {
    var request =
        objectMapper.readValue(
            resourceBody("portfolio/update-request-presence.json"),
            com.tychewealth.portfolio.dto.PortfolioUpdateRequest.class);
    var mapper = Mappers.getMapper(PortfolioMapper.class);

    PortfolioUpdateRequestDto clientRequest = mapper.toPortfolioUpdateRequestDto(request);

    assertThat(clientRequest.hasDescription()).isTrue();
    assertThat(clientRequest.hasRiskProfile()).isTrue();
    assertThat(clientRequest.hasMaxRisk()).isTrue();
    assertThat(clientRequest.hasInvestmentHorizon()).isFalse();
    assertThat(clientRequest.hasStrategyType()).isFalse();

    String serializedClientRequest = objectMapper.writeValueAsString(clientRequest);
    assertThat(serializedClientRequest).contains("\"description\":null");
    assertThat(serializedClientRequest).doesNotContain("investmentHorizon");
    var deserializedClientRequest =
        objectMapper.readValue(serializedClientRequest, PortfolioUpdateRequestDto.class);
    assertThat(deserializedClientRequest.hasDescription()).isTrue();
    assertThat(deserializedClientRequest.hasInvestmentHorizon()).isFalse();
  }

  @Test
  void deletePortfolioReturnsNoContent() {
    var response = controller.deletePortfolio(TEST_PORTFOLIO_ID, servletRequest);

    verify(portfolioService).deletePortfolio(servletRequest, TEST_PORTFOLIO_ID);
    verifyNoInteractions(portfolioMapper);
    assertResponse(response, HttpStatus.NO_CONTENT);
    assertThat(response.getBody()).isNull();
  }

  private void assertResponse(ResponseEntity<?> response, HttpStatus status) {
    assertThat(response.getStatusCode()).isEqualTo(status);
    assertThat(response.getHeaders().getCacheControl()).isEqualTo("no-store");
  }

  private static String resourceBody(String resourceName) throws IOException {
    try (var input =
        PortfolioControllerTest.class.getClassLoader().getResourceAsStream(resourceName)) {
      if (input == null) {
        throw new IllegalStateException("Test resource not found: " + resourceName);
      }
      return new String(input.readAllBytes(), StandardCharsets.UTF_8);
    }
  }
}
