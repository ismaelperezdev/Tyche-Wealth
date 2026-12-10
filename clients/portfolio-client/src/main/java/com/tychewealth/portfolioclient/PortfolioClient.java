package com.tychewealth.portfolioclient;

import com.tychewealth.portfolioclient.dto.asset.request.AssetBatchCreateRequestDto;
import com.tychewealth.portfolioclient.dto.asset.request.AssetCreateRequestDto;
import com.tychewealth.portfolioclient.dto.asset.request.AssetUpdateRequestDto;
import com.tychewealth.portfolioclient.dto.asset.response.AssetImportResponseDto;
import com.tychewealth.portfolioclient.dto.asset.response.AssetResponseDto;
import com.tychewealth.portfolioclient.dto.marketdata.response.AssetMarketPriceDto;
import com.tychewealth.portfolioclient.dto.marketdata.response.AssetPriceCheckpointDto;
import com.tychewealth.portfolioclient.dto.portfolio.request.PortfolioCreateRequestDto;
import com.tychewealth.portfolioclient.dto.portfolio.request.PortfolioUpdateRequestDto;
import com.tychewealth.portfolioclient.dto.portfolio.response.PortfolioResponseDto;
import com.tychewealth.portfolioclient.dto.portfolio.response.PortfolioValuationResponseDto;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriBuilder;

/** HTTP client for the user-facing portfolio, asset, import, and market-data endpoints. */
public class PortfolioClient {

  private static final String PORTFOLIO_PATH = "/tyche-wealth/portfolio-service/v1/portfolio";
  private static final String PORTFOLIO_ME_PATH = PORTFOLIO_PATH + "/me";
  private static final String ASSET_IMPORT_PATH =
      "/tyche-wealth/portfolio-service/v1/assets/import";
  private static final String PORTFOLIO_ASSET_PATH =
      "/tyche-wealth/portfolio-service/v1/me/{portfolioId}/assets";
  private static final String PORTFOLIO_ASSET_ID_PATH = PORTFOLIO_ASSET_PATH + "/{assetId}";
  private static final String PORTFOLIO_ASSET_BATCH_PATH = PORTFOLIO_ASSET_PATH + "/batch";
  private static final String MARKET_DATA_PATH = PORTFOLIO_PATH + "/market-data";
  private static final String PAGE_PARAM = "page";
  private static final String LIMIT_PARAM = "limit";

  private final RestClient restClient;

  public PortfolioClient(RestClient restClient) {
    this.restClient = Objects.requireNonNull(restClient, "restClient must not be null");
  }

  public ResponseEntity<List<PortfolioResponseDto>> listPortfolios(
      String accessToken, int page, int limit) {
    return restClient
        .get()
        .uri(
            uriBuilder ->
                uriBuilder
                    .path(PORTFOLIO_ME_PATH)
                    .queryParam(PAGE_PARAM, page)
                    .queryParam(LIMIT_PARAM, limit)
                    .build())
        .headers(headers -> addBearerToken(headers, accessToken))
        .retrieve()
        .toEntity(new ParameterizedTypeReference<>() {});
  }

  public ResponseEntity<PortfolioResponseDto> retrievePortfolio(
      String accessToken, Long portfolioId) {
    return restClient
        .get()
        .uri(PORTFOLIO_ME_PATH + "/{portfolioId}", portfolioId)
        .headers(headers -> addBearerToken(headers, accessToken))
        .retrieve()
        .toEntity(PortfolioResponseDto.class);
  }

  public ResponseEntity<PortfolioValuationResponseDto> getPortfolioValuation(
      String accessToken, Long portfolioId, Instant from, Instant to) {
    return restClient
        .get()
        .uri(
            uriBuilder -> {
              uriBuilder.path(PORTFOLIO_ME_PATH + "/{portfolioId}/valuation");
              if (from != null) {
                uriBuilder.queryParam("from", from);
              }
              if (to != null) {
                uriBuilder.queryParam("to", to);
              }
              return uriBuilder.build(portfolioId);
            })
        .headers(headers -> addBearerToken(headers, accessToken))
        .retrieve()
        .toEntity(PortfolioValuationResponseDto.class);
  }

  public ResponseEntity<PortfolioResponseDto> createPortfolio(
      String accessToken, PortfolioCreateRequestDto request) {
    return restClient
        .post()
        .uri(PORTFOLIO_PATH)
        .headers(headers -> addBearerToken(headers, accessToken))
        .body(request)
        .retrieve()
        .toEntity(PortfolioResponseDto.class);
  }

  public ResponseEntity<PortfolioResponseDto> updatePortfolio(
      String accessToken, Long portfolioId, PortfolioUpdateRequestDto request) {
    return restClient
        .patch()
        .uri(PORTFOLIO_ME_PATH + "/{portfolioId}", portfolioId)
        .headers(headers -> addBearerToken(headers, accessToken))
        .body(request)
        .retrieve()
        .toEntity(PortfolioResponseDto.class);
  }

  public ResponseEntity<Void> deletePortfolio(String accessToken, Long portfolioId) {
    return restClient
        .delete()
        .uri(PORTFOLIO_ME_PATH + "/{portfolioId}", portfolioId)
        .headers(headers -> addBearerToken(headers, accessToken))
        .retrieve()
        .toBodilessEntity();
  }

  public ResponseEntity<AssetResponseDto> createAsset(
      String accessToken, Long portfolioId, AssetCreateRequestDto request) {
    return restClient
        .post()
        .uri(PORTFOLIO_ASSET_PATH, portfolioId)
        .headers(headers -> addBearerToken(headers, accessToken))
        .body(request)
        .retrieve()
        .toEntity(AssetResponseDto.class);
  }

  public ResponseEntity<List<AssetResponseDto>> listAssets(
      String accessToken, Long portfolioId, int page, int limit) {
    return restClient
        .get()
        .uri(
            uriBuilder ->
                uriBuilder
                    .path(PORTFOLIO_ASSET_PATH)
                    .queryParam(PAGE_PARAM, page)
                    .queryParam(LIMIT_PARAM, limit)
                    .build(portfolioId))
        .headers(headers -> addBearerToken(headers, accessToken))
        .retrieve()
        .toEntity(new ParameterizedTypeReference<>() {});
  }

  public ResponseEntity<AssetResponseDto> retrieveAsset(
      String accessToken, Long portfolioId, Long assetId) {
    return restClient
        .get()
        .uri(PORTFOLIO_ASSET_ID_PATH, portfolioId, assetId)
        .headers(headers -> addBearerToken(headers, accessToken))
        .retrieve()
        .toEntity(AssetResponseDto.class);
  }

  public ResponseEntity<AssetResponseDto> updateAsset(
      String accessToken, Long portfolioId, Long assetId, AssetUpdateRequestDto request) {
    return restClient
        .patch()
        .uri(PORTFOLIO_ASSET_ID_PATH, portfolioId, assetId)
        .headers(headers -> addBearerToken(headers, accessToken))
        .body(request)
        .retrieve()
        .toEntity(AssetResponseDto.class);
  }

  public ResponseEntity<Void> deleteAsset(String accessToken, Long portfolioId, Long assetId) {
    return restClient
        .delete()
        .uri(PORTFOLIO_ASSET_ID_PATH, portfolioId, assetId)
        .headers(headers -> addBearerToken(headers, accessToken))
        .retrieve()
        .toBodilessEntity();
  }

  public ResponseEntity<List<AssetResponseDto>> createBatchFromImportedAssets(
      String accessToken, Long portfolioId, AssetBatchCreateRequestDto request) {
    return restClient
        .post()
        .uri(PORTFOLIO_ASSET_BATCH_PATH, portfolioId)
        .headers(headers -> addBearerToken(headers, accessToken))
        .body(request)
        .retrieve()
        .toEntity(new ParameterizedTypeReference<>() {});
  }

  public ResponseEntity<AssetImportResponseDto> importAssets(String accessToken, Resource file) {
    MultipartBodyBuilder multipartBodyBuilder = new MultipartBodyBuilder();
    multipartBodyBuilder.part("file", file);
    MultiValueMap<String, HttpEntity<?>> multipartBody = multipartBodyBuilder.build();

    return restClient
        .post()
        .uri(ASSET_IMPORT_PATH)
        .headers(headers -> addBearerToken(headers, accessToken))
        .contentType(MediaType.MULTIPART_FORM_DATA)
        .body(multipartBody)
        .retrieve()
        .toEntity(AssetImportResponseDto.class);
  }

  public ResponseEntity<AssetImportResponseDto> retrieveImportedAssets(
      String accessToken, String importId) {
    return restClient
        .get()
        .uri(ASSET_IMPORT_PATH + "/{importId}", importId)
        .headers(headers -> addBearerToken(headers, accessToken))
        .retrieve()
        .toEntity(AssetImportResponseDto.class);
  }

  public ResponseEntity<List<AssetMarketPriceDto>> getLatestPrices(
      String accessToken, List<Long> portfolioIds, List<Long> assetIds) {
    return restClient
        .get()
        .uri(
            uriBuilder -> {
              uriBuilder.path(MARKET_DATA_PATH + "/latest");
              addQueryParam(uriBuilder, "portfolioIds", portfolioIds);
              addQueryParam(uriBuilder, "assetIds", assetIds);
              return uriBuilder.build();
            })
        .headers(headers -> addBearerToken(headers, accessToken))
        .retrieve()
        .toEntity(new ParameterizedTypeReference<>() {});
  }

  public ResponseEntity<List<AssetPriceCheckpointDto>> getPriceHistory(
      String accessToken, List<Long> portfolioIds, List<Long> assetIds, Instant from, Instant to) {
    return restClient
        .get()
        .uri(
            uriBuilder -> {
              uriBuilder.path(MARKET_DATA_PATH + "/history");
              addQueryParam(uriBuilder, "portfolioIds", portfolioIds);
              addQueryParam(uriBuilder, "assetIds", assetIds);
              if (from != null) {
                uriBuilder.queryParam("from", from);
              }
              if (to != null) {
                uriBuilder.queryParam("to", to);
              }
              return uriBuilder.build();
            })
        .headers(headers -> addBearerToken(headers, accessToken))
        .retrieve()
        .toEntity(new ParameterizedTypeReference<>() {});
  }

  private static void addQueryParam(UriBuilder uriBuilder, String name, List<Long> values) {
    if (values != null && !values.isEmpty()) {
      uriBuilder.queryParam(name, values.toArray());
    }
  }

  private static void addBearerToken(HttpHeaders headers, String accessToken) {
    if (accessToken != null && !accessToken.isBlank()) {
      headers.setBearerAuth(accessToken);
    }
  }
}
