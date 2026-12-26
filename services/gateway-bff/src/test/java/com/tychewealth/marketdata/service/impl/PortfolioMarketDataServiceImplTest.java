package com.tychewealth.marketdata.service.impl;

import static com.tychewealth.constants.UserApiTestConstants.TEST_USER_ACCESS_TOKEN;
import static com.tychewealth.marketdata.MarketDataTestData.HISTORY_FROM;
import static com.tychewealth.marketdata.MarketDataTestData.HISTORY_TO;
import static com.tychewealth.marketdata.MarketDataTestData.assetIds;
import static com.tychewealth.marketdata.MarketDataTestData.assetMarketPriceDto;
import static com.tychewealth.marketdata.MarketDataTestData.assetPriceCheckpointDto;
import static com.tychewealth.marketdata.MarketDataTestData.portfolioIds;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.tychewealth.portfolio.PortfolioTestHelper;
import com.tychewealth.portfolioclient.PortfolioClient;
import com.tychewealth.shared.session.BffSessionHelper;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.web.client.RestClientException;

class PortfolioMarketDataServiceImplTest {
  private final PortfolioClient portfolioClient = mock(PortfolioClient.class);
  private final PortfolioMarketDataServiceImpl service =
      new PortfolioMarketDataServiceImpl(portfolioClient, new BffSessionHelper());

  @Test
  void getLatestPricesForwardsSessionTokenAndFilters() {
    var request = PortfolioTestHelper.requestFor(PortfolioTestHelper.authenticatedSession());
    var prices = List.of(assetMarketPriceDto());
    when(portfolioClient.getLatestPrices(TEST_USER_ACCESS_TOKEN, portfolioIds(), assetIds()))
        .thenReturn(ResponseEntity.ok(prices));

    assertThat(service.getLatestPrices(request, portfolioIds(), assetIds())).isEqualTo(prices);

    verify(portfolioClient).getLatestPrices(TEST_USER_ACCESS_TOKEN, portfolioIds(), assetIds());
  }

  @Test
  void getPriceHistoryForwardsSessionTokenFiltersAndRange() {
    var request = PortfolioTestHelper.requestFor(PortfolioTestHelper.authenticatedSession());
    var checkpoints = List.of(assetPriceCheckpointDto());
    when(portfolioClient.getPriceHistory(
            TEST_USER_ACCESS_TOKEN, portfolioIds(), assetIds(), HISTORY_FROM, HISTORY_TO))
        .thenReturn(ResponseEntity.ok(checkpoints));

    assertThat(
            service.getPriceHistory(request, portfolioIds(), assetIds(), HISTORY_FROM, HISTORY_TO))
        .isEqualTo(checkpoints);

    verify(portfolioClient)
        .getPriceHistory(
            TEST_USER_ACCESS_TOKEN, portfolioIds(), assetIds(), HISTORY_FROM, HISTORY_TO);
  }

  @Test
  void marketDataRequiresAnAuthenticatedSession() {
    assertThatThrownBy(() -> service.getLatestPrices(new MockHttpServletRequest(), null, null))
        .isInstanceOf(AuthenticationCredentialsNotFoundException.class);

    verifyNoInteractions(portfolioClient);
  }

  @Test
  void latestPricesRejectsMissingDownstreamBody() {
    var request = PortfolioTestHelper.requestFor(PortfolioTestHelper.authenticatedSession());
    when(portfolioClient.getLatestPrices(TEST_USER_ACCESS_TOKEN, null, null))
        .thenReturn(ResponseEntity.ok().build());

    assertThatThrownBy(() -> service.getLatestPrices(request, null, null))
        .isInstanceOf(RestClientException.class);
  }
}
