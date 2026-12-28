package com.tychewealth.asset;

import com.tychewealth.asset.dto.AssetBatchCreateRequest;
import com.tychewealth.asset.dto.AssetCreateRequest;
import com.tychewealth.asset.dto.AssetImportCandidate;
import com.tychewealth.asset.dto.AssetImportResponse;
import com.tychewealth.asset.dto.AssetResponse;
import com.tychewealth.asset.dto.AssetUpdateRequest;
import com.tychewealth.portfolioclient.dto.asset.request.AssetBatchCreateRequestDto;
import com.tychewealth.portfolioclient.dto.asset.request.AssetCreateRequestDto;
import com.tychewealth.portfolioclient.dto.asset.request.AssetUpdateRequestDto;
import com.tychewealth.portfolioclient.dto.asset.response.AssetImportCandidateDto;
import com.tychewealth.portfolioclient.dto.asset.response.AssetImportResponseDto;
import com.tychewealth.portfolioclient.dto.asset.response.AssetResponseDto;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class AssetTestData {
  public static final Long PORTFOLIO_ID = 17L;
  public static final Long ASSET_ID = 71L;
  public static final int PAGE = 2;
  public static final int LIMIT = 5;
  public static final String IMPORT_ID = "import-abc";
  public static final String TOTAL_COUNT = "12";
  public static final String HAS_NEXT = "true";
  public static final LocalDateTime CREATED_AT = LocalDateTime.parse("2026-01-01T12:00:00");
  public static final LocalDateTime UPDATED_AT = LocalDateTime.parse("2026-01-02T12:00:00");

  private AssetTestData() {}

  public static AssetCreateRequest createRequest() {
    return new AssetCreateRequest(
        "Apple", "AAPL", "STOCK", new BigDecimal("2.50"), new BigDecimal("100.00"), "USD");
  }

  public static AssetCreateRequestDto createRequestDto() {
    return new AssetCreateRequestDto(
        "Apple", "AAPL", "STOCK", new BigDecimal("2.50"), new BigDecimal("100.00"), "USD");
  }

  public static AssetUpdateRequest updateRequest() {
    return new AssetUpdateRequest(
        "Apple Inc.", "AAPL", "STOCK", new BigDecimal("3.00"), new BigDecimal("105.00"), "USD");
  }

  public static AssetUpdateRequestDto updateRequestDto() {
    return new AssetUpdateRequestDto(
        "Apple Inc.", "AAPL", "STOCK", new BigDecimal("3.00"), new BigDecimal("105.00"), "USD");
  }

  public static AssetBatchCreateRequest batchRequest() {
    return new AssetBatchCreateRequest("CREATE", IMPORT_ID, List.of(createRequest()));
  }

  public static AssetBatchCreateRequestDto batchRequestDto() {
    return new AssetBatchCreateRequestDto("CREATE", IMPORT_ID, List.of(createRequestDto()));
  }

  public static AssetResponseDto assetResponseDto() {
    return new AssetResponseDto(
        ASSET_ID,
        "USD",
        "Apple",
        "AAPL",
        "STOCK",
        new BigDecimal("2.50"),
        new BigDecimal("100.00"),
        CREATED_AT,
        UPDATED_AT);
  }

  public static AssetResponse assetResponse() {
    return new AssetResponse(
        ASSET_ID,
        "USD",
        "Apple",
        "AAPL",
        "STOCK",
        new BigDecimal("2.50"),
        new BigDecimal("100.00"),
        CREATED_AT,
        UPDATED_AT);
  }

  public static AssetResponse precisionAssetResponse() {
    return new AssetResponse(
        ASSET_ID,
        "USD",
        "Asset",
        "AST",
        "STOCK",
        new BigDecimal("99999999999.12345678"),
        new BigDecimal("999999999999999.1234"),
        CREATED_AT,
        UPDATED_AT);
  }

  public static AssetImportCandidateDto importCandidateDto() {
    return new AssetImportCandidateDto(
        "Apple", "AAPL", "STOCK", new BigDecimal("2.50"), new BigDecimal("100.00"), "USD");
  }

  public static AssetImportCandidate importCandidate() {
    return new AssetImportCandidate(
        "Apple", "AAPL", "STOCK", new BigDecimal("2.50"), new BigDecimal("100.00"), "USD");
  }

  public static AssetImportResponseDto importResponseDto() {
    return new AssetImportResponseDto(IMPORT_ID, List.of(importCandidateDto()));
  }

  public static AssetImportResponse importResponse() {
    return new AssetImportResponse(IMPORT_ID, List.of(importCandidate()));
  }
}
