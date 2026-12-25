package com.tychewealth.asset.controller.impl;

import static com.tychewealth.asset.controller.AssetApiConstants.ASSET_ID_PATH_VARIABLE;
import static com.tychewealth.asset.controller.AssetApiConstants.FILE_PART;
import static com.tychewealth.asset.controller.AssetApiConstants.IMPORT_ID_PATH_VARIABLE;
import static com.tychewealth.asset.controller.AssetApiConstants.PORTFOLIO_ID_PATH_VARIABLE;
import static com.tychewealth.shared.logging.LogConstants.ASSET;
import static com.tychewealth.shared.logging.LogConstants.CREATE_ASSET_ACTION;
import static com.tychewealth.shared.logging.LogConstants.CREATE_ASSET_BATCH_ACTION;
import static com.tychewealth.shared.logging.LogConstants.DELETE_ASSET_ACTION;
import static com.tychewealth.shared.logging.LogConstants.IMPORT_ASSETS_ACTION;
import static com.tychewealth.shared.logging.LogConstants.LIST_ASSETS_ACTION;
import static com.tychewealth.shared.logging.LogConstants.REQUEST_START;
import static com.tychewealth.shared.logging.LogConstants.REQUEST_SUCCESS;
import static com.tychewealth.shared.logging.LogConstants.RETRIEVE_ASSET_ACTION;
import static com.tychewealth.shared.logging.LogConstants.RETRIEVE_IMPORTED_ASSETS_ACTION;
import static com.tychewealth.shared.logging.LogConstants.UPDATE_ASSET_ACTION;

import com.tychewealth.asset.controller.AssetApi;
import com.tychewealth.asset.controller.AssetApiConstants;
import com.tychewealth.asset.dto.AssetBatchCreateRequest;
import com.tychewealth.asset.dto.AssetCreateRequest;
import com.tychewealth.asset.dto.AssetImportResponse;
import com.tychewealth.asset.dto.AssetResponse;
import com.tychewealth.asset.dto.AssetUpdateRequest;
import com.tychewealth.asset.mapper.AssetMapper;
import com.tychewealth.asset.service.BffAssetService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@Slf4j
public class AssetApiController implements AssetApi {
  private final BffAssetService assetService;
  private final AssetMapper assetMapper;

  public AssetApiController(BffAssetService assetService, AssetMapper assetMapper) {
    this.assetService = Objects.requireNonNull(assetService);
    this.assetMapper = Objects.requireNonNull(assetMapper);
  }

  @Override
  public ResponseEntity<AssetResponse> createAsset(
      @PathVariable(PORTFOLIO_ID_PATH_VARIABLE) Long portfolioId,
      @RequestBody AssetCreateRequest request,
      HttpServletRequest servletRequest) {
    log.info(REQUEST_START, ASSET, CREATE_ASSET_ACTION);
    var response =
        assetMapper.toAssetResponse(
            assetService.createAsset(
                servletRequest, portfolioId, assetMapper.toAssetCreateRequestDto(request)));
    log.info(REQUEST_SUCCESS, ASSET, CREATE_ASSET_ACTION);
    return ResponseEntity.status(HttpStatus.CREATED)
        .cacheControl(CacheControl.noStore())
        .body(response);
  }

  @Override
  public ResponseEntity<List<AssetResponse>> listAssets(
      @PathVariable(PORTFOLIO_ID_PATH_VARIABLE) Long portfolioId,
      @RequestParam(name = AssetApiConstants.PAGE_PARAM, defaultValue = "0") int page,
      @RequestParam(name = AssetApiConstants.LIMIT_PARAM, defaultValue = "10") int limit,
      HttpServletRequest servletRequest) {
    log.info(REQUEST_START, ASSET, LIST_ASSETS_ACTION);
    var result = assetService.listAssets(servletRequest, portfolioId, page, limit);
    var assets = result.assets().stream().map(assetMapper::toAssetResponse).toList();
    ResponseEntity.BodyBuilder responseBuilder =
        ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .header(HttpHeaders.PRAGMA, "no-cache");
    addHeader(responseBuilder, "X-Total-Count", result.totalCount());
    addHeader(responseBuilder, "X-Page", result.page());
    addHeader(responseBuilder, "X-Limit", result.limit());
    addHeader(responseBuilder, "X-Has-Next", result.hasNext());
    log.info(REQUEST_SUCCESS, ASSET, LIST_ASSETS_ACTION);
    return responseBuilder.body(assets);
  }

  @Override
  public ResponseEntity<AssetResponse> retrieveAsset(
      @PathVariable(PORTFOLIO_ID_PATH_VARIABLE) Long portfolioId,
      @PathVariable(ASSET_ID_PATH_VARIABLE) Long assetId,
      HttpServletRequest servletRequest) {
    log.info(REQUEST_START, ASSET, RETRIEVE_ASSET_ACTION);
    var response =
        assetMapper.toAssetResponse(
            assetService.retrieveAsset(servletRequest, portfolioId, assetId));
    log.info(REQUEST_SUCCESS, ASSET, RETRIEVE_ASSET_ACTION);
    return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(response);
  }

  @Override
  public ResponseEntity<AssetResponse> updateAsset(
      @PathVariable(PORTFOLIO_ID_PATH_VARIABLE) Long portfolioId,
      @PathVariable(ASSET_ID_PATH_VARIABLE) Long assetId,
      @RequestBody AssetUpdateRequest request,
      HttpServletRequest servletRequest) {
    log.info(REQUEST_START, ASSET, UPDATE_ASSET_ACTION);
    var response =
        assetMapper.toAssetResponse(
            assetService.updateAsset(
                servletRequest,
                portfolioId,
                assetId,
                assetMapper.toAssetUpdateRequestDto(request)));
    log.info(REQUEST_SUCCESS, ASSET, UPDATE_ASSET_ACTION);
    return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(response);
  }

  @Override
  public ResponseEntity<Void> deleteAsset(
      @PathVariable(PORTFOLIO_ID_PATH_VARIABLE) Long portfolioId,
      @PathVariable(ASSET_ID_PATH_VARIABLE) Long assetId,
      HttpServletRequest servletRequest) {
    log.info(REQUEST_START, ASSET, DELETE_ASSET_ACTION);
    assetService.deleteAsset(servletRequest, portfolioId, assetId);
    log.info(REQUEST_SUCCESS, ASSET, DELETE_ASSET_ACTION);
    return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
  }

  @Override
  public ResponseEntity<List<AssetResponse>> createBatchFromImportedAssets(
      @PathVariable(PORTFOLIO_ID_PATH_VARIABLE) Long portfolioId,
      @RequestBody AssetBatchCreateRequest request,
      HttpServletRequest servletRequest) {
    log.info(REQUEST_START, ASSET, CREATE_ASSET_BATCH_ACTION);
    var upstreamRequest = assetMapper.toAssetBatchCreateRequestDto(request);
    var response =
        assetService
            .createBatchFromImportedAssets(servletRequest, portfolioId, upstreamRequest)
            .stream()
            .map(assetMapper::toAssetResponse)
            .toList();
    log.info(REQUEST_SUCCESS, ASSET, CREATE_ASSET_BATCH_ACTION);
    return ResponseEntity.status(HttpStatus.CREATED)
        .cacheControl(CacheControl.noStore())
        .body(response);
  }

  @Override
  public ResponseEntity<AssetImportResponse> importAssets(
      @RequestPart(FILE_PART) MultipartFile file, HttpServletRequest servletRequest) {
    log.info(REQUEST_START, ASSET, IMPORT_ASSETS_ACTION);
    var response =
        assetMapper.toAssetImportResponse(
            assetService.importAssets(servletRequest, file.getResource()));
    log.info(REQUEST_SUCCESS, ASSET, IMPORT_ASSETS_ACTION);
    return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(response);
  }

  @Override
  public ResponseEntity<AssetImportResponse> retrieveImportedAssets(
      @PathVariable(IMPORT_ID_PATH_VARIABLE) String importId, HttpServletRequest servletRequest) {
    log.info(REQUEST_START, ASSET, RETRIEVE_IMPORTED_ASSETS_ACTION);
    var response =
        assetMapper.toAssetImportResponse(
            assetService.retrieveImportedAssets(servletRequest, importId));
    log.info(REQUEST_SUCCESS, ASSET, RETRIEVE_IMPORTED_ASSETS_ACTION);
    return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(response);
  }

  private void addHeader(ResponseEntity.BodyBuilder responseBuilder, String name, String value) {
    if (value != null) {
      responseBuilder.header(name, value);
    }
  }
}
