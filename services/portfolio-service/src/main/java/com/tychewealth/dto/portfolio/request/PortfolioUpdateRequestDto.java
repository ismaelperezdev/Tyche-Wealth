package com.tychewealth.dto.portfolio.request;

import static com.tychewealth.constants.ValidationConstants.MUST_BE_BETWEEN_3_AND_60_CHARACTERS;
import static com.tychewealth.constants.ValidationConstants.MUST_BE_GREATER_THAN_OR_EQUAL_TO_0_00;
import static com.tychewealth.constants.ValidationConstants.MUST_BE_LESS_THAN_OR_EQUAL_TO_1_00;
import static com.tychewealth.constants.ValidationConstants.MUST_HAVE_UP_TO_1_INTEGER_DIGIT_AND_2_DECIMALS;
import static com.tychewealth.constants.ValidationConstants.MUST_NOT_BE_BLANK;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.tychewealth.enums.CurrencyCodeEnum;
import com.tychewealth.enums.InvestmentHorizonEnum;
import com.tychewealth.enums.RiskProfileEnum;
import com.tychewealth.enums.StrategyTypeEnum;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Contains the validated data used to update an existing portfolio. */
@Getter
@Setter
@NoArgsConstructor
public class PortfolioUpdateRequestDto {

  @NotBlank(message = MUST_NOT_BE_BLANK)
  @Size(min = 3, max = 60, message = MUST_BE_BETWEEN_3_AND_60_CHARACTERS)
  private String name;

  private String description;
  private boolean descriptionPresent;

  private CurrencyCodeEnum baseCurrency;

  private RiskProfileEnum riskProfile;
  private boolean riskProfilePresent;

  private InvestmentHorizonEnum investmentHorizon;
  private boolean investmentHorizonPresent;

  private StrategyTypeEnum strategyType;
  private boolean strategyTypePresent;

  @Digits(integer = 1, fraction = 2, message = MUST_HAVE_UP_TO_1_INTEGER_DIGIT_AND_2_DECIMALS)
  @DecimalMin(value = "0.00", message = MUST_BE_GREATER_THAN_OR_EQUAL_TO_0_00)
  @DecimalMax(value = "1.00", message = MUST_BE_LESS_THAN_OR_EQUAL_TO_1_00)
  private BigDecimal maxRisk;

  private boolean maxRiskPresent;

  public PortfolioUpdateRequestDto(
      String name,
      String description,
      CurrencyCodeEnum baseCurrency,
      RiskProfileEnum riskProfile,
      InvestmentHorizonEnum investmentHorizon,
      StrategyTypeEnum strategyType,
      BigDecimal maxRisk) {
    this.name = name;
    this.description = description;
    this.baseCurrency = baseCurrency;
    this.riskProfile = riskProfile;
    this.investmentHorizon = investmentHorizon;
    this.strategyType = strategyType;
    this.maxRisk = maxRisk;
    this.descriptionPresent = description != null;
    this.riskProfilePresent = riskProfile != null;
    this.investmentHorizonPresent = investmentHorizon != null;
    this.strategyTypePresent = strategyType != null;
    this.maxRiskPresent = maxRisk != null;
  }

  @JsonSetter("description")
  public void setDescription(String description) {
    this.description = description;
    this.descriptionPresent = true;
  }

  public boolean hasDescription() {
    return descriptionPresent;
  }

  @JsonSetter("riskProfile")
  public void setRiskProfile(RiskProfileEnum riskProfile) {
    this.riskProfile = riskProfile;
    this.riskProfilePresent = true;
  }

  public boolean hasRiskProfile() {
    return riskProfilePresent;
  }

  @JsonSetter("investmentHorizon")
  public void setInvestmentHorizon(InvestmentHorizonEnum investmentHorizon) {
    this.investmentHorizon = investmentHorizon;
    this.investmentHorizonPresent = true;
  }

  public boolean hasInvestmentHorizon() {
    return investmentHorizonPresent;
  }

  @JsonSetter("strategyType")
  public void setStrategyType(StrategyTypeEnum strategyType) {
    this.strategyType = strategyType;
    this.strategyTypePresent = true;
  }

  public boolean hasStrategyType() {
    return strategyTypePresent;
  }

  @JsonSetter("maxRisk")
  public void setMaxRisk(BigDecimal maxRisk) {
    this.maxRisk = maxRisk;
    this.maxRiskPresent = true;
  }

  public boolean hasMaxRisk() {
    return maxRiskPresent;
  }
}
