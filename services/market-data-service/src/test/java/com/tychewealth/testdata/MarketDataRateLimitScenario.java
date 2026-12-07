package com.tychewealth.testdata;

import java.util.Map;

public record MarketDataRateLimitScenario(
    String operation, String path, Map<String, String> params) {}
