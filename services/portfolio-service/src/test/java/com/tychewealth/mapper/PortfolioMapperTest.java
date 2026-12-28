package com.tychewealth.mapper;

import static com.tychewealth.constants.TestConstants.TEST_PORTFOLIO_NAME_CORE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.tychewealth.dto.portfolio.PortfolioResponseDto;
import com.tychewealth.dto.portfolio.request.PortfolioCreateRequestDto;
import com.tychewealth.dto.portfolio.request.PortfolioUpdateRequestDto;
import com.tychewealth.entity.AssetEntity;
import com.tychewealth.entity.AssetVariationEntity;
import com.tychewealth.entity.PortfolioEntity;
import com.tychewealth.enums.CurrencyCodeEnum;
import com.tychewealth.enums.InvestmentHorizonEnum;
import com.tychewealth.enums.RiskProfileEnum;
import com.tychewealth.enums.StrategyTypeEnum;
import com.tychewealth.mapper.portfolio.PortfolioMapper;
import com.tychewealth.utils.FixtureLoader;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

class PortfolioMapperTest {

  private static final String TEST_PORTFOLIO_DESCRIPTION_CORE = "Core portfolio";
  private final PortfolioMapper mapper = Mappers.getMapper(PortfolioMapper.class);
  private PortfolioEntity baseEntity;
  private PortfolioResponseDto responseFixture;
  private PortfolioCreateRequestDto createFixture;
  private PortfolioUpdateRequestDto updateFixture;

  @BeforeEach
  void setUp() {
    baseEntity = new PortfolioEntity();
    baseEntity.setId(10L);
    baseEntity.setName("Baseline");
    baseEntity.setDescription("Baseline portfolio description");
    baseEntity.setBaseCurrency(CurrencyCodeEnum.USD);
    baseEntity.setRiskProfile(RiskProfileEnum.MEDIUM);
    baseEntity.setInvestmentHorizon(InvestmentHorizonEnum.MEDIUM);
    baseEntity.setStrategyType(StrategyTypeEnum.BALANCED);
    baseEntity.setMaxRisk(new BigDecimal("0.50"));
    baseEntity.setCreatedAt(LocalDateTime.of(2026, 1, 1, 9, 0));
    baseEntity.setUpdatedAt(LocalDateTime.of(2026, 1, 2, 10, 0));

    responseFixture =
        FixtureLoader.read(
            "/fixtures/portfolio/portfolio-response.json", PortfolioResponseDto.class);
    createFixture =
        FixtureLoader.read(
            "/fixtures/portfolio/portfolio-create-request.json", PortfolioCreateRequestDto.class);
    updateFixture =
        FixtureLoader.read(
            "/fixtures/portfolio/portfolio-update-request.json", PortfolioUpdateRequestDto.class);
  }

  @Test
  void toDtoMapsEntityFields() {
    baseEntity.setName(TEST_PORTFOLIO_NAME_CORE);
    baseEntity.setDescription(TEST_PORTFOLIO_DESCRIPTION_CORE);
    baseEntity.setBaseCurrency(CurrencyCodeEnum.EUR);
    baseEntity.setRiskProfile(RiskProfileEnum.LOW);
    baseEntity.setInvestmentHorizon(InvestmentHorizonEnum.SHORT);
    baseEntity.setStrategyType(StrategyTypeEnum.VALUE);
    baseEntity.setMaxRisk(new BigDecimal("0.35"));
    baseEntity.setCreatedAt(LocalDateTime.of(2026, 3, 1, 10, 0));
    baseEntity.setUpdatedAt(LocalDateTime.of(2026, 3, 7, 11, 30));

    PortfolioResponseDto dto = mapper.toDto(baseEntity);

    assertNotNull(dto);
    assertEquals(10L, dto.getId());
    assertEquals(TEST_PORTFOLIO_NAME_CORE, dto.getName());
    assertEquals(TEST_PORTFOLIO_DESCRIPTION_CORE, dto.getDescription());
    assertEquals(CurrencyCodeEnum.EUR, dto.getBaseCurrency());
    assertEquals(RiskProfileEnum.LOW, dto.getRiskProfile());
    assertEquals(InvestmentHorizonEnum.SHORT, dto.getInvestmentHorizon());
    assertEquals(StrategyTypeEnum.VALUE, dto.getStrategyType());
    assertEquals(0, new BigDecimal("0.35").compareTo(dto.getMaxRisk()));
    assertEquals(LocalDateTime.of(2026, 3, 1, 10, 0), dto.getCreatedAt());
    assertEquals(LocalDateTime.of(2026, 3, 7, 11, 30), dto.getUpdatedAt());
  }

  @Test
  void toInstantMapsAssetVariationTimestampAsUtc() {
    LocalDateTime occurredAt = LocalDateTime.of(2026, 11, 2, 12, 30);
    AssetEntity asset = new AssetEntity();
    asset.setSymbol("TEST");
    asset.setCurrency(CurrencyCodeEnum.EUR);
    AssetVariationEntity variation =
        new AssetVariationEntity(asset, null, null, null, null, null, occurredAt);

    assertEquals(occurredAt.toInstant(ZoneOffset.UTC), mapper.toInstant(variation));
    assertEquals(Instant.parse("2026-11-02T12:30:00Z"), mapper.toInstant(variation));
  }

  @Test
  void toEntityMapsDtoFields() {
    PortfolioEntity entity = mapper.toEntity(responseFixture);

    assertNotNull(entity);
    assertEquals(7L, entity.getId());
    assertEquals("Growth", entity.getName());
    assertEquals("Growth portfolio", entity.getDescription());
    assertEquals(CurrencyCodeEnum.USD, entity.getBaseCurrency());
    assertEquals(RiskProfileEnum.HIGH, entity.getRiskProfile());
    assertEquals(InvestmentHorizonEnum.LONG, entity.getInvestmentHorizon());
    assertEquals(StrategyTypeEnum.GROWTH, entity.getStrategyType());
    assertEquals(0, new BigDecimal("0.8").compareTo(entity.getMaxRisk()));
    assertEquals(LocalDateTime.of(2026, 3, 1, 0, 0), entity.getCreatedAt());
    assertEquals(LocalDateTime.of(2026, 3, 7, 0, 0), entity.getUpdatedAt());
  }

  @Test
  void createMapsCreateBodyToEntity() {
    PortfolioEntity entity = mapper.create(createFixture);

    assertNotNull(entity);
    assertEquals("Income", entity.getName());
    assertEquals("Income portfolio", entity.getDescription());
    assertEquals(CurrencyCodeEnum.EUR, entity.getBaseCurrency());
    assertEquals(RiskProfileEnum.LOW, entity.getRiskProfile());
    assertEquals(InvestmentHorizonEnum.LONG, entity.getInvestmentHorizon());
    assertEquals(StrategyTypeEnum.INCOME, entity.getStrategyType());
    assertEquals(0, new BigDecimal("0.25").compareTo(entity.getMaxRisk()));
    assertNull(entity.getUserId());
  }

  @Test
  void updateOnlyChangesNonNullFields() {
    mapper.update(updateFixture, baseEntity);

    assertEquals("After", baseEntity.getName());
    assertEquals("Baseline portfolio description", baseEntity.getDescription());
    assertEquals(CurrencyCodeEnum.EUR, baseEntity.getBaseCurrency());
    assertEquals(RiskProfileEnum.MEDIUM, baseEntity.getRiskProfile());
    assertEquals(InvestmentHorizonEnum.MEDIUM, baseEntity.getInvestmentHorizon());
    assertEquals(StrategyTypeEnum.DIVIDEND, baseEntity.getStrategyType());
    assertEquals(0, new BigDecimal("0.30").compareTo(baseEntity.getMaxRisk()));
  }

  @Test
  void updateClearsExplicitNullButPreservesOmittedNullableFields() {
    PortfolioUpdateRequestDto request = new PortfolioUpdateRequestDto();
    request.setName("After");
    request.setDescription(null);
    request.setRiskProfile(null);
    request.setInvestmentHorizon(null);
    request.setStrategyType(null);
    request.setMaxRisk(null);

    mapper.update(request, baseEntity);

    assertNull(baseEntity.getDescription());
    assertNull(baseEntity.getRiskProfile());
    assertNull(baseEntity.getInvestmentHorizon());
    assertNull(baseEntity.getStrategyType());
    assertNull(baseEntity.getMaxRisk());
    assertEquals("After", baseEntity.getName());

    baseEntity.setDescription("Keep me");
    baseEntity.setRiskProfile(RiskProfileEnum.HIGH);
    PortfolioUpdateRequestDto omitted = new PortfolioUpdateRequestDto();
    omitted.setName("Again");
    mapper.update(omitted, baseEntity);
    assertEquals("Keep me", baseEntity.getDescription());
    assertEquals(RiskProfileEnum.HIGH, baseEntity.getRiskProfile());
  }
}
