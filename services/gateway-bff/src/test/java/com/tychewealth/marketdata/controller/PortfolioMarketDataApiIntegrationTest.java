package com.tychewealth.marketdata.controller;

import static com.tychewealth.constants.UserApiTestConstants.TEST_USER_ACCESS_TOKEN;
import static com.tychewealth.marketdata.MarketDataTestData.ASSET_ID;
import static com.tychewealth.marketdata.MarketDataTestData.CAPTURED_AT;
import static com.tychewealth.marketdata.MarketDataTestData.HISTORY_FROM;
import static com.tychewealth.marketdata.MarketDataTestData.HISTORY_TO;
import static com.tychewealth.marketdata.MarketDataTestData.PORTFOLIO_ID;
import static com.tychewealth.marketdata.MarketDataTestData.assetIds;
import static com.tychewealth.marketdata.MarketDataTestData.assetMarketPriceDto;
import static com.tychewealth.marketdata.MarketDataTestData.assetPriceCheckpointDto;
import static com.tychewealth.marketdata.MarketDataTestData.portfolioIds;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tychewealth.marketdata.controller.impl.PortfolioMarketDataApiController;
import com.tychewealth.marketdata.mapper.PortfolioMarketDataMapper;
import com.tychewealth.marketdata.service.impl.PortfolioMarketDataServiceImpl;
import com.tychewealth.portfolio.PortfolioTestHelper;
import com.tychewealth.portfolioclient.PortfolioClient;
import com.tychewealth.shared.config.BffSecurityConfiguration;
import com.tychewealth.shared.error.handler.ErrorHandler;
import com.tychewealth.shared.session.BffSessionLifetime;
import com.tychewealth.testconfig.BffMvcTestConfiguration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.HttpClientErrorException;

@SpringBootTest(
    classes = {
      BffSecurityConfiguration.class,
      ErrorHandler.class,
      PortfolioMarketDataApiController.class,
      PortfolioMarketDataServiceImpl.class,
      BffMvcTestConfiguration.class,
      PortfolioMarketDataApiIntegrationTest.MapperConfiguration.class
    })
@AutoConfigureMockMvc
class PortfolioMarketDataApiIntegrationTest {
  private static final String LATEST = "/api/portfolio/market-data/latest";
  private static final String HISTORY = "/api/portfolio/market-data/history";

  @Autowired private MockMvc mockMvc;
  @Autowired private BffSessionLifetime sessionLifetime;
  @MockitoBean private PortfolioClient portfolioClient;

  @TestConfiguration(proxyBeanMethods = false)
  static class MapperConfiguration {
    @Bean
    PortfolioMarketDataMapper portfolioMarketDataMapper() {
      return Mappers.getMapper(PortfolioMarketDataMapper.class);
    }
  }

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void latestPricesForwardsFiltersAndReturnsMappedResults() throws Exception {
    when(portfolioClient.getLatestPrices(TEST_USER_ACCESS_TOKEN, portfolioIds(), null))
        .thenReturn(ResponseEntity.ok(List.of(assetMarketPriceDto())));

    mockMvc
        .perform(
            get(LATEST)
                .param("portfolioIds", PORTFOLIO_ID.toString())
                .session(PortfolioTestHelper.authenticatedSession(sessionLifetime)))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(jsonPath("$[0].assetId").value(ASSET_ID))
        .andExpect(jsonPath("$[0].portfolioId").value(PORTFOLIO_ID))
        .andExpect(jsonPath("$[0].symbol").value("AAPL"))
        .andExpect(jsonPath("$[0].marketPrice").value(125.50))
        .andExpect(jsonPath("$[0].capturedAt").value(CAPTURED_AT.toString()));

    verify(portfolioClient).getLatestPrices(TEST_USER_ACCESS_TOKEN, portfolioIds(), null);
  }

  @Test
  void historyForwardsOptionalFiltersAndRange() throws Exception {
    when(portfolioClient.getPriceHistory(
            TEST_USER_ACCESS_TOKEN, null, assetIds(), HISTORY_FROM, HISTORY_TO))
        .thenReturn(ResponseEntity.ok(List.of(assetPriceCheckpointDto())));

    mockMvc
        .perform(
            get(HISTORY)
                .param("assetIds", ASSET_ID.toString())
                .param("from", HISTORY_FROM.toString())
                .param("to", HISTORY_TO.toString())
                .session(PortfolioTestHelper.authenticatedSession(sessionLifetime)))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(jsonPath("$[0].assetId").value(ASSET_ID))
        .andExpect(jsonPath("$[0].price").value(125.50))
        .andExpect(jsonPath("$[0].capturedAt").value(CAPTURED_AT.toString()))
        .andExpect(jsonPath("$[0].bucketStart").value(HISTORY_FROM.toString()));

    verify(portfolioClient)
        .getPriceHistory(TEST_USER_ACCESS_TOKEN, null, assetIds(), HISTORY_FROM, HISTORY_TO);
  }

  @Test
  void bothSelectionTypesAreRejectedByPortfolioService() throws Exception {
    var errorBody =
        """
        {"code":"TYCHE-514","type":"PORTFOLIO_MARKET_DATA_SELECTION_INVALID",
         "description":"Portfolios and assets cannot be selected at the same time"}
        """
            .getBytes(java.nio.charset.StandardCharsets.UTF_8);
    when(portfolioClient.getLatestPrices(TEST_USER_ACCESS_TOKEN, portfolioIds(), assetIds()))
        .thenThrow(
            HttpClientErrorException.create(
                HttpStatus.BAD_REQUEST, "Bad Request", HttpHeaders.EMPTY, errorBody, null));

    mockMvc
        .perform(
            get(LATEST)
                .param("portfolioIds", PORTFOLIO_ID.toString())
                .param("assetIds", ASSET_ID.toString())
                .session(PortfolioTestHelper.authenticatedSession(sessionLifetime)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("TYCHE-514"))
        .andExpect(jsonPath("$.type").value("PORTFOLIO_MARKET_DATA_SELECTION_INVALID"));

    verify(portfolioClient).getLatestPrices(TEST_USER_ACCESS_TOKEN, portfolioIds(), assetIds());
  }

  @Test
  void unauthenticatedRequestIsRejected() throws Exception {
    mockMvc
        .perform(get(LATEST))
        .andExpect(status().isUnauthorized())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(jsonPath("$.code").value("BFF-001"));
  }
}
