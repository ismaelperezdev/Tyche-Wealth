package com.tychewealth.marketdata.controller;

import static com.tychewealth.marketdata.MarketDataTestData.HISTORY_FROM;
import static com.tychewealth.marketdata.MarketDataTestData.HISTORY_TO;
import static com.tychewealth.marketdata.MarketDataTestData.assetIds;
import static com.tychewealth.marketdata.MarketDataTestData.assetMarketPrice;
import static com.tychewealth.marketdata.MarketDataTestData.assetMarketPriceDto;
import static com.tychewealth.marketdata.MarketDataTestData.assetPriceCheckpoint;
import static com.tychewealth.marketdata.MarketDataTestData.assetPriceCheckpointDto;
import static com.tychewealth.marketdata.MarketDataTestData.portfolioIds;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tychewealth.marketdata.controller.impl.PortfolioMarketDataApiController;
import com.tychewealth.marketdata.mapper.PortfolioMarketDataMapper;
import com.tychewealth.marketdata.service.PortfolioMarketDataService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;

class PortfolioMarketDataApiControllerTest {
  private final PortfolioMarketDataService service = mock(PortfolioMarketDataService.class);
  private final PortfolioMarketDataMapper mapper = mock(PortfolioMarketDataMapper.class);
  private final PortfolioMarketDataApiController controller =
      new PortfolioMarketDataApiController(service, mapper);
  private final HttpServletRequest servletRequest = mock(HttpServletRequest.class);

  @Test
  void getLatestPricesMapsResultsAndDisablesCaching() {
    var upstream = assetMarketPriceDto();
    var mapped = assetMarketPrice();
    when(service.getLatestPrices(servletRequest, portfolioIds(), assetIds()))
        .thenReturn(List.of(upstream));
    when(mapper.toAssetMarketPrice(upstream)).thenReturn(mapped);

    var response = controller.getLatestPrices(portfolioIds(), assetIds(), servletRequest);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getHeaders().getCacheControl()).isEqualTo("no-store");
    assertThat(response.getBody()).containsExactly(mapped);
    verify(mapper).toAssetMarketPrice(upstream);
  }

  @Test
  void getPriceHistoryForwardsRangeMapsResultsAndDisablesCaching() {
    var upstream = assetPriceCheckpointDto();
    var mapped = assetPriceCheckpoint();
    when(service.getPriceHistory(
            servletRequest, portfolioIds(), assetIds(), HISTORY_FROM, HISTORY_TO))
        .thenReturn(List.of(upstream));
    when(mapper.toAssetPriceCheckpoint(upstream)).thenReturn(mapped);

    var response =
        controller.getPriceHistory(
            portfolioIds(), assetIds(), HISTORY_FROM, HISTORY_TO, servletRequest);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getHeaders().getCacheControl()).isEqualTo("no-store");
    assertThat(response.getBody()).containsExactly(mapped);
    assertThat(response.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
    verify(service)
        .getPriceHistory(servletRequest, portfolioIds(), assetIds(), HISTORY_FROM, HISTORY_TO);
    verify(mapper).toAssetPriceCheckpoint(upstream);
  }
}
