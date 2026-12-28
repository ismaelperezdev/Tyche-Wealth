package com.tychewealth.portfolio.controller;

import static com.tychewealth.constants.PortfolioApiTestConstants.TEST_PORTFOLIO_BASE_CURRENCY;
import static com.tychewealth.constants.PortfolioApiTestConstants.TEST_PORTFOLIO_HAS_NEXT;
import static com.tychewealth.constants.PortfolioApiTestConstants.TEST_PORTFOLIO_ID;
import static com.tychewealth.constants.PortfolioApiTestConstants.TEST_PORTFOLIO_LIMIT;
import static com.tychewealth.constants.PortfolioApiTestConstants.TEST_PORTFOLIO_NAME;
import static com.tychewealth.constants.PortfolioApiTestConstants.TEST_PORTFOLIO_PAGE;
import static com.tychewealth.constants.PortfolioApiTestConstants.TEST_PORTFOLIO_TOTAL_COUNT;
import static com.tychewealth.constants.PortfolioApiTestConstants.TEST_PORTFOLIO_VALUATION_FROM;
import static com.tychewealth.constants.PortfolioApiTestConstants.TEST_PORTFOLIO_VALUATION_TO;
import static com.tychewealth.constants.UserApiTestConstants.TEST_USER_ACCESS_TOKEN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tychewealth.portfolio.PortfolioTestData;
import com.tychewealth.portfolio.PortfolioTestHelper;
import com.tychewealth.portfolio.controller.impl.PortfolioApiController;
import com.tychewealth.portfolio.mapper.PortfolioMapper;
import com.tychewealth.portfolioclient.PortfolioClient;
import com.tychewealth.portfolioclient.dto.portfolio.request.PortfolioUpdateRequestDto;
import com.tychewealth.shared.config.BffSecurityConfiguration;
import com.tychewealth.shared.error.handler.ErrorHandler;
import com.tychewealth.shared.session.BffSessionLifetime;
import com.tychewealth.testconfig.BffMvcTestConfiguration;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.ResourceAccessException;

@SpringBootTest(
    classes = {
      BffSecurityConfiguration.class,
      ErrorHandler.class,
      PortfolioApiController.class,
      com.tychewealth.portfolio.service.impl.BffPortfolioServiceImpl.class,
      BffMvcTestConfiguration.class,
      PortfolioControllerIntegrationTest.MapperConfiguration.class
    })
@AutoConfigureMockMvc
class PortfolioControllerIntegrationTest {
  private static final String ME = "/api/portfolio/me";
  private static final String PORTFOLIO = ME + "/" + TEST_PORTFOLIO_ID;
  private static final String VALUATION = PORTFOLIO + "/valuation";

  @Autowired private MockMvc mockMvc;
  @Autowired private BffSessionLifetime sessionLifetime;
  @MockitoBean private PortfolioClient portfolioClient;

  @TestConfiguration(proxyBeanMethods = false)
  static class MapperConfiguration {
    @Bean
    PortfolioMapper portfolioMapper() {
      return Mappers.getMapper(PortfolioMapper.class);
    }
  }

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void listPortfoliosReturnsMappedBodyAndPaginationHeaders() throws Exception {
    when(portfolioClient.listPortfolios(
            TEST_USER_ACCESS_TOKEN,
            Integer.parseInt(TEST_PORTFOLIO_PAGE),
            Integer.parseInt(TEST_PORTFOLIO_LIMIT)))
        .thenReturn(
            ResponseEntity.ok()
                .header("X-Total-Count", TEST_PORTFOLIO_TOTAL_COUNT)
                .header("X-Page", TEST_PORTFOLIO_PAGE)
                .header("X-Limit", TEST_PORTFOLIO_LIMIT)
                .header("X-Has-Next", TEST_PORTFOLIO_HAS_NEXT)
                .body(List.of(PortfolioTestData.portfolioResponseDto())));

    mockMvc
        .perform(
            get(ME)
                .param("page", TEST_PORTFOLIO_PAGE)
                .param("limit", TEST_PORTFOLIO_LIMIT)
                .session(authenticatedSession()))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(header().string(HttpHeaders.PRAGMA, "no-cache"))
        .andExpect(header().string("X-Total-Count", TEST_PORTFOLIO_TOTAL_COUNT))
        .andExpect(header().string("X-Page", TEST_PORTFOLIO_PAGE))
        .andExpect(header().string("X-Limit", TEST_PORTFOLIO_LIMIT))
        .andExpect(header().string("X-Has-Next", TEST_PORTFOLIO_HAS_NEXT))
        .andExpect(jsonPath("$[0].id").value(TEST_PORTFOLIO_ID))
        .andExpect(jsonPath("$[0].name").value(TEST_PORTFOLIO_NAME));

    verify(portfolioClient)
        .listPortfolios(
            TEST_USER_ACCESS_TOKEN,
            Integer.parseInt(TEST_PORTFOLIO_PAGE),
            Integer.parseInt(TEST_PORTFOLIO_LIMIT));
  }

  @Test
  void retrievePortfolioReturnsMappedBodyWithoutCaching() throws Exception {
    when(portfolioClient.retrievePortfolio(TEST_USER_ACCESS_TOKEN, TEST_PORTFOLIO_ID))
        .thenReturn(ResponseEntity.ok(PortfolioTestData.portfolioResponseDto()));

    mockMvc
        .perform(get(PORTFOLIO).session(authenticatedSession()))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(jsonPath("$.id").value(TEST_PORTFOLIO_ID))
        .andExpect(jsonPath("$.baseCurrency").value(TEST_PORTFOLIO_BASE_CURRENCY));
  }

  @Test
  void valuationForwardsOptionalRangeAndReturnsMappedBody() throws Exception {
    var from = TEST_PORTFOLIO_VALUATION_FROM.toString();
    var to = TEST_PORTFOLIO_VALUATION_TO.toString();
    when(portfolioClient.getPortfolioValuation(
            TEST_USER_ACCESS_TOKEN,
            TEST_PORTFOLIO_ID,
            TEST_PORTFOLIO_VALUATION_FROM,
            TEST_PORTFOLIO_VALUATION_TO))
        .thenReturn(ResponseEntity.ok(PortfolioTestData.portfolioValuationResponseDto()));

    mockMvc
        .perform(get(VALUATION).param("from", from).param("to", to).session(authenticatedSession()))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(jsonPath("$.baseCurrency").value(TEST_PORTFOLIO_BASE_CURRENCY))
        .andExpect(jsonPath("$.points").isArray())
        .andExpect(
            jsonPath("$.points[0].timestamp").value(TEST_PORTFOLIO_VALUATION_FROM.toString()))
        .andExpect(jsonPath("$.points[0].unrealizedProfitLoss").value(125.50))
        .andExpect(jsonPath("$.points[0].acquisitionCost").value(1000.00))
        .andExpect(jsonPath("$.points[0].priceObservations[0].symbol").value("AAPL"))
        .andExpect(jsonPath("$.points[0].priceObservations[0].source").value("market-data"))
        .andExpect(
            jsonPath("$.points[0].priceObservations[0].capturedAt")
                .value(TEST_PORTFOLIO_VALUATION_FROM.toString()))
        .andExpect(jsonPath("$.fxRates").isArray())
        .andExpect(jsonPath("$.fxRates[0].baseCurrency").value(TEST_PORTFOLIO_BASE_CURRENCY))
        .andExpect(jsonPath("$.fxRates[0].quoteCurrency").value("EUR"))
        .andExpect(jsonPath("$.fxRates[0].effectiveDate").value("2026-01-01"));

    verify(portfolioClient)
        .getPortfolioValuation(
            TEST_USER_ACCESS_TOKEN,
            TEST_PORTFOLIO_ID,
            TEST_PORTFOLIO_VALUATION_FROM,
            TEST_PORTFOLIO_VALUATION_TO);
  }

  @Test
  void createPortfolioMapsRequestAndReturnsCreated() throws Exception {
    var request = PortfolioTestData.portfolioCreateRequestDto();
    when(portfolioClient.createPortfolio(TEST_USER_ACCESS_TOKEN, request))
        .thenReturn(ResponseEntity.status(201).body(PortfolioTestData.portfolioResponseDto()));

    mockMvc
        .perform(
            post(ME)
                .session(authenticatedSession())
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(resourceBody("portfolio/create-request.json")))
        .andExpect(status().isCreated())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(jsonPath("$.id").value(TEST_PORTFOLIO_ID))
        .andExpect(jsonPath("$.name").value(TEST_PORTFOLIO_NAME));

    verify(portfolioClient).createPortfolio(TEST_USER_ACCESS_TOKEN, request);
  }

  @Test
  void updatePortfolioMapsRequestAndReturnsUpdatedPortfolio() throws Exception {
    when(portfolioClient.updatePortfolio(
            eq(TEST_USER_ACCESS_TOKEN),
            eq(TEST_PORTFOLIO_ID),
            any(PortfolioUpdateRequestDto.class)))
        .thenReturn(ResponseEntity.ok(PortfolioTestData.portfolioResponseDto()));

    mockMvc
        .perform(
            patch(PORTFOLIO)
                .session(authenticatedSession())
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(resourceBody("portfolio/update-request.json")))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(jsonPath("$.id").value(TEST_PORTFOLIO_ID));

    ArgumentCaptor<PortfolioUpdateRequestDto> requestCaptor =
        ArgumentCaptor.forClass(PortfolioUpdateRequestDto.class);
    verify(portfolioClient)
        .updatePortfolio(
            eq(TEST_USER_ACCESS_TOKEN), eq(TEST_PORTFOLIO_ID), requestCaptor.capture());
    assertThat(requestCaptor.getValue().name()).isEqualTo("Updated");
    assertThat(requestCaptor.getValue().hasDescription()).isFalse();
  }

  @Test
  void deletePortfolioReturnsNoContent() throws Exception {
    when(portfolioClient.deletePortfolio(TEST_USER_ACCESS_TOKEN, TEST_PORTFOLIO_ID))
        .thenReturn(ResponseEntity.noContent().build());

    mockMvc
        .perform(delete(PORTFOLIO).session(authenticatedSession()).with(csrf()))
        .andExpect(status().isNoContent())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(content().string(""));

    verify(portfolioClient).deletePortfolio(TEST_USER_ACCESS_TOKEN, TEST_PORTFOLIO_ID);
  }

  @Test
  void unauthenticatedRequestIsRejectedWithoutCallingPortfolioService() throws Exception {
    mockMvc
        .perform(get(ME))
        .andExpect(status().isUnauthorized())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(jsonPath("$.code").value("BFF-001"));
  }

  @Test
  void downstreamConnectionFailureUsesSafeBffError() throws Exception {
    when(portfolioClient.retrievePortfolio(TEST_USER_ACCESS_TOKEN, TEST_PORTFOLIO_ID))
        .thenThrow(new ResourceAccessException("private downstream details"));

    mockMvc
        .perform(get(PORTFOLIO).session(authenticatedSession()))
        .andExpect(status().isServiceUnavailable())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(jsonPath("$.code").value("BFF-006"))
        .andExpect(
            jsonPath("$.description")
                .value("The service is temporarily unavailable. Please try again later."));
  }

  @Test
  void downstreamResponseWithoutBodyUsesSafeBffError() throws Exception {
    when(portfolioClient.retrievePortfolio(TEST_USER_ACCESS_TOKEN, TEST_PORTFOLIO_ID))
        .thenReturn(ResponseEntity.ok().build());

    mockMvc
        .perform(get(PORTFOLIO).session(authenticatedSession()))
        .andExpect(status().isBadGateway())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(jsonPath("$.code").value("BFF-005"))
        .andExpect(
            jsonPath("$.description").value("Something went wrong. Please try again later."));
  }

  private static String resourceBody(String resourceName) throws IOException {
    try (var input =
        PortfolioControllerIntegrationTest.class
            .getClassLoader()
            .getResourceAsStream(resourceName)) {
      if (input == null) {
        throw new IllegalStateException("Test resource not found: " + resourceName);
      }
      return new String(input.readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  private MockHttpSession authenticatedSession() {
    return PortfolioTestHelper.authenticatedSession(sessionLifetime);
  }
}
