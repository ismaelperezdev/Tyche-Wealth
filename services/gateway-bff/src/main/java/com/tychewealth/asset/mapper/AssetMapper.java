package com.tychewealth.asset.mapper;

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
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface AssetMapper {
  AssetResponse toAssetResponse(AssetResponseDto response);

  AssetImportResponse toAssetImportResponse(AssetImportResponseDto response);

  AssetImportCandidate toAssetImportCandidate(AssetImportCandidateDto response);

  AssetCreateRequestDto toAssetCreateRequestDto(AssetCreateRequest request);

  AssetUpdateRequestDto toAssetUpdateRequestDto(AssetUpdateRequest request);

  AssetBatchCreateRequestDto toAssetBatchCreateRequestDto(AssetBatchCreateRequest request);
}
