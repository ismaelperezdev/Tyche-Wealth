package com.tychewealth.portfolio.service;

import static com.tychewealth.constants.PortfolioApiTestConstants.TEST_PORTFOLIO_HAS_NEXT;
import static com.tychewealth.constants.PortfolioApiTestConstants.TEST_PORTFOLIO_ID;
import static com.tychewealth.constants.PortfolioApiTestConstants.TEST_PORTFOLIO_LIMIT;
import static com.tychewealth.constants.PortfolioApiTestConstants.TEST_PORTFOLIO_PAGE;
import static com.tychewealth.constants.PortfolioApiTestConstants.TEST_PORTFOLIO_TOTAL_COUNT;
import static com.tychewealth.constants.PortfolioApiTestConstants.TEST_PORTFOLIO_VALUATION_FROM;
import static com.tychewealth.constants.PortfolioApiTestConstants.TEST_PORTFOLIO_VALUATION_TO;
import static com.tychewealth.constants.UserApiTestConstants.TEST_USER_ACCESS_TOKEN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.tychewealth.portfolio.PortfolioTestData;
import com.tychewealth.portfolio.PortfolioTestHelper;
import com.tychewealth.portfolio.service.impl.BffPortfolioServiceImpl;
import com.tychewealth.portfolioclient.PortfolioClient;
import com.tychewealth.portfolioclient.dto.portfolio.response.PortfolioResponseDto;
import com.tychewealth.shared.session.BffSessionHelper;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;

class BffPortfolioServiceTest {
  private final PortfolioClient portfolioClient = mock(PortfolioClient.class);
  private final BffPortfolioService portfolioService =
      new BffPortfolioServiceImpl(portfolioClient, new BffSessionHelper());

  @Test
  void listPortfoliosUsesSessionTokenPaginationAndForwardsPageMetadata() {
    var request = PortfolioTestHelper.requestFor(PortfolioTestHelper.authenticatedSession());
    List<PortfolioResponseDto> portfolios = List.of(PortfolioTestData.portfolioResponseDto());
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
                .body(portfolios));

    var result =
        portfolioService.listPortfolios(
            request, Integer.parseInt(TEST_PORTFOLIO_PAGE), Integer.parseInt(TEST_PORTFOLIO_LIMIT));

    verify(portfolioClient)
        .listPortfolios(
            TEST_USER_ACCESS_TOKEN,
            Integer.parseInt(TEST_PORTFOLIO_PAGE),
            Integer.parseInt(TEST_PORTFOLIO_LIMIT));
    assertThat(result.portfolios()).isEqualTo(portfolios);
    assertThat(result.totalCount()).isEqualTo(TEST_PORTFOLIO_TOTAL_COUNT);
    assertThat(result.page()).isEqualTo(TEST_PORTFOLIO_PAGE);
    assertThat(result.limit()).isEqualTo(TEST_PORTFOLIO_LIMIT);
    assertThat(result.hasNext()).isEqualTo(TEST_PORTFOLIO_HAS_NEXT);
  }

  @Test
  void retrievePortfolioUsesSessionTokenAndPortfolioId() {
    var request = PortfolioTestHelper.requestFor(PortfolioTestHelper.authenticatedSession());
    var response = PortfolioTestData.portfolioResponseDto();
    when(portfolioClient.retrievePortfolio(TEST_USER_ACCESS_TOKEN, TEST_PORTFOLIO_ID))
        .thenReturn(ResponseEntity.ok(response));

    assertThat(portfolioService.retrievePortfolio(request, TEST_PORTFOLIO_ID)).isSameAs(response);

    verify(portfolioClient).retrievePortfolio(TEST_USER_ACCESS_TOKEN, TEST_PORTFOLIO_ID);
  }

  @Test
  void getPortfolioValuationForwardsDateRange() {
    var request = PortfolioTestHelper.requestFor(PortfolioTestHelper.authenticatedSession());
    var valuation = PortfolioTestData.portfolioValuationResponseDto();
    when(portfolioClient.getPortfolioValuation(
            TEST_USER_ACCESS_TOKEN,
            TEST_PORTFOLIO_ID,
            TEST_PORTFOLIO_VALUATION_FROM,
            TEST_PORTFOLIO_VALUATION_TO))
        .thenReturn(ResponseEntity.ok(valuation));

    assertThat(
            portfolioService.getPortfolioValuation(
                request,
                TEST_PORTFOLIO_ID,
                TEST_PORTFOLIO_VALUATION_FROM,
                TEST_PORTFOLIO_VALUATION_TO))
        .isSameAs(valuation);

    verify(portfolioClient)
        .getPortfolioValuation(
            TEST_USER_ACCESS_TOKEN,
            TEST_PORTFOLIO_ID,
            TEST_PORTFOLIO_VALUATION_FROM,
            TEST_PORTFOLIO_VALUATION_TO);
  }

  @Test
  void createPortfolioUsesSessionTokenAndRequest() {
    var request = PortfolioTestHelper.requestFor(PortfolioTestHelper.authenticatedSession());
    var create = PortfolioTestData.portfolioCreateRequestDto();
    var response = PortfolioTestData.portfolioResponseDto();
    when(portfolioClient.createPortfolio(TEST_USER_ACCESS_TOKEN, create))
        .thenReturn(ResponseEntity.status(201).body(response));

    assertThat(portfolioService.createPortfolio(request, create)).isSameAs(response);

    verify(portfolioClient).createPortfolio(TEST_USER_ACCESS_TOKEN, create);
  }

  @Test
  void updatePortfolioUsesSessionTokenIdAndRequest() {
    var request = PortfolioTestHelper.requestFor(PortfolioTestHelper.authenticatedSession());
    var update = PortfolioTestData.portfolioUpdateRequestDto();
    var response = PortfolioTestData.portfolioResponseDto();
    when(portfolioClient.updatePortfolio(TEST_USER_ACCESS_TOKEN, TEST_PORTFOLIO_ID, update))
        .thenReturn(ResponseEntity.ok(response));

    assertThat(portfolioService.updatePortfolio(request, TEST_PORTFOLIO_ID, update))
        .isSameAs(response);

    verify(portfolioClient).updatePortfolio(TEST_USER_ACCESS_TOKEN, TEST_PORTFOLIO_ID, update);
  }

  @Test
  void deletePortfolioUsesSessionTokenAndPortfolioId() {
    var request = PortfolioTestHelper.requestFor(PortfolioTestHelper.authenticatedSession());
    when(portfolioClient.deletePortfolio(TEST_USER_ACCESS_TOKEN, TEST_PORTFOLIO_ID))
        .thenReturn(ResponseEntity.noContent().build());

    portfolioService.deletePortfolio(request, TEST_PORTFOLIO_ID);

    verify(portfolioClient).deletePortfolio(TEST_USER_ACCESS_TOKEN, TEST_PORTFOLIO_ID);
  }

  @Test
  void portfolioOperationsRequireAnAuthenticatedSession() {
    assertThatThrownBy(
            () ->
                portfolioService.retrievePortfolio(new MockHttpServletRequest(), TEST_PORTFOLIO_ID))
        .isInstanceOf(AuthenticationCredentialsNotFoundException.class);

    verifyNoInteractions(portfolioClient);
  }
}
