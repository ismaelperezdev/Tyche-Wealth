package com.tychewealth.ratelimit;

import jakarta.servlet.http.HttpServletRequest;

/** Creates service-specific exceptions for rejected requests and unavailable rate-limit storage. */
public interface RateLimitErrorHandler {
  RuntimeException rateLimited(HttpServletRequest request);

  RuntimeException storeUnavailable(
      HttpServletRequest request, String namespace, String clientKey, RuntimeException cause);
}
