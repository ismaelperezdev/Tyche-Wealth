package com.tychewealth.ratelimit;

/** Defines the Redis namespace and default quota for each internal market-data API operation. */
public enum MarketDataRateLimitKey {
  LATEST("rate-limit:market-data:latest", 6000),
  CHECKPOINTS("rate-limit:market-data:checkpoints", 3000),
  SAMPLED_HISTORY("rate-limit:market-data:sampled-history", 3000),
  EXCHANGE_RATES("rate-limit:market-data:exchange-rates", 3000);

  private final String namespace;
  private final int defaultMaxRequests;

  MarketDataRateLimitKey(String namespace, int defaultMaxRequests) {
    this.namespace = namespace;
    this.defaultMaxRequests = defaultMaxRequests;
  }

  public String namespace() {
    return namespace;
  }

  public int defaultMaxRequests() {
    return defaultMaxRequests;
  }
}
