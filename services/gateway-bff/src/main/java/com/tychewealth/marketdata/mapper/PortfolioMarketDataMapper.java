package com.tychewealth.marketdata.mapper;

import com.tychewealth.marketdata.dto.AssetMarketPrice;
import com.tychewealth.marketdata.dto.AssetPriceCheckpoint;
import com.tychewealth.portfolioclient.dto.marketdata.response.AssetMarketPriceDto;
import com.tychewealth.portfolioclient.dto.marketdata.response.AssetPriceCheckpointDto;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface PortfolioMarketDataMapper {
  AssetMarketPrice toAssetMarketPrice(AssetMarketPriceDto response);

  AssetPriceCheckpoint toAssetPriceCheckpoint(AssetPriceCheckpointDto response);
}
