package com.tychewealth.asset.service.impl;

import static com.tychewealth.asset.AssetTestData.ASSET_ID;
import static com.tychewealth.asset.AssetTestData.HAS_NEXT;
import static com.tychewealth.asset.AssetTestData.IMPORT_ID;
import static com.tychewealth.asset.AssetTestData.LIMIT;
import static com.tychewealth.asset.AssetTestData.PAGE;
import static com.tychewealth.asset.AssetTestData.PORTFOLIO_ID;
import static com.tychewealth.asset.AssetTestData.TOTAL_COUNT;
import static com.tychewealth.asset.AssetTestData.assetResponseDto;
import static com.tychewealth.asset.AssetTestData.batchRequestDto;
import static com.tychewealth.asset.AssetTestData.createRequestDto;
import static com.tychewealth.asset.AssetTestData.importResponseDto;
import static com.tychewealth.asset.AssetTestData.updateRequestDto;
import static com.tychewealth.constants.UserApiTestConstants.TEST_USER_ACCESS_TOKEN;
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
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.web.client.RestClientException;

class BffAssetServiceImplTest {
  private final PortfolioClient portfolioClient = mock(PortfolioClient.class);
  private final BffAssetServiceImpl service =
      new BffAssetServiceImpl(portfolioClient, new BffSessionHelper());

  @Test
  void createAssetForwardsAuthenticationAndRequest() {
    var request = PortfolioTestHelper.requestFor(PortfolioTestHelper.authenticatedSession());
    when(portfolioClient.createAsset(TEST_USER_ACCESS_TOKEN, PORTFOLIO_ID, createRequestDto()))
        .thenReturn(ResponseEntity.ok(assetResponseDto()));

    assertThat(service.createAsset(request, PORTFOLIO_ID, createRequestDto()))
        .isEqualTo(assetResponseDto());
    verify(portfolioClient).createAsset(TEST_USER_ACCESS_TOKEN, PORTFOLIO_ID, createRequestDto());
  }

  @Test
  void listAssetsPreservesPaginationHeaders() {
    var request = PortfolioTestHelper.requestFor(PortfolioTestHelper.authenticatedSession());
    when(portfolioClient.listAssets(TEST_USER_ACCESS_TOKEN, PORTFOLIO_ID, PAGE, LIMIT))
        .thenReturn(
            ResponseEntity.ok()
                .header("X-Total-Count", TOTAL_COUNT)
                .header("X-Page", Integer.toString(PAGE))
                .header("X-Limit", Integer.toString(LIMIT))
                .header("X-Has-Next", HAS_NEXT)
                .body(List.of(assetResponseDto())));

    var result = service.listAssets(request, PORTFOLIO_ID, PAGE, LIMIT);

    assertThat(result.assets()).containsExactly(assetResponseDto());
    assertThat(result.totalCount()).isEqualTo(TOTAL_COUNT);
    assertThat(result.page()).isEqualTo(Integer.toString(PAGE));
    assertThat(result.limit()).isEqualTo(Integer.toString(LIMIT));
    assertThat(result.hasNext()).isEqualTo(HAS_NEXT);
  }

  @Test
  void retrieveAndUpdateAssetForwardIdentifiersAndRequest() {
    var request = PortfolioTestHelper.requestFor(PortfolioTestHelper.authenticatedSession());
    when(portfolioClient.retrieveAsset(TEST_USER_ACCESS_TOKEN, PORTFOLIO_ID, ASSET_ID))
        .thenReturn(ResponseEntity.ok(assetResponseDto()));
    when(portfolioClient.updateAsset(
            TEST_USER_ACCESS_TOKEN, PORTFOLIO_ID, ASSET_ID, updateRequestDto()))
        .thenReturn(ResponseEntity.ok(assetResponseDto()));

    assertThat(service.retrieveAsset(request, PORTFOLIO_ID, ASSET_ID))
        .isEqualTo(assetResponseDto());
    assertThat(service.updateAsset(request, PORTFOLIO_ID, ASSET_ID, updateRequestDto()))
        .isEqualTo(assetResponseDto());
  }

  @Test
  void deleteAssetForwardsIdentifiers() {
    var request = PortfolioTestHelper.requestFor(PortfolioTestHelper.authenticatedSession());
    when(portfolioClient.deleteAsset(TEST_USER_ACCESS_TOKEN, PORTFOLIO_ID, ASSET_ID))
        .thenReturn(ResponseEntity.noContent().build());

    service.deleteAsset(request, PORTFOLIO_ID, ASSET_ID);

    verify(portfolioClient).deleteAsset(TEST_USER_ACCESS_TOKEN, PORTFOLIO_ID, ASSET_ID);
  }

  @Test
  void batchImportOperationsForwardPayloadAndFile() {
    var request = PortfolioTestHelper.requestFor(PortfolioTestHelper.authenticatedSession());
    var file = new ByteArrayResource("asset data".getBytes());
    when(portfolioClient.createBatchFromImportedAssets(
            TEST_USER_ACCESS_TOKEN, PORTFOLIO_ID, batchRequestDto()))
        .thenReturn(ResponseEntity.ok(List.of(assetResponseDto())));
    when(portfolioClient.importAssets(TEST_USER_ACCESS_TOKEN, file))
        .thenReturn(ResponseEntity.ok(importResponseDto()));
    when(portfolioClient.retrieveImportedAssets(TEST_USER_ACCESS_TOKEN, IMPORT_ID))
        .thenReturn(ResponseEntity.ok(importResponseDto()));

    assertThat(service.createBatchFromImportedAssets(request, PORTFOLIO_ID, batchRequestDto()))
        .containsExactly(assetResponseDto());
    assertThat(service.importAssets(request, file)).isEqualTo(importResponseDto());
    assertThat(service.retrieveImportedAssets(request, IMPORT_ID)).isEqualTo(importResponseDto());
  }

  @Test
  void assetsRequireAnAuthenticatedSession() {
    assertThatThrownBy(() -> service.listAssets(new MockHttpServletRequest(), PORTFOLIO_ID, 0, 10))
        .isInstanceOf(AuthenticationCredentialsNotFoundException.class);
    verifyNoInteractions(portfolioClient);
  }

  @Test
  void createRejectsMissingDownstreamBody() {
    var request = PortfolioTestHelper.requestFor(PortfolioTestHelper.authenticatedSession());
    when(portfolioClient.createAsset(TEST_USER_ACCESS_TOKEN, PORTFOLIO_ID, createRequestDto()))
        .thenReturn(ResponseEntity.ok().build());

    assertThatThrownBy(() -> service.createAsset(request, PORTFOLIO_ID, createRequestDto()))
        .isInstanceOf(RestClientException.class);
  }
}
