package com.tychewealth.asset.dto;

import java.math.BigDecimal;

public record AssetImportCandidate(
    String name,
    String symbol,
    String assetType,
    BigDecimal quantity,
    BigDecimal averagePrice,
    String currency) {}
