package com.tychewealth.asset.service;

import com.tychewealth.portfolioclient.dto.asset.response.AssetResponseDto;
import java.util.List;

public record AssetListResult(
    List<AssetResponseDto> assets, String totalCount, String page, String limit, String hasNext) {}
