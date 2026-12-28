package com.tychewealth.portfolio.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import java.math.BigDecimal;

public class PortfolioUpdateRequest {
  private String name;
  private String description;
  private String baseCurrency;
  private String riskProfile;
  private String investmentHorizon;
  private String strategyType;
  private BigDecimal maxRisk;
  private boolean descriptionPresent;
  private boolean riskProfilePresent;
  private boolean investmentHorizonPresent;
  private boolean strategyTypePresent;
  private boolean maxRiskPresent;

  public PortfolioUpdateRequest() {}

  public PortfolioUpdateRequest(
      String name,
      String description,
      String baseCurrency,
      String riskProfile,
      String investmentHorizon,
      String strategyType,
      BigDecimal maxRisk) {
    this.name = name;
    this.baseCurrency = baseCurrency;
    setDescriptionIfNotNull(description);
    setRiskProfileIfNotNull(riskProfile);
    setInvestmentHorizonIfNotNull(investmentHorizon);
    setStrategyTypeIfNotNull(strategyType);
    setMaxRiskIfNotNull(maxRisk);
  }

  private void setDescriptionIfNotNull(String value) {
    if (value != null) setDescription(value);
  }

  private void setRiskProfileIfNotNull(String value) {
    if (value != null) setRiskProfile(value);
  }

  private void setInvestmentHorizonIfNotNull(String value) {
    if (value != null) setInvestmentHorizon(value);
  }

  private void setStrategyTypeIfNotNull(String value) {
    if (value != null) setStrategyType(value);
  }

  private void setMaxRiskIfNotNull(BigDecimal value) {
    if (value != null) setMaxRisk(value);
  }

  public String name() {
    return name;
  }

  public String description() {
    return description;
  }

  public String baseCurrency() {
    return baseCurrency;
  }

  public String riskProfile() {
    return riskProfile;
  }

  public String investmentHorizon() {
    return investmentHorizon;
  }

  public String strategyType() {
    return strategyType;
  }

  public BigDecimal maxRisk() {
    return maxRisk;
  }

  public void setName(String name) {
    this.name = name;
  }

  @JsonSetter("description")
  public void setDescription(String value) {
    description = value;
    descriptionPresent = true;
  }

  public void setBaseCurrency(String value) {
    baseCurrency = value;
  }

  @JsonSetter("riskProfile")
  public void setRiskProfile(String value) {
    riskProfile = value;
    riskProfilePresent = true;
  }

  @JsonSetter("investmentHorizon")
  public void setInvestmentHorizon(String value) {
    investmentHorizon = value;
    investmentHorizonPresent = true;
  }

  @JsonSetter("strategyType")
  public void setStrategyType(String value) {
    strategyType = value;
    strategyTypePresent = true;
  }

  @JsonSetter("maxRisk")
  public void setMaxRisk(BigDecimal value) {
    maxRisk = value;
    maxRiskPresent = true;
  }

  public boolean hasDescription() {
    return descriptionPresent;
  }

  public boolean hasRiskProfile() {
    return riskProfilePresent;
  }

  public boolean hasInvestmentHorizon() {
    return investmentHorizonPresent;
  }

  public boolean hasStrategyType() {
    return strategyTypePresent;
  }

  public boolean hasMaxRisk() {
    return maxRiskPresent;
  }
}
