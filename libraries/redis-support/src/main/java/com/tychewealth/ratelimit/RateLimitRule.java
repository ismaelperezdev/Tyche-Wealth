package com.tychewealth.ratelimit;

import java.time.Duration;

/** Quota and counting window for one rate-limited operation. */
public record RateLimitRule(String namespace, long maxRequests, Duration window) {}
