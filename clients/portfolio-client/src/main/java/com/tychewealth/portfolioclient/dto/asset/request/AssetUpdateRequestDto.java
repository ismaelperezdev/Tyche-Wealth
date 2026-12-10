package com.tychewealth.portfolioclient.dto.asset.request;

import java.math.BigDecimal;

public record AssetUpdateRequestDto(
    String name,
    String symbol,
    String assetType,
    BigDecimal quantity,
    BigDecimal averagePrice,
    String currency) {}
