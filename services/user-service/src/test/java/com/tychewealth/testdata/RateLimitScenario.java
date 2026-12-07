package com.tychewealth.testdata;

import org.springframework.http.HttpMethod;

public record RateLimitScenario(
    String operation,
    String ruleKey,
    HttpMethod method,
    String path,
    Object request,
    boolean authenticated,
    Integer expectedStatus) {

  public RateLimitScenario(
      String operation,
      String ruleKey,
      HttpMethod method,
      String path,
      Object request,
      boolean authenticated) {
    this(operation, ruleKey, method, path, request, authenticated, null);
  }
}
