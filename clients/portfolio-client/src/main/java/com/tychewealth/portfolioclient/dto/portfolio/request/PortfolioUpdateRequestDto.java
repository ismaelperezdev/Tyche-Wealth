package com.tychewealth.portfolioclient.dto.portfolio.request;

import com.fasterxml.jackson.annotation.JsonAnyGetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonSetter;
import java.math.BigDecimal;

public class PortfolioUpdateRequestDto {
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

  public PortfolioUpdateRequestDto() {}

  public PortfolioUpdateRequestDto(
      String name,
      String description,
      String baseCurrency,
      String riskProfile,
      String investmentHorizon,
      String strategyType,
      BigDecimal maxRisk) {
    this.name = name;
    this.baseCurrency = baseCurrency;
    if (description != null) setDescription(description);
    if (riskProfile != null) setRiskProfile(riskProfile);
    if (investmentHorizon != null) setInvestmentHorizon(investmentHorizon);
    if (strategyType != null) setStrategyType(strategyType);
    if (maxRisk != null) setMaxRisk(maxRisk);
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

  public String getName() {
    return name;
  }

  public String getBaseCurrency() {
    return baseCurrency;
  }

  @JsonAnyGetter
  public java.util.Map<String, Object> presentNullableFields() {
    java.util.Map<String, Object> fields = new java.util.LinkedHashMap<>();
    if (descriptionPresent) fields.put("description", description);
    if (riskProfilePresent) fields.put("riskProfile", riskProfile);
    if (investmentHorizonPresent) fields.put("investmentHorizon", investmentHorizon);
    if (strategyTypePresent) fields.put("strategyType", strategyType);
    if (maxRiskPresent) fields.put("maxRisk", maxRisk);
    return fields;
  }

  public void setName(String value) {
    name = value;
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

  @JsonIgnore
  public boolean hasDescription() {
    return descriptionPresent;
  }

  @JsonIgnore
  public boolean hasRiskProfile() {
    return riskProfilePresent;
  }

  @JsonIgnore
  public boolean hasInvestmentHorizon() {
    return investmentHorizonPresent;
  }

  @JsonIgnore
  public boolean hasStrategyType() {
    return strategyTypePresent;
  }

  @JsonIgnore
  public boolean hasMaxRisk() {
    return maxRiskPresent;
  }
}
