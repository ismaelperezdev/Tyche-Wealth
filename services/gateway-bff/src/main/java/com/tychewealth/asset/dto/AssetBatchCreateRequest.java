package com.tychewealth.asset.dto;

import java.util.List;

public record AssetBatchCreateRequest(
    String action, String importId, List<AssetCreateRequest> assets) {}
