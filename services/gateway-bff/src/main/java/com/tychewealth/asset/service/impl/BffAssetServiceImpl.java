package com.tychewealth.asset.service.impl;

import com.tychewealth.asset.service.AssetListResult;
import com.tychewealth.asset.service.BffAssetService;
import com.tychewealth.auth.session.BffAuthentication;
import com.tychewealth.portfolioclient.PortfolioClient;
import com.tychewealth.portfolioclient.dto.asset.request.AssetBatchCreateRequestDto;
import com.tychewealth.portfolioclient.dto.asset.request.AssetCreateRequestDto;
import com.tychewealth.portfolioclient.dto.asset.request.AssetUpdateRequestDto;
import com.tychewealth.portfolioclient.dto.asset.response.AssetImportResponseDto;
import com.tychewealth.portfolioclient.dto.asset.response.AssetResponseDto;
import com.tychewealth.shared.session.BffSessionHelper;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

@Service
public class BffAssetServiceImpl implements BffAssetService {
  private static final String ASSET_SERVICE_RESPONSE_BODY_REQUIRED =
      "Portfolio Service response body is required";
  private static final String X_TOTAL_COUNT = "X-Total-Count";
  private static final String X_PAGE = "X-Page";
  private static final String X_LIMIT = "X-Limit";
  private static final String X_HAS_NEXT = "X-Has-Next";

  private final PortfolioClient portfolioClient;
  private final BffSessionHelper sessionHelper;

  public BffAssetServiceImpl(PortfolioClient portfolioClient, BffSessionHelper sessionHelper) {
    this.portfolioClient = Objects.requireNonNull(portfolioClient);
    this.sessionHelper = Objects.requireNonNull(sessionHelper);
  }

  @Override
  public AssetResponseDto createAsset(
      HttpServletRequest servletRequest, Long portfolioId, AssetCreateRequestDto request) {
    return withAuthentication(
        servletRequest,
        authentication ->
            requireResponseBody(
                portfolioClient
                    .createAsset(authentication.accessToken(), portfolioId, request)
                    .getBody()));
  }

  @Override
  public AssetListResult listAssets(
      HttpServletRequest servletRequest, Long portfolioId, int page, int limit) {
    return withAuthentication(
        servletRequest,
        authentication -> {
          var response =
              portfolioClient.listAssets(authentication.accessToken(), portfolioId, page, limit);
          return new AssetListResult(
              requireResponseBody(response.getBody()),
              response.getHeaders().getFirst(X_TOTAL_COUNT),
              response.getHeaders().getFirst(X_PAGE),
              response.getHeaders().getFirst(X_LIMIT),
              response.getHeaders().getFirst(X_HAS_NEXT));
        });
  }

  @Override
  public AssetResponseDto retrieveAsset(
      HttpServletRequest servletRequest, Long portfolioId, Long assetId) {
    return withAuthentication(
        servletRequest,
        authentication ->
            requireResponseBody(
                portfolioClient
                    .retrieveAsset(authentication.accessToken(), portfolioId, assetId)
                    .getBody()));
  }

  @Override
  public AssetResponseDto updateAsset(
      HttpServletRequest servletRequest,
      Long portfolioId,
      Long assetId,
      AssetUpdateRequestDto request) {
    return withAuthentication(
        servletRequest,
        authentication ->
            requireResponseBody(
                portfolioClient
                    .updateAsset(authentication.accessToken(), portfolioId, assetId, request)
                    .getBody()));
  }

  @Override
  public void deleteAsset(HttpServletRequest servletRequest, Long portfolioId, Long assetId) {
    withAuthentication(
        servletRequest,
        authentication -> {
          portfolioClient.deleteAsset(authentication.accessToken(), portfolioId, assetId);
          return null;
        });
  }

  @Override
  public List<AssetResponseDto> createBatchFromImportedAssets(
      HttpServletRequest servletRequest, Long portfolioId, AssetBatchCreateRequestDto request) {
    return withAuthentication(
        servletRequest,
        authentication ->
            requireResponseBody(
                portfolioClient
                    .createBatchFromImportedAssets(
                        authentication.accessToken(), portfolioId, request)
                    .getBody()));
  }

  @Override
  public AssetImportResponseDto importAssets(HttpServletRequest servletRequest, Resource file) {
    return withAuthentication(
        servletRequest,
        authentication ->
            requireResponseBody(
                portfolioClient.importAssets(authentication.accessToken(), file).getBody()));
  }

  @Override
  public AssetImportResponseDto retrieveImportedAssets(
      HttpServletRequest servletRequest, String importId) {
    return withAuthentication(
        servletRequest,
        authentication ->
            requireResponseBody(
                portfolioClient
                    .retrieveImportedAssets(authentication.accessToken(), importId)
                    .getBody()));
  }

  private <T> T withAuthentication(
      HttpServletRequest servletRequest, Function<BffAuthentication, T> operation) {
    var session = sessionHelper.requireSession(servletRequest);
    synchronized (session) {
      return operation.apply(sessionHelper.requireAuthentication(session));
    }
  }

  private <T> T requireResponseBody(T body) {
    if (body == null) {
      throw new RestClientException(ASSET_SERVICE_RESPONSE_BODY_REQUIRED);
    }
    return body;
  }
}
