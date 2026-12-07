package com.tychewealth.testdata;

import java.time.Duration;

public final class RateLimitTestData {

  public static final String METHOD_RULE_KEY = "METHOD_RULE";
  public static final String NAMESPACE = "test:rate-limit";
  public static final String CLIENT_KEY = "client:1";
  public static final Duration WINDOW = Duration.ofSeconds(30);

  private RateLimitTestData() {}
}
