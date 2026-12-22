package com.tychewealth.portfolio.mapper;

import com.tychewealth.portfolio.dto.PortfolioCreateRequest;
import com.tychewealth.portfolio.dto.PortfolioResponse;
import com.tychewealth.portfolio.dto.PortfolioUpdateRequest;
import com.tychewealth.portfolio.dto.PortfolioValuationExchangeRate;
import com.tychewealth.portfolio.dto.PortfolioValuationPoint;
import com.tychewealth.portfolio.dto.PortfolioValuationPriceObservation;
import com.tychewealth.portfolio.dto.PortfolioValuationResponse;
import com.tychewealth.portfolioclient.dto.portfolio.request.PortfolioCreateRequestDto;
import com.tychewealth.portfolioclient.dto.portfolio.request.PortfolioUpdateRequestDto;
import com.tychewealth.portfolioclient.dto.portfolio.response.PortfolioResponseDto;
import com.tychewealth.portfolioclient.dto.portfolio.response.PortfolioValuationExchangeRateDto;
import com.tychewealth.portfolioclient.dto.portfolio.response.PortfolioValuationPointDto;
import com.tychewealth.portfolioclient.dto.portfolio.response.PortfolioValuationPriceObservationDto;
import com.tychewealth.portfolioclient.dto.portfolio.response.PortfolioValuationResponseDto;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface PortfolioMapper {
  PortfolioResponse toPortfolioResponse(PortfolioResponseDto response);

  PortfolioValuationResponse toPortfolioValuationResponse(PortfolioValuationResponseDto response);

  PortfolioValuationPoint toPortfolioValuationPoint(PortfolioValuationPointDto response);

  PortfolioValuationPriceObservation toPortfolioValuationPriceObservation(
      PortfolioValuationPriceObservationDto response);

  PortfolioValuationExchangeRate toPortfolioValuationExchangeRate(
      PortfolioValuationExchangeRateDto response);

  PortfolioCreateRequestDto toPortfolioCreateRequestDto(PortfolioCreateRequest request);

  PortfolioUpdateRequestDto toPortfolioUpdateRequestDto(PortfolioUpdateRequest request);
}
