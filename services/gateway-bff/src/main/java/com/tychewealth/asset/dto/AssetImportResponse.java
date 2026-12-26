package com.tychewealth.asset.dto;

import java.util.List;

public record AssetImportResponse(String importId, List<AssetImportCandidate> assets) {}
