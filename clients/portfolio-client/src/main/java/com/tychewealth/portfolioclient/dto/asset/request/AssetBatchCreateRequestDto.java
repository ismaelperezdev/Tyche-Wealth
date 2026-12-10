package com.tychewealth.portfolioclient.dto.asset.request;

import java.util.List;

public record AssetBatchCreateRequestDto(
    String action, String importId, List<AssetCreateRequestDto> assets) {}
