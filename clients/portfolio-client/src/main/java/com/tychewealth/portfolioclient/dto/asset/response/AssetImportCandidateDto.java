package com.tychewealth.portfolioclient.dto.asset.response;

import java.math.BigDecimal;

public record AssetImportCandidateDto(
    String name,
    String symbol,
    String assetType,
    BigDecimal quantity,
    BigDecimal averagePrice,
    String currency) {}
