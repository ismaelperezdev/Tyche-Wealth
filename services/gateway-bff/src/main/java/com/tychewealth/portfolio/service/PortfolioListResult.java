package com.tychewealth.portfolio.service;

import com.tychewealth.portfolioclient.dto.portfolio.response.PortfolioResponseDto;
import java.util.List;

public record PortfolioListResult(
    List<PortfolioResponseDto> portfolios,
    String totalCount,
    String page,
    String limit,
    String hasNext) {}
