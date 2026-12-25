package com.tychewealth.asset.controller;

import static com.tychewealth.asset.controller.AssetApiConstants.ASSET_ID_PATH_VARIABLE;
import static com.tychewealth.asset.controller.AssetApiConstants.ASSET_IMPORT_BY_ID_PATH;
import static com.tychewealth.asset.controller.AssetApiConstants.ASSET_IMPORT_PATH;
import static com.tychewealth.asset.controller.AssetApiConstants.FILE_PART;
import static com.tychewealth.asset.controller.AssetApiConstants.IMPORT_ID_PATH_VARIABLE;
import static com.tychewealth.asset.controller.AssetApiConstants.LIMIT_PARAM;
import static com.tychewealth.asset.controller.AssetApiConstants.PAGE_PARAM;
import static com.tychewealth.asset.controller.AssetApiConstants.PORTFOLIO_ASSET_BATCH_PATH;
import static com.tychewealth.asset.controller.AssetApiConstants.PORTFOLIO_ASSET_BY_ID_PATH;
import static com.tychewealth.asset.controller.AssetApiConstants.PORTFOLIO_ASSET_PATH;
import static com.tychewealth.asset.controller.AssetApiConstants.PORTFOLIO_ID_PATH_VARIABLE;

import com.tychewealth.asset.dto.AssetBatchCreateRequest;
import com.tychewealth.asset.dto.AssetCreateRequest;
import com.tychewealth.asset.dto.AssetImportResponse;
import com.tychewealth.asset.dto.AssetResponse;
import com.tychewealth.asset.dto.AssetUpdateRequest;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;

public interface AssetApi {
  @PostMapping(PORTFOLIO_ASSET_PATH)
  ResponseEntity<AssetResponse> createAsset(
      @PathVariable(PORTFOLIO_ID_PATH_VARIABLE) Long portfolioId,
      @RequestBody AssetCreateRequest request,
      HttpServletRequest servletRequest);

  @GetMapping(PORTFOLIO_ASSET_PATH)
  ResponseEntity<List<AssetResponse>> listAssets(
      @PathVariable(PORTFOLIO_ID_PATH_VARIABLE) Long portfolioId,
      @RequestParam(name = PAGE_PARAM, defaultValue = "0") int page,
      @RequestParam(name = LIMIT_PARAM, defaultValue = "10") int limit,
      HttpServletRequest servletRequest);

  @GetMapping(PORTFOLIO_ASSET_BY_ID_PATH)
  ResponseEntity<AssetResponse> retrieveAsset(
      @PathVariable(PORTFOLIO_ID_PATH_VARIABLE) Long portfolioId,
      @PathVariable(ASSET_ID_PATH_VARIABLE) Long assetId,
      HttpServletRequest servletRequest);

  @PatchMapping(PORTFOLIO_ASSET_BY_ID_PATH)
  ResponseEntity<AssetResponse> updateAsset(
      @PathVariable(PORTFOLIO_ID_PATH_VARIABLE) Long portfolioId,
      @PathVariable(ASSET_ID_PATH_VARIABLE) Long assetId,
      @RequestBody AssetUpdateRequest request,
      HttpServletRequest servletRequest);

  @DeleteMapping(PORTFOLIO_ASSET_BY_ID_PATH)
  ResponseEntity<Void> deleteAsset(
      @PathVariable(PORTFOLIO_ID_PATH_VARIABLE) Long portfolioId,
      @PathVariable(ASSET_ID_PATH_VARIABLE) Long assetId,
      HttpServletRequest servletRequest);

  @PostMapping(PORTFOLIO_ASSET_BATCH_PATH)
  ResponseEntity<List<AssetResponse>> createBatchFromImportedAssets(
      @PathVariable(PORTFOLIO_ID_PATH_VARIABLE) Long portfolioId,
      @RequestBody AssetBatchCreateRequest request,
      HttpServletRequest servletRequest);

  @PostMapping(value = ASSET_IMPORT_PATH, consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  ResponseEntity<AssetImportResponse> importAssets(
      @RequestPart(FILE_PART) MultipartFile file, HttpServletRequest servletRequest);

  @GetMapping(ASSET_IMPORT_BY_ID_PATH)
  ResponseEntity<AssetImportResponse> retrieveImportedAssets(
      @PathVariable(IMPORT_ID_PATH_VARIABLE) String importId, HttpServletRequest servletRequest);
}
