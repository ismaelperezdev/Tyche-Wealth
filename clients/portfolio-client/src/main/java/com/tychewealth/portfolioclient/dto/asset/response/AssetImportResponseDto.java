package com.tychewealth.portfolioclient.dto.asset.response;

import java.util.List;

public record AssetImportResponseDto(String importId, List<AssetImportCandidateDto> assets) {}
