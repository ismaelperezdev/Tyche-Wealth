package com.tychewealth.asset.service;

import com.tychewealth.portfolioclient.dto.asset.request.AssetBatchCreateRequestDto;
import com.tychewealth.portfolioclient.dto.asset.request.AssetCreateRequestDto;
import com.tychewealth.portfolioclient.dto.asset.request.AssetUpdateRequestDto;
import com.tychewealth.portfolioclient.dto.asset.response.AssetImportResponseDto;
import com.tychewealth.portfolioclient.dto.asset.response.AssetResponseDto;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.core.io.Resource;

public interface BffAssetService {
  AssetResponseDto createAsset(
      HttpServletRequest servletRequest, Long portfolioId, AssetCreateRequestDto request);

  AssetListResult listAssets(
      HttpServletRequest servletRequest, Long portfolioId, int page, int limit);

  AssetResponseDto retrieveAsset(HttpServletRequest servletRequest, Long portfolioId, Long assetId);

  AssetResponseDto updateAsset(
      HttpServletRequest servletRequest,
      Long portfolioId,
      Long assetId,
      AssetUpdateRequestDto request);

  void deleteAsset(HttpServletRequest servletRequest, Long portfolioId, Long assetId);

  List<AssetResponseDto> createBatchFromImportedAssets(
      HttpServletRequest servletRequest, Long portfolioId, AssetBatchCreateRequestDto request);

  AssetImportResponseDto importAssets(HttpServletRequest servletRequest, Resource file);

  AssetImportResponseDto retrieveImportedAssets(HttpServletRequest servletRequest, String importId);
}
